package com.edisound.skin.zune3d.test;

import com.edisound.skin.zune3d.model.Album;
import com.edisound.skin.zune3d.model.EqPreset;
import com.edisound.skin.zune3d.model.LyricLine;
import com.edisound.skin.zune3d.model.PlaybackState;
import com.edisound.skin.zune3d.model.Playlist;
import com.edisound.skin.zune3d.model.PlaylistTrackRef;
import com.edisound.skin.zune3d.model.SkinConfig;
import com.edisound.skin.zune3d.model.Track;
import com.edisound.skin.zune3d.model.WallpaperMode;
import com.edisound.skin.zune3d.model.WallpaperSettings;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Pure Java 7 Invariant Test Suite for Zune 3D Modul 1 (Domain Models & Configuration).
 * Can be executed on standard Java 7+ command line without external test dependencies.
 */
public class ModelInvariantTest {

    private static int testsPassed = 0;
    private static int testsFailed = 0;

    private static void assertTrue(String testName, boolean condition) {
        if (condition) {
            System.out.println("[PASS] " + testName);
            testsPassed++;
        } else {
            System.err.println("[FAIL] " + testName);
            testsFailed++;
        }
    }

    private static void assertEquals(String testName, Object expected, Object actual) {
        boolean match = (expected == null && actual == null) || (expected != null && expected.equals(actual));
        if (match) {
            System.out.println("[PASS] " + testName);
            testsPassed++;
        } else {
            System.err.println("[FAIL] " + testName + " - Expected: " + expected + ", Actual: " + actual);
            testsFailed++;
        }
    }

    public static void main(String[] args) {
        System.out.println("=== RUNNING ZUNE 3D MODUL 1 JAVA 7 INVARIANT TESTS ===");

        testTrackModel();
        testAlbumModel();
        testPlaylistModel();
        testLyricLineModel();
        testEqPresetModel();
        testWallpaperSettings();
        testPlaybackState();
        testSkinConfigInvariants();

        System.out.println("\n=== TEST SUMMARY ===");
        System.out.println("Passed: " + testsPassed);
        System.out.println("Failed: " + testsFailed);

        if (testsFailed > 0) {
            System.exit(1);
        } else {
            System.out.println("ALL JAVA 7 DOMAIN MODEL INVARIANTS SATISFIED ✅");
        }
    }

    private static void testTrackModel() {
        Track t1 = new Track(0, "Turnin on the Screw", 320);
        assertEquals("Track title matches", "Turnin on the Screw", t1.getTitle());
        assertEquals("Track duration text formatted", "5:20", t1.getDurationText());
        assertEquals("Track duration in ms", 320000L, t1.getDurationMs());

        Track t2 = new Track(1, "Make It Wit Chu", 290000L);
        assertEquals("Track duration from ms text", "4:50", t2.getDurationText());
        assertEquals("Track seconds calculated", 290, t2.getDurationSeconds());

        assertTrue("Track equality based on ID", t1.equals(new Track(0, "Other Name", 100)));
    }

    private static void testAlbumModel() {
        List<Track> tracks = new ArrayList<Track>();
        tracks.add(new Track(0, "Track 1", 180));
        tracks.add(new Track(1, "Track 2", 210));

        Album album = new Album("album-1", "Era Vulgaris", "QOTSA", 2007, "Rock",
                "#00F0FF", "#1E293B", "rock", 5, tracks);

        assertEquals("Album track count", 2, album.getTrackCount());
        assertEquals("Album track 0 found", "Track 1", album.getTrack(0).getTitle());
        assertEquals("Album find track by id", "Track 2", album.findTrackById(1).getTitle());
        assertEquals("Album accent color parsed to ARGB", 0xFF00F0FF, album.getAccentColorArgb());
        assertEquals("Album secondary color parsed to ARGB", 0xFF1E293B, album.getSecondaryColorArgb());

        // Test unmodifiable list protection
        try {
            album.getTracks().add(new Track(2, "Hacked Track", 100));
            assertTrue("Album tracks must be unmodifiable", false);
        } catch (UnsupportedOperationException e) {
            assertTrue("Album tracks list is protected from direct mutation", true);
        }
    }

    private static void testPlaylistModel() {
        Playlist likedMusic = new Playlist(Playlist.LIKED_MUSIC_ID, "Liked Music", true, 1700000000000L);
        assertTrue("Liked music is recognized as system playlist", likedMusic.isSystem());
        assertTrue("Liked music is recognized as liked music", likedMusic.isLikedMusic());

        // Protection test: cannot rename system playlist
        likedMusic.setTitle("Renamed Music");
        assertEquals("System playlist title is protected against rename", "Liked Music", likedMusic.getTitle());

        // Adding tracks to playlist
        PlaylistTrackRef ref1 = new PlaylistTrackRef("album-1", 0);
        PlaylistTrackRef ref2 = new PlaylistTrackRef("album-2", 3);
        likedMusic.addTrack(ref1);
        likedMusic.addTrack(ref2);

        assertEquals("Playlist track count after adding", 2, likedMusic.getTrackCount());
        assertTrue("Playlist contains track ref1", likedMusic.containsTrack("album-1", 0));
        assertTrue("Playlist does not contain non-existent track", !likedMusic.containsTrack("album-1", 1));

        likedMusic.removeTrackRef("album-1", 0);
        assertEquals("Playlist track count after removing", 1, likedMusic.getTrackCount());

        // Custom playlist test
        Playlist custom = new Playlist("custom-1", "My Roadtrip", false, System.currentTimeMillis());
        custom.setTitle("My Roadtrip 2026");
        assertEquals("Custom playlist title can be renamed", "My Roadtrip 2026", custom.getTitle());
    }

    private static void testLyricLineModel() {
        LyricLine line1 = new LyricLine(12.5f, "You wanna know if I know why");
        assertEquals("LyricLine time ms from seconds", 12500L, line1.getTimeMs());
        assertEquals("LyricLine text matches", "You wanna know if I know why", line1.getText());

        LyricLine line2 = new LyricLine(5000L, "Intro music");
        List<LyricLine> list = new ArrayList<LyricLine>();
        list.add(line1);
        list.add(line2);
        Collections.sort(list);

        assertEquals("LyricLine sorted naturally by timestamp", line2, list.get(0));
        assertEquals("LyricLine second item is line1", line1, list.get(1));
    }

    private static void testEqPresetModel() {
        EqPreset[] defaults = EqPreset.createDefaultPresets();
        assertEquals("Default preset count", 6, defaults.length);

        EqPreset flat = defaults[1];
        assertEquals("Flat preset name", "Flat", flat.getName());
        assertTrue("Flat preset all bands 0dB", flat.matches(new int[] { 0, 0, 0, 0, 0 }));

        EqPreset bassBoost = defaults[2];
        assertEquals("Bass boost 60Hz band gain is +5dB", 5, bassBoost.getBandGain(0));

        // Test gain clamping
        EqPreset custom = new EqPreset("Extreme", new int[] { 30, -50, 0, 10, -5 });
        assertEquals("Upper gain clamped to +12dB", 12, custom.getBandGain(0));
        assertEquals("Lower gain clamped to -12dB", -12, custom.getBandGain(1));
    }

    private static void testWallpaperSettings() {
        WallpaperSettings settings = new WallpaperSettings(WallpaperMode.SHUFFLE, "photo-42");
        assertEquals("Wallpaper mode matches", WallpaperMode.SHUFFLE, settings.getMode());
        assertEquals("Wallpaper photo id matches", "photo-42", settings.getActiveWallpaperId());

        WallpaperMode parsed = WallpaperMode.fromString("album_art", WallpaperMode.FIXED);
        assertEquals("WallpaperMode parsed from string", WallpaperMode.ALBUM_ART, parsed);
    }

    private static void testPlaybackState() {
        Track track = new Track(0, "Grace Kelly", 187);
        Album album = new Album("mika-1", "Life in Cartoon Motion", "MIKA", 2007, "Pop",
                "#FF0055", "#000000", "pop", 5, Arrays.asList(track));

        PlaybackState state = new PlaybackState(true, false, album, track, 0, 0, 93500L, 187000L);
        assertTrue("PlaybackState is playing", state.isPlaying());
        assertTrue("PlaybackState is not paused", !state.isPaused());
        assertEquals("PlaybackState elapsed seconds", 93, state.getElapsedSeconds());
        assertEquals("PlaybackState duration seconds", 187, state.getDurationSeconds());
        assertTrue("PlaybackState progress ratio is ~0.5", Math.abs(0.5f - state.getProgressRatio()) < 0.01f);
    }

    private static void testSkinConfigInvariants() {
        assertEquals("Viewport width is 720", 720, SkinConfig.VIEWPORT_WIDTH);
        assertEquals("Viewport height is 720", 720, SkinConfig.VIEWPORT_HEIGHT);
        assertTrue("Cover flow stiffness is 0.20f", SkinConfig.COVERFLOW_STIFFNESS == 0.20f);
        assertTrue("Cover flow damping is 0.78f", SkinConfig.COVERFLOW_VELOCITY_DAMPING == 0.78f);
        assertTrue("Cover flow click threshold is 6.0f", SkinConfig.COVERFLOW_CLICK_VS_DRAG_THRESHOLD_PX == 6.0f);
        assertEquals("Lyric sweep duration is 750ms", 750L, SkinConfig.LYRIC_SWEEP_DURATION_MS);
        assertEquals("Rotary ring key count is 10", 10, SkinConfig.QWERTY_RING_KEYS.length);
        assertEquals("SociaBuzz URL invariant", "https://sociabuzz.com/irfanae", SkinConfig.SUPPORT_URL_SOCIABUZZ);
        assertEquals("QRIS asset name", "qris-support.jpg", SkinConfig.SUPPORT_QRIS_ASSET_NAME);
    }
}
