package io.github.harshveerthind.spotifystats.util;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.format.DateTimeParseException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TimeUtilTest {

    @Test
    void isoFormatMatchesPythonForWholeSeconds() {
        assertThat(TimeUtil.isoFormat(Instant.parse("2026-11-30T10:05:00Z")))
                .isEqualTo("2026-11-30T10:05:00+00:00");
    }

    @Test
    void isoFormatMatchesPythonForFractionalSeconds() {
        // Python prints microseconds with 6 digits
        assertThat(TimeUtil.isoFormat(Instant.parse("2026-11-30T10:05:00.678Z")))
                .isEqualTo("2026-11-30T10:05:00.678000+00:00");
    }

    @Test
    void parsesSpotifyTimestamps() {
        assertThat(TimeUtil.parseSpotifyTimestamp("2024-01-02T03:04:05.678Z"))
                .isEqualTo(Instant.parse("2024-01-02T03:04:05.678Z"));
    }

    @Test
    void utcMidnightDropsTheTimeOfDay() {
        assertThat(TimeUtil.utcMidnight(Instant.parse("2026-11-30T23:59:59.999Z")))
                .isEqualTo(Instant.parse("2026-11-30T00:00:00Z"));
    }

    @Test
    void parseDayReadsYearMonthDayAsUtcMidnight() {
        assertThat(TimeUtil.parseDay("2026-11-30")).isEqualTo(Instant.parse("2026-11-30T00:00:00Z"));
    }

    @Test
    void parseDayRejectsBadInput() {
        assertThatThrownBy(() -> TimeUtil.parseDay("30-11-2026")).isInstanceOf(DateTimeParseException.class);
    }
}
