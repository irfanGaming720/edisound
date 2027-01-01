package com.edisound.skin.turntableair.test;

import com.edisound.skin.turntableair.turntable.*;

/**
 * Test Vector & Validasi untuk Modul 5 (TonearmPhysics & VinylPlatterMath).
 * Menguji akurasi kecepatan putaran 33⅓ RPM (200 deg/detik),
 * batas sudut fisik tonearm (park -6°, outer groove 22°, inner groove 33°),
 * preservasi sudut saat pause/resume, sekuens disc-swap 420ms, scrubbing maju/mundur,
 * serta benchmark performa 60 FPS.
 * Berjalan pada runtime Java 7 murni tanpa dependency pihak ketiga.
 */
public class Modul5TestVector {

    private static int totalTests = 0;
    private static int passedTests = 0;

    public static void main(String[] args) {
        System.out.println("===============================================================");
        System.out.println("       MODUL 5 TEST VECTOR: TonearmPhysics & VinylPlatter      ");
        System.out.println("===============================================================");

        testPlatterRotation33Rpm();
        testPlatterPauseResumePreservation();
        testTonearmPhysicalAngles();
        testTonearmDropInSettleSequence();
        testDiscSwapTrackChangeSequence();
        testScrubbingForwardAndBackward();
        testFullTurntableControllerIntegration();
        testHighPerformance60FpsSimulationBenchmark();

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

    private static void assertEqualsDouble(String testName, double expected, double actual, double delta) {
        totalTests++;
        boolean match = Math.abs(expected - actual) <= delta;
        if (match) {
            passedTests++;
            System.out.println("  [PASS] " + testName + " -> " + String.format("%.2f", actual));
        } else {
            System.err.println("  [FAIL] " + testName + " | Expected: " + expected + ", Got: " + actual);
        }
    }

    private static void testPlatterRotation33Rpm() {
        System.out.println("\n[1] Pengujian Kecepatan Putar Piringan 33⅓ RPM (200.0 deg/detik)");
        assertEqualsDouble("Angular speed is 200.0 deg/sec", 200.0, VinylPlatterMath.ROTATION_SPEED_DEG_PER_SEC, 0.001);

        // Putaran dalam 1.0 detik = 200.0 derajat
        double angle1s = VinylPlatterMath.stepPlatterAngle(0.0, 1.0, true);
        assertEqualsDouble("Angle after 1.0s is 200.0°", 200.0, angle1s, 0.001);

        // Tepat 1 putaran penuh 360° dalam 1.80 detik (200 * 1.8 = 360 -> wrap ke 0)
        double angle1Rev = VinylPlatterMath.stepPlatterAngle(0.0, 1.8, true);
        assertEqualsDouble("1 full revolution in 1.8s wraps to 0.0°", 0.0, angle1Rev, 0.001);

        // 10 detik pemutaran kontinu (2000° -> 2000 % 360 = 200°)
        double angle10s = VinylPlatterMath.stepPlatterAngle(0.0, 10.0, true);
        assertEqualsDouble("Angle after 10.0s wraps without overflow to 200.0°", 200.0, angle10s, 0.001);
    }

    private static void testPlatterPauseResumePreservation() {
        System.out.println("\n[2] Pengujian Preservasi Sudut saat Pause / Resume (Zero Jump)");
        double angle = 0.0;

        // Putar selama 0.5 detik -> 100°
        angle = VinylPlatterMath.stepPlatterAngle(angle, 0.5, true);
        assertEqualsDouble("Angle at 0.5s is 100.0°", 100.0, angle, 0.001);

        // Pause selama 5 detik penuh -> Sudut harus tetap beku di 100.0°
        for (int i = 0; i < 50; i++) {
            angle = VinylPlatterMath.stepPlatterAngle(angle, 0.1, false);
        }
        assertEqualsDouble("Angle remained frozen at 100.0° during 5s pause", 100.0, angle, 0.001);

        // Resume pemutaran selama 0.5 detik -> Melanjutkan dari 100° ke 200°
        angle = VinylPlatterMath.stepPlatterAngle(angle, 0.5, true);
        assertEqualsDouble("Angle resumed seamlessly from 100° to 200.0°", 200.0, angle, 0.001);
    }

    private static void testTonearmPhysicalAngles() {
        System.out.println("\n[3] Pengujian Sudut Fisik Tonearm (Park, Outer Groove, Inner Groove)");
        assertEqualsDouble("Park Angle is -6.0°", -6.0, TonearmPhysics.PARK_ANGLE, 0.001);
        assertEqualsDouble("Outer Groove Angle is 22.0°", 22.0, TonearmPhysics.OUTER_GROOVE_ANGLE, 0.001);
        assertEqualsDouble("Inner Groove Angle is 33.0°", 33.0, TonearmPhysics.INNER_GROOVE_ANGLE, 0.001);

        // Target saat parkir / tidak engaged -> -6.0°
        double targetPark = TonearmPhysics.calculateTargetAngle(50.0, 200.0, false);
        assertEqualsDouble("Target angle while disengaged is -6.0°", -6.0, targetPark, 0.001);

        // Target saat awal lagu (0% progress) -> 22.0°
        double targetStart = TonearmPhysics.calculateTargetAngle(0.0, 200.0, true);
        assertEqualsDouble("Target angle at 0% progress is 22.0°", 22.0, targetStart, 0.001);

        // Target saat pertengahan lagu (50% progress) -> 27.5°
        double targetMid = TonearmPhysics.calculateTargetAngle(100.0, 200.0, true);
        assertEqualsDouble("Target angle at 50% progress is 27.5°", 27.5, targetMid, 0.001);

        // Target saat akhir lagu (100% progress) -> 33.0°
        double targetEnd = TonearmPhysics.calculateTargetAngle(200.0, 200.0, true);
        assertEqualsDouble("Target angle at 100% progress is 33.0°", 33.0, targetEnd, 0.001);
    }

    private static void testTonearmDropInSettleSequence() {
        System.out.println("\n[4] Pengujian Transisi Mekanis Drop-In Tonearm (~550ms)");
        TonearmPhysics tonearm = new TonearmPhysics();
        assertEqualsDouble("Initial angle is park -6.0°", -6.0, tonearm.getCurrentAngle(), 0.001);
        assertTrue("Initially not tracking groove", !tonearm.isTrackingGroove());

        // Mulai pemutaran (isPlaying = true)
        // Jalankan update 300ms (< 550ms): jarum sedang mendarat, trackingGroove belum aktif
        for (int i = 0; i < 3; i++) {
            tonearm.update(0.1, true, 0.0, 200.0);
        }
        assertTrue("Arm is engaged during drop-in", tonearm.isArmEngaged());
        assertTrue("Tracking groove is false at 300ms (< 550ms)", !tonearm.isTrackingGroove());
        assertTrue("Current angle has moved away from park (> -6.0°)", tonearm.getCurrentAngle() > -6.0);

        // Lanjutkan sampai lewat 550ms (total 700ms)
        for (int i = 0; i < 4; i++) {
            tonearm.update(0.1, true, 0.0, 200.0);
        }
        assertTrue("Tracking groove settles to true after 550ms", tonearm.isTrackingGroove());
        assertEqualsDouble("Current angle settles squarely near outer groove 22.0°", 22.0, tonearm.getCurrentAngle(), 0.5);
    }

    private static void testDiscSwapTrackChangeSequence() {
        System.out.println("\n[5] Pengujian Sekuens Disc-Swap saat Pergantian Lagu (~420ms)");
        TonearmPhysics tonearm = new TonearmPhysics();
        // Kondisikan tonearm sedang tracking lagu lama
        for (int i = 0; i < 10; i++) {
            tonearm.update(0.1, true, 50.0, 200.0);
        }
        assertTrue("Tracking track 1", tonearm.isTrackingGroove());

        // Pengguna menekan Next Track -> Ganti lagu ke "track_2"
        tonearm.onTrackChanged("track_2", true);
        assertTrue("isSwapping is true", tonearm.isSwapping());
        assertTrue("Tonearm lifts off disc immediately (armEngaged is false)", !tonearm.isArmEngaged());

        // Simulasi 200ms saat disc sedang bergeser (< 420ms)
        tonearm.update(0.2, true, 0.0, 200.0);
        assertTrue("Still swapping at 200ms", tonearm.isSwapping());
        assertTrue("Arm remains lifted", !tonearm.isArmEngaged());

        // Lanjutkan 300ms lagi (total 500ms > 420ms)
        tonearm.update(0.3, true, 0.0, 200.0);
        assertTrue("Swapping finished after 420ms", !tonearm.isSwapping());
        assertTrue("Arm drops in onto new disc (armEngaged becomes true)", tonearm.isArmEngaged());
    }

    private static void testScrubbingForwardAndBackward() {
        System.out.println("\n[6] Pengujian Peredam Tonearm saat Scrubbing Maju & Mundur");
        TonearmPhysics tonearm = new TonearmPhysics();
        // Settle di posisi awal (detik 10 / 200s -> ~22.55°)
        for (int i = 0; i < 10; i++) {
            tonearm.update(0.1, true, 10.0, 200.0);
        }
        assertEqualsDouble("Settled near start", 22.55, tonearm.getCurrentAngle(), 0.5);

        // 1. Scrubbing Maju: Pengguna menggeser slider ke detik 180 (90% progress)
        // Target angle langsung melompat ke 22 + 0.9 * 11 = 31.9°
        tonearm.update(0.016, true, 180.0, 200.0);
        assertEqualsDouble("Target angle jumps to 31.9°", 31.9, tonearm.getTargetAngle(), 0.01);
        // Current angle teredam halus (tidak langsung 31.9° dalam 16ms)
        assertTrue("Current angle moves smoothly (> 22.55°)", tonearm.getCurrentAngle() > 22.55);
        assertTrue("Current angle has not jumped instantly to 31.9°", tonearm.getCurrentAngle() < 31.9);

        // Berikan waktu settle 400ms
        for (int i = 0; i < 25; i++) {
            tonearm.update(0.016, true, 180.0, 200.0);
        }
        assertEqualsDouble("Current angle smoothly settled at 31.9°", 31.9, tonearm.getCurrentAngle(), 0.2);

        // 2. Scrubbing Mundur: Pengguna melompat kembali ke detik 20 (10% progress -> target 23.1°)
        tonearm.update(0.016, true, 20.0, 200.0);
        assertEqualsDouble("Target angle jumps back to 23.1°", 23.1, tonearm.getTargetAngle(), 0.01);
        // Settle mundur
        for (int i = 0; i < 25; i++) {
            tonearm.update(0.016, true, 20.0, 200.0);
        }
        assertEqualsDouble("Current angle smoothly settled back to 23.1°", 23.1, tonearm.getCurrentAngle(), 0.2);
    }

    private static void testFullTurntableControllerIntegration() {
        System.out.println("\n[7] Pengujian Integrasi TurntableController Lengkap");
        TurntableController controller = new TurntableController();

        // Frame 1: Belum play
        TurntableSimulationState s0 = controller.update(0.016, false, 0.0, 200.0);
        assertTrue("Not spinning when paused", !s0.isSpinning());
        assertEqualsDouble("Platter angle is 0.0", 0.0, s0.getPlatterAngleDeg(), 0.001);
        assertEqualsDouble("Tonearm at park -6.0°", -6.0, s0.getTonearmAngleDeg(), 0.001);

        // Mulai play selama 1.0 detik
        for (int i = 0; i < 60; i++) {
            controller.update(0.01667, true, 50.0, 200.0);
        }
        TurntableSimulationState s1 = controller.update(0.01667, true, 50.0, 200.0);
        assertTrue("Platter is spinning actively", s1.isSpinning());
        assertTrue("Platter angle has rotated (> 0°)", s1.getPlatterAngleDeg() > 0.0);
        assertTrue("Arm is engaged", s1.isArmEngaged());
        assertEqualsDouble("Progress is 0.25", 0.25, s1.getProgress(), 0.001);
    }

    private static void testHighPerformance60FpsSimulationBenchmark() {
        System.out.println("\n[8] Pengujian Benchmark 60 FPS Turntable Update Loop");
        TurntableController controller = new TurntableController();

        long start = System.currentTimeMillis();
        int frames = 50000;
        for (int i = 0; i < frames; i++) {
            double time = (i * 0.016) % 200.0;
            TurntableSimulationState state = controller.update(0.016, true, time, 200.0);
            if (state == null) throw new IllegalStateException();
        }
        long duration = System.currentTimeMillis() - start;

        System.out.println("  Benchmark: 50.000 frame turntable updates selesai dalam " + duration + " ms.");
        assertTrue("50.000 frame updates < 150 ms (kestabilan tinggi 60 FPS)", duration < 150);
    }
}
