package com.edisound.skin.turntableair.bridge;

import com.edisound.skin.turntableair.model.RepeatMode;
import com.edisound.skin.turntableair.model.Track;
import java.util.List;

/**
 * Listener untuk memantau perubahan state global pemutar (track, status putar, antrean, repeat, shuffle).
 * Kompatibel dengan Java 7 murni.
 */
public interface SkinStateListener {
    void onTrackChanged(Track track, int queueIndex);
    void onPlaybackStateChanged(boolean isPlaying);
    void onQueueChanged(List<Track> queue);
    void onRepeatModeChanged(RepeatMode mode);
    void onShuffleChanged(boolean isShuffle);
    void onLikedTracksChanged();
}
