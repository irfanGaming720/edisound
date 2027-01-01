package com.edisound.player.skins.zune;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

/**
 * 750ms Sinusoidal Sweep-to-Settle Synced Lyric Wave for Zune 3D Skin.
 * Ported 1:1 from Zune HD Panorama math/lyricWaveEngine.ts.
 */
public class ZuneLyricWaveView extends View {

    private String mCurrentLyric = "";
    private boolean mHasLyric = false;
    private long mLineStartTimeMs = 0L;
    private Paint mPaintActive;
    private Paint mPaintInactive;

    private final Runnable mSweepTick = new Runnable() {
        @Override
        public void run() {
            long elapsed = System.currentTimeMillis() - mLineStartTimeMs;
            if (elapsed < 750) {
                invalidate();
                postDelayed(mSweepTick, 33);
            } else {
                invalidate();
            }
        }
    };

    public ZuneLyricWaveView(Context context) {
        this(context, null);
    }

    public ZuneLyricWaveView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public ZuneLyricWaveView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        mPaintActive = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintActive.setColor(0xFF00F0FF); // Zune Cyan
        mPaintActive.setTextSize(15f * getResources().getDisplayMetrics().density);
        mPaintActive.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        mPaintActive.setTextAlign(Paint.Align.CENTER);

        mPaintInactive = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintInactive.setColor(0xFF888888);
        mPaintInactive.setTextSize(13f * getResources().getDisplayMetrics().density);
        mPaintInactive.setTextAlign(Paint.Align.CENTER);
    }

    public void setTypeface(Typeface tf) {
        if (tf == null) return;
        if (mPaintActive != null) mPaintActive.setTypeface(tf);
        if (mPaintInactive != null) mPaintInactive.setTypeface(tf);
        invalidate();
    }

    public void releaseResources() {
        removeCallbacks(mSweepTick);
    }

    @Override
    protected void onDetachedFromWindow() {
        releaseResources();
        super.onDetachedFromWindow();
    }

    public void setLyricText(String text) {
        if (text == null) text = "";
        if (!mCurrentLyric.equals(text)) {
            mCurrentLyric = text;
            mHasLyric = !text.trim().isEmpty();
            mLineStartTimeMs = System.currentTimeMillis();
            removeCallbacks(mSweepTick);
            post(mSweepTick);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float midX = w / 2f;
        float midY = h / 2f + (mPaintActive.getTextSize() / 3f);

        if (!mHasLyric) {
            canvas.drawText("♪ ♪ ♪", midX, midY, mPaintInactive);
            return;
        }

        long elapsed = System.currentTimeMillis() - mLineStartTimeMs;
        float progress = Math.min(1.0f, elapsed / 750.0f);
        // Sinusoidal settle envelope
        float waveOffset = (float) Math.sin(progress * Math.PI) * (1.0f - progress) * 8f;

        canvas.drawText(mCurrentLyric, midX, midY - waveOffset, mPaintActive);
    }
}
