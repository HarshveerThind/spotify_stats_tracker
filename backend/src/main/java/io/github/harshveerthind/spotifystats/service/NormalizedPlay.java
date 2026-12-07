package io.github.harshveerthind.spotifystats.service;

import java.time.Instant;

/** One recently-played item from Spotify, flattened to the fields we store. */
public record NormalizedPlay(
        Instant playedAt,
        String trackId,
        String trackTitle,
        String albumName,
        int durationMs,
        String artistId,
        String artistName) {
}
