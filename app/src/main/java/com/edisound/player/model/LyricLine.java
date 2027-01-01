package com.edisound.player.model;

import java.io.Serializable;

/**
 * Represents a single line in a synchronized LRC lyrics file.
 */
public class LyricLine implements Serializable {
    private static final long serialVersionUID = 1L;

    private long timestampMs;
    private String text;

    public LyricLine(long timestampMs, String text) {
        this.timestampMs = timestampMs;
        this.text = text != null ? text.trim() : "";
    }

    public long getTimestampMs() {
        return timestampMs;
    }

    public String getText() {
        return text;
    }

    @Override
    public String toString() {
        return "[" + timestampMs + "ms] " + text;
    }
}
