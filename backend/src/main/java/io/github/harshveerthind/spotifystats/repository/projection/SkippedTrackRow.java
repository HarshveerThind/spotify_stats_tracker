package io.github.harshveerthind.spotifystats.repository.projection;

public record SkippedTrackRow(
        String trackId,
        String title,
        String artist,
        Long plays,
        Long skips,
        Long totalMs) {
}
