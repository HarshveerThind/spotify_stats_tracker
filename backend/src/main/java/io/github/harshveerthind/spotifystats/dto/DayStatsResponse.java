package io.github.harshveerthind.spotifystats.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** Response of GET /api/day: one calendar day of captured listening in the requested time zone. */
public record DayStatsResponse(
        String date,
        String timezone,
        Totals totals,
        @JsonProperty("previous_day") PreviousDay previousDay,
        @JsonProperty("first_play") String firstPlay,
        @JsonProperty("last_play") String lastPlay,
        List<Hour> hours,
        @JsonProperty("top_tracks") List<TopTrack> topTracks,
        @JsonProperty("top_artists") List<TopArtist> topArtists,
        List<RecentPlayDto> plays) {

    public record Totals(
            @JsonProperty("minutes_listened") long minutesListened,
            long plays,
            long skips,
            long repeats,
            @JsonProperty("distinct_tracks") long distinctTracks,
            @JsonProperty("distinct_artists") long distinctArtists) {
    }

    public record PreviousDay(String date, @JsonProperty("minutes_listened") long minutesListened, long plays) {
    }

    /** Hour of day 0-23 in the requested zone. */
    public record Hour(int hour, long plays, long minutes) {
    }

    public record TopTrack(@JsonProperty("track_id") String trackId, String title, String artist,
                           long plays, long minutes) {
    }

    public record TopArtist(@JsonProperty("artist_id") String artistId, String name, long plays, long minutes) {
    }
}
