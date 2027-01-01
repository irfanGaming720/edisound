package com.edisound.player.engine;

import java.io.IOException;

/**
 * Common interface for audio playback engines in EdiSound.
 */
public interface AudioEngine {

    interface Callback {
        void onPrepared(long durationMs);
        void onTrackCompleted();
        void onError(String message, Throwable t);
    }

    void load(String filePath) throws IOException;
    void play();
    void pause();
    void seekTo(long positionMs);
    long getCurrentPosition();
    long getDuration();
    boolean isPlaying();
    void setVolume(float volume);
    int getAudioSessionId();
    boolean copyAudioSnapshot(float[] outWave128, float[] outBands64, float[] outMetrics4);
    void release();
    void setCallback(Callback callback);
}
