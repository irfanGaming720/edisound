package com.edisound.skin.zune3d.test;

import com.edisound.skin.zune3d.input.BackHandler;
import com.edisound.skin.zune3d.input.BackspaceLifoStack;
import com.edisound.skin.zune3d.input.ZuneInputController;
import com.edisound.skin.zune3d.input.ZuneInputListener;
import com.edisound.skin.zune3d.lyrics.LyricWaveEngine;
import com.edisound.skin.zune3d.lyrics.WaveStepResult;
import com.edisound.skin.zune3d.model.LyricLine;
import com.edisound.skin.zune3d.physics.CoverFlowPhysicsEngine;
import com.edisound.skin.zune3d.physics.Zune3DTransformResult;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure Java 7 Comprehensive Test Vector for Zune 3D Core Engines:
 * 1. ZuneInputController (10-key QWERTY rotary ring, anchor-first anti-jump, 2D panorama, strict Now Playing lock)
 * 2. BackspaceLifoStack (LIFO modal hierarchy: 70% QRIS lightbox, playlist picker dialog)
 * 3. CoverFlowPhysicsEngine (3D spatial geometry, critically-damped spring, <6px tap vs drag)
 * 4. LyricWaveEngine (Active lyric resolution, 750ms sweep-to-settle, track offset, scrubber ratio)
 *
 * Can be compiled and executed directly under Java 7+ command line without external test dependencies.
 */
public class Zune3DCoreTestVector {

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
            System.err.println("[FAIL] " + testName + " - Expected: " + expected + ", Actual: " + actual + " (diff=" + Math.abs(expected - actual) + " > " + tolerance + ")");
            testsFailed++;
        }
    }

    public static void main(String[] args) {
        System.out.println("===============================================================================");
        System.out.println("=== RUNNING ZUNE 3D CORE ENGINES JAVA 7 TEST VECTOR ===");
        System.out.println("===============================================================================");

        testScenario1_RotaryRingAnchorFirst();
        testScenario2_NowPlayingStrictLock();
        testScenario3_BackspaceLifoStack();
        testScenario4_CoverFlowPhysicsAndGeometry();
        testScenario5_LyricWaveEngineAndSweepToSettle();
        testScenario6_2DLinkedPanoramaContinuousScroll();

        System.out.println("===============================================================================");
        System.out.println("TEST VECTOR RESULTS: " + testsPassed + " PASSED, " + testsFailed + " FAILED");
        System.out.println("===============================================================================");

        if (testsFailed > 0) {
            System.exit(1);
        }
    }

    /**
     * SCENARIO 1: 10-key QWERTY Rotary Ring Anchor-First Anti-Jump & Velocity Multipliers
     */
    private static void testScenario1_RotaryRingAnchorFirst() {
        System.out.println("\n--- [SCENARIO 1] Rotary Ring Anchor-First Anti-Jump & Velocity Multipliers ---");

        // 1. Signed circular delta math invariants on ['y', 'u', 'j', 'n', 'b', 'v', 'c', 'f', 'r', 't']
        assertEquals("y (0) -> u (1) signed delta", 1, ZuneInputController.calculateSignedDelta(0, 1));
        assertEquals("t (9) -> y (0) CW wrap delta", 1, ZuneInputController.calculateSignedDelta(9, 0));
        assertEquals("j (2) -> b (4) CW delta", 2, ZuneInputController.calculateSignedDelta(2, 4));
        assertEquals("u (1) -> y (0) CCW delta", -1, ZuneInputController.calculateSignedDelta(1, 0));
        assertEquals("y (0) -> t (9) CCW wrap delta", -1, ZuneInputController.calculateSignedDelta(0, 9));
        assertEquals("r (8) -> c (6) CCW delta", -2, ZuneInputController.calculateSignedDelta(8, 6));
        assertEquals("Same key index delta is 0", 0, ZuneInputController.calculateSignedDelta(3, 3));
        assertEquals("t (9) -> r (8) CCW delta", -1, ZuneInputController.calculateSignedDelta(9, 8));

        // 2. Velocity steps multiplier
        assertEquals("dt > 240ms produces 1 step", 1, ZuneInputController.calculateStepsMultiplier(300L));
        assertEquals("120ms < dt <= 240ms produces 2 steps", 2, ZuneInputController.calculateStepsMultiplier(180L));
        assertEquals("85ms < dt <= 120ms produces 3 steps", 3, ZuneInputController.calculateStepsMultiplier(100L));
        assertEquals("60ms < dt <= 85ms produces 4 steps", 4, ZuneInputController.calculateStepsMultiplier(80L));
        assertEquals("dt <= 60ms produces 5 steps", 5, ZuneInputController.calculateStepsMultiplier(50L));

        // 3. Anchor-First: First press of ANY ring key sets anchor with ZERO movement
        final int[] forwardSteps = new int[1];
        final int[] backwardSteps = new int[1];
        final int[] backCount = new int[1];

        ZuneInputController controller = new ZuneInputController(new ZuneInputListener() {
            @Override public void onStepForward(int steps) { forwardSteps[0] += steps; }
            @Override public void onStepBackward(int steps) { backwardSteps[0] += steps; }
            @Override public void onSelect() {}
            @Override public void onBack() { backCount[0]++; }
            @Override public void onPlayPause() {}
            @Override public void onNextTrack() {}
            @Override public void onPrevTrack() {}
            @Override public void onMenuToggle() {}
            @Override public void onSectionChanged(int newSectionIndex, int oldSectionIndex) {}
            @Override public void onItemSelected(int sectionIndex, int itemIndex) {}
        });

        // Pressing 'T' alone establishes anchor with ZERO movement and NO Back/Menu side effect
        long t0 = 1000L;
        boolean handled = controller.handleKeyDown("t", t0);
        assertTrue("T key is handled by rotary controller", handled);
        assertEquals("First key T press produces 0 forward steps", 0, forwardSteps[0]);
        assertEquals("First key T press produces 0 backward steps", 0, backwardSteps[0]);
        assertEquals("T key alone must NOT trigger onBack", 0, backCount[0]);
        assertEquals("Anchor index must be 9 (t)", 9, controller.getAnchorIndex());

        controller.handleKeyUp("t", t0 + 50L);
        assertEquals("Releasing T must not trigger onBack", 0, backCount[0]);

        // 4. Pure Rotary Ring: Rotating T -> Y (CW +1) does NOT trigger Menu
        controller.handleKeyDown("y", t0 + 150L); // delta +1 (CW)
        assertTrue("T -> Y scrolls clockwise", forwardSteps[0] >= 1);
        assertEquals("T -> Y must NEVER trigger onBack", 0, backCount[0]);

        // 5. Pure Rotary Ring: Rotating V -> B (CCW -1) does NOT trigger Play/Pause
        forwardSteps[0] = 0;
        backwardSteps[0] = 0;
        controller.resetAnchor();
        controller.handleKeyDown("v", t0 + 300L); // new anchor at 5
        assertEquals("First key V press sets anchor 5 with 0 movement", 0, backwardSteps[0]);
        assertEquals("Anchor index is 5 (v)", 5, controller.getAnchorIndex());

        controller.handleKeyDown("b", t0 + 600L); // delta -1 (CCW)
        assertTrue("V -> B scrolls counter-clockwise", backwardSteps[0] >= 1);

        // 6. Fat-finger cross jump (> 3) is suppressed
        forwardSteps[0] = 0;
        backwardSteps[0] = 0;
        controller.resetAnchor();
        controller.handleKeyDown("y", t0 + 900L); // anchor = 0
        controller.handleKeyDown("v", t0 + 1050L); // jump to 5 (delta = 5 > 3)
        assertEquals("Fat-finger jump of 5 produces 0 forward steps", 0, forwardSteps[0]);
        assertEquals("Fat-finger jump of 5 produces 0 backward steps", 0, backwardSteps[0]);

        // 7. Full 10-key CW slide produces exactly 9 steps (with dt > 240ms for 1 step per key)
        forwardSteps[0] = 0;
        backwardSteps[0] = 0;
        controller.resetAnchor();
        char[] ring = ZuneInputController.DIAL_RING;
        long time = t0 + 2000L;
        for (int i = 0; i < ring.length; i++) {
            controller.handleKeyDown(String.valueOf(ring[i]), time);
            time += 300L; // dt = 300ms > 240ms -> multiplier = 1 step
        }
        assertEquals("Full 10-key CW slide produces 9 forward events", 9, forwardSteps[0]);
        assertEquals("Full CW slide produces 0 backward steps", 0, backwardSteps[0]);

        // 8. Instant Mid-Scroll Reversal: T -> R -> F (CCW) then F -> R -> T (CW)
        forwardSteps[0] = 0;
        backwardSteps[0] = 0;
        controller.resetAnchor();
        controller.handleKeyDown("t", time); time += 300L; // anchor
        controller.handleKeyDown("r", time); time += 300L; // CCW 1
        controller.handleKeyDown("f", time); time += 300L; // CCW 2
        assertEquals("CCW 2 steps verified", 2, backwardSteps[0]);
        assertEquals("Zero forward steps during CCW", 0, forwardSteps[0]);

        controller.handleKeyDown("r", time); time += 300L; // CW 1
        controller.handleKeyDown("t", time); time += 300L; // CW 2
        assertEquals("Instant reversal produces 2 CW steps", 2, forwardSteps[0]);
    }

    /**
     * SCENARIO 2: Strict Now Playing Input Lock
     */
    private static void testScenario2_NowPlayingStrictLock() {
        System.out.println("\n--- [SCENARIO 2] Strict Now Playing Input Lock ---");

        final int[] playPauseCount = new int[1];
        final int[] backCount = new int[1];
        final int[] forwardSteps = new int[1];
        final int[] sectionChangeCount = new int[1];

        ZuneInputController controller = new ZuneInputController(new ZuneInputListener() {
            @Override public void onStepForward(int steps) { forwardSteps[0] += steps; }
            @Override public void onStepBackward(int steps) {}
            @Override public void onSelect() {}
            @Override public void onBack() { backCount[0]++; }
            @Override public void onPlayPause() { playPauseCount[0]++; }
            @Override public void onNextTrack() {}
            @Override public void onPrevTrack() {}
            @Override public void onMenuToggle() {}
            @Override public void onSectionChanged(int newSectionIndex, int oldSectionIndex) { sectionChangeCount[0]++; }
            @Override public void onItemSelected(int sectionIndex, int itemIndex) {}
        });

        // Set active section to Music first
        controller.setActiveSectionIndex(ZuneInputController.SECTION_MUSIC);
        assertEquals("Active section is Music (0)", ZuneInputController.SECTION_MUSIC, controller.getActiveSectionIndex());

        // Now activate Now Playing
        controller.setNowPlayingActive(true);
        assertTrue("Now Playing is active", controller.isNowPlayingActive());
        assertEquals("Active section is Now Playing (4)", ZuneInputController.SECTION_NOW_PLAYING, controller.getActiveSectionIndex());

        // 1. In Now Playing mode, rotary dial keys ('y', 'u', 'j', 't', etc.) MUST be strictly BLOCKED
        long now = 5000L;
        boolean yHandled = controller.handleKeyDown("y", now);
        assertTrue("Ring key 'y' is blocked in Now Playing", !yHandled);
        boolean uHandled = controller.handleKeyDown("u", now + 100L);
        assertTrue("Ring key 'u' is blocked in Now Playing", !uHandled);
        assertEquals("No scroll steps fired in Now Playing", 0, forwardSteps[0]);

        // 2. Arrow keys MUST be strictly BLOCKED in Now Playing
        boolean rightHandled = controller.handleKeyDown("arrowright", now + 200L);
        assertTrue("ArrowRight is blocked in Now Playing", !rightHandled);
        boolean downHandled = controller.handleKeyDown("arrowdown", now + 300L);
        assertTrue("ArrowDown is blocked in Now Playing", !downHandled);

        // 3. Space key MUST trigger onPlayPause()
        boolean spaceHandled = controller.handleKeyDown(" ", now + 400L);
        assertTrue("Space key is handled in Now Playing", spaceHandled);
        assertEquals("Space key triggers onPlayPause", 1, playPauseCount[0]);

        // 4. Backspace key MUST exit Now Playing mode back to Music
        boolean backHandled = controller.handleKeyDown("backspace", now + 500L);
        assertTrue("Backspace is handled in Now Playing", backHandled);
        assertTrue("Now Playing is deactivated upon Backspace", !controller.isNowPlayingActive());
        assertEquals("Active section restored to Music (0)", ZuneInputController.SECTION_MUSIC, controller.getActiveSectionIndex());
        assertTrue("Section change fired when exiting Now Playing", sectionChangeCount[0] >= 1);

        // 5. Emergency reset was executed: next ring key in Music sets anchor with ZERO movement
        controller.handleKeyDown("y", now + 600L);
        assertEquals("First key press after exiting Now Playing produces zero movement", 0, forwardSteps[0]);
        assertEquals("Anchor index is freshly set to 0 (y)", 0, controller.getAnchorIndex());
    }

    /**
     * SCENARIO 3: Backspace LIFO Stack for Modal Hierarchy (70% QRIS lightbox, dialogs)
     */
    private static void testScenario3_BackspaceLifoStack() {
        System.out.println("\n--- [SCENARIO 3] Backspace LIFO Stack Modal Hierarchy ---");

        final List<String> closedModals = new ArrayList<String>();
        BackspaceLifoStack stack = new BackspaceLifoStack();

        // 1. Empty stack pop returns false
        assertTrue("Empty stack pop returns false", !stack.pop());
        assertEquals("Empty stack size is 0", 0, stack.size());

        // 2. Push modals in order: "playlist-dialog", then "qris-zoom-lightbox"
        stack.push("playlist-dialog", new BackHandler() {
            @Override public void onBack() {
                closedModals.add("playlist-dialog");
            }
        });

        stack.push("qris-zoom-lightbox", new BackHandler() {
            @Override public void onBack() {
                closedModals.add("qris-zoom-lightbox");
            }
        });

        assertEquals("Stack size is 2", 2, stack.size());
        assertEquals("Top modal is qris-zoom-lightbox", "qris-zoom-lightbox", stack.peekId());

        // 3. First pop closes the top modal ("qris-zoom-lightbox")
        boolean pop1 = stack.pop();
        assertTrue("Pop 1 succeeded", pop1);
        assertEquals("Closed modal 1 is qris-zoom-lightbox", "qris-zoom-lightbox", closedModals.get(0));
        assertEquals("Remaining top modal is playlist-dialog", "playlist-dialog", stack.peekId());
        assertEquals("Stack size is 1", 1, stack.size());

        // 4. Second pop closes "playlist-dialog"
        boolean pop2 = stack.pop();
        assertTrue("Pop 2 succeeded", pop2);
        assertEquals("Closed modal 2 is playlist-dialog", "playlist-dialog", closedModals.get(1));
        assertEquals("Stack is now empty", 0, stack.size());
        assertTrue("hasHandlers() returns false", !stack.hasHandlers());

        // 5. Integration with ZuneInputController: Backspace pops modal BEFORE touching Now Playing or screen
        final int[] normalBackFired = new int[1];
        ZuneInputController controller = new ZuneInputController(new ZuneInputListener() {
            @Override public void onStepForward(int steps) {}
            @Override public void onStepBackward(int steps) {}
            @Override public void onSelect() {}
            @Override public void onBack() { normalBackFired[0]++; }
            @Override public void onPlayPause() {}
            @Override public void onNextTrack() {}
            @Override public void onPrevTrack() {}
            @Override public void onMenuToggle() {}
            @Override public void onSectionChanged(int newSectionIndex, int oldSectionIndex) {}
            @Override public void onItemSelected(int sectionIndex, int itemIndex) {}
        });

        controller.setNowPlayingActive(true);
        final boolean[] qrisClosed = new boolean[1];
        controller.getBackspaceLifoStack().push("qris-lightbox", new BackHandler() {
            @Override public void onBack() {
                qrisClosed[0] = true;
            }
        });

        // Pressing Backspace should pop QRIS lightbox, NOT exit Now Playing yet
        controller.handleKeyDown("backspace", 10000L);
        assertTrue("QRIS lightbox was closed by Backspace", qrisClosed[0]);
        assertTrue("Now Playing is STILL active because modal consumed the Backspace", controller.isNowPlayingActive());
        assertEquals("Normal onBack was NOT fired", 0, normalBackFired[0]);

        // Pressing Backspace again with empty stack now exits Now Playing
        controller.handleKeyDown("backspace", 10100L);
        assertTrue("Now Playing exited on second Backspace", !controller.isNowPlayingActive());
    }

    /**
     * SCENARIO 4: Cover Flow Physics, 3D Geometry & <6px Tap vs Drag Threshold
     */
    private static void testScenario4_CoverFlowPhysicsAndGeometry() {
        System.out.println("\n--- [SCENARIO 4] Cover Flow Physics, 3D Geometry & Tap vs Drag (<6px) ---");

        // 1. Center Album Geometry (d = 0)
        Zune3DTransformResult center = CoverFlowPhysicsEngine.calculateZune3DCoverFlowTransform(2.0f, 2.0f, 10);
        assertFloatEquals("Center translateX is 0", 0.0f, center.getTranslateX(), 0.01f);
        assertFloatEquals("Center translateZ is 135", 135.0f, center.getTranslateZ(), 0.01f);
        assertFloatEquals("Center rotateY is 0", 0.0f, center.getRotateY(), 0.01f);
        assertFloatEquals("Center scale is 1.0", 1.0f, center.getScale(), 0.01f);
        assertEquals("Center zIndex is 100", 100, center.getZIndex());
        assertFloatEquals("Center opacity is 1.0", 1.0f, center.getOpacity(), 0.01f);

        // 2. Side Wings Symmetry (|d| = 1)
        Zune3DTransformResult right1 = CoverFlowPhysicsEngine.calculateZune3DCoverFlowTransform(3.0f, 2.0f, 10); // d = +1
        Zune3DTransformResult left1  = CoverFlowPhysicsEngine.calculateZune3DCoverFlowTransform(1.0f, 2.0f, 10); // d = -1

        assertFloatEquals("Right flank1 translateX is 145px", 145.0f, right1.getTranslateX(), 0.01f);
        assertFloatEquals("Left flank1 translateX is -145px", -145.0f, left1.getTranslateX(), 0.01f);
        assertFloatEquals("Right flank1 rotateY is -66deg", -66.0f, right1.getRotateY(), 0.01f);
        assertFloatEquals("Left flank1 rotateY is +66deg", 66.0f, left1.getRotateY(), 0.01f);
        assertFloatEquals("Right flank1 translateZ is 0px", 0.0f, right1.getTranslateZ(), 0.01f);
        assertFloatEquals("Left flank1 translateZ is 0px", 0.0f, left1.getTranslateZ(), 0.01f);
        assertFloatEquals("Right flank1 scale is 0.88", 0.88f, right1.getScale(), 0.01f);
        assertFloatEquals("Left flank1 scale is 0.88", 0.88f, left1.getScale(), 0.01f);
        assertEquals("Right flank1 zIndex is 90", 90, right1.getZIndex());
        assertEquals("Left flank1 zIndex is 90", 90, left1.getZIndex());

        // 3. Stack Spacing Flank 2 and Flank 5
        Zune3DTransformResult right2 = CoverFlowPhysicsEngine.calculateZune3DCoverFlowTransform(4.0f, 2.0f, 10); // d = +2
        assertFloatEquals("Right flank2 translateX is 189px (145 + 44)", 189.0f, right2.getTranslateX(), 0.01f);
        assertFloatEquals("Right flank2 translateZ is -18px", -18.0f, right2.getTranslateZ(), 0.01f);
        assertEquals("Right flank2 zIndex is 80", 80, right2.getZIndex());

        Zune3DTransformResult right5 = CoverFlowPhysicsEngine.calculateZune3DCoverFlowTransform(7.0f, 2.0f, 10); // d = +5
        assertFloatEquals("Right flank5 translateX is 321px (145 + 4*44)", 321.0f, right5.getTranslateX(), 0.01f);
        assertFloatEquals("Right flank5 translateZ is -72px", -72.0f, right5.getTranslateZ(), 0.01f);
        assertFloatEquals("Right flank5 maintains solid opacity 1.0", 1.0f, right5.getOpacity(), 0.01f);

        // 4. Continuous Smooth Transition at d = 0.5
        Zune3DTransformResult mid = CoverFlowPhysicsEngine.calculateZune3DCoverFlowTransform(2.5f, 2.0f, 10); // d = +0.5
        assertFloatEquals("Transition X is 72.5px", 72.5f, mid.getTranslateX(), 0.01f);
        assertFloatEquals("Transition Z is 67.5px", 67.5f, mid.getTranslateZ(), 0.01f);
        assertFloatEquals("Transition rotateY is -33deg", -33.0f, mid.getRotateY(), 0.01f);
        assertFloatEquals("Transition scale is 0.94", 0.94f, mid.getScale(), 0.01f);

        // 5. Spring Physics Simulation
        CoverFlowPhysicsEngine engine = new CoverFlowPhysicsEngine(10);
        engine.setCurrentPos(0.0f);
        engine.setTargetPos(3.0f);

        // Run simulation loop (up to 30 frames at 60fps = 500ms)
        boolean animating = true;
        int frames = 0;
        while (animating && frames < 60) {
            animating = engine.updatePhysics(0.01667f);
            frames++;
        }
        assertFloatEquals("Spring settled at target position 3.0", 3.0f, engine.getCurrentPos(), 0.005f);
        assertFloatEquals("Velocity settled to 0", 0.0f, engine.getVelocity(), 0.005f);
        assertEquals("Active center index is 3", 3, engine.getActiveCenterIndex());

        // 6. Tap vs Drag Classification: < 6.0px threshold
        assertTrue("Movement < 6px (hypot 5px) is a click/tap",
                CoverFlowPhysicsEngine.isClickGesture(100.0f, 100.0f, 103.0f, 104.0f, false));

        assertTrue("Movement >= 6px (8px horizontal) is NOT a click (it is drag)",
                !CoverFlowPhysicsEngine.isClickGesture(100.0f, 100.0f, 108.0f, 100.0f, false));

        assertTrue("If hasMoved is true, never a click even if distance < 6px",
                !CoverFlowPhysicsEngine.isClickGesture(100.0f, 100.0f, 101.0f, 101.0f, true));

        // 7. Card Tap Action: Center vs Side
        engine.setCurrentPos(2.0f);
        engine.setTargetPos(2.0f);
        boolean centerTapAction = engine.handleCardTap(2);
        assertTrue("Tapping center card (index 2) triggers open/flip action", centerTapAction);

        boolean sideTapAction = engine.handleCardTap(4);
        assertTrue("Tapping side card (index 4) does NOT trigger flip; shifts target", !sideTapAction);
        assertFloatEquals("Target position shifted to side card index 4.0", 4.0f, engine.getTargetPos(), 0.01f);
    }

    /**
     * SCENARIO 5: Lyric Wave Engine & 750ms Sweep-to-Settle
     */
    private static void testScenario5_LyricWaveEngineAndSweepToSettle() {
        System.out.println("\n--- [SCENARIO 5] Lyric Wave Engine & 750ms Sweep-to-Settle ---");

        // 1. Active lyric resolution from timestamps
        List<LyricLine> lyrics = new ArrayList<LyricLine>();
        lyrics.add(new LyricLine(0L, "First line of lyric"));
        lyrics.add(new LyricLine(3000L, "Second line comes in at 3s"));
        lyrics.add(new LyricLine(7000L, "Third line comes in at 7s"));

        assertEquals("Playback at 1500ms resolves to line 0", 0, LyricWaveEngine.resolveActiveLyricIndex(lyrics, 1500L));
        assertEquals("Playback at 3000ms resolves to line 1", 1, LyricWaveEngine.resolveActiveLyricIndex(lyrics, 3000L));
        assertEquals("Playback at 5500ms resolves to line 1", 1, LyricWaveEngine.resolveActiveLyricIndex(lyrics, 5500L));
        assertEquals("Playback at 7000ms resolves to line 2", 2, LyricWaveEngine.resolveActiveLyricIndex(lyrics, 7000L));
        assertEquals("Playback at 9000ms resolves to line 2 (last line)", 2, LyricWaveEngine.resolveActiveLyricIndex(lyrics, 9000L));

        // 2. 750ms Sweep-to-Settle Sinusoidal Wave Animation
        // At start (0ms): progress = 0, envelope = 1.0, not settled
        WaveStepResult step0 = LyricWaveEngine.calculateLyricWaveStep(0L, 0);
        assertFloatEquals("Step at 0ms progress is 0.0", 0.0f, step0.getProgress(), 0.01f);
        assertFloatEquals("Step at 0ms envelope is 1.0", 1.0f, step0.getEnvelope(), 0.01f);
        assertTrue("Step at 0ms is NOT settled", !step0.isSettled());

        // Mid-way (375ms = 50%): progress = 0.5, envelope > 0, wave active
        WaveStepResult stepMid = LyricWaveEngine.calculateLyricWaveStep(375L, 0);
        assertFloatEquals("Step at 375ms progress is 0.5", 0.5f, stepMid.getProgress(), 0.01f);
        assertTrue("Step at 375ms envelope is decaying", stepMid.getEnvelope() < 1.0f && stepMid.getEnvelope() > 0.0f);
        assertTrue("Step at 375ms is NOT settled", !stepMid.isSettled());

        // At exactly 750ms: progress = 1.0, envelope = 0.0, displacement = 0px, settled = true
        WaveStepResult step750 = LyricWaveEngine.calculateLyricWaveStep(750L, 0);
        assertFloatEquals("Step at 750ms progress is 1.0", 1.0f, step750.getProgress(), 0.01f);
        assertFloatEquals("Step at 750ms envelope is 0.0", 0.0f, step750.getEnvelope(), 0.01f);
        assertFloatEquals("Step at 750ms translateY is 0.0px", 0.0f, step750.getTranslateY(), 0.01f);
        assertFloatEquals("Step at 750ms rotate is 0.0deg", 0.0f, step750.getRotate(), 0.01f);
        assertTrue("Step at 750ms is fully settled", step750.isSettled());

        // Past 750ms (e.g. 1200ms): remains completely settled at 0px steady-state
        WaveStepResult stepPast = LyricWaveEngine.calculateLyricWaveStep(1200L, 0);
        assertFloatEquals("Step at 1200ms translateY remains 0.0px", 0.0f, stepPast.getTranslateY(), 0.01f);
        assertTrue("Step at 1200ms remains settled", stepPast.isSettled());

        // 3. Lyrics Track Centering Offset Calculation (720x720 display)
        // Top line (200px) with 40px height on 720px viewport: 200 + 20 - 360 = -140 -> clamped to 0px
        float offsetTop = LyricWaveEngine.calculateLyricsTrackOffset(200.0f, 40.0f, 720.0f);
        assertFloatEquals("Top lyric offset clamps to 0px", 0.0f, offsetTop, 0.01f);

        // Lower line (500px): 500 + 20 - 360 = 160px offset
        float offsetMid = LyricWaveEngine.calculateLyricsTrackOffset(500.0f, 40.0f, 720.0f);
        assertFloatEquals("Mid lyric offset centers at 160px", 160.0f, offsetMid, 0.01f);

        // 4. Scrubber Seek Ratio Clamping
        float ratioStart = LyricWaveEngine.calculateScrubRatio(36.0f, 36.0f, 648.0f);
        assertFloatEquals("Scrubber at bar left is 0.0", 0.0f, ratioStart, 0.01f);

        float ratioMid = LyricWaveEngine.calculateScrubRatio(360.0f, 36.0f, 648.0f);
        assertFloatEquals("Scrubber at bar center is 0.5", 0.5f, ratioMid, 0.01f);

        float ratioEnd = LyricWaveEngine.calculateScrubRatio(684.0f, 36.0f, 648.0f);
        assertFloatEquals("Scrubber at bar right is 1.0", 1.0f, ratioEnd, 0.01f);

        float ratioUnder = LyricWaveEngine.calculateScrubRatio(10.0f, 36.0f, 648.0f);
        assertFloatEquals("Scrubber touch before bar clamps to 0.0", 0.0f, ratioUnder, 0.01f);

        float ratioOver = LyricWaveEngine.calculateScrubRatio(800.0f, 36.0f, 648.0f);
        assertFloatEquals("Scrubber touch after bar clamps to 1.0", 1.0f, ratioOver, 0.01f);
    }

    /**
     * SCENARIO 6: 2D Linked-Panorama Continuous Scroll & Boundary Edge Advances
     */
    private static void testScenario6_2DLinkedPanoramaContinuousScroll() {
        System.out.println("\n--- [SCENARIO 6] 2D Linked-Panorama Continuous Scroll ---");

        ZuneInputController controller = new ZuneInputController();
        assertEquals("Initial section is Music (0)", ZuneInputController.SECTION_MUSIC, controller.getActiveSectionIndex());
        assertEquals("Initial item is 0", 0, controller.getSelectedItemIndex(ZuneInputController.SECTION_MUSIC));

        // 1. Step through Music (item counts = 4: 0, 1, 2, 3)
        controller.stepForward(1);
        assertEquals("Music item 1", 1, controller.getSelectedItemIndex(ZuneInputController.SECTION_MUSIC));
        controller.stepForward(1);
        assertEquals("Music item 2", 2, controller.getSelectedItemIndex(ZuneInputController.SECTION_MUSIC));
        controller.stepForward(1);
        assertEquals("Music item 3", 3, controller.getSelectedItemIndex(ZuneInputController.SECTION_MUSIC));

        // 2. Bottom-edge overflow into Photos (Section 1)
        controller.stepForward(1);
        assertEquals("Bottom-edge overflow advances to Photos section (1)", ZuneInputController.SECTION_PHOTOS, controller.getActiveSectionIndex());
        assertEquals("First item of Photos is selected (0)", 0, controller.getSelectedItemIndex(ZuneInputController.SECTION_PHOTOS));

        // Step through Photos (3 items: 0, 1, 2)
        controller.stepForward(1);
        assertEquals("Photos item 1", 1, controller.getSelectedItemIndex(ZuneInputController.SECTION_PHOTOS));
        controller.stepForward(1);
        assertEquals("Photos item 2", 2, controller.getSelectedItemIndex(ZuneInputController.SECTION_PHOTOS));

        // 3. Bottom-edge overflow into Settings (Section 2)
        controller.stepForward(1);
        assertEquals("Bottom-edge overflow advances to Settings section (2)", ZuneInputController.SECTION_SETTINGS, controller.getActiveSectionIndex());
        assertEquals("First item of Settings is selected (0)", 0, controller.getSelectedItemIndex(ZuneInputController.SECTION_SETTINGS));

        // Step through remaining settings items: 1..6
        for (int i = 1; i <= 6; i++) {
            controller.stepForward(1);
            assertEquals("Settings item " + i, i, controller.getSelectedItemIndex(ZuneInputController.SECTION_SETTINGS));
        }

        // 4. Bottom-edge overflow into Playlists (Section 3)
        controller.stepForward(1);
        assertEquals("Bottom-edge overflow advances to Playlists section (3)", ZuneInputController.SECTION_PLAYLISTS, controller.getActiveSectionIndex());
        assertEquals("First item of Playlists is selected (0)", 0, controller.getSelectedItemIndex(ZuneInputController.SECTION_PLAYLISTS));

        controller.stepForward(1);
        assertEquals("Playlists item 1", 1, controller.getSelectedItemIndex(ZuneInputController.SECTION_PLAYLISTS));

        // 5. Bottom-edge overflow into Now Playing (Section 4)
        controller.stepForward(1);
        assertEquals("Bottom-edge overflow advances to Now Playing section (4)", ZuneInputController.SECTION_NOW_PLAYING, controller.getActiveSectionIndex());
        assertTrue("Now Playing is automatically active upon reaching section 4", controller.isNowPlayingActive());

        // 6. Reverse retreat: exit Now Playing back to Playlists
        controller.exitNowPlaying();
        assertEquals("Exiting Now Playing returns to Playlists (3)", ZuneInputController.SECTION_PLAYLISTS, controller.getActiveSectionIndex());

        // Retreat back through Playlists to Settings
        controller.stepBackward(1); // from item 1 to 0 in Playlists
        assertEquals("Playlists item 0", 0, controller.getSelectedItemIndex(ZuneInputController.SECTION_PLAYLISTS));

        controller.stepBackward(1); // retreats into Settings
        assertEquals("Top-edge retreat moves back to Settings section (2)", ZuneInputController.SECTION_SETTINGS, controller.getActiveSectionIndex());
        assertEquals("Last item of Settings (6) selected", 6, controller.getSelectedItemIndex(ZuneInputController.SECTION_SETTINGS));

        // 7. Anti-Overshoot Guardrail: Fast spin (steps = 5) inside a section clamps to boundary first
        controller.setActiveSectionIndex(ZuneInputController.SECTION_SETTINGS);
        controller.setSelectedItemIndex(ZuneInputController.SECTION_SETTINGS, 2);
        controller.stepForward(5);
        assertEquals("Fast spin stays in Settings", ZuneInputController.SECTION_SETTINGS, controller.getActiveSectionIndex());
        assertEquals("Fast spin clamps to last item (6) of Settings", 6, controller.getSelectedItemIndex(ZuneInputController.SECTION_SETTINGS));

        // Next tick then crosses boundary cleanly
        controller.stepForward(5);
        assertEquals("Next tick advances exactly to Playlists", ZuneInputController.SECTION_PLAYLISTS, controller.getActiveSectionIndex());
        assertEquals("Lands on item 0 of Playlists", 0, controller.getSelectedItemIndex(ZuneInputController.SECTION_PLAYLISTS));
    }
}
