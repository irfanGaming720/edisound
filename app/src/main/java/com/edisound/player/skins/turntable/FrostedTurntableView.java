package com.edisound.player.skins.turntable;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.util.AttributeSet;
import android.view.View;

/**
 * 1:1 Native Canvas implementation of Turntable Air's Frosted Acrylic Vinyl Turntable.
 * Matches CD/src/components/player/VinylTurntable.tsx:
 * - Translucent white frosted card with subtle ambient aura
 * - Multi-ring frosted silver/pearl acrylic disc
 * - Smoothly spinning circular album art label with brushed-silver spindle hole
 * - Top-right metallic chrome tonearm with animated drop-in, groove tracking & green LED
 * - Bottom-right "Tap for lyrics" pill badge
 */
public class FrostedTurntableView extends View {

    private Bitmap mArtwork;
    private BitmapShader mArtworkShader;
    private Matrix mShaderMatrix = new Matrix();
    private int mAmbientColor = 0x306366F1;

    private boolean mIsPlaying = false;
    private float mDiscAngle = 0f;
    private float mArmAngle = 0f;       // 0 = rest outside platter, -21..-27 = engaged on groove
    private float mTargetArmAngle = 0f;
    private float mTrackProgress = 0f;  // 0..1

    private Paint mPaintCardBg;
    private Paint mPaintCardBorder;
    private Paint mPaintCardShadow;
    private Paint mPaintAura;
    private Paint mPaintDiscShadow;
    private Paint mPaintDiscBase;
    private Paint mPaintGrooveLight;
    private Paint mPaintGrooveDark;
    private Paint mPaintSheen;
    private Paint mPaintArt;
    private Paint mPaintArtFallback;
    private Paint mPaintArtBorder;
    private Paint mPaintSpindleOuter;
    private Paint mPaintSpindleHole;
    private Paint mPaintArmShadow;
    private Paint mPaintPivotBase;
    private Paint mPaintPivotRing;
    private Paint mPaintArmTube;
    private Paint mPaintArmHighlight;
    private Paint mPaintCartridge;
    private Paint mPaintLedGlow;
    private Paint mPaintStylus;
    private Paint mPaintHintBg;
    private Paint mPaintHintBorder;
    private Paint mPaintHintText;

    private static final float[] GROOVE_RING_FRACS = new float[]{0.98f, 0.90f, 0.82f, 0.72f, 0.62f};
    private static final String HINT_LABEL = "Tap for lyrics";

    private RectF mCardRect = new RectF();
    private RectF mShadowRect = new RectF();
    private RectF mHintRect = new RectF();
    private RectF mCounterRect = new RectF();
    private RectF mJointRect = new RectF();
    private Path mArmPath = new Path();
    private Path mArmHiPath = new Path();
    private Path mCartridgePath = new Path();
    private final Paint.FontMetrics mHintFm = new Paint.FontMetrics();

    private float mHintPillWidth = 0f;
    private float mLastLayoutSize = -1f;
    private float mLastLayoutCx = -1f;
    private float mLastLayoutCy = -1f;
    private float mLastArtShaderRadius = -1f;

    private final Runnable mTickRunnable = new Runnable() {
        @Override
        public void run() {
            boolean needsMore = false;
            if (mIsPlaying) {
                mDiscAngle = (mDiscAngle + 1.35f) % 360f;
                needsMore = true;
            }
            float diff = mTargetArmAngle - mArmAngle;
            if (Math.abs(diff) > 0.15f) {
                mArmAngle += diff * 0.18f;
                needsMore = true;
            } else {
                mArmAngle = mTargetArmAngle;
            }
            invalidate();
            if (needsMore) {
                postDelayed(mTickRunnable, 28);
            }
        }
    };

    public FrostedTurntableView(Context context) {
        this(context, null);
    }

    public FrostedTurntableView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public FrostedTurntableView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        initPaints();
    }

    private void initPaints() {
        float d = getResources().getDisplayMetrics().density;

        mPaintCardShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintCardShadow.setColor(0x0D0F172A);
        mPaintCardShadow.setStyle(Paint.Style.FILL);

        mPaintCardBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintCardBg.setColor(0xF5FFFFFF);
        mPaintCardBg.setStyle(Paint.Style.FILL);

        mPaintCardBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintCardBorder.setColor(0xFFE2E8F0);
        mPaintCardBorder.setStrokeWidth(1f * d);
        mPaintCardBorder.setStyle(Paint.Style.STROKE);

        mPaintAura = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintAura.setStyle(Paint.Style.FILL);

        mPaintDiscShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintDiscShadow.setColor(0x140F172A);
        mPaintDiscShadow.setStyle(Paint.Style.FILL);

        mPaintDiscBase = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintDiscBase.setStyle(Paint.Style.FILL);

        mPaintGrooveLight = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintGrooveLight.setColor(0xB8FFFFFF);
        mPaintGrooveLight.setStrokeWidth(1.0f * d);
        mPaintGrooveLight.setStyle(Paint.Style.STROKE);

        mPaintGrooveDark = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintGrooveDark.setColor(0x5594A3B8);
        mPaintGrooveDark.setStrokeWidth(0.8f * d);
        mPaintGrooveDark.setStyle(Paint.Style.STROKE);

        mPaintSheen = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintSheen.setStyle(Paint.Style.FILL);

        mPaintArt = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

        mPaintArtFallback = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintArtFallback.setColor(0xFF312E81);
        mPaintArtFallback.setStyle(Paint.Style.FILL);

        mPaintArtBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintArtBorder.setColor(0xFFFFFFFF);
        mPaintArtBorder.setStrokeWidth(2.2f * d);
        mPaintArtBorder.setStyle(Paint.Style.STROKE);

        mPaintSpindleOuter = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintSpindleOuter.setColor(0xFFF1F5F9);
        mPaintSpindleOuter.setStyle(Paint.Style.FILL);

        mPaintSpindleHole = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintSpindleHole.setColor(0xFF1E293B);
        mPaintSpindleHole.setStyle(Paint.Style.FILL);

        mPaintArmShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintArmShadow.setColor(0x280F172A);
        mPaintArmShadow.setStrokeCap(Paint.Cap.ROUND);
        mPaintArmShadow.setStyle(Paint.Style.STROKE);

        mPaintPivotBase = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintPivotBase.setStyle(Paint.Style.FILL);

        mPaintPivotRing = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintPivotRing.setColor(0xFF94A3B8);
        mPaintPivotRing.setStrokeWidth(1f * d);
        mPaintPivotRing.setStyle(Paint.Style.STROKE);

        mPaintArmTube = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintArmTube.setColor(0xFFCBD5E1);
        mPaintArmTube.setStrokeCap(Paint.Cap.ROUND);
        mPaintArmTube.setStyle(Paint.Style.STROKE);

        mPaintArmHighlight = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintArmHighlight.setColor(0xE6FFFFFF);
        mPaintArmHighlight.setStrokeCap(Paint.Cap.ROUND);
        mPaintArmHighlight.setStyle(Paint.Style.STROKE);

        mPaintCartridge = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintCartridge.setColor(0xFF64748B);
        mPaintCartridge.setStyle(Paint.Style.FILL);

        mPaintLedGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintLedGlow.setStyle(Paint.Style.FILL);

        mPaintStylus = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintStylus.setColor(0xFF334155);
        mPaintStylus.setStrokeWidth(1.2f * d);
        mPaintStylus.setStrokeCap(Paint.Cap.ROUND);

        mPaintHintBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintHintBg.setColor(0xE0FFFFFF);
        mPaintHintBg.setStyle(Paint.Style.FILL);

        mPaintHintBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintHintBorder.setColor(0x99E2E8F0);
        mPaintHintBorder.setStrokeWidth(0.9f * d);
        mPaintHintBorder.setStyle(Paint.Style.STROKE);

        mPaintHintText = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintHintText.setColor(0xFF64748B);
        mPaintHintText.setTextSize(9f * d);
        mPaintHintText.setTextAlign(Paint.Align.CENTER);
        mPaintHintText.setFakeBoldText(true);
        mPaintHintText.getFontMetrics(mHintFm);
        mHintPillWidth = mPaintHintText.measureText(HINT_LABEL) + 14f * d;
    }

    public void setArtworkBitmap(Bitmap bitmap) {
        if (bitmap != null && bitmap.isRecycled()) {
            bitmap = null;
        }
        if (mArtwork == bitmap && mArtworkShader != null) return;
        mArtwork = bitmap;
        mLastArtShaderRadius = -1f;
        if (bitmap != null && !bitmap.isRecycled()) {
            mArtworkShader = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            try {
                int px = bitmap.getPixel(bitmap.getWidth() / 2, bitmap.getHeight() / 3);
                int r = Color.red(px);
                int g = Color.green(px);
                int b = Color.blue(px);
                mAmbientColor = Color.argb(46, r, g, b);
            } catch (Throwable ignored) {
                mAmbientColor = 0x2E6366F1;
            }
        } else {
            mArtworkShader = null;
            mAmbientColor = 0x266366F1;
        }
        mLastLayoutSize = -1f;
        invalidate();
    }

    public void setPlaying(boolean playing) {
        if (mIsPlaying == playing) return;
        mIsPlaying = playing;
        updateTargetArmAngle();
        removeCallbacks(mTickRunnable);
        post(mTickRunnable);
    }

    public void setTrackProgress(float progress) {
        if (Float.isNaN(progress) || Float.isInfinite(progress)) progress = 0f;
        mTrackProgress = Math.max(0f, Math.min(1f, progress));
        updateTargetArmAngle();
        if (!mIsPlaying) invalidate();
    }

    private void updateTargetArmAngle() {
        // Rest angle (-19 deg) keeps stylus cleanly on outer platter rim.
        // Engaged sweeps from outermost acrylic groove (-5 deg) inward (+9 deg) near label rim.
        mTargetArmAngle = mIsPlaying ? (-5f + mTrackProgress * 14f) : -19f;
    }

    public void releaseResources() {
        removeCallbacks(mTickRunnable);
        mIsPlaying = false;
        mArtwork = null;
        mArtworkShader = null;
        if (mPaintArt != null) {
            mPaintArt.setShader(null);
        }
        mLastLayoutSize = -1f;
        mLastArtShaderRadius = -1f;
    }

    @Override
    protected void onDetachedFromWindow() {
        releaseResources();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int vw = getWidth();
        int vh = getHeight();
        if (vw <= 0 || vh <= 0) return;

        float d = getResources().getDisplayMetrics().density;
        float side = Math.min(vw - 8f * d, vh - 4f * d);
        if (vh > vw * 1.06f) {
            side = Math.min(vw * 0.78f, vh * 0.86f);
        }
        if (side < 40f * d) side = Math.min(vw, vh);

        float cx = vw * 0.5f;
        float cy = vh * 0.5f;
        float half = side * 0.5f;
        float corner = 18f * d;

        mCardRect.set(cx - half, cy - half, cx + half, cy + half);
        mShadowRect.set(mCardRect.left + 1f * d, mCardRect.top + 3f * d, mCardRect.right + 1f * d, mCardRect.bottom + 5f * d);

        // Soft ambient drop shadow
        canvas.drawRoundRect(mShadowRect, corner, corner, mPaintCardShadow);
        canvas.drawRoundRect(mCardRect, corner, corner, mPaintCardBg);
        canvas.drawRoundRect(mCardRect, corner, corner, mPaintCardBorder);

        float discR = half * 0.78f;
        float pivotX = mCardRect.right - side * 0.155f;
        float pivotY = mCardRect.top + side * 0.155f;
        float armLen = side * 0.36f;
        float pivotR = side * 0.068f;

        if (mLastLayoutSize != side || mLastLayoutCx != cx || mLastLayoutCy != cy) {
            mLastLayoutSize = side;
            mLastLayoutCx = cx;
            mLastLayoutCy = cy;
            mPaintAura.setShader(new RadialGradient(cx, cy, discR * 1.15f,
                    new int[]{mAmbientColor, 0x00FFFFFF},
                    new float[]{0.35f, 1f}, Shader.TileMode.CLAMP));

            mPaintDiscBase.setShader(new RadialGradient(cx, cy, discR,
                    new int[]{0xD9FFFFFF, 0xAAE2E8F0, 0x77CBD5E1, 0xB8FFFFFF, 0x99E2E8F0, 0xC8F1F5F9},
                    new float[]{0f, 0.25f, 0.45f, 0.65f, 0.85f, 1f}, Shader.TileMode.CLAMP));

            mPaintSheen.setShader(new SweepGradient(cx, cy,
                    new int[]{0x38FFFFFF, 0x05FFFFFF, 0x2EFFFFFF, 0x05FFFFFF, 0x38FFFFFF},
                    new float[]{0f, 0.25f, 0.5f, 0.75f, 1f}));

            mPaintPivotBase.setShader(new RadialGradient(pivotX - pivotR * 0.25f, pivotY - pivotR * 0.25f, pivotR * 1.3f,
                    new int[]{0xFFFFFFFF, 0xFFE2E8F0, 0xFF94A3B8}, null, Shader.TileMode.CLAMP));
        }

        // Ambient blurred cover aura inside card
        canvas.drawCircle(cx, cy, discR * 1.1f, mPaintAura);

        // Frosted Acrylic Disc shadow & base
        canvas.drawCircle(cx, cy + 3f * d, discR + 1.5f * d, mPaintDiscShadow);
        canvas.drawCircle(cx, cy, discR, mPaintDiscBase);
        canvas.drawCircle(cx, cy, discR, mPaintSheen);

        // Concentric frosted acrylic groove rings
        for (int i = 0; i < GROOVE_RING_FRACS.length; i++) {
            canvas.drawCircle(cx, cy, discR * GROOVE_RING_FRACS[i], (i % 2 == 0) ? mPaintGrooveLight : mPaintGrooveDark);
        }

        // Spinning Center Album Art Label (~50% of platter)
        float artR = discR * 0.51f;
        canvas.save();
        canvas.rotate(mDiscAngle, cx, cy);
        if (mArtwork != null && !mArtwork.isRecycled() && mArtworkShader != null) {
            if (mLastArtShaderRadius != artR) {
                mLastArtShaderRadius = artR;
                float bw = Math.max(1f, mArtwork.getWidth());
                float bh = Math.max(1f, mArtwork.getHeight());
                float scale = Math.max((artR * 2f) / bw, (artR * 2f) / bh);
                mShaderMatrix.reset();
                mShaderMatrix.setScale(scale, scale);
                mShaderMatrix.postTranslate(cx - (bw * scale) * 0.5f, cy - (bh * scale) * 0.5f);
                mArtworkShader.setLocalMatrix(mShaderMatrix);
                mPaintArt.setShader(mArtworkShader);
            }
            canvas.drawCircle(cx, cy, artR, mPaintArt);
        } else {
            canvas.drawCircle(cx, cy, artR, mPaintArtFallback);
        }
        canvas.restore();

        // Crisp white disc label border + brushed-silver center spindle ring
        canvas.drawCircle(cx, cy, artR, mPaintArtBorder);
        float spindleOuterR = Math.max(7f * d, discR * 0.125f);
        float spindleHoleR = Math.max(3f * d, spindleOuterR * 0.42f);
        canvas.drawCircle(cx, cy, spindleOuterR, mPaintSpindleOuter);
        canvas.drawCircle(cx, cy, spindleOuterR, mPaintPivotRing);
        canvas.drawCircle(cx, cy, spindleHoleR, mPaintSpindleHole);

        // Top-right Chrome Tonearm Assembly (pivot metrics computed above)

        // Counterweight + Curved Chrome Tube rotated by mArmAngle around pivot
        canvas.save();
        canvas.rotate(mArmAngle, pivotX, pivotY);

        mArmPath.reset();
        mArmPath.moveTo(pivotX, pivotY);
        mArmPath.quadTo(pivotX - armLen * 0.04f, pivotY + armLen * 0.52f, pivotX - armLen * 0.24f, pivotY + armLen);

        mPaintArmShadow.setStrokeWidth(4.5f * d);
        canvas.save();
        canvas.translate(2f * d, 3f * d);
        canvas.drawPath(mArmPath, mPaintArmShadow);
        canvas.restore();

        // Counterweight block behind pivot
        mCounterRect.set(pivotX - 4f * d, pivotY - pivotR * 1.45f, pivotX + 4f * d, pivotY - pivotR * 0.65f);
        canvas.drawRoundRect(mCounterRect, 2f * d, 2f * d, mPaintCartridge);

        // Arm Tube + Highlight
        mPaintArmTube.setStrokeWidth(3.4f * d);
        canvas.drawPath(mArmPath, mPaintArmTube);
        mPaintArmHighlight.setStrokeWidth(1.1f * d);
        canvas.drawPath(mArmPath, mPaintArmHighlight);

        // Headshell / Cartridge at end of curved tube
        float tipX = pivotX - armLen * 0.24f;
        float tipY = pivotY + armLen;
        canvas.save();
        canvas.translate(tipX, tipY);
        canvas.rotate(12f);

        mJointRect.set(-3f * d, -3f * d, 3f * d, 2f * d);
        canvas.drawRoundRect(mJointRect, 1f * d, 1f * d, mPaintStylus);

        mCartridgePath.reset();
        mCartridgePath.moveTo(-5.5f * d, 1f * d);
        mCartridgePath.lineTo(5.5f * d, 1f * d);
        mCartridgePath.lineTo(4.2f * d, 17f * d);
        mCartridgePath.lineTo(-4.2f * d, 17f * d);
        mCartridgePath.close();
        canvas.drawPath(mCartridgePath, mPaintCartridge);

        // Emerald status LED on cartridge
        mPaintLedGlow.setColor(mIsPlaying ? 0xFF10B981 : 0xFF94A3B8);
        canvas.drawCircle(0f, 7.5f * d, 1.8f * d, mPaintLedGlow);
        // Stylus needle
        canvas.drawLine(0f, 17f * d, 0f, 20.5f * d, mPaintStylus);
        canvas.restore();
        canvas.restore();

        // Brushed-silver Pivot Base rendered above counterweight root
        canvas.drawCircle(pivotX, pivotY, pivotR, mPaintPivotBase);
        canvas.drawCircle(pivotX, pivotY, pivotR, mPaintPivotRing);
        canvas.drawCircle(pivotX, pivotY, pivotR * 0.45f, mPaintCartridge);
        canvas.drawCircle(pivotX, pivotY, pivotR * 0.18f, mPaintSpindleHole);

        // Bottom-Right "Tap for lyrics" Pill Tag inside turntable card
        float pillW = mHintPillWidth > 0f ? mHintPillWidth : 72f * d;
        float pillH = 16f * d;
        mHintRect.set(
                mCardRect.right - pillW - 8f * d,
                mCardRect.bottom - pillH - 8f * d,
                mCardRect.right - 8f * d,
                mCardRect.bottom - 8f * d);
        canvas.drawRoundRect(mHintRect, pillH * 0.5f, pillH * 0.5f, mPaintHintBg);
        canvas.drawRoundRect(mHintRect, pillH * 0.5f, pillH * 0.5f, mPaintHintBorder);
        float textY = mHintRect.centerY() - (mHintFm.ascent + mHintFm.descent) * 0.5f;
        canvas.drawText(HINT_LABEL, mHintRect.centerX(), textY, mPaintHintText);
    }
}
