package io.github.harshveerthind.spotifystats.client;

/**
 * Called when Spotify rejects an access token with 401.
 * Returns a fresh access token, or null if one could not be minted.
 */
@FunctionalInterface
public interface TokenRefresher {

    String refresh();
}
