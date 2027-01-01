package com.edisound.player.ui.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.util.AttributeSet;
import android.view.View;
import android.widget.ImageView;

import com.edisound.player.R;

public class RoundedArtworkView extends ImageView {
    private final Path clipPath = new Path();
    private final RectF bounds = new RectF();
    private float cornerRadius;

    public RoundedArtworkView(Context context) {
        this(context, null);
    }

    public RoundedArtworkView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public RoundedArtworkView(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        cornerRadius = 19f * getResources().getDisplayMetrics().density;
        try {
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        } catch (Throwable ignored) {
        }
    }

    public void setCornerRadiusDp(float radiusDp) {
        cornerRadius = radiusDp * getResources().getDisplayMetrics().density;
        rebuildClipPath(getWidth(), getHeight());
        invalidate();
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        rebuildClipPath(width, height);
    }

    private void rebuildClipPath(int width, int height) {
        bounds.set(0, 0, width, height);
        clipPath.reset();
        clipPath.addRoundRect(bounds, cornerRadius, cornerRadius, Path.Direction.CW);
    }

    @Override
    public void setImageBitmap(Bitmap bm) {
        if (bm != null && bm.isRecycled()) {
            setImageResource(R.drawable.ic_cover_placeholder);
            return;
        }
        super.setImageBitmap(bm);
    }

    private static boolean hasRecycledBitmap(Drawable d) {
        if (d == null) return false;
        if (d instanceof BitmapDrawable) {
            Bitmap b = ((BitmapDrawable) d).getBitmap();
            return b != null && b.isRecycled();
        }
        if (d instanceof LayerDrawable) {
            LayerDrawable layers = (LayerDrawable) d;
            for (int i = 0; i < layers.getNumberOfLayers(); i++) {
                if (hasRecycledBitmap(layers.getDrawable(i))) return true;
            }
        }
        return false;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (hasRecycledBitmap(getDrawable())) {
            setImageResource(R.drawable.ic_cover_placeholder);
            return;
        }
        if (cornerRadius > 0 && !clipPath.isEmpty()) {
            canvas.save();
            canvas.clipPath(clipPath);
            super.onDraw(canvas);
            canvas.restore();
        } else {
            super.onDraw(canvas);
        }
    }
}
