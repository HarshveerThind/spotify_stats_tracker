package io.github.harshveerthind.spotifystats.service;

import io.github.harshveerthind.spotifystats.IntegrationTestBase;
import io.github.harshveerthind.spotifystats.entity.Artist;
import io.github.harshveerthind.spotifystats.entity.DailyTotal;
import io.github.harshveerthind.spotifystats.entity.DailyTotalId;
import io.github.harshveerthind.spotifystats.entity.Play;
import io.github.harshveerthind.spotifystats.entity.Track;
import io.github.harshveerthind.spotifystats.entity.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RollupServiceTest extends IntegrationTestBase {

    private static final String USER = "user-1";
    private static final Instant DAY = Instant.parse("2026-11-30T00:00:00Z");

    @Autowired
    private RollupService rollupService;

    private Track trackOne;
    private Track trackTwo;

    @BeforeEach
    void seed() {
        userRepository.save(new UserInfo(USER, "refresh-token"));
        Artist artistOne = artistRepository.save(new Artist("artist-1", "Artist One"));
        Artist artistTwo = artistRepository.save(new Artist("artist-2", "Artist Two"));
        trackOne = trackRepository.save(new Track("track-1", artistOne, "Song One", "Album", 200_000));
        trackTwo = trackRepository.save(new Track("track-2", artistTwo, "Song Two", "Album", 180_000));

        // Nov 30: track-1 twice (2 min + 1 min), track-2 once as a 20s skip, then an unfinished play
        savePlay(trackOne, "2026-11-30T08:00:00Z", 120_000, false);
        savePlay(trackOne, "2026-11-30T09:00:00Z", 60_000, false);
        savePlay(trackTwo, "2026-11-30T10:00:00Z", 20_000, true);
        savePlay(trackTwo, "2026-11-30T23:59:00Z", null, null);
        // Next day, must not be counted
        savePlay(trackTwo, "2026-12-01T00:00:00Z", 180_000, false);
    }

    @Test
    void buildsTheDailyRowFromThatDaysPlays() {
        int written = rollupService.rollupDays(USER, List.of(DAY));

        assertThat(written).isEqualTo(1);
        DailyTotal row = dailyTotalRepository.findById(new DailyTotalId(USER, DAY)).orElseThrow();
        // 120s + 60s + 20s = 200s = 3 full minutes
        assertThat(row.getMinutesListened()).isEqualTo(3);
        // 4 plays of 2 distinct tracks
        assertThat(row.getRepeats()).isEqualTo(2);
        assertThat(row.getSkips()).isEqualTo(1);
        assertThat(row.getTopTrackId()).isEqualTo("track-1");
        assertThat(row.getTopArtistId()).isEqualTo("artist-1");
    }

    @Test
    void runningAgainUpdatesTheSameRow() {
        rollupService.rollupDays(USER, List.of(DAY));
        savePlay(trackTwo, "2026-11-30T12:00:00Z", 180_000, false);

        rollupService.rollupDays(USER, List.of(DAY));

        assertThat(dailyTotalRepository.count()).isEqualTo(1);
        DailyTotal row = dailyTotalRepository.findById(new DailyTotalId(USER, DAY)).orElseThrow();
        // 200s + 180s = 380s = 6 minutes, and track-2 (200s total) now beats track-1 (180s)
        assertThat(row.getMinutesListened()).isEqualTo(6);
        assertThat(row.getTopTrackId()).isEqualTo("track-2");
        assertThat(row.getTopArtistId()).isEqualTo("artist-2");
    }

    @Test
    void dayWithoutPlaysGetsAnEmptyRow() {
        Instant emptyDay = Instant.parse("2026-11-01T00:00:00Z");

        rollupService.rollupDays(USER, List.of(emptyDay));

        DailyTotal row = dailyTotalRepository.findById(new DailyTotalId(USER, emptyDay)).orElseThrow();
        assertThat(row.getMinutesListened()).isZero();
        assertThat(row.getTopTrackId()).isNull();
        assertThat(row.getTopArtistId()).isNull();
    }

    private void savePlay(Track track, String playedAt, Integer elapsedMs, Boolean skipped) {
        Play play = new Play(USER, track, Instant.parse(playedAt));
        play.recordListening(elapsedMs, skipped);
        playRepository.save(play);
    }
}
