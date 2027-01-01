package com.edisound.skin.turntableair.bridge;

import com.edisound.skin.turntableair.model.AudioLevels;
import com.edisound.skin.turntableair.model.EqPreset;
import com.edisound.skin.turntableair.model.Track;
import java.util.ArrayList;
import java.util.List;

/**
 * Implementasi in-memory AudioEngineAdapter untuk Java 7 murni.
 * Berfungsi sebagai mock/simulasi audio engine yang mandiri untuk pengujian
 * serta baseline fallback sebelum terhubung ke MediaPlayer native Android.
 */
public class SimpleAudioEngineAdapter implements AudioEngineAdapter {

    private Track currentTrack;
    private boolean playing = false;
    private double currentTime = 0.0;
    private double duration = 200.0;
    private float volume = 0.8f;
    private boolean muted = false;

    private EqPreset currentPreset = EqPreset.VOCAL_FORWARD;
    private final float[] eqGains = new float[] { -1.0f, 0.0f, 4.5f, 5.0f, 2.0f };

    private final List<AudioEventListener> listeners = new ArrayList<AudioEventListener>();

    @Override
    public void loadTrack(Track track) {
        this.currentTrack = track;
        this.currentTime = 0.0;
        if (track != null && track.getDuration() > 0) {
            this.duration = track.getDuration();
        } else {
            this.duration = 200.0;
        }
        notifyTimeUpdate();
    }

    @Override
    public void play() {
        if (!playing) {
            playing = true;
            for (AudioEventListener l : new ArrayList<AudioEventListener>(listeners)) {
                l.onPlay();
            }
        }
    }

    @Override
    public void pause() {
        if (playing) {
            playing = false;
            for (AudioEventListener l : new ArrayList<AudioEventListener>(listeners)) {
                l.onPause();
            }
        }
    }

    @Override
    public void stop() {
        playing = false;
        currentTime = 0.0;
        for (AudioEventListener l : new ArrayList<AudioEventListener>(listeners)) {
            l.onPause();
            l.onTimeUpdate(0.0, duration);
        }
    }

    @Override
    public void seekTo(double seconds) {
        this.currentTime = Math.max(0.0, Math.min(seconds, duration));
        notifyTimeUpdate();
    }

    @Override
    public boolean isPlaying() {
        return playing;
    }

    @Override
    public double getCurrentTime() {
        return currentTime;
    }

    @Override
    public double getDuration() {
        return duration;
    }

    @Override
    public void setVolume(float volume) {
        this.volume = Math.max(0.0f, Math.min(1.0f, volume));
        for (AudioEventListener l : new ArrayList<AudioEventListener>(listeners)) {
            l.onVolumeChanged(this.volume);
        }
    }

    @Override
    public float getVolume() {
        return muted ? 0.0f : volume;
    }

    @Override
    public void setMuted(boolean muted) {
        this.muted = muted;
        for (AudioEventListener l : new ArrayList<AudioEventListener>(listeners)) {
            l.onVolumeChanged(getVolume());
        }
    }

    @Override
    public boolean isMuted() {
        return muted;
    }

    @Override
    public void setEqGain(int bandIndex, float gainDb) {
        if (bandIndex >= 0 && bandIndex < eqGains.length) {
            eqGains[bandIndex] = Math.max(-12.0f, Math.min(12.0f, gainDb));
            currentPreset = EqPreset.CUSTOM;
            notifyEqChange();
        }
    }

    @Override
    public float[] getEqGains() {
        float[] copy = new float[eqGains.length];
        System.arraycopy(eqGains, 0, copy, 0, eqGains.length);
        return copy;
    }

    @Override
    public void setEqPreset(EqPreset preset) {
        if (preset == null) return;
        this.currentPreset = preset;
        if (preset != EqPreset.CUSTOM) {
            float[] def = preset.getDefaultGains();
            System.arraycopy(def, 0, this.eqGains, 0, Math.min(def.length, eqGains.length));
        }
        notifyEqChange();
    }

    @Override
    public EqPreset getEqPreset() {
        return currentPreset;
    }

    @Override
    public void getByteFrequencyData(byte[] outBuffer) {
        if (outBuffer == null) return;
        for (int i = 0; i < outBuffer.length; i++) {
            if (playing) {
                // Simulasi spektrum frekuensi dengan falloff alami
                double factor = Math.exp(-3.0 * i / (double) outBuffer.length);
                int val = (int) (180 * factor + 20 * Math.sin(i * 0.2 + currentTime * 5));
                outBuffer[i] = (byte) Math.max(0, Math.min(255, val));
            } else {
                outBuffer[i] = 0;
            }
        }
    }

    @Override
    public void getByteTimeDomainData(byte[] outBuffer) {
        if (outBuffer == null) return;
        for (int i = 0; i < outBuffer.length; i++) {
            if (playing) {
                // Simulasi gelombang sinus di sekitar garis nol (128)
                double wave = Math.sin((i / 16.0) + (currentTime * 10.0));
                outBuffer[i] = (byte) (128 + (int) (wave * 40));
            } else {
                outBuffer[i] = (byte) 128;
            }
        }
    }

    @Override
    public AudioLevels getAudioLevels() {
        byte[] wave = new byte[128];
        byte[] freq = new byte[128];
        getByteTimeDomainData(wave);
        getByteFrequencyData(freq);

        float bass = playing ? 0.72f : 0.0f;
        float mid = playing ? 0.58f : 0.0f;
        float full = playing ? 0.65f : 0.0f;
        int max = playing ? 210 : 0;
        float domHz = playing ? 140.0f : 0.0f;

        return new AudioLevels(bass, mid, full, max, domHz, wave, freq);
    }

    @Override
    public void addListener(AudioEventListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    @Override
    public void removeListener(AudioEventListener listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    @Override
    public void release() {
        stop();
        listeners.clear();
    }

    private void notifyTimeUpdate() {
        for (AudioEventListener l : new ArrayList<AudioEventListener>(listeners)) {
            l.onTimeUpdate(currentTime, duration);
        }
    }

    private void notifyEqChange() {
        float[] copy = getEqGains();
        for (AudioEventListener l : new ArrayList<AudioEventListener>(listeners)) {
            l.onEqualizerChanged(copy, currentPreset);
        }
    }

    /** Helper pengujian: simulasi lompatan waktu detik */
    public void stepTime(double seconds) {
        if (playing) {
            this.currentTime += seconds;
            if (this.currentTime >= this.duration) {
                this.currentTime = this.duration;
                for (AudioEventListener l : new ArrayList<AudioEventListener>(listeners)) {
                    l.onTrackEnded();
                }
            } else {
                notifyTimeUpdate();
            }
        }
    }
}
