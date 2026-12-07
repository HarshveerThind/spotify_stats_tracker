package io.github.harshveerthind.spotifystats.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RollupSummary(@JsonProperty("rows_written") int rowsWritten) {
}
