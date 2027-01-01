package com.edisound.player.model;

import java.io.Serializable;

/**
 * Data container for Opus audio metadata and embedded cover art.
 */
public class OpusMetadata implements Serializable {
    private static final long serialVersionUID = 1L;

    public String title;
    public String artist;
    public String album;
    public long durationMs;
    public byte[] pictureBytes;

    public OpusMetadata() {}

    public OpusMetadata(String title, String artist, String album, long durationMs, byte[] pictureBytes) {
        this.title = title;
        this.artist = artist;
        this.album = album;
        this.durationMs = durationMs;
        this.pictureBytes = pictureBytes;
    }
}
