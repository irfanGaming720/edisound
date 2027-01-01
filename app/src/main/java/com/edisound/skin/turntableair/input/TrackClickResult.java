package com.edisound.skin.turntableair.input;

import com.edisound.skin.turntableair.model.Track;

/**
 * Nilai hasil deteksi klik / tap pada baris lagu.
 * Menyediakan flag boolean status double-tap, playback, dan pembukaan layar player.
 * Kompatibel dengan Java 7 murni.
 */
public class TrackClickResult {

    private final Track track;
    private final int index;
    private final boolean doubleTap;
    private final boolean wasAlreadyCurrent;
    private final boolean openedNowPlaying;
    private final boolean startedPlayback;
    private final long timestamp;

    public TrackClickResult(Track track, int index, boolean doubleTap, boolean wasAlreadyCurrent,
                            boolean openedNowPlaying, boolean startedPlayback, long timestamp) {
        this.track = track;
        this.index = index;
        this.doubleTap = doubleTap;
        this.wasAlreadyCurrent = wasAlreadyCurrent;
        this.openedNowPlaying = openedNowPlaying;
        this.startedPlayback = startedPlayback;
        this.timestamp = timestamp;
    }

    public Track getTrack() {
        return track;
    }

    public int getIndex() {
        return index;
    }

    public boolean isDoubleTap() {
        return doubleTap;
    }

    public boolean wasAlreadyCurrent() {
        return wasAlreadyCurrent;
    }

    public boolean isOpenedNowPlaying() {
        return openedNowPlaying;
    }

    public boolean isStartedPlayback() {
        return startedPlayback;
    }

    public long getTimestamp() {
        return timestamp;
    }

    @Override
    public String toString() {
        return "TrackClickResult{track=" + ((track != null) ? track.getTitle() : "null") +
                ", index=" + index +
                ", doubleTap=" + doubleTap +
                ", wasAlreadyCurrent=" + wasAlreadyCurrent +
                ", openedNowPlaying=" + openedNowPlaying +
                ", startedPlayback=" + startedPlayback + "}";
    }
}
