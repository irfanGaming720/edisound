package com.edisound.player.ui.widget;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Small API-18-safe lock mark used for unavailable skin choices. */
public class LockMarkDrawable extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public LockMarkDrawable(int color) {
        paint.setColor(color);
        paint.setStrokeWidth(1.6f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override public void draw(Canvas canvas) {
        RectF bounds = new RectF(getBounds());
        float scale = Math.min(bounds.width(), bounds.height()) / 16f;
        canvas.save();
        canvas.translate(bounds.left + (bounds.width() - 16f * scale) / 2f,
                bounds.top + (bounds.height() - 16f * scale) / 2f);
        canvas.scale(scale, scale);
        paint.setStyle(Paint.Style.STROKE);
        Path shackle = new Path();
        shackle.moveTo(4.5f, 7f);
        shackle.lineTo(4.5f, 5f);
        shackle.cubicTo(4.5f, 1.4f, 11.5f, 1.4f, 11.5f, 5f);
        shackle.lineTo(11.5f, 7f);
        canvas.drawPath(shackle, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(new RectF(2.5f, 6f, 13.5f, 15f), 1.5f, 1.5f, paint);
        canvas.restore();
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter colorFilter) { paint.setColorFilter(colorFilter); invalidateSelf(); }
    @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    @Override public int getIntrinsicWidth() { return 16; }
    @Override public int getIntrinsicHeight() { return 16; }
}
