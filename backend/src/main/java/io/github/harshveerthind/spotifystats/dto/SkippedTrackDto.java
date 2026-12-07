package io.github.harshveerthind.spotifystats.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record SkippedTrackDto(
        @JsonProperty("track_id") String trackId,
        String title,
        String artist,
        long plays,
        long skips,
        @JsonProperty("skip_rate") double skipRate,
        long minutes) {
}
