package io.github.harshveerthind.spotifystats.service;

import io.github.harshveerthind.spotifystats.dto.HeatmapDayDto;
import io.github.harshveerthind.spotifystats.dto.MostSkippedResponse;
import io.github.harshveerthind.spotifystats.dto.RecentPlayDto;
import io.github.harshveerthind.spotifystats.dto.SkippedTrackDto;
import io.github.harshveerthind.spotifystats.dto.SummaryResponse;
import io.github.harshveerthind.spotifystats.repository.DailyTotalRepository;
import io.github.harshveerthind.spotifystats.repository.PlayRepository;
import io.github.harshveerthind.spotifystats.repository.projection.DailyTotalRow;
import io.github.harshveerthind.spotifystats.util.CsvWriter;
import io.github.harshveerthind.spotifystats.util.TimeUtil;
import io.github.harshveerthind.spotifystats.util.WindowParser;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;

/** Read-only queries behind the /api endpoints. */
@Service
@Transactional(readOnly = true)
public class StatsService {

    private static final Duration LAST_30_DAYS = Duration.ofDays(30);
    private static final int RECENT_LIMIT = 20;
    private static final int TOP_LIMIT = 5;
    private static final int MOST_SKIPPED_LIMIT = 20;
    private static final long MS_PER_MINUTE = 60_000;

    private final PlayRepository plays;
    private final DailyTotalRepository dailyTotals;
    private final Clock clock;

    public StatsService(PlayRepository plays, DailyTotalRepository dailyTotals, Clock clock) {
        this.plays = plays;
        this.dailyTotals = dailyTotals;
        this.clock = clock;
    }

    /** The 20 most recent plays, newest first. */
    public List<RecentPlayDto> recent(String userId) {
        return plays.recentPlays(userId, PageRequest.of(0, RECENT_LIMIT)).stream()
                .map(row -> new RecentPlayDto(
                        TimeUtil.isoFormat(row.playedAt()),
                        row.elapsedMs(),
                        row.skipped(),
                        row.title(),
                        row.artist(),
                        row.albumName()))
                .toList();
    }

    /** Totals plus top 5 tracks and artists for the last 30 days, computed live from plays. */
    public SummaryResponse summaryLast30(String userId) {
        return summary(userId, "30d");
    }

    /** Captured plays only; minutes and skips are inferred from consecutive timestamps. */
    public SummaryResponse summary(String userId, String window) {
        if (!List.of("7d", "30d", "90d").contains(window)) {
            throw new IllegalArgumentException("window must be 7d, 30d or 90d");
        }
        Instant end = clock.instant();
        Instant start = end.minus(Duration.ofDays(WindowParser.parseDays(window)));

        long totalPlays = plays.countPlays(userId, start, end);
        long distinctTracks = plays.countDistinctTracks(userId, start, end);
        SummaryResponse.Totals totals = new SummaryResponse.Totals(
                plays.sumElapsedMs(userId, start, end) / MS_PER_MINUTE,
                totalPlays,
                plays.countSkips(userId, start, end),
                totalPlays - distinctTracks);

        List<SummaryResponse.TopTrack> topTracks = plays.topTracks(userId, start, end, PageRequest.of(0, TOP_LIMIT))
                .stream()
                .map(row -> new SummaryResponse.TopTrack(row.trackId(), row.title(), row.totalMs() / MS_PER_MINUTE))
                .toList();

        List<SummaryResponse.TopArtist> topArtists = plays.topArtists(userId, start, end, PageRequest.of(0, TOP_LIMIT))
                .stream()
                .map(row -> new SummaryResponse.TopArtist(row.artistId(), row.name(), row.totalMs() / MS_PER_MINUTE))
                .toList();

        return new SummaryResponse(
                new SummaryResponse.Window(TimeUtil.isoFormat(start), TimeUtil.isoFormat(end)),
                totals,
                topTracks,
                topArtists);
    }

    /**
     * Daily rows between two days (both inclusive). Defaults to the last 30 days.
     * Throws DateTimeParseException for a badly formatted date.
     */
    public List<HeatmapDayDto> heatmap(String userId, String startParam, String endParam) {
        Instant now = clock.instant();
        Instant start = startParam != null ? TimeUtil.parseDay(startParam) : TimeUtil.utcMidnight(now.minus(LAST_30_DAYS));
        Instant endDay = endParam != null ? TimeUtil.parseDay(endParam) : TimeUtil.utcMidnight(now);

        if (start.isAfter(endDay) || Duration.between(start, endDay).toDays() > 366) {
            throw new IllegalArgumentException("Date range must be ordered and no longer than 366 days");
        }

        return dailyTotals.findDays(userId, start, endDay).stream()
                .map(row -> new HeatmapDayDto(
                        TimeUtil.isoFormat(row.day()),
                        row.minutesListened(),
                        row.repeats(),
                        row.skips(),
                        row.topTrackId(),
                        row.topArtistId(),
                        row.topTrackTitle(),
                        row.topArtistName()))
                .toList();
    }

    /** Tracks ranked by skips (then plays) over a window like "7d" or "30d". */
    public MostSkippedResponse mostSkipped(String userId, String window) {
        int days = WindowParser.parseDays(window);
        Instant end = clock.instant();
        Instant start = end.minus(Duration.ofDays(days));

        List<SkippedTrackDto> items = plays.mostSkipped(userId, start, end, PageRequest.of(0, MOST_SKIPPED_LIMIT))
                .stream()
                .map(row -> {
                    long playCount = row.plays() == null ? 0 : row.plays();
                    long skips = row.skips() == null ? 0 : row.skips();
                    double rate = playCount == 0 ? 0.0 : (double) skips / playCount;
                    long totalMs = row.totalMs() == null ? 0 : row.totalMs();
                    return new SkippedTrackDto(
                            row.trackId(),
                            row.title(),
                            row.artist(),
                            playCount,
                            skips,
                            Math.round(rate * 1000) / 1000.0,
                            totalMs / MS_PER_MINUTE);
                })
                .toList();

        return new MostSkippedResponse(days, items);
    }

    /** CSV of the daily rows from 30 days ago (UTC midnight) up to now. */
    public String exportLast30Csv(String userId) {
        Instant now = clock.instant();
        Instant startDay = TimeUtil.utcMidnight(now.minus(LAST_30_DAYS));

        CsvWriter csv = new CsvWriter()
                .row(List.of("day", "minutes_listened", "repeats", "skips", "top_track_title", "top_artist_name"));
        for (DailyTotalRow row : dailyTotals.findDays(userId, startDay, now)) {
            LocalDate day = row.day().atOffset(ZoneOffset.UTC).toLocalDate();
            csv.row(Arrays.asList(
                    day.toString(),
                    row.minutesListened(),
                    row.repeats(),
                    row.skips(),
                    row.topTrackTitle(),
                    row.topArtistName()));
        }
        return csv.toString();
    }
}
