package com.edisound.skin.zune3d.model;

/**
 * Domain model representing a single audio track in Zune 3D.
 * Compatible with pure Java 7 and Android API 18+.
 */
public class Track {

    private final int id;
    private final String title;
    private final String durationText;
    private final int durationSeconds;
    private final long durationMs;

    public Track(int id, String title, int durationSeconds) {
        this(id, title, durationSeconds, formatSecondsToText(durationSeconds));
    }

    public Track(int id, String title, int durationSeconds, String durationText) {
        this.id = id;
        this.title = (title != null) ? title : "Unknown Track";
        this.durationSeconds = Math.max(0, durationSeconds);
        this.durationMs = ((long) this.durationSeconds) * 1000L;
        this.durationText = (durationText != null && !durationText.trim().isEmpty())
                ? durationText
                : formatSecondsToText(this.durationSeconds);
    }

    public Track(int id, String title, long durationMs) {
        this.id = id;
        this.title = (title != null) ? title : "Unknown Track";
        this.durationMs = Math.max(0L, durationMs);
        this.durationSeconds = (int) (this.durationMs / 1000L);
        this.durationText = formatSecondsToText(this.durationSeconds);
    }

    public int getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDurationText() {
        return durationText;
    }

    public int getDurationSeconds() {
        return durationSeconds;
    }

    public long getDurationMs() {
        return durationMs;
    }

    /**
     * Converts seconds to "m:ss" format (e.g. 187 -> "3:07").
     */
    public static String formatSecondsToText(int totalSeconds) {
        if (totalSeconds < 0) {
            totalSeconds = 0;
        }
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        StringBuilder sb = new StringBuilder(8);
        sb.append(minutes).append(':');
        if (seconds < 10) {
            sb.append('0');
        }
        sb.append(seconds);
        return sb.toString();
    }

    /**
     * Converts milliseconds to "m:ss" format.
     */
    public static String formatMsToText(long totalMs) {
        return formatSecondsToText((int) (totalMs / 1000L));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Track track = (Track) o;
        return id == track.id;
    }

    @Override
    public int hashCode() {
        return id;
    }

    @Override
    public String toString() {
        return "Track{" +
                "id=" + id +
                ", title='" + title + '\'' +
                ", durationText='" + durationText + '\'' +
                ", durationSeconds=" + durationSeconds +
                '}';
    }
}
