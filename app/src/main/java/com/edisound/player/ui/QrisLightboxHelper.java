package com.edisound.player.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.DisplayMetrics;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import com.edisound.player.R;

public class QrisLightboxHelper {

    public static void show(Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        final Dialog dialog = new Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen);
        dialog.setContentView(R.layout.dialog_qris_zoom);

        DisplayMetrics dm = activity.getResources().getDisplayMetrics();
        final int targetW = (int) (dm.widthPixels * 0.70f);
        final int targetH = (int) (dm.heightPixels * 0.70f);

        FrameLayout whiteFrame = (FrameLayout) dialog.findViewById(R.id.frame_qris_white);
        if (whiteFrame != null) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) whiteFrame.getLayoutParams();
            lp.width = targetW;
            lp.height = targetH;
            whiteFrame.setLayoutParams(lp);
            whiteFrame.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    // Consumed inside white QRIS image
                }
            });
        }

        final ImageView ivZoom = (ImageView) dialog.findViewById(R.id.img_qris_zoomed);
        final Bitmap zoomBitmap = decodeSampledBitmap(activity.getResources(), R.drawable.qris_support, Math.min(600, targetW), Math.min(600, targetH));
        if (ivZoom != null && zoomBitmap != null) {
            ivZoom.setImageBitmap(zoomBitmap);
        }

        View root = dialog.findViewById(R.id.layout_lightbox_root);
        if (root != null) {
            root.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                }
            });
        }

        dialog.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(DialogInterface d, int keyCode, KeyEvent event) {
                boolean dismissKey = keyCode == KeyEvent.KEYCODE_SPACE
                        || keyCode == KeyEvent.KEYCODE_ENTER
                        || keyCode == KeyEvent.KEYCODE_BACK
                        || com.edisound.player.skins.zune.QwertyRotaryDecoder.isBackOrDeleteKey(event);
                if (dismissKey) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                        dialog.dismiss();
                    }
                    return true;
                }
                return false;
            }
        });

        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                if (ivZoom != null) {
                    ivZoom.setImageDrawable(null);
                }
                if (zoomBitmap != null && !zoomBitmap.isRecycled()) {
                    zoomBitmap.recycle();
                }
            }
        });

        dialog.show();
    }

    public static Bitmap decodeSampledBitmap(android.content.res.Resources res, int resId, int reqWidth, int reqHeight) {
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeResource(res, resId, options);

            int inSampleSize = 1;
            if (options.outHeight > reqHeight || options.outWidth > reqWidth) {
                final int halfHeight = options.outHeight / 2;
                final int halfWidth = options.outWidth / 2;
                while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                    inSampleSize *= 2;
                }
            }

            options.inSampleSize = Math.max(1, inSampleSize);
            options.inJustDecodeBounds = false;
            options.inPreferredConfig = Bitmap.Config.RGB_565;
            options.inPurgeable = true;
            return BitmapFactory.decodeResource(res, resId, options);
        } catch (Throwable t) {
            return null;
        }
    }
}
