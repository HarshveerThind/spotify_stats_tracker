package io.github.harshveerthind.spotifystats.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** Response of POST /sync-recent. touched_days are UTC midnights in ISO format. */
public record SyncResponse(
        SyncCounts counts,
        RollupSummary rollups,
        @JsonProperty("touched_days") List<String> touchedDays) {
}
