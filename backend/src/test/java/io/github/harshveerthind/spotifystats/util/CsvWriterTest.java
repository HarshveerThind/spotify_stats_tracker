package io.github.harshveerthind.spotifystats.util;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CsvWriterTest {

    @Test
    void writesRowsWithCrLfLikePython() {
        String csv = new CsvWriter()
                .row(List.of("day", "minutes"))
                .row(List.of("2026-11-30", 42))
                .toString();
        assertThat(csv).isEqualTo("day,minutes\r\n2026-11-30,42\r\n");
    }

    @Test
    void quotesOnlyWhenNeeded() {
        String csv = new CsvWriter()
                .row(Arrays.asList("Hello, World", "Say \"hi\"", null, "plain"))
                .toString();
        assertThat(csv).isEqualTo("\"Hello, World\",\"Say \"\"hi\"\"\",,plain\r\n");
    }
}
