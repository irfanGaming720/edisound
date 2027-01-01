package com.edisound.skin.zune3d.model;

/**
 * Snapshot of the current audio playback state in EdiSound / Zune 3D.
 * Immutable snapshot compatible with pure Java 7.
 */
public class PlaybackState {

    private final boolean playing;
    private final boolean paused;
    private final Album currentAlbum;
    private final Track currentTrack;
    private final int currentAlbumIndex;
    private final int currentTrackIndex;
    private final long elapsedMs;
    private final long durationMs;

    public PlaybackState(boolean isPlaying,
                         boolean isPaused,
                         Album currentAlbum,
                         Track currentTrack,
                         int currentAlbumIndex,
                         int currentTrackIndex,
                         long elapsedMs,
                         long durationMs) {
        this.playing = isPlaying;
        this.paused = isPaused;
        this.currentAlbum = currentAlbum;
        this.currentTrack = currentTrack;
        this.currentAlbumIndex = currentAlbumIndex;
        this.currentTrackIndex = currentTrackIndex;
        this.elapsedMs = Math.max(0L, elapsedMs);
        this.durationMs = Math.max(0L, durationMs);
    }

    public static PlaybackState createIdle() {
        return new PlaybackState(false, false, null, null, 0, 0, 0L, 0L);
    }

    public boolean isPlaying() {
        return playing;
    }

    public boolean isPaused() {
        return paused;
    }

    public boolean isStopped() {
        return !playing && !paused;
    }

    public Album getCurrentAlbum() {
        return currentAlbum;
    }

    public Track getCurrentTrack() {
        return currentTrack;
    }

    public int getCurrentAlbumIndex() {
        return currentAlbumIndex;
    }

    public int getCurrentTrackIndex() {
        return currentTrackIndex;
    }

    public long getElapsedMs() {
        return elapsedMs;
    }

    public int getElapsedSeconds() {
        return (int) (elapsedMs / 1000L);
    }

    public long getDurationMs() {
        return durationMs;
    }

    public int getDurationSeconds() {
        return (int) (durationMs / 1000L);
    }

    public float getProgressRatio() {
        if (durationMs <= 0L) return 0.0f;
        float ratio = ((float) elapsedMs) / ((float) durationMs);
        return Math.max(0.0f, Math.min(1.0f, ratio));
    }

    @Override
    public String toString() {
        return "PlaybackState{" +
                "playing=" + playing +
                ", paused=" + paused +
                ", albumIndex=" + currentAlbumIndex +
                ", trackIndex=" + currentTrackIndex +
                ", elapsedMs=" + elapsedMs +
                ", durationMs=" + durationMs +
                '}';
    }
}
