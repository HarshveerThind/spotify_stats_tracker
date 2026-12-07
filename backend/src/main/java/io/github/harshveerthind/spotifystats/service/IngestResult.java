package io.github.harshveerthind.spotifystats.service;

import io.github.harshveerthind.spotifystats.dto.SyncCounts;

import java.time.Instant;
import java.util.List;

/**
 * @param counts      what changed in the database
 * @param touchedDays UTC midnights of every day whose stats need to be rebuilt, sorted ascending
 */
public record IngestResult(SyncCounts counts, List<Instant> touchedDays) {

    public static IngestResult empty() {
        return new IngestResult(SyncCounts.none(), List.of());
    }
}
