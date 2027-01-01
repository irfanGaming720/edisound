package com.edisound.player.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.media.MediaMetadataRetriever;
import android.util.Log;

import com.edisound.player.engine.OpusDecoder;
import com.edisound.player.model.Track;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Persistent unified internal app-storage artwork cache under filesDir/album_art_cache/.
 *
 * Sync-time only: raw cover bytes are extracted once from .opus/.mp3/.flac (or sibling folder cover)
 * and written verbatim without Bitmap.compress() re-compression.
 * Runtime: Zune 3D reads exclusively via BitmapFactory.decodeFile(..., inSampleSize) and
 * never opens audio files on startup, wall scroll, or skin switching.
 */
public final class ZuneAlbumArtCache {

    private static final String TAG = "ZuneAlbumArtCache";
    private static final String DIR_NAME = "album_art_cache";
    private static final String LEGACY_DIR_NAME = "zune_album_art";
    private static final String[] EXTENSIONS = { ".jpg", ".png", ".img" };
    private static final String[] FOLDER_COVER_NAMES = {
            "cover.jpg", "cover.png", "folder.jpg", "folder.png", "album.jpg", "album.png", "front.jpg", "front.png"
    };
    private static final int MAX_FOLDER_COVER_BYTES = 16 * 1024 * 1024;
    private static final String KEY_PREFIX_ZUNE = "zune|";
    private static final String KEY_PREFIX_ZUNE_SQ = "zune_sq|";
    private static final String KEY_PREFIX_PLACEHOLDER = "zune_ph|";
    private static final String NO_FOLDER_COVER = "";
    private static final ConcurrentHashMap<String, String> sFolderCoverCache =
            new ConcurrentHashMap<String, String>();

    private ZuneAlbumArtCache() {
    }

    public static File getCacheDir(Context context) {
        if (context == null) return null;
        return new File(context.getApplicationContext().getFilesDir(), DIR_NAME);
    }

    /**
     * Computes a deterministic MD5 key shared by all tracks belonging to the same album
     * (or parent folder when album tag is absent / "Unknown Album").
     */
    public static String computeAlbumHash(Track track) {
        if (track == null) return null;
        String album = track.getAlbum() != null ? track.getAlbum().trim() : "";
        String artist = track.getArtist() != null ? track.getArtist().trim() : "";
        String path = track.getPath();

        String rawKey;
        if (!album.isEmpty() && !"unknown album".equalsIgnoreCase(album)) {
            rawKey = album.toLowerCase(Locale.US) + "_" + artist.toLowerCase(Locale.US);
        } else {
            File audioFile = (path != null) ? new File(path) : null;
            String parent = (audioFile != null && audioFile.getParent() != null)
                    ? audioFile.getParent().toLowerCase(Locale.US) : "";
            File folderCover = (audioFile != null) ? findSiblingFolderCover(audioFile.getParentFile()) : null;
            if (folderCover != null) {
                rawKey = parent;
            } else {
                String title = track.getTitle() != null ? track.getTitle().trim().toLowerCase(Locale.US) : "";
                rawKey = parent + "_" + artist.toLowerCase(Locale.US) + "_" + title;
            }
        }
        return md5Hex(rawKey);
    }

    /**
     * Deletes every cached album cover file under filesDir/album_art_cache/ (and legacy zune_album_art/)
     * and clears memory caches. Invoked only when the user changes or manually rescans a music folder.
     */
    public static synchronized void purgeAll(Context context) {
        AlbumArtMemoryCache.getInstance().evictAll();
        sFolderCoverCache.clear();
        File dir = getCacheDir(context);
        if (dir != null && dir.exists()) {
            deleteRecursive(dir);
        }
        if (context != null) {
            File legacyDir = new File(context.getApplicationContext().getFilesDir(), LEGACY_DIR_NAME);
            if (legacyDir.exists()) {
                deleteRecursive(legacyDir);
            }
        }
    }

    private static void deleteRecursive(File target) {
        if (target == null || !target.exists()) return;
        File[] children = target.listFiles();
        if (children != null) {
            for (int i = 0; i < children.length; i++) {
                deleteRecursive(children[i]);
            }
        }
        try {
            target.delete();
        } catch (Throwable ignored) {
        }
    }

    /**
     * Resolves an already-cached cover file path without touching any audio/.opus files.
     */
    public static String resolveExistingCachedPath(Context context, Track track) {
        if (track == null) return null;
        String directPath = track.getArtworkCachePath();
        if (directPath != null && !directPath.isEmpty()) {
            File f = new File(directPath);
            if (f.isFile() && f.length() > 0) return directPath;
        }
        if (context == null) return null;
        String hash = computeAlbumHash(track);
        File existing = findExistingHashFile(getCacheDir(context), hash);
        if (existing != null) {
            String abs = existing.getAbsolutePath();
            track.setArtworkCachePath(abs);
            return abs;
        }
        return null;
    }

    /**
     * Extracts album artwork ONCE during background folder scan/sync and writes the raw
     * encoded image bytes directly into filesDir/zune_album_art/<hash>.<ext>.
     * Never called during UI startup, 3D wall rendering, or track transitions.
     */
    public static String extractAndCacheDuringSync(Context context, Track track) {
        if (context == null || track == null || track.getPath() == null) return null;
        File cacheDir = getCacheDir(context);
        if (cacheDir == null) return null;

        String hash = computeAlbumHash(track);
        if (hash == null) return null;

        File existing = findExistingHashFile(cacheDir, hash);
        if (existing != null) {
            String existingPath = existing.getAbsolutePath();
            track.setArtworkCachePath(existingPath);
            return existingPath;
        }

        byte[] rawBytes = extractRawArtworkBytes(track.getPath());
        if (rawBytes == null || rawBytes.length == 0) {
            return null;
        }

        if (!cacheDir.exists()) {
            cacheDir.mkdirs();
        }
        if (!cacheDir.isDirectory()) {
            return null;
        }

        String ext = detectExtension(rawBytes);
        File target = new File(cacheDir, hash + ext);
        File tmp = new File(cacheDir, hash + "." + Thread.currentThread().getId() + ext + ".tmp");
        FileOutputStream fos = null;
        try {
            fos = new FileOutputStream(tmp);
            fos.write(rawBytes);
            fos.flush();
            fos.close();
            fos = null;
            if (!tmp.renameTo(target)) {
                if (target.exists()) target.delete();
                if (!tmp.renameTo(target)) {
                    return null;
                }
            }
            String abs = target.getAbsolutePath();
            track.setArtworkCachePath(abs);
            return abs;
        } catch (Throwable t) {
            Log.w(TAG, "Failed writing persistent Zune art cache: " + t.getMessage());
            if (tmp.exists()) tmp.delete();
            return null;
        } finally {
            if (fos != null) {
                try { fos.close(); } catch (Throwable ignored) {}
            }
        }
    }

    public static Bitmap getCachedInMemory(String cachePath, int targetPx) {
        if (cachePath == null || cachePath.isEmpty()) return null;
        int safeTarget = Math.min(Math.max(32, targetPx), AlbumArtMemoryCache.MAX_ART_SIZE_PX);
        return AlbumArtMemoryCache.getInstance().get(KEY_PREFIX_ZUNE + cachePath + "|" + safeTarget);
    }

    public static Bitmap getCachedSquareInMemory(String cachePath, int targetSquarePx) {
        if (cachePath == null || cachePath.isEmpty()) return null;
        int safeTarget = Math.min(Math.max(32, targetSquarePx), AlbumArtMemoryCache.MAX_HD_ART_SIZE_PX);
        return AlbumArtMemoryCache.getInstance().get(KEY_PREFIX_ZUNE_SQ + cachePath + "|" + safeTarget);
    }

    /**
     * Direct local disk cache reader using AlbumArtMemoryCache (BitmapFactory.decodeFile + inSampleSize).
     * Zero .opus I/O and zero Bitmap.compress().
     */
    public static Bitmap decodeCachedArtwork(String cachePath, int targetPx) {
        if (cachePath == null || cachePath.isEmpty()) return null;
        int safeTarget = Math.min(Math.max(32, targetPx), AlbumArtMemoryCache.MAX_ART_SIZE_PX);
        String key = KEY_PREFIX_ZUNE + cachePath + "|" + safeTarget;
        AlbumArtMemoryCache cache = AlbumArtMemoryCache.getInstance();
        Bitmap inMem = cache.get(key);
        if (inMem != null && !inMem.isRecycled()) return inMem;

        Bitmap decoded = decodeFileSampled(cachePath, safeTarget);
        if (decoded != null && !decoded.isRecycled()) {
            cache.put(key, decoded);
        }
        return decoded;
    }

    /**
     * Decodes a crisp 1:1 square RGB_565 bitmap sampling against the image's shortest side
     * so widescreen/landscape embedded art is never blurry or downsampled prematurely.
     */
    public static Bitmap decodeCachedSquareArtwork(String cachePath, int targetSquarePx) {
        if (cachePath == null || cachePath.isEmpty()) return null;
        int safeTarget = Math.min(Math.max(32, targetSquarePx), AlbumArtMemoryCache.MAX_HD_ART_SIZE_PX);
        String key = KEY_PREFIX_ZUNE_SQ + cachePath + "|" + safeTarget;
        AlbumArtMemoryCache cache = AlbumArtMemoryCache.getInstance();
        Bitmap inMem = cache.get(key);
        if (inMem != null && !inMem.isRecycled()) return inMem;

        Bitmap decoded = cache.decodeSampledSquareFile(cachePath, safeTarget);
        if (decoded != null && !decoded.isRecycled()) {
            cache.put(key, decoded);
        }
        return decoded;
    }

    public static Bitmap decodeFileSampled(String filePath, int targetPx) {
        return AlbumArtMemoryCache.getInstance().decodeSampledFile(
                filePath, Math.min(Math.max(1, targetPx), AlbumArtMemoryCache.MAX_ART_SIZE_PX));
    }

    /**
     * Instant geometric Zune Metro placeholder card generated strictly in memory
     * when no cached cover file exists (zero .opus reads).
     */
    public static Bitmap createGeometricPlaceholder(String albumTitle, String artist, int sizePx) {
        int s = Math.min(Math.max(64, sizePx), AlbumArtMemoryCache.MAX_ART_SIZE_PX);
        String label = (albumTitle != null && !albumTitle.trim().isEmpty())
                ? albumTitle.trim()
                : ((artist != null && !artist.trim().isEmpty()) ? artist.trim() : "Z");
        String initial = label.substring(0, 1).toUpperCase(Locale.US);
        String key = KEY_PREFIX_PLACEHOLDER + initial + "|" + (label.hashCode() & 3) + "|" + s;
        AlbumArtMemoryCache cache = AlbumArtMemoryCache.getInstance();
        Bitmap cached = cache.get(key);
        if (cached != null && !cached.isRecycled()) return cached;

        Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.RGB_565);
        Canvas c = new Canvas(bmp);
        c.drawColor(0xFF141821);

        Paint accent = new Paint(Paint.ANTI_ALIAS_FLAG);
        int variant = Math.abs(label.hashCode()) % 3;
        accent.setColor(variant == 0 ? 0x2600F0FF : (variant == 1 ? 0x26FF2A6D : 0x2274D78A));
        accent.setStrokeWidth(Math.max(2f, s * 0.06f));
        c.drawLine(0f, s * 0.72f, s * 0.72f, 0f, accent);
        c.drawLine(s * 0.28f, s, s, s * 0.28f, accent);

        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(Math.max(1.5f, s * 0.015f));
        ring.setColor(variant == 1 ? 0xAAFF2A6D : 0xAA00F0FF);
        c.drawCircle(s * 0.5f, s * 0.5f, s * 0.27f, ring);

        Paint glyph = new Paint(Paint.ANTI_ALIAS_FLAG);
        glyph.setColor(0xFFE2E8F0);
        glyph.setTextAlign(Paint.Align.CENTER);
        glyph.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        glyph.setTextSize(s * 0.26f);
        float textY = s * 0.5f - (glyph.descent() + glyph.ascent()) * 0.5f;
        c.drawText(initial, s * 0.5f, textY, glyph);

        Paint border = new Paint();
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(Math.max(1f, s * 0.012f));
        border.setColor(0x33FFFFFF);
        c.drawRect(0.5f, 0.5f, s - 0.5f, s - 0.5f, border);

        cache.put(key, bmp);
        return bmp;
    }

    private static byte[] extractRawArtworkBytes(String audioPath) {
        try {
            File file = new File(audioPath);
            if (!file.isFile()) return null;

            byte[] bytes = null;
            if (audioPath.toLowerCase(Locale.US).endsWith(".opus")) {
                bytes = OpusDecoder.extractPicture(audioPath);
                if (bytes == null) {
                    String cover = OpusDecoder.getTagFromFile(audioPath, "COVERART");
                    if (cover != null && !cover.trim().isEmpty()) {
                        try {
                            bytes = android.util.Base64.decode(cover.trim(), android.util.Base64.DEFAULT);
                        } catch (Throwable ignored) {}
                    }
                }
                if (bytes != null) {
                    bytes = sanitizeImageBytes(bytes);
                }
            } else {
                MediaMetadataRetriever retriever = null;
                try {
                    retriever = new MediaMetadataRetriever();
                    retriever.setDataSource(audioPath);
                    bytes = retriever.getEmbeddedPicture();
                } catch (Throwable ignored) {
                } finally {
                    if (retriever != null) {
                        try { retriever.release(); } catch (Throwable ignored) {}
                    }
                }
            }

            if (bytes != null && bytes.length > 0) {
                return bytes;
            }

            File sibling = findSiblingFolderCover(file.getParentFile());
            if (sibling != null) {
                return readFileBytes(sibling);
            }
        } catch (Throwable t) {
            Log.w(TAG, "Artwork sync extract failed for " + audioPath + ": " + t.getMessage());
        }
        return null;
    }

    private static File findExistingHashFile(File cacheDir, String hash) {
        if (cacheDir == null || hash == null || !cacheDir.isDirectory()) return null;
        for (int i = 0; i < EXTENSIONS.length; i++) {
            File candidate = new File(cacheDir, hash + EXTENSIONS[i]);
            if (candidate.isFile() && candidate.length() > 0) {
                return candidate;
            }
        }
        return null;
    }

    private static File findSiblingFolderCover(File dir) {
        if (dir == null || !dir.isDirectory()) return null;
        String dirPath = dir.getAbsolutePath();
        String cached = sFolderCoverCache.get(dirPath);
        if (cached != null) {
            return cached.isEmpty() ? null : new File(cached);
        }
        File[] files = dir.listFiles();
        if (files == null) {
            sFolderCoverCache.put(dirPath, NO_FOLDER_COVER);
            return null;
        }
        for (int n = 0; n < FOLDER_COVER_NAMES.length; n++) {
            String targetName = FOLDER_COVER_NAMES[n];
            for (int i = 0; i < files.length; i++) {
                File f = files[i];
                if (f != null && f.isFile() && f.length() > 0 && targetName.equalsIgnoreCase(f.getName())) {
                    sFolderCoverCache.put(dirPath, f.getAbsolutePath());
                    return f;
                }
            }
        }
        sFolderCoverCache.put(dirPath, NO_FOLDER_COVER);
        return null;
    }

    private static byte[] readFileBytes(File file) {
        if (file == null || !file.isFile() || file.length() <= 0 || file.length() > MAX_FOLDER_COVER_BYTES) {
            return null;
        }
        FileInputStream fis = null;
        try {
            fis = new FileInputStream(file);
            ByteArrayOutputStream bos = new ByteArrayOutputStream((int) file.length());
            byte[] buf = new byte[8192];
            int read;
            while ((read = fis.read(buf)) != -1) {
                bos.write(buf, 0, read);
            }
            return bos.toByteArray();
        } catch (Throwable t) {
            return null;
        } finally {
            if (fis != null) {
                try { fis.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static String detectExtension(byte[] data) {
        if (data != null && data.length >= 4) {
            if ((data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF) {
                return ".jpg";
            }
            if ((data[0] & 0xFF) == 0x89 && (data[1] & 0xFF) == 0x50
                    && (data[2] & 0xFF) == 0x4E && (data[3] & 0xFF) == 0x47) {
                return ".png";
            }
        }
        return ".img";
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

    private static String md5Hex(String input) {
        try {
            byte[] digest = MessageDigest.getInstance("MD5").digest((input == null ? "" : input).getBytes("UTF-8"));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (int i = 0; i < digest.length; i++) {
                hex.append(String.format(Locale.US, "%02x", digest[i] & 0xff));
            }
            return hex.toString();
        } catch (Throwable t) {
            return Integer.toHexString(input == null ? 0 : input.hashCode());
        }
    }
}
