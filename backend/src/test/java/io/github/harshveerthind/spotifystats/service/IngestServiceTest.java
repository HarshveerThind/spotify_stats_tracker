package io.github.harshveerthind.spotifystats.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.github.harshveerthind.spotifystats.IntegrationTestBase;
import io.github.harshveerthind.spotifystats.dto.SyncCounts;
import io.github.harshveerthind.spotifystats.entity.Play;
import io.github.harshveerthind.spotifystats.entity.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.List;

import static io.github.harshveerthind.spotifystats.TestData.episodeItem;
import static io.github.harshveerthind.spotifystats.TestData.recentlyPlayedItem;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IngestServiceTest extends IntegrationTestBase {

    private static final String USER = "user-1";
    private static final String TOKEN = "access-token";

    // Play A at 10:00, B 40s later, C (A again) 260s after B
    private static final Instant A_TIME = Instant.parse("2026-11-30T10:00:00Z");
    private static final Instant B_TIME = Instant.parse("2026-11-30T10:00:40Z");
    private static final Instant C_TIME = Instant.parse("2026-11-30T10:05:00Z");
    private static final Instant DAY = Instant.parse("2026-11-30T00:00:00Z");

    @Autowired
    private SyncService syncService;

    @Autowired
    private IngestService ingestService;

    @BeforeEach
    void createUser() {
        userRepository.save(new UserInfo(USER, "refresh-token"));
    }

    @Test
    void firstSyncStoresPlaysAndWorksOutListeningTimeAndSkips() {
        // Spotify returns newest first; the episode must be ignored
        stubSpotify(null, List.of(
                recentlyPlayedItem(C_TIME, "track-a", "Song A", 200_000, "artist-1", "Artist One"),
                episodeItem(Instant.parse("2026-11-30T10:02:00Z")),
                recentlyPlayedItem(B_TIME, "track-b", "Song B", 180_000, "artist-1", "Artist One"),
                recentlyPlayedItem(A_TIME, "track-a", "Song A", 200_000, "artist-1", "Artist One")));

        SyncResult result = syncService.sync(USER, TOKEN, null);

        assertThat(result.counts()).isEqualTo(new SyncCounts(3, 1, 2, 2));
        assertThat(result.touchedDays()).containsExactly(DAY);
        assertThat(result.rollupRowsWritten()).isEqualTo(1);

        // A: 40s gap, under a quarter of a 200s track -> skip
        assertPlay(A_TIME, 40_000, true);
        // B: 260s gap, capped at the 180s track length -> not a skip
        assertPlay(B_TIME, 180_000, false);
        // C: newest play, nothing after it yet
        assertPlay(C_TIME, null, null);

        assertThat(userRepository.findById(USER).orElseThrow().getLastRecentCursor()).isEqualTo(C_TIME);
    }

    @Test
    void overlappingPlaysAreNotInsertedTwice() {
        stubSpotify(null, List.of(
                recentlyPlayedItem(C_TIME, "track-a", "Song A", 200_000, "artist-1", "Artist One"),
                recentlyPlayedItem(B_TIME, "track-b", "Song B", 180_000, "artist-1", "Artist One"),
                recentlyPlayedItem(A_TIME, "track-a", "Song A", 200_000, "artist-1", "Artist One")));
        syncService.sync(USER, TOKEN, null);

        // Second batch repeats C and adds D, 10 seconds after C
        Instant dTime = C_TIME.plusSeconds(10);
        stubSpotify(C_TIME, List.of(
                recentlyPlayedItem(dTime, "track-b", "Song B", 180_000, "artist-1", "Artist One"),
                recentlyPlayedItem(C_TIME, "track-a", "Song A", 200_000, "artist-1", "Artist One")));

        SyncResult second = syncService.sync(USER, TOKEN, null);

        assertThat(second.counts()).isEqualTo(new SyncCounts(1, 0, 0, 1));
        assertThat(playRepository.count()).isEqualTo(4);
        // C now has a listening time: 10s -> skip
        assertPlay(C_TIME, 10_000, true);
        assertPlay(dTime, null, null);
        verify(spotifyApiClient).fetchRecentlyPlayed(eq(TOKEN), eq(C_TIME), any());
    }

    @Test
    void newestPlayFromThePreviousSyncIsFilledInByTheNextOne() {
        stubSpotify(null, List.of(
                recentlyPlayedItem(C_TIME, "track-a", "Song A", 200_000, "artist-1", "Artist One"),
                recentlyPlayedItem(B_TIME, "track-b", "Song B", 180_000, "artist-1", "Artist One"),
                recentlyPlayedItem(A_TIME, "track-a", "Song A", 200_000, "artist-1", "Artist One")));
        syncService.sync(USER, TOKEN, null);

        // Only a new play E, 4 minutes after C. C was left null by the first sync.
        Instant eTime = C_TIME.plusSeconds(240);
        stubSpotify(C_TIME, List.of(
                recentlyPlayedItem(eTime, "track-c", "Song C", 150_000, "artist-2", "Artist Two")));

        SyncResult second = syncService.sync(USER, TOKEN, null);

        assertThat(second.counts()).isEqualTo(new SyncCounts(1, 1, 1, 1));
        // 240s gap capped at the 200s track length -> not a skip
        assertPlay(C_TIME, 200_000, false);
        assertPlay(eTime, null, null);
        assertThat(userRepository.findById(USER).orElseThrow().getLastRecentCursor()).isEqualTo(eTime);
    }

    @Test
    void emptyResponseChangesNothing() {
        stubSpotify(null, List.of());

        SyncResult result = syncService.sync(USER, TOKEN, null);

        assertThat(result.counts()).isEqualTo(SyncCounts.none());
        assertThat(result.touchedDays()).isEmpty();
        assertThat(result.rollupRowsWritten()).isZero();
        assertThat(playRepository.count()).isZero();
    }

    @Test
    void normalizeSkipsLocalFilesWithoutASpotifyId() {
        JsonNode localFile = recentlyPlayedItem(A_TIME, "x", "Local song", 100_000, "y", "Someone");
        ((ObjectNode) localFile.get("track")).putNull("id");

        assertThat(IngestService.normalize(List.of(localFile))).isEmpty();
        assertThat(ingestService.persist(USER, List.of()).counts()).isEqualTo(SyncCounts.none());
    }

    private void stubSpotify(Instant expectedCursor, List<JsonNode> items) {
        if (expectedCursor == null) {
            when(spotifyApiClient.fetchRecentlyPlayed(eq(TOKEN), isNull(), any())).thenReturn(items);
        } else {
            when(spotifyApiClient.fetchRecentlyPlayed(eq(TOKEN), eq(expectedCursor), any())).thenReturn(items);
        }
    }

    private void assertPlay(Instant playedAt, Integer elapsedMs, Boolean skipped) {
        Play play = playRepository.findByUserIdAndPlayedAt(USER, playedAt).orElseThrow();
        assertThat(play.getElapsedMs()).as("elapsed_ms at %s", playedAt).isEqualTo(elapsedMs);
        assertThat(play.getSkipped()).as("is_skip at %s", playedAt).isEqualTo(skipped);
    }
}
