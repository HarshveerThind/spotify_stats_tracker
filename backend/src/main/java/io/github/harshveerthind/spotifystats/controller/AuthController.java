package io.github.harshveerthind.spotifystats.controller;

import io.github.harshveerthind.spotifystats.dto.ErrorResponse;
import io.github.harshveerthind.spotifystats.dto.RefreshTokenResponse;
import io.github.harshveerthind.spotifystats.service.SessionTokenService;
import io.github.harshveerthind.spotifystats.service.SessionTokenService.RefreshOutcome;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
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
