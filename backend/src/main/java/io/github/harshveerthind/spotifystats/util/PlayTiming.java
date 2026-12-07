package io.github.harshveerthind.spotifystats.util;

import java.time.Duration;
import java.time.Instant;

/**
 * Spotify only tells us when a track started, not how long it was played.
 * We infer listening time from the gap until the next play.
 */
public final class PlayTiming {

    /** Anything shorter than 30 seconds counts as a skip. */
    public static final int MIN_LISTEN_MS = 30_000;

    /** Listening to less than a quarter of the track also counts as a skip. */
    public static final double MIN_LISTEN_FRACTION = 0.25;

    private PlayTiming() {
    }

    /**
     * Time actually listened: the gap until the next play, capped at the track length.
     * A negative gap (clock weirdness) is treated as zero.
     */
    public static int elapsedMs(Instant playedAt, Instant nextPlayedAt, int durationMs) {
        long gapMs = Math.max(Duration.between(playedAt, nextPlayedAt).toMillis(), 0);
        return (int) Math.min(gapMs, durationMs);
    }

    public static boolean isSkip(long elapsedMs, long durationMs) {
        return elapsedMs < MIN_LISTEN_MS || elapsedMs < MIN_LISTEN_FRACTION * durationMs;
    }
}
