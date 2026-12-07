package io.github.harshveerthind.spotifystats.controller;

import io.github.harshveerthind.spotifystats.dto.ErrorResponse;
import io.github.harshveerthind.spotifystats.dto.RefreshTokenResponse;
import io.github.harshveerthind.spotifystats.client.SpotifyProfile;
import io.github.harshveerthind.spotifystats.service.SessionTokenService;
import io.github.harshveerthind.spotifystats.service.SessionTokenService.RefreshOutcome;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/**
 * /callback is not here: Spring Security's OAuth2 login filter handles it (see SecurityConfig).
 */
@RestController
public class AuthController {

    private static final URI SPOTIFY_AUTHORIZATION = URI.create("/oauth2/authorization/spotify");

    private final SessionTokenService sessionTokens;

    public AuthController(SessionTokenService sessionTokens) {
        this.sessionTokens = sessionTokens;
    }

    /** Starts the Spotify login. Spring Security builds the authorize URL and the state value. */
    @GetMapping("/login")
    public ResponseEntity<Void> login() {
        return ResponseEntity.status(HttpStatus.FOUND).location(SPOTIFY_AUTHORIZATION).build();
    }

    @GetMapping("/api/csrf")
    public CsrfToken csrf(CsrfToken token) {
        return token;
    }

    @GetMapping("/api/me")
    public ProfileResponse me(@AuthenticationPrincipal OAuth2User user) {
        SpotifyProfile profile = SpotifyProfile.from(user);
        String displayName = profile.displayName() == null || profile.displayName().isBlank()
                ? profile.id() : profile.displayName();
        return new ProfileResponse(profile.id(), displayName, profile.profileImage(),
                "https://open.spotify.com/user/" + profile.id());
    }

    public record ProfileResponse(String id, String displayName, String imageUrl, String spotifyUrl) {
    }

    /** Mints a new access token for the session from the stored refresh token. */
    @PostMapping("/refresh-token")
    public ResponseEntity<?> refreshToken(Authentication authentication, HttpSession session) {
        RefreshOutcome outcome = sessionTokens.refresh(session, authentication.getName());
        return switch (outcome.status()) {
            case OK -> ResponseEntity.ok(new RefreshTokenResponse(true, outcome.expiresInSeconds()));
            case NO_REFRESH_TOKEN -> ResponseEntity.badRequest().body(new ErrorResponse("no_refresh_token"));
            case REFRESH_FAILED -> ResponseEntity.badRequest().body(new ErrorResponse("refresh_failed"));
        };
    }
}
