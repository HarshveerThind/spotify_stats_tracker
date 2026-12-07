package io.github.harshveerthind.spotifystats.controller;

import io.github.harshveerthind.spotifystats.dto.ErrorResponse;
import io.github.harshveerthind.spotifystats.dto.RollupSummary;
import io.github.harshveerthind.spotifystats.dto.SyncResponse;
import io.github.harshveerthind.spotifystats.service.SessionTokenService;
import io.github.harshveerthind.spotifystats.service.SyncResult;
import io.github.harshveerthind.spotifystats.service.SyncService;
import io.github.harshveerthind.spotifystats.util.TimeUtil;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

@RestController
public class SyncController {

    private final SessionTokenService sessionTokens;
    private final SyncService syncService;

    public SyncController(SessionTokenService sessionTokens, SyncService syncService) {
        this.sessionTokens = sessionTokens;
        this.syncService = syncService;
    }

    /** Pulls new plays from Spotify for the logged-in user and rebuilds the affected days. */
    @PostMapping("/sync-recent")
    public ResponseEntity<?> syncRecent(Authentication authentication, HttpSession session) {
        String userId = authentication.getName();
        Optional<String> token = sessionTokens.currentToken(session, userId);
        if (token.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ErrorResponse("no_valid_token"));
        }

        // If Spotify answers 401 mid-sync, mint a fresh token and retry once
        SyncResult result = syncService.sync(userId, token.get(),
                () -> sessionTokens.refresh(session, userId).accessToken());

        return ResponseEntity.ok(new SyncResponse(
                result.counts(),
                new RollupSummary(result.rollupRowsWritten()),
                result.touchedDays().stream().map(TimeUtil::isoFormat).toList()));
    }
}
