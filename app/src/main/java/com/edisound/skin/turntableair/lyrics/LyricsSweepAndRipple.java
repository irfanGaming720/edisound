package com.edisound.skin.turntableair.lyrics;

/**
 * Engine matematika untuk perhitungan animasi lirik Turntable Air:
 * 1. Natural Vocal Pace Progress Sweep:
 *    Menghitung laju iluminasi lirik berdasarkan jumlah karakter (0.065s per karakter)
 *    dengan easing pow(1 - linearRatio, 1.35) dan mempertahankan posisi 100% saat jeda instrumen.
 * 2. Gaussian Micro-Sinusoidal Wave Ripple (±1.8px):
 *    Menyapu secara mulus di leading edge gelombang vokal dengan dispersi Gaussian (σ = 0.14)
 *    dan melandai sempurna ke translateY(0px) saat lirik selesai dinyanyikan.
 * 
 * Kompatibel dengan Java 7 murni & efisien untuk rendering 60 FPS pada compact screen / APK Java 7.
 */
public final class LyricsSweepAndRipple {

    public static final double MAX_RIPPLE_AMPLITUDE_PX = 1.8;
    public static final double GAUSSIAN_SIGMA = 0.14;
    public static final double COLOR_TRANSITION_WIDTH = 0.06;

    private LyricsSweepAndRipple() {
        // Utility non-instantiable
    }

    /**
     * Menghitung progress penyapuan vokal (0.0 s/d 1.0) dengan kurva natural vocal pace.
     *
     * @param exactTime        Waktu pemutaran audio presisi tinggi saat ini (detik)
     * @param currentLineTime  Waktu awal baris lirik aktif (detik)
     * @param nextLineTime     Waktu baris lirik berikutnya (detik), atau null jika baris terakhir
     * @param lineText         Teks baris lirik aktif
     * @param totalDuration    Total durasi audio keseluruhan (detik)
     * @return Eased progress bernilai antara 0.0 s/d 1.0
     */
    public static double calculateLyricProgress(
            double exactTime,
            double currentLineTime,
            Double nextLineTime,
            String lineText,
            double totalDuration) {

        double targetNextTime;
        if (nextLineTime != null && nextLineTime > currentLineTime) {
            targetNextTime = nextLineTime;
        } else if (totalDuration > currentLineTime) {
            targetNextTime = totalDuration;
        } else {
            targetNextTime = currentLineTime + 3.5;
        }

        double rawGap = Math.max(0.8, targetNextTime - currentLineTime);
        int textLength = (lineText != null) ? lineText.length() : 0;
        double naturalVocalDuration = Math.min(rawGap * 0.85, Math.max(1.1, textLength * 0.065));

        double linearRatio = Math.min(Math.max((exactTime - currentLineTime) / naturalVocalDuration, 0.0), 1.0);
        double easedProgress = 1.0 - Math.pow(1.0 - linearRatio, 1.35);

        return easedProgress;
    }

    /**
     * Menghitung ripple vertikal mikro (±1.8px) dan warna iluminasi untuk setiap karakter dalam baris lirik.
     *
     * @param lineText      Teks lirik yang sedang aktif
     * @param easedProgress Nilai progress penyapuan (0.0 s/d 1.0)
     * @return Array CharacterRippleState untuk setiap karakter dalam baris lirik
     */
    public static CharacterRippleState[] computeCharacterRipples(String lineText, double easedProgress) {
        if (lineText == null || lineText.isEmpty()) {
            return new CharacterRippleState[0];
        }

        final int count = lineText.length();
        CharacterRippleState[] result = new CharacterRippleState[count];

        // 1. Progress selesai (>= 1.0): Semua karakter menetap datar di y = 0px dan warna aktif #0F172A
        if (easedProgress >= 1.0) {
            for (int i = 0; i < count; i++) {
                result[i] = new CharacterRippleState(lineText.charAt(i), i, 0.0, 15, 23, 42, true);
            }
            return result;
        }

        // 2. Belum mulai (<= 0.0): Semua karakter datar di y = 0px dan warna muted #94A3B8
        if (easedProgress <= 0.0) {
            for (int i = 0; i < count; i++) {
                result[i] = new CharacterRippleState(lineText.charAt(i), i, 0.0, 148, 163, 184, false);
            }
            return result;
        }

        // 3. Sedang menyapu: Hitung dispersi Gaussian envelope dan sinusoidal wave
        final double endDecay = Math.max(0.0, 1.0 - Math.pow(easedProgress, 4.0));

        for (int i = 0; i < count; i++) {
            char c = lineText.charAt(i);
            double charRatio = (count > 1) ? ((double) i / (count - 1)) : 0.0;
            double diff = easedProgress - charRatio;

            // Micro-wave sinusoidal: frekuensi spasial 3.5π dan pergeseran fase 4.0π
            double wave = Math.sin(charRatio * Math.PI * 3.5 - easedProgress * Math.PI * 4.0);

            // Gaussian envelope terpusat di leading edge (charRatio ≈ easedProgress)
            double dist = (charRatio - easedProgress) / GAUSSIAN_SIGMA;
            double envelope = Math.exp(-dist * dist) * endDecay;

            // Offset vertikal dibatasi strictly di rentang [-1.8px, +1.8px]
            double yVal = wave * envelope * MAX_RIPPLE_AMPLITUDE_PX;
            if (Math.abs(yVal) < 0.005) {
                yVal = 0.0;
            }

            int r, g, b;
            boolean fullyActive = false;

            // Transisi iluminasi warna dari Slate 400 (#94A3B8) ke Slate 900 (#0F172A)
            if (diff >= 0.03) {
                r = 15;
                g = 23;
                b = 42; // #0F172A (Active dark slate)
                fullyActive = true;
            } else if (diff <= -0.03) {
                r = 148;
                g = 163;
                b = 184; // #94A3B8 (Muted slate)
            } else {
                double t = (diff + 0.03) / COLOR_TRANSITION_WIDTH;
                r = (int) Math.round(148 + (15 - 148) * t);
                g = (int) Math.round(163 + (23 - 163) * t);
                b = (int) Math.round(184 + (42 - 184) * t);
            }

            result[i] = new CharacterRippleState(c, i, yVal, r, g, b, fullyActive);
        }

        return result;
    }
}
