package io.github.harshveerthind.spotifystats.service;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.harshveerthind.spotifystats.client.SpotifyApiClient;
import io.github.harshveerthind.spotifystats.client.TokenRefresher;
import io.github.harshveerthind.spotifystats.dto.TopItemsResponse;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class TopItemsService {
    private static final Set<String> TYPES = Set.of("tracks", "artists");
    private static final Set<String> RANGES = Set.of("short_term", "medium_term", "long_term");
    private final SpotifyApiClient spotify;

    public TopItemsService(SpotifyApiClient spotify) {
        this.spotify = spotify;
    }

    public static void validate(String type, String timeRange, int limit) {
        if (!TYPES.contains(type)) {
            throw new IllegalArgumentException("type must be tracks or artists");
        }
        if (!RANGES.contains(timeRange)) {
            throw new IllegalArgumentException("time_range must be short_term, medium_term or long_term");
        }
        if (limit < 1 || limit > 50) {
            throw new IllegalArgumentException("limit must be between 1 and 50");
        }
    }

    public TopItemsResponse top(String type, String timeRange, int limit, String accessToken, TokenRefresher refresher) {
        validate(type, timeRange, limit);
        JsonNode response = spotify.get("me/top/" + type, accessToken,
                Map.of("time_range", timeRange, "limit", limit), refresher);
        List<TopItemsResponse.Item> items = new ArrayList<>();
        for (JsonNode item : response.path("items")) {
            if (item.isNull() || item.isMissingNode()) continue;
            boolean track = "tracks".equals(type);
            JsonNode artwork = track ? item.path("album") : item;
            List<String> artists = new ArrayList<>();
            item.path("artists").forEach(artist -> artists.add(artist.path("name").asText("Unknown artist")));
            List<String> genres = new ArrayList<>();
            item.path("genres").forEach(genre -> {
                if (genre.isTextual()) genres.add(genre.asText());
            });
            items.add(new TopItemsResponse.Item(
                    item.path("id").asText(""), item.path("name").asText("Untitled"),
                    String.join(", ", artists), track ? item.path("album").path("name").asText("") : "",
                    nullableText(artwork.path("images").path(0).path("url")),
                    nullableText(item.path("external_urls").path("spotify")),
                    item.path("duration_ms").canConvertToInt() ? item.path("duration_ms").intValue() : null,
                    List.copyOf(genres)));
        }
        return new TopItemsResponse(List.copyOf(items), type, timeRange);
    }

    private static String nullableText(JsonNode value) {
        return value.isTextual() && !value.asText().isBlank() ? value.asText() : null;
    }
}
