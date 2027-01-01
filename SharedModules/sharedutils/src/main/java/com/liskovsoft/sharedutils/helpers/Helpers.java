package com.liskovsoft.sharedutils.helpers;

import java.util.Collection;
import java.util.Locale;

/**
 * Null-safe formatting and validation utilities shared across NewTube modules.
 */
public final class Helpers {
    private Helpers() {}

    public static boolean isNullOrEmpty(String value) {
        return value == null || value.isEmpty();
    }

    public static boolean isNullOrBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    public static boolean isNullOrEmpty(Collection<?> collection) {
        return collection == null || collection.isEmpty();
    }

    public static boolean equals(Object a, Object b) {
        return (a == b) || (a != null && a.equals(b));
    }

    public static String formatDurationMs(long durationMs) {
        if (durationMs <= 0L) {
            return "0:00";
        }
        long totalSeconds = durationMs / 1000L;
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (hours > 0L) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.US, "%d:%02d", minutes, seconds);
    }

    public static String formatCompactCount(long count) {
        if (count < 0L) {
            return "0";
        }
        if (count >= 1_000_000_000L) {
            return String.format(Locale.US, "%.1fB", count / 1_000_000_000.0);
        }
        if (count >= 1_000_000L) {
            return String.format(Locale.US, "%.1fM", count / 1_000_000.0);
        }
        if (count >= 1_000L) {
            return String.format(Locale.US, "%.1fK", count / 1_000.0);
        }
        return Long.toString(count);
    }

    public static String sanitizeVideoId(String raw) {
        if (isNullOrBlank(raw)) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() == 11 && trimmed.matches("[A-Za-z0-9_-]{11}")) {
            return trimmed;
        }
        int vIndex = trimmed.indexOf("v=");
        if (vIndex >= 0 && vIndex + 13 <= trimmed.length()) {
            String candidate = trimmed.substring(vIndex + 2, vIndex + 13);
            if (candidate.matches("[A-Za-z0-9_-]{11}")) {
                return candidate;
            }
        }
        return null;
    }
}
