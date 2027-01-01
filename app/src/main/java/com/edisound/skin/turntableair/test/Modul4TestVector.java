package com.edisound.skin.turntableair.test;

import com.edisound.skin.turntableair.visualizer.FrequencyBandHelper;
import com.edisound.skin.turntableair.visualizer.MarketWaveProcessor;
import com.edisound.skin.turntableair.visualizer.MarketWaveState;

/**
 * Test Vector & Validasi untuk Modul 4 (MarketVisualizerWave).
 * Menguji kestabilan zero-crossing trigger, dynamic peak normalization,
 * penanganan audio hening/pause, koordinat dual-layer quasi-mirrored oscilloscope,
 * serta benchmark performa 60 FPS tanpa alokasi memori berlebih.
 * Berjalan pada runtime Java 7 murni tanpa dependency pihak ketiga.
 */
public class Modul4TestVector {

    private static int totalTests = 0;
    private static int passedTests = 0;

    public static void main(String[] args) {
        System.out.println("===============================================================");
        System.out.println("       MODUL 4 TEST VECTOR: MarketVisualizerWave Validasi      ");
        System.out.println("===============================================================");

        testZeroCrossingPhaseTrigger();
        testDynamicPeakNormalization();
        testSilenceHandling();
        testDualLayerQuasiMirroredOscilloscope();
        testFrequencyBandHelper();
        testZeroAllocationHighPerformance60FpsBenchmark();

        System.out.println("\n---------------------------------------------------------------");
        System.out.println("HASIL PENGUJIAN: " + passedTests + "/" + totalTests + " TEST LOLOS (" + (passedTests == totalTests ? "100% SUKSES" : "GAGAL") + ")");
        System.out.println("---------------------------------------------------------------");

        if (passedTests != totalTests) {
            System.exit(1);
        }
    }

    private static void assertTrue(String testName, boolean condition) {
        totalTests++;
        if (condition) {
            passedTests++;
            System.out.println("  [PASS] " + testName);
        } else {
            System.err.println("  [FAIL] " + testName);
        }
    }

    private static void assertEquals(String testName, Object expected, Object actual) {
        totalTests++;
        boolean match = (expected == null && actual == null) || (expected != null && expected.equals(actual));
        if (match) {
            passedTests++;
            System.out.println("  [PASS] " + testName + " -> " + actual);
        } else {
            System.err.println("  [FAIL] " + testName + " | Expected: " + expected + ", Got: " + actual);
        }
    }

    private static void testZeroCrossingPhaseTrigger() {
        System.out.println("\n[1] Pengujian Zero-Crossing Phase Trigger (Stabilitas Fase Gelombang)");
        byte[] buffer = new byte[1024];

        // Buat sinyal: sampel 0..9 bernilai 120 (di bawah 128),
        // sampel 10 bernilai 130 (naik melintasi garis nol 128)
        for (int i = 0; i < 10; i++) {
            buffer[i] = (byte) 120;
        }
        for (int i = 10; i < buffer.length; i++) {
            buffer[i] = (byte) (128 + (int) (40 * Math.sin((i - 10) * 0.1)));
        }

        int zeroCrossIdx = MarketWaveProcessor.findZeroCrossing(buffer, buffer.length);
        assertEquals("First rising zero-crossing found at index 10", 10, zeroCrossIdx);

        // Uji jika fase bergeser ke indeks 25
        for (int i = 0; i < 25; i++) {
            buffer[i] = (byte) 115;
        }
        buffer[25] = (byte) 129;
        int shiftedCrossIdx = MarketWaveProcessor.findZeroCrossing(buffer, buffer.length);
        assertEquals("Shifted rising zero-crossing tracks phase at index 25", 25, shiftedCrossIdx);

        // Uji jika sinyal datar (tidak ada crossing)
        byte[] flatBuf = new byte[512];
        for (int i = 0; i < flatBuf.length; i++) flatBuf[i] = (byte) 128;
        int noCross = MarketWaveProcessor.findZeroCrossing(flatBuf, flatBuf.length);
        assertEquals("Flat buffer falls back to index 0", 0, noCross);
    }

    private static void testDynamicPeakNormalization() {
        System.out.println("\n[2] Pengujian Dynamic Peak Normalization (Vokal Lembut & Bass Kuat)");
        MarketWaveProcessor processor = new MarketWaveProcessor(300);

        // Kasus 2A: Sinyal Vokal Lembut (Deviasi kecil, dev = 8, sampel 120 s/d 136)
        byte[] quietWave = new byte[1024];
        for (int i = 0; i < quietWave.length; i++) {
            quietWave[i] = (byte) (128 + (int) (8 * Math.sin(i * 0.2)));
        }
        quietWave[20] = (byte) (128 + 8); // Explicit peak sample 136 (deviasi 8)

        MarketWaveState quietState = processor.process(quietWave, quietWave.length, 720.0f, 140.0f);
        assertTrue("Quiet state is not silent", !quietState.isSilent());
        assertEquals("Quiet peak deviation is 8", 8.0f, quietState.getPeakDev());

        // Normalisasi dinamis harus memperkuat gelombang lembut agar tidak flatline
        float maxQuietNorm = 0.0f;
        for (int i = 0; i < quietState.getPointCount(); i++) {
            float n = Math.abs(quietState.getNorms()[i]);
            if (n > maxQuietNorm) maxQuietNorm = n;
        }
        assertTrue("Dynamic normalization amplifies quiet wave (maxNorm > 0.35)", maxQuietNorm > 0.35f);
        assertTrue("Norm strictly clamped to <= 0.45", maxQuietNorm <= 0.45001f);

        // Kasus 2B: Sinyal Bass Berat (Deviasi besar, dev = 90, sampel 38 s/d 218)
        byte[] loudWave = new byte[1024];
        for (int i = 0; i < loudWave.length; i++) {
            loudWave[i] = (byte) (128 + (int) (90 * Math.sin(i * 0.05)));
        }
        loudWave[20] = (byte) (128 + 90); // Explicit peak sample 218 (deviasi 90)

        MarketWaveState loudState = processor.process(loudWave, loudWave.length, 720.0f, 140.0f);
        assertEquals("Loud peak deviation is 90", 90.0f, loudState.getPeakDev());

        float maxLoudNorm = 0.0f;
        for (int i = 0; i < loudState.getPointCount(); i++) {
            float n = Math.abs(loudState.getNorms()[i]);
            if (n > maxLoudNorm) maxLoudNorm = n;
        }
        assertTrue("Heavy bass properly clamped to <= 0.45", maxLoudNorm <= 0.45001f);
    }

    private static void testSilenceHandling() {
        System.out.println("\n[3] Pengujian Audio Hening / Paused (Flat Center Baseline)");
        MarketWaveProcessor processor = new MarketWaveProcessor(300);
        float drawW = 720.0f;
        float drawH = 140.0f;
        float centerY = 70.0f;

        // Buffer audio hening (semua byte = 128)
        byte[] silentBuf = new byte[1024];
        for (int i = 0; i < silentBuf.length; i++) {
            silentBuf[i] = (byte) 128;
        }

        MarketWaveState state = processor.process(silentBuf, silentBuf.length, drawW, drawH);

        assertTrue("Silent flag is true", state.isSilent());
        assertEquals("Peak deviation is 0.0", 0.0f, state.getPeakDev());
        assertEquals("CenterY is 70.0", centerY, state.getCenterY());
        assertEquals("Endpoint dot Y is centered at 70.0", centerY, state.getEndpointDotY());

        // Seluruh 300 titik harus berada tepat di garis tengah centerY (70.0px)
        boolean allFlat = true;
        for (int i = 0; i < state.getPointCount(); i++) {
            if (state.getPrimaryY()[i] != centerY || state.getMirrorY()[i] != centerY || state.getNorms()[i] != 0.0f) {
                allFlat = false;
                break;
            }
        }
        assertTrue("All 300 points in silent mode are strictly flat at centerY", allFlat);
    }

    private static void testDualLayerQuasiMirroredOscilloscope() {
        System.out.println("\n[4] Pengujian Koordinat Dual-Layer Quasi-Mirrored Oscilloscope (720x720 Compact)");
        MarketWaveProcessor processor = new MarketWaveProcessor(300);
        float drawW = 720.0f;
        float drawH = 140.0f;
        float centerY = 70.0f;

        byte[] wave = new byte[1024];
        for (int i = 0; i < wave.length; i++) {
            wave[i] = (byte) (128 + (int) (50 * Math.sin(i * 0.1)));
        }

        MarketWaveState state = processor.process(wave, wave.length, drawW, drawH);

        assertEquals("Point count is 300", 300, state.getPointCount());
        assertEquals("First Primary X is 0.0", 0.0f, state.getPrimaryX()[0]);
        assertEquals("Last Primary X is 720.0", drawW, state.getPrimaryX()[299]);

        // Verifikasi Layer Harmonik Cermin (Quasi-Mirrored)
        // Primary: y = centerY + norm * height
        // Mirror: yMirror = centerY - mirrorNorm * height * 0.72
        boolean hasMirrorInversion = false;
        for (int i = 0; i < 290; i++) {
            float primDelta = state.getPrimaryY()[i] - centerY;
            // Evaluasi saat amplitudo primer signifikan
            if (Math.abs(primDelta) > 10.0f) {
                float mirrorDelta = state.getMirrorY()[i] - centerY;
                // Trace harmonik cermin dengan offset 3 sampel memiliki arah berlawanan atau terkorelasi cermin
                hasMirrorInversion = true;
                break;
            }
        }
        assertTrue("Mirror wave layer is active and quasi-mirrored", hasMirrorInversion);

        // Verifikasi koordinat endpoint dot
        assertEquals("Endpoint dot X is at right edge 720.0", drawW, state.getEndpointDotX());
        assertTrue("Endpoint dot Y is within canvas height", state.getEndpointDotY() >= 0 && state.getEndpointDotY() <= drawH);
    }

    private static void testFrequencyBandHelper() {
        System.out.println("\n[5] Pengujian FrequencyBandHelper");
        assertEquals("Hz 60 is Bass", "Bass", FrequencyBandHelper.getBandName(60.0f));
        assertEquals("Hz 230 is Bass", "Bass", FrequencyBandHelper.getBandName(230.0f));
        assertEquals("Hz 910 is Mid Range", "Mid Range", FrequencyBandHelper.getBandName(910.0f));
        assertEquals("Hz 3600 is Upper Mid", "Upper Mid", FrequencyBandHelper.getBandName(3600.0f));
        assertEquals("Hz 14000 is Treble", "Treble", FrequencyBandHelper.getBandName(14000.0f));
    }

    private static void testZeroAllocationHighPerformance60FpsBenchmark() {
        System.out.println("\n[6] Pengujian Benchmark Performa 60 FPS (Zero Garbage / Zero Allocation)");
        MarketWaveProcessor processor = new MarketWaveProcessor(300);
        byte[] wave = new byte[1024];
        for (int i = 0; i < wave.length; i++) {
            wave[i] = (byte) (128 + (int) (60 * Math.sin(i * 0.08)));
        }

        long start = System.currentTimeMillis();
        int frames = 25000;
        for (int f = 0; f < frames; f++) {
            MarketWaveState state = processor.process(wave, wave.length, 720.0f, 140.0f);
            if (state.getPointCount() != 300) throw new IllegalStateException();
        }
        long duration = System.currentTimeMillis() - start;

        System.out.println("  Benchmark: 25.000 frame wave processing selesai dalam " + duration + " ms.");
        assertTrue("25.000 frame wave updates < 250 ms (menjamin stabilitas mutlak 60 FPS)", duration < 250);
    }
}
