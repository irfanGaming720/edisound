package com.edisound.player.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.MediaMetadataRetriever;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.support.v4.util.LruCache;
import android.util.DisplayMetrics;
import android.util.Log;
import android.widget.ImageView;

import com.edisound.player.App;
import com.edisound.player.engine.OpusDecoder;
import com.edisound.player.model.Track;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** API 18 compatible dual-resolution artwork cache for the Q10's limited Dalvik heap. */
public class AlbumArtHelper {
    private static final String TAG = "AlbumArtHelper";
    public static final int HERO_ART_SIZE_PX = AlbumArtMemoryCache.MAX_ART_SIZE_PX;
    public static final int THUMBNAIL_SIZE_PX = 80;
    public static final int MAX_ART_DIMENSION = HERO_ART_SIZE_PX;
    private static final String KEY_PREFIX_HERO = "hero|";
    private static final String KEY_PREFIX_THUMB = "thumb|";
    private static AlbumArtHelper sInstance;

    private final AlbumArtMemoryCache mMemoryCache;
    private final LruCache<String, byte[]> mRawBytesCache;
    private final float mDensity;
    private final Context mContext;
    private final ExecutorService mThumbnailExecutor = Executors.newSingleThreadExecutor();
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());

    private AlbumArtHelper(Context context) {
        mContext = context.getApplicationContext();
        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        mDensity = dm.density;
        mMemoryCache = AlbumArtMemoryCache.getInstance();
        final int maxMemoryKb = (int) (Runtime.getRuntime().maxMemory() / 1024);
        final int rawBudgetKb = Math.max(256, Math.min(512, maxMemoryKb / 128));
        mRawBytesCache = new LruCache<String, byte[]>(rawBudgetKb) {
            @Override protected int sizeOf(String key, byte[] value) {
                return value == null ? 0 : Math.max(1, value.length / 1024);
            }
        };
    }

    public static synchronized AlbumArtHelper getInstance(Context context) {
        if (sInstance == null) {
            Context ctx = context != null ? context.getApplicationContext() : App.getAppContext();
            if (ctx != null) sInstance = new AlbumArtHelper(ctx);
        }
        return sInstance;
    }

    public void putArtBytes(String filePath, byte[] bytes) {
        if (filePath != null && bytes != null && bytes.length > 0) mRawBytesCache.put(filePath, bytes);
    }

    /** Compatibility alias for existing small-art callers. */
    public Bitmap getCachedArt(String filePath) { return getCachedThumbnail(filePath); }

    public Bitmap getCachedThumbnail(String filePath) {
        return filePath == null ? null : mMemoryCache.get(KEY_PREFIX_THUMB + filePath);
    }

    public Bitmap getCachedArtwork(String filePath) {
        return filePath == null ? null : mMemoryCache.get(KEY_PREFIX_HERO + filePath);
    }

    /** Removes an inactive hero entry from LruCache without recycling in-flight ImageView bitmaps. */
    public void releaseTrackArtwork(String filePath) {
        if (filePath == null) return;
        mMemoryCache.remove(KEY_PREFIX_HERO + filePath);
    }

    public void clearTransientCaches() {
        mRawBytesCache.evictAll();
    }

    public Bitmap getTrackArtwork(Track track) {
        if (track == null || track.getPath() == null) return null;
        String path = track.getPath();
        Bitmap cached = getCachedArtwork(path);
        if (cached != null) return cached;
        String persistentPath = ZuneAlbumArtCache.resolveExistingCachedPath(mContext, track);
        if (persistentPath != null) {
            Bitmap fromPersistent = ZuneAlbumArtCache.decodeFileSampled(persistentPath, HERO_ART_SIZE_PX);
            if (fromPersistent != null && !fromPersistent.isRecycled()) {
                mMemoryCache.put(KEY_PREFIX_HERO + path, fromPersistent);
                return fromPersistent;
            }
        }
        Bitmap decoded = loadAndDecode(path, HERO_ART_SIZE_PX);
        if (decoded != null) mMemoryCache.put(KEY_PREFIX_HERO + path, decoded);
        return decoded;
    }

    public Bitmap getTrackThumbnail(Track track) {
        if (track == null || track.getPath() == null) return null;
        String path = track.getPath();
        Bitmap cached = getCachedThumbnail(path);
        if (cached != null) return cached;
        String persistentPath = ZuneAlbumArtCache.resolveExistingCachedPath(mContext, track);
        if (persistentPath != null) {
            Bitmap fromPersistent = ZuneAlbumArtCache.decodeFileSampled(persistentPath, THUMBNAIL_SIZE_PX);
            if (fromPersistent != null && !fromPersistent.isRecycled()) {
                mMemoryCache.put(KEY_PREFIX_THUMB + path, fromPersistent);
                return fromPersistent;
            }
        }
        Bitmap decoded = loadCachedListThumbnail(path);
        if (decoded == null) decoded = loadAndDecode(path, THUMBNAIL_SIZE_PX);
        if (decoded != null) {
            mMemoryCache.put(KEY_PREFIX_THUMB + path, decoded);
            saveListThumbnail(path, decoded);
        }
        return decoded;
    }

    /** Loads a list thumbnail on the dedicated serial worker and rejects stale recycled views. */
    public void loadThumbnailIntoView(final Track track, final ImageView image) {
        if (track == null || track.getPath() == null || image == null) return;
        final String path = track.getPath();
        image.setTag(path);
        Bitmap cached = getCachedThumbnail(path);
        if (cached != null && !cached.isRecycled()) {
            image.setImageBitmap(cached);
            image.clearColorFilter();
            return;
        }
        mThumbnailExecutor.execute(new Runnable() {
            @Override public void run() {
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
                final Bitmap bitmap = getTrackThumbnail(track);
                if (bitmap == null) return;
                mMainHandler.post(new Runnable() {
                    @Override public void run() {
                        if (path.equals(image.getTag()) && !bitmap.isRecycled()) {
                            image.setImageBitmap(bitmap);
                            image.clearColorFilter();
                        }
                    }
                });
            }
        });
    }

    private Bitmap loadCachedListThumbnail(String path) {
        Bitmap cached = getCachedThumbnail(path);
        if (cached != null && !cached.isRecycled()) return cached;
        File file = thumbnailFile(path);
        if (!file.isFile()) return null;
        Bitmap bitmap = mMemoryCache.decodeSampledFile(file.getAbsolutePath(), THUMBNAIL_SIZE_PX);
        if (bitmap != null) {
            mMemoryCache.put(KEY_PREFIX_THUMB + path, bitmap);
        } else {
            file.delete();
        }
        return bitmap;
    }

    private void saveListThumbnail(String path, Bitmap bitmap) {
        if (bitmap == null || bitmap.isRecycled()) return;
        if (path != null && path.toLowerCase(java.util.Locale.US).endsWith(".opus")) return;
        File file = thumbnailFile(path);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) return;
        if (file.isFile()) return;
        FileOutputStream output = null;
        try {
            output = new FileOutputStream(file);
            bitmap.compress(Bitmap.CompressFormat.JPEG, 75, output);
            output.flush();
        } catch (Throwable error) {
            Log.w(TAG, "Unable to write thumbnail cache: " + error.getMessage());
            if (file.exists()) file.delete();
        } finally {
            if (output != null) try { output.close(); } catch (Exception ignored) { }
        }
    }

    private File thumbnailFile(String path) {
        File source = new File(path);
        String fingerprint = path + "|" + source.lastModified() + "|" + source.length();
        String name;
        try {
            byte[] digest = MessageDigest.getInstance("MD5").digest(fingerprint.getBytes("UTF-8"));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte value : digest) hex.append(String.format(java.util.Locale.US, "%02x", value & 0xff));
            name = hex.toString();
        } catch (Exception ignored) {
            name = Integer.toHexString(fingerprint.hashCode());
        }
        return new File(new File(mContext.getCacheDir(), "artwork-80"), name + ".jpg");
    }

    /** Legacy service API: argument is dp; notification art remains in the thumbnail cache. */
    public Bitmap loadArt(String filePath, int targetSizeDp) {
        if (filePath == null) return null;
        Bitmap cached = getCachedThumbnail(filePath);
        if (cached != null) return cached;
        int px = (int) (Math.max(1, targetSizeDp) * mDensity);
        px = Math.min(THUMBNAIL_SIZE_PX, px);
        Bitmap decoded = loadAndDecode(filePath, px);
        if (decoded != null) mMemoryCache.put(KEY_PREFIX_THUMB + filePath, decoded);
        return decoded;
    }

    private Bitmap loadAndDecode(String filePath, int targetPx) {
        byte[] bytes = mRawBytesCache.get(filePath);
        if (bytes == null) {
            try {
                File file = new File(filePath);
                if (!file.isFile()) return null;
                if (filePath.toLowerCase().endsWith(".opus")) {
                    bytes = OpusDecoder.extractPicture(filePath);
                    if (bytes == null) {
                        String cover = OpusDecoder.getTagFromFile(filePath, "COVERART");
                        if (cover != null && !cover.trim().isEmpty()) {
                            try { bytes = android.util.Base64.decode(cover.trim(), android.util.Base64.DEFAULT); }
                            catch (Exception ignored) { }
                        }
                    }
                    if (bytes != null) bytes = sanitizeImageBytes(bytes);
                } else {
                    MediaMetadataRetriever retriever = null;
                    try {
                        retriever = new MediaMetadataRetriever();
                        retriever.setDataSource(filePath);
                        bytes = retriever.getEmbeddedPicture();
                    } finally {
                        if (retriever != null) try { retriever.release(); } catch (Exception ignored) { }
                    }
                }
                if (bytes != null && bytes.length > 0) mRawBytesCache.put(filePath, bytes);
            } catch (Throwable t) {
                Log.w(TAG, "Failed loading artwork for " + filePath + ": " + t.getMessage());
            }
        }
        return bytes == null ? null : decodeSampledBitmap(bytes, Math.max(1, targetPx));
    }

    private static byte[] sanitizeImageBytes(byte[] data) {
        if (data == null || data.length < 4) return null;
        boolean jpeg = (data[0] & 255) == 255 && (data[1] & 255) == 216 && (data[2] & 255) == 255;
        boolean png = (data[0] & 255) == 137 && (data[1] & 255) == 80 && (data[2] & 255) == 78 && (data[3] & 255) == 71;
        if (jpeg || png) return data;
        int limit = Math.min(data.length - 4, 1024);
        for (int i = 1; i < limit; i++) {
            jpeg = (data[i] & 255) == 255 && (data[i + 1] & 255) == 216 && (data[i + 2] & 255) == 255;
            png = (data[i] & 255) == 137 && (data[i + 1] & 255) == 80 && (data[i + 2] & 255) == 78 && (data[i + 3] & 255) == 71;
            if (jpeg || png) {
                byte[] adjusted = new byte[data.length - i];
                System.arraycopy(data, i, adjusted, 0, adjusted.length);
                return adjusted;
            }
        }
        return data;
    }

    private static Bitmap decodeSampledBitmap(byte[] data, int targetPx) {
        return AlbumArtMemoryCache.getInstance().decodeSampledBytes(data, targetPx);
    }

    public static Bitmap createRoundedBitmap(Bitmap source, float radiusPx) {
        if (source == null) return null;
        Bitmap output = Bitmap.createBitmap(source.getWidth(), source.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        RectF rect = new RectF(0, 0, source.getWidth(), source.getHeight());
        canvas.drawRoundRect(rect, radiusPx, radiusPx, paint);
        return output;
    }
}
