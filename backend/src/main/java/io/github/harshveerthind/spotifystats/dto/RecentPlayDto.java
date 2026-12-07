package io.github.harshveerthind.spotifystats.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** elapsed_ms and is_skip are null for the newest play until the next play arrives. */
public record RecentPlayDto(
        @JsonProperty("played_at") String playedAt,
        @JsonProperty("elapsed_ms") Integer elapsedMs,
        @JsonProperty("is_skip") Boolean skip,
        String title,
        String artist,
        String album) {
}
