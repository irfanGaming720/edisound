package com.edisound.skin.turntableair.lyrics;

import com.edisound.skin.turntableair.model.LyricLine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Engine orkestrator sinkronisasi lirik audio presisi tinggi.
 * Menghubungkan parser .LRC, penentuan baris aktif, kalkulasi progress vokal,
 * serta pembangkitan array gelombang ripple per-karakter.
 * Kompatibel dengan Java 7 murni.
 */
public class LyricSyncEngine {

    private List<LyricLine> lyrics = Collections.emptyList();
    private int currentLyricIndex = -1;
    private double currentProgress = 0.0;
    private CharacterRippleState[] currentRipples = new CharacterRippleState[0];

    private final List<LyricSyncListener> listeners = new ArrayList<LyricSyncListener>();

    public void loadLrc(String lrcContent) {
        setLyrics(LrcParser.parseLrc(lrcContent));
    }

    public void setLyrics(List<LyricLine> newLyrics) {
        this.lyrics = (newLyrics != null) ? newLyrics : Collections.<LyricLine>emptyList();
        this.currentLyricIndex = -1;
        this.currentProgress = 0.0;
        this.currentRipples = new CharacterRippleState[0];
    }

    public List<LyricLine> getLyrics() {
        return lyrics;
    }

    public int getCurrentLyricIndex() {
        return currentLyricIndex;
    }

    public LyricLine getCurrentLyricLine() {
        if (currentLyricIndex >= 0 && currentLyricIndex < lyrics.size()) {
            return lyrics.get(currentLyricIndex);
        }
        return null;
    }

    public double getCurrentProgress() {
        return currentProgress;
    }

    public CharacterRippleState[] getCurrentRipples() {
        return currentRipples;
    }

    public void addListener(LyricSyncListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(LyricSyncListener listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    /**
     * Memperbarui posisi waktu playback audio dan menghitung progress baris lirik aktif.
     *
     * @param exactTimeSeconds     Posisi detik audio saat ini (misal 14.28 detik)
     * @param totalDurationSeconds Total durasi lagu (detik)
     */
    public synchronized void updateTime(double exactTimeSeconds, double totalDurationSeconds) {
        if (lyrics.isEmpty()) {
            currentLyricIndex = -1;
            currentProgress = 0.0;
            currentRipples = new CharacterRippleState[0];
            return;
        }

        int targetIndex = LrcParser.getCurrentLyricIndex(lyrics, exactTimeSeconds);
        boolean indexChanged = (targetIndex != currentLyricIndex);
        this.currentLyricIndex = targetIndex;

        LyricLine curLine = lyrics.get(targetIndex);
        LyricLine nextLine = (targetIndex + 1 < lyrics.size()) ? lyrics.get(targetIndex + 1) : null;
        Double nextTime = (nextLine != null) ? nextLine.getTimeSeconds() : null;

        this.currentProgress = LyricsSweepAndRipple.calculateLyricProgress(
                exactTimeSeconds,
                curLine.getTimeSeconds(),
                nextTime,
                curLine.getText(),
                totalDurationSeconds
        );

        this.currentRipples = LyricsSweepAndRipple.computeCharacterRipples(curLine.getText(), this.currentProgress);

        // Beritahu listeners
        if (indexChanged) {
            for (int i = 0; i < listeners.size(); i++) {
                listeners.get(i).onLineChanged(targetIndex, curLine);
            }
        }
        for (int i = 0; i < listeners.size(); i++) {
            listeners.get(i).onProgressUpdate(targetIndex, this.currentProgress, this.currentRipples);
        }
    }

    public synchronized void reset() {
        this.currentLyricIndex = -1;
        this.currentProgress = 0.0;
        this.currentRipples = new CharacterRippleState[0];
    }
}
