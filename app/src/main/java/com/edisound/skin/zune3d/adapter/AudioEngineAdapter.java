package com.edisound.skin.zune3d.adapter;

import com.edisound.skin.zune3d.model.PlaybackState;
import com.edisound.skin.zune3d.model.Playlist;

/**
 * Adapter interface decoupling Zune 3D from the underlying audio playback engine.
 * Implemented by EdiSound master core (e.g. Android MediaPlayer or AudioTrack pipeline).
 * Compatible with pure Java 7.
 */
public interface AudioEngineAdapter {

    interface TimeUpdateListener {
        void onTimeUpdate(long elapsedMs, long durationMs);
    }

    interface PlaybackStateListener {
        void onPlaybackStateChanged(PlaybackState state);
    }

    PlaybackState getPlaybackState();

    void playTrack(String albumId, int trackIndex, boolean fromPlaylist);

    void playAlbum(String albumId, int startTrackIndex);

    void playPlaylist(Playlist playlist, int startIndex, boolean shuffled);

    void togglePlayPause();

    void pause();

    void resume();

    void prevTrack();

    void nextTrack();

    void seekTo(long positionMs);

    void shuffleLibrary();

    /**
     * Plays the tactile acoustic tick sound on rotary keypress.
     */
    void playFeedbackTick();

    void addTimeListener(TimeUpdateListener listener);

    void removeTimeListener(TimeUpdateListener listener);

    void addStateListener(PlaybackStateListener listener);

    void removeStateListener(PlaybackStateListener listener);
}
