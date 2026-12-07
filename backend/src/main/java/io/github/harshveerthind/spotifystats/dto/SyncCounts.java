package io.github.harshveerthind.spotifystats.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** What one ingest run changed. */
public record SyncCounts(
        @JsonProperty("new_plays") int newPlays,
        @JsonProperty("new_artists") int newArtists,
        @JsonProperty("new_tracks") int newTracks,
        @JsonProperty("updated_elapsed") int updatedElapsed) {

    public static SyncCounts none() {
        return new SyncCounts(0, 0, 0, 0);
    }
}
