package io.github.harshveerthind.spotifystats.service;

import io.github.harshveerthind.spotifystats.entity.DailyTotal;
import io.github.harshveerthind.spotifystats.entity.DailyTotalId;
import io.github.harshveerthind.spotifystats.repository.DailyTotalRepository;
import io.github.harshveerthind.spotifystats.repository.PlayRepository;
import io.github.harshveerthind.spotifystats.repository.projection.ArtistMinutesRow;
import io.github.harshveerthind.spotifystats.repository.projection.TrackMinutesRow;
import io.github.harshveerthind.spotifystats.util.TimeUtil;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;

/** Rebuilds the daily_totals row for each given UTC day from the plays table. */
@Service
public class RollupService {

    private static final PageRequest FIRST_ROW = PageRequest.of(0, 1);

    private final PlayRepository plays;
    private final DailyTotalRepository dailyTotals;

    public RollupService(PlayRepository plays, DailyTotalRepository dailyTotals) {
        this.plays = plays;
        this.dailyTotals = dailyTotals;
    }

    /** Returns how many daily rows were written. */
    @Transactional
    public int rollupDays(String userId, Collection<Instant> days) {
        int written = 0;
        for (Instant day : days) {
            Instant start = TimeUtil.utcMidnight(day);
            Instant end = start.plus(1, ChronoUnit.DAYS);

            int minutesListened = (int) (plays.sumElapsedMs(userId, start, end) / 60_000);

            // A repeat is any play of a track that was already played that day
            long totalPlays = plays.countPlays(userId, start, end);
            long distinctTracks = plays.countDistinctTracks(userId, start, end);
            int repeats = (int) (totalPlays - distinctTracks);

            int skips = (int) plays.countSkips(userId, start, end);

            List<TrackMinutesRow> topTrack = plays.topTracks(userId, start, end, FIRST_ROW);
            List<ArtistMinutesRow> topArtist = plays.topArtists(userId, start, end, FIRST_ROW);

            DailyTotalId id = new DailyTotalId(userId, start);
            DailyTotal row = dailyTotals.findById(id).orElseGet(() -> new DailyTotal(id));
            row.update(
                    minutesListened,
                    topTrack.isEmpty() ? null : topTrack.get(0).trackId(),
                    topArtist.isEmpty() ? null : topArtist.get(0).artistId(),
                    repeats,
                    skips);
            dailyTotals.save(row);
            written++;
        }
        return written;
    }
}
