package com.edisound.player.ui.widget;

import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.app.Dialog;
import android.view.Window;
import android.view.ViewGroup;
import android.view.View;
import android.widget.TextView;

import com.edisound.player.R;

/** Applies the EdiSound modal treatment to legacy-device compatible dialogs. */
public final class DialogStyler {
    private DialogStyler() {}

    public static void apply(final Dialog dialog, final Context context) {
        if (dialog == null || context == null) return;
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        // Apply again after show: legacy Android otherwise restores its narrow default width.
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface ignored) {
                sizeWindow(dialog, context);
            }
        });
        sizeWindow(dialog, context);
        int actionColor = context.getResources().getColor(R.color.accent_emerald_bright);
        styleButton((TextView) dialog.findViewById(R.id.btn_dialog_ok), actionColor);
        styleButton((TextView) dialog.findViewById(R.id.btn_dialog_cancel), actionColor);
    }

    public static void sizeWindow(final Dialog dialog, Context context) {
        if (dialog == null || context == null || dialog.getWindow() == null) return;
        Window window = dialog.getWindow();
        final int width = (int) (context.getResources().getDisplayMetrics().widthPixels * 0.82f);
        final int maxHeight = (int) (context.getResources().getDisplayMetrics().heightPixels * 0.68f);
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        final View decor = window.getDecorView();
        decor.post(new Runnable() {
            @Override public void run() {
                if (decor.getMeasuredHeight() > maxHeight) {
                    Window currentWindow = dialog.getWindow();
                    if (currentWindow != null) currentWindow.setLayout(width, maxHeight);
                }
            }
        });
    }

    private static void styleButton(TextView button, int color) {
        if (button != null) button.setTextColor(color);
    }
}
