package com.edisound.player.skins.zune;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Persistent photo gallery & wallpaper store for Zune 3D skin.
 * Stores downsampled (max 1024px) JPEG copies inside app private storage
 * so Dalvik 64MB heap never runs out of memory.
 */
public class ZunePhotoStore {

    private static final String TAG = "ZunePhotoStore";
    private static final String PREFS_NAME = "zune_photo_store";
    private static final String KEY_FILES = "photo_files";
    private static final String KEY_SHUFFLE = "wallpaper_shuffle";
    private static final String KEY_SELECTED_IDX = "wallpaper_selected_idx";

    private final Context mContext;
    private final SharedPreferences mPrefs;
    private final File mPhotoDir;
    private final List<String> mFileNames = new ArrayList<String>();

    public ZunePhotoStore(Context context) {
        mContext = context.getApplicationContext();
        mPrefs = mContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        mPhotoDir = new File(mContext.getFilesDir(), "zune_photos");
        if (!mPhotoDir.exists()) {
            mPhotoDir.mkdirs();
        }
        reload();
    }

    public synchronized void reload() {
        mFileNames.clear();
        String raw = mPrefs.getString(KEY_FILES, "");
        if (raw != null && !raw.trim().isEmpty()) {
            String[] parts = raw.split("\\|");
            for (int i = 0; i < parts.length; i++) {
                String name = parts[i].trim();
                if (!name.isEmpty()) {
                    File f = new File(mPhotoDir, name);
                    if (f.exists() && f.length() > 0) {
                        mFileNames.add(name);
                    }
                }
            }
        }
    }

    private synchronized void persist() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < mFileNames.size(); i++) {
            if (i > 0) sb.append('|');
            sb.append(mFileNames.get(i));
        }
        mPrefs.edit().putString(KEY_FILES, sb.toString()).commit();
    }

    public synchronized int getPhotoCount() {
        return mFileNames.size();
    }

    public synchronized List<File> getPhotoFiles() {
        List<File> out = new ArrayList<File>();
        for (int i = 0; i < mFileNames.size(); i++) {
            out.add(new File(mPhotoDir, mFileNames.get(i)));
        }
        return out;
    }

    public boolean isShuffleMode() {
        return mPrefs.getBoolean(KEY_SHUFFLE, true);
    }

    public void setShuffleMode(boolean shuffle) {
        mPrefs.edit().putBoolean(KEY_SHUFFLE, shuffle).commit();
    }

    public int getSelectedIndex() {
        int count = getPhotoCount();
        if (count <= 0) return 0;
        int idx = mPrefs.getInt(KEY_SELECTED_IDX, 0);
        if (idx < 0 || idx >= count) idx = 0;
        return idx;
    }

    public void setSelectedIndex(int idx) {
        mPrefs.edit().putInt(KEY_SELECTED_IDX, Math.max(0, idx)).commit();
    }

    public synchronized File getCurrentWallpaperFile() {
        if (mFileNames.isEmpty()) return null;
        int idx = getSelectedIndex();
        return new File(mPhotoDir, mFileNames.get(idx));
    }

    public synchronized File advanceShuffleWallpaper() {
        if (mFileNames.isEmpty()) return null;
        if (mFileNames.size() == 1) return new File(mPhotoDir, mFileNames.get(0));
        int next = (getSelectedIndex() + 1) % mFileNames.size();
        setSelectedIndex(next);
        return new File(mPhotoDir, mFileNames.get(next));
    }

    public synchronized boolean deletePhotoAt(int index) {
        if (index < 0 || index >= mFileNames.size()) return false;
        String name = mFileNames.remove(index);
        File f = new File(mPhotoDir, name);
        if (f.exists()) f.delete();
        if (getSelectedIndex() >= mFileNames.size()) {
            setSelectedIndex(0);
        }
        persist();
        return true;
    }

    public synchronized File addPhotoFromUri(Uri uri) {
        if (uri == null) return null;
        InputStream boundsStream = null;
        InputStream decodeStream = null;
        FileOutputStream fos = null;
        try {
            ContentResolver cr = mContext.getContentResolver();
            boundsStream = cr.openInputStream(uri);
            if (boundsStream == null) return null;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(boundsStream, null, opts);
            boundsStream.close();
            boundsStream = null;

            int inSampleSize = 1;
            int maxDim = 960;
            while ((opts.outWidth / inSampleSize) > maxDim || (opts.outHeight / inSampleSize) > maxDim) {
                inSampleSize *= 2;
            }

            BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
            decodeOpts.inSampleSize = inSampleSize;
            decodeOpts.inPreferredConfig = Bitmap.Config.RGB_565;
            decodeStream = cr.openInputStream(uri);
            if (decodeStream == null) return null;
            Bitmap bmp = BitmapFactory.decodeStream(decodeStream, null, decodeOpts);
            decodeStream.close();
            decodeStream = null;
            if (bmp == null) return null;

            String fileName = "zune_wp_" + System.currentTimeMillis() + ".jpg";
            File outFile = new File(mPhotoDir, fileName);
            fos = new FileOutputStream(outFile);
            bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos);
            fos.flush();
            fos.close();
            fos = null;
            bmp.recycle();

            mFileNames.add(fileName);
            setSelectedIndex(mFileNames.size() - 1);
            persist();
            return outFile;
        } catch (Throwable t) {
            Log.e(TAG, "Failed to import Zune photo", t);
            return null;
        } finally {
            try { if (boundsStream != null) boundsStream.close(); } catch (Throwable ignored) {}
            try { if (decodeStream != null) decodeStream.close(); } catch (Throwable ignored) {}
            try { if (fos != null) fos.close(); } catch (Throwable ignored) {}
        }
    }

    public static Bitmap loadBitmapSampled(File file, int maxDim) {
        if (file == null || !file.exists()) return null;
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
            int sample = 1;
            while ((opts.outWidth / sample) > maxDim || (opts.outHeight / sample) > maxDim) {
                sample *= 2;
            }
            BitmapFactory.Options dec = new BitmapFactory.Options();
            dec.inSampleSize = sample;
            dec.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeFile(file.getAbsolutePath(), dec);
        } catch (Throwable t) {
            return null;
        }
    }
}
