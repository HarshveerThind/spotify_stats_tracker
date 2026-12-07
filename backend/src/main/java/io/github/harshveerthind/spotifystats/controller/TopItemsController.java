package io.github.harshveerthind.spotifystats.controller;

import io.github.harshveerthind.spotifystats.dto.ErrorResponse;
import io.github.harshveerthind.spotifystats.service.SessionTokenService;
import io.github.harshveerthind.spotifystats.service.TopItemsService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TopItemsController {
    private final TopItemsService topItems;
    private final SessionTokenService sessionTokens;

    public TopItemsController(TopItemsService topItems, SessionTokenService sessionTokens) {
        this.topItems = topItems;
        this.sessionTokens = sessionTokens;
    }

    @GetMapping("/api/top")
    public ResponseEntity<?> top(Authentication authentication, HttpSession session,
                                  @RequestParam(defaultValue = "tracks") String type,
                                  @RequestParam(name = "time_range", defaultValue = "medium_term") String timeRange,
                                  @RequestParam(defaultValue = "20") int limit) {
        TopItemsService.validate(type, timeRange, limit);
        String userId = authentication.getName();
        return sessionTokens.currentToken(session, userId)
                .<ResponseEntity<?>>map(token -> ResponseEntity.ok(topItems.top(type, timeRange, limit, token,
                        () -> sessionTokens.refresh(session, userId).accessToken())))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new ErrorResponse("no_valid_token", "Reconnect your Spotify account.")));
    }
}
