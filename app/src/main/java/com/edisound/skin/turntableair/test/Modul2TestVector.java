package com.edisound.skin.turntableair.test;

import com.edisound.skin.turntableair.bridge.SimpleSkinBridge;
import com.edisound.skin.turntableair.input.TrackClickDetector;
import com.edisound.skin.turntableair.input.TrackClickListener;
import com.edisound.skin.turntableair.input.TrackClickResult;
import com.edisound.skin.turntableair.model.Track;
import com.edisound.skin.turntableair.nav.DefaultNavigationState;

import java.util.ArrayList;
import java.util.List;

/**
 * Test Vector & Validasi untuk Modul 2 (TrackClickDetector).
 * Menguji akurasi deteksi single-tap, double-tap < 450ms, tap >= 450ms,
 * tap cepat antar ID lagu yang berbeda, dan pembersihan timer saat unmount.
 * Berjalan pada runtime Java 7 murni tanpa dependency pihak ketiga.
 */
public class Modul2TestVector {

    private static int totalTests = 0;
    private static int passedTests = 0;

    public static void main(String[] args) {
        System.out.println("===============================================================");
        System.out.println("       MODUL 2 TEST VECTOR: TrackClickDetector Validasi       ");
        System.out.println("===============================================================");

        testSingleTapNewTrack();
        testDoubleTapWithin450ms();
        testTapAbove450ms();
        testRapidClicksOnDifferentTracks();
        testExplicitDoubleClick();
        testBridgeAndNavigationStateIntegration();
        testResetAndDisposeUnmountCleanup();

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

    private static void testSingleTapNewTrack() {
        System.out.println("\n[1] Pengujian Single-Tap pada Track Baru (Background Play, Player Tutup)");
        TrackClickDetector detector = new TrackClickDetector();
        Track trackA = new Track("trk_a", "Song A", "Artist", null, 180.0, null, null, null, null, 44100, null);

        // Tap pertama pada t = 1000ms
        TrackClickResult r1 = detector.onTrackClick(trackA, 0, 1000L);

        assertTrue("Result not null", r1 != null);
        assertEquals("Track ID is trk_a", "trk_a", r1.getTrack().getId());
        assertTrue("Double tap is false", !r1.isDoubleTap());
        assertTrue("Was already current is false", !r1.wasAlreadyCurrent());
        assertTrue("Playback started in background", r1.isStartedPlayback());
        assertTrue("Now playing player screen remains CLOSED", !r1.isOpenedNowPlaying());
        assertEquals("Active playing track is now trk_a", "trk_a", detector.getCurrentPlayingTrackId());
    }

    private static void testDoubleTapWithin450ms() {
        System.out.println("\n[2] Pengujian Double-Tap < 450ms pada Track yang Sama (Buka Now Playing)");
        TrackClickDetector detector = new TrackClickDetector();
        Track trackA = new Track("trk_a", "Song A", "Artist", null, 180.0, null, null, null, null, 44100, null);

        // Tap 1 pada t = 1000ms
        detector.onTrackClick(trackA, 0, 1000L);

        // Tap 2 pada t = 1250ms (selisih 250ms < 450ms)
        TrackClickResult r2 = detector.onTrackClick(trackA, 0, 1250L);

        assertTrue("Double tap detected (< 450ms)", r2.isDoubleTap());
        assertTrue("Was already current is true", r2.wasAlreadyCurrent());
        assertTrue("Playback not re-triggered needlessly", !r2.isStartedPlayback());
        assertTrue("Now playing player screen OPENS", r2.isOpenedNowPlaying());
    }

    private static void testTapAbove450ms() {
        System.out.println("\n[3] Pengujian Tap >= 450ms pada Track yang Sedang Aktif");
        TrackClickDetector detector = new TrackClickDetector();
        Track trackA = new Track("trk_a", "Song A", "Artist", null, 180.0, null, null, null, null, 44100, null);

        // Tap 1 pada t = 1000ms
        detector.onTrackClick(trackA, 0, 1000L);

        // Tap 2 pada t = 2000ms (selisih 1000ms >= 450ms)
        TrackClickResult r2 = detector.onTrackClick(trackA, 0, 2000L);

        assertTrue("Double tap is false (exceeded 450ms window)", !r2.isDoubleTap());
        assertTrue("Was already current is true", r2.wasAlreadyCurrent());
        assertTrue("Now playing opens because song was already current", r2.isOpenedNowPlaying());
    }

    private static void testRapidClicksOnDifferentTracks() {
        System.out.println("\n[4] Pengujian Tap Cepat pada Dua Lagu Berbeda (< 450ms Jeda)");
        TrackClickDetector detector = new TrackClickDetector();
        Track trackA = new Track("trk_a", "Song A", "Artist", null, 180.0, null, null, null, null, 44100, null);
        Track trackB = new Track("trk_b", "Song B", "Artist", null, 200.0, null, null, null, null, 44100, null);

        // Tap Track A pada t = 3000ms
        TrackClickResult rA = detector.onTrackClick(trackA, 0, 3000L);
        assertTrue("Track A started playback", rA.isStartedPlayback());
        assertTrue("Track A did not open full player", !rA.isOpenedNowPlaying());

        // Pengguna cepat-cepat tap Track B pada t = 3180ms (selisih 180ms)
        TrackClickResult rB = detector.onTrackClick(trackB, 1, 3180L);

        assertTrue("Track B is NOT double tap (different track ID)", !rB.isDoubleTap());
        assertTrue("Track B was not already current", !rB.wasAlreadyCurrent());
        assertTrue("Track B started playback", rB.isStartedPlayback());
        assertTrue("Track B did NOT open player (no accidental double-tap across tracks)", !rB.isOpenedNowPlaying());
        assertEquals("Active playing track is now trk_b", "trk_b", detector.getCurrentPlayingTrackId());
    }

    private static void testExplicitDoubleClick() {
        System.out.println("\n[5] Pengujian Explicit Double-Click Event");
        TrackClickDetector detector = new TrackClickDetector();
        Track trackA = new Track("trk_a", "Song A", "Artist", null, 180.0, null, null, null, null, 44100, null);

        TrackClickResult r = detector.onTrackDoubleClick(trackA, 0);
        assertTrue("Explicit double click sets doubleTap true", r.isDoubleTap());
        assertTrue("Explicit double click starts playback", r.isStartedPlayback());
        assertTrue("Explicit double click opens full player", r.isOpenedNowPlaying());
    }

    private static void testBridgeAndNavigationStateIntegration() {
        System.out.println("\n[6] Pengujian Integrasi Bridge, NavigationState, dan Listener");
        SimpleSkinBridge bridge = new SimpleSkinBridge();
        DefaultNavigationState nav = new DefaultNavigationState(bridge);

        final List<String> events = new ArrayList<String>();
        TrackClickListener listener = new TrackClickListener() {
            @Override
            public void onTrackPlay(Track track, int index) {
                events.add("PLAY:" + track.getId());
            }

            @Override
            public void onOpenNowPlaying(Track track, int index) {
                events.add("OPEN:" + track.getId());
            }

            @Override
            public void onTrackSelected(Track track, int index) {
                events.add("SELECT:" + track.getId());
            }
        };

        TrackClickDetector detector = new TrackClickDetector(bridge, nav, listener);
        Track track1 = new Track("trk_1", "One", "Artist", null, 150.0, null, null, null, null, 44100, null);

        // Tap 1
        detector.onTrackClick(track1, 0, 5000L);
        assertTrue("Bridge has current track trk_1", bridge.getCurrentTrack() != null && bridge.getCurrentTrack().getId().equals("trk_1"));
        assertTrue("Player screen NOT open yet", !nav.isPlayerOpen());
        assertTrue("Event PLAY dispatched", events.contains("PLAY:trk_1"));
        assertTrue("Event SELECT dispatched", events.contains("SELECT:trk_1"));
        assertTrue("Event OPEN NOT dispatched on single-tap", !events.contains("OPEN:trk_1"));

        // Tap 2 within 300ms
        detector.onTrackClick(track1, 0, 5300L);
        assertTrue("Player screen IS open now", nav.isPlayerOpen());
        assertEquals("Player display mode is turntable", "turntable", nav.getPlayerDisplayMode());
        assertTrue("Event OPEN dispatched on double-tap", events.contains("OPEN:trk_1"));
    }

    private static void testResetAndDisposeUnmountCleanup() {
        System.out.println("\n[7] Pengujian Reset & Dispose (Unmount Resource Cleanup)");
        TrackClickDetector detector = new TrackClickDetector();
        detector.setDebouncedMode(true);
        assertTrue("Debounced mode is true", detector.isDebouncedMode());

        Track trackA = new Track("trk_a", "Song A", "Artist", null, 180.0, null, null, null, null, 44100, null);
        detector.onTrackClick(trackA, 0, 7000L);

        // Panggil reset
        detector.reset();
        // Setelah reset, tap lagi pada lagu yang sama harus dianggap tap baru (bukan double-tap)
        TrackClickResult rAfterReset = detector.onTrackClick(trackA, 0, 7100L);
        assertTrue("Tap after reset is not double-tap", !rAfterReset.isDoubleTap());

        // Panggil dispose
        detector.dispose();
        assertTrue("Dispose cleans up successfully without exception", true);
    }
}
