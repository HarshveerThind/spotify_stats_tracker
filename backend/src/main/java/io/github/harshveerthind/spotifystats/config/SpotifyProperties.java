package io.github.harshveerthind.spotifystats.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param apiBaseUrl base URL of the Spotify Web API, for example https://api.spotify.com/v1
 */
@ConfigurationProperties(prefix = "spotify")
public record SpotifyProperties(String apiBaseUrl) {
}
