package com.edisound.player.ui;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.edisound.player.utils.CrashLogWriter;

import java.io.File;

/**
 * Dedicated crash diagnostic screen running in :crash process so uncaught exceptions
 * are shown to the user with full stack trace and auto-saved to Download as .txt.
 */
public class CrashActivity extends Activity {

    public static final String EXTRA_STACK_TRACE = "extra_stack_trace";
    public static final String EXTRA_LOG_PATH = "extra_log_path";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String trace = getIntent() != null ? getIntent().getStringExtra(EXTRA_STACK_TRACE) : null;
        if (trace == null || trace.trim().isEmpty()) {
            trace = "Unknown fatal error (empty stack trace)";
        }
        final String finalTrace = trace;

        String savedPath = getIntent() != null ? getIntent().getStringExtra(EXTRA_LOG_PATH) : null;
        if (savedPath == null || savedPath.trim().isEmpty()) {
            File savedFile = CrashLogWriter.writeRawTraceLog(this, finalTrace);
            if (savedFile != null) {
                savedPath = savedFile.getAbsolutePath();
            }
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0F172A);
        int pad = dp(14);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("EdiSound Crash Report (Debug)");
        title.setTextColor(0xFFF87171);
        title.setTextSize(15f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView logPathView = new TextView(this);
        if (savedPath != null && !savedPath.trim().isEmpty()) {
            logPathView.setText("Log tersimpan:\n" + savedPath);
            logPathView.setTextColor(0xFF4ADE80);
        } else {
            logPathView.setText("Gagal menyimpan log ke folder Download.");
            logPathView.setTextColor(0xFFFBBF24);
        }
        logPathView.setTextSize(10.5f);
        logPathView.setTypeface(Typeface.MONOSPACE);
        logPathView.setPadding(0, dp(4), 0, dp(4));
        root.addView(logPathView);

        TextView subtitle = new TextView(this);
        subtitle.setText("Screenshot or copy this error message for debugging:");
        subtitle.setTextColor(0xFFCBD5E1);
        subtitle.setTextSize(11f);
        subtitle.setPadding(0, dp(4), 0, dp(10));
        root.addView(subtitle);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF1E293B);
        TextView traceView = new TextView(this);
        traceView.setText(finalTrace);
        traceView.setTextColor(0xFFF8FAFC);
        traceView.setTextSize(10.5f);
        traceView.setTypeface(Typeface.MONOSPACE);
        traceView.setPadding(dp(10), dp(10), dp(10), dp(10));
        traceView.setTextIsSelectable(true);
        scroll.addView(traceView);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setPadding(0, dp(10), 0, 0);

        TextView copyBtn = new TextView(this);
        copyBtn.setText("Copy Error");
        copyBtn.setTextColor(0xFF0F172A);
        copyBtn.setTextSize(12f);
        copyBtn.setTypeface(Typeface.DEFAULT_BOLD);
        copyBtn.setGravity(Gravity.CENTER);
        copyBtn.setBackgroundColor(0xFFE2E8F0);
        copyBtn.setPadding(dp(12), dp(10), dp(12), dp(10));
        copyBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("EdiSound Crash", finalTrace));
                        Toast.makeText(CrashActivity.this, "Error copied to clipboard", Toast.LENGTH_SHORT).show();
                    }
                } catch (Throwable ignored) {}
            }
        });
        LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        copyLp.rightMargin = dp(8);
        btnRow.addView(copyBtn, copyLp);

        TextView restartBtn = new TextView(this);
        restartBtn.setText("Restart App");
        restartBtn.setTextColor(0xFFFFFFFF);
        restartBtn.setTextSize(12f);
        restartBtn.setTypeface(Typeface.DEFAULT_BOLD);
        restartBtn.setGravity(Gravity.CENTER);
        restartBtn.setBackgroundColor(0xFF16A34A);
        restartBtn.setPadding(dp(12), dp(10), dp(12), dp(10));
        restartBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    File crashFile = new File(getFilesDir(), "crash-last.txt");
                    if (crashFile.exists()) crashFile.delete();
                } catch (Throwable ignored) {}
                Intent intent = new Intent(CrashActivity.this, MainActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }
        });
        btnRow.addView(restartBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        root.addView(btnRow);
        setContentView(root);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
