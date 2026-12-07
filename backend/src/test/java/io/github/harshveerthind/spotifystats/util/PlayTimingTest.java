package io.github.harshveerthind.spotifystats.util;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class PlayTimingTest {

    private static final Instant T0 = Instant.parse("2026-11-30T10:00:00Z");

    @Test
    void underThirtySecondsIsASkip() {
        assertThat(PlayTiming.isSkip(29_999, 100_000)).isTrue();
    }

    @Test
    void underAQuarterOfTheTrackIsASkip() {
        // 40s is over 30s but under 25% of a 200s track (50s)
        assertThat(PlayTiming.isSkip(40_000, 200_000)).isTrue();
    }

    @Test
    void thirtySecondsOfAShortTrackIsNotASkip() {
        // 25% of 100s is 25s, and 30s is not under 30s
        assertThat(PlayTiming.isSkip(30_000, 100_000)).isFalse();
    }

    @Test
    void exactlyAQuarterIsNotASkip() {
        assertThat(PlayTiming.isSkip(50_000, 200_000)).isFalse();
    }

    @Test
    void elapsedIsTheGapUntilTheNextPlay() {
        assertThat(PlayTiming.elapsedMs(T0, T0.plusSeconds(90), 200_000)).isEqualTo(90_000);
    }

    @Test
    void elapsedIsCappedAtTheTrackLength() {
        assertThat(PlayTiming.elapsedMs(T0, T0.plusSeconds(600), 180_000)).isEqualTo(180_000);
    }

    @Test
    void negativeGapCountsAsZero() {
        assertThat(PlayTiming.elapsedMs(T0, T0.minusSeconds(5), 180_000)).isZero();
    }
}
