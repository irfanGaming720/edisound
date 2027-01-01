package com.edisound.player.utils;

import java.util.Locale;

/**
 * Utility for formatting milliseconds to audio timestamp strings.
 */
public class TimeUtils {

    public static String formatDuration(long millis) {
        if (millis <= 0) return "0:00";

        long totalSeconds = millis / 1000;
        long seconds = totalSeconds % 60;
        long minutes = (totalSeconds / 60) % 60;
        long hours = totalSeconds / 3600;

        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds);
        } else {
            return String.format(Locale.US, "%d:%02d", minutes, seconds);
        }
    }
}
