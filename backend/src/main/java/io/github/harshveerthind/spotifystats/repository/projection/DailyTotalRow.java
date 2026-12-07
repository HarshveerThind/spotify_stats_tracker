package io.github.harshveerthind.spotifystats.repository.projection;

import java.time.Instant;

/** A daily_totals row joined with the names of its top track and top artist. */
public record DailyTotalRow(
        Instant day,
        Integer minutesListened,
        Integer repeats,
        Integer skips,
        String topTrackId,
        String topArtistId,
        String topTrackTitle,
        String topArtistName) {
}
