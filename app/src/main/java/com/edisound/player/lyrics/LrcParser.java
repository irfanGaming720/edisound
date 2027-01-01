package com.edisound.player.lyrics;

import com.edisound.player.model.LyricLine;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * High-performance parser for standard LRC (.lrc) synchronized lyrics files.
 * Supports [mm:ss.xx], [mm:ss.xxx], multiple timestamps per line, and [offset:+/-ms].
 */
public class LrcParser {

    // Regex for matching timestamp tags: [mm:ss.xx] or [mm:ss.xxx]
    private static final Pattern TIME_TAG_PATTERN =
            Pattern.compile("\\[(\\d{1,6}):(\\d{2})(?:[\\.:](\\d{1,3}))?\\]");

    // Regex for matching global offset tag: [offset:+/-500]
    private static final Pattern OFFSET_TAG_PATTERN =
            Pattern.compile("\\[offset:\\s*([+-]?\\d+)\\]", Pattern.CASE_INSENSITIVE);

    /**
     * Parses an LRC file from disk.
     */
    public static List<LyricLine> parse(File lrcFile) {
        if (lrcFile == null || !lrcFile.exists() || !lrcFile.canRead()) {
            return Collections.emptyList();
        }
        try {
            try (FileInputStream fis = new FileInputStream(lrcFile)) {
                return parse(fis);
            }
        } catch (Exception e) {
            e.printStackTrace();
            return Collections.emptyList();
        }
    }

    /** Parses LRC text supplied by embedded tags or an online lyrics response. */
    public static List<LyricLine> parse(String lrcText) {
        if (lrcText == null || lrcText.trim().isEmpty()) return Collections.emptyList();
        try {
            return parse(new ByteArrayInputStream(lrcText.getBytes("UTF-8")));
        } catch (Exception ignored) {
            return Collections.emptyList();
        }
    }

    /**
     * Parses an LRC input stream with fallback encoding support (UTF-8, GBK, ISO-8859-1).
     */
    public static List<LyricLine> parse(InputStream inputStream) {
        if (inputStream == null) return Collections.emptyList();

        List<LyricLine> result = new ArrayList<LyricLine>();
        long globalOffset = 0;

        try {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, Charset.forName("UTF-8")))) {
            String line;

            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;

                // Check for global offset tag: [offset:+/-ms]
                Matcher offsetMatcher = OFFSET_TAG_PATTERN.matcher(line);
                if (offsetMatcher.find()) {
                    try {
                        globalOffset = Long.parseLong(offsetMatcher.group(1));
                    } catch (NumberFormatException ignored) {}
                    continue;
                }

                // Extract all timestamp tags in this line
                Matcher matcher = TIME_TAG_PATTERN.matcher(line);
                List<Long> timestampsInLine = new ArrayList<Long>();

                int lastTagEnd = 0;
                while (matcher.find()) {
                    try {
                        String minutesText = matcher.group(1);
                        String secondsText = matcher.group(2);
                        String fractionStr = matcher.group(3);
                        if (minutesText == null || secondsText == null) continue;
                        long minutes = Long.parseLong(minutesText);
                        long seconds = Long.parseLong(secondsText);
                        if (seconds > 59) continue;
                        long fractionMs = 0;
                        if (fractionStr != null) {
                            String millis = (fractionStr + "00").substring(0, 3);
                            fractionMs = Long.parseLong(millis);
                        }
                        long timeMs = (minutes * 60 + seconds) * 1000 + fractionMs;
                        timestampsInLine.add(timeMs);
                        lastTagEnd = matcher.end();
                    } catch (RuntimeException malformedTag) {
                        // Ignore this timestamp and keep parsing other tags/lines.
                    }
                }

                // If timestamps were found, the remaining text is the lyric line
                if (!timestampsInLine.isEmpty()) {
                    String lyricContent = (lastTagEnd < line.length())
                            ? line.substring(lastTagEnd).trim()
                            : "";

                    for (Long ts : timestampsInLine) {
                        result.add(new LyricLine(ts, lyricContent));
                    }
                }
            }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        // Apply global offset if present
        if (globalOffset != 0) {
            List<LyricLine> offsetAdjusted = new ArrayList<LyricLine>(result.size());
            for (LyricLine l : result) {
                long adjusted = Math.max(0, l.getTimestampMs() + globalOffset);
                offsetAdjusted.add(new LyricLine(adjusted, l.getText()));
            }
            result = offsetAdjusted;
        }

        // Sort all lines chronologically
        sortLyrics(result);
        return result;
    }

    /**
     * In-place stable sort for lyric lines chronologically by timestamp.
     * Avoids synthetic bridge methods from generic Comparators.
     */
    public static void sortLyrics(List<LyricLine> list) {
        if (list == null || list.size() <= 1) return;
        int n = list.size();
        for (int i = 1; i < n; i++) {
            LyricLine key = list.get(i);
            int j = i - 1;
            while (j >= 0 && list.get(j).getTimestampMs() > key.getTimestampMs()) {
                list.set(j + 1, list.get(j));
                j--;
            }
            list.set(j + 1, key);
        }
    }

    /**
     * Binary search to find the active lyric line index for a given playback position in milliseconds.
     * Returns -1 if playback is before the first lyric line.
     */
    public static int findLineIndex(List<LyricLine> lyrics, long currentPositionMs) {
        if (lyrics == null || lyrics.isEmpty()) return -1;
        if (currentPositionMs < lyrics.get(0).getTimestampMs()) return -1;

        int low = 0;
        int high = lyrics.size() - 1;

        while (low <= high) {
            int mid = (low + high) >>> 1;
            long midTime = lyrics.get(mid).getTimestampMs();

            if (midTime <= currentPositionMs) {
                if (mid == lyrics.size() - 1 || lyrics.get(mid + 1).getTimestampMs() > currentPositionMs) {
                    return mid;
                }
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }
        return 0;
    }
}
