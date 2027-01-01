package com.edisound.skin.turntableair.test;

import com.edisound.skin.turntableair.bridge.*;
import com.edisound.skin.turntableair.model.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Test Vector & Validasi untuk Modul 0 (Core Models & EdiSoundSkinBridge).
 * Berjalan pada runtime Java 7 murni tanpa dependency pihak ketiga.
 */
public class Modul0TestVector {

    private static int totalTests = 0;
    private static int passedTests = 0;

    public static void main(String[] args) {
        System.out.println("=================================================");
        System.out.println("   MODUL 0 TEST VECTOR: Core Models & Bridge    ");
        System.out.println("=================================================");

        testSkinMode();
        testTrackAndPlaylist();
        testEqPresetsAndEngine();
        testQueueNavigationAndRepeat();
        testLikedMusicAndSearch();
        testSupportProjectMetadata();
        testAudioLevelsAndVisualizerData();

        System.out.println("\n-------------------------------------------------");
        System.out.println("HASIL PENGUJIAN: " + passedTests + "/" + totalTests + " TEST LOLOS (" + (passedTests == totalTests ? "100% SUKSES" : "GAGAL") + ")");
        System.out.println("-------------------------------------------------");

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

    private static void testSkinMode() {
        System.out.println("\n[1] Pengujian SkinMode & Bridge Skin Switching");
        assertEquals("SkinMode.TURNTABLE_AIR id", "turntable-air", SkinMode.TURNTABLE_AIR.getId());
        assertEquals("SkinMode.DEFAULT id", "default-edisound", SkinMode.DEFAULT.getId());
        assertEquals("SkinMode.ZUNE_3D id", "zune-3d", SkinMode.ZUNE_3D.getId());

        assertEquals("SkinMode.fromId('turntable-air')", SkinMode.TURNTABLE_AIR, SkinMode.fromId("turntable-air"));
        assertEquals("SkinMode.fromId('default-edisound')", SkinMode.DEFAULT, SkinMode.fromId("default-edisound"));
        assertEquals("SkinMode.fromId('zune-3d')", SkinMode.ZUNE_3D, SkinMode.fromId("zune-3d"));

        SimpleSkinBridge bridge = new SimpleSkinBridge();
        assertEquals("Initial Bridge Skin", SkinMode.TURNTABLE_AIR, bridge.getCurrentSkin());

        final boolean[] listenerFired = new boolean[1];
        bridge.addSkinChangeListener(new SkinChangeListener() {
            @Override
            public void onSkinChanged(SkinMode newSkin) {
                listenerFired[0] = (newSkin == SkinMode.DEFAULT);
            }
        });

        bridge.switchSkin(SkinMode.DEFAULT);
        assertEquals("Bridge Skin switched to DEFAULT", SkinMode.DEFAULT, bridge.getCurrentSkin());
        assertTrue("SkinChangeListener fired correctly", listenerFired[0]);
    }

    private static void testTrackAndPlaylist() {
        System.out.println("\n[2] Pengujian Track & Playlist Model");
        List<String> tags = new ArrayList<String>();
        tags.add("Lo-Fi");
        tags.add("Vinyl");

        Track t1 = new Track("trk_1", "Midnight Vinyl", "EdiSound Ensemble", "Analog Memories",
                185.5, "/music/midnight.flac", "/covers/midnight.jpg", "[00:00.00] Intro",
                "FLAC", 96000, tags);

        assertEquals("Track Title", "Midnight Vinyl", t1.getTitle());
        assertEquals("Track Artist", "EdiSound Ensemble", t1.getArtist());
        assertEquals("Track Format", "FLAC", t1.getFormat());
        assertEquals("Track Sample Rate", 96000, t1.getSampleRate());
        assertEquals("Track Tags size", 2, t1.getTags().size());

        // Test auto-format resolution
        Track t2 = new Track("trk_2", "Retro Wave", "Synth Guy", null, 120.0,
                "http://example.com/audio/song.mp3?query=1", null, null, null, 0, null);
        assertEquals("Auto resolved format", "MP3", t2.getFormat());

        // Playlist test
        Playlist pl = new Playlist("pl_1", "Favorites 2026", System.currentTimeMillis(), null);
        assertTrue("Add trk_1 to playlist", pl.addTrack("trk_1"));
        assertTrue("Add trk_2 to playlist", pl.addTrack("trk_2"));
        assertTrue("Duplicate prevention", !pl.addTrack("trk_1"));
        assertEquals("Playlist size", 2, pl.size());

        assertTrue("Remove trk_1", pl.removeTrack("trk_1"));
        assertEquals("Playlist size after remove", 1, pl.size());
    }

    private static void testEqPresetsAndEngine() {
        System.out.println("\n[3] Pengujian 5-Band Hardware EQ & Audio Engine Adapter");
        SimpleAudioEngineAdapter engine = new SimpleAudioEngineAdapter();

        assertEquals("Default EQ Preset", EqPreset.VOCAL_FORWARD, engine.getEqPreset());
        float[] gains = engine.getEqGains();
        assertEquals("EQ Band Count", 5, gains.length);
        assertEquals("Vocal Forward Mid-Gain Band 2 (910Hz)", 4.5f, gains[2]);

        engine.setEqPreset(EqPreset.WARM_BASS);
        assertEquals("Set to WARM_BASS", EqPreset.WARM_BASS, engine.getEqPreset());
        assertEquals("Warm Bass Band 0 (60Hz)", 7.0f, engine.getEqGains()[0]);

        // Custom gain adjustments
        engine.setEqGain(0, 10.0f);
        assertEquals("Adjusted Band 0 to 10dB", 10.0f, engine.getEqGains()[0]);
        assertEquals("Preset auto-switched to CUSTOM", EqPreset.CUSTOM, engine.getEqPreset());

        // Test frequency constants
        assertEquals("EQ Freq 0", 60, EqPreset.STANDARD_FREQUENCIES_HZ[0]);
        assertEquals("EQ Freq 1", 230, EqPreset.STANDARD_FREQUENCIES_HZ[1]);
        assertEquals("EQ Freq 2", 910, EqPreset.STANDARD_FREQUENCIES_HZ[2]);
        assertEquals("EQ Freq 3", 3600, EqPreset.STANDARD_FREQUENCIES_HZ[3]);
        assertEquals("EQ Freq 4", 14000, EqPreset.STANDARD_FREQUENCIES_HZ[4]);
    }

    private static void testQueueNavigationAndRepeat() {
        System.out.println("\n[4] Pengujian Navigasi Antrean, Repeat, dan Shuffle");
        SimpleSkinBridge bridge = new SimpleSkinBridge();

        Track t1 = new Track("t1", "Track One", "Artist", "Album", 100.0, null, null, null, null, 44100, null);
        Track t2 = new Track("t2", "Track Two", "Artist", "Album", 120.0, null, null, null, null, 44100, null);
        Track t3 = new Track("t3", "Track Three", "Artist", "Album", 140.0, null, null, null, null, 44100, null);

        List<Track> queue = new ArrayList<Track>();
        queue.add(t1);
        queue.add(t2);
        queue.add(t3);

        bridge.setQueueAndPlay(queue, 0);
        assertEquals("Current track index is 0", 0, bridge.getCurrentTrackIndex());
        assertEquals("Current track is t1", t1, bridge.getCurrentTrack());
        assertTrue("Player is playing", bridge.isPlaying());

        // Next Track
        bridge.nextTrack();
        assertEquals("Next track index is 1", 1, bridge.getCurrentTrackIndex());
        assertEquals("Current track is t2", t2, bridge.getCurrentTrack());

        // Prev Track (< 3 seconds)
        bridge.prevTrack();
        assertEquals("Prev track index is 0", 0, bridge.getCurrentTrackIndex());

        // Repeat ALL wrap around
        bridge.setRepeatMode(RepeatMode.ALL);
        bridge.prevTrack();
        assertEquals("Prev track with Repeat ALL wraps to last track (2)", 2, bridge.getCurrentTrackIndex());

        bridge.nextTrack();
        assertEquals("Next track with Repeat ALL wraps to first track (0)", 0, bridge.getCurrentTrackIndex());

        // Cycle Repeat Mode
        bridge.setRepeatMode(RepeatMode.OFF);
        bridge.cycleRepeatMode();
        assertEquals("Cycle Repeat OFF -> ALL", RepeatMode.ALL, bridge.getRepeatMode());
        bridge.cycleRepeatMode();
        assertEquals("Cycle Repeat ALL -> ONE", RepeatMode.ONE, bridge.getRepeatMode());
        bridge.cycleRepeatMode();
        assertEquals("Cycle Repeat ONE -> OFF", RepeatMode.OFF, bridge.getRepeatMode());

        // Shuffle
        assertTrue("Default shuffle is false", !bridge.isShuffle());
        bridge.toggleShuffle();
        assertTrue("Toggled shuffle is true", bridge.isShuffle());
    }

    private static void testLikedMusicAndSearch() {
        System.out.println("\n[5] Pengujian Pustaka Lagu, Pencarian & Favorit (Liked)");
        SimpleSkinBridge bridge = new SimpleSkinBridge();

        Track t1 = new Track("t1", "Bohemian Rhapsody", "Queen", "A Night at the Opera", 354.0, null, null, null, null, 44100, null);
        Track t2 = new Track("t2", "Hotel California", "Eagles", "Hotel California", 390.0, null, null, null, null, 44100, null);
        Track t3 = new Track("t3", "Radio Ga Ga", "Queen", "The Works", 344.0, null, null, null, null, 44100, null);

        bridge.addTrackToLibrary(t1);
        bridge.addTrackToLibrary(t2);
        bridge.addTrackToLibrary(t3);
        assertEquals("Library track count", 3, bridge.getAllTracks().size());

        // Search test
        List<Track> queenTracks = bridge.searchTracks("queen");
        assertEquals("Search 'queen' returns 2 tracks", 2, queenTracks.size());

        List<Track> califTracks = bridge.searchTracks("california");
        assertEquals("Search 'california' returns 1 track", 1, califTracks.size());

        // Liked test
        assertTrue("Initially not liked", !bridge.isTrackLiked("t1"));
        bridge.toggleLikeTrack("t1");
        assertTrue("Liked after toggle", bridge.isTrackLiked("t1"));
        assertEquals("Liked tracks count is 1", 1, bridge.getLikedTracks().size());

        bridge.toggleLikeTrack("t1");
        assertTrue("Unliked after second toggle", !bridge.isTrackLiked("t1"));
        assertEquals("Liked tracks count is 0", 0, bridge.getLikedTracks().size());
    }

    private static void testSupportProjectMetadata() {
        System.out.println("\n[6] Pengujian Support Project & Donasi Metadata");
        SimpleSkinBridge bridge = new SimpleSkinBridge();

        assertEquals("Support Title", "Support Project", bridge.getSupportTitle());
        assertTrue("Support Subtitle contains SociaBuzz & QRIS", bridge.getSupportSubtitle().contains("SociaBuzz & QRIS"));
        assertEquals("QRIS Store Name", "Toserba Irfan Store", bridge.getQrisStoreName());
        assertEquals("QRIS NMID", "ID1026529262572", bridge.getQrisNmid());
        assertEquals("QRIS Image Asset", "qris-support.jpg", bridge.getQrisImageUri());
        assertEquals("SociaBuzz URL", "https://sociabuzz.com/irfanae", bridge.getSociaBuzzUrl());
    }

    private static void testAudioLevelsAndVisualizerData() {
        System.out.println("\n[7] Pengujian AudioLevels Snapshot & Buffer Data");
        SimpleAudioEngineAdapter engine = new SimpleAudioEngineAdapter();
        engine.play();

        AudioLevels levels = engine.getAudioLevels();
        assertTrue("Bass level > 0", levels.getBass() > 0.0f);
        assertTrue("Mid level > 0", levels.getMid() > 0.0f);
        assertTrue("Wave buffer length == 128", levels.getWave().length == 128);
        assertTrue("Raw frequency buffer length == 128", levels.getRawFreq().length == 128);

        // Test time domain buffer
        byte[] waveBuf = new byte[64];
        engine.getByteTimeDomainData(waveBuf);
        boolean hasDeviation = false;
        for (int i = 0; i < waveBuf.length; i++) {
            if ((waveBuf[i] & 0xFF) != 128) {
                hasDeviation = true;
                break;
            }
        }
        assertTrue("Time-domain buffer contains active wave oscillations", hasDeviation);
    }
}
