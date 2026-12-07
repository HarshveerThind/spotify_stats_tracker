package io.github.harshveerthind.spotifystats.util;

import java.util.List;

/**
 * Tiny CSV builder that matches Python's csv.writer defaults:
 * fields are only quoted when they need it, quotes are doubled, rows end with \r\n.
 */
public final class CsvWriter {

    private final StringBuilder out = new StringBuilder();

    public CsvWriter row(List<?> fields) {
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                out.append(',');
            }
            out.append(escape(fields.get(i)));
        }
        out.append("\r\n");
        return this;
    }

    static String escape(Object field) {
        String value = field == null ? "" : field.toString();
        boolean needsQuotes = value.indexOf(',') >= 0
                || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0
                || value.indexOf('\r') >= 0;
        if (!needsQuotes) {
            return value;
        }
        return '"' + value.replace("\"", "\"\"") + '"';
    }

    @Override
    public String toString() {
        return out.toString();
    }
}
