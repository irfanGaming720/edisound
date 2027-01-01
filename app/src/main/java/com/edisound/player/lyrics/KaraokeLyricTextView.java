package com.edisound.player.lyrics;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.text.Layout;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.animation.LinearInterpolator;
import android.widget.TextView;

/**
 * API 18 compatible karaoke wipe with CJK/Latin syllable-and-word wave physics.
 */
public class KaraokeLyricTextView extends TextView {
    private static final int DEFAULT_COLOR_SWEPT = 0xffffffff;
    private static final int DEFAULT_COLOR_UNSWEPT = 0x668c968e;
    private int mColorSwept = DEFAULT_COLOR_SWEPT;
    private int mColorUnswept = DEFAULT_COLOR_UNSWEPT;
    private boolean karaokeActive;
    private float progress;
    private ValueAnimator waveAnimator;
    private float waveProgress = 1.0f;
    private final float maxDisplacementPx;
    private final float crestAmplitudePx;

    public KaraokeLyricTextView(Context context) {
        super(context);
        float d = context.getResources().getDisplayMetrics().density;
        maxDisplacementPx = 2.8f * d;
        crestAmplitudePx = 1.6f * d;
    }

    public KaraokeLyricTextView(Context context, AttributeSet attrs) {
        super(context, attrs);
        float d = context.getResources().getDisplayMetrics().density;
        maxDisplacementPx = 2.8f * d;
        crestAmplitudePx = 1.6f * d;
    }

    public KaraokeLyricTextView(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        float d = context.getResources().getDisplayMetrics().density;
        maxDisplacementPx = 2.8f * d;
        crestAmplitudePx = 1.6f * d;
    }

    public void setCustomColors(int sweptColor, int unsweptColor) {
        if (mColorSwept != sweptColor || mColorUnswept != unsweptColor) {
            mColorSwept = sweptColor;
            mColorUnswept = unsweptColor;
            if (!karaokeActive) {
                setTextColor(mColorUnswept);
            }
            invalidate();
        }
    }

    public void setKaraokeActive(boolean active) {
        if (karaokeActive == active) return;
        karaokeActive = active;
        if (active) {
            applyProgress();
        } else {
            cancelWave();
            waveProgress = 1.0f;
            setTextColor(mColorUnswept);
            invalidate();
        }
    }

    /** Starts the 750ms entrance wave ripple when this row becomes active. */
    public void startWave() {
        karaokeActive = true;
        if (waveAnimator == null) {
            waveAnimator = ValueAnimator.ofFloat(0f, 1f);
            waveAnimator.setDuration(750L);
            waveAnimator.setInterpolator(new LinearInterpolator());
            waveAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator animation) {
                    waveProgress = ((Float) animation.getAnimatedValue()).floatValue();
                    invalidate();
                }
            });
        } else {
            waveAnimator.cancel();
        }
        waveProgress = 0f;
        waveAnimator.start();
        invalidate();
    }

    private void cancelWave() {
        if (waveAnimator != null) waveAnimator.cancel();
    }

    /** Stops the row animator before an adapter is rebound for another track. */
    public void cancelAnimations() {
        cancelWave();
        waveProgress = 1.0f;
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelWave();
        super.onDetachedFromWindow();
    }

    public void setSweepProgress(float value) {
        if (value < 0f) value = 0f;
        if (value > 1f) value = 1f;
        if (progress == value) return;
        progress = value;
        if (karaokeActive) applyProgress();
    }

    private void applyProgress() {
        invalidate();
    }

    private static boolean isCjkOrSyllabic(char c) {
        return (c >= 0x3040 && c <= 0x309F)   // Hiragana
                || (c >= 0x30A0 && c <= 0x30FF) // Katakana
                || (c >= 0x4E00 && c <= 0x9FFF) // CJK Unified Ideographs
                || (c >= 0x3400 && c <= 0x4DBF) // CJK Extension A
                || (c >= 0xAC00 && c <= 0xD7AF); // Hangul Syllables
    }

    @Override protected void onDraw(Canvas canvas) {
        Layout textLayout = getLayout();
        if (!karaokeActive || textLayout == null) {
            super.onDraw(canvas);
            return;
        }

        CharSequence text = getText();
        float xOffset = getCompoundPaddingLeft();
        float availWidth = getWidth() - getCompoundPaddingLeft() - getCompoundPaddingRight();
        boolean isCentered = (getGravity() & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.CENTER_HORIZONTAL
                || textLayout.getAlignment() == Layout.Alignment.ALIGN_CENTER;
        float baselineOffset = getBaseline() - textLayout.getLineBaseline(0);
        int lineCount = textLayout.getLineCount();
        int tokenIndex = 0;
        android.text.TextPaint paint = getPaint();
        int originalColor = paint.getColor();
        boolean hasLiveCrest = (progress > 0.001f && progress < 0.999f);

        for (int line = 0; line < lineCount; line++) {
            int start = textLayout.getLineStart(line);
            int end = textLayout.getLineEnd(line);
            while (end > start && (text.charAt(end - 1) == '\n' || text.charAt(end - 1) == '\r')) end--;
            if (start >= end) continue;

            float lineTextWidth = Math.max(1f, paint.measureText(text, start, end));
            float lineLeft = isCentered ? (xOffset + (availWidth - lineTextWidth) * 0.5f) : xOffset;
            float lineProgress = progress;
            if (lineCount > 1) {
                lineProgress = progress * lineCount - line;
                if (lineProgress < 0f) lineProgress = 0f;
                if (lineProgress > 1f) lineProgress = 1f;
            }

            boolean lineHasSpace = false;
            for (int k = start; k < end; k++) {
                if (Character.isWhitespace(text.charAt(k))) {
                    lineHasSpace = true;
                    break;
                }
            }
            boolean forcePerChar = !lineHasSpace && (end - start) >= 4;

            float baseline = baselineOffset + textLayout.getLineBaseline(line);
            float drawX = lineLeft;
            int cursor = start;
            while (cursor < end) {
                int wsStart = cursor;
                while (cursor < end && Character.isWhitespace(text.charAt(cursor))) cursor++;
                if (cursor > wsStart) {
                    drawX += paint.measureText(text, wsStart, cursor);
                }
                if (cursor >= end) break;

                int tokenStart = cursor;
                if (forcePerChar || isCjkOrSyllabic(text.charAt(cursor))) {
                    cursor++;
                } else {
                    while (cursor < end
                            && !Character.isWhitespace(text.charAt(cursor))
                            && !isCjkOrSyllabic(text.charAt(cursor))) {
                        cursor++;
                    }
                }
                int tokenEnd = cursor;
                if (tokenStart < tokenEnd) {
                    float tokenWidth = paint.measureText(text, tokenStart, tokenEnd);
                    float offsetY = 0f;
                    if (waveProgress < 1f) {
                        float phase = tokenIndex * 0.45f;
                        float dampening = 1.0f - waveProgress;
                        offsetY += (float) Math.sin((waveProgress * 2.6f * Math.PI) - phase)
                                * maxDisplacementPx * dampening;
                    }
                    if (hasLiveCrest && lineProgress > 0.001f && lineProgress < 0.999f) {
                        float tokenCenterFrac = ((drawX - lineLeft) + tokenWidth * 0.5f) / lineTextWidth;
                        float dist = tokenCenterFrac - lineProgress;
                        offsetY -= (float) Math.exp(-(dist * dist) / 0.022f) * crestAmplitudePx;
                    }

                    paint.setColor(mColorUnswept);
                    canvas.drawText(text, tokenStart, tokenEnd, drawX, baseline + offsetY, paint);
                    if (lineProgress > 0f) {
                        int save = canvas.save();
                        canvas.clipRect(lineLeft - 2f, 0f, lineLeft + lineTextWidth * lineProgress, getHeight());
                        paint.setColor(mColorSwept);
                        canvas.drawText(text, tokenStart, tokenEnd, drawX, baseline + offsetY, paint);
                        canvas.restoreToCount(save);
                    }
                    drawX += tokenWidth;
                    tokenIndex++;
                }
            }
        }
        paint.setColor(originalColor);
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (karaokeActive) applyProgress();
    }
}
