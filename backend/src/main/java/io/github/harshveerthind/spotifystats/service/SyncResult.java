package io.github.harshveerthind.spotifystats.service;

import io.github.harshveerthind.spotifystats.dto.SyncCounts;

import java.time.Instant;
import java.util.List;

public record SyncResult(SyncCounts counts, int rollupRowsWritten, List<Instant> touchedDays) {
}
