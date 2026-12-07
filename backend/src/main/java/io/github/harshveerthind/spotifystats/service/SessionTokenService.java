package io.github.harshveerthind.spotifystats.service;

import io.github.harshveerthind.spotifystats.client.MintedToken;
import io.github.harshveerthind.spotifystats.client.SpotifyAuthClient;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Keeps the short-lived Spotify access token in the HTTP session (never in the database),
 * and mints a new one from the stored refresh token when it expires.
 */
@Service
public class SessionTokenService {

    static final String ACCESS_TOKEN = "access_token";
    static final String EXPIRES_AT = "expires_at";

    /** Treat the token as expired a little early so it does not die halfway through a sync. */
    private static final Duration EXPIRY_BUFFER = Duration.ofSeconds(30);

    private final UserService userService;
    private final SpotifyAuthClient authClient;
    private final Clock clock;

    public SessionTokenService(UserService userService, SpotifyAuthClient authClient, Clock clock) {
        this.userService = userService;
        this.authClient = authClient;
        this.clock = clock;
    }

    public void store(HttpSession session, String accessToken, Instant expiresAt) {
        session.setAttribute(ACCESS_TOKEN, accessToken);
        session.setAttribute(EXPIRES_AT, expiresAt);
    }

    /** A valid access token for this session, refreshing it first if it has expired. */
    public Optional<String> currentToken(HttpSession session, String userId) {
        String token = (String) session.getAttribute(ACCESS_TOKEN);
        if (token != null && !isExpired(session)) {
            return Optional.of(token);
        }
        return Optional.ofNullable(refresh(session, userId).accessToken());
    }

    /** Always mints a new access token from the user's stored refresh token. */
    public RefreshOutcome refresh(HttpSession session, String userId) {
        Optional<String> refreshToken = userService.findRefreshToken(userId);
        if (refreshToken.isEmpty()) {
            return RefreshOutcome.failed(RefreshOutcome.Status.NO_REFRESH_TOKEN);
        }

        Optional<MintedToken> minted = authClient.mintAccessToken(refreshToken.get());
        if (minted.isEmpty()) {
            return RefreshOutcome.failed(RefreshOutcome.Status.REFRESH_FAILED);
        }

        MintedToken token = minted.get();
        store(session, token.accessToken(), clock.instant().plusSeconds(token.expiresInSeconds()));
        if (token.refreshToken() != null) {
            userService.updateRefreshToken(userId, token.refreshToken());
        }
        return new RefreshOutcome(RefreshOutcome.Status.OK, token.accessToken(), token.expiresInSeconds());
    }

    private boolean isExpired(HttpSession session) {
        Instant expiresAt = (Instant) session.getAttribute(EXPIRES_AT);
        return expiresAt == null || !clock.instant().isBefore(expiresAt.minus(EXPIRY_BUFFER));
    }

    public record RefreshOutcome(Status status, String accessToken, long expiresInSeconds) {

        public enum Status { OK, NO_REFRESH_TOKEN, REFRESH_FAILED }

        static RefreshOutcome failed(Status status) {
            return new RefreshOutcome(status, null, 0);
        }
    }
}
