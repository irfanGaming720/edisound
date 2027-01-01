package com.edisound.skin.turntableair.bridge;

import com.edisound.skin.turntableair.model.EqPreset;

/**
 * Listener event audio untuk mengabarkan perubahan status pemutaran dan DSP
 * ke komponen UI / visualizer.
 * Kompatibel dengan Java 7 murni.
 */
public interface AudioEventListener {
    void onPlay();
    void onPause();
    void onTimeUpdate(double currentTime, double duration);
    void onTrackEnded();
    void onError(String errorMessage);
    void onVolumeChanged(float volume);
    void onEqualizerChanged(float[] gains, EqPreset preset);
}
