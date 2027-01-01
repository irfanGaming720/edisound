package com.edisound.player.utils;

import android.content.Context;
import android.os.Build;
import android.os.Environment;
import android.util.Log;

import com.edisound.player.BuildConfig;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Exports unhandled crash/error logs to the device Download directory as:
 * "error log yyyy-MM-dd HH-mm-ss EdiSound.txt"
 */
public final class CrashLogWriter {

    private static final String TAG = "CrashLogWriter";

    private CrashLogWriter() {
    }

    public static String buildHeader(Context context, String threadName) {
        String timestamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
        StringBuilder sb = new StringBuilder();
        sb.append("=== EdiSound Error Log ===\n");
        sb.append("App: EdiSound ").append(BuildConfig.VERSION_NAME)
                .append(" (versionCode ").append(BuildConfig.VERSION_CODE).append(")\n");
        sb.append("Timestamp: ").append(timestamp).append('\n');
        sb.append("Device: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n');
        sb.append("Android: ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("Thread: ").append(threadName == null ? "unknown" : threadName).append('\n');
        sb.append("==========================\n\n");
        return sb.toString();
    }

    public static File writeCrashLog(Context context, Thread thread, Throwable error) {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        pw.print(buildHeader(context, thread == null ? "unknown" : thread.getName()));
        if (error != null) {
            error.printStackTrace(pw);
        } else {
            pw.println("Throwable was null");
        }
        pw.flush();
        return writeRawTraceLog(context, sw.toString());
    }

    public static File writeRawTraceLog(Context context, String traceContent) {
        if (traceContent == null || traceContent.trim().isEmpty()) return null;
        String fileStamp = new SimpleDateFormat("yyyy-MM-dd HH-mm-ss", Locale.US).format(new Date());
        String fileName = "error log " + fileStamp + " EdiSound.txt";

        File dir = resolveDownloadDirectory(context);
        if (dir == null) return null;

        File target = new File(dir, fileName);
        PrintWriter writer = null;
        try {
            writer = new PrintWriter(new FileWriter(target, false));
            writer.print(traceContent);
            writer.flush();
            return target;
        } catch (Throwable t) {
            Log.e(TAG, "Failed writing crash log to Download, trying app filesDir", t);
            if (context != null && !dir.equals(context.getFilesDir())) {
                File fallback = new File(context.getFilesDir(), fileName);
                PrintWriter fallbackWriter = null;
                try {
                    fallbackWriter = new PrintWriter(new FileWriter(fallback, false));
                    fallbackWriter.print(traceContent);
                    fallbackWriter.flush();
                    return fallback;
                } catch (Throwable ignored) {
                } finally {
                    if (fallbackWriter != null) {
                        try { fallbackWriter.close(); } catch (Throwable ignored) {}
                    }
                }
            }
            return null;
        } finally {
            if (writer != null) {
                try { writer.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static File resolveDownloadDirectory(Context context) {
        try {
            String state = Environment.getExternalStorageState();
            if (Environment.MEDIA_MOUNTED.equals(state)) {
                File downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                if (downloads != null && (downloads.exists() || downloads.mkdirs()) && downloads.canWrite()) {
                    return downloads;
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "Download directory unavailable: " + t.getMessage());
        }
        return context != null ? context.getFilesDir() : null;
    }
}
