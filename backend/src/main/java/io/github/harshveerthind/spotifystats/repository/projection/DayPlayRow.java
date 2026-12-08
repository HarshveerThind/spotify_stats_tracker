package io.github.harshveerthind.spotifystats.repository.projection;

import java.time.Instant;

/** One captured play with the ids needed to group a day's listening by track and artist. */
public record DayPlayRow(
        Instant playedAt,
        Integer elapsedMs,
        Boolean skipped,
        String trackId,
        String title,
        String artistId,
        String artist,
        String albumName) {
}
