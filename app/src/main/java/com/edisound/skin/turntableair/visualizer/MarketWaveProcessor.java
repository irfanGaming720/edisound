package com.edisound.skin.turntableair.visualizer;

/**
 * Processor pemrosesan gelombang audio real-time untuk mode WAVE MarketVisualizer.
 * 
 * Mengimplementasikan:
 * 1. Zero-Crossing Phase Trigger:
 *    Mencari transisi titik naik gelombang (prev < 128 && cur >= 128) dalam 15% pertama buffer
 *    (maksimal 128 sampel) untuk menstabilkan fase agar gelombang tidak bergetar acak antar frame.
 * 2. Dynamic Peak Normalization:
 *    Menghitung deviasi puncak (peakDev) dan menormalkan ke rentang responsif [-0.45, 0.45]
 *    tanpa clipping tajam. Jika peakDev < 1.5 (hening / pause), otomatis beralih ke garis tengah datar.
 * 3. Dual-Layer Quasi-Mirrored Oscilloscope:
 *    - Layer Primer: y = centerY + norm * height (kontras tinggi, tebal 2.0px).
 *    - Layer Harmonik Cermin: y = centerY - mirrorNorm * height * 0.72 (offset 3 sampel, harmonik tipis).
 * 4. Zero Garbage Collection Overhead:
 *    Menggunakan array primitif float[] tetap (300 titik) yang dialokasikan sekali di awal,
 *    menjamin performa stabil di 60 FPS pada perangkat compact 720x720 / APK Java 7.
 * 
 * Kompatibel dengan Java 7 murni.
 */
public class MarketWaveProcessor {

    public static final int DEFAULT_NUM_POINTS = 300;
    public static final float SILENCE_THRESHOLD_DEV = 1.5f;
    public static final float MIN_PEAK_DEV = 3.0f;
    public static final float NORM_SCALE = 0.42f;
    public static final float NORM_CLAMP = 0.45f;
    public static final float MIRROR_SCALE = 0.72f;
    public static final int MIRROR_SAMPLE_OFFSET = 3;

    private final int numPoints;

    // Buffer primitif tetap untuk zero-garbage frame loop
    private final float[] primaryX;
    private final float[] primaryY;
    private final float[] mirrorX;
    private final float[] mirrorY;
    private final float[] norms;

    private float smoothDotY = Float.NaN;

    public MarketWaveProcessor() {
        this(DEFAULT_NUM_POINTS);
    }

    public MarketWaveProcessor(int numPoints) {
        this.numPoints = Math.max(32, numPoints);
        this.primaryX = new float[this.numPoints];
        this.primaryY = new float[this.numPoints];
        this.mirrorX = new float[this.numPoints];
        this.mirrorY = new float[this.numPoints];
        this.norms = new float[this.numPoints];
    }

    public int getNumPoints() {
        return numPoints;
    }

    /**
     * Mencari indeks rising zero-crossing pertama dalam batas 15% awal buffer (maks 128 sampel).
     * prev < 128 && cur >= 128
     */
    public static int findZeroCrossing(byte[] waveBuffer, int bufferLength) {
        if (waveBuffer == null || bufferLength < 2) return 0;
        int searchLimit = Math.min(128, (int) Math.floor(bufferLength * 0.15f));
        searchLimit = Math.min(searchLimit, bufferLength);

        for (int i = 1; i < searchLimit; i++) {
            int prev = waveBuffer[i - 1] & 0xFF;
            int cur = waveBuffer[i] & 0xFF;
            if (prev < 128 && cur >= 128) {
                return i;
            }
        }
        return 0;
    }

    /**
     * Memproses satu frame data getByteTimeDomainData menjadi koordinat gelombang visualizer.
     *
     * @param waveBuffer   Buffer audio time-domain mentah (biasanya 1024 sampel bernilai 0..255 di sekitar 128)
     * @param bufferLength Panjang buffer yang valid
     * @param drawW        Lebar canvas rendering (misal 720.0f)
     * @param drawH        Tinggi canvas rendering (misal 140.0f)
     * @return Snapshot MarketWaveState berisi koordinat siap render
     */
    public synchronized MarketWaveState process(byte[] waveBuffer, int bufferLength, float drawW, float drawH) {
        final float centerY = drawH * 0.5f;

        if (waveBuffer == null || bufferLength <= 0) {
            return createFlatState(drawW, drawH, centerY, 0.0f, 0);
        }

        // 1. Hitung Deviasi Puncak Dinamis (Peak Deviation) di seluruh buffer
        float peakDev = 0.0f;
        for (int i = 0; i < bufferLength; i++) {
            int sample = waveBuffer[i] & 0xFF;
            float dev = Math.abs(sample - 128);
            if (dev > peakDev) {
                peakDev = dev;
            }
        }

        // 2. Kondisi Hening / Silence / Paused
        if (peakDev < SILENCE_THRESHOLD_DEV) {
            return createFlatState(drawW, drawH, centerY, peakDev, 0);
        }

        // 3. Zero-Crossing Phase Trigger
        int startIdx = findZeroCrossing(waveBuffer, bufferLength);

        // 4. Subsampling & Normalisasi Puncak (300 titik terdistribusi merata)
        int windowLen = bufferLength - 1 - startIdx;
        if (windowLen <= 0) {
            windowLen = bufferLength - 1;
            startIdx = 0;
        }

        for (int i = 0; i < numPoints; i++) {
            float ratio = (float) i / (numPoints - 1);
            int sampleIdx = startIdx + Math.round(ratio * windowLen);
            if (sampleIdx >= bufferLength) {
                sampleIdx = bufferLength - 1;
            }

            int sample = waveBuffer[sampleIdx] & 0xFF;

            // Normalisasi dinamis: deviasi dibagi max(peakDev, 3) * 0.42, dibatasi ke [-0.45, +0.45]
            float rawNorm = ((sample - 128.0f) / Math.max(peakDev, MIN_PEAK_DEV)) * NORM_SCALE;
            float norm = Math.max(-NORM_CLAMP, Math.min(NORM_CLAMP, rawNorm));
            norms[i] = norm;

            float x = ratio * drawW;
            primaryX[i] = x;
            // Primary Wave Line: y = centerY + norm * height
            primaryY[i] = centerY + norm * drawH;
        }

        // 5. Secondary Quasi-Mirrored Harmonic Trace (Offset 3 sampel, amplitudo 72%)
        for (int i = 0; i < numPoints; i++) {
            float ratio = (float) i / (numPoints - 1);
            int mirrorIdx = Math.min(numPoints - 1, i + MIRROR_SAMPLE_OFFSET);
            float mirrorNorm = norms[mirrorIdx];

            mirrorX[i] = ratio * drawW;
            mirrorY[i] = centerY - mirrorNorm * drawH * MIRROR_SCALE;
        }

        // 6. Smoothing Posisi Live Endpoint Dot Y
        float targetDotY = primaryY[numPoints - 1];
        if (Float.isNaN(smoothDotY)) {
            smoothDotY = targetDotY;
        } else {
            smoothDotY += (targetDotY - smoothDotY) * 0.25f;
        }

        return new MarketWaveState(
                numPoints,
                primaryX,
                primaryY,
                mirrorX,
                mirrorY,
                norms,
                centerY,
                peakDev,
                startIdx,
                false,
                drawW,
                smoothDotY
        );
    }

    private MarketWaveState createFlatState(float drawW, float drawH, float centerY, float peakDev, int zeroCrossingIdx) {
        this.smoothDotY = centerY;
        for (int i = 0; i < numPoints; i++) {
            float ratio = (float) i / (numPoints - 1);
            float x = ratio * drawW;
            primaryX[i] = x;
            primaryY[i] = centerY;
            mirrorX[i] = x;
            mirrorY[i] = centerY;
            norms[i] = 0.0f;
        }

        return new MarketWaveState(
                numPoints,
                primaryX,
                primaryY,
                mirrorX,
                mirrorY,
                norms,
                centerY,
                peakDev,
                zeroCrossingIdx,
                true,
                drawW,
                centerY
        );
    }

    public synchronized void reset() {
        this.smoothDotY = Float.NaN;
    }
}
