package io.github.harshveerthind.spotifystats.repository.projection;

import java.time.Instant;

public record RecentPlayRow(
        Instant playedAt,
        Integer elapsedMs,
        Boolean skipped,
        String title,
        String artist,
        String albumName) {
}
