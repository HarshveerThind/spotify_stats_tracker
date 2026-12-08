package io.github.harshveerthind.spotifystats.service;

import io.github.harshveerthind.spotifystats.dto.DayStatsResponse;
import io.github.harshveerthind.spotifystats.dto.HeatmapDayDto;
import io.github.harshveerthind.spotifystats.dto.MostSkippedResponse;
import io.github.harshveerthind.spotifystats.dto.RecentPlayDto;
import io.github.harshveerthind.spotifystats.dto.SkippedTrackDto;
import io.github.harshveerthind.spotifystats.dto.SummaryResponse;
import io.github.harshveerthind.spotifystats.repository.DailyTotalRepository;
import io.github.harshveerthind.spotifystats.repository.PlayRepository;
import io.github.harshveerthind.spotifystats.repository.projection.DailyTotalRow;
import io.github.harshveerthind.spotifystats.repository.projection.DayPlayRow;
import io.github.harshveerthind.spotifystats.util.CsvWriter;
import io.github.harshveerthind.spotifystats.util.TimeUtil;
import io.github.harshveerthind.spotifystats.util.WindowParser;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Read-only queries behind the /api endpoints. */
@Service
@Transactional(readOnly = true)
public class StatsService {

    private static final Duration LAST_30_DAYS = Duration.ofDays(30);
    private static final int RECENT_LIMIT = 20;
    private static final int TOP_LIMIT = 5;
    private static final int MOST_SKIPPED_LIMIT = 20;
    private static final long MS_PER_MINUTE = 60_000;
    private static final int DAY_TOP_LIMIT = 5;
    private static final int DAY_PLAYS_LIMIT = 500;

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

    /**
     * Captured listening for one calendar day in the given time zone, computed live from plays.
     * Throws IllegalArgumentException for an unknown zone and DateTimeParseException for a bad date.
     */
    public DayStatsResponse day(String userId, String dateParam, String tz) {
        ZoneId zone;
        try {
            zone = ZoneId.of(tz);
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("tz must be a valid time zone such as UTC or Europe/London");
        }
        LocalDate date = dateParam != null ? LocalDate.parse(dateParam) : LocalDate.now(clock.withZone(zone));
        Instant start = date.atStartOfDay(zone).toInstant();
        Instant end = date.plusDays(1).atStartOfDay(zone).toInstant();
        Instant previousStart = date.minusDays(1).atStartOfDay(zone).toInstant();

        List<DayPlayRow> rows = plays.playsBetween(userId, start, end);

        long[] hourPlays = new long[24];
        long[] hourMs = new long[24];
        long totalMs = 0;
        long skips = 0;
        Set<String> artistIds = new HashSet<>();
        Map<String, Tally> tracks = new LinkedHashMap<>();
        Map<String, Tally> artists = new LinkedHashMap<>();
        for (DayPlayRow row : rows) {
            long ms = row.elapsedMs() == null ? 0 : row.elapsedMs();
            int hour = row.playedAt().atZone(zone).getHour();
            hourPlays[hour]++;
            hourMs[hour] += ms;
            totalMs += ms;
            if (Boolean.TRUE.equals(row.skipped())) {
                skips++;
            }
            artistIds.add(row.artistId());
            tracks.computeIfAbsent(row.trackId(), id -> new Tally(id, row.title(), row.artist())).add(ms);
            artists.computeIfAbsent(row.artistId(), id -> new Tally(id, row.artist(), null)).add(ms);
        }

        List<DayStatsResponse.Hour> hours = new ArrayList<>(24);
        for (int hour = 0; hour < 24; hour++) {
            hours.add(new DayStatsResponse.Hour(hour, hourPlays[hour], hourMs[hour] / MS_PER_MINUTE));
        }

        List<DayStatsResponse.TopTrack> topTracks = ranked(tracks).stream()
                .map(t -> new DayStatsResponse.TopTrack(t.id, t.name, t.artist, t.plays, t.ms / MS_PER_MINUTE))
                .toList();
        List<DayStatsResponse.TopArtist> topArtists = ranked(artists).stream()
                .map(a -> new DayStatsResponse.TopArtist(a.id, a.name, a.plays, a.ms / MS_PER_MINUTE))
                .toList();

        List<RecentPlayDto> dayPlays = rows.reversed().stream()
                .limit(DAY_PLAYS_LIMIT)
                .map(row -> new RecentPlayDto(
                        TimeUtil.isoFormat(row.playedAt()),
                        row.elapsedMs(),
                        row.skipped(),
                        row.title(),
                        row.artist(),
                        row.albumName()))
                .toList();

        DayStatsResponse.PreviousDay previous = new DayStatsResponse.PreviousDay(
                date.minusDays(1).toString(),
                plays.sumElapsedMs(userId, previousStart, start) / MS_PER_MINUTE,
                plays.countPlays(userId, previousStart, start));

        return new DayStatsResponse(
                date.toString(),
                zone.getId(),
                new DayStatsResponse.Totals(
                        totalMs / MS_PER_MINUTE,
                        rows.size(),
                        skips,
                        rows.size() - tracks.size(),
                        tracks.size(),
                        artistIds.size()),
                previous,
                rows.isEmpty() ? null : TimeUtil.isoFormat(rows.getFirst().playedAt()),
                rows.isEmpty() ? null : TimeUtil.isoFormat(rows.getLast().playedAt()),
                hours,
                topTracks,
                topArtists,
                dayPlays);
    }

    /** Most plays first, then most listening time, then id so results are stable. */
    private static List<Tally> ranked(Map<String, Tally> tallies) {
        return tallies.values().stream()
                .sorted(Comparator.comparingLong((Tally t) -> t.plays).reversed()
                        .thenComparing(Comparator.comparingLong((Tally t) -> t.ms).reversed())
                        .thenComparing(t -> t.id))
                .limit(DAY_TOP_LIMIT)
                .toList();
    }

    private static final class Tally {
        private final String id;
        private final String name;
        private final String artist;
        private long plays;
        private long ms;

        private Tally(String id, String name, String artist) {
            this.id = id;
            this.name = name;
            this.artist = artist;
        }

        private void add(long elapsedMs) {
            plays++;
            ms += elapsedMs;
        }
    }
}
