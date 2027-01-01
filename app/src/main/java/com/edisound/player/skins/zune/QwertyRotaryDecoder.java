package com.edisound.player.skins.zune;

import android.view.KeyEvent;

/**
 * Pure Java 7 Physical QWERTY 10-Key Circular Rotary Dial Decoder
 * for BlackBerry Q10 / Classic / Passport hardware keyboards.
 *
 * 1:1 port of Zune 3D QwertyDialEngine / qwertyRotaryMath:
 * - Physical clockwise ring: Y(0) -> U(1) -> J(2) -> N(3) -> B(4) -> V(5) -> C(6) -> F(7) -> R(8) -> T(9) -> (Y)
 * - Anchor-First Anti-Jump: First touch on any ring key sets the anchor with ZERO movement (0 steps).
 * - Rolling between adjacent ring keys computes shortest circular signed delta [-5, +5] with velocity scaling.
 * - Space-brush guard prevents accidental Spacebar clicks while rolling over bottom ring keys (B/V).
 */
public class QwertyRotaryDecoder {

    private static final int RING_COUNT = 10;
    private static final long IDLE_TIMEOUT_MS = 650L;
    private static final long ROTARY_SPACE_GUARD_MS = 280L;
    private static final float ROTARY_MENU_GAIN = 0.70f;

    private int mAnchorIndex = -1;
    private long mLastStepTime = 0L;
    private long mLastRingTouchTime = 0L;
    private float mMenuAccum = 0f;
    private float mWallAccum = 0f;
    private int mLastDir = 0;

    /**
     * Maps Android KeyEvent keyCodes to ring indices 0..9.
     * Returns -1 if keyCode is not part of the rotary ring.
     */
    public static int getRingIndex(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_Y: return 0;
            case KeyEvent.KEYCODE_U: return 1;
            case KeyEvent.KEYCODE_J: return 2;
            case KeyEvent.KEYCODE_N: return 3;
            case KeyEvent.KEYCODE_B: return 4;
            case KeyEvent.KEYCODE_V: return 5;
            case KeyEvent.KEYCODE_C: return 6;
            case KeyEvent.KEYCODE_F: return 7;
            case KeyEvent.KEYCODE_R: return 8;
            case KeyEvent.KEYCODE_T: return 9;
            default: return -1;
        }
    }

    /**
     * Maps a full KeyEvent (keyCode + unicode fallback for BlackBerry hardware IME quirks) to ring indices 0..9.
     */
    public static int getRingIndex(KeyEvent event) {
        if (event == null) return -1;
        int byCode = getRingIndex(event.getKeyCode());
        if (byCode >= 0) return byCode;
        int uc = event.getUnicodeChar();
        if (uc <= 0) return -1;
        char c = Character.toLowerCase((char) uc);
        switch (c) {
            case 'y': return 0;
            case 'u': return 1;
            case 'j': return 2;
            case 'n': return 3;
            case 'b': return 4;
            case 'v': return 5;
            case 'c': return 6;
            case 'f': return 7;
            case 'r': return 8;
            case 't': return 9;
            default: return -1;
        }
    }

    public static boolean isRingKeyCode(int keyCode) {
        return getRingIndex(keyCode) >= 0;
    }

    public static boolean isRingKeyEvent(KeyEvent event) {
        return getRingIndex(event) >= 0;
    }

    /**
     * Detects Backspace / Delete / Escape across Android keyCodes, Linux/BB10 hardware scanCodes, and unicode control chars.
     */
    public static boolean isBackOrDeleteKey(KeyEvent event) {
        if (event == null) return false;
        int keyCode = event.getKeyCode();
        if (keyCode == KeyEvent.KEYCODE_DEL
                || keyCode == KeyEvent.KEYCODE_FORWARD_DEL
                || keyCode == KeyEvent.KEYCODE_ESCAPE
                || keyCode == KeyEvent.KEYCODE_CLEAR) {
            return true;
        }
        int scan = event.getScanCode();
        if (scan == 14 || scan == 111) {
            return true;
        }
        int uc = event.getUnicodeChar();
        return uc == 8 || uc == 127;
    }

    public static boolean isSpaceKey(KeyEvent event) {
        if (event == null) return false;
        return event.getKeyCode() == KeyEvent.KEYCODE_SPACE || event.getUnicodeChar() == ' ';
    }

    public static boolean isEnterKey(KeyEvent event) {
        if (event == null) return false;
        int keyCode = event.getKeyCode();
        if (keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) {
            int uc = event.getUnicodeChar();
            return uc == '\n' || uc == '\r';
        }
        return false;
    }

    /**
     * Returns true for alphabetic keys adjacent to or inside the rotary ring (e.g. G, H, E, D, S, I, K, M, X)
     * so stray thumb brushes can be swallowed cleanly without side effects.
     */
    public static boolean isNonRingLetterOrSpaceAreaNoise(int keyCode) {
        return !isRingKeyCode(keyCode)
                && keyCode >= KeyEvent.KEYCODE_A
                && keyCode <= KeyEvent.KEYCODE_Z;
    }

    /**
     * Resets the current ring anchor (call on screen/overlay switch or non-ring action).
     */
    public synchronized void reset() {
        mAnchorIndex = -1;
        mLastStepTime = 0L;
        mLastRingTouchTime = 0L;
        mMenuAccum = 0f;
        mWallAccum = 0f;
        mLastDir = 0;
    }

    public synchronized long getLastRingTouchTime() {
        return mLastRingTouchTime;
    }

    /**
     * Returns true if a rotary ring key was touched within the last ROTARY_SPACE_GUARD_MS.
     * Prevents accidental Spacebar graze while spinning along bottom keys B/V on BlackBerry Q10.
     */
    public synchronized boolean isRecentlySpinning(long nowMs) {
        return mLastRingTouchTime > 0L && (nowMs - mLastRingTouchTime) < ROTARY_SPACE_GUARD_MS;
    }

    public synchronized int decodeStep(int keyCode, long nowMs) {
        return decodeWithAccum(getRingIndex(keyCode), nowMs, false);
    }

    /**
     * Decodes a physical key down event along the 10-key QWERTY ring (menu/list calibrated 70% speed).
     */
    public synchronized int decodeStep(KeyEvent event, long nowMs) {
        return decodeMenuStep(event, nowMs);
    }

    /**
     * Calibrated 70% scroll decoder for menus, lists, and settings outside the 3D Album Wall.
     * Seeds on initial tick or reversal for zero-lag response, then advances at 0.70 steps per key transition.
     */
    public synchronized int decodeMenuStep(KeyEvent event, long nowMs) {
        if (event == null || event.getRepeatCount() > 0) {
            return 0;
        }
        return decodeWithAccum(getRingIndex(event), nowMs, false);
    }

    /**
     * Smooth iPod Nano Cover Flow decoder for the 3D Album Wall.
     * Emits strictly +/-1 per key transition at a weighted cadence (~6-8 albums per full wheel spin).
     */
    public synchronized int decodeCoverFlowStep(KeyEvent event, long nowMs) {
        if (event == null || event.getRepeatCount() > 0) {
            return 0;
        }
        return decodeWithAccum(getRingIndex(event), nowMs, true);
    }

    private int decodeWithAccum(int idx, long nowMs, boolean coverFlowMode) {
        if (idx < 0) return 0;

        mLastRingTouchTime = nowMs;

        // Anchor-first: First key touch or expired idle sets anchor with ZERO movement
        if (mAnchorIndex == -1 || (nowMs - mLastStepTime) > IDLE_TIMEOUT_MS) {
            mAnchorIndex = idx;
            mLastStepTime = nowMs;
            mMenuAccum = 0f;
            mWallAccum = 0f;
            mLastDir = 0;
            return 0;
        }

        // Same key pressed again: refresh step timer, no jump
        if (idx == mAnchorIndex) {
            mLastStepTime = nowMs;
            return 0;
        }

        // Shortest signed circular distance on the 10-key loop: [-5, +5]
        int delta = ((idx - mAnchorIndex + 15) % RING_COUNT) - 5;

        // Ignore noise / fat-finger jumps across keyboard (> 3 steps away)
        if (delta == 0 || Math.abs(delta) > 3) {
            return 0;
        }

        int dir = (delta > 0) ? 1 : -1;
        long dt = Math.max(1L, nowMs - mLastStepTime);

        mAnchorIndex = idx;
        mLastStepTime = nowMs;

        if (coverFlowMode) {
            float gain = (dt <= 75L) ? 0.85f : 0.65f;
            if (mLastDir == 0 || mLastDir != dir) {
                mWallAccum = (1.0f - gain) * dir;
            }
            mLastDir = dir;
            mWallAccum += gain * dir;
            if (Math.abs(mWallAccum) >= 1.0f) {
                mWallAccum -= dir * 1.0f;
                return dir;
            }
            return 0;
        } else {
            if (mLastDir == 0 || mLastDir != dir) {
                mMenuAccum = (1.0f - ROTARY_MENU_GAIN) * dir;
            }
            mLastDir = dir;
            mMenuAccum += ROTARY_MENU_GAIN * dir;
            if (Math.abs(mMenuAccum) >= 1.0f) {
                mMenuAccum -= dir * 1.0f;
                return dir;
            }
            return 0;
        }
    }
}
