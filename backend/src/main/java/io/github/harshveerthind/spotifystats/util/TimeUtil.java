package io.github.harshveerthind.spotifystats.util;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/**
 * Time helpers. Everything in the app is UTC.
 */
public final class TimeUtil {

    private static final DateTimeFormatter SECONDS = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private TimeUtil() {
    }

    /**
     * Formats an instant the same way Python's datetime.isoformat() does for a UTC datetime,
     * so the JSON matches the old Flask API exactly.
     * Examples: 2026-11-30T10:05:00+00:00 and 2026-11-30T10:05:00.678000+00:00
     */
    public static String isoFormat(Instant instant) {
        if (instant == null) {
            return null;
        }
        OffsetDateTime utc = instant.atOffset(ZoneOffset.UTC);
        int micros = utc.getNano() / 1_000;
        String base = utc.format(SECONDS);
        return micros == 0
                ? base + "+00:00"
                : base + String.format(".%06d", micros) + "+00:00";
    }

    /** Midnight UTC of the day the instant falls on. */
    public static Instant utcMidnight(Instant instant) {
        return instant.truncatedTo(ChronoUnit.DAYS);
    }

    /** Parses Spotify timestamps such as 2024-01-02T03:04:05.678Z. */
    public static Instant parseSpotifyTimestamp(String value) {
        return OffsetDateTime.parse(value).toInstant();
    }

    /** Parses a YYYY-MM-DD query parameter as UTC midnight. */
    public static Instant parseDay(String value) {
        return LocalDate.parse(value).atStartOfDay(ZoneOffset.UTC).toInstant();
    }
}
