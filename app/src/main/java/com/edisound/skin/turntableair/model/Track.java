package com.edisound.skin.turntableair.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Model Track lagu utama dalam EdiSound.
 * Kompatibel dengan Java 7 murni.
 */
public class Track {
    private final String id;
    private final String title;
    private final String artist;
    private final String album;
    private final double duration; // dalam detik
    private final String audioUrl;
    private final String coverUrl;
    private final String lrcContent;
    private final String format; // FLAC, MP3, WAV, OPUS
    private final int sampleRate; // misal 44100, 48000, 96000
    private final List<String> tags;

    public Track(String id, String title, String artist, String album, double duration,
                 String audioUrl, String coverUrl, String lrcContent, String format,
                 int sampleRate, List<String> tags) {
        this.id = (id != null) ? id : "";
        this.title = (title != null) ? title : "Unknown Title";
        this.artist = (artist != null) ? artist : "Unknown Artist";
        this.album = (album != null) ? album : this.title;
        this.duration = Math.max(0.0, duration);
        this.audioUrl = (audioUrl != null) ? audioUrl : "";
        this.coverUrl = (coverUrl != null) ? coverUrl : "";
        this.lrcContent = (lrcContent != null) ? lrcContent : "";
        this.format = (format != null) ? format.toUpperCase() : resolveFormatFromUrl(this.audioUrl);
        this.sampleRate = (sampleRate > 0) ? sampleRate : 44100;

        if (tags != null) {
            this.tags = Collections.unmodifiableList(new ArrayList<String>(tags));
        } else {
            this.tags = Collections.emptyList();
        }
    }

    private static String resolveFormatFromUrl(String url) {
        if (url == null || url.isEmpty()) return "FLAC";
        String clean = url.split("\\?")[0].split("#")[0];
        int dotIdx = clean.lastIndexOf('.');
        if (dotIdx >= 0 && dotIdx < clean.length() - 1) {
            return clean.substring(dotIdx + 1).toUpperCase();
        }
        return "FLAC";
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getArtist() {
        return artist;
    }

    public String getAlbum() {
        return album;
    }

    public double getDuration() {
        return duration;
    }

    public String getAudioUrl() {
        return audioUrl;
    }

    public String getCoverUrl() {
        return coverUrl;
    }

    public String getLrcContent() {
        return lrcContent;
    }

    public String getFormat() {
        return format;
    }

    public int getSampleRate() {
        return sampleRate;
    }

    public List<String> getTags() {
        return tags;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Track track = (Track) o;
        return id.equals(track.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return title + " - " + artist + " [" + format + "]";
    }
}
