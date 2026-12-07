package io.github.harshveerthind.spotifystats.service;

import io.github.harshveerthind.spotifystats.client.TokenRefresher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

/**
 * One full sync for a user: fetch from Spotify, store the plays, rebuild the touched days.
 * The database work runs in a single transaction so a failed sync leaves nothing half written.
 * The Spotify calls happen before the transaction starts, so no DB connection is held during network calls.
 */
@Service
public class SyncService {

    private final IngestService ingestService;
    private final RollupService rollupService;
    private final TransactionTemplate transactionTemplate;

    public SyncService(IngestService ingestService, RollupService rollupService,
                       TransactionTemplate transactionTemplate) {
        this.ingestService = ingestService;
        this.rollupService = rollupService;
        this.transactionTemplate = transactionTemplate;
    }

    public SyncResult sync(String userId, String accessToken, TokenRefresher refresher) {
        List<NormalizedPlay> newPlays = ingestService.fetchNewPlays(userId, accessToken, refresher);

        return transactionTemplate.execute(status -> {
            IngestResult ingested = ingestService.persist(userId, newPlays);
            int rowsWritten = rollupService.rollupDays(userId, ingested.touchedDays());
            return new SyncResult(ingested.counts(), rowsWritten, ingested.touchedDays());
        });
    }
}
