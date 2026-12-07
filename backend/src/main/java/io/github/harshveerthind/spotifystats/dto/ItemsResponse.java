package io.github.harshveerthind.spotifystats.dto;

import java.util.List;

/** Wraps a list as {"items": [...]}, like the Flask endpoints. */
public record ItemsResponse<T>(List<T> items) {
}
