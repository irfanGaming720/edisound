package com.edisound.player.engine;

import android.os.ParcelFileDescriptor;
import android.util.Base64;
import android.util.Log;

import com.edisound.player.model.OpusMetadata;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * JNI Bridge to native libopus / libopusfile C library.
 * Decodes Ogg Opus files to raw 16-bit PCM for AudioTrack playback.
 * Supports File Descriptor passing to circumvent BlackBerry 10 sandbox filesystem barriers.
 */
public class OpusDecoder {
    private static final String TAG = "OpusDecoder";
    private static final Object sNativeLock = new Object();
    private static boolean sNativeLoaded = false;

    static {
        try {
            System.loadLibrary("opus_edisound");
            sNativeLoaded = true;
            Log.i(TAG, "Native libopus_edisound loaded successfully.");
        } catch (UnsatisfiedLinkError e) {
            Log.w(TAG, "libopus_edisound.so not found or failed to load: " + e.getMessage());
            sNativeLoaded = false;
        }
    }

    public static boolean isNativeLoaded() {
        return sNativeLoaded;
    }

    private long mNativeHandle = 0;
    private int mSampleRate = 48000;
    private int mChannels = 2;
    private long mTotalSamples = 0;

    /**
     * Opens an Opus stream using a raw POSIX file descriptor and length.
     * Essential for BlackBerry 10 Android Runtime sandbox compatibility.
     */
    public boolean openFd(int rawFd, long offset, long length) {
        if (!sNativeLoaded) {
            Log.e(TAG, "Cannot open Opus file: native decoder library not loaded.");
            return false;
        }
        close();
        mNativeHandle = nativeOpenFd(rawFd, offset, length);
        if (mNativeHandle != 0) {
            mSampleRate = nativeGetSampleRate(mNativeHandle);
            mChannels = nativeGetChannels(mNativeHandle);
            mTotalSamples = nativeGetTotalSamples(mNativeHandle);
            Log.i(TAG, "OpusDecoder opened via FD " + rawFd + " [SampleRate=" + mSampleRate +
                    ", Channels=" + mChannels + ", TotalSamples=" + mTotalSamples +
                    ", DurationMs=" + getDurationMs() + "]");
            return true;
        }
        Log.e(TAG, "nativeOpenFd returned 0 for rawFd=" + rawFd);
        return false;
    }

    /**
     * Legacy open by file path string (fallback).
     */
    public boolean open(String filePath) {
        if (!sNativeLoaded) {
            Log.e(TAG, "Cannot open Opus file: native decoder library not loaded.");
            return false;
        }
        close();
        mNativeHandle = nativeOpen(filePath);
        if (mNativeHandle != 0) {
            mSampleRate = nativeGetSampleRate(mNativeHandle);
            mChannels = nativeGetChannels(mNativeHandle);
            mTotalSamples = nativeGetTotalSamples(mNativeHandle);
            Log.i(TAG, "OpusDecoder opened via Path: " + filePath + " [DurationMs=" + getDurationMs() + "]");
            return true;
        }
        return false;
    }

    public int read(short[] pcmBuffer, int maxSamples) {
        if (mNativeHandle == 0) return -1;
        return nativeRead(mNativeHandle, pcmBuffer, maxSamples);
    }

    public boolean seek(long sampleOffset) {
        if (mNativeHandle == 0) return false;
        return nativeSeek(mNativeHandle, sampleOffset) == 0;
    }

    public void close() {
        if (mNativeHandle != 0) {
            nativeClose(mNativeHandle);
            mNativeHandle = 0;
        }
    }

    public int getSampleRate() { return mSampleRate; }
    public int getChannels() { return mChannels; }
    public long getTotalSamples() { return mTotalSamples; }

    public long getDurationMs() {
        if (mSampleRate <= 0) return 0;
        return (mTotalSamples * 1000) / mSampleRate;
    }

    public String getTag(String tagName) {
        if (mNativeHandle == 0 || tagName == null) return null;
        return nativeGetTag(mNativeHandle, tagName);
    }

    public byte[] getPicture() {
        if (mNativeHandle == 0) return null;
        return nativeGetPicture(mNativeHandle);
    }

    /**
     * Fast-pass metadata and duration extraction for directory scanning.
     * ONLY extracts Vorbis comments (TITLE, ARTIST, ALBUM) from initial Ogg header pages.
     * Does NOT call op_pcm_total or parse picture bytes. Runs in sub-milliseconds with zero leaks.
     */
    public static OpusMetadata extractFastMetadata(File file) {
        if (!sNativeLoaded || file == null || !file.exists()) {
            return null;
        }
        ParcelFileDescriptor pfd = null;
        try {
            pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
            if (pfd != null) {
                int rawFd = pfd.getFd();
                long fileLength = file.length();
                synchronized (sNativeLock) {
                    return nativeExtractFastMetadataFd(rawFd, 0, fileLength);
                }
            }
        } catch (Throwable t) {
            Log.e(TAG, "extractFastMetadata failed for " + file.getAbsolutePath() + ": " + t.getMessage());
        } finally {
            if (pfd != null) {
                try {
                    pfd.close();
                } catch (Exception ignored) {}
            }
        }
        return null;
    }

    public static OpusMetadata extractFastMetadata(String filePath) {
        if (filePath == null) return null;
        return extractFastMetadata(new File(filePath));
    }

    /**
     * Extracts embedded picture bytes on-demand.
     * Decodes Base64 from METADATA_BLOCK_PICTURE, unmarshals the FLAC Picture Structure
     * (32+ byte header: pictureType, mime, desc, dims, dataLength, pureImageBytes),
     * verifies JPEG / PNG magic bytes, and returns pure image bytes.
     */
    public static byte[] extractPicture(File file) {
        if (file == null || !file.exists()) return null;
        return extractPicture(file.getAbsolutePath());
    }

    public static byte[] extractPicture(String filePath) {
        if (!sNativeLoaded || filePath == null) return null;
        File file = new File(filePath);
        if (!file.exists()) return null;

        // 1. Try native extractor first (fast C path)
        byte[] pureBytes = null;
        ParcelFileDescriptor pfd = null;
        try {
            pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
            if (pfd != null) {
                synchronized (sNativeLock) {
                    pureBytes = nativeExtractPictureFd(pfd.getFd(), 0, file.length());
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "nativeExtractPictureFd error: " + t.getMessage());
        } finally {
            if (pfd != null) {
                try { pfd.close(); } catch (Exception ignored) {}
            }
        }

        if (pureBytes != null && isValidImage(pureBytes)) {
            return pureBytes;
        }

        // 2. Direct Java FLAC picture block parser from METADATA_BLOCK_PICTURE tag
        String picBase64 = getTagFromFile(filePath, "METADATA_BLOCK_PICTURE");
        if (picBase64 != null && !picBase64.trim().isEmpty()) {
            byte[] unpacked = parseFlacPictureTag(picBase64.trim());
            if (unpacked != null && isValidImage(unpacked)) {
                Log.i(TAG, "Successfully unpacked FLAC picture block for " + filePath + " (" + unpacked.length + " bytes)");
                return unpacked;
            }
        }

        // 3. Fallback: Check COVERART tag (direct raw image base64, common in foobar2000/Vorbis)
        String coverBase64 = getTagFromFile(filePath, "COVERART");
        if (coverBase64 != null && !coverBase64.trim().isEmpty()) {
            try {
                byte[] raw = Base64.decode(coverBase64.trim(), Base64.DEFAULT);
                if (raw != null && isValidImage(raw)) {
                    Log.i(TAG, "Successfully parsed COVERART tag for " + filePath + " (" + raw.length + " bytes)");
                    return raw;
                }
            } catch (Exception ignored) {}
        }

        return null;
    }

    /**
     * Unpacks the FLAC Picture Structure according to spec:
     * - 4 bytes: picture type (big endian)
     * - 4 bytes: mime length
     * - N bytes: mime string
     * - 4 bytes: desc length
     * - M bytes: desc string
     * - 16 bytes: width (4), height (4), color depth (4), colors used (4)
     * - 4 bytes: picture data length (L)
     * - L bytes: PURE IMAGE BYTES (JPEG or PNG)
     */
    public static byte[] parseFlacPictureTag(String base64String) {
        if (base64String == null) return null;
        try {
            String clean = base64String.trim();
            int eqIdx = clean.indexOf('=');
            if (eqIdx >= 0 && clean.substring(0, eqIdx).trim().equalsIgnoreCase("METADATA_BLOCK_PICTURE")) {
                clean = clean.substring(eqIdx + 1).trim();
            }

            byte[] data = Base64.decode(clean, Base64.DEFAULT);
            if (data == null || data.length < 32) return null;

            ByteBuffer buffer = ByteBuffer.wrap(data);
            buffer.order(ByteOrder.BIG_ENDIAN);

            int pictureType = buffer.getInt(); // 4 bytes: picture type
            int mimeLength = buffer.getInt();  // 4 bytes: mime type length
            if (mimeLength < 0 || mimeLength > buffer.remaining()) return null;
            buffer.position(buffer.position() + mimeLength); // Skip MIME string

            int descLength = buffer.getInt();  // 4 bytes: description length
            if (descLength < 0 || descLength > buffer.remaining()) return null;
            buffer.position(buffer.position() + descLength); // Skip description string

            buffer.getInt(); // width (4 bytes)
            buffer.getInt(); // height (4 bytes)
            buffer.getInt(); // color depth (4 bytes)
            buffer.getInt(); // colors used (4 bytes)

            int pictureDataLength = buffer.getInt(); // 4 bytes: actual image byte length!
            if (pictureDataLength <= 0 || pictureDataLength > buffer.remaining()) {
                pictureDataLength = buffer.remaining();
            }

            byte[] imageBytes = new byte[pictureDataLength];
            buffer.get(imageBytes);

            return imageBytes;
        } catch (Throwable t) {
            Log.e(TAG, "parseFlacPictureTag failed: " + t.getMessage());
            return null;
        }
    }

    /**
     * Verifies JPEG (FF D8) or PNG (89 50) magic bytes.
     */
    public static boolean isValidImage(byte[] imageBytes) {
        if (imageBytes == null || imageBytes.length < 4) return false;
        // Format JPEG: imageBytes[0] == (byte)0xFF && imageBytes[1] == (byte)0xD8
        boolean isJpeg = (imageBytes[0] == (byte) 0xFF && imageBytes[1] == (byte) 0xD8);
        // Format PNG: imageBytes[0] == (byte)0x89 && imageBytes[1] == (byte)0x50
        boolean isPng = (imageBytes[0] == (byte) 0x89 && imageBytes[1] == (byte) 0x50);
        return isJpeg || isPng;
    }

    /**
     * Reads a specific Vorbis comment tag directly from a file descriptor stream.
     */
    public static String getTagFromFile(String filePath, String tagName) {
        if (!sNativeLoaded || filePath == null || tagName == null) return null;
        File file = new File(filePath);
        if (!file.exists()) return null;
        ParcelFileDescriptor pfd = null;
        try {
            pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
            if (pfd != null) {
                int rawFd = pfd.getFd();
                long fileLength = file.length();
                synchronized (sNativeLock) {
                    return nativeGetTagFd(rawFd, 0, fileLength, tagName);
                }
            }
        } catch (Throwable t) {
            Log.e(TAG, "getTagFromFile failed for " + filePath + ": " + t.getMessage());
        } finally {
            if (pfd != null) {
                try {
                    pfd.close();
                } catch (Exception ignored) {}
            }
        }
        return null;
    }

    public static OpusMetadata extractMetadata(File file) {
        if (!sNativeLoaded || file == null || !file.exists()) {
            return null;
        }
        ParcelFileDescriptor pfd = null;
        try {
            pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
            if (pfd != null) {
                int rawFd = pfd.getFd();
                long fileLength = file.length();
                synchronized (sNativeLock) {
                    return nativeExtractMetadataFd(rawFd, 0, fileLength);
                }
            }
        } catch (Throwable t) {
            Log.e(TAG, "extractMetadata failed for " + file.getAbsolutePath() + ": " + t.getMessage());
        } finally {
            if (pfd != null) {
                try {
                    pfd.close();
                } catch (Exception ignored) {}
            }
        }
        return null;
    }

    public static OpusMetadata extractMetadata(String filePath) {
        if (filePath == null) return null;
        return extractMetadata(new File(filePath));
    }

    // Native JNI functions
    private native long nativeOpenFd(int fd, long offset, long length);
    private native long nativeOpen(String filePath);
    private native int nativeRead(long handle, short[] buffer, int maxSamples);
    private native int nativeSeek(long handle, long sampleOffset);
    private native long nativeGetTotalSamples(long handle);
    private native int nativeGetChannels(long handle);
    private native int nativeGetSampleRate(long handle);
    private native String nativeGetTag(long handle, String tagName);
    private native byte[] nativeGetPicture(long handle);
    private native void nativeClose(long handle);

    private static native OpusMetadata nativeExtractFastMetadataFd(int fd, long offset, long length);
    private static native byte[] nativeExtractPictureFd(int fd, long offset, long length);
    private static native String nativeGetTagFd(int fd, long offset, long length, String tagName);
    private static native OpusMetadata nativeExtractMetadataFd(int fd, long offset, long length);
}
