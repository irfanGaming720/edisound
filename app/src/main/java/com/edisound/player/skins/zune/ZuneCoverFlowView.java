package com.edisound.player.skins.zune;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Camera;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * 1:1 Port of Zune 3D Tilted Album Wall (Cover Flow) for 720x720 square screens.
 * - Strict 1:1 square center-cropped album bitmaps (RGB_565, zero aspect distortion)
 * - Pre-baked flush gradient-faded bottom reflection strip
 * - Painter's order (-5..+5) with 3D Camera Y-rotation matching coverFlowPhysicsMath.ts
 * - Critically-damped spring + flywheel touch fling + QWERTY rotary step kick
 * - Zero per-frame allocations inside onDraw()
 */
public class ZuneCoverFlowView extends View {

    public interface OnCoverClickListener {
        void onCenterCoverClicked();
        void onPrevCoverClicked();
        void onNextCoverClicked();
    }

    public interface OnCoverFlowListener {
        void onCoverFocused(int index);
        void onCoverActivated(int index);
    }

    private static final int REFLECT_WIDTH_PX = 120;
    private static final int REFLECT_HEIGHT_PX = 44;

    private Camera mCamera;
    private Matrix mMatrix;
    private Paint mPaint;
    private Paint mReflectPaint;
    private Paint mBorderPaint;
    private final Rect mSrcRect = new Rect();
    private final RectF mDstRect = new RectF();

    private final List<Bitmap> mAlbumCovers = new ArrayList<Bitmap>();
    private final List<Boolean> mOwnedCoverFlags = new ArrayList<Boolean>();
    private final List<Bitmap> mReflections = new ArrayList<Bitmap>();

    private int mTargetIndex = 0;
    private float mCurrentPos = 0f;
    private float mTargetPos = 0f;
    private float mVelocity = 0f;
    private boolean mIsFlinging = false;
    private long mLastFrameMs = 0L;

    private OnCoverClickListener mListener;
    private OnCoverFlowListener mFlowListener;

    private float mTouchDownX;
    private float mTouchDownY;
    private float mStartDragPos;
    private boolean mIsDragging = false;
    private VelocityTracker mVelocityTracker;

    private final Runnable mPhysicsTick = new Runnable() {
        @Override
        public void run() {
            if (mIsDragging || mAlbumCovers.isEmpty()) return;

            long now = SystemClock.uptimeMillis();
            float dt = (mLastFrameMs > 0L) ? (now - mLastFrameMs) / 1000f : 0.01667f;
            mLastFrameMs = now;
            if (dt < 0.001f) dt = 0.001f;
            if (dt > 0.05f) dt = 0.05f;
            float dtRatio = dt / 0.01667f;
            int maxIdx = mAlbumCovers.size() - 1;
            boolean keepRunning = true;

            if (mIsFlinging) {
                float decay = (float) Math.pow(0.90, dtRatio);
                mVelocity *= decay;
                mCurrentPos += mVelocity * dtRatio;

                if (mCurrentPos < 0f) {
                    mCurrentPos += (0f - mCurrentPos) * Math.min(1f, 16f * dt);
                    mVelocity *= 0.5f;
                } else if (mCurrentPos > maxIdx) {
                    mCurrentPos += (maxIdx - mCurrentPos) * Math.min(1f, 16f * dt);
                    mVelocity *= 0.5f;
                }

                notifyFocusIfCrossed(maxIdx);

                if (Math.abs(mVelocity) < 0.025f) {
                    mIsFlinging = false;
                    mVelocity = 0f;
                    int snap = Math.max(0, Math.min(maxIdx, Math.round(mCurrentPos)));
                    mTargetPos = snap;
                    if (snap != mTargetIndex) {
                        mTargetIndex = snap;
                        if (mFlowListener != null) mFlowListener.onCoverFocused(mTargetIndex);
                    }
                }
            } else {
                float target = Math.max(0f, Math.min(maxIdx, mTargetPos));
                float diff = target - mCurrentPos;
                if (Math.abs(diff) < 0.005f && Math.abs(mVelocity) < 0.005f) {
                    mCurrentPos = target;
                    mVelocity = 0f;
                    keepRunning = false;
                } else {
                    float force = (diff * 0.11f - mVelocity * 0.42f) * dtRatio;
                    mVelocity = (mVelocity + force) * 0.82f;
                    mCurrentPos += mVelocity * dtRatio;
                    notifyFocusIfCrossed(maxIdx);
                }
            }

            invalidate();
            if (keepRunning) {
                postDelayed(mPhysicsTick, 16);
            } else {
                mLastFrameMs = 0L;
            }
        }
    };

    public ZuneCoverFlowView(Context context) {
        this(context, null);
    }

    public ZuneCoverFlowView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public ZuneCoverFlowView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        try {
            mCamera = new Camera();
            mMatrix = new Matrix();
        } catch (Throwable ignored) {}
        mPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        mReflectPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        mBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mBorderPaint.setStyle(Paint.Style.STROKE);
        mBorderPaint.setColor(0x22FFFFFF);
        mBorderPaint.setStrokeWidth(1.5f);
    }

    private void notifyFocusIfCrossed(int maxIdx) {
        int rounded = Math.max(0, Math.min(maxIdx, Math.round(mCurrentPos)));
        if (rounded != mTargetIndex) {
            mTargetIndex = rounded;
            if (mFlowListener != null) {
                mFlowListener.onCoverFocused(mTargetIndex);
            }
        }
    }

    /**
     * Center-crops any source bitmap (e.g. 16:9 YouTube OPUS art) into a crisp
     * strict 1:1 square RGB_565 bitmap so covers are never stretched horizontally.
     */
    public static Bitmap cropCenterSquare(Bitmap src, int sizePx) {
        if (src == null || src.isRecycled() || sizePx <= 0) return null;
        int sw = src.getWidth();
        int sh = src.getHeight();
        if (sw <= 0 || sh <= 0) return null;
        try {
            int side = Math.min(sw, sh);
            int left = (sw - side) / 2;
            int top = (sh - side) / 2;
            Bitmap out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565);
            Canvas c = new Canvas(out);
            Rect sRect = new Rect(left, top, left + side, top + side);
            Rect dRect = new Rect(0, 0, sizePx, sizePx);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            c.drawBitmap(src, sRect, dRect, p);
            return out;
        } catch (Throwable t) {
            return src;
        }
    }

    /**
     * Pre-bakes a vertically flipped, top-to-bottom alpha-faded reflection strip once on load.
     */
    public static Bitmap createReflectionStrip(Bitmap squareCover) {
        if (squareCover == null || squareCover.isRecycled()) return null;
        try {
            Bitmap strip = Bitmap.createBitmap(REFLECT_WIDTH_PX, REFLECT_HEIGHT_PX, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(strip);

            Matrix flip = new Matrix();
            flip.preScale(1f, -1f);
            flip.postTranslate(0f, squareCover.getHeight());
            float sx = (float) REFLECT_WIDTH_PX / (float) squareCover.getWidth();
            float sy = (float) REFLECT_WIDTH_PX / (float) squareCover.getHeight();
            flip.postScale(sx, sy);

            Paint drawPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            c.drawBitmap(squareCover, flip, drawPaint);

            Paint maskPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            maskPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            maskPaint.setShader(new LinearGradient(
                    0f, 0f, 0f, REFLECT_HEIGHT_PX,
                    0x60FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawRect(0f, 0f, REFLECT_WIDTH_PX, REFLECT_HEIGHT_PX, maskPaint);
            return strip;
        } catch (Throwable t) {
            return null;
        }
    }

    public void setCovers(Bitmap prev, Bitmap current, Bitmap next) {
        recycleOwnedBitmaps();
        if (prev != null) addCoverInternal(cropCenterSquare(prev, 220), true);
        if (current != null) addCoverInternal(cropCenterSquare(current, 220), true);
        if (next != null) addCoverInternal(cropCenterSquare(next, 220), true);
        int center = (prev != null && current != null) ? 1 : 0;
        mTargetIndex = center;
        mTargetPos = center;
        mCurrentPos = center;
        mVelocity = 0f;
        mIsFlinging = false;
        invalidate();
    }

    public void setAlbumCovers(List<Bitmap> covers, int initialIndex) {
        setAlbumCovers(covers, initialIndex, false);
    }

    public void setAlbumCovers(List<Bitmap> covers, int initialIndex, boolean ownsCovers) {
        recycleOwnedBitmaps();
        if (covers != null) {
            for (int i = 0; i < covers.size(); i++) {
                Bitmap b = covers.get(i);
                addCoverInternal(b, ownsCovers);
            }
        }
        int maxIdx = Math.max(0, mAlbumCovers.size() - 1);
        mTargetIndex = Math.max(0, Math.min(maxIdx, initialIndex));
        mTargetPos = mTargetIndex;
        mCurrentPos = mTargetIndex;
        mVelocity = 0f;
        mIsFlinging = false;
        invalidate();
    }

    /**
     * Incrementally replaces a cover bitmap and its reflection strip cleanly.
     */
    public void updateCoverAt(int index, Bitmap squareCover, boolean ownsCover) {
        updateCoverWithReflectionAt(index, squareCover, createReflectionStrip(squareCover), ownsCover);
    }

    /**
     * Pre-baked zero-allocation UI swap: takes an off-UI prepared cover + reflection strip.
     */
    public void updateCoverWithReflectionAt(int index, Bitmap squareCover, Bitmap reflectionStrip, boolean ownsCover) {
        if (index < 0 || index >= mAlbumCovers.size() || squareCover == null) return;
        Bitmap oldRef = mReflections.get(index);
        if (oldRef != null && oldRef != reflectionStrip && !oldRef.isRecycled()) {
            oldRef.recycle();
        }
        mAlbumCovers.set(index, squareCover);
        mOwnedCoverFlags.set(index, ownsCover);
        mReflections.set(index, reflectionStrip);
        invalidate();
    }

    /**
     * Installs pre-decoded square covers and pre-baked reflection strips with zero UI-thread bitmap work.
     */
    public void setAlbumCoversPrebaked(List<Bitmap> covers, List<Bitmap> reflections, int initialIndex, boolean ownsCovers) {
        stopPhysics();
        recycleOwnedBitmaps();
        if (covers != null) {
            for (int i = 0; i < covers.size(); i++) {
                Bitmap b = covers.get(i);
                Bitmap ref = (reflections != null && i < reflections.size()) ? reflections.get(i) : null;
                mAlbumCovers.add(b);
                mOwnedCoverFlags.add(ownsCovers);
                mReflections.add(ref);
            }
        }
        snapToIndex(initialIndex);
    }

    /**
     * Instantly snaps the album wall focus without reallocating bitmaps.
     */
    public void snapToIndex(int index) {
        stopPhysics();
        int maxIdx = Math.max(0, mAlbumCovers.size() - 1);
        mTargetIndex = Math.max(0, Math.min(maxIdx, index));
        mTargetPos = mTargetIndex;
        mCurrentPos = mTargetIndex;
        invalidate();
    }

    /**
     * Stops spring/fling physics callbacks when leaving the 3D Album Wall.
     */
    public void stopPhysics() {
        removeCallbacks(mPhysicsTick);
        mIsFlinging = false;
        mVelocity = 0f;
        mLastFrameMs = 0L;
    }

    public Bitmap getCoverAt(int index) {
        if (index >= 0 && index < mAlbumCovers.size()) {
            Bitmap b = mAlbumCovers.get(index);
            if (b != null && !b.isRecycled()) return b;
        }
        return null;
    }

    private void addCoverInternal(Bitmap cover, boolean ownsCover) {
        mAlbumCovers.add(cover);
        mOwnedCoverFlags.add(ownsCover);
        mReflections.add(createReflectionStrip(cover));
    }

    public void recycleOwnedBitmaps() {
        for (int i = 0; i < mReflections.size(); i++) {
            Bitmap r = mReflections.get(i);
            if (r != null && !r.isRecycled()) r.recycle();
        }
        mReflections.clear();

        mAlbumCovers.clear();
        mOwnedCoverFlags.clear();
    }

    public int getCurrentIndex() {
        return mTargetIndex;
    }

    public void scrollBySteps(int delta) {
        if (mAlbumCovers.isEmpty() || delta == 0) return;
        int next = Math.max(0, Math.min(mAlbumCovers.size() - 1, mTargetIndex + delta));
        int dir = delta > 0 ? 1 : -1;
        float kick = dir * 0.14f;
        if ((dir > 0 && mVelocity < 0f) || (dir < 0 && mVelocity > 0f)) {
            mVelocity = kick;
        } else {
            mVelocity = Math.max(-0.42f, Math.min(0.42f, mVelocity + kick));
        }
        mIsFlinging = false;
        mTargetIndex = next;
        mTargetPos = next;
        startPhysicsLoop();
        if (mFlowListener != null) {
            mFlowListener.onCoverFocused(mTargetIndex);
        }
    }

    private void startPhysicsLoop() {
        removeCallbacks(mPhysicsTick);
        mLastFrameMs = SystemClock.uptimeMillis();
        post(mPhysicsTick);
    }

    public void setOnCoverClickListener(OnCoverClickListener listener) {
        mListener = listener;
    }

    public void setOnCoverFlowListener(OnCoverFlowListener listener) {
        mFlowListener = listener;
    }

    public void releaseResources() {
        stopPhysics();
        recycleOwnedBitmaps();
        if (mVelocityTracker != null) {
            mVelocityTracker.recycle();
            mVelocityTracker = null;
        }
        mIsDragging = false;
    }

    @Override
    protected void onDetachedFromWindow() {
        releaseResources();
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX();
        float y = event.getY();
        int w = Math.max(1, getWidth());
        float pixelsPerAlbum = Math.max(96f, w * 0.24f); // ~172px at 720w for weighted iPod Nano drag feel

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mTouchDownX = x;
                mTouchDownY = y;
                mStartDragPos = mCurrentPos;
                mIsDragging = false;
                mIsFlinging = false;
                mVelocity = 0f;
                removeCallbacks(mPhysicsTick);
                if (mVelocityTracker == null) mVelocityTracker = VelocityTracker.obtain();
                else mVelocityTracker.clear();
                mVelocityTracker.addMovement(event);
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;

            case MotionEvent.ACTION_MOVE:
                if (mVelocityTracker != null) mVelocityTracker.addMovement(event);
                float dxTotal = x - mTouchDownX;
                float dyTotal = y - mTouchDownY;
                if (!mIsDragging && (Math.abs(dxTotal) >= 8f || Math.abs(dyTotal) >= 8f)) {
                    mIsDragging = true;
                }
                if (mIsDragging && !mAlbumCovers.isEmpty()) {
                    int maxIdx = mAlbumCovers.size() - 1;
                    float nextPos = mStartDragPos - (dxTotal / pixelsPerAlbum);
                    if (nextPos < 0f) nextPos *= 0.25f;
                    else if (nextPos > maxIdx) nextPos = maxIdx + (nextPos - maxIdx) * 0.25f;

                    mCurrentPos = nextPos;
                    mTargetPos = nextPos;
                    notifyFocusIfCrossed(maxIdx);
                    invalidate();
                }
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (mIsDragging && !mAlbumCovers.isEmpty()) {
                    int maxIdx = mAlbumCovers.size() - 1;
                    float flingIdxPerFrame = 0f;
                    if (mVelocityTracker != null) {
                        mVelocityTracker.addMovement(event);
                        mVelocityTracker.computeCurrentVelocity(1000);
                        float vxPxPerSec = mVelocityTracker.getXVelocity();
                        flingIdxPerFrame = (-vxPxPerSec / pixelsPerAlbum) / 60f * 0.65f;
                    }
                    if (Math.abs(flingIdxPerFrame) > 0.05f) {
                        mIsFlinging = true;
                        mVelocity = Math.max(-0.55f, Math.min(0.55f, flingIdxPerFrame));
                    } else {
                        mIsFlinging = false;
                        mVelocity = 0f;
                        int snap = Math.max(0, Math.min(maxIdx, Math.round(mCurrentPos)));
                        mTargetPos = snap;
                        mTargetIndex = snap;
                        if (mFlowListener != null) mFlowListener.onCoverFocused(mTargetIndex);
                    }
                    startPhysicsLoop();
                } else if (!mAlbumCovers.isEmpty()) {
                    if (x < w * 0.30f) {
                        scrollBySteps(-1);
                        if (mListener != null) mListener.onPrevCoverClicked();
                    } else if (x > w * 0.70f) {
                        scrollBySteps(1);
                        if (mListener != null) mListener.onNextCoverClicked();
                    } else {
                        if (mFlowListener != null) mFlowListener.onCoverActivated(mTargetIndex);
                        if (mListener != null) mListener.onCenterCoverClicked();
                    }
                }
                if (mVelocityTracker != null) {
                    mVelocityTracker.recycle();
                    mVelocityTracker = null;
                }
                mIsDragging = false;
                return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0 || mAlbumCovers.isEmpty()) return;

        float scaleRef = w / 720f;
        float centerX = w * 0.5f;
        float centerY = h * 0.43f;
        int cardSize = (int) Math.min(w * 0.48f, h * 0.66f);
        int count = mAlbumCovers.size();

        int centerIdx = Math.max(0, Math.min(count - 1, Math.round(mCurrentPos)));
        for (int dist = 5; dist >= 1; dist--) {
            int leftIdx = centerIdx - dist;
            if (leftIdx >= 0 && leftIdx < count) {
                drawCoverItem(canvas, leftIdx, centerX, centerY, cardSize, scaleRef);
            }
            int rightIdx = centerIdx + dist;
            if (rightIdx >= 0 && rightIdx < count) {
                drawCoverItem(canvas, rightIdx, centerX, centerY, cardSize, scaleRef);
            }
        }
        drawCoverItem(canvas, centerIdx, centerX, centerY, cardSize, scaleRef);
    }

    private void drawCoverItem(Canvas canvas, int idx, float centerX, float centerY,
                               int cardSize, float scaleRef) {
        float d = idx - mCurrentPos;
        float absD = Math.abs(d);
        if (absD > 5.5f) return;

        float clampedD = Math.max(-1.0f, Math.min(1.0f, d));
        float absClampedD = Math.abs(clampedD);
        float outerStack = d - clampedD;
        float absOuterStack = Math.abs(outerStack);

        float rotY = -clampedD * 54.0f;
        float translateX = (clampedD * 145.0f + outerStack * 44.0f) * scaleRef;
        float scale = Math.max(0.62f, 1.0f - absClampedD * 0.12f - absOuterStack * 0.025f);
        float alpha = 1.0f;
        if (absD > 4.2f) {
            alpha = Math.max(0.0f, 1.0f - (absD - 4.2f) / 1.3f);
        }

        Bitmap bmp = mAlbumCovers.get(idx);
        Bitmap reflect = (idx < mReflections.size()) ? mReflections.get(idx) : null;
        drawCover3D(canvas, bmp, reflect, centerX + translateX, centerY, cardSize, rotY, scale, alpha);
    }

    private void drawCover3D(Canvas canvas, Bitmap bmp, Bitmap reflect, float cx, float cy,
                             int size, float rotY, float scale, float alpha) {
        if (bmp == null || bmp.isRecycled()) return;
        int intAlpha = Math.max(0, Math.min(255, (int) (alpha * 255f)));
        int bmpW = bmp.getWidth();
        int bmpH = bmp.getHeight();
        if (bmpW <= 0 || bmpH <= 0) return;

        // Enforce strict square aspect even if caller passed a non-square bitmap
        int sqSide = Math.min(bmpW, bmpH);
        int srcLeft = (bmpW - sqSide) / 2;
        int srcTop = (bmpH - sqSide) / 2;
        mSrcRect.set(srcLeft, srcTop, srcLeft + sqSide, srcTop + sqSide);

        float scaledCard = size * scale;
        float halfCard = scaledCard * 0.5f;
        float reflectH = scaledCard * 0.34f;
        float reflectCenterY = cy + halfCard + (reflectH * 0.5f) + 2f;

        if (mCamera == null || mMatrix == null) {
            mPaint.setAlpha(intAlpha);
            mDstRect.set(cx - halfCard, cy - halfCard, cx + halfCard, cy + halfCard);
            canvas.drawBitmap(bmp, mSrcRect, mDstRect, mPaint);
            return;
        }

        // 1. Pre-faded flush floor reflection (drawn slightly behind/underneath cover)
        if (reflect != null && !reflect.isRecycled()) {
            canvas.save();
            mCamera.save();
            mCamera.rotateY(rotY);
            mCamera.getMatrix(mMatrix);
            mCamera.restore();

            mMatrix.preTranslate(-halfCard, -reflectH * 0.5f);
            mMatrix.postTranslate(cx, reflectCenterY);
            canvas.concat(mMatrix);

            mReflectPaint.setAlpha(intAlpha);
            mDstRect.set(0f, 0f, scaledCard, reflectH);
            canvas.drawBitmap(reflect, null, mDstRect, mReflectPaint);
            canvas.restore();
        }

        // 2. Crisp 1:1 square front album card
        canvas.save();
        mCamera.save();
        mCamera.rotateY(rotY);
        mCamera.getMatrix(mMatrix);
        mCamera.restore();

        mMatrix.preTranslate(-halfCard, -halfCard);
        mMatrix.postTranslate(cx, cy);
        canvas.concat(mMatrix);

        mPaint.setAlpha(intAlpha);
        mDstRect.set(0f, 0f, scaledCard, scaledCard);
        canvas.drawBitmap(bmp, mSrcRect, mDstRect, mPaint);
        mBorderPaint.setAlpha((int) (intAlpha * 0.4f));
        canvas.drawRect(mDstRect, mBorderPaint);
        canvas.restore();
    }
}
