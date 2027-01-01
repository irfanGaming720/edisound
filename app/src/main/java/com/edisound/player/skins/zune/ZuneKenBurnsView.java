package com.edisound.player.skins.zune;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

/**
 * 1:1 native port of KenBurnsMotionPane.tsx + index.css (.kenburns-stage-container / kbPan0..kbPan4).
 *
 * Uses a dedicated Looper.getMainLooper() Handler so animations never stall when the bitmap
 * is bound prior to View attachment or skin visibility toggling on Android 4.3 (API 18).
 * Pure Java 7, zero per-frame allocations inside onDraw().
 */
public class ZuneKenBurnsView extends View {

    private static final float KEN_BURNS_SCALE = 1.32f;
    private static final long HALF_CYCLE_MS = 14000L;
    private static final long FULL_CYCLE_MS = HALF_CYCLE_MS * 2L;
    private static final long INITIAL_PHASE_OFFSET_MS = 3500L;
    private static final long CROSSFADE_MS = 1200L;
    private static final long FRAME_INTERVAL_MS = 33L;

    private static final float[] PAN_START_X = new float[] { -0.085f,  0.070f,  0.000f, -0.060f,  0.060f };
    private static final float[] PAN_END_X   = new float[] {  0.085f, -0.070f,  0.000f,  0.070f, -0.060f };
    private static final float[] PAN_START_Y = new float[] {  0.000f, -0.055f, -0.075f,  0.055f,  0.045f };
    private static final float[] PAN_END_Y   = new float[] {  0.000f,  0.055f,  0.075f, -0.055f, -0.045f };

    private final Handler mUiHandler = new Handler(Looper.getMainLooper());

    private Bitmap mCurrBitmap;
    private Bitmap mPrevBitmap;
    private boolean mOwnsCurr = false;
    private boolean mOwnsPrev = false;
    private int mCurrVariant = 0;
    private int mPrevVariant = 0;
    private long mCurrStartTime = 0L;
    private long mPrevStartTime = 0L;
    private long mFadeStartTime = 0L;

    private final Matrix mDrawMatrix = new Matrix();
    private final Paint mBitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint mVignettePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean mHasVignette = false;
    private boolean mRunning = false;
    private boolean mTickScheduled = false;

    private final Runnable mTickRunnable = new Runnable() {
        @Override
        public void run() {
            mTickScheduled = false;
            if (!mRunning || mCurrBitmap == null || mCurrBitmap.isRecycled()) return;
            invalidate();
            scheduleNextTick();
        }
    };

    public ZuneKenBurnsView(Context context) {
        this(context, null);
    }

    public ZuneKenBurnsView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public ZuneKenBurnsView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setWillNotDraw(false);
    }

    private void scheduleNextTick() {
        if (!mRunning || mTickScheduled) return;
        mTickScheduled = true;
        mUiHandler.postDelayed(mTickRunnable, FRAME_INTERVAL_MS);
    }

    /**
     * Updates the displayed wallpaper bitmap with optional 1200ms cross-fade and Ken Burns pan variant.
     */
    public void setPhotoBitmap(Bitmap bmp, int variantIndex, boolean crossFade, boolean ownsBitmap) {
        if (bmp == mCurrBitmap) {
            resumeMotion();
            return;
        }
        int normalizedVariant = Math.abs(variantIndex) % 5;
        long now = SystemClock.uptimeMillis();
        long panStart = now - INITIAL_PHASE_OFFSET_MS;

        if (crossFade && mCurrBitmap != null && !mCurrBitmap.isRecycled() && bmp != null && !bmp.isRecycled()) {
            recyclePrevIfOwned();
            mPrevBitmap = mCurrBitmap;
            mOwnsPrev = mOwnsCurr;
            mPrevVariant = mCurrVariant;
            mPrevStartTime = mCurrStartTime;

            mCurrBitmap = bmp;
            mOwnsCurr = ownsBitmap;
            mCurrVariant = normalizedVariant;
            mCurrStartTime = panStart;
            mFadeStartTime = now;
        } else {
            recyclePrevIfOwned();
            mPrevBitmap = null;
            mOwnsPrev = false;
            recycleCurrIfOwned();

            mCurrBitmap = bmp;
            mOwnsCurr = ownsBitmap;
            mCurrVariant = normalizedVariant;
            mCurrStartTime = panStart;
            mFadeStartTime = 0L;
        }

        if (mCurrBitmap != null && !mCurrBitmap.isRecycled()) {
            resumeMotion();
        } else {
            pauseMotion();
        }
        invalidate();
    }

    public void resumeMotion() {
        if (mCurrBitmap == null || mCurrBitmap.isRecycled()) return;
        mRunning = true;
        mUiHandler.removeCallbacks(mTickRunnable);
        mTickScheduled = false;
        scheduleNextTick();
    }

    public void pauseMotion() {
        mRunning = false;
        mTickScheduled = false;
        mUiHandler.removeCallbacks(mTickRunnable);
    }

    public void releaseResources() {
        release();
    }

    public void release() {
        pauseMotion();
        recyclePrevIfOwned();
        mPrevBitmap = null;
        mOwnsPrev = false;
        recycleCurrIfOwned();
        mCurrBitmap = null;
        mOwnsCurr = false;
    }

    private void recycleCurrIfOwned() {
        if (mOwnsCurr && mCurrBitmap != null && !mCurrBitmap.isRecycled()) {
            mCurrBitmap.recycle();
        }
        mOwnsCurr = false;
    }

    private void recyclePrevIfOwned() {
        if (mOwnsPrev && mPrevBitmap != null && !mPrevBitmap.isRecycled()) {
            mPrevBitmap.recycle();
        }
        mOwnsPrev = false;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0) {
            float radius = Math.max(w, h) * 0.72f;
            RadialGradient shader = new RadialGradient(
                    w * 0.5f,
                    h * 0.5f,
                    radius,
                    new int[] { 0x00000000, 0x00000000, 0x73000000 },
                    new float[] { 0.0f, 0.40f, 1.0f },
                    Shader.TileMode.CLAMP
            );
            mVignettePaint.setShader(shader);
            mHasVignette = true;
        } else {
            mHasVignette = false;
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (mCurrBitmap != null && !mCurrBitmap.isRecycled() && isShown()) {
            resumeMotion();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        pauseMotion();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE && isShown() && mCurrBitmap != null && !mCurrBitmap.isRecycled()) {
            resumeMotion();
        } else if (visibility != VISIBLE) {
            pauseMotion();
        }
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE && isShown() && mCurrBitmap != null && !mCurrBitmap.isRecycled()) {
            resumeMotion();
        } else if (!isShown()) {
            pauseMotion();
        }
    }

    private void drawPanLayer(Canvas canvas, Bitmap bmp, int variant, long startTime, long now, int alpha, int w, int h) {
        if (bmp == null || bmp.isRecycled() || alpha <= 0) return;
        int bw = bmp.getWidth();
        int bh = bmp.getHeight();
        if (bw <= 0 || bh <= 0) return;

        long elapsed = Math.max(0L, now - startTime);
        long cyclePos = elapsed % FULL_CYCLE_MS;
        float phase = (cyclePos <= HALF_CYCLE_MS)
                ? (cyclePos / (float) HALF_CYCLE_MS)
                : ((FULL_CYCLE_MS - cyclePos) / (float) HALF_CYCLE_MS);
        float t = 0.5f - 0.5f * (float) Math.cos(Math.PI * phase);

        int v = Math.abs(variant) % 5;
        float panPctX = PAN_START_X[v] + (PAN_END_X[v] - PAN_START_X[v]) * t;
        float panPctY = PAN_START_Y[v] + (PAN_END_Y[v] - PAN_START_Y[v]) * t;

        float baseScale = Math.max((float) w / (float) bw, (float) h / (float) bh) * KEN_BURNS_SCALE;
        float tx = (w - bw * baseScale) * 0.5f + panPctX * w;
        float ty = (h - bh * baseScale) * 0.5f + panPctY * h;

        mDrawMatrix.reset();
        mDrawMatrix.postScale(baseScale, baseScale);
        mDrawMatrix.postTranslate(tx, ty);

        mBitmapPaint.setAlpha(alpha);
        canvas.drawBitmap(bmp, mDrawMatrix, mBitmapPaint);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        canvas.drawColor(0xFF000000);
        long now = SystemClock.uptimeMillis();

        int currAlpha = 255;
        boolean fading = (mFadeStartTime > 0L && mPrevBitmap != null && !mPrevBitmap.isRecycled());
        if (fading) {
            long fadeElapsed = Math.max(0L, now - mFadeStartTime);
            if (fadeElapsed >= CROSSFADE_MS) {
                recyclePrevIfOwned();
                mPrevBitmap = null;
                mFadeStartTime = 0L;
                fading = false;
            } else {
                float p = fadeElapsed / (float) CROSSFADE_MS;
                currAlpha = Math.max(0, Math.min(255, Math.round(p * 255f)));
            }
        }

        if (fading) {
            drawPanLayer(canvas, mPrevBitmap, mPrevVariant, mPrevStartTime, now, 255 - currAlpha, w, h);
        }
        if (mCurrBitmap != null && !mCurrBitmap.isRecycled()) {
            drawPanLayer(canvas, mCurrBitmap, mCurrVariant, mCurrStartTime, now, currAlpha, w, h);
            if (mRunning) {
                scheduleNextTick();
            }
        }

        if (mHasVignette) {
            canvas.drawRect(0f, 0f, (float) w, (float) h, mVignettePaint);
        }
    }
}
