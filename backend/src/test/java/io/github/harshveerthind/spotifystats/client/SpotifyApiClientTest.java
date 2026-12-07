package io.github.harshveerthind.spotifystats.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.harshveerthind.spotifystats.config.SpotifyProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class SpotifyApiClientTest {

    private static final String BASE = "https://api.spotify.test/v1";
    private static final String ME = BASE + "/me";
    private static final String EMPTY_PAGE = "{\"items\":[],\"next\":null}";

    private MockRestServiceServer server;
    private SpotifyApiClient client;
    private final List<Duration> sleeps = new ArrayList<>();

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new SpotifyApiClient(builder, new ObjectMapper(), new SpotifyProperties(BASE), sleeps::add);
    }

    @Test
    void returnsJsonOnSuccess() {
        server.expect(requestTo(ME))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer token-1"))
                .andRespond(withSuccess("{\"id\":\"user-1\"}", MediaType.APPLICATION_JSON));

        JsonNode me = client.get("me", "token-1", Map.of(), null);

        assertThat(me.get("id").asText()).isEqualTo("user-1");
        server.verify();
    }

    @Test
    void waitsForRetryAfterThenRetriesOnceOn429() {
        server.expect(requestTo(ME))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).header("Retry-After", "2"));
        server.expect(requestTo(ME))
                .andRespond(withSuccess("{\"ok\":true}", MediaType.APPLICATION_JSON));

        JsonNode body = client.get("me", "token-1", Map.of(), null);

        assertThat(body.get("ok").asBoolean()).isTrue();
        assertThat(sleeps).containsExactly(Duration.ofSeconds(2));
        server.verify();
    }

    @Test
    void refreshesTheTokenAndRetriesOnceOn401() {
        server.expect(requestTo(ME))
                .andExpect(header("Authorization", "Bearer expired"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        server.expect(requestTo(ME))
                .andExpect(header("Authorization", "Bearer fresh"))
                .andRespond(withSuccess("{\"ok\":true}", MediaType.APPLICATION_JSON));

        JsonNode body = client.get("me", "expired", Map.of(), () -> "fresh");

        assertThat(body.get("ok").asBoolean()).isTrue();
        server.verify();
    }

    @Test
    void throwsOn401WhenTheTokenCannotBeRefreshed() {
        server.expect(requestTo(ME)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> client.get("me", "expired", Map.of(), () -> null))
                .isInstanceOf(SpotifyApiException.class)
                .extracting(e -> ((SpotifyApiException) e).getStatus())
                .isEqualTo(401);
    }

    @Test
    void retriesOnceOnServerError() {
        server.expect(requestTo(ME)).andRespond(withStatus(HttpStatus.BAD_GATEWAY));
        server.expect(requestTo(ME)).andRespond(withSuccess("{\"ok\":true}", MediaType.APPLICATION_JSON));

        client.get("me", "token-1", Map.of(), null);

        assertThat(sleeps).containsExactly(Duration.ofSeconds(1));
        server.verify();
    }

    @Test
    void givesUpAfterTheSecondServerError() {
        server.expect(requestTo(ME)).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        server.expect(requestTo(ME)).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThatThrownBy(() -> client.get("me", "token-1", Map.of(), null))
                .isInstanceOf(SpotifyApiException.class);
        server.verify();
    }

    @Test
    void retriesOnceOnNetworkError() {
        server.expect(requestTo(ME)).andRespond(withException(new IOException("connection reset")));
        server.expect(requestTo(ME)).andRespond(withSuccess("{\"ok\":true}", MediaType.APPLICATION_JSON));

        client.get("me", "token-1", Map.of(), null);

        server.verify();
    }

    @Test
    void doesNotRetryClientErrors() {
        server.expect(requestTo(ME)).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> client.get("me", "token-1", Map.of(), null))
                .isInstanceOf(SpotifyApiException.class)
                .hasMessageContaining("404");
        server.verify();
    }

    @Test
    void fetchRecentlyPlayedSendsTheCursorAndFollowsNextLinks() {
        Instant cursor = Instant.parse("2026-11-30T10:00:00Z");
        String nextUrl = BASE + "/me/player/recently-played?before=1764496900000&limit=50";

        server.expect(requestTo(BASE + "/me/player/recently-played?limit=50&after=" + cursor.toEpochMilli()))
                .andRespond(withSuccess(
                        "{\"items\":[{\"played_at\":\"2026-11-30T10:05:00Z\"}],\"next\":\"" + nextUrl + "\"}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(nextUrl))
                .andRespond(withSuccess(
                        "{\"items\":[{\"played_at\":\"2026-11-30T10:01:00Z\"}],\"next\":null}",
                        MediaType.APPLICATION_JSON));

        List<JsonNode> items = client.fetchRecentlyPlayed("token-1", cursor, null);

        assertThat(items).hasSize(2);
        server.verify();
    }

    @Test
    void fetchRecentlyPlayedWithoutCursorAsksForTheLatest50() {
        server.expect(requestTo(BASE + "/me/player/recently-played?limit=50"))
                .andRespond(withSuccess(EMPTY_PAGE, MediaType.APPLICATION_JSON));

        assertThat(client.fetchRecentlyPlayed("token-1", null, null)).isEmpty();
        server.verify();
    }

    @Test
    void retryAfterDefaultsToOneSecond() {
        assertThat(SpotifyApiClient.retryAfter(null)).isEqualTo(Duration.ofSeconds(1));
        assertThat(SpotifyApiClient.retryAfter("0")).isEqualTo(Duration.ofSeconds(1));
        assertThat(SpotifyApiClient.retryAfter("soon")).isEqualTo(Duration.ofSeconds(1));
        assertThat(SpotifyApiClient.retryAfter("5")).isEqualTo(Duration.ofSeconds(5));
    }
}
