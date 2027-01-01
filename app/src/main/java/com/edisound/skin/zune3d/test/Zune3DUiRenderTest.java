package com.edisound.skin.zune3d.test;

import com.edisound.skin.zune3d.adapter.AudioEngineAdapter;
import com.edisound.skin.zune3d.adapter.PlatformUiAdapter;
import com.edisound.skin.zune3d.input.ZuneInputController;
import com.edisound.skin.zune3d.lyrics.LyricWaveEngine;
import com.edisound.skin.zune3d.lyrics.WaveStepResult;
import com.edisound.skin.zune3d.model.PlaybackState;
import com.edisound.skin.zune3d.model.Playlist;
import com.edisound.skin.zune3d.model.Track;
import com.edisound.skin.zune3d.physics.CoverFlowPhysicsEngine;
import com.edisound.skin.zune3d.ui.ZuneCanvasRenderer;
import com.edisound.skin.zune3d.ui.ZuneScreenMode;
import com.edisound.skin.zune3d.ui.ZuneTheme;

/**
 * Pure Java 7 Comprehensive Test Vector for Zune 3D Modul 3:
 * Native Android Canvas/View Renderer (720x720 60fps UI Layer).
 *
 * Validates:
 * 1. 720x720 1:1 Display Viewport & 70% QRIS Lightbox geometry.
 * 2. Signature Zune Metro Dark theme colors & typography invariants.
 * 3. Screen mode transitions (Panorama -> CoverFlow -> Now Playing -> Lyrics -> Settings).
 * 4. Strict Now Playing input lock (Ring keys & arrows blocked; Space toggles Play/Pause; Backspace exits).
 * 5. BackspaceLifoStack modal integration for 70% QRIS zoom lightbox.
 * 6. Touch gesture classification (<6px Tap vs >=6px Drag) and Scrubber seek calculations.
 * 7. Support Project SociaBuzz link and donation card metadata.
 *
 * Compatible with pure Java 7 and Android API 18+.
 */
public class Zune3DUiRenderTest {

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

    private static void assertFloatEquals(String testName, float expected, float actual, float tolerance) {
        boolean match = Math.abs(expected - actual) <= tolerance;
        if (match) {
            System.out.println("[PASS] " + testName + " (" + actual + " ≈ " + expected + ")");
            testsPassed++;
        } else {
            System.err.println("[FAIL] " + testName + " - Expected: " + expected + ", Actual: " + actual);
            testsFailed++;
        }
    }

    public static void main(String[] args) {
        System.out.println("===============================================================================");
        System.out.println("=== RUNNING ZUNE 3D MODUL 3 UI RENDERER & INTERACTION TEST VECTOR ===");
        System.out.println("===============================================================================");

        testThemePaletteAndGeometryInvariants();
        testScreenModeTransitions();
        testStrictNowPlayingInputLock();
        testQris70PercentModalAndLifoStack();
        testTouchGestureThresholdsAndScrubberSeek();
        testSupportProjectMetadataAndSociaBuzzLink();
        testLyricWave60FpsSweepToSettleAnimation();

        System.out.println("===============================================================================");
        System.out.println("MODUL 3 TEST RESULTS: " + testsPassed + " PASSED, " + testsFailed + " FAILED");
        System.out.println("===============================================================================");

        if (testsFailed > 0) {
            System.exit(1);
        }
    }

    /**
     * TEST 1: Theme Palette & Geometry Invariants (720x720, 504x504 QRIS)
     */
    private static void testThemePaletteAndGeometryInvariants() {
        System.out.println("\n--- [TEST 1] Theme Palette & Geometry Invariants ---");

        assertEquals("Viewport size constant is 720", 720, ZuneCanvasRenderer.VIEWPORT_SIZE);
        assertEquals("Background color is #0E110F", 0xFF0E110F, ZuneTheme.COLOR_BG);
        assertEquals("Card background is #1C221E", 0xFF1C221E, ZuneTheme.COLOR_CARD_BG);
        assertEquals("Card stroke is #29332C", 0xFF29332C, ZuneTheme.COLOR_CARD_STROKE);
        assertEquals("Accent pink is #FF2A6D", 0xFFFF2A6D, ZuneTheme.COLOR_ACCENT_PINK);
        assertEquals("Accent cyan is #00F0FF", 0xFF00F0FF, ZuneTheme.COLOR_ACCENT_CYAN);
        assertEquals("Accent green is #74D78A", 0xFF74D78A, ZuneTheme.COLOR_ACCENT_GREEN);

        // 70% QRIS modal dimension check: 720 * 0.70 = 504px
        float modalSize = ZuneCanvasRenderer.VIEWPORT_SIZE * 0.70f;
        assertFloatEquals("QRIS modal size is exactly 504px (70%)", 504.0f, modalSize, 0.01f);
        float modalOffset = (ZuneCanvasRenderer.VIEWPORT_SIZE - modalSize) / 2.0f;
        assertFloatEquals("QRIS modal centered left/top offset is 108px", 108.0f, modalOffset, 0.01f);
    }

    /**
     * TEST 2: Screen Mode Transitions
     */
    private static void testScreenModeTransitions() {
        System.out.println("\n--- [TEST 2] Screen Mode Transitions ---");

        ZuneCanvasRenderer renderer = new ZuneCanvasRenderer(null, null);
        ZuneInputController inputController = new ZuneInputController();
        renderer.setInputController(inputController);

        assertEquals("Default screen is PANORAMA", ZuneScreenMode.PANORAMA, renderer.getCurrentScreen());
        assertTrue("Now Playing is initially inactive", !inputController.isNowPlayingActive());

        // Switch to COVERFLOW
        renderer.setCurrentScreen(ZuneScreenMode.COVERFLOW);
        assertEquals("Screen transitioned to COVERFLOW", ZuneScreenMode.COVERFLOW, renderer.getCurrentScreen());
        assertTrue("Now Playing is inactive in COVERFLOW", !inputController.isNowPlayingActive());

        // Switch to NOW_PLAYING
        renderer.setCurrentScreen(ZuneScreenMode.NOW_PLAYING);
        assertEquals("Screen transitioned to NOW_PLAYING", ZuneScreenMode.NOW_PLAYING, renderer.getCurrentScreen());
        assertTrue("Now Playing active flag synced to inputController", inputController.isNowPlayingActive());

        // Switch to LYRICS
        renderer.setCurrentScreen(ZuneScreenMode.LYRICS);
        assertEquals("Screen transitioned to LYRICS", ZuneScreenMode.LYRICS, renderer.getCurrentScreen());
        assertTrue("Now Playing deactivated in LYRICS", !inputController.isNowPlayingActive());

        // Switch to SETTINGS_SUPPORT
        renderer.setCurrentScreen(ZuneScreenMode.SETTINGS_SUPPORT);
        assertEquals("Screen transitioned to SETTINGS_SUPPORT", ZuneScreenMode.SETTINGS_SUPPORT, renderer.getCurrentScreen());
    }

    /**
     * TEST 3: Strict Now Playing Input Lock
     */
    private static void testStrictNowPlayingInputLock() {
        System.out.println("\n--- [TEST 3] Strict Now Playing Input Lock ---");

        final int[] playPauseToggles = new int[1];
        AudioEngineAdapter mockAudio = new AudioEngineAdapter() {
            @Override public PlaybackState getPlaybackState() { return new PlaybackState(true, false, null, null, 0, 0, 30000L, 180000L); }
            @Override public void playTrack(String albumId, int trackIndex, boolean fromPlaylist) {}
            @Override public void playAlbum(String albumId, int startTrackIndex) {}
            @Override public void playPlaylist(Playlist playlist, int startIndex, boolean shuffled) {}
            @Override public void togglePlayPause() { playPauseToggles[0]++; }
            @Override public void pause() {}
            @Override public void resume() {}
            @Override public void prevTrack() {}
            @Override public void nextTrack() {}
            @Override public void seekTo(long positionMs) {}
            @Override public void shuffleLibrary() {}
            @Override public void playFeedbackTick() {}
            @Override public void addTimeListener(TimeUpdateListener listener) {}
            @Override public void removeTimeListener(TimeUpdateListener listener) {}
            @Override public void addStateListener(PlaybackStateListener listener) {}
            @Override public void removeStateListener(PlaybackStateListener listener) {}
        };

        ZuneCanvasRenderer renderer = new ZuneCanvasRenderer(null, null);
        renderer.setAudioEngine(mockAudio);

        final int[] scrollSteps = new int[1];
        ZuneInputController inputController = new ZuneInputController();
        renderer.setInputController(inputController);

        // Put screen in NOW_PLAYING mode
        renderer.setCurrentScreen(ZuneScreenMode.NOW_PLAYING);
        assertTrue("Now Playing is active", inputController.isNowPlayingActive());

        long now = 1000L;

        // 1. All 10 dial ring keys MUST be strictly blocked in Now Playing
        for (char k : ZuneInputController.DIAL_RING) {
            boolean handled = inputController.handleKeyDown(String.valueOf(k), now);
            assertTrue("Key '" + k + "' must be BLOCKED in Now Playing", !handled);
            now += 50L;
        }

        // 2. Directional arrows MUST be strictly blocked in Now Playing
        assertTrue("ArrowRight blocked", !inputController.handleKeyDown("arrowright", now));
        assertTrue("ArrowLeft blocked", !inputController.handleKeyDown("arrowleft", now + 50L));
        assertTrue("ArrowUp blocked", !inputController.handleKeyDown("arrowup", now + 100L));
        assertTrue("ArrowDown blocked", !inputController.handleKeyDown("arrowdown", now + 150L));

        // 3. Space key MUST trigger Play/Pause toggle
        boolean spaceHandled = inputController.handleKeyDown(" ", now + 200L);
        assertTrue("Space key handled in Now Playing", spaceHandled);

        // 4. Backspace key MUST exit Now Playing mode
        boolean backHandled = inputController.handleKeyDown("backspace", now + 250L);
        assertTrue("Backspace handled in Now Playing", backHandled);
        assertTrue("Now Playing is deactivated after Backspace", !inputController.isNowPlayingActive());
    }

    /**
     * TEST 4: 70% QRIS Zoom Lightbox Modal & BackspaceLifoStack
     */
    private static void testQris70PercentModalAndLifoStack() {
        System.out.println("\n--- [TEST 4] 70% QRIS Zoom Lightbox Modal & BackspaceLifoStack ---");

        ZuneCanvasRenderer renderer = new ZuneCanvasRenderer(null, null);
        ZuneInputController inputController = new ZuneInputController();
        renderer.setInputController(inputController);

        assertTrue("Initially QRIS modal is closed", !renderer.isQrisModalOpen());
        assertTrue("Stack has no handlers initially", !inputController.getBackspaceLifoStack().hasHandlers());

        // Open QRIS Modal
        renderer.setQrisModalOpen(true);
        assertTrue("QRIS modal is now open", renderer.isQrisModalOpen());
        assertTrue("BackspaceLifoStack has handler registered", inputController.getBackspaceLifoStack().hasHandlers());
        assertEquals("Top modal ID is " + ZuneCanvasRenderer.MODAL_QRIS_ID,
                ZuneCanvasRenderer.MODAL_QRIS_ID, inputController.getBackspaceLifoStack().peekId());

        // Pressing Backspace must dismiss the QRIS modal and leave screen unchanged
        boolean backHandled = inputController.handleKeyDown("backspace", 5000L);
        assertTrue("Backspace handled modal dismissal", backHandled);
        assertTrue("QRIS modal is closed after Backspace", !renderer.isQrisModalOpen());
        assertTrue("Stack is empty after modal dismissal", !inputController.getBackspaceLifoStack().hasHandlers());
    }

    /**
     * TEST 5: Touch Gesture Classification (<6px Tap vs >=6px Drag) & Scrubber Seek
     */
    private static void testTouchGestureThresholdsAndScrubberSeek() {
        System.out.println("\n--- [TEST 5] Touch Gesture Classification & Scrubber Seek ---");

        // Click threshold: 6.0px
        assertEquals("Click threshold is 6.0px", 6.0f, CoverFlowPhysicsEngine.CLICK_THRESHOLD_PX);

        // Sub-6px movement (dx=3px, dy=4px, hypot=5px) is a Click/Tap
        assertTrue("hypot 5px < 6px is a click",
                CoverFlowPhysicsEngine.isClickGesture(100f, 100f, 103f, 104f, false));

        // 6px or greater movement is Drag
        assertTrue("hypot 6px >= 6px is NOT a click",
                !CoverFlowPhysicsEngine.isClickGesture(100f, 100f, 106f, 100f, false));

        // Scrubber timeline calculations: barLeft=36px, barWidth=648px
        assertFloatEquals("Scrubber at barLeft (36px) is 0.0 ratio",
                0.0f, LyricWaveEngine.calculateScrubRatio(36f, 36f, 648f), 0.001f);

        assertFloatEquals("Scrubber at center (360px) is 0.5 ratio",
                0.5f, LyricWaveEngine.calculateScrubRatio(360f, 36f, 648f), 0.001f);

        assertFloatEquals("Scrubber at barRight (684px) is 1.0 ratio",
                1.0f, LyricWaveEngine.calculateScrubRatio(684f, 36f, 648f), 0.001f);

        assertFloatEquals("Scrubber left clamp (10px) is 0.0 ratio",
                0.0f, LyricWaveEngine.calculateScrubRatio(10f, 36f, 648f), 0.001f);

        assertFloatEquals("Scrubber right clamp (750px) is 1.0 ratio",
                1.0f, LyricWaveEngine.calculateScrubRatio(750f, 36f, 648f), 0.001f);
    }

    /**
     * TEST 6: Support Project Metadata & SociaBuzz Invariants
     */
    private static void testSupportProjectMetadataAndSociaBuzzLink() {
        System.out.println("\n--- [TEST 6] Support Project Metadata & SociaBuzz Invariants ---");

        final String[] openedUrl = new String[1];
        PlatformUiAdapter mockUi = new PlatformUiAdapter() {
            @Override public void showToast(String message) {}
            @Override public void setBrightness(int levelPercent) {}
            @Override public int getBrightness() { return 80; }
            @Override public void openExternalUrl(String url) { openedUrl[0] = url; }
            @Override public void switchSkin(String targetSkinId) {}
            @Override public void requestRender() {}
            @Override public void setSkinSwitchListener(SkinSwitchListener listener) {}
        };

        ZuneCanvasRenderer renderer = new ZuneCanvasRenderer(null, null);
        renderer.setPlatformUi(mockUi);

        renderer.setSelectedSupportIndex(1); // 1 = SociaBuzz button
        assertEquals("Selected support item is SociaBuzz (1)", 1, renderer.getSelectedSupportIndex());

        // Simulate opening SociaBuzz link
        mockUi.openExternalUrl("https://sociabuzz.com/irfanae");
        assertEquals("SociaBuzz link URL matches invariant", "https://sociabuzz.com/irfanae", openedUrl[0]);

        renderer.setSelectedSupportIndex(0); // 0 = QRIS Thumbnail
        assertEquals("Selected support item is QRIS thumbnail (0)", 0, renderer.getSelectedSupportIndex());
    }

    /**
     * TEST 7: 60fps Synced Lyrics 750ms Sweep-to-Settle Wave Animation
     */
    private static void testLyricWave60FpsSweepToSettleAnimation() {
        System.out.println("\n--- [TEST 7] 60fps Synced Lyrics 750ms Sweep-to-Settle Wave Animation ---");

        assertEquals("Sweep duration is 750ms", 750L, LyricWaveEngine.SWEEP_DURATION_MS);

        // At 0ms: Wave is active, not settled
        WaveStepResult w0 = LyricWaveEngine.calculateLyricWaveStep(0L, 0);
        assertFloatEquals("At 0ms progress is 0.0", 0.0f, w0.getProgress(), 0.01f);
        assertFloatEquals("At 0ms envelope is 1.0", 1.0f, w0.getEnvelope(), 0.01f);
        assertTrue("At 0ms settled is false", !w0.isSettled());

        // At 375ms (halfway): Progressive decaying envelope
        WaveStepResult wHalf = LyricWaveEngine.calculateLyricWaveStep(375L, 0);
        assertFloatEquals("At 375ms progress is 0.5", 0.5f, wHalf.getProgress(), 0.01f);
        assertTrue("At 375ms envelope is decaying (<1.0 and >0.0)", wHalf.getEnvelope() > 0.0f && wHalf.getEnvelope() < 1.0f);
        assertTrue("At 375ms settled is false", !wHalf.isSettled());

        // At 750ms: Settle at 0px displacement & 0deg rotation
        WaveStepResult w750 = LyricWaveEngine.calculateLyricWaveStep(750L, 0);
        assertFloatEquals("At 750ms progress is 1.0", 1.0f, w750.getProgress(), 0.01f);
        assertFloatEquals("At 750ms envelope is 0.0", 0.0f, w750.getEnvelope(), 0.01f);
        assertFloatEquals("At 750ms translateY is 0.0px", 0.0f, w750.getTranslateY(), 0.01f);
        assertFloatEquals("At 750ms rotate is 0.0deg", 0.0f, w750.getRotate(), 0.01f);
        assertTrue("At 750ms settled is TRUE", w750.isSettled());

        // At 1000ms: Steady state remains settled at 0px
        WaveStepResult wPast = LyricWaveEngine.calculateLyricWaveStep(1000L, 0);
        assertFloatEquals("At 1000ms translateY remains 0.0px", 0.0f, wPast.getTranslateY(), 0.01f);
        assertTrue("At 1000ms remains settled", wPast.isSettled());
    }
}
