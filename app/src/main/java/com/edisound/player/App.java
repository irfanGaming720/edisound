package com.edisound.player;

import android.app.Application;
import android.content.ComponentCallbacks2;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import com.edisound.player.skins.turntable.MarketAssetsData;
import com.edisound.player.ui.CrashActivity;
import com.edisound.player.utils.AlbumArtHelper;
import com.edisound.player.utils.AlbumArtMemoryCache;
import com.edisound.player.utils.CrashLogWriter;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * EdiSound Application class.
 * Initializes global context and app-wide state.
 */
public class App extends Application {

    public static final String PREF_CRASH = "edisound_crash_prefs";
    public static final String KEY_HAS_PENDING_CRASH = "has_pending_crash";
    public static final String CRASH_FILE_NAME = "last_crash.txt";

    private static App sInstance;

    public static String writeCrashReportSync(Context ctx, String sourceLabel, Throwable error) {
        if (ctx == null) return "";
        String fullTrace = "";
        try {
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            pw.print(CrashLogWriter.buildHeader(ctx, sourceLabel == null ? "unknown" : sourceLabel));
            if (error != null) {
                error.printStackTrace(pw);
            }
            pw.flush();
            fullTrace = sw.toString();

            File savedLog = CrashLogWriter.writeRawTraceLog(ctx, fullTrace);

            StringBuilder report = new StringBuilder();
            if (savedLog != null) {
                report.append("Saved to: ").append(savedLog.getAbsolutePath()).append("\n\n");
            }
            report.append(fullTrace);
            String finalContent = report.toString();

            writeFileSync(new File(ctx.getFilesDir(), CRASH_FILE_NAME), finalContent);
            writeFileSync(new File(ctx.getFilesDir(), "crash-last.txt"), finalContent);

            try {
                File extDir = ctx.getExternalFilesDir(null);
                if (extDir != null) {
                    writeFileSync(new File(extDir, CRASH_FILE_NAME), finalContent);
                }
            } catch (Throwable ignored) {}

            ctx.getSharedPreferences(PREF_CRASH, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_HAS_PENDING_CRASH, true)
                    .commit();
        } catch (Throwable loggingFailure) {
            Log.e("EdiSoundCrash", "Failed to save crash report", loggingFailure);
            fullTrace = String.valueOf(error);
        }
        return fullTrace;
    }

    public static void recordCaughtCrash(Context ctx, String sourceLabel, Throwable error) {
        Log.e("EdiSoundCrash", "Caught fatal error in " + sourceLabel, error);
        writeCrashReportSync(ctx, sourceLabel, error);
    }

    private static void writeFileSync(File target, String content) {
        if (target == null) return;
        PrintWriter writer = null;
        try {
            writer = new PrintWriter(new FileWriter(target, false));
            writer.print(content);
            writer.flush();
        } catch (Throwable ignored) {
        } finally {
            if (writer != null) {
                try { writer.close(); } catch (Throwable ignored) {}
            }
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        sInstance = this;
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override public void uncaughtException(Thread thread, Throwable error) {
                String threadName = (thread == null ? "unknown" : thread.getName());
                String fullTrace = writeCrashReportSync(getApplicationContext(), threadName, error);
                Log.e("EdiSoundCrash", "Uncaught application exception saved", error);

                try {
                    Intent crashIntent = new Intent(getApplicationContext(), CrashActivity.class);
                    crashIntent.putExtra(CrashActivity.EXTRA_STACK_TRACE, fullTrace);
                    crashIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(crashIntent);
                    android.os.Process.killProcess(android.os.Process.myPid());
                    System.exit(10);
                    return;
                } catch (Throwable launchFailure) {
                    Log.e("EdiSoundCrash", "Failed to launch CrashActivity", launchFailure);
                }

                if (previous != null) previous.uncaughtException(thread, error);
                else {
                    android.os.Process.killProcess(android.os.Process.myPid());
                    System.exit(10);
                }
            }
        });
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        AlbumArtMemoryCache.getInstance().trimMemory(level);
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
                || level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            AlbumArtHelper helper = AlbumArtHelper.getInstance(this);
            if (helper != null) helper.clearTransientCaches();
            MarketAssetsData.clearIconCache();
        }
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        AlbumArtMemoryCache.getInstance().evictAll();
        AlbumArtHelper helper = AlbumArtHelper.getInstance(this);
        if (helper != null) helper.clearTransientCaches();
        MarketAssetsData.clearIconCache();
    }

    public static App getInstance() {
        return sInstance;
    }

    public static Context getAppContext() {
        return sInstance.getApplicationContext();
    }
}
