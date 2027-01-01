package com.edisound.skin.zune3d.input;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Pure Java 7 Physical QWERTY & Rotary Dial Input Controller for Zune 3D Skin.
 *
 * Implements:
 * 1. 10-Key Circular Dial Ring ('y', 'u', 'j', 'n', 'b', 'v', 'c', 'f', 'r', 't')
 *    with Anchor-First Anti-Jump protection and velocity scaling.
 * 2. 2D Linked-Panorama navigation across 5 core sections:
 *    [0: MUSIC, 1: PHOTOS, 2: SETTINGS, 3: PLAYLISTS, 4: NOW_PLAYING]
 *    with boundary edge overflow and anti-overshoot guardrails.
 * 3. Strict Now Playing input lock:
 *    Disables rotary ring and arrow navigation while in Now Playing (when no modals are open);
 *    Only Space (Play/Pause) and Backspace/Escape (Exit Now Playing) are accepted.
 * 4. Backspace LIFO stack for modals (70% QRIS lightbox, playlist picker, settings sub-views).
 * 5. Text input bypass and watchdog safety timers.
 *
 * Fully compliant with pure Java 7 (Android API 18 / BlackBerry 10 / Dalvik runtime).
 */
public class ZuneInputController {

    /** 10-key QWERTY dial ring in clockwise physical order */
    public static final char[] DIAL_RING = new char[] {
        'y', 'u', 'j', 'n', 'b', 'v', 'c', 'f', 'r', 't'
    };

    /** Panorama Section Constants */
    public static final int SECTION_MUSIC       = 0;
    public static final int SECTION_PHOTOS      = 1;
    public static final int SECTION_SETTINGS    = 2;
    public static final int SECTION_PLAYLISTS   = 3;
    public static final int SECTION_NOW_PLAYING = 4;
    public static final int NUM_SECTIONS        = 5;

    /** Default item counts per section matching Zune HD Panorama */
    public static final int[] DEFAULT_SECTION_ITEM_COUNTS = new int[] { 4, 3, 7, 2, 1 };

    private final int[] sectionItemCounts;
    private final int[] selectedIndices;
    private int activeSectionIndex = SECTION_MUSIC;
    private int returnSectionIndex = SECTION_MUSIC; // Section to return to upon exiting Now Playing

    // Anchor-first state
    private int anchorIndex = -1; // -1 represents null/unassigned
    private long lastStepTime = 0L;
    private final long idleTimeoutMs = 650L;

    // Watchdog & Key tracking
    private final long keyMaxAgeMs = 1500L;
    private long lastInputTime = 0L;
    private long lastEscapeTime = 0L;
    private final Set<String> pressedKeys = new HashSet<String>();
    private final Map<String, Long> keyDownTimes = new HashMap<String, Long>();

    // Modes & LIFO modal stack
    private boolean nowPlayingActive = false;
    private boolean textInputActive = false;
    private final BackspaceLifoStack backspaceLifoStack = new BackspaceLifoStack();

    private ZuneInputListener listener;

    public ZuneInputController() {
        this(DEFAULT_SECTION_ITEM_COUNTS, null);
    }

    public ZuneInputController(ZuneInputListener listener) {
        this(DEFAULT_SECTION_ITEM_COUNTS, listener);
    }

    public ZuneInputController(int[] itemCounts, ZuneInputListener listener) {
        if (itemCounts != null && itemCounts.length >= NUM_SECTIONS) {
            this.sectionItemCounts = new int[itemCounts.length];
            System.arraycopy(itemCounts, 0, this.sectionItemCounts, 0, itemCounts.length);
        } else {
            this.sectionItemCounts = new int[DEFAULT_SECTION_ITEM_COUNTS.length];
            System.arraycopy(DEFAULT_SECTION_ITEM_COUNTS, 0, this.sectionItemCounts, 0, DEFAULT_SECTION_ITEM_COUNTS.length);
        }
        this.selectedIndices = new int[this.sectionItemCounts.length];
        this.listener = listener;
    }

    public void setListener(ZuneInputListener listener) {
        this.listener = listener;
    }

    public BackspaceLifoStack getBackspaceLifoStack() {
        return backspaceLifoStack;
    }

    public boolean isNowPlayingActive() {
        return nowPlayingActive;
    }

    public void setNowPlayingActive(boolean active) {
        if (this.nowPlayingActive != active) {
            this.nowPlayingActive = active;
            if (active) {
                if (this.activeSectionIndex != SECTION_NOW_PLAYING) {
                    this.returnSectionIndex = this.activeSectionIndex;
                    this.activeSectionIndex = SECTION_NOW_PLAYING;
                    this.selectedIndices[SECTION_NOW_PLAYING] = 0;
                }
            } else {
                if (this.activeSectionIndex == SECTION_NOW_PLAYING) {
                    this.activeSectionIndex = this.returnSectionIndex;
                }
            }
            emergencyReset();
        }
    }

    public boolean isTextInputActive() {
        return textInputActive;
    }

    public void setTextInputActive(boolean active) {
        this.textInputActive = active;
        if (active) {
            resetAnchor();
        }
    }

    public int getActiveSectionIndex() {
        return activeSectionIndex;
    }

    public void setActiveSectionIndex(int sectionIndex) {
        if (sectionIndex >= 0 && sectionIndex < sectionItemCounts.length) {
            int old = this.activeSectionIndex;
            this.activeSectionIndex = sectionIndex;
            if (sectionIndex == SECTION_NOW_PLAYING) {
                this.nowPlayingActive = true;
            } else {
                this.nowPlayingActive = false;
                this.returnSectionIndex = sectionIndex;
            }
            emergencyReset();
            if (listener != null && old != sectionIndex) {
                listener.onSectionChanged(sectionIndex, old);
            }
        }
    }

    public int getSelectedItemIndex(int sectionIndex) {
        if (sectionIndex >= 0 && sectionIndex < selectedIndices.length) {
            return selectedIndices[sectionIndex];
        }
        return 0;
    }

    public void setSelectedItemIndex(int sectionIndex, int itemIndex) {
        if (sectionIndex >= 0 && sectionIndex < selectedIndices.length) {
            int max = Math.max(0, sectionItemCounts[sectionIndex] - 1);
            int clamped = Math.max(0, Math.min(max, itemIndex));
            this.selectedIndices[sectionIndex] = clamped;
            if (listener != null) {
                listener.onItemSelected(sectionIndex, clamped);
            }
        }
    }

    public int getAnchorIndex() {
        return anchorIndex;
    }

    public long getLastStepTime() {
        return lastStepTime;
    }

    /**
     * Resets the slide gesture anchor and step timing.
     */
    public void resetAnchor() {
        this.anchorIndex = -1;
        this.lastStepTime = 0L;
    }

    /**
     * Cleans up all pressed keys and anchors (e.g. on window blur or mode change).
     */
    public void emergencyReset() {
        pressedKeys.clear();
        keyDownTimes.clear();
        resetAnchor();
    }

    /**
     * Finds the index of a key in the 10-key circular ring:
     * ['y', 'u', 'j', 'n', 'b', 'v', 'c', 'f', 'r', 't']
     * @return 0..9 or -1 if not a dial key
     */
    public static int getDialIndex(char key) {
        char lower = Character.toLowerCase(key);
        for (int i = 0; i < DIAL_RING.length; i++) {
            if (DIAL_RING[i] == lower) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Computes the shortest signed circular distance on the 10-step looping ring: [-5, +5].
     * Formula: ((toIndex - fromIndex + 15) % 10) - 5
     * Positive = Clockwise (Down / Next)
     * Negative = Counter-Clockwise (Up / Prev)
     */
    public static int calculateSignedDelta(int fromIndex, int toIndex) {
        return ((toIndex - fromIndex + 15) % 10) - 5;
    }

    /**
     * Calculates velocity-based steps multiplier based on elapsed milliseconds dt:
     * - dt <= 60ms: 5 steps
     * - dt <= 85ms: 4 steps
     * - dt <= 120ms: 3 steps
     * - dt <= 240ms: 2 steps
     * - dt > 240ms: 1 step
     */
    public static int calculateStepsMultiplier(long dt) {
        if (dt <= 60L) return 5;
        if (dt <= 85L) return 4;
        if (dt <= 120L) return 3;
        if (dt <= 240L) return 2;
        return 1;
    }

    /**
     * Main physical key-down event dispatcher.
     *
     * @param key String representation of the key ('y', ' ', 'Backspace', 'ArrowLeft', etc.)
     * @param now Current timestamp in milliseconds
     * @return true if key was consumed/handled
     */
    public synchronized boolean handleKeyDown(String key, long now) {
        if (key == null) return false;
        String rawKey = key.toLowerCase();

        // 0a. Watchdog: Auto-recover if idle for more than 2000ms
        if (lastInputTime > 0L && (now - lastInputTime > 2000L)) {
            emergencyReset();
        }
        lastInputTime = now;

        // 0b. Watchdog: Purge expired keys
        purgeExpiredKeys(now);

        // 0c. Emergency Reset on Double-Escape within 500ms
        if ("escape".equalsIgnoreCase(key) || "\u001B".equals(key)) {
            boolean isDoubleEscape = (now - lastEscapeTime <= 500L);
            lastEscapeTime = now;
            if (isDoubleEscape) {
                emergencyReset();
                handleBackAction();
                return true;
            }
        }

        // 0d. Text Input Bypass
        if (textInputActive) {
            if ("escape".equalsIgnoreCase(key) || "\u001B".equals(key)) {
                resetAnchor();
                handleBackAction();
                return true;
            }
            return false;
        }

        pressedKeys.add(rawKey);
        if (!keyDownTimes.containsKey(rawKey)) {
            keyDownTimes.put(rawKey, now);
        }

        // =========================================================================
        // 1. STRICT NOW PLAYING INPUT LOCK
        // When Now Playing is active (and no modal is open), ALL rotary ring and
        // arrow navigation is disabled. ONLY Space (Play/Pause) and Backspace/Escape
        // (Exit Now Playing) are processed.
        // =========================================================================
        if (nowPlayingActive && !backspaceLifoStack.hasHandlers()) {
            if (" ".equals(key) || "space".equalsIgnoreCase(key)) {
                if (listener != null) {
                    listener.onPlayPause();
                }
                return true;
            }
            if ("backspace".equalsIgnoreCase(key) || "\b".equals(key) ||
                "escape".equalsIgnoreCase(key) || "\u001B".equals(key)) {
                exitNowPlaying();
                return true;
            }
            // All other navigation keys strictly ignored
            return false;
        }

        // =========================================================================
        // 2. BACKSPACE / ESCAPE MODAL POPPING & NAVIGATION
        // =========================================================================
        if ("backspace".equalsIgnoreCase(key) || "\b".equals(key) ||
            "escape".equalsIgnoreCase(key) || "\u001B".equals(key)) {
            resetAnchor();
            handleBackAction();
            return true;
        }

        // =========================================================================
        // 3. SELECT / ACTION: Space (' ') or Enter
        // =========================================================================
        if (" ".equals(key) || "space".equalsIgnoreCase(key) ||
            "enter".equalsIgnoreCase(key) || "\n".equals(key) || "\r".equals(key)) {
            resetAnchor();
            if (listener != null) {
                listener.onSelect();
            }
            return true;
        }

        // =========================================================================
        // 4. MENU TOGGLE: 'm' / 'M'
        // =========================================================================
        if ("m".equals(rawKey)) {
            resetAnchor();
            if (listener != null) {
                listener.onMenuToggle();
            }
            return true;
        }

        // =========================================================================
        // 5. DIRECTIONAL ARROW KEYS
        // =========================================================================
        if ("arrowright".equalsIgnoreCase(key)) {
            resetAnchor();
            if (listener != null) {
                listener.onNextTrack();
            } else {
                stepForward(1);
            }
            return true;
        }
        if ("arrowleft".equalsIgnoreCase(key)) {
            resetAnchor();
            if (listener != null) {
                listener.onPrevTrack();
            } else {
                stepBackward(1);
            }
            return true;
        }
        if ("arrowup".equalsIgnoreCase(key)) {
            resetAnchor();
            stepBackward(1);
            return true;
        }
        if ("arrowdown".equalsIgnoreCase(key)) {
            resetAnchor();
            stepForward(1);
            return true;
        }

        // =========================================================================
        // 6. 10-KEY CIRCULAR ROTARY DIAL RING (PURE SCROLL ONLY)
        // ['y', 'u', 'j', 'n', 'b', 'v', 'c', 'f', 'r', 't']
        // =========================================================================
        if (key.length() == 1) {
            int dialIndex = getDialIndex(key.charAt(0));
            if (dialIndex != -1) {
                // First key press: Setting the Anchor (Zero Movement)
                if (anchorIndex == -1 || (now - lastStepTime > idleTimeoutMs)) {
                    anchorIndex = dialIndex;
                    lastStepTime = now;
                    // Strict zero movement on first touch
                    return true;
                }

                // Subsequent key press within active timeout
                if (dialIndex == anchorIndex) {
                    // Same key held / repeated
                    return true;
                }

                int delta = calculateSignedDelta(anchorIndex, dialIndex);

                // Fat-finger noise suppression for jumps > 3
                if (Math.abs(delta) > 3) {
                    return true;
                }

                if (delta != 0) {
                    long dt = Math.max(1L, now - lastStepTime);
                    int steps = calculateStepsMultiplier(dt);

                    if (delta > 0) {
                        stepForward(steps);
                    } else {
                        stepBackward(steps);
                    }

                    anchorIndex = dialIndex;
                    lastStepTime = now;
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Key up event handler for key registry release.
     */
    public synchronized boolean handleKeyUp(String key, long now) {
        if (key == null) return false;
        String rawKey = key.toLowerCase();
        purgeExpiredKeys(now);
        pressedKeys.remove(rawKey);
        keyDownTimes.remove(rawKey);
        return false;
    }

    /**
     * Executes back action in hierarchical priority:
     * 1. Top handler on Backspace LIFO stack (modal, QRIS lightbox, popup)
     * 2. Exit Now Playing back to previous panorama section
     * 3. Trigger listener.onBack()
     */
    public synchronized void handleBackAction() {
        if (backspaceLifoStack.hasHandlers()) {
            backspaceLifoStack.pop();
            return;
        }
        if (nowPlayingActive) {
            exitNowPlaying();
            return;
        }
        if (listener != null) {
            listener.onBack();
        }
    }

    /**
     * Exits Now Playing mode and restores the previous panorama section,
     * resetting the dial anchor so the next turn starts freshly without jump.
     */
    public synchronized void exitNowPlaying() {
        this.nowPlayingActive = false;
        int oldSection = this.activeSectionIndex;
        this.activeSectionIndex = this.returnSectionIndex;
        emergencyReset();
        if (listener != null && oldSection != activeSectionIndex) {
            listener.onSectionChanged(activeSectionIndex, oldSection);
        }
    }

    /**
     * Advances clockwise / downward through the 2D linked panorama with anti-overshoot guardrails.
     * @param steps Velocity-scaled steps count
     */
    public synchronized void stepForward(int steps) {
        if (nowPlayingActive) return;

        int curSec = activeSectionIndex;
        int curItem = selectedIndices[curSec];
        int maxItem = Math.max(0, sectionItemCounts[curSec] - 1);

        if (curItem < maxItem) {
            // Anti-overshoot guardrail: Clamps to section boundary first
            selectedIndices[curSec] = Math.min(maxItem, curItem + steps);
            if (listener != null) {
                listener.onStepForward(steps);
                listener.onItemSelected(curSec, selectedIndices[curSec]);
            }
        } else {
            // Bottom-Edge Panorama Advance
            if (curSec < NUM_SECTIONS - 1) {
                int nextSec = curSec + 1;
                if (nextSec == SECTION_NOW_PLAYING) {
                    returnSectionIndex = curSec;
                    nowPlayingActive = true;
                }
                activeSectionIndex = nextSec;
                selectedIndices[nextSec] = 0;
                if (listener != null) {
                    listener.onStepForward(steps);
                    listener.onSectionChanged(nextSec, curSec);
                    listener.onItemSelected(nextSec, 0);
                }
            }
        }
    }

    /**
     * Retreats counter-clockwise / upward through the 2D linked panorama with anti-overshoot guardrails.
     * @param steps Velocity-scaled steps count
     */
    public synchronized void stepBackward(int steps) {
        if (nowPlayingActive) return;

        int curSec = activeSectionIndex;
        int curItem = selectedIndices[curSec];

        if (curItem > 0) {
            selectedIndices[curSec] = Math.max(0, curItem - steps);
            if (listener != null) {
                listener.onStepBackward(steps);
                listener.onItemSelected(curSec, selectedIndices[curSec]);
            }
        } else {
            // Top-Edge Panorama Retreat
            if (curSec > 0) {
                int prevSec = curSec - 1;
                activeSectionIndex = prevSec;
                int prevMax = Math.max(0, sectionItemCounts[prevSec] - 1);
                selectedIndices[prevSec] = prevMax;
                if (listener != null) {
                    listener.onStepBackward(steps);
                    listener.onSectionChanged(prevSec, curSec);
                    listener.onItemSelected(prevSec, prevMax);
                }
            }
        }
    }

    private void purgeExpiredKeys(long now) {
        Set<String> expired = new HashSet<String>();
        for (Map.Entry<String, Long> entry : keyDownTimes.entrySet()) {
            if (now - entry.getValue() > keyMaxAgeMs) {
                expired.add(entry.getKey());
            }
        }
        for (String k : expired) {
            keyDownTimes.remove(k);
            pressedKeys.remove(k);
        }
    }
}
