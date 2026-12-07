package io.github.harshveerthind.spotifystats.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.harshveerthind.spotifystats.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Set;

/** Turns a failed /callback into the same 400 JSON errors the Flask app returned. */
@Component
public class OAuth2LoginFailureHandler implements AuthenticationFailureHandler {

    /**
     * Spring Security error codes that mean the callback was missing code/state,
     * or the state did not match the one saved in the session.
     */
    private static final Set<String> STATE_ERRORS = Set.of(
            "invalid_request", "invalid_state_parameter", "authorization_request_not_found");

    private final ObjectMapper objectMapper;

    public OAuth2LoginFailureHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        String code = exception instanceof OAuth2AuthenticationException oauth
                ? oauth.getError().getErrorCode()
                : "login_failed";

        ErrorResponse body;
        if (STATE_ERRORS.contains(code)) {
            body = new ErrorResponse("invalid_state");
        } else if ("access_denied".equals(code)) {
            body = new ErrorResponse("access_denied");
        } else {
            body = new ErrorResponse("token_exchange_failed", exception.getMessage());
        }

        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
