package io.github.harshveerthind.spotifystats.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record HeatmapDayDto(
        String day,
        @JsonProperty("minutes_listened") Integer minutesListened,
        Integer repeats,
        Integer skips,
        @JsonProperty("top_track_id") String topTrackId,
        @JsonProperty("top_artist_id") String topArtistId,
        @JsonProperty("top_track_title") String topTrackTitle,
        @JsonProperty("top_artist_name") String topArtistName) {
}
