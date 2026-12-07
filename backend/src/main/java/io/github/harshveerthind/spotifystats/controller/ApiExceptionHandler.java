package io.github.harshveerthind.spotifystats.controller;

import io.github.harshveerthind.spotifystats.client.SpotifyApiException;
import io.github.harshveerthind.spotifystats.dto.ErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.format.DateTimeParseException;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    /** A heatmap start/end that is not a YYYY-MM-DD date. */
    @ExceptionHandler(DateTimeParseException.class)
    public ResponseEntity<ErrorResponse> invalidDate(DateTimeParseException e) {
        return ResponseEntity.badRequest().body(new ErrorResponse("invalid_date", e.getParsedString()));
    }

    /** Spotify kept failing after our retries. */
    @ExceptionHandler(SpotifyApiException.class)
    public ResponseEntity<ErrorResponse> spotifyError(SpotifyApiException e) {
        log.warn("Spotify API error: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(new ErrorResponse("spotify_api_error", e.getMessage()));
    }
}
