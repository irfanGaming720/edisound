package com.edisound.skin.zune3d.model;

/**
 * Domain model representing a single synchronized lyric line (from LRC or tags).
 * Compatible with pure Java 7.
 */
public class LyricLine implements Comparable<LyricLine> {

    private final long timeMs;
    private final float timeSeconds;
    private final String text;

    public LyricLine(float timeSeconds, String text) {
        this.timeSeconds = Math.max(0.0f, timeSeconds);
        this.timeMs = (long) (this.timeSeconds * 1000.0f);
        this.text = (text != null) ? text : "";
    }

    public LyricLine(long timeMs, String text) {
        this.timeMs = Math.max(0L, timeMs);
        this.timeSeconds = this.timeMs / 1000.0f;
        this.text = (text != null) ? text : "";
    }

    public long getTimeMs() {
        return timeMs;
    }

    public float getTimeSeconds() {
        return timeSeconds;
    }

    public String getText() {
        return text;
    }

    @Override
    public int compareTo(LyricLine o) {
        if (this.timeMs < o.timeMs) return -1;
        if (this.timeMs > o.timeMs) return 1;
        return 0;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        LyricLine lyricLine = (LyricLine) o;
        if (timeMs != lyricLine.timeMs) return false;
        return text.equals(lyricLine.text);
    }

    @Override
    public int hashCode() {
        int result = (int) (timeMs ^ (timeMs >>> 32));
        result = 31 * result + text.hashCode();
        return result;
    }

    @Override
    public String toString() {
        return "LyricLine{" +
                "timeSeconds=" + timeSeconds +
                ", text='" + text + '\'' +
                '}';
    }
}
