package io.github.harshveerthind.spotifystats.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RefreshTokenResponse(
        boolean ok,
        @JsonProperty("expires_in") long expiresIn) {
}
