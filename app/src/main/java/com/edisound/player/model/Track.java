package com.edisound.player.model;

import com.edisound.player.utils.TimeUtils;

import java.io.File;
import java.io.Serializable;

/**
 * Represents an audio track in the EdiSound library.
 */
public class Track implements Serializable {
    private static final long serialVersionUID = 1L;

    private long id;
    private String title;
    private String artist;
    private String album;
    private long duration; // in milliseconds
    private String path;
    private long albumId;
    private String format; // MP3, FLAC, OPUS, etc.
    private String lrcPath;
    private String artworkCachePath;
    private String cachedSubtitle;

    public Track(long id, String title, String artist, String album, long duration, String path, long albumId) {
        this.id = id;
        this.title = (title != null && !title.trim().isEmpty()) ? title : "Unknown Title";
        this.artist = (artist != null && !artist.trim().isEmpty()) ? artist : "Unknown Artist";
        this.album = (album != null && !album.trim().isEmpty()) ? album : "Unknown Album";
        this.duration = duration;
        this.path = path;
        this.albumId = albumId;
        this.format = determineFormat(path);
        this.lrcPath = detectLrcPath(path);
        updateCachedSubtitle();
    }

    private String determineFormat(String filePath) {
        if (filePath == null) return "AUDIO";
        String lower = filePath.toLowerCase();
        if (lower.endsWith(".opus")) return "OPUS";
        if (lower.endsWith(".flac")) return "FLAC";
        if (lower.endsWith(".mp3")) return "MP3";
        if (lower.endsWith(".m4a") || lower.endsWith(".aac")) return "AAC";
        if (lower.endsWith(".ogg")) return "OGG";
        if (lower.endsWith(".wav")) return "WAV";
        return "AUDIO";
    }

    private String detectLrcPath(String audioPath) {
        if (audioPath == null) return null;
        int dot = audioPath.lastIndexOf('.');
        if (dot > 0) {
            String candidate = audioPath.substring(0, dot) + ".lrc";
            File f = new File(candidate);
            if (f.exists() && f.isFile()) {
                return candidate;
            }
        }
        return null;
    }

    public long getId() { return id; }
    public String getTitle() { return title; }
    public String getArtist() { return artist; }
    public String getAlbum() { return album; }
    public long getDuration() { return duration; }
    public String getPath() { return path; }
    public long getAlbumId() { return albumId; }
    public String getFormat() { return format; }
    public String getLrcPath() { return lrcPath; }
    public void setLrcPath(String lrcPath) { this.lrcPath = lrcPath; }
    public String getArtworkCachePath() { return artworkCachePath; }
    public void setArtworkCachePath(String artworkCachePath) { this.artworkCachePath = artworkCachePath; }
    public void setDuration(long duration) { 
        this.duration = duration; 
        updateCachedSubtitle();
    }
    public void setTitle(String title) { this.title = title; }
    public void setArtist(String artist) { 
        this.artist = artist; 
        updateCachedSubtitle();
    }
    public void setAlbum(String album) { this.album = album; }

    public void updateCachedSubtitle() {
        String durStr = (duration > 0) ? TimeUtils.formatDuration(duration) : "0:00";
        if (format != null && !format.isEmpty()) {
            this.cachedSubtitle = this.artist + " • " + durStr + " • " + this.format;
        } else {
            this.cachedSubtitle = this.artist + " • " + durStr;
        }
    }

    public String getCachedSubtitle() {
        if (cachedSubtitle == null) {
            updateCachedSubtitle();
        }
        return cachedSubtitle;
    }

    public void setCachedSubtitle(String cachedSubtitle) {
        this.cachedSubtitle = cachedSubtitle;
    }

    public boolean isOpus() {
        return "OPUS".equalsIgnoreCase(format);
    }

    public boolean isFlac() {
        return "FLAC".equalsIgnoreCase(format);
    }

    public boolean isWav() {
        return "WAV".equalsIgnoreCase(format);
    }

    public boolean isMp3() {
        return "MP3".equalsIgnoreCase(format);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Track track = (Track) o;
        if (id != 0 && id == track.id) return true;
        return path != null ? path.equals(track.path) : track.path == null;
    }

    @Override
    public int hashCode() {
        return path != null ? path.hashCode() : (int) (id ^ (id >>> 32));
    }
}
