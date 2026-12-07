package io.github.harshveerthind.spotifystats.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.harshveerthind.spotifystats.config.SpotifyProperties;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Thin wrapper around the Spotify Web API with the same retry rules as the original Python sget():
 * <ul>
 *   <li>401: ask the refresher for a new access token and retry once</li>
 *   <li>429: wait for Retry-After seconds (at least 1) and retry once</li>
 *   <li>5xx or a network error: wait 1 second and retry once (one shared attempt for both)</li>
 *   <li>anything else: throw SpotifyApiException</li>
 * </ul>
 */
@Component
public class SpotifyApiClient {

    static final String RECENTLY_PLAYED_PATH = "me/player/recently-played";
    static final int MAX_LIMIT = 50;

    private static final Duration TRANSIENT_RETRY_DELAY = Duration.ofSeconds(1);

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String apiBaseUrl;
    private final Sleeper sleeper;

    public SpotifyApiClient(RestClient.Builder restClientBuilder, ObjectMapper objectMapper,
                            SpotifyProperties properties, Sleeper sleeper) {
        this.restClient = restClientBuilder.build();
        this.objectMapper = objectMapper;
        this.apiBaseUrl = stripTrailingSlash(properties.apiBaseUrl());
        this.sleeper = sleeper;
    }

    /**
     * Fetches the user's recently played items newer than {@code after}, following "next" links.
     * Items come back in Spotify's order (newest first).
     */
    public List<JsonNode> fetchRecentlyPlayed(String accessToken, Instant after, TokenRefresher refresher) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("limit", MAX_LIMIT);
        if (after != null) {
            params.put("after", after.toEpochMilli());
        }

        JsonNode page = get(RECENTLY_PLAYED_PATH, accessToken, params, refresher);
        List<JsonNode> items = new ArrayList<>();
        page.path("items").forEach(items::add);

        String next = textOrNull(page.get("next"));
        while (next != null) {
            JsonNode nextPage = get(next, accessToken, Map.of(), refresher);
            JsonNode pageItems = nextPage.path("items");
            if (pageItems.isEmpty()) {
                break;
            }
            pageItems.forEach(items::add);
            next = textOrNull(nextPage.get("next"));
        }
        return items;
    }

    /** GET a Spotify API path (like "me") or a full URL (like a "next" link) with retries. */
    public JsonNode get(String pathOrUrl, String accessToken, Map<String, ?> params, TokenRefresher refresher) {
        URI uri = buildUri(pathOrUrl, params);
        String token = accessToken;
        boolean triedRefresh = false;
        boolean triedTransient = false;
        boolean triedRateLimit = false;

        while (true) {
            RawResponse response;
            try {
                response = send(uri, token);
            } catch (ResourceAccessException e) {
                // Network problem: no response at all. Shares its single retry with 5xx errors.
                if (triedTransient) {
                    throw new SpotifyApiException("Spotify request failed: " + e.getMessage(), e);
                }
                triedTransient = true;
                pause(TRANSIENT_RETRY_DELAY);
                continue;
            }

            int status = response.status();
            if (status == 200) {
                return readJson(response.body());
            }

            if (status == 401 && !triedRefresh) {
                triedRefresh = true;
                String fresh = refresher == null ? null : refresher.refresh();
                if (fresh != null) {
                    token = fresh;
                    continue;
                }
                throw new SpotifyApiException(status, response.body());
            }

            if (status == 429 && !triedRateLimit) {
                triedRateLimit = true;
                pause(retryAfter(response.retryAfter()));
                continue;
            }

            if (status >= 500 && status < 600 && !triedTransient) {
                triedTransient = true;
                pause(TRANSIENT_RETRY_DELAY);
                continue;
            }

            throw new SpotifyApiException(status, response.body());
        }
    }

    private RawResponse send(URI uri, String token) {
        return restClient.get()
                .uri(uri)
                .headers(headers -> headers.setBearerAuth(token))
                .accept(MediaType.APPLICATION_JSON)
                // exchange() hands us every response, so we decide what to do with each status code
                .exchange((request, response) -> new RawResponse(
                        response.getStatusCode().value(),
                        response.getHeaders().getFirst("Retry-After"),
                        StreamUtils.copyToString(response.getBody(), StandardCharsets.UTF_8)));
    }

    private URI buildUri(String pathOrUrl, Map<String, ?> params) {
        if (pathOrUrl.startsWith("http")) {
            // Spotify "next" links already contain their own encoded query string
            return URI.create(pathOrUrl);
        }
        String path = pathOrUrl.startsWith("/") ? pathOrUrl.substring(1) : pathOrUrl;
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(apiBaseUrl + "/" + path);
        if (params != null) {
            params.forEach((name, value) -> builder.queryParam(name, value));
        }
        return builder.encode().build().toUri();
    }

    private JsonNode readJson(String body) {
        try {
            return objectMapper.readTree(body);
        } catch (JsonProcessingException e) {
            throw new SpotifyApiException("Spotify returned invalid JSON", e);
        }
    }

    private void pause(Duration duration) {
        try {
            sleeper.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SpotifyApiException("Interrupted while waiting to retry", e);
        }
    }

    static Duration retryAfter(String headerValue) {
        long seconds = 1;
        if (headerValue != null) {
            try {
                seconds = Long.parseLong(headerValue.strip());
            } catch (NumberFormatException ignored) {
                // keep the 1 second default
            }
        }
        return Duration.ofSeconds(Math.max(seconds, 1));
    }

    private static String textOrNull(JsonNode node) {
        return node == null || node.isNull() ? null : node.asText();
    }

    private static String stripTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private record RawResponse(int status, String retryAfter, String body) {
    }
}
