package io.github.harshveerthind.spotifystats.client;

/**
 * Result of exchanging a refresh token for a new access token.
 * Spotify sometimes rotates the refresh token, in which case refreshToken is not null
 * and has to be saved in place of the old one.
 */
public record MintedToken(String accessToken, long expiresInSeconds, String refreshToken) {
}
