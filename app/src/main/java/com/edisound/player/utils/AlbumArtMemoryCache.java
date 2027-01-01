package com.edisound.player.utils;

import android.content.ComponentCallbacks2;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.Log;
import android.util.LruCache;

import java.io.File;
import java.lang.ref.SoftReference;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.Map;

/**
 * Centralized API 18 / Java 7 album art memory cache capped at 1/8th of Dalvik maxMemory().
 * Uses power-of-two inSampleSize (capped at <= 360px on 720x720 screens), RGB_565 pixel config,
 * and SoftReference inBitmap buffer reuse when inSampleSize == 1.
 */
public final class AlbumArtMemoryCache {

    private static final String TAG = "AlbumArtMemoryCache";
    public static final int MAX_ART_SIZE_PX = 360;
    public static final int MAX_HD_ART_SIZE_PX = 512;
    private static final int MAX_REUSABLE_POOL_SIZE = 4;

    private static AlbumArtMemoryCache sInstance;

    private final int mMaxSizeKb;
    private final LruCache<String, Bitmap> mCache;
    private final Map<Bitmap, Integer> mEntrySizes = Collections.synchronizedMap(new IdentityHashMap<Bitmap, Integer>());
    private final LinkedList<SoftReference<Bitmap>> mReusablePool = new LinkedList<SoftReference<Bitmap>>();
    private final Object mPoolLock = new Object();

    private AlbumArtMemoryCache() {
        long maxMemoryKb = Runtime.getRuntime().maxMemory() / 1024L;
        mMaxSizeKb = Math.max(1024, (int) (maxMemoryKb / 8L));
        mCache = new LruCache<String, Bitmap>(mMaxSizeKb) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                if (value == null) return 0;
                Integer recorded = mEntrySizes.get(value);
                if (recorded != null) return recorded.intValue();
                int kb = value.isRecycled() ? 1 : Math.max(1, value.getByteCount() / 1024);
                mEntrySizes.put(value, Integer.valueOf(kb));
                return kb;
            }

            @Override
            protected void entryRemoved(boolean evicted, String key, Bitmap oldValue, Bitmap newValue) {
                // Do NOT call oldValue.recycle(): bound ImageViews may still draw an evicted bitmap.
                if (oldValue != null && oldValue != newValue) {
                    mEntrySizes.remove(oldValue);
                }
            }
        };
    }

    public static synchronized AlbumArtMemoryCache getInstance() {
        if (sInstance == null) {
            sInstance = new AlbumArtMemoryCache();
        }
        return sInstance;
    }

    public Bitmap get(String key) {
        if (key == null) return null;
        Bitmap bmp = mCache.get(key);
        if (bmp != null && bmp.isRecycled()) {
            mCache.remove(key);
            return null;
        }
        return bmp;
    }

    public void put(String key, Bitmap bitmap) {
        if (key == null || bitmap == null || bitmap.isRecycled()) return;
        mCache.put(key, bitmap);
    }

    public void remove(String key) {
        if (key == null) return;
        mCache.remove(key);
    }

    public void evictAll() {
        mCache.evictAll();
        mEntrySizes.clear();
        clearReusablePool();
    }

    public void trimToSize(int maxSizeKb) {
        mCache.trimToSize(Math.max(0, maxSizeKb));
    }

    public void trimMemory(int level) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
                || level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            evictAll();
        } else if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE) {
            trimToSize(mCache.size() / 2);
            clearReusablePool();
        }
    }

    /**
     * Offers an unshared mutable RGB_565 bitmap for API 18 inBitmap reuse.
     * Callers must never retain or draw this bitmap after offering it.
     */
    public void offerReusableBitmap(Bitmap bitmap) {
        if (bitmap == null || bitmap.isRecycled() || !bitmap.isMutable()) return;
        if (bitmap.getConfig() != Bitmap.Config.RGB_565) return;
        synchronized (mPoolLock) {
            while (mReusablePool.size() >= MAX_REUSABLE_POOL_SIZE) {
                mReusablePool.removeFirst();
            }
            mReusablePool.addLast(new SoftReference<Bitmap>(bitmap));
        }
    }

    private void clearReusablePool() {
        synchronized (mPoolLock) {
            mReusablePool.clear();
        }
    }

    private Bitmap borrowReusableBitmap(int targetWidth, int targetHeight) {
        synchronized (mPoolLock) {
            Iterator<SoftReference<Bitmap>> it = mReusablePool.iterator();
            while (it.hasNext()) {
                Bitmap candidate = it.next().get();
                if (candidate == null || candidate.isRecycled() || !candidate.isMutable()) {
                    it.remove();
                    continue;
                }
                if (candidate.getWidth() == targetWidth
                        && candidate.getHeight() == targetHeight
                        && candidate.getConfig() == Bitmap.Config.RGB_565) {
                    it.remove();
                    return candidate;
                }
            }
        }
        return null;
    }

    public Bitmap decodeSampledFile(String filePath, int targetPx) {
        if (filePath == null || filePath.isEmpty()) return null;
        File f = new File(filePath);
        if (!f.isFile() || f.length() == 0) return null;

        int safeTarget = Math.min(Math.max(1, targetPx), MAX_ART_SIZE_PX);
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(filePath, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

            BitmapFactory.Options options = buildDecodeOptions(bounds, safeTarget);
            Bitmap decoded;
            try {
                decoded = BitmapFactory.decodeFile(filePath, options);
            } catch (IllegalArgumentException inBitmapMismatch) {
                options.inBitmap = null;
                decoded = BitmapFactory.decodeFile(filePath, options);
            } catch (OutOfMemoryError oom) {
                evictAll();
                options.inBitmap = null;
                options.inSampleSize = Math.max(2, options.inSampleSize * 2);
                decoded = BitmapFactory.decodeFile(filePath, options);
            }
            return clampDecodedSize(decoded, safeTarget);
        } catch (Throwable t) {
            Log.w(TAG, "decodeSampledFile failed for " + filePath + ": " + t.getMessage());
            return null;
        }
    }

    public Bitmap decodeSampledBytes(byte[] data, int targetPx) {
        if (data == null || data.length == 0) return null;
        int safeTarget = Math.min(Math.max(1, targetPx), MAX_ART_SIZE_PX);
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

            BitmapFactory.Options options = buildDecodeOptions(bounds, safeTarget);
            Bitmap decoded;
            try {
                decoded = BitmapFactory.decodeByteArray(data, 0, data.length, options);
            } catch (IllegalArgumentException inBitmapMismatch) {
                options.inBitmap = null;
                decoded = BitmapFactory.decodeByteArray(data, 0, data.length, options);
            } catch (OutOfMemoryError oom) {
                evictAll();
                options.inBitmap = null;
                options.inSampleSize = Math.max(2, options.inSampleSize * 2);
                decoded = BitmapFactory.decodeByteArray(data, 0, data.length, options);
            }
            return clampDecodedSize(decoded, safeTarget);
        } catch (Throwable t) {
            Log.w(TAG, "decodeSampledBytes failed: " + t.getMessage());
            return null;
        }
    }

    public Bitmap decodeSampledSquareFile(String filePath, int targetSquarePx) {
        if (filePath == null || filePath.isEmpty()) return null;
        File f = new File(filePath);
        if (!f.isFile() || f.length() == 0) return null;

        int safeTarget = Math.min(Math.max(32, targetSquarePx), MAX_HD_ART_SIZE_PX);
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(filePath, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

            int minSide = Math.min(bounds.outWidth, bounds.outHeight);
            int outSize = Math.max(1, Math.min(safeTarget, minSide));
            int sample = 1;
            while ((minSide / (sample * 2)) >= outSize) {
                sample *= 2;
            }

            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            options.inPreferredConfig = Bitmap.Config.RGB_565;
            options.inDither = true;
            if (sample == 1) {
                options.inMutable = true;
                Bitmap reusable = borrowReusableBitmap(bounds.outWidth, bounds.outHeight);
                if (reusable != null) {
                    options.inBitmap = reusable;
                }
            }

            Bitmap decoded;
            try {
                decoded = BitmapFactory.decodeFile(filePath, options);
            } catch (IllegalArgumentException inBitmapMismatch) {
                options.inBitmap = null;
                decoded = BitmapFactory.decodeFile(filePath, options);
            } catch (OutOfMemoryError oom) {
                evictAll();
                options.inBitmap = null;
                options.inSampleSize = Math.max(2, options.inSampleSize * 2);
                decoded = BitmapFactory.decodeFile(filePath, options);
            }
            if (decoded == null || decoded.isRecycled()) return null;

            int dw = decoded.getWidth();
            int dh = decoded.getHeight();
            if (dw == outSize && dh == outSize) {
                return decoded;
            }

            int sqSide = Math.min(dw, dh);
            int left = (dw - sqSide) / 2;
            int top = (dh - sqSide) / 2;
            Bitmap out = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.RGB_565);
            Canvas c = new Canvas(out);
            Rect srcRect = new Rect(left, top, left + sqSide, top + sqSide);
            Rect dstRect = new Rect(0, 0, outSize, outSize);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
            c.drawBitmap(decoded, srcRect, dstRect, p);

            if (decoded.isMutable() && decoded.getConfig() == Bitmap.Config.RGB_565) {
                offerReusableBitmap(decoded);
            } else {
                decoded.recycle();
            }
            return out;
        } catch (Throwable t) {
            Log.w(TAG, "decodeSampledSquareFile failed for " + filePath + ": " + t.getMessage());
            return null;
        }
    }

    private BitmapFactory.Options buildDecodeOptions(BitmapFactory.Options bounds, int safeTarget) {
        int sample = 1;
        while (Math.max(bounds.outWidth / (sample * 2), bounds.outHeight / (sample * 2)) >= safeTarget) {
            sample *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        options.inPreferredConfig = Bitmap.Config.RGB_565;
        options.inDither = true;
        if (sample == 1) {
            // API 18 supports inBitmap reuse when inSampleSize == 1 and dimensions/config match.
            options.inMutable = true;
            Bitmap reusable = borrowReusableBitmap(bounds.outWidth, bounds.outHeight);
            if (reusable != null) {
                options.inBitmap = reusable;
            }
        }
        return options;
    }

    private Bitmap clampDecodedSize(Bitmap decoded, int safeTarget) {
        if (decoded == null) return null;
        int largestSide = Math.max(decoded.getWidth(), decoded.getHeight());
        if (largestSide > safeTarget) {
            float scale = (float) safeTarget / (float) largestSide;
            int width = Math.max(1, Math.round(decoded.getWidth() * scale));
            int height = Math.max(1, Math.round(decoded.getHeight() * scale));
            Bitmap resized = Bitmap.createScaledBitmap(decoded, width, height, true);
            if (resized != decoded) {
                offerReusableBitmap(decoded);
            }
            return resized;
        }
        return decoded;
    }
}
