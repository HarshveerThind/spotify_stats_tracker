package io.github.harshveerthind.spotifystats.util;

/**
 * Parses window strings like "7d", "30d" or "90d" into a number of days.
 */
public final class WindowParser {

    public static final int DEFAULT_DAYS = 30;

    private WindowParser() {
    }

    /** Bad input falls back to 30 days, and the result is never below 1. */
    public static int parseDays(String window) {
        if (window == null) {
            return DEFAULT_DAYS;
        }
        try {
            int days = Integer.parseInt(window.strip().toLowerCase().replace("d", ""));
            return Math.max(days, 1);
        } catch (NumberFormatException e) {
            return DEFAULT_DAYS;
        }
    }
}
