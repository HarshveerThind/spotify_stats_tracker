package io.github.harshveerthind.spotifystats.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WindowParserTest {

    @Test
    void parsesDaySuffix() {
        assertThat(WindowParser.parseDays("7d")).isEqualTo(7);
        assertThat(WindowParser.parseDays(" 90D ")).isEqualTo(90);
    }

    @Test
    void fallsBackToThirtyDaysOnBadInput() {
        assertThat(WindowParser.parseDays("abc")).isEqualTo(30);
        assertThat(WindowParser.parseDays(null)).isEqualTo(30);
    }

    @Test
    void neverReturnsLessThanOneDay() {
        assertThat(WindowParser.parseDays("0d")).isEqualTo(1);
        assertThat(WindowParser.parseDays("-5d")).isEqualTo(1);
    }
}
