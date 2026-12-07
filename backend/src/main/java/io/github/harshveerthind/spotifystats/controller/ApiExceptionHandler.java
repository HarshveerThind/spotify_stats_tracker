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
        log.warn("Spotify API request failed with status {}", e.getStatus());
        if (e.getStatus() == 401) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ErrorResponse("spotify_session_expired", "Reconnect your Spotify account."));
        }
        if (e.getStatus() == 403) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new ErrorResponse("spotify_access_denied", "This Spotify account may need access in the app's developer dashboard."));
        }
        if (e.getStatus() == 429) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(new ErrorResponse("spotify_rate_limited", "Spotify is rate limiting requests. Please try again later."));
        }
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(new ErrorResponse("spotify_api_error", "Spotify is temporarily unavailable. Please try again."));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> invalidArgument(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(new ErrorResponse("invalid_parameter", e.getMessage()));
    }
}
