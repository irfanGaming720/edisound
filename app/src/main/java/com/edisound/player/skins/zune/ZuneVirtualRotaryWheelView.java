package com.edisound.player.skins.zune;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/**
 * Tactile iPod/Zune-style virtual circular rotary wheel for full-touchscreen portrait
 * devices (e.g., BlackBerry Z30 720x1280, aspect > 1.25f).
 * Pure Java 7, API 18 safe, zero allocations inside onDraw().
 */
public class ZuneVirtualRotaryWheelView extends View {

    public interface Listener {
        void onRotaryTick(int direction);
        void onOkClicked();
    }

    private static final double STEP_RAD = 0.52; // ~30 degrees per tick
    private static final double MAX_JUMP_RAD = 1.8;

    private Listener mListener;
    private float mDensity = 1f;

    private boolean mTrackingRing = false;
    private boolean mPressingOk = false;
    private double mLastAngle = 0.0;
    private double mAccumAngle = 0.0;
    private float mVisualRotationDeg = 0f;
    private float mActiveGlowAlpha = 0f;

    private Paint mPaintOuterFill;
    private Paint mPaintOuterRim;
    private Paint mPaintTrackRing;
    private Paint mPaintTick;
    private Paint mPaintActiveArc;
    private Paint mPaintCenterFill;
    private Paint mPaintCenterRim;
    private Paint mPaintOkText;
    private Paint mPaintGlyph;

    private final RectF mArcRect = new RectF();
    private final Paint.FontMetrics mFm = new Paint.FontMetrics();

    public ZuneVirtualRotaryWheelView(Context context) {
        this(context, null);
    }

    public ZuneVirtualRotaryWheelView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public ZuneVirtualRotaryWheelView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        mDensity = context.getResources().getDisplayMetrics().density;
        float d = mDensity;

        mPaintOuterFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintOuterFill.setColor(0xFF141820);
        mPaintOuterFill.setStyle(Paint.Style.FILL);

        mPaintOuterRim = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintOuterRim.setColor(0x4D00F0FF);
        mPaintOuterRim.setStyle(Paint.Style.STROKE);
        mPaintOuterRim.setStrokeWidth(1.4f * d);

        mPaintTrackRing = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintTrackRing.setColor(0xFF1E242E);
        mPaintTrackRing.setStyle(Paint.Style.STROKE);
        mPaintTrackRing.setStrokeWidth(2.0f * d);

        mPaintTick = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintTick.setColor(0x55FFFFFF);
        mPaintTick.setStyle(Paint.Style.STROKE);
        mPaintTick.setStrokeWidth(1.4f * d);
        mPaintTick.setStrokeCap(Paint.Cap.ROUND);

        mPaintActiveArc = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintActiveArc.setColor(0xFF00F0FF);
        mPaintActiveArc.setStyle(Paint.Style.STROKE);
        mPaintActiveArc.setStrokeWidth(3.0f * d);
        mPaintActiveArc.setStrokeCap(Paint.Cap.ROUND);

        mPaintCenterFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintCenterFill.setColor(0xFF0C0F14);
        mPaintCenterFill.setStyle(Paint.Style.FILL);

        mPaintCenterRim = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintCenterRim.setColor(0xAA00F0FF);
        mPaintCenterRim.setStyle(Paint.Style.STROKE);
        mPaintCenterRim.setStrokeWidth(1.6f * d);

        mPaintOkText = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintOkText.setColor(0xFFFFFFFF);
        mPaintOkText.setTextAlign(Paint.Align.CENTER);
        mPaintOkText.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        mPaintOkText.setTextSize(14f * d);
        mPaintOkText.getFontMetrics(mFm);

        mPaintGlyph = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintGlyph.setColor(0xAAFFFFFF);
        mPaintGlyph.setTextAlign(Paint.Align.CENTER);
        mPaintGlyph.setTextSize(10.5f * d);
        mPaintGlyph.setFakeBoldText(true);

        setClickable(true);
    }

    public void setListener(Listener listener) {
        mListener = listener;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float d = mDensity;
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float outerR = Math.min(w, h) * 0.47f;
        float innerR = outerR * 0.40f;
        float midR = (outerR + innerR) * 0.5f;

        // Outer circular wheel body
        canvas.drawCircle(cx, cy, outerR, mPaintOuterFill);
        mPaintOuterRim.setAlpha(mTrackingRing ? 220 : 85);
        canvas.drawCircle(cx, cy, outerR, mPaintOuterRim);

        // Subtle inner groove guide
        canvas.drawCircle(cx, cy, midR, mPaintTrackRing);

        // Rotating radial ticks along the wheel rim (tactile feedback)
        canvas.save();
        canvas.translate(cx, cy);
        canvas.rotate(mVisualRotationDeg);
        int tickCount = 24;
        float tIn = outerR * 0.80f;
        float tOut = outerR * 0.90f;
        for (int i = 0; i < tickCount; i++) {
            double ang = (i * Math.PI * 2.0) / tickCount;
            float cos = (float) Math.cos(ang);
            float sin = (float) Math.sin(ang);
            boolean major = (i % 6 == 0);
            mPaintTick.setColor(major ? 0xAA00F0FF : 0x3AFFFFFF);
            mPaintTick.setStrokeWidth((major ? 2.0f : 1.2f) * d);
            canvas.drawLine(cos * tIn, sin * tIn, cos * tOut, sin * tOut, mPaintTick);
        }
        canvas.restore();

        // Subtle cyan highlight arc following finger while dragging
        if (mTrackingRing && mActiveGlowAlpha > 0.01f) {
            mArcRect.set(cx - midR, cy - midR, cx + midR, cy + midR);
            mPaintActiveArc.setAlpha((int) (200 * mActiveGlowAlpha));
            float startDeg = (float) Math.toDegrees(mLastAngle) - 24f;
            canvas.drawArc(mArcRect, startDeg, 48f, false, mPaintActiveArc);
        }

        // Fixed directional glyphs on cardinal ring points
        float glyphOffset = midR * 0.96f;
        canvas.drawText("▲", cx, cy - glyphOffset + 3.5f * d, mPaintGlyph);
        canvas.drawText("▼", cx, cy + glyphOffset + 4.0f * d, mPaintGlyph);
        canvas.drawText("◀", cx - glyphOffset, cy + 4.0f * d, mPaintGlyph);
        canvas.drawText("▶", cx + glyphOffset, cy + 4.0f * d, mPaintGlyph);

        // Center OK button
        mPaintCenterFill.setColor(mPressingOk ? 0xFF005A66 : 0xFF0C0F14);
        canvas.drawCircle(cx, cy, innerR, mPaintCenterFill);
        mPaintCenterRim.setColor(mPressingOk ? 0xFFFF1464 : 0xAA00F0FF);
        canvas.drawCircle(cx, cy, innerR, mPaintCenterRim);

        float textY = cy - (mFm.ascent + mFm.descent) * 0.5f;
        canvas.drawText("OK", cx, textY, mPaintOkText);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        float cx = getWidth() * 0.5f;
        float cy = getHeight() * 0.5f;
        float dx = event.getX() - cx;
        float dy = event.getY() - cy;
        float dist = (float) Math.hypot(dx, dy);
        float outerR = Math.min(getWidth(), getHeight()) * 0.49f;
        float innerR = outerR * 0.41f;

        if (action == MotionEvent.ACTION_DOWN) {
            if (dist <= innerR) {
                mPressingOk = true;
                mTrackingRing = false;
                invalidate();
                return true;
            } else if (dist <= outerR * 1.15f) {
                mTrackingRing = true;
                mPressingOk = false;
                mLastAngle = Math.atan2(dy, dx);
                mAccumAngle = 0.0;
                mActiveGlowAlpha = 1.0f;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                invalidate();
                return true;
            }
            return false;
        }

        if (action == MotionEvent.ACTION_MOVE) {
            if (mTrackingRing && dist > innerR * 0.65f) {
                double newAngle = Math.atan2(dy, dx);
                double delta = newAngle - mLastAngle;
                // Strict +/-PI wrap-around protection
                if (delta > Math.PI) delta -= 2.0 * Math.PI;
                else if (delta < -Math.PI) delta += 2.0 * Math.PI;

                if (Math.abs(delta) <= MAX_JUMP_RAD) {
                    mAccumAngle += delta;
                    mVisualRotationDeg = (mVisualRotationDeg + (float) Math.toDegrees(delta)) % 360f;
                    while (mAccumAngle >= STEP_RAD) {
                        mAccumAngle -= STEP_RAD;
                        if (mListener != null) mListener.onRotaryTick(1);
                    }
                    while (mAccumAngle <= -STEP_RAD) {
                        mAccumAngle += STEP_RAD;
                        if (mListener != null) mListener.onRotaryTick(-1);
                    }
                }
                mLastAngle = newAngle;
                invalidate();
                return true;
            }
            return mPressingOk || mTrackingRing;
        }

        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            boolean fireOk = (action == MotionEvent.ACTION_UP && mPressingOk && dist <= innerR * 1.25f);
            mPressingOk = false;
            mTrackingRing = false;
            mAccumAngle = 0.0;
            mActiveGlowAlpha = 0f;
            invalidate();
            if (fireOk && mListener != null) {
                mListener.onOkClicked();
            }
            return true;
        }
        return super.onTouchEvent(event);
    }
}
