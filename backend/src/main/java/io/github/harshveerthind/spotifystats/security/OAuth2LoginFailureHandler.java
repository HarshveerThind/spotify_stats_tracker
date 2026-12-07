package io.github.harshveerthind.spotifystats.security;

import io.github.harshveerthind.spotifystats.config.AppProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.util.Set;

/** Returns to the dashboard with a safe, actionable error code after an OAuth failure. */
@Component
public class OAuth2LoginFailureHandler implements AuthenticationFailureHandler {

    /**
     * Spring Security error codes that mean the callback was missing code/state,
     * or the state did not match the one saved in the session.
     */
    private static final Set<String> STATE_ERRORS = Set.of(
            "invalid_request", "invalid_state_parameter", "authorization_request_not_found");

    private final AppProperties appProperties;

    public OAuth2LoginFailureHandler(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        String code = exception instanceof OAuth2AuthenticationException oauth
                ? oauth.getError().getErrorCode()
                : "login_failed";

        String error;
        if (STATE_ERRORS.contains(code)) {
            error = "invalid_state";
        } else if ("access_denied".equals(code)) {
            error = "access_denied";
        } else {
            error = "login_failed";
        }

        response.sendRedirect(UriComponentsBuilder.fromUriString(appProperties.frontendUrl())
                .queryParam("auth_error", error).build().toUriString());
    }
}
