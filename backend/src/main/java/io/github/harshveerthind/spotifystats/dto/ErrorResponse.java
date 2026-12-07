package io.github.harshveerthind.spotifystats.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Error body like {"error": "unauthorized"}, with optional details. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(String error, String details) {

    public ErrorResponse(String error) {
        this(error, null);
    }
}
