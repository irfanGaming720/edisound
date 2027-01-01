package com.edisound.skin.turntableair.model;

/**
 * Model baris lirik bersinkronisasi waktu (.LRC).
 * Kompatibel dengan Java 7 murni.
 */
public class LyricLine implements Comparable<LyricLine> {
    private final int id;
    private final double timeSeconds;
    private final String text;

    public LyricLine(double timeSeconds, String text) {
        this(0, timeSeconds, text);
    }

    public LyricLine(int id, double timeSeconds, String text) {
        this.id = id;
        this.timeSeconds = Math.max(0.0, timeSeconds);
        this.text = (text != null) ? text : "";
    }

    public int getId() {
        return id;
    }

    public double getTimeSeconds() {
        return timeSeconds;
    }

    public String getText() {
        return text;
    }

    @Override
    public int compareTo(LyricLine other) {
        if (other == null) return 1;
        return Double.compare(this.timeSeconds, other.timeSeconds);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        LyricLine that = (LyricLine) o;
        if (Double.compare(that.timeSeconds, timeSeconds) != 0) return false;
        return text.equals(that.text);
    }

    @Override
    public int hashCode() {
        long temp = Double.doubleToLongBits(timeSeconds);
        int result = (int) (temp ^ (temp >>> 32));
        result = 31 * result + text.hashCode();
        return result;
    }

    @Override
    public String toString() {
        return "[" + String.format("%.2f", timeSeconds) + "s] " + text;
    }
}
