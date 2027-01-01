package com.edisound.skin.turntableair.lyrics;

import com.edisound.skin.turntableair.model.LyricLine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parser file lirik .LRC standar dengan dukungan multi-timestamp per baris,
 * format milidetik [mm:ss.xx] / [mm:ss.xxx], pengurutan kronologis,
 * dan pencarian indeks baris aktif berbasis floating-point detik.
 * Kompatibel dengan Java 7 murni.
 */
public class LrcParser {

    private static final Pattern TIME_PATTERN = Pattern.compile("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?\\]");

    /**
     * Mem-parsing string konten LRC menjadi daftar LyricLine yang terurut berdasarkan waktu.
     */
    public static List<LyricLine> parseLrc(String lrcContent) {
        if (lrcContent == null || lrcContent.trim().isEmpty()) {
            return Collections.emptyList();
        }

        String[] rawLines = lrcContent.split("\\r?\\n");
        List<LyricLine> parsed = new ArrayList<LyricLine>();

        for (int i = 0; i < rawLines.length; i++) {
            String line = rawLines[i].trim();
            if (line.isEmpty()) continue;

            // Jangan proses baris metadata seperti [ti:...], [ar:...], [al:...]
            if (line.startsWith("[ti:") || line.startsWith("[ar:") ||
                line.startsWith("[al:") || line.startsWith("[by:") ||
                line.startsWith("[offset:")) {
                continue;
            }

            Matcher matcher = TIME_PATTERN.matcher(line);
            List<Double> timestamps = new ArrayList<Double>();

            while (matcher.find()) {
                int minutes = Integer.parseInt(matcher.group(1));
                int seconds = Integer.parseInt(matcher.group(2));
                int ms = 0;
                String msStr = matcher.group(3);
                if (msStr != null) {
                    if (msStr.length() == 2) {
                        ms = Integer.parseInt(msStr) * 10;
                    } else if (msStr.length() == 3) {
                        ms = Integer.parseInt(msStr);
                    } else if (msStr.length() == 1) {
                        ms = Integer.parseInt(msStr) * 100;
                    }
                }
                double totalSeconds = (minutes * 60) + seconds + (ms / 1000.0);
                timestamps.add(totalSeconds);
            }

            if (!timestamps.isEmpty()) {
                String text = TIME_PATTERN.matcher(line).replaceAll("").trim();
                for (int t = 0; t < timestamps.size(); t++) {
                    parsed.add(new LyricLine(0, timestamps.get(t), text));
                }
            }
        }

        // Urutkan berdasarkan waktu terkecil ke terbesar
        Collections.sort(parsed);

        // Berikan ID berurutan 0, 1, 2, ...
        List<LyricLine> result = new ArrayList<LyricLine>(parsed.size());
        for (int idx = 0; idx < parsed.size(); idx++) {
            LyricLine line = parsed.get(idx);
            result.add(new LyricLine(idx, line.getTimeSeconds(), line.getText()));
        }

        return Collections.unmodifiableList(result);
    }

    /**
     * Mengambil indeks baris lirik yang sedang aktif pada waktu pemutaran tertentu.
     * Menggunakan pencarian mundur linier terbalik O(N) aman dan responsif.
     */
    public static int getCurrentLyricIndex(List<LyricLine> lyrics, double currentTimeSeconds) {
        if (lyrics == null || lyrics.isEmpty()) return -1;
        if (currentTimeSeconds < lyrics.get(0).getTimeSeconds()) return 0;

        for (int i = lyrics.size() - 1; i >= 0; i--) {
            if (currentTimeSeconds >= lyrics.get(i).getTimeSeconds()) {
                return i;
            }
        }

        return 0;
    }

    /**
     * Memformat detik ke tampilan waktu "mm:ss".
     */
    public static String formatTime(double seconds) {
        if (Double.isNaN(seconds) || seconds < 0) return "00:00";
        int totalSecs = (int) Math.floor(seconds);
        int mins = totalSecs / 60;
        int secs = totalSecs % 60;
        return String.format("%02d:%02d", mins, secs);
    }
}
