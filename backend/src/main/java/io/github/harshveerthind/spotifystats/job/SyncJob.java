package io.github.harshveerthind.spotifystats.job;

import io.github.harshveerthind.spotifystats.client.MintedToken;
import io.github.harshveerthind.spotifystats.client.SpotifyAuthClient;
import io.github.harshveerthind.spotifystats.entity.UserInfo;
import io.github.harshveerthind.spotifystats.service.SyncResult;
import io.github.harshveerthind.spotifystats.service.SyncService;
import io.github.harshveerthind.spotifystats.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Optional;

/**
 * Background sync for every stored user (replaces the old jobs/sync.py cron script).
 * Only created when sync.job.enabled=true. The schedule comes from sync.job.cron.
 */
@Component
@ConditionalOnProperty(prefix = "sync.job", name = "enabled", havingValue = "true")
public class SyncJob {

    private static final Logger log = LoggerFactory.getLogger(SyncJob.class);

    private final UserService userService;
    private final SpotifyAuthClient authClient;
    private final SyncService syncService;
    private final Clock clock;

    public SyncJob(UserService userService, SpotifyAuthClient authClient, SyncService syncService, Clock clock) {
        this.userService = userService;
        this.authClient = authClient;
        this.syncService = syncService;
        this.clock = clock;
    }

    @Scheduled(cron = "${sync.job.cron}")
    public void syncAllUsers() {
        for (UserInfo user : userService.findAll()) {
            String userId = user.getUserId();
            try {
                Optional<String> accessToken = mintAndStore(userId, user.getRefreshToken());
                if (accessToken.isEmpty()) {
                    log.info("[{}] user={} refresh_failed", clock.instant(), userId);
                    continue;
                }

                SyncResult result = syncService.sync(userId, accessToken.get(),
                        () -> userService.findRefreshToken(userId)
                                .flatMap(refreshToken -> mintAndStore(userId, refreshToken))
                                .orElse(null));

                log.info("[{}] user={} new={} updated_elapsed={} rollup_rows={}",
                        clock.instant(), userId, result.counts().newPlays(),
                        result.counts().updatedElapsed(), result.rollupRowsWritten());
            } catch (RuntimeException e) {
                // One user's failure should not stop the others from syncing
                log.warn("[{}] user={} sync_failed: {}", clock.instant(), userId, e.getMessage());
            }
        }
    }

    /** Mints an access token and saves the refresh token if Spotify rotated it. */
    private Optional<String> mintAndStore(String userId, String refreshToken) {
        Optional<MintedToken> minted = authClient.mintAccessToken(refreshToken);
        minted.map(MintedToken::refreshToken)
                .ifPresent(rotated -> userService.updateRefreshToken(userId, rotated));
        return minted.map(MintedToken::accessToken);
    }
}
