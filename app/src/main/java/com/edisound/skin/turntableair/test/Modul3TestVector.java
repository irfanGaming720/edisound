package com.edisound.skin.turntableair.test;

import com.edisound.skin.turntableair.lyrics.*;
import com.edisound.skin.turntableair.model.LyricLine;

import java.util.ArrayList;
import java.util.List;

/**
 * Test Vector & Validasi untuk Modul 3 (LyricsSweepAndRipple & LrcParser).
 * Menguji akurasi parsing LRC (multi-timestamp, milidetik 1/2/3 digit),
 * sinkronisasi waktu maju/mundur (scrubbing), vocal pace progress sweep,
 * serta gelombang Gaussian micro-sinusoidal ripple (±1.8px).
 * Berjalan pada runtime Java 7 murni tanpa dependency pihak ketiga.
 */
public class Modul3TestVector {

    private static int totalTests = 0;
    private static int passedTests = 0;

    public static void main(String[] args) {
        System.out.println("===============================================================");
        System.out.println("       MODUL 3 TEST VECTOR: LyricsSweepAndRipple Validasi      ");
        System.out.println("===============================================================");

        testLrcParsingStandardAndMetadata();
        testLrcMultiTimestampAndPrecision();
        testTimeSynchronizationAndScrubbing();
        testNaturalVocalPaceProgressSweep();
        testGaussianMicroSinusoidalRippleMath();
        testColorIlluminationTransition();
        testLyricSyncEngineIntegration();
        testHighPerformance60FpsBenchmark();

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

    private static void testLrcParsingStandardAndMetadata() {
        System.out.println("\n[1] Pengujian Parsing LRC Standar & Filter Metadata");
        String lrc = 
            "[ti:EdiSound Theme]\n" +
            "[ar:Irfan Store]\n" +
            "[al:Turntable Collection]\n" +
            "[00:05.50] Hello analog world\n" +
            "[00:12.00] Spinning on the turntable\n" +
            "[00:20.75] Sound of vinyl grooves\n";

        List<LyricLine> lyrics = LrcParser.parseLrc(lrc);
        assertEquals("Total parsed lines excluding metadata is 3", 3, lyrics.size());

        assertEquals("Line 0 id", 0, lyrics.get(0).getId());
        assertEquals("Line 0 text", "Hello analog world", lyrics.get(0).getText());
        assertEquals("Line 0 timeSeconds", 5.5, lyrics.get(0).getTimeSeconds());

        assertEquals("Line 1 id", 1, lyrics.get(1).getId());
        assertEquals("Line 1 text", "Spinning on the turntable", lyrics.get(1).getText());
        assertEquals("Line 1 timeSeconds", 12.0, lyrics.get(1).getTimeSeconds());

        assertEquals("Line 2 text", "Sound of vinyl grooves", lyrics.get(2).getText());
        assertEquals("Line 2 timeSeconds", 20.75, lyrics.get(2).getTimeSeconds());

        assertEquals("Format time 5.5s", "00:05", LrcParser.formatTime(5.5));
        assertEquals("Format time 85s", "01:25", LrcParser.formatTime(85.0));
    }

    private static void testLrcMultiTimestampAndPrecision() {
        System.out.println("\n[2] Pengujian Multi-Timestamp per Baris & Presisi Milidetik");
        String lrc = 
            "[00:30.5][00:50.500] Repeat chorus line\n" +
            "[00:10.25] Early verse\n";

        List<LyricLine> lyrics = LrcParser.parseLrc(lrc);
        assertEquals("Total lines generated after multi-timestamp expansion is 3", 3, lyrics.size());

        // Pengurutan kronologis: 10.25 -> 30.50 -> 50.50
        assertEquals("First chronologically is Early verse", "Early verse", lyrics.get(0).getText());
        assertEquals("First timestamp is 10.25s", 10.25, lyrics.get(0).getTimeSeconds());

        assertEquals("Second is Repeat chorus line (30.5s)", "Repeat chorus line", lyrics.get(1).getText());
        assertEquals("Second timestamp is 30.5s", 30.5, lyrics.get(1).getTimeSeconds());

        assertEquals("Third is Repeat chorus line (50.5s)", "Repeat chorus line", lyrics.get(2).getText());
        assertEquals("Third timestamp is 50.5s", 50.5, lyrics.get(2).getTimeSeconds());
    }

    private static void testTimeSynchronizationAndScrubbing() {
        System.out.println("\n[3] Pengujian Sinkronisasi Waktu & Scrubbing (Maju / Mundur)");
        String lrc = 
            "[00:10.00] Line One\n" +
            "[00:20.00] Line Two\n" +
            "[00:30.00] Line Three\n";
        List<LyricLine> lyrics = LrcParser.parseLrc(lrc);

        // Sebelum lagu mulai (t = 2.0s) -> baris 0
        assertEquals("Index at t=2.0s is 0", 0, LrcParser.getCurrentLyricIndex(lyrics, 2.0));

        // Tepat di awal baris 1 (t = 10.0s) -> baris 0
        assertEquals("Index at t=10.0s is 0", 0, LrcParser.getCurrentLyricIndex(lyrics, 10.0));

        // Pertengahan baris 1 (t = 15.0s) -> baris 0
        assertEquals("Index at t=15.0s is 0", 0, LrcParser.getCurrentLyricIndex(lyrics, 15.0));

        // Melompat maju ke baris 2 (t = 24.5s) -> baris 1
        assertEquals("Index at t=24.5s is 1", 1, LrcParser.getCurrentLyricIndex(lyrics, 24.5));

        // Melompat maju ke baris 3 (t = 35.0s) -> baris 2
        assertEquals("Index at t=35.0s is 2", 2, LrcParser.getCurrentLyricIndex(lyrics, 35.0));

        // Scrubbing mundur kembali ke t = 11.2s -> baris 0
        assertEquals("Scrubbing back to t=11.2s is 0", 0, LrcParser.getCurrentLyricIndex(lyrics, 11.2));
    }

    private static void testNaturalVocalPaceProgressSweep() {
        System.out.println("\n[4] Pengujian Natural Vocal Pace Progress Sweep");
        double lineTime = 10.0;
        double nextTime = 16.0;
        String text = "Spinning around the vinyl edge";
        double totalDuration = 200.0;

        // Pada t = lineTime (10.0s): progress harus tepat 0.0
        double pStart = LyricsSweepAndRipple.calculateLyricProgress(10.0, lineTime, nextTime, text, totalDuration);
        assertEquals("Progress at start is 0.0", 0.0, pStart);

        // Sebelum t = lineTime: progress clamped di 0.0
        double pBefore = LyricsSweepAndRipple.calculateLyricProgress(8.0, lineTime, nextTime, text, totalDuration);
        assertEquals("Progress before start is clamped to 0.0", 0.0, pBefore);

        // Pada pertengahan vokal: progress harus berada di antara 0.0 dan 1.0
        double pMid = LyricsSweepAndRipple.calculateLyricProgress(11.5, lineTime, nextTime, text, totalDuration);
        assertTrue("Progress mid-vocal > 0.0", pMid > 0.0);
        assertTrue("Progress mid-vocal < 1.0", pMid < 1.0);

        // Saat jeda instrumen sebelum baris berikutnya (misal t = 15.5s): progress harus menahan stabil di 1.0
        double pPause = LyricsSweepAndRipple.calculateLyricProgress(15.5, lineTime, nextTime, text, totalDuration);
        assertEquals("Progress holds steady at 1.0 during instrumental gap", 1.0, pPause);
    }

    private static void testGaussianMicroSinusoidalRippleMath() {
        System.out.println("\n[5] Pengujian Matematika Gaussian Micro-Sinusoidal Ripple (±1.8px)");
        String text = "Analog Acoustics";

        // Kasus 1: progress = 0.0 -> Semua karakter flat y = 0.0px
        CharacterRippleState[] rZero = LyricsSweepAndRipple.computeCharacterRipples(text, 0.0);
        assertEquals("rZero character count", text.length(), rZero.length);
        for (int i = 0; i < rZero.length; i++) {
            assertEquals("yOffset at progress 0 is 0.0", 0.0, rZero[i].getYOffset());
            assertTrue("Not fully illuminated at 0", !rZero[i].isFullyIlluminated());
        }

        // Kasus 2: progress = 1.0 -> Semua karakter menetap datar y = 0.0px dan fully illuminated
        CharacterRippleState[] rOne = LyricsSweepAndRipple.computeCharacterRipples(text, 1.0);
        for (int i = 0; i < rOne.length; i++) {
            assertEquals("yOffset at progress 1.0 is flat 0.0", 0.0, rOne[i].getYOffset());
            assertTrue("Fully illuminated at progress 1.0", rOne[i].isFullyIlluminated());
            assertEquals("Red is active 15", 15, rOne[i].getRed());
            assertEquals("Green is active 23", 23, rOne[i].getGreen());
            assertEquals("Blue is active 42", 42, rOne[i].getBlue());
        }

        // Kasus 3: progress = 0.45 (Sedang menyapu) -> Verifikasi batas ±1.8px
        CharacterRippleState[] rMid = LyricsSweepAndRipple.computeCharacterRipples(text, 0.45);
        boolean hasNonZeroWave = false;
        for (int i = 0; i < rMid.length; i++) {
            double y = rMid[i].getYOffset();
            assertTrue("yOffset strictly within [-1.8px, +1.8px]", Math.abs(y) <= 1.80001);
            if (Math.abs(y) > 0.05) {
                hasNonZeroWave = true;
            }
        }
        assertTrue("Wave ripple generates dynamic non-zero displacement near leading edge", hasNonZeroWave);
    }

    private static void testColorIlluminationTransition() {
        System.out.println("\n[6] Pengujian Transisi Warna Iluminasi (Slate 400 -> Slate 900)");
        String text = "ABCDEFGHIJ"; // 10 karakter

        // Pada progress 0.5:
        // Karakter awal (i = 0, charRatio = 0.0, diff = 0.50 >= 0.03) -> Active #0F172A (15, 23, 42)
        // Karakter akhir (i = 9, charRatio = 1.0, diff = -0.50 <= -0.03) -> Muted #94A3B8 (148, 163, 184)
        CharacterRippleState[] ripples = LyricsSweepAndRipple.computeCharacterRipples(text, 0.5);

        CharacterRippleState firstChar = ripples[0];
        assertTrue("First char is fully illuminated", firstChar.isFullyIlluminated());
        assertEquals("First char Red is 15", 15, firstChar.getRed());
        assertEquals("First char Green is 23", 23, firstChar.getGreen());
        assertEquals("First char Blue is 42", 42, firstChar.getBlue());

        CharacterRippleState lastChar = ripples[ripples.length - 1];
        assertTrue("Last char is not illuminated yet", !lastChar.isFullyIlluminated());
        assertEquals("Last char Red is 148", 148, lastChar.getRed());
        assertEquals("Last char Green is 163", 163, lastChar.getGreen());
        assertEquals("Last char Blue is 184", 184, lastChar.getBlue());
    }

    private static void testLyricSyncEngineIntegration() {
        System.out.println("\n[7] Pengujian LyricSyncEngine Integrasi & Listeners");
        LyricSyncEngine engine = new LyricSyncEngine();
        String lrc = 
            "[00:05.00] Line Alpha\n" +
            "[00:10.00] Line Beta\n";
        engine.loadLrc(lrc);

        final List<String> lineEvents = new ArrayList<String>();
        engine.addListener(new LyricSyncListener() {
            @Override
            public void onLineChanged(int lineIndex, LyricLine activeLine) {
                lineEvents.add("LINE:" + lineIndex + ":" + activeLine.getText());
            }

            @Override
            public void onProgressUpdate(int lineIndex, double progress, CharacterRippleState[] characterRipples) {
                // Event progress 60 FPS
            }
        });

        // Update t = 6.0s
        engine.updateTime(6.0, 100.0);
        assertEquals("Current line index is 0", 0, engine.getCurrentLyricIndex());
        assertEquals("Current line text is Line Alpha", "Line Alpha", engine.getCurrentLyricLine().getText());
        assertTrue("Line change event fired for Alpha", lineEvents.contains("LINE:0:Line Alpha"));
        assertTrue("Ripples array length is 10", engine.getCurrentRipples().length == 10);

        // Update t = 11.0s (Line Beta)
        engine.updateTime(11.0, 100.0);
        assertEquals("Current line index is 1", 1, engine.getCurrentLyricIndex());
        assertEquals("Current line text is Line Beta", "Line Beta", engine.getCurrentLyricLine().getText());
        assertTrue("Line change event fired for Beta", lineEvents.contains("LINE:1:Line Beta"));
    }

    private static void testHighPerformance60FpsBenchmark() {
        System.out.println("\n[8] Pengujian Benchmark Performa 60 FPS (Zero Overhead / Garbage)");
        String longLine = "This is a long lyrical phrase with rich vocal expressions and micro sinusoidal ripples";

        long start = System.currentTimeMillis();
        int iterations = 25000;
        for (int i = 0; i < iterations; i++) {
            double p = (i % 100) / 100.0;
            CharacterRippleState[] ripples = LyricsSweepAndRipple.computeCharacterRipples(longLine, p);
            // Akses hasil agar tidak di-optimize out oleh JVM
            if (ripples.length == 0) throw new IllegalStateException();
        }
        long duration = System.currentTimeMillis() - start;

        System.out.println("  Benchmark: 25.000 kalkulasi gelombang ripple selesai dalam " + duration + " ms.");
        assertTrue("25.000 evaluasi ripple < 350 ms (menjamin stabilitas 60 FPS)", duration < 350);
    }
}
