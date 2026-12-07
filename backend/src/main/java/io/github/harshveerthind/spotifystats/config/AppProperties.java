package io.github.harshveerthind.spotifystats.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param frontendUrl where the React app runs; used for CORS and the redirect after login
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(String frontendUrl) {
}
