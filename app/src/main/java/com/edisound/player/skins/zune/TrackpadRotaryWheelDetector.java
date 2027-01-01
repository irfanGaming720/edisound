package com.edisound.player.skins.zune;

import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;

/**
 * Dual-mode BlackBerry Classic (Q20) Optical Trackpad Engine (Pure Java 7, API 18, zero per-frame allocations).
 *
 * Uses absolute velocity-angle tracking theta = atan2(dy, dx) with strict +/-PI wrap-around,
 * >1.8 rad jump rejection, finger lift-off & pressure drop detection, instant 120ms idle decay,
 * 250ms single-source MotionEvent locking against duplicate BB10 DPAD key injection, and
 * 60ms rate-limited tick emission with zero backlog retention.
 */
public class TrackpadRotaryWheelDetector {

    public interface Listener {
        void onRotaryTick(int direction);       // +1 CW (next / scroll down), -1 CCW (prev / scroll up)
        void onLinearVertical(int direction);   // -1 UP, +1 DOWN
        void onLinearHorizontal(int direction); // -1 LEFT, +1 RIGHT
        void onCenterClick();                   // Trackpad center press / KEYCODE_DPAD_CENTER
    }

    private static final float STEP_THRESHOLD_RAD = 0.55f;
    private static final float MAX_FRAME_DELTA_RAD = 1.8f;
    private static final long IDLE_DECAY_MS = 120L;
    private static final long MIN_TICK_INTERVAL_MS = 60L;
    private static final long MOTION_LOCK_WINDOW_MS = 250L;

    private static final float MIN_DELTA_EPS_TRACKBALL = 0.08f;
    private static final float MIN_DELTA_EPS_POINTER = 4.0f;
    private static final float POINTER_PIXEL_DIVISOR = 24.0f;

    private static final long LINEAR_DEBOUNCE_MS = 90L;
    private static final float LINEAR_MOTION_THRESHOLD = 0.55f;
    private static final float LINEAR_MAX_ANGLE_CHANGE = 0.25f;
    private static final long DPAD_CIRCLE_WINDOW_MS = 350L;

    private static final float PI_F = (float) Math.PI;
    private static final float TWO_PI_F = (float) (2.0 * Math.PI);

    private float mPrevAngle = 0.0f;
    private boolean mHasPrevAngle = false;
    private float mAngularAccum = 0.0f;
    private float mLinearX = 0.0f;
    private float mLinearY = 0.0f;
    private boolean mHasSeenNonZeroPressure = false;

    private long mLastMotionEventMs = 0L;
    private long mLastTickMs = 0L;
    private long mLastLinearEmitMs = 0L;

    private int mLastDpadQuad = -1;
    private long mLastDpadMs = 0L;
    private boolean mLastDpadWasRotary = false;

    public static boolean isTrackpadMotionSource(MotionEvent event) {
        if (event == null) return false;
        int source = event.getSource();
        if ((source & InputDevice.SOURCE_CLASS_TRACKBALL) != 0) {
            return true;
        }
        if ((source & InputDevice.SOURCE_TOUCHPAD) != 0) {
            return true;
        }
        return (source & InputDevice.SOURCE_CLASS_POINTER) != 0
                && event.getActionMasked() == MotionEvent.ACTION_SCROLL;
    }

    public static boolean isDpadKeyCode(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_DPAD_UP
                || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                || keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                || keyCode == KeyEvent.KEYCODE_DPAD_CENTER;
    }

    public boolean isMotionSourceActive(long nowMs) {
        return mLastMotionEventMs > 0L && (nowMs - mLastMotionEventMs) <= MOTION_LOCK_WINDOW_MS;
    }

    private void resetMotionState() {
        mPrevAngle = 0.0f;
        mHasPrevAngle = false;
        mAngularAccum = 0.0f;
        mLinearX = 0.0f;
        mLinearY = 0.0f;
        mHasSeenNonZeroPressure = false;
    }

    public void reset() {
        resetMotionState();
        mLastMotionEventMs = 0L;
        mLastTickMs = 0L;
        mLastLinearEmitMs = 0L;
        mLastDpadQuad = -1;
        mLastDpadMs = 0L;
        mLastDpadWasRotary = false;
    }

    public boolean onMotionEvent(MotionEvent event, long nowMs, Listener listener) {
        if (event == null || !isTrackpadMotionSource(event)) {
            return false;
        }
        if (listener == null) {
            return true;
        }

        int source = event.getSource();
        int action = event.getActionMasked();

        if (action == MotionEvent.ACTION_UP
                || action == MotionEvent.ACTION_CANCEL
                || action == MotionEvent.ACTION_HOVER_EXIT) {
            resetMotionState();
            return true;
        }

        if ((source & InputDevice.SOURCE_CLASS_TRACKBALL) != 0 && action == MotionEvent.ACTION_DOWN) {
            reset();
            listener.onCenterClick();
            return true;
        }

        float pressure = event.getPressure();
        if (pressure > 0.0f) {
            mHasSeenNonZeroPressure = true;
        }
        if (action != MotionEvent.ACTION_SCROLL
                && ((mHasSeenNonZeroPressure && pressure <= 0.0f)
                || ((source & InputDevice.SOURCE_TOUCHPAD) != 0 && pressure <= 0.0f && event.getSize() <= 0.0f))) {
            resetMotionState();
            return true;
        }

        float dx;
        float dy;
        if (action == MotionEvent.ACTION_SCROLL) {
            dx = event.getAxisValue(MotionEvent.AXIS_HSCROLL);
            dy = -event.getAxisValue(MotionEvent.AXIS_VSCROLL);
        } else {
            dx = event.getAxisValue(MotionEvent.AXIS_X);
            dy = event.getAxisValue(MotionEvent.AXIS_Y);
            if (dx == 0f && dy == 0f) {
                dx = event.getX();
                dy = event.getY();
            }
        }

        boolean isPointerPixel = (source & InputDevice.SOURCE_CLASS_POINTER) != 0
                && action != MotionEvent.ACTION_SCROLL
                && (source & InputDevice.SOURCE_CLASS_TRACKBALL) == 0;
        float minEps = isPointerPixel ? MIN_DELTA_EPS_POINTER : MIN_DELTA_EPS_TRACKBALL;
        float rawMag = (float) Math.hypot(dx, dy);
        if (rawMag < minEps) {
            return true;
        }

        if (isPointerPixel) {
            dx /= POINTER_PIXEL_DIVISOR;
            dy /= POINTER_PIXEL_DIVISOR;
        }

        if (mLastMotionEventMs > 0L && (nowMs - mLastMotionEventMs) > IDLE_DECAY_MS) {
            resetMotionState();
        }
        mLastMotionEventMs = nowMs;

        float theta = (float) Math.atan2(dy, dx);
        if (!mHasPrevAngle) {
            mPrevAngle = theta;
            mHasPrevAngle = true;
            mLinearX += dx;
            mLinearY += dy;
            return true;
        }

        float delta = theta - mPrevAngle;
        if (delta > PI_F) {
            delta -= TWO_PI_F;
        } else if (delta < -PI_F) {
            delta += TWO_PI_F;
        }
        mPrevAngle = theta;

        if (Math.abs(delta) > MAX_FRAME_DELTA_RAD) {
            return true;
        }

        mAngularAccum += delta;

        if (Math.abs(mAngularAccum) >= STEP_THRESHOLD_RAD) {
            if ((nowMs - mLastTickMs) >= MIN_TICK_INTERVAL_MS) {
                int dir = (mAngularAccum > 0f) ? 1 : -1;
                mAngularAccum = 0.0f;
                mLinearX = 0.0f;
                mLinearY = 0.0f;
                mLastTickMs = nowMs;
                listener.onRotaryTick(dir);
            } else {
                mAngularAccum = 0.0f;
            }
        } else if (Math.abs(delta) < LINEAR_MAX_ANGLE_CHANGE) {
            mLinearX += dx;
            mLinearY += dy;
            if ((nowMs - mLastLinearEmitMs) >= LINEAR_DEBOUNCE_MS
                    && (nowMs - mLastTickMs) >= MIN_TICK_INTERVAL_MS) {
                float absX = Math.abs(mLinearX);
                float absY = Math.abs(mLinearY);
                if (absY >= LINEAR_MOTION_THRESHOLD && absY >= absX * 1.25f) {
                    int dir = (mLinearY > 0f) ? 1 : -1;
                    mLinearX = 0.0f;
                    mLinearY = 0.0f;
                    mAngularAccum = 0.0f;
                    mLastLinearEmitMs = nowMs;
                    listener.onLinearVertical(dir);
                } else if (absX >= LINEAR_MOTION_THRESHOLD && absX >= absY * 1.25f) {
                    int dir = (mLinearX > 0f) ? 1 : -1;
                    mLinearX = 0.0f;
                    mLinearY = 0.0f;
                    mAngularAccum = 0.0f;
                    mLastLinearEmitMs = nowMs;
                    listener.onLinearHorizontal(dir);
                }
            }
        }

        return true;
    }

    public boolean onDpadKey(int keyCode, long nowMs, Listener listener) {
        if (!isDpadKeyCode(keyCode)) {
            return false;
        }
        if (listener == null) {
            return true;
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
            reset();
            listener.onCenterClick();
            return true;
        }

        if (isMotionSourceActive(nowMs)) {
            return true;
        }

        int quad;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP:
                quad = 0;
                break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                quad = 1;
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                quad = 2;
                break;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                quad = 3;
                break;
            default:
                return false;
        }

        if (mLastDpadMs > 0L && (nowMs - mLastDpadMs) > IDLE_DECAY_MS) {
            resetMotionState();
        }
        if (mLastDpadMs > 0L && (nowMs - mLastDpadMs) > DPAD_CIRCLE_WINDOW_MS) {
            mLastDpadQuad = -1;
            mLastDpadWasRotary = false;
        }

        int qDelta = (mLastDpadQuad >= 0) ? ((quad - mLastDpadQuad + 4) % 4) : 0;
        if (qDelta == 2 && mLastDpadWasRotary) {
            mLastDpadWasRotary = false;
            return true;
        }

        if (qDelta == 1 || qDelta == 3) {
            if ((nowMs - mLastTickMs) < MIN_TICK_INTERVAL_MS) {
                return true;
            }
            mAngularAccum = 0.0f;
            mLastTickMs = nowMs;
            mLastDpadQuad = quad;
            mLastDpadMs = nowMs;
            mLastLinearEmitMs = nowMs;
            mLastDpadWasRotary = true;
            listener.onRotaryTick(qDelta == 1 ? 1 : -1);
            return true;
        }

        if (mLastDpadQuad == quad && (nowMs - mLastLinearEmitMs) < LINEAR_DEBOUNCE_MS) {
            mLastDpadMs = nowMs;
            return true;
        }

        mAngularAccum = 0.0f;
        mLastDpadQuad = quad;
        mLastDpadMs = nowMs;
        mLastLinearEmitMs = nowMs;
        mLastDpadWasRotary = false;

        if (quad == 0) {
            listener.onLinearVertical(-1);
        } else if (quad == 2) {
            listener.onLinearVertical(1);
        } else if (quad == 3) {
            listener.onLinearHorizontal(-1);
        } else {
            listener.onLinearHorizontal(1);
        }
        return true;
    }
}
