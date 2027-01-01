package com.edisound.player.ui.widget;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;

/**
 * Lightweight peeking Hero Carousel for first-run skin selection (API 18 / Java 7).
 * Zero bitmap allocations, zero allocations inside onDraw(), smooth 60fps mini-previews:
 *  0: EdiSound Default - 5 oscillating EQ bars + mini track title
 *  1: Turntable Air    - spinning vinyl platter + swinging tonearm
 *  2: Zune 3D          - 3 tilted album cards fanning open when focused
 */
public class SkinCarouselOnboardingView extends View {

    public interface OnSelectionListener {
        void onSelectionChanged(int index, int accentColor, String title, String tagline);
        void onCardConfirmed(int index);
    }

    public static final int COUNT = 3;

    public static final String[] TITLES = {
        "EdiSound Default",
        "Turntable Air",
        "Zune 3D"
    };

    public static final String[] TAGLINES = {
        "Fast & lightweight",
        "Vinyl + live market",
        "3D cover flow"
    };

    public static final int[] ACCENTS = {
        0xFF22C55E,
        0xFF38BDF8,
        0xFFFF1464
    };

    public static final int[] BG_TINTS = {
        0xFF0C1410,
        0xFF0C1219,
        0xFF170D13
    };

    private static final float[] EQ_PHASES = {0.0f, 1.3f, 2.5f, 0.7f, 1.9f};
    private static final float[] EQ_SPEEDS = {2.8f, 3.6f, 2.3f, 4.1f, 3.1f};

    private final ArgbEvaluator mArgbEvaluator = new ArgbEvaluator();
    private final OvershootInterpolator mSnapInterpolator = new OvershootInterpolator(1.08f);
    private final Handler mUiHandler = new Handler(Looper.getMainLooper());

    private int mSelectedIndex = 0;
    private float mScrollPos = 0f; // Continuous index position [0..2]
    private float mAnimPhase = 0f;
    private float mVinylAngle = 0f;
    private float mTonearmEngage = 0f; // 0 = parked, 1 = engaged on groove
    private float mZuneFan = 0f;       // 0 = stacked, 1 = fanned out
    private int mCurrentBgColor = BG_TINTS[0];
    private int mBgStartColor = BG_TINTS[0];
    private int mBgTargetColor = BG_TINTS[0];

    private ValueAnimator mSnapAnimator;
    private OnSelectionListener mListener;

    private float mDensity = 1f;
    private boolean mAttached = false;
    private boolean mDragging = false;
    private float mDownX = 0f;
    private float mDownY = 0f;
    private float mDragStartScroll = 0f;
    private boolean mMovedBeyondTap = false;

    // Pre-allocated Paints and Geometry (zero allocations in onDraw)
    private Paint mPaintCardFill;
    private Paint mPaintCardStroke;
    private Paint mPaintPreviewBg;
    private Paint mPaintTitle;
    private Paint mPaintTagline;
    private Paint mPaintMiniText;
    private Paint mPaintMiniSub;
    private Paint mPaintEqBar;
    private Paint mPaintProgressBg;
    private Paint mPaintProgressFg;
    private Paint mPaintVinyl;
    private Paint mPaintGroove;
    private Paint mPaintLabel;
    private Paint mPaintSpindle;
    private Paint mPaintArm;
    private Paint mPaintArmPivot;
    private Paint mPaintSheen;
    private Paint mPaintZuneCard;
    private Paint mPaintZuneBorder;
    private Paint mPaintDotActive;
    private Paint mPaintDotInactive;

    private final RectF mCardRect = new RectF();
    private final RectF mPreviewRect = new RectF();
    private final RectF mTempRect = new RectF();
    private final Paint.FontMetrics mFm = new Paint.FontMetrics();

    private final Runnable mTickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!mAttached) return;
            mAnimPhase += 0.055f;
            if (mAnimPhase > 1000f) mAnimPhase = 0f;

            // Vinyl spins smoothly when Turntable Air (1) is active or peeking nearby
            float taFocus = focusWeight(1);
            mVinylAngle = (mVinylAngle + 0.55f + taFocus * 1.45f) % 360f;
            mTonearmEngage += (taFocus - mTonearmEngage) * 0.14f;

            // Zune 3D fan opens when index 2 is focused
            float zuneFocus = focusWeight(2);
            mZuneFan += (zuneFocus - mZuneFan) * 0.14f;

            invalidate();
            mUiHandler.postDelayed(this, 24L);
        }
    };

    public SkinCarouselOnboardingView(Context context) {
        this(context, null);
    }

    public SkinCarouselOnboardingView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SkinCarouselOnboardingView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        mDensity = getResources().getDisplayMetrics().density;
        float d = mDensity;

        mPaintCardFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintCardFill.setStyle(Paint.Style.FILL);

        mPaintCardStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintCardStroke.setStyle(Paint.Style.STROKE);
        mPaintCardStroke.setStrokeWidth(1.5f * d);

        mPaintPreviewBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintPreviewBg.setStyle(Paint.Style.FILL);

        mPaintTitle = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintTitle.setColor(0xFFF4F4F1);
        mPaintTitle.setTextAlign(Paint.Align.CENTER);
        mPaintTitle.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        mPaintTitle.setTextSize(16f * d);

        mPaintTagline = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintTagline.setColor(0xFF9CA3AF);
        mPaintTagline.setTextAlign(Paint.Align.CENTER);
        mPaintTagline.setTextSize(11.5f * d);

        mPaintMiniText = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintMiniText.setColor(0xFFE5E7EB);
        mPaintMiniText.setTextAlign(Paint.Align.CENTER);
        mPaintMiniText.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        mPaintMiniText.setTextSize(10.5f * d);

        mPaintMiniSub = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintMiniSub.setColor(0xFF8A8A8E);
        mPaintMiniSub.setTextAlign(Paint.Align.CENTER);
        mPaintMiniSub.setTextSize(8.5f * d);

        mPaintEqBar = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintEqBar.setStyle(Paint.Style.FILL);

        mPaintProgressBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintProgressBg.setColor(0x33FFFFFF);
        mPaintProgressBg.setStyle(Paint.Style.FILL);

        mPaintProgressFg = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintProgressFg.setStyle(Paint.Style.FILL);

        mPaintVinyl = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintVinyl.setColor(0xFF1E232A);
        mPaintVinyl.setStyle(Paint.Style.FILL);

        mPaintGroove = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintGroove.setColor(0x44FFFFFF);
        mPaintGroove.setStyle(Paint.Style.STROKE);
        mPaintGroove.setStrokeWidth(0.9f * d);

        mPaintLabel = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintLabel.setColor(0xFF38BDF8);
        mPaintLabel.setStyle(Paint.Style.FILL);

        mPaintSpindle = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintSpindle.setColor(0xFF0C1219);
        mPaintSpindle.setStyle(Paint.Style.FILL);

        mPaintArm = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintArm.setColor(0xFFE2E8F0);
        mPaintArm.setStyle(Paint.Style.STROKE);
        mPaintArm.setStrokeWidth(2.6f * d);
        mPaintArm.setStrokeCap(Paint.Cap.ROUND);

        mPaintArmPivot = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintArmPivot.setColor(0xFF94A3B8);
        mPaintArmPivot.setStyle(Paint.Style.FILL);

        mPaintSheen = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintSheen.setColor(0x28FFFFFF);
        mPaintSheen.setStyle(Paint.Style.STROKE);
        mPaintSheen.setStrokeWidth(6f * d);
        mPaintSheen.setStrokeCap(Paint.Cap.ROUND);

        mPaintZuneCard = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintZuneCard.setStyle(Paint.Style.FILL);

        mPaintZuneBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintZuneBorder.setColor(0x66FFFFFF);
        mPaintZuneBorder.setStyle(Paint.Style.STROKE);
        mPaintZuneBorder.setStrokeWidth(1.0f * d);

        mPaintDotActive = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintDotActive.setStyle(Paint.Style.FILL);

        mPaintDotInactive = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintDotInactive.setColor(0x44FFFFFF);
        mPaintDotInactive.setStyle(Paint.Style.FILL);

        setClickable(true);
        setFocusable(true);
    }

    public void setOnSelectionListener(OnSelectionListener listener) {
        mListener = listener;
        notifySelectionChanged();
    }

    public int getSelectedIndex() {
        return mSelectedIndex;
    }

    public void selectIndex(int index, boolean animate) {
        final int clamped = Math.max(0, Math.min(COUNT - 1, index));
        boolean changed = (clamped != mSelectedIndex);
        mSelectedIndex = clamped;

        if (mSnapAnimator != null) {
            mSnapAnimator.cancel();
            mSnapAnimator = null;
        }

        if (!animate) {
            mScrollPos = clamped;
            mCurrentBgColor = BG_TINTS[clamped];
            mBgStartColor = mCurrentBgColor;
            mBgTargetColor = mCurrentBgColor;
            invalidate();
        } else {
            final float startPos = mScrollPos;
            final float endPos = clamped;
            mBgStartColor = mCurrentBgColor;
            mBgTargetColor = BG_TINTS[clamped];

            mSnapAnimator = ValueAnimator.ofFloat(0f, 1f);
            mSnapAnimator.setDuration(290L);
            mSnapAnimator.setInterpolator(mSnapInterpolator);
            mSnapAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator animation) {
                    float f = ((Float) animation.getAnimatedValue()).floatValue();
                    mScrollPos = startPos + (endPos - startPos) * f;
                    float bgFrac = Math.max(0f, Math.min(1f, f));
                    mCurrentBgColor = ((Integer) mArgbEvaluator.evaluate(
                            bgFrac, mBgStartColor, mBgTargetColor)).intValue();
                    invalidate();
                }
            });
            mSnapAnimator.start();
        }

        if (changed) {
            notifySelectionChanged();
        }
    }

    private void notifySelectionChanged() {
        if (mListener != null) {
            mListener.onSelectionChanged(
                    mSelectedIndex,
                    ACCENTS[mSelectedIndex],
                    TITLES[mSelectedIndex],
                    TAGLINES[mSelectedIndex]);
        }
    }

    private float focusWeight(int cardIdx) {
        float dist = Math.abs(mScrollPos - cardIdx);
        return Math.max(0f, 1f - dist);
    }

    public int getCurrentBgColor() {
        return mCurrentBgColor;
    }

    public void releaseResources() {
        mAttached = false;
        mUiHandler.removeCallbacksAndMessages(null);
        if (mSnapAnimator != null) {
            mSnapAnimator.cancel();
            mSnapAnimator = null;
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        mAttached = true;
        mUiHandler.removeCallbacks(mTickRunnable);
        mUiHandler.post(mTickRunnable);
    }

    @Override
    protected void onDetachedFromWindow() {
        releaseResources();
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        float x = event.getX();
        float y = event.getY();
        int w = getWidth();
        float cardStep = Math.max(120f, w * 0.62f);

        if (action == MotionEvent.ACTION_DOWN) {
            if (mSnapAnimator != null) {
                mSnapAnimator.cancel();
                mSnapAnimator = null;
            }
            mDragging = true;
            mMovedBeyondTap = false;
            mDownX = x;
            mDownY = y;
            mDragStartScroll = mScrollPos;
            return true;
        }

        if (action == MotionEvent.ACTION_MOVE && mDragging) {
            float dx = x - mDownX;
            if (Math.abs(dx) > 10f * mDensity) {
                mMovedBeyondTap = true;
            }
            float rawPos = mDragStartScroll - (dx / cardStep);
            mScrollPos = Math.max(-0.35f, Math.min(COUNT - 1 + 0.35f, rawPos));

            // Live crossfade background while dragging
            int baseIdx = Math.max(0, Math.min(COUNT - 1, (int) Math.floor(mScrollPos)));
            int nextIdx = Math.min(COUNT - 1, baseIdx + 1);
            float frac = Math.max(0f, Math.min(1f, mScrollPos - baseIdx));
            mCurrentBgColor = ((Integer) mArgbEvaluator.evaluate(
                    frac, BG_TINTS[baseIdx], BG_TINTS[nextIdx])).intValue();
            invalidate();
            return true;
        }

        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (!mDragging) return false;
            mDragging = false;
            float dx = x - mDownX;
            if (mMovedBeyondTap) {
                int target = mSelectedIndex;
                if (dx < -38f * mDensity && mSelectedIndex < COUNT - 1) {
                    target = mSelectedIndex + 1;
                } else if (dx > 38f * mDensity && mSelectedIndex > 0) {
                    target = mSelectedIndex - 1;
                } else {
                    target = Math.max(0, Math.min(COUNT - 1, Math.round(mScrollPos)));
                }
                selectIndex(target, true);
            } else {
                // Tap: left edge -> prev, right edge -> next, center card -> confirm
                if (x < w * 0.22f && mSelectedIndex > 0) {
                    selectIndex(mSelectedIndex - 1, true);
                } else if (x > w * 0.78f && mSelectedIndex < COUNT - 1) {
                    selectIndex(mSelectedIndex + 1, true);
                } else if (mListener != null) {
                    mListener.onCardConfirmed(mSelectedIndex);
                }
            }
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float d = mDensity;
        // Smooth crossfaded tinted dark background
        canvas.drawColor(mCurrentBgColor);

        float activeCardW = w * 0.65f;
        float activeCardH = Math.min(h * 0.80f, activeCardW * 0.92f);
        float centerX = w * 0.5f;
        float centerY = h * 0.46f;
        float spacing = w * 0.63f;

        // Draw non-selected (peeking) cards first, then selected card on top
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < COUNT; i++) {
                boolean isTop = (i == mSelectedIndex);
                if ((pass == 0 && isTop) || (pass == 1 && !isTop)) continue;
                drawCard(canvas, i, centerX, centerY, activeCardW, activeCardH, spacing, d);
            }
        }

        // Minimal dot indicators below carousel
        float dotY = centerY + activeCardH * 0.5f + 18f * d;
        float dotGap = 14f * d;
        float startX = centerX - dotGap;
        for (int i = 0; i < COUNT; i++) {
            float fw = focusWeight(i);
            float cx = startX + i * dotGap;
            if (fw > 0.3f) {
                float r = (3.5f + 1.0f * fw) * d;
                mPaintDotActive.setColor(ACCENTS[i]);
                mPaintDotActive.setAlpha((int) (130 + 125 * fw));
                canvas.drawCircle(cx, dotY, r, mPaintDotActive);
            } else {
                canvas.drawCircle(cx, dotY, 3.0f * d, mPaintDotInactive);
            }
        }
    }

    private void drawCard(Canvas canvas, int idx, float centerX, float centerY,
                          float cardW, float cardH, float spacing, float d) {
        float offset = idx - mScrollPos;
        float absOff = Math.abs(offset);
        float fw = Math.max(0f, 1f - absOff);
        float scale = 0.82f + 0.18f * fw;
        float alpha = 0.40f + 0.60f * fw;
        int alphaInt = Math.max(0, Math.min(255, Math.round(alpha * 255f)));

        float cx = centerX + offset * spacing;
        float cy = centerY;

        canvas.save();
        canvas.translate(cx, cy);
        canvas.scale(scale, scale);

        float halfW = cardW * 0.5f;
        float halfH = cardH * 0.5f;
        mCardRect.set(-halfW, -halfH, halfW, halfH);

        // Card surface
        mPaintCardFill.setColor(0xFF15181C);
        mPaintCardFill.setAlpha(alphaInt);
        canvas.drawRoundRect(mCardRect, 14f * d, 14f * d, mPaintCardFill);

        // Subtle accent border on focused card
        int borderColor = (fw > 0.25f) ? ACCENTS[idx] : 0xFF2D333B;
        mPaintCardStroke.setColor(borderColor);
        mPaintCardStroke.setAlpha(Math.round(alphaInt * (fw > 0.25f ? (0.35f + 0.65f * fw) : 0.7f)));
        mPaintCardStroke.setStrokeWidth((1.0f + 0.8f * fw) * d);
        canvas.drawRoundRect(mCardRect, 14f * d, 14f * d, mPaintCardStroke);

        // Preview stage inside upper 66% of card
        float pad = 12f * d;
        float previewTop = -halfH + pad;
        float previewBottom = halfH - 54f * d;
        mPreviewRect.set(-halfW + pad, previewTop, halfW - pad, previewBottom);

        mPaintPreviewBg.setColor(0xFF0D1014);
        mPaintPreviewBg.setAlpha(alphaInt);
        canvas.drawRoundRect(mPreviewRect, 9f * d, 9f * d, mPaintPreviewBg);

        if (idx == 0) {
            drawEdiSoundPreview(canvas, mPreviewRect, alphaInt, d);
        } else if (idx == 1) {
            drawTurntablePreview(canvas, mPreviewRect, alphaInt, d);
        } else {
            drawZunePreview(canvas, mPreviewRect, alphaInt, d);
        }

        // Strictly 2 lines of text: Skin Name + 1 short English tagline
        float textAreaCenterY = (previewBottom + halfH) * 0.5f;
        mPaintTitle.setAlpha(alphaInt);
        mPaintTitle.getFontMetrics(mFm);
        canvas.drawText(TITLES[idx], 0f, textAreaCenterY - 5f * d, mPaintTitle);

        mPaintTagline.setAlpha(Math.round(alphaInt * 0.85f));
        canvas.drawText(TAGLINES[idx], 0f, textAreaCenterY + 13f * d, mPaintTagline);

        canvas.restore();
    }

    private void drawEdiSoundPreview(Canvas canvas, RectF rect, int alphaInt, float d) {
        float cx = rect.centerX();
        float cy = rect.centerY() - 10f * d;
        float barW = 9f * d;
        float barGap = 8f * d;
        float maxBarH = Math.min(rect.height() * 0.48f, 52f * d);
        float baseBottom = cy + maxBarH * 0.5f;
        float startX = cx - (2f * (barW + barGap)) - barW * 0.5f;

        mPaintEqBar.setColor(ACCENTS[0]);
        mPaintEqBar.setAlpha(alphaInt);

        for (int i = 0; i < 5; i++) {
            float wave = (float) (Math.sin(mAnimPhase * EQ_SPEEDS[i] + EQ_PHASES[i]) * 0.5 + 0.5);
            float bh = maxBarH * (0.24f + 0.72f * wave);
            float left = startX + i * (barW + barGap);
            mTempRect.set(left, baseBottom - bh, left + barW, baseBottom);
            canvas.drawRoundRect(mTempRect, 3f * d, 3f * d, mPaintEqBar);
        }

        // Mini track title + thin progress line
        float textY = baseBottom + 16f * d;
        mPaintMiniText.setAlpha(alphaInt);
        canvas.drawText("Midnight Groove", cx, textY, mPaintMiniText);

        float progW = rect.width() * 0.62f;
        float progY = textY + 9f * d;
        mPaintProgressBg.setAlpha(Math.round(alphaInt * 0.28f));
        mTempRect.set(cx - progW * 0.5f, progY, cx + progW * 0.5f, progY + 2.5f * d);
        canvas.drawRoundRect(mTempRect, 2f * d, 2f * d, mPaintProgressBg);

        float progFrac = 0.25f + 0.45f * ((float) Math.sin(mAnimPhase * 0.55f) * 0.5f + 0.5f);
        mPaintProgressFg.setColor(ACCENTS[0]);
        mPaintProgressFg.setAlpha(alphaInt);
        mTempRect.set(cx - progW * 0.5f, progY, cx - progW * 0.5f + progW * progFrac, progY + 2.5f * d);
        canvas.drawRoundRect(mTempRect, 2f * d, 2f * d, mPaintProgressFg);
    }

    private void drawTurntablePreview(Canvas canvas, RectF rect, int alphaInt, float d) {
        float radius = Math.min(rect.width(), rect.height()) * 0.36f;
        float cx = rect.centerX() - radius * 0.16f;
        float cy = rect.centerY();

        // Spinning vinyl disc
        canvas.save();
        canvas.translate(cx, cy);
        canvas.rotate(mVinylAngle);

        mPaintVinyl.setAlpha(alphaInt);
        canvas.drawCircle(0f, 0f, radius, mPaintVinyl);

        mPaintGroove.setAlpha(Math.round(alphaInt * 0.32f));
        canvas.drawCircle(0f, 0f, radius * 0.86f, mPaintGroove);
        canvas.drawCircle(0f, 0f, radius * 0.70f, mPaintGroove);
        canvas.drawCircle(0f, 0f, radius * 0.54f, mPaintGroove);

        // Subtle rotating sheen arc
        mTempRect.set(-radius * 0.72f, -radius * 0.72f, radius * 0.72f, radius * 0.72f);
        mPaintSheen.setAlpha(Math.round(alphaInt * 0.22f));
        canvas.drawArc(mTempRect, -40f, 52f, false, mPaintSheen);
        canvas.drawArc(mTempRect, 140f, 44f, false, mPaintSheen);

        // Center label + spindle
        mPaintLabel.setColor(ACCENTS[1]);
        mPaintLabel.setAlpha(alphaInt);
        canvas.drawCircle(0f, 0f, radius * 0.34f, mPaintLabel);

        mPaintSpindle.setAlpha(alphaInt);
        canvas.drawCircle(0f, 0f, radius * 0.09f, mPaintSpindle);
        canvas.restore();

        // Tonearm pivot + needle swinging in when card is active
        float pivotX = cx + radius * 1.12f;
        float pivotY = cy - radius * 0.74f;
        float armLen = radius * 1.15f;
        float armAngleDeg = -8f + 30f * mTonearmEngage; // Parked outside -> engaged on disc

        canvas.save();
        canvas.translate(pivotX, pivotY);
        canvas.rotate(armAngleDeg);

        mPaintArm.setAlpha(alphaInt);
        canvas.drawLine(0f, 0f, 0f, armLen, mPaintArm);

        // Headshell tip
        mPaintLabel.setColor(ACCENTS[1]);
        mPaintLabel.setAlpha(alphaInt);
        canvas.drawCircle(0f, armLen, 3.2f * d, mPaintLabel);
        canvas.restore();

        mPaintArmPivot.setAlpha(alphaInt);
        canvas.drawCircle(pivotX, pivotY, 6.5f * d, mPaintArmPivot);
        mPaintSpindle.setAlpha(alphaInt);
        canvas.drawCircle(pivotX, pivotY, 2.5f * d, mPaintSpindle);
    }

    private void drawZunePreview(Canvas canvas, RectF rect, int alphaInt, float d) {
        float cx = rect.centerX();
        float cy = rect.centerY() + 2f * d;
        float boxS = Math.min(rect.width(), rect.height()) * 0.44f;
        float fan = mZuneFan;

        // 3 tilted stacked album squares that fan open when focused
        float leftShift = -boxS * (0.22f + 0.50f * fan);
        float rightShift = boxS * (0.22f + 0.50f * fan);
        float sideRot = 6f + 10f * fan;
        float sideScale = 0.84f + 0.06f * fan;

        // Left album square
        canvas.save();
        canvas.translate(cx + leftShift, cy + 4f * d);
        canvas.rotate(-sideRot);
        canvas.scale(sideScale, sideScale);
        mTempRect.set(-boxS * 0.5f, -boxS * 0.5f, boxS * 0.5f, boxS * 0.5f);
        mPaintZuneCard.setColor(0xFF1F2937);
        mPaintZuneCard.setAlpha(Math.round(alphaInt * 0.88f));
        canvas.drawRoundRect(mTempRect, 4f * d, 4f * d, mPaintZuneCard);
        mPaintZuneBorder.setAlpha(Math.round(alphaInt * 0.45f));
        canvas.drawRoundRect(mTempRect, 4f * d, 4f * d, mPaintZuneBorder);
        canvas.restore();

        // Right album square
        canvas.save();
        canvas.translate(cx + rightShift, cy + 4f * d);
        canvas.rotate(sideRot);
        canvas.scale(sideScale, sideScale);
        mTempRect.set(-boxS * 0.5f, -boxS * 0.5f, boxS * 0.5f, boxS * 0.5f);
        mPaintZuneCard.setColor(0xFF0E7490);
        mPaintZuneCard.setAlpha(Math.round(alphaInt * 0.88f));
        canvas.drawRoundRect(mTempRect, 4f * d, 4f * d, mPaintZuneCard);
        mPaintZuneBorder.setAlpha(Math.round(alphaInt * 0.45f));
        canvas.drawRoundRect(mTempRect, 4f * d, 4f * d, mPaintZuneBorder);
        canvas.restore();

        // Center hero album square
        canvas.save();
        canvas.translate(cx, cy - 3f * d * fan);
        float heroScale = 0.96f + 0.08f * fan;
        canvas.scale(heroScale, heroScale);
        mTempRect.set(-boxS * 0.5f, -boxS * 0.5f, boxS * 0.5f, boxS * 0.5f);
        mPaintZuneCard.setColor(ACCENTS[2]);
        mPaintZuneCard.setAlpha(alphaInt);
        canvas.drawRoundRect(mTempRect, 4f * d, 4f * d, mPaintZuneCard);
        mPaintZuneBorder.setAlpha(Math.round(alphaInt * 0.85f));
        canvas.drawRoundRect(mTempRect, 4f * d, 4f * d, mPaintZuneBorder);

        // Minimal inner geometric mark on center square
        mPaintSpindle.setColor(0x33000000);
        mPaintSpindle.setAlpha(Math.round(alphaInt * 0.35f));
        canvas.drawCircle(0f, 0f, boxS * 0.22f, mPaintSpindle);
        mPaintSpindle.setColor(0xFF0C1219);
        canvas.restore();
    }
}
