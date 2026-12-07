package io.github.harshveerthind.spotifystats.dto;

import java.util.List;

/** Spotify affinity rankings, independent of the locally captured play history. */
public record TopItemsResponse(List<Item> items, String type, String timeRange) {
    public record Item(String id, String name, String artists, String album, String imageUrl,
                       String spotifyUrl, Integer durationMs, List<String> genres) {
    }
}
