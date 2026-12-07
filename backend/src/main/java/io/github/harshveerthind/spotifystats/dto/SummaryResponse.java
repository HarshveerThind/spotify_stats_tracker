package io.github.harshveerthind.spotifystats.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** Response of GET /api/summary/last30. */
public record SummaryResponse(
        Window window,
        Totals totals,
        @JsonProperty("top_tracks") List<TopTrack> topTracks,
        @JsonProperty("top_artists") List<TopArtist> topArtists) {

    public record Window(String start, String end) {
    }

    public record Totals(
            @JsonProperty("minutes_listened") long minutesListened,
            long plays,
            long skips,
            long repeats) {
    }

    public record TopTrack(@JsonProperty("track_id") String trackId, String title, long minutes) {
    }

    public record TopArtist(@JsonProperty("artist_id") String artistId, String name, long minutes) {
    }
}
