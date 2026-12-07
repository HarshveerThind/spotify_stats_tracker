package io.github.harshveerthind.spotifystats.security;

import io.github.harshveerthind.spotifystats.client.SpotifyProfile;
import io.github.harshveerthind.spotifystats.config.AppProperties;
import io.github.harshveerthind.spotifystats.service.SessionTokenService;
import io.github.harshveerthind.spotifystats.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;

/**
 * Runs after Spotify login succeeds (Spring Security already validated state, exchanged the code and loaded /v1/me).
 * Saves the user with their refresh token, keeps the access token in the session, then sends the browser to the frontend.
 */
@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private static final long DEFAULT_EXPIRES_IN_SECONDS = 3600;

    private final OAuth2AuthorizedClientRepository authorizedClientRepository;
    private final UserService userService;
    private final SessionTokenService sessionTokens;
    private final AppProperties appProperties;
    private final Clock clock;

    public OAuth2LoginSuccessHandler(OAuth2AuthorizedClientRepository authorizedClientRepository,
                                     UserService userService,
                                     SessionTokenService sessionTokens,
                                     AppProperties appProperties,
                                     Clock clock) {
        this.authorizedClientRepository = authorizedClientRepository;
        this.userService = userService;
        this.sessionTokens = sessionTokens;
        this.appProperties = appProperties;
        this.clock = clock;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        OAuth2AuthenticationToken oauth = (OAuth2AuthenticationToken) authentication;
        String registrationId = oauth.getAuthorizedClientRegistrationId();
        OAuth2AuthorizedClient client = authorizedClientRepository.loadAuthorizedClient(registrationId, oauth, request);
        if (client == null) {
            throw new IllegalStateException("No authorized client found after Spotify login");
        }

        String refreshToken = client.getRefreshToken() == null ? null : client.getRefreshToken().getTokenValue();
        userService.upsertFromLogin(SpotifyProfile.from(oauth.getPrincipal()), refreshToken);

        OAuth2AccessToken accessToken = client.getAccessToken();
        Instant expiresAt = accessToken.getExpiresAt() != null
                ? accessToken.getExpiresAt()
                : clock.instant().plusSeconds(DEFAULT_EXPIRES_IN_SECONDS);
        sessionTokens.store(request.getSession(), accessToken.getTokenValue(), expiresAt);

        // The tokens now live in our own session attributes and the database, so drop Spring's copy
        authorizedClientRepository.removeAuthorizedClient(registrationId, oauth, request, response);

        response.sendRedirect(appProperties.frontendUrl());
    }
}
