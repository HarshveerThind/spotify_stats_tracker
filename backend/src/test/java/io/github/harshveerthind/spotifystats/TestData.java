package io.github.harshveerthind.spotifystats;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.time.Instant;

/** Builders for fake Spotify API payloads. */
public final class TestData {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private TestData() {
    }

    /** One item of the /me/player/recently-played response. */
    public static JsonNode recentlyPlayedItem(Instant playedAt, String trackId, String title, int durationMs,
                                              String artistId, String artistName) {
        ObjectNode item = MAPPER.createObjectNode();
        item.put("played_at", playedAt.toString());
        ObjectNode track = item.putObject("track");
        track.put("type", "track");
        track.put("id", trackId);
        track.put("name", title);
        track.put("duration_ms", durationMs);
        track.putObject("album").put("name", "Album of " + title);
        ObjectNode artist = track.putArray("artists").addObject();
        artist.put("id", artistId);
        artist.put("name", artistName);
        return item;
    }

    /** A podcast episode, which the ingest should ignore. */
    public static JsonNode episodeItem(Instant playedAt) {
        ObjectNode item = MAPPER.createObjectNode();
        item.put("played_at", playedAt.toString());
        ObjectNode episode = item.putObject("track");
        episode.put("type", "episode");
        episode.put("id", "episode-1");
        episode.put("name", "Some podcast");
        episode.put("duration_ms", 1_800_000);
        return item;
    }
}
