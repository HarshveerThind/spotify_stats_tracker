package io.github.harshveerthind.spotifystats.client;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Optional;

/**
 * Exchanges a stored refresh token for a new access token at Spotify's token endpoint.
 * The client id, secret and token URL come from the same OAuth2 registration Spring Security uses for login.
 */
@Component
public class SpotifyAuthClient {

    private static final Logger log = LoggerFactory.getLogger(SpotifyAuthClient.class);
    private static final long DEFAULT_EXPIRES_IN_SECONDS = 3600;

    private final RestClient restClient;
    private final ClientRegistration registration;

    public SpotifyAuthClient(RestClient.Builder restClientBuilder, ClientRegistrationRepository registrations) {
        this.restClient = restClientBuilder.build();
        this.registration = registrations.findByRegistrationId("spotify");
    }

    /** Returns empty if Spotify refuses the refresh token or the call fails. */
    public Optional<MintedToken> mintAccessToken(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return Optional.empty();
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", refreshToken);
        form.add("client_id", registration.getClientId());
        form.add("client_secret", registration.getClientSecret());

        try {
            JsonNode body = restClient.post()
                    .uri(registration.getProviderDetails().getTokenUri())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(JsonNode.class);

            if (body == null || !body.hasNonNull("access_token")) {
                return Optional.empty();
            }
            JsonNode rotated = body.get("refresh_token");
            return Optional.of(new MintedToken(
                    body.get("access_token").asText(),
                    body.path("expires_in").asLong(DEFAULT_EXPIRES_IN_SECONDS),
                    rotated == null || rotated.isNull() ? null : rotated.asText()));
        } catch (RestClientException e) {
            log.warn("Spotify token refresh failed: {}", e.getMessage());
            return Optional.empty();
        }
    }
}
