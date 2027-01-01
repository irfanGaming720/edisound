package com.edisound.player.skins.turntable;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.audiofx.Visualizer;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import com.edisound.player.App;

/**
 * 60fps Audio-Reactive Spectrum & Oscilloscope Chart ported 1:1 from:
 * Turntable Air (CD) -> MarketVisualizer.tsx + audioEngine.ts:
 * - WAVE: Dual-layer quasi-mirrored oscilloscope with Zero-Crossing Phase Trigger & 300-point high-speed trace
 * - BASS: 40 emerald gradient vertical kick bars (low 0..15% bins)
 * - MAX: 150 thin emerald spectrum bars across full range
 * - FULL: 180 sharp FFT bins with 2-frame history blend & jagged transient peaks
 * - MID: 56 melodic bins with 5-frame smooth quadratic curve
 */
public class MarketOscilloscopeView extends View {

    public static final String MODE_BASS = "BASS";
    public static final String MODE_MID = "MID";
    public static final String MODE_FULL = "FULL";
    public static final String MODE_WAVE = "WAVE";
    public static final String MODE_MAX = "MAX";

    public interface OnLiveMarketListener {
        void onLiveMarketTick(int dominantHz, double livePrice, double deltaPercent);
    }

    public interface AudioSnapshotSource {
        boolean copyAudioSnapshot(float[] outWave128, float[] outBands64, float[] outMetrics4);
    }

    private static final int BUF_LEN = 1024;
    private static final int MAX_CHART_POINTS = 200;
    private static final int HISTORY_DEPTH = 3;
    private static final double SAMPLE_RATE = 48000.0;

    private String mActiveMode = MODE_FULL;
    private volatile boolean mIsPlaying = false;
    private volatile boolean mIsPaused = true;
    private volatile boolean mIsAttached = false;
    private boolean mDrawErrorLogged = false;
    private final Object mVisualizerLock = new Object();
    private final Handler mUiHandler = new Handler(Looper.getMainLooper());
    private double mBasePrice = 5600.0;
    private String mTargetCurrency = "IDR";
    private String mTrackLabel = "";
    private long mPositionMs = 0L;
    private float mTrackSeed = 1.0f;

    private final float[] mFreqBins = new float[BUF_LEN];
    private final float[] mWaveSamples = new float[BUF_LEN];
    private final float[][] mHistoryY = new float[HISTORY_DEPTH][MAX_CHART_POINTS];
    private final float[] mMaxBarLevels = new float[MAX_CHART_POINTS];
    private final float[] mWaveFrozen = new float[BUF_LEN];
    private final float[] mGridRatios = new float[]{0.25f, 0.50f, 0.75f};
    private final float[] mYTickRatios = new float[]{0.08f, 0.28f, 0.50f, 0.72f, 0.92f};
    private int mHistoryCount = 0;
    private boolean mHasValidFrame = false;
    private float mWaveDotY = -1f;
    private final StringBuilder mCrosshairSb = new StringBuilder(48);
    private String mCachedCrosshairLabel = "";
    private int mCachedCrosshairHz = -1;
    private double mCachedCrosshairBasePrice = Double.NaN;
    private String mCachedCrosshairCurrency = null;

    private final float[] mOpusWave = new float[2048];
    private final float[] mOpusBands = new float[512];
    private final float[] mOpusMetrics = new float[4];
    private final float[] mBassFalloff = new float[36];
    private final float[] mMidSmoothed = new float[64];
    private AudioSnapshotSource mSnapshotSource;

    private Visualizer mVisualizer;
    private int mAudioSessionId = 0;
    private volatile boolean mVizEnabledState = false;
    private final java.util.concurrent.ExecutorService mVizControlExecutor =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    private volatile boolean mVizPollQueued = false;
    private byte[] mRawWave;
    private byte[] mRawFft;
    private byte[] mCapturedWave;
    private byte[] mCapturedFft;
    private volatile long mLastCaptureMs = 0L;
    private final Object mCaptureLock = new Object();
    private float mDensity = 1f;

    private int mDominantHz = 0;
    private double mSmoothedHz = 0.0;
    private double mLivePrice = 5600.0;
    private double mDeltaPct = 0.0;
    private double mMaxScaleDelta = 0.08;
    private long mLastHudDispatchMs = 0L;
    private OnLiveMarketListener mLiveListener;

    private boolean mCrosshairActive = false;
    private float mCrosshairX = 0f;
    private float mCrosshairY = 0f;

    private Paint mPaintGrid;
    private Paint mPaintCenterDash;
    private Paint mPaintWave;
    private Paint mPaintWaveGlow;
    private Paint mPaintWaveMirror;
    private Paint mPaintWaveSilence;
    private Paint mPaintWaveIdle;
    private Paint mPaintWaveFill;
    private Paint mPaintBar;
    private Paint mPaintBarCap;
    private Paint mPaintMaxBar;
    private Paint mPaintDot;
    private Paint mPaintDotGlow;
    private Paint mPaintAxisText;
    private Paint mPaintTrackLabel;
    private Paint mPaintPillBg;
    private Paint mPaintPillText;
    private Paint mPaintCrossLine;
    private Paint mPaintTooltipBg;
    private Paint mPaintTooltipText;

    private Path mPathWave = new Path();
    private Path mPathMirror = new Path();
    private Path mPathFill = new Path();
    private RectF mPillRect = new RectF();
    private RectF mTipRect = new RectF();
    private final Paint.FontMetrics mPillFm = new Paint.FontMetrics();
    private final Paint.FontMetrics mTipFm = new Paint.FontMetrics();
    private String mFormattedTrackLabel = "";
    private String mCachedLivePriceTag = "";
    private float mCachedLivePriceTagW = 0f;
    private double mCachedLivePriceVal = Double.NaN;
    private String mCachedLiveCurrency = null;
    private final String[] mCachedYTickLabels = new String[5];
    private double mCachedYTickBasePrice = Double.NaN;
    private double mCachedYTickScale = Double.NaN;
    private String mCachedYTickCurrency = null;
    private int mCachedShaderH = -1;

    private final Runnable mAnimationTick = new Runnable() {
        @Override
        public void run() {
            if (mIsAttached && mIsPlaying && !mIsPaused) {
                try {
                    stepAudioSample();
                    invalidate();
                    mUiHandler.postDelayed(mAnimationTick, 16);
                } catch (Throwable t) {
                    App.recordCaughtCrash(getContext(), "MarketOscilloscopeView.tick", t);
                }
            }
        }
    };

    public MarketOscilloscopeView(Context context) {
        this(context, null);
    }

    public MarketOscilloscopeView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public MarketOscilloscopeView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        initPaints();
    }

    private void initPaints() {
        try {
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        } catch (Throwable ignored) {}
        float d = getResources().getDisplayMetrics().density;
        mDensity = d;

        mPaintGrid = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintGrid.setColor(0xCCE2E8F0);
        mPaintGrid.setStrokeWidth(0.9f * d);
        mPaintGrid.setStyle(Paint.Style.STROKE);

        mPaintCenterDash = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintCenterDash.setColor(0x5994A3B8);
        mPaintCenterDash.setStrokeWidth(1.0f * d);
        mPaintCenterDash.setStyle(Paint.Style.STROKE);
        mPaintCenterDash.setPathEffect(new DashPathEffect(new float[]{4f * d, 4f * d}, 0f));

        mPaintWaveIdle = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintWaveIdle.setColor(0x4D16A34A);
        mPaintWaveIdle.setStrokeWidth(1.5f * d);
        mPaintWaveIdle.setStyle(Paint.Style.STROKE);

        mPaintWaveSilence = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintWaveSilence.setColor(0x6616A34A);
        mPaintWaveSilence.setStrokeWidth(2.0f * d);
        mPaintWaveSilence.setStrokeCap(Paint.Cap.ROUND);
        mPaintWaveSilence.setStrokeJoin(Paint.Join.ROUND);
        mPaintWaveSilence.setStyle(Paint.Style.STROKE);

        mPaintWaveGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintWaveGlow.setColor(0x3816A34A);
        mPaintWaveGlow.setStrokeWidth(5.0f * d);
        mPaintWaveGlow.setStrokeCap(Paint.Cap.ROUND);
        mPaintWaveGlow.setStrokeJoin(Paint.Join.ROUND);
        mPaintWaveGlow.setStyle(Paint.Style.STROKE);

        mPaintWave = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintWave.setColor(0xFF16A34A);
        mPaintWave.setStrokeWidth(1.75f * d);
        mPaintWave.setStrokeCap(Paint.Cap.ROUND);
        mPaintWave.setStrokeJoin(Paint.Join.ROUND);
        mPaintWave.setStyle(Paint.Style.STROKE);

        mPaintWaveMirror = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintWaveMirror.setColor(0x3316A34A); // 20% alpha matching app.js rgba(129,201,149,0.2)
        mPaintWaveMirror.setStrokeWidth(1.0f * d);
        mPaintWaveMirror.setStrokeCap(Paint.Cap.ROUND);
        mPaintWaveMirror.setStrokeJoin(Paint.Join.ROUND);
        mPaintWaveMirror.setStyle(Paint.Style.STROKE);

        mPaintWaveFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintWaveFill.setStyle(Paint.Style.FILL);

        mPaintBar = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintBar.setStyle(Paint.Style.FILL);

        mPaintBarCap = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintBarCap.setColor(0xFF4ADE80);
        mPaintBarCap.setStyle(Paint.Style.FILL);

        mPaintMaxBar = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintMaxBar.setStyle(Paint.Style.FILL);

        mPaintDot = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintDot.setColor(0xFF16A34A);
        mPaintDot.setStyle(Paint.Style.FILL);

        mPaintDotGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintDotGlow.setColor(0x4416A34A);
        mPaintDotGlow.setStyle(Paint.Style.FILL);

        mPaintAxisText = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintAxisText.setColor(0xFF94A3B8);
        mPaintAxisText.setTextSize(7.5f * d);

        mPaintTrackLabel = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintTrackLabel.setColor(0xFF94A3B8);
        mPaintTrackLabel.setTextSize(8.0f * d);
        mPaintTrackLabel.setTextAlign(Paint.Align.RIGHT);

        mPaintPillBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintPillBg.setColor(0xFF16A34A);
        mPaintPillBg.setStyle(Paint.Style.FILL);

        mPaintPillText = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintPillText.setColor(0xFFFFFFFF);
        mPaintPillText.setTextSize(7.5f * d);
        mPaintPillText.setFakeBoldText(true);
        mPaintPillText.getFontMetrics(mPillFm);

        mPaintCrossLine = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintCrossLine.setColor(0x9964748B);
        mPaintCrossLine.setStrokeWidth(1f * d);
        mPaintCrossLine.setPathEffect(new DashPathEffect(new float[]{3f * d, 3f * d}, 0f));

        mPaintTooltipBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintTooltipBg.setColor(0xEB0F172A);
        mPaintTooltipBg.setStyle(Paint.Style.FILL);

        mPaintTooltipText = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintTooltipText.setColor(0xFFFFFFFF);
        mPaintTooltipText.setTextSize(8.5f * d);
        mPaintTooltipText.setFakeBoldText(true);
        mPaintTooltipText.getFontMetrics(mTipFm);
    }

    public void setOnLiveMarketListener(OnLiveMarketListener listener) {
        mLiveListener = listener;
    }

    public void setAudioSnapshotSource(AudioSnapshotSource source) {
        mSnapshotSource = source;
    }

    public void setMode(String mode) {
        if (mode != null && !mode.equals(mActiveMode)) {
            mActiveMode = mode;
            mHistoryCount = 0;
            mWaveDotY = -1f;
            invalidate();
        }
    }

    public String getMode() {
        return mActiveMode;
    }

    public void setPlaybackPositionMs(long posMs) {
        mPositionMs = Math.max(0L, posMs);
    }

    public void setMarketContext(double basePrice, String currencyCode, String trackLabel) {
        if (Double.isNaN(basePrice) || Double.isInfinite(basePrice) || basePrice <= 0) {
            basePrice = 1.0;
        }
        mBasePrice = basePrice;
        double hzDelta = mIsPlaying ? ((mSmoothedHz * 3.0) / 18000.0) : 0.0;
        mDeltaPct = hzDelta * 100.0;
        mLivePrice = basePrice * (1.0 + hzDelta);
        mTargetCurrency = currencyCode != null ? currencyCode : "IDR";
        mTrackLabel = trackLabel != null ? trackLabel : "";
        if (mTrackLabel.isEmpty()) {
            mFormattedTrackLabel = "";
        } else {
            String trimmed = mTrackLabel.length() > 30 ? (mTrackLabel.substring(0, 28) + "...") : mTrackLabel;
            mFormattedTrackLabel = "♪ " + trimmed;
        }
        mTrackSeed = 0.85f + (Math.abs(mTrackLabel.hashCode() % 40) / 100.0f);
        invalidate();
    }

    public double getLivePrice() {
        return mLivePrice > 0 ? mLivePrice : mBasePrice;
    }

    public double getDeltaPct() {
        return mDeltaPct;
    }

    public int getDominantHz() {
        return mDominantHz;
    }

    public void setVisualizerEnabledAsync(final boolean enable) {
        mVizEnabledState = enable;
        try {
            mVizControlExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    synchronized (mVisualizerLock) {
                        if (mVisualizer == null) return;
                        boolean wantEnable = enable && mIsPlaying && !mIsPaused;
                        try {
                            if (mVisualizer.getEnabled() != wantEnable) {
                                mVisualizer.setEnabled(wantEnable);
                            }
                        } catch (Throwable t) {
                            android.util.Log.w("MarketOscilloscopeView", "setEnabled(" + wantEnable + ") failed: " + t.getMessage());
                        }
                    }
                }
            });
        } catch (Throwable ignored) {}
    }

    public void attachAudioSession(final int sessionId) {
        if (sessionId <= 0) {
            setVisualizerEnabledAsync(false);
            return;
        }
        try {
            mVizControlExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    attachAudioSessionOnWorker(sessionId);
                }
            });
        } catch (Throwable ignored) {}
    }

    private void attachAudioSessionOnWorker(int sessionId) {
        synchronized (mVisualizerLock) {
            if (sessionId == mAudioSessionId && mVisualizer != null) {
                boolean wantEnable = mIsPlaying && !mIsPaused;
                try {
                    if (mVisualizer.getEnabled() != wantEnable) {
                        mVisualizer.setEnabled(wantEnable);
                    }
                } catch (Throwable ignored) {}
                return;
            }
            // Strictly release old Visualizer on the SAME worker thread BEFORE creating new one
            if (mVisualizer != null) {
                try { mVisualizer.setEnabled(false); } catch (Throwable ignored) {}
                try { mVisualizer.release(); } catch (Throwable ignored) {}
                mVisualizer = null;
            }
            mAudioSessionId = 0;

            try {
                if (getContext().checkCallingOrSelfPermission(Manifest.permission.RECORD_AUDIO)
                        != PackageManager.PERMISSION_GRANTED) {
                    return;
                }
                Visualizer viz = null;
                try {
                    viz = new Visualizer(sessionId);
                } catch (Throwable firstErr) {
                    android.util.Log.w("MarketOscilloscopeView", "Visualizer(" + sessionId + ") failed: " + firstErr.getMessage() + ", falling back to session 0");
                    try {
                        viz = new Visualizer(0);
                    } catch (Throwable secondErr) {
                        android.util.Log.w("MarketOscilloscopeView", "Visualizer(0) fallback failed: " + secondErr.getMessage());
                        return;
                    }
                }

                int[] range = Visualizer.getCaptureSizeRange();
                int capSize = Math.min(1024, Math.max(range[0], 512));
                if (capSize > range[1]) capSize = range[1];
                viz.setCaptureSize(capSize);
                synchronized (mCaptureLock) {
                    mRawWave = new byte[capSize];
                    mRawFft = new byte[capSize];
                    mCapturedWave = new byte[capSize];
                    mCapturedFft = new byte[capSize];
                    mLastCaptureMs = 0L;
                }
                viz.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
                    @Override
                    public void onWaveFormDataCapture(Visualizer visualizer, byte[] waveform, int samplingRate) {
                        if (waveform == null || mIsPaused || !mIsPlaying) return;
                        synchronized (mCaptureLock) {
                            if (mCapturedWave != null) {
                                int len = Math.min(waveform.length, mCapturedWave.length);
                                System.arraycopy(waveform, 0, mCapturedWave, 0, len);
                                mLastCaptureMs = System.currentTimeMillis();
                            }
                        }
                    }

                    @Override
                    public void onFftDataCapture(Visualizer visualizer, byte[] fft, int samplingRate) {
                        if (fft == null || mIsPaused || !mIsPlaying) return;
                        synchronized (mCaptureLock) {
                            if (mCapturedFft != null) {
                                int len = Math.min(fft.length, mCapturedFft.length);
                                System.arraycopy(fft, 0, mCapturedFft, 0, len);
                                mLastCaptureMs = System.currentTimeMillis();
                            }
                        }
                    }
                }, Math.max(10000, Visualizer.getMaxCaptureRate() / 2), true, true);
                mVisualizer = viz;
                mAudioSessionId = sessionId;
                android.util.Log.i("MarketOscilloscopeView", "Visualizer attached session=" + sessionId + " capSize=" + capSize + " playing=" + mIsPlaying + " paused=" + mIsPaused);
                if (!mIsPaused && mIsPlaying) {
                    try {
                        viz.setEnabled(true);
                    } catch (Throwable enErr) {
                        android.util.Log.w("MarketOscilloscopeView", "initial setEnabled(true) failed: " + enErr.getMessage());
                    }
                }
            } catch (Throwable t) {
                android.util.Log.w("MarketOscilloscopeView", "attachAudioSessionOnWorker error: " + t.getMessage());
                if (mVisualizer != null) {
                    try { mVisualizer.setEnabled(false); } catch (Throwable ignored) {}
                    try { mVisualizer.release(); } catch (Throwable ignored) {}
                    mVisualizer = null;
                }
                mAudioSessionId = 0;
            }
        }
    }

    private void pollVisualizerAsyncIfStale() {
        if (mVizPollQueued || !mIsPlaying || mIsPaused) return;
        mVizPollQueued = true;
        try {
            mVizControlExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                if (!mIsPlaying || mIsPaused) return;
                synchronized (mVisualizerLock) {
                    if (mVisualizer == null || mIsPaused || !mIsPlaying) return;
                    byte[] waveTmp;
                    byte[] fftTmp;
                    synchronized (mCaptureLock) {
                        waveTmp = mCapturedWave;
                        fftTmp = mCapturedFft;
                    }
                    if (waveTmp == null || fftTmp == null) return;
                    if (!mVisualizer.getEnabled()) {
                        mVisualizer.setEnabled(true);
                    }
                    int wRes = mVisualizer.getWaveForm(waveTmp);
                    int fRes = mVisualizer.getFft(fftTmp);
                    if (wRes == Visualizer.SUCCESS && fRes == Visualizer.SUCCESS) {
                        mLastCaptureMs = System.currentTimeMillis();
                    }
                }
                    } catch (Throwable ignored) {
                    } finally {
                        mVizPollQueued = false;
                    }
                }
            });
        } catch (Throwable ignored) {
            mVizPollQueued = false;
        }
    }

    public void freezeBeforePause() {
        mIsPaused = true;
        mIsPlaying = false;
        mUiHandler.removeCallbacksAndMessages(null);
        removeCallbacks(mAnimationTick);
        mCrosshairActive = false;
        synchronized (mCaptureLock) {
            if (mCapturedWave != null) java.util.Arrays.fill(mCapturedWave, (byte) 0);
            if (mCapturedFft != null) java.util.Arrays.fill(mCapturedFft, (byte) 0);
        }
        setVisualizerEnabledAsync(false);
        invalidateUiSafe();
    }

    public void releaseVisualizer() {
        final Visualizer toRelease;
        synchronized (mVisualizerLock) {
            mAudioSessionId = 0;
            toRelease = mVisualizer;
            mVisualizer = null;
        }
        if (toRelease != null) {
            try {
                mVizControlExecutor.execute(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            toRelease.setEnabled(false);
                        } catch (Throwable ignored) {}
                        try {
                            toRelease.release();
                        } catch (Throwable ignored) {}
                    }
                });
            } catch (Throwable ignored) {}
        }
    }

    private void invalidateUiSafe() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            invalidate();
        } else {
            postInvalidate();
        }
    }

    private void ensureTickRunning() {
        if (mIsAttached && mIsPlaying && !mIsPaused) {
            mUiHandler.removeCallbacks(mAnimationTick);
            mUiHandler.post(mAnimationTick);
        }
    }

    public void setPlaying(boolean isPlaying) {
        boolean stateChanged = (mIsPlaying != isPlaying || mIsPaused == isPlaying);
        mIsPlaying = isPlaying;
        mIsPaused = !isPlaying;
        if (stateChanged) {
            mHistoryCount = 0;
            mWaveDotY = -1f;
        }
        mUiHandler.removeCallbacksAndMessages(null);
        removeCallbacks(mAnimationTick);
        if (mIsPlaying && !mIsPaused) {
            setVisualizerEnabledAsync(true);
            stepAudioSample();
            ensureTickRunning();
            invalidateUiSafe();
        } else {
            setVisualizerEnabledAsync(false);
            if (mLivePrice <= 0) {
                mLivePrice = mBasePrice * (1.0 + Math.max(3.25, mDeltaPct) / 100.0);
            }
            invalidateUiSafe();
        }
    }

    private void dispatchIdrVisualizerTicker(int domIdx, float avgSumRatio) {
        double left = mFreqBins[Math.max(1, domIdx - 1)];
        double center = mFreqBins[Math.max(1, Math.min(BUF_LEN - 1, domIdx))];
        double right = mFreqBins[Math.min(BUF_LEN - 1, domIdx + 1)];
        double denom = left - 2.0 * center + right;
        double shift = (Math.abs(denom) > 0.001) ? Math.max(-0.5, Math.min(0.5, 0.5 * (left - right) / denom)) : 0.0;
        double rawHz = ((domIdx + shift) / (double) BUF_LEN) * (SAMPLE_RATE / 2.0);
        if (center < 2.0) rawHz = 0.0;
        // Blend in live RMS/waveform energy so ticker continuously fluctuates even in WAVE mode
        float waveRms = mOpusMetrics[0];
        if (waveRms <= 0.001f) {
            float sumSq = 0f;
            for (int i = 0; i < BUF_LEN; i += 8) {
                float s = (mWaveSamples[i] / 128f) - 1f;
                sumSq += s * s;
            }
            waveRms = (float) Math.sqrt(sumSq / (BUF_LEN / 8f));
        }
        if (Double.isNaN(mBasePrice) || Double.isInfinite(mBasePrice) || mBasePrice <= 0.0) {
            mBasePrice = 1.0;
        }
        double liveHz = rawHz + waveRms * 260.0;
        if (Double.isNaN(liveHz) || Double.isInfinite(liveHz)) liveHz = 0.0;
        if (mSmoothedHz <= 0.0 || Double.isNaN(mSmoothedHz) || Double.isInfinite(mSmoothedHz)) mSmoothedHz = liveHz;
        else mSmoothedHz += (liveHz - mSmoothedHz) * 0.22;

        mDominantHz = (int) Math.round(mSmoothedHz);
        double hzDelta = (mSmoothedHz * 3.0) / 18000.0;
        if (Double.isNaN(hzDelta) || Double.isInfinite(hzDelta)) hzDelta = 0.0;
        double targetPrice = mBasePrice * (1.0 + hzDelta);
        double targetDeltaPct = hzDelta * 100.0;
        // Exponential Moving Average (EMA) keeps price & percentage badge silky instead of jittering
        if (mLivePrice <= 0.0 || Double.isNaN(mLivePrice) || Double.isInfinite(mLivePrice)) {
            mLivePrice = targetPrice;
            mDeltaPct = targetDeltaPct;
        } else {
            mLivePrice += (targetPrice - mLivePrice) * 0.18;
            mDeltaPct += (targetDeltaPct - mDeltaPct) * 0.18;
        }
        mHasValidFrame = true;

        long now = System.currentTimeMillis();
        if (now - mLastHudDispatchMs >= 90L) {
            mLastHudDispatchMs = now;
            float maxV = Math.round(avgSumRatio * 400f);
            if (maxV <= 0f) maxV = 100f;
            double targetScale = Math.max(0.035, Math.min(0.14, (maxV / 400.0) * 0.14));
            // Fast attack / moderate decay on adaptive Y-axis range
            double scaleAlpha = (targetScale > mMaxScaleDelta) ? 0.45 : 0.08;
            mMaxScaleDelta += (targetScale - mMaxScaleDelta) * scaleAlpha;
            if (mLiveListener != null) {
                mLiveListener.onLiveMarketTick(mDominantHz, mLivePrice, mDeltaPct);
            }
        }
    }

    private void stepAudioSample() {
        if (!mIsPlaying || mIsPaused) return;
        // 1. Direct zero-allocation PCM snapshot (OpusAudioTrackEngine)
        if (mSnapshotSource != null && mSnapshotSource.copyAudioSnapshot(mOpusWave, mOpusBands, mOpusMetrics)) {
            int base = mOpusWave.length - BUF_LEN;
            for (int i = 0; i < BUF_LEN; i++) {
                float s = Math.max(-1f, Math.min(1f, mOpusWave[base + i]));
                mWaveSamples[i] = 128f + s * 127f;
            }
            int bandsLen = mOpusBands.length;
            int domIdx = 2;
            float domVal = 0f;
            int avgEnd = (int) (BUF_LEN * 0.55);
            float avgSum = 0f;
            for (int i = 0; i < BUF_LEN; i++) {
                int bIdx = (i * bandsLen) / BUF_LEN;
                float target = Math.max(0f, Math.min(255f, mOpusBands[bIdx] * 255f));
                mFreqBins[i] = target;
                if (i >= 2 && target > domVal) {
                    domVal = target;
                    domIdx = i;
                }
                if (i < avgEnd) {
                    avgSum += target / 255f;
                }
            }
            dispatchIdrVisualizerTicker(domIdx, avgSum / Math.max(1, avgEnd));
            return;
        }

        // 2. Android Visualizer capture (MediaPlayerEngine: MP3/FLAC/M4A/OGG/WAV)
        // Non-blocking on UI thread: reads from mCapturedWave/mCapturedFft filled by OnDataCaptureListener
        // or background poller (never acquires mVisualizerLock on UI thread).
        if (!mIsPlaying || mIsPaused) return;
        byte[] rawWave;
        byte[] rawFft;
        boolean gotBuffer = false;
        long ageMs = System.currentTimeMillis() - mLastCaptureMs;
        if (ageMs > 60L) {
            pollVisualizerAsyncIfStale();
        }
        synchronized (mCaptureLock) {
            rawWave = mRawWave;
            rawFft = mRawFft;
            if (rawWave != null && rawFft != null && mCapturedWave != null && mCapturedFft != null && ageMs < 600L) {
                System.arraycopy(mCapturedWave, 0, rawWave, 0, Math.min(mCapturedWave.length, rawWave.length));
                System.arraycopy(mCapturedFft, 0, rawFft, 0, Math.min(mCapturedFft.length, rawFft.length));
                gotBuffer = true;
            }
        }
        if (gotBuffer && rawWave != null && rawFft != null) {
            try {
                int capLen = rawWave.length;
                int waveEnergy = 0;
                for (int i = 0; i < capLen; i++) {
                    int unsigned = rawWave[i] & 0xFF;
                    waveEnergy += Math.abs(unsigned - 128);
                }
                int fftBinsCount = rawFft.length / 2;
                float fftEnergy = 0f;
                for (int k = 1; k < fftBinsCount; k++) {
                    int re = rawFft[2 * k];
                    int im = rawFft[2 * k + 1];
                    fftEnergy += Math.abs(re) + Math.abs(im);
                }
                if (waveEnergy > 0 || fftEnergy > 0f) {
                    for (int i = 0; i < BUF_LEN; i++) {
                        float pos = (capLen > 1) ? ((i * (capLen - 1)) / (float) (BUF_LEN - 1)) : 0f;
                        int idx0 = (int) pos;
                        int idx1 = Math.min(capLen - 1, idx0 + 1);
                        float frac = pos - idx0;
                        float s0 = (rawWave[idx0] & 0xFF);
                        float s1 = (rawWave[idx1] & 0xFF);
                        mWaveSamples[i] = s0 + (s1 - s0) * frac;
                    }
                    int domIdx = 2;
                    float domVal = 0f;
                    int avgEnd = (int) (BUF_LEN * 0.55);
                    float avgSum = 0f;
                    for (int i = 0; i < BUF_LEN; i++) {
                        // Linearly interpolate FFT magnitude across bins so MID/BASS/FULL/MAX have zero staircases
                        float maxK = Math.max(1, fftBinsCount - 2);
                        float fPos = 1f + (i / (float) Math.max(1, BUF_LEN - 1)) * (maxK - 1f);
                        int k0 = Math.max(1, Math.min(fftBinsCount - 1, (int) fPos));
                        int k1 = Math.min(fftBinsCount - 1, k0 + 1);
                        float frac = fPos - k0;

                        float re0 = rawFft[2 * k0];
                        float im0 = rawFft[2 * k0 + 1];
                        float mag0 = (float) Math.hypot(re0, im0);

                        float re1 = rawFft[2 * k1];
                        float im1 = rawFft[2 * k1 + 1];
                        float mag1 = (float) Math.hypot(re1, im1);

                        float mag = mag0 + (mag1 - mag0) * frac;
                        float db = (mag > 0.01f) ? (float) (20.0 * Math.log10(mag / 128.0)) : -100f;
                        // Calibrated with clean floor (-40 dB .. -2 dB) so treble touches bottom
                        // except on real snare/hi-hat hits, and bass drops dynamically between kicks
                        float normDb = Math.max(0f, Math.min(1f, (db + 40f) / 38f));
                        float target = normDb * 255f;
                        // Asymmetric attack/release gives crisp punchy transients ("hentakan")
                        float alpha = (target > mFreqBins[i]) ? 0.78f : 0.28f;
                        float blended = mFreqBins[i] + (target - mFreqBins[i]) * alpha;
                        mFreqBins[i] = blended;
                        if (i >= 2 && blended > domVal) {
                            domVal = blended;
                            domIdx = i;
                        }
                        if (i < avgEnd) {
                            avgSum += blended / 255f;
                        }
                    }
                    dispatchIdrVisualizerTicker(domIdx, avgSum / Math.max(1, avgEnd));
                    return;
                }
            } catch (Exception ignored) {
            }
        }
        // Fallback when Visualizer returns silence or isn't supported on legacy device/runtime
        stepAudioEngineSimulation();
    }

    /**
     * Gentle decay to calm baseline when neither sidecar PCM nor Android Visualizer
     * has live audio samples (never draws a fake scrolling twin sine wave).
     */
    private void stepAudioEngineSimulation() {
        for (int i = 0; i < BUF_LEN; i++) {
            mWaveSamples[i] = 128f + (mWaveSamples[i] - 128f) * 0.72f;
            mFreqBins[i] *= 0.76f;
        }
        dispatchIdrVisualizerTicker(2, 0.05f);
    }

    public void releaseResources() {
        mIsPaused = true;
        mIsPlaying = false;
        mUiHandler.removeCallbacksAndMessages(null);
        removeCallbacks(mAnimationTick);
        releaseVisualizer();
        synchronized (mCaptureLock) {
            mRawWave = null;
            mRawFft = null;
            mCapturedWave = null;
            mCapturedFft = null;
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        mIsAttached = true;
        ensureTickRunning();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == View.VISIBLE && mIsAttached && mIsPlaying && !mIsPaused) {
            ensureTickRunning();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        mIsAttached = false;
        releaseResources();
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            mCrosshairActive = true;
            mCrosshairX = event.getX();
            mCrosshairY = event.getY();
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            invalidate();
            return true;
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            mCrosshairActive = false;
            invalidate();
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;
        float padBottom = 15f * mDensity;
        float drawH = Math.max(20f, h - padBottom);
        int drawHInt = Math.round(drawH);
        if (mCachedShaderH != drawHInt) {
            mCachedShaderH = drawHInt;
            mPaintWaveFill.setShader(new LinearGradient(0f, 0f, 0f, drawH,
                    0x4022C55E, 0x0522C55E, Shader.TileMode.CLAMP));
            mPaintBar.setShader(new LinearGradient(0f, 0f, 0f, drawH,
                    0xCC16A34A, 0x4016A34A, Shader.TileMode.CLAMP));
            // Match app.js drawMaks() subtle emerald -> teal hue sweep (hue 130..180)
            mPaintMaxBar.setShader(new LinearGradient(0f, 0f, Math.max(20f, w - 44f * mDensity), 0f,
                    0xB34ADE80, 0xB32DD4BF, Shader.TileMode.CLAMP));
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        try {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            float d = mDensity;
            float padRight = 44f * d;
            float padBottom = 15f * d;
            float drawW = Math.max(20f, w - padRight);
            float drawH = Math.max(20f, h - padBottom);

            // 1. Horizontal Grid Lines (matching MarketVisualizer.tsx [0.25, 0.5, 0.75])
            for (int i = 0; i < mGridRatios.length; i++) {
                float y = drawH * mGridRatios[i];
                canvas.drawLine(0f, y, drawW, y, mPaintGrid);
            }

            // 2. X-Axis frequency labels (matching MarketVisualizer.tsx: 0 Hz, 5k, 10k, 20k)
            mPaintAxisText.setTextAlign(Paint.Align.LEFT);
            canvas.drawText("0 Hz", 4f * d, h - 3f * d, mPaintAxisText);
            mPaintAxisText.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("5k", drawW * 0.33f, h - 3f * d, mPaintAxisText);
            canvas.drawText("10k", drawW * 0.66f, h - 3f * d, mPaintAxisText);
            mPaintAxisText.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText("20k", drawW - 2f * d, h - 3f * d, mPaintAxisText);

            // 3. Top-right Track Label inside Chart
            if (!mFormattedTrackLabel.isEmpty()) {
                canvas.drawText(mFormattedTrackLabel, drawW - 4f * d, 10f * d, mPaintTrackLabel);
            }

            // 4. Waveform / Spectrum according to mode (hold last valid silhouette when paused)
            boolean isFrozen = (!mIsPlaying || mIsPaused);
            if (isFrozen && !mHasValidFrame) {
                float idleY = drawH * 0.85f;
                if (isFinite(idleY) && isFinite(drawW)) {
                    canvas.drawLine(5f * d, idleY, drawW, idleY, mPaintWaveIdle);
                    canvas.drawCircle(5f * d, idleY, 3.5f * d, mPaintDot);
                }
            } else if (MODE_WAVE.equals(mActiveMode)) {
                // Exact 1:1 port of drawWave(W, H) from spectrum-idr.vercel.app/app.js:
                // y = ((sample / 128) - 1) * (H * 0.42) + H / 2
                // mirrorY = H - y
                // Zero synthetic sine waves, zero timers, zero Bezier smoothing, zero allocations.
                float midY = drawH * 0.50f;
                // Scaled to match spectrum-idr.vercel.app post-volume height (~57% of raw PCM full-scale)
                float amp = drawH * 0.24f;
                float denomPts = (float) (BUF_LEN - 1);

                if (!isFrozen) {
                    System.arraycopy(mWaveSamples, 0, mWaveFrozen, 0, BUF_LEN);
                }

                mPathWave.reset();
                mPathMirror.reset();

                float s0 = isFinite(mWaveFrozen[0]) ? mWaveFrozen[0] : 128f;
                float yp0 = ((s0 / 128f) - 1f) * amp + midY;
                float ym0 = drawH - yp0;
                mPathWave.moveTo(0f, yp0);
                mPathMirror.moveTo(0f, ym0);
                float lastYp = yp0;

                for (int i = 1; i < BUF_LEN; i++) {
                    float s = isFinite(mWaveFrozen[i]) ? mWaveFrozen[i] : 128f;
                    float x = (i / denomPts) * drawW;
                    float yp = ((s / 128f) - 1f) * amp + midY;
                    float ym = drawH - yp;
                    mPathWave.lineTo(x, yp);
                    mPathMirror.lineTo(x, ym);
                    lastYp = yp;
                }

                if (!mPathMirror.isEmpty()) {
                    canvas.drawPath(mPathMirror, mPaintWaveMirror);
                }
                if (!mPathWave.isEmpty()) {
                    mPaintWave.setStrokeWidth(1.6f * d);
                    canvas.drawPath(mPathWave, mPaintWave);
                }

                // Live endpoint dot & price pill
                if (!isFinite(lastYp)) lastYp = midY;
                mWaveDotY = lastYp;
                canvas.drawCircle(drawW, mWaveDotY, 3.8f * d, mPaintDot);
                ensureLivePriceTagCached(d);
                float tagW = mCachedLivePriceTagW;
                float tagH = 14f * d;
                float px = Math.min(w - tagW - 2f * d, drawW + 4f * d);
                float py = Math.max(2f * d, Math.min(drawH - tagH, mWaveDotY - tagH * 0.5f));
                mPillRect.set(px, py, px + tagW, py + tagH);
                canvas.drawRoundRect(mPillRect, 3f * d, 3f * d, mPaintPillBg);
                canvas.drawText(mCachedLivePriceTag, mPillRect.left + 4f * d,
                        mPillRect.centerY() - (mPillFm.ascent + mPillFm.descent) * 0.5f, mPaintPillText);
            } else if (MODE_BASS.equals(mActiveMode)) {
                // Exact drawBass(W, H) from spectrum-idr.vercel.app/app.js: 40 bars across 0..15% bins
                int bands = 40;
                float bw = drawW / bands;
                for (int i = 0; i < bands; i++) {
                    int idx = (int) Math.floor((i / (float) bands) * (BUF_LEN * 0.15f));
                    float v = mFreqBins[Math.min(BUF_LEN - 1, idx)] / 255f;
                    float bh = v * drawH * 0.90f;
                    if (bh < 1f) continue;
                    float xLeft = i * bw + 1f;
                    float xRight = Math.max(xLeft + 1f, (i + 1) * bw - 1f);
                    canvas.drawRect(xLeft, drawH - bh, xRight, drawH, mPaintBar);
                }
            } else if (MODE_MAX.equals(mActiveMode)) {
                // Slimmer bars with crisp uniform gaps & smooth attack/decay (holds silhouette on pause)
                int bands = 120;
                float bw = drawW / bands;
                float barW = Math.max(1.0f, bw * 0.56f);
                float gapOffset = (bw - barW) * 0.5f;
                for (int i = 0; i < bands; i++) {
                    if (!isFrozen) {
                        int srcIdx = Math.min(BUF_LEN - 1, (i * 200) / bands);
                        float target = mFreqBins[srcIdx] / 255f;
                        if (!isFinite(target)) target = 0f;
                        float cur = mMaxBarLevels[i];
                        float rate = (target > cur) ? 0.55f : 0.16f;
                        mMaxBarLevels[i] = cur + (target - cur) * rate;
                    }
                    float v = mMaxBarLevels[i];
                    float bh = v * drawH * 0.90f;
                    if (bh < 0.8f) continue;
                    float xLeft = i * bw + gapOffset;
                    canvas.drawRect(xLeft, drawH - bh, xLeft + barW, drawH, mPaintMaxBar);
                }
            } else {
                // Smooth area/line spline spectrum (FULL / MID); holds last valid frame on pause
                boolean isMid = MODE_MID.equals(mActiveMode);
                int bins = isMid ? (int) (BUF_LEN * 0.08f) : (int) (BUF_LEN * 0.55f);
                int points = Math.min(MAX_CHART_POINTS, bins);
                if (!isFrozen || mHistoryCount == 0) {
                    int histRow = mHistoryCount % HISTORY_DEPTH;
                    mHistoryCount++;
                    for (int i = 0; i < points; i++) {
                        int srcIdx = (int) ((i / (float) Math.max(1, points - 1)) * (bins - 1));
                        float rawBin = mFreqBins[Math.min(BUF_LEN - 1, srcIdx)];
                        float v = isFinite(rawBin) ? (rawBin / 255f) : 0f;
                        // Anchor quiet treble right at baseline (0) so right side touches bottom until hits spike up
                        float y = drawH - v * drawH * 0.90f;
                        mHistoryY[histRow][i] = isFinite(y) ? y : drawH;
                    }
                }
                int activeHist = Math.min(HISTORY_DEPTH, mHistoryCount);

                mPathWave.reset();
                mPathFill.reset();
                mPathFill.moveTo(0f, drawH);

                float denomBins = Math.max((float) (points - 1), 0.0001f);
                float prevX = 0f;
                float prevY = drawH * 0.90f;
                float lastX = 0f;
                float lastY = prevY;
                boolean curveStarted = false;
                for (int i = 0; i < points; i++) {
                    float sumY = 0f;
                    for (int hIdx = 0; hIdx < activeHist; hIdx++) {
                        sumY += mHistoryY[hIdx][i];
                    }
                    float y = sumY / Math.max(1, activeHist);
                    float x = (i / denomBins) * drawW;
                    if (!isFinite(x) || !isFinite(y)) continue;
                    if (!curveStarted) {
                        mPathWave.moveTo(x, y);
                        mPathFill.lineTo(x, y);
                        curveStarted = true;
                    } else {
                        float mx = (prevX + x) * 0.5f;
                        float my = (prevY + y) * 0.5f;
                        if (isFinite(mx) && isFinite(my)) {
                            mPathWave.quadTo(prevX, prevY, mx, my);
                            mPathFill.quadTo(prevX, prevY, mx, my);
                        }
                    }
                    prevX = x;
                    prevY = y;
                    lastX = x;
                    lastY = y;
                }
                if (curveStarted && isFinite(lastX) && isFinite(lastY)) {
                    mPathWave.lineTo(lastX, lastY);
                    mPathFill.lineTo(lastX, lastY);
                    mPathFill.lineTo(drawW, drawH);
                    mPathFill.close();

                    mPaintWave.setStrokeWidth(1.8f * d);
                    if (!mPathFill.isEmpty()) {
                        canvas.drawPath(mPathFill, mPaintWaveFill);
                    }
                    if (!mPathWave.isEmpty()) {
                        canvas.drawPath(mPathWave, mPaintWave);
                    }
                    canvas.drawCircle(lastX, lastY, 4.2f * d, mPaintDot);
                }
            }

            // 5. Right-side Y-Axis Price Ticks (skipped if colliding with WAVE live pill)
            ensureYTickLabelsCached();
            mPaintAxisText.setTextAlign(Paint.Align.LEFT);
            for (int i = 0; i < mYTickRatios.length; i++) {
                float y = drawH * mYTickRatios[i];
                canvas.drawLine(drawW, y, drawW + 2.5f * d, y, mPaintGrid);
                if (MODE_WAVE.equals(mActiveMode) && mIsPlaying && mWaveDotY >= 0f && Math.abs(y - mWaveDotY) < 12f * d) {
                    continue;
                }
                String tick = mCachedYTickLabels[i];
                if (tick != null) {
                    canvas.drawText(tick, drawW + 4f * d, y + 2.8f * d, mPaintAxisText);
                }
            }

            // 6. Interactive Touch Crosshair (exact onChartMove from idr visualizer/app.js)
            if (mCrosshairActive) {
                float cx = Math.max(0f, Math.min(drawW, mCrosshairX));
                float ratio = drawW > 0f ? (cx / drawW) : 0f;
                int binIdx = Math.min(BUF_LEN - 1, Math.max(0, Math.round(ratio * (BUF_LEN * 0.55f))));
                float pct = mFreqBins[binIdx] / 255f;
                float cy = Math.max(8f * d, Math.min(drawH - 8f * d, drawH - drawH * 0.08f - pct * drawH * 0.84f));
                canvas.drawLine(cx, 0f, cx, drawH, mPaintCrossLine);
                canvas.drawCircle(cx, cy, 3.8f * d, mPaintDot);

                int hz = (int) Math.round((binIdx / (double) BUF_LEN) * (SAMPLE_RATE / 2.0));
                if (hz != mCachedCrosshairHz
                        || mBasePrice != mCachedCrosshairBasePrice
                        || (mTargetCurrency == null ? mCachedCrosshairCurrency != null : !mTargetCurrency.equals(mCachedCrosshairCurrency))) {
                    mCachedCrosshairHz = hz;
                    mCachedCrosshairBasePrice = mBasePrice;
                    mCachedCrosshairCurrency = mTargetCurrency;
                    String band = (hz < 250) ? "Bass" : (hz < 2000 ? "Mid Range" : (hz < 6000 ? "Upper Mid" : "Treble"));
                    double pointPrice = mBasePrice * (1.0 + (hz * 3.0) / 18000.0);
                    mCrosshairSb.setLength(0);
                    mCrosshairSb.append(band).append(" · ")
                            .append(MarketAssetsData.formatCurrencyValue(pointPrice, mTargetCurrency))
                            .append(' ').append(mTargetCurrency);
                    mCachedCrosshairLabel = mCrosshairSb.toString();
                }
                String line = mCachedCrosshairLabel;
                float tw = mPaintTooltipText.measureText(line) + 12f * d;
                float th = 17f * d;
                float left = (cx > drawW * 0.60f) ? Math.max(4f * d, cx - tw - 8f * d) : Math.min(drawW - tw, cx + 8f * d);
                float top = Math.max(4f * d, cy - th - 6f * d);
                mTipRect.set(left, top, left + tw, top + th);
                canvas.drawRoundRect(mTipRect, 6f * d, 6f * d, mPaintTooltipBg);
                canvas.drawText(line, mTipRect.left + 6f * d,
                        mTipRect.centerY() - (mTipFm.ascent + mTipFm.descent) * 0.5f, mPaintTooltipText);
            }
        } catch (Throwable t) {
            if (!mDrawErrorLogged) {
                mDrawErrorLogged = true;
                App.recordCaughtCrash(getContext(), "MarketOscilloscopeView.onDraw", t);
            }
        }
    }

    private static boolean isFinite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }

    private void ensureLivePriceTagCached(float d) {
        if (mLivePrice != mCachedLivePriceVal
                || (mTargetCurrency == null ? mCachedLiveCurrency != null : !mTargetCurrency.equals(mCachedLiveCurrency))) {
            mCachedLivePriceVal = mLivePrice;
            mCachedLiveCurrency = mTargetCurrency;
            mCachedLivePriceTag = MarketAssetsData.formatCurrencyValue(mLivePrice, mTargetCurrency);
            mCachedLivePriceTagW = mPaintPillText.measureText(mCachedLivePriceTag) + 8f * d;
        }
    }

    private void ensureYTickLabelsCached() {
        if (mBasePrice != mCachedYTickBasePrice
                || mMaxScaleDelta != mCachedYTickScale
                || (mTargetCurrency == null ? mCachedYTickCurrency != null : !mTargetCurrency.equals(mCachedYTickCurrency))) {
            mCachedYTickBasePrice = mBasePrice;
            mCachedYTickScale = mMaxScaleDelta;
            mCachedYTickCurrency = mTargetCurrency;
            for (int i = 0; i < mYTickRatios.length; i++) {
                double mod = mMaxScaleDelta * (1.0 - i * 0.5);
                mCachedYTickLabels[i] = MarketAssetsData.formatCurrencyValue(mBasePrice * (1.0 + mod), mTargetCurrency);
            }
        }
    }
}
