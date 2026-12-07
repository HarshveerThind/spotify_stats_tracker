package io.github.harshveerthind.spotifystats.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record MostSkippedResponse(
        @JsonProperty("window_days") int windowDays,
        List<SkippedTrackDto> items) {
}
