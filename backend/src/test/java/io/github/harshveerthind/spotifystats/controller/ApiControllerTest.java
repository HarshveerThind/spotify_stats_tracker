package io.github.harshveerthind.spotifystats.controller;

import io.github.harshveerthind.spotifystats.IntegrationTestBase;
import io.github.harshveerthind.spotifystats.client.MintedToken;
import io.github.harshveerthind.spotifystats.entity.Artist;
import io.github.harshveerthind.spotifystats.entity.DailyTotal;
import io.github.harshveerthind.spotifystats.entity.DailyTotalId;
import io.github.harshveerthind.spotifystats.entity.Play;
import io.github.harshveerthind.spotifystats.entity.Track;
import io.github.harshveerthind.spotifystats.entity.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static io.github.harshveerthind.spotifystats.TestData.recentlyPlayedItem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApiControllerTest extends IntegrationTestBase {

    private static final String USER = "user-1";

    @Autowired
    private MockMvc mvc;

    private Track songOne;
    private Track songTwo;

    @BeforeEach
    void seedCatalog() {
        userRepository.save(new UserInfo(USER, "refresh-token"));
        Artist artistOne = artistRepository.save(new Artist("artist-1", "Artist One"));
        Artist artistTwo = artistRepository.save(new Artist("artist-2", "Artist Two"));
        songOne = trackRepository.save(new Track("track-1", artistOne, "Song One", "Album One", 200_000));
        songTwo = trackRepository.save(new Track("track-2", artistTwo, "Song Two", "Album Two", 180_000));
    }

    /** Simulates a session that went through the Spotify login. */
    private static RequestPostProcessor loggedIn() {
        return oauth2Login().oauth2User(new DefaultOAuth2User(
                AuthorityUtils.createAuthorityList("OAUTH2_USER"), Map.of("id", USER), "id"));
    }

    // ---- public endpoints ----

    @Test
    void healthCheck() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"ok\":true,\"message\":\"Backend up\"}", true));
    }

    @Test
    void loginRedirectsIntoTheSpotifyAuthorizationFlow() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/oauth2/authorization/spotify"));
    }

    @Test
    void authorizationRedirectGoesToSpotifyWithOurClientIdAndCallback() throws Exception {
        mvc.perform(get("/oauth2/authorization/spotify"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", startsWith("https://accounts.spotify.com/authorize")))
                .andExpect(header().string("Location", containsString("client_id=test-client-id")))
                .andExpect(header().string("Location", containsString("state=")))
                .andExpect(header().string("Location", containsString("user-read-recently-played")))
                .andExpect(header().string("Location", containsString("callback")));
    }

    @Test
    void callbackWithoutStateIsRejected() throws Exception {
        mvc.perform(get("/callback"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_state"));
    }

    // ---- 401 handling ----

    @Test
    void apiCallsWithoutLoginGet401Json() throws Exception {
        for (String path : List.of("/api/recent", "/api/summary/last30", "/api/heatmap", "/api/most-skipped")) {
            mvc.perform(get(path))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().json("{\"error\":\"unauthorized\"}", true));
        }
        mvc.perform(post("/sync-recent"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("unauthorized"));
        mvc.perform(post("/refresh-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void csvExportWithoutLoginGetsPlainText401() throws Exception {
        mvc.perform(get("/api/export/last30.csv"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string("unauthorized\n"));
    }

    // ---- authenticated endpoints ----

    @Test
    void recentReturnsNewestFirstWithFlaskFieldNames() throws Exception {
        savePlay(songOne, Instant.parse("2026-11-30T10:00:00Z"), 40_000, true);
        savePlay(songTwo, Instant.parse("2026-11-30T10:05:00.678Z"), null, null);

        mvc.perform(get("/api/recent").with(loggedIn()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].played_at").value("2026-11-30T10:05:00.678000+00:00"))
                .andExpect(jsonPath("$.items[0].elapsed_ms").value(nullValue()))
                .andExpect(jsonPath("$.items[0].is_skip").value(nullValue()))
                .andExpect(jsonPath("$.items[0].title").value("Song Two"))
                .andExpect(jsonPath("$.items[0].artist").value("Artist Two"))
                .andExpect(jsonPath("$.items[0].album").value("Album Two"))
                .andExpect(jsonPath("$.items[1].played_at").value("2026-11-30T10:00:00+00:00"))
                .andExpect(jsonPath("$.items[1].elapsed_ms").value(40_000))
                .andExpect(jsonPath("$.items[1].is_skip").value(true));
    }

    @Test
    void summaryLast30HasTotalsAndTopLists() throws Exception {
        Instant recent = Instant.now().minus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        savePlay(songOne, recent, 120_000, false);
        savePlay(songOne, recent.plusSeconds(600), 120_000, false);
        savePlay(songTwo, recent.plusSeconds(1200), 20_000, true);
        // Older than 30 days, must be ignored
        savePlay(songTwo, Instant.now().minus(40, ChronoUnit.DAYS), 180_000, false);

        mvc.perform(get("/api/summary/last30").with(loggedIn()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.window.start").isString())
                .andExpect(jsonPath("$.window.end").isString())
                .andExpect(jsonPath("$.totals.minutes_listened").value(4))
                .andExpect(jsonPath("$.totals.plays").value(3))
                .andExpect(jsonPath("$.totals.skips").value(1))
                .andExpect(jsonPath("$.totals.repeats").value(1))
                .andExpect(jsonPath("$.top_tracks[0].track_id").value("track-1"))
                .andExpect(jsonPath("$.top_tracks[0].title").value("Song One"))
                .andExpect(jsonPath("$.top_tracks[0].minutes").value(4))
                .andExpect(jsonPath("$.top_artists[0].artist_id").value("artist-1"))
                .andExpect(jsonPath("$.top_artists[0].name").value("Artist One"));
    }

    @Test
    void mostSkippedRanksBySkipsAndUsesTheWindow() throws Exception {
        Instant recent = Instant.now().minus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        savePlay(songTwo, recent, 10_000, true);
        savePlay(songTwo, recent.plusSeconds(60), 180_000, false);
        savePlay(songOne, recent.plusSeconds(400), 200_000, false);

        mvc.perform(get("/api/most-skipped").param("window", "7d").with(loggedIn()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.window_days").value(7))
                .andExpect(jsonPath("$.items[0].track_id").value("track-2"))
                .andExpect(jsonPath("$.items[0].plays").value(2))
                .andExpect(jsonPath("$.items[0].skips").value(1))
                .andExpect(jsonPath("$.items[0].skip_rate").value(0.5))
                .andExpect(jsonPath("$.items[0].minutes").value(3))
                .andExpect(jsonPath("$.items[1].track_id").value("track-1"))
                .andExpect(jsonPath("$.items[1].skip_rate").value(0.0));
    }

    @Test
    void heatmapReturnsDailyRowsWithNames() throws Exception {
        Instant day = Instant.parse("2026-11-30T00:00:00Z");
        DailyTotal row = new DailyTotal(new DailyTotalId(USER, day));
        row.update(42, "track-1", "artist-1", 3, 2);
        dailyTotalRepository.save(row);

        mvc.perform(get("/api/heatmap").param("start", "2026-11-29").param("end", "2026-11-30").with(loggedIn()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].day").value("2026-11-30T00:00:00+00:00"))
                .andExpect(jsonPath("$.items[0].minutes_listened").value(42))
                .andExpect(jsonPath("$.items[0].repeats").value(3))
                .andExpect(jsonPath("$.items[0].skips").value(2))
                .andExpect(jsonPath("$.items[0].top_track_title").value("Song One"))
                .andExpect(jsonPath("$.items[0].top_artist_name").value("Artist One"));
    }

    @Test
    void heatmapWithABadDateIs400() throws Exception {
        mvc.perform(get("/api/heatmap").param("start", "yesterday").with(loggedIn()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_date"));
    }

    @Test
    void csvExportHasHeaderAndRows() throws Exception {
        Instant day = Instant.now().truncatedTo(ChronoUnit.DAYS);
        DailyTotal row = new DailyTotal(new DailyTotalId(USER, day));
        row.update(42, "track-1", "artist-1", 3, 2);
        dailyTotalRepository.save(row);

        String csv = mvc.perform(get("/api/export/last30.csv").with(loggedIn()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=last30.csv"))
                .andExpect(header().string("Content-Type", startsWith("text/csv")))
                .andReturn().getResponse().getContentAsString();

        String expectedDay = day.toString().substring(0, 10);
        assertThat(csv).isEqualTo(
                "day,minutes_listened,repeats,skips,top_track_title,top_artist_name\r\n"
                        + expectedDay + ",42,3,2,Song One,Artist One\r\n");
    }

    @Test
    void refreshTokenMintsANewTokenAndSavesARotatedRefreshToken() throws Exception {
        when(spotifyAuthClient.mintAccessToken("refresh-token"))
                .thenReturn(Optional.of(new MintedToken("new-access", 3600, "rotated-refresh")));
        MockHttpSession session = new MockHttpSession();

        mvc.perform(post("/refresh-token").session(session).with(loggedIn()))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"ok\":true,\"expires_in\":3600}", true));

        assertThat(session.getAttribute("access_token")).isEqualTo("new-access");
        assertThat(userRepository.findById(USER).orElseThrow().getRefreshToken()).isEqualTo("rotated-refresh");
    }

    @Test
    void refreshTokenFailureIs400() throws Exception {
        when(spotifyAuthClient.mintAccessToken("refresh-token")).thenReturn(Optional.empty());

        mvc.perform(post("/refresh-token").with(loggedIn()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("refresh_failed"));
    }

    @Test
    void syncRecentUsesTheSessionTokenAndReturnsCounts() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("access_token", "session-access");
        session.setAttribute("expires_at", Instant.now().plusSeconds(3600));
        when(spotifyApiClient.fetchRecentlyPlayed(eq("session-access"), isNull(), any())).thenReturn(List.of(
                recentlyPlayedItem(Instant.parse("2026-11-30T10:01:00Z"), "track-2", "Song Two", 180_000,
                        "artist-2", "Artist Two"),
                recentlyPlayedItem(Instant.parse("2026-11-30T10:00:00Z"), "track-1", "Song One", 200_000,
                        "artist-1", "Artist One")));

        mvc.perform(post("/sync-recent").session(session).with(loggedIn()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.counts.new_plays").value(2))
                .andExpect(jsonPath("$.counts.new_artists").value(0))
                .andExpect(jsonPath("$.counts.new_tracks").value(0))
                .andExpect(jsonPath("$.counts.updated_elapsed").value(1))
                .andExpect(jsonPath("$.rollups.rows_written").value(1))
                .andExpect(jsonPath("$.touched_days[0]").value("2026-11-30T00:00:00+00:00"));
    }

    @Test
    void syncRecentWithoutAnyUsableTokenIs401() throws Exception {
        when(spotifyAuthClient.mintAccessToken("refresh-token")).thenReturn(Optional.empty());

        mvc.perform(post("/sync-recent").with(loggedIn()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("no_valid_token"));
    }

    @Test
    void corsPreflightFromTheFrontendIsAllowed() throws Exception {
        mvc.perform(options("/api/recent")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    private void savePlay(Track track, Instant playedAt, Integer elapsedMs, Boolean skipped) {
        Play play = new Play(USER, track, playedAt);
        play.recordListening(elapsedMs, skipped);
        playRepository.save(play);
    }
}
