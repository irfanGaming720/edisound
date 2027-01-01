package com.edisound.skin.zune3d.ui;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.Typeface;

/**
 * Visual styling, colors, typography, and pre-allocated Paint cache for Zune 3D.
 * Calibrated for 720x720 1:1 display.
 * Avoids any Paint allocation during the 60fps onDraw() render loop.
 * Compatible with pure Java 7 and Android API 18+.
 */
public class ZuneTheme {

    // ==========================================
    // 1. Zune Signature Dark Palette & Accents
    // ==========================================
    public static final int COLOR_BG              = 0xFF0E110F; // Signature dark canvas
    public static final int COLOR_CARD_BG         = 0xFF1C221E; // Rounded card fill
    public static final int COLOR_CARD_STROKE     = 0xFF29332C; // 1dp subtle outline
    public static final int COLOR_ACCENT_PINK     = 0xFFFF2A6D; // Zune magenta / hot pink
    public static final int COLOR_ACCENT_CYAN     = 0xFF00F0FF; // Zune electric cyan
    public static final int COLOR_ACCENT_GREEN    = 0xFF74D78A; // EdiSound emerald green
    public static final int COLOR_TEXT_PRIMARY    = 0xFFFFFFFF; // Pure white
    public static final int COLOR_TEXT_SECONDARY  = 0xB3FFFFFF; // 70% white
    public static final int COLOR_TEXT_MUTED      = 0x73FFFFFF; // 45% white
    public static final int COLOR_OVERLAY_BACKDROP= 0xD2000000; // 82% dimmed blur
    public static final int COLOR_PROGRESS_TRACK  = 0x33FFFFFF; // Scrubber background
    public static final int COLOR_PROGRESS_FILL   = 0xFF00F0FF; // Scrubber active fill
    public static final int COLOR_ROW_FOCUSED     = 0x2400F0FF; // Focused item highlight

    // Typography
    private Typeface fontHeader;
    private Typeface fontBody;

    // Pre-allocated Paint cache for zero garbage collection during rendering
    public Paint paintBg;
    public Paint paintCardBg;
    public Paint paintCardStroke;
    public Paint paintHeaderTitle;
    public Paint paintHeaderSubtitle;
    public Paint paintMenuItem;
    public Paint paintMenuItemFocused;
    public Paint paintBullet;
    public Paint paintAccentPink;
    public Paint paintAccentCyan;
    public Paint paintProgressTrack;
    public Paint paintProgressFill;
    public Paint paintProgressThumb;
    public Paint paintTimeText;
    public Paint paintLyricActive;
    public Paint paintLyricInactive;
    public Paint paintOverlay;
    public Paint paintBitmap;
    public Paint paintQrisModalBg;
    public Paint paintChipBg;
    public Paint paintChipText;

    public ZuneTheme(Context context) {
        initTypefaces(context);
        initPaints();
    }

    private void initTypefaces(Context context) {
        if (context != null) {
            try {
                fontHeader = Typeface.createFromAsset(context.getAssets(), "fonts/Fredoka-Bold.ttf");
            } catch (Throwable ignored) {
                fontHeader = null;
            }
            try {
                fontBody = Typeface.createFromAsset(context.getAssets(), "fonts/Rubik-Regular.ttf");
            } catch (Throwable ignored) {
                fontBody = null;
            }
        }
    }

    private void initPaints() {
        try {
            paintBg = new Paint();
            paintBg.setColor(COLOR_BG);
            paintBg.setStyle(Paint.Style.FILL);

            paintCardBg = new Paint(Paint.ANTI_ALIAS_FLAG);
            paintCardBg.setColor(COLOR_CARD_BG);
            paintCardBg.setStyle(Paint.Style.FILL);

            paintCardStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
            paintCardStroke.setColor(COLOR_CARD_STROKE);
            paintCardStroke.setStyle(Paint.Style.STROKE);
            paintCardStroke.setStrokeWidth(1.5f);

            paintHeaderTitle = new Paint(Paint.ANTI_ALIAS_FLAG);
            paintHeaderTitle.setColor(COLOR_TEXT_PRIMARY);
            if (fontHeader != null) paintHeaderTitle.setTypeface(fontHeader);
            paintHeaderTitle.setTextSize(32.0f);

            paintHeaderSubtitle = new Paint(Paint.ANTI_ALIAS_FLAG);
            paintHeaderSubtitle.setColor(COLOR_ACCENT_CYAN);
            if (fontBody != null) paintHeaderSubtitle.setTypeface(fontBody);
            paintHeaderSubtitle.setTextSize(14.0f);
            paintHeaderSubtitle.setFakeBoldText(true);

            paintMenuItem = new Paint(Paint.ANTI_ALIAS_FLAG);
            paintMenuItem.setColor(COLOR_TEXT_PRIMARY);
            if (fontBody != null) paintMenuItem.setTypeface(fontBody);
            paintMenuItem.setTextSize(20.0f);

            paintMenuItemFocused = new Paint(Paint.ANTI_ALIAS_FLAG);
            paintMenuItemFocused.setColor(COLOR_ACCENT_CYAN);
            if (fontBody != null) paintMenuItemFocused.setTypeface(fontBody);
            paintMenuItemFocused.setTextSize(20.0f);
            paintMenuItemFocused.setFakeBoldText(true);

            paintBullet = new Paint(Paint.ANTI_ALIAS_FLAG);
            paintBullet.setColor(COLOR_ACCENT_PINK);
            if (fontHeader != null) paintBullet.setTypeface(fontHeader);
            paintBullet.setTextSize(18.0f);

            paintAccentPink = new Paint(Paint.ANTI_ALIAS_FLAG);
            paintAccentPink.setColor(COLOR_ACCENT_PINK);
            paintAccentPink.setStyle(Paint.Style.FILL);

            paintAccentCyan = new Paint(Paint.ANTI_ALIAS_FLAG);
            paintAccentCyan.setColor(COLOR_ACCENT_CYAN);
            paintAccentCyan.setStyle(Paint.Style.FILL);

            paintProgressTrack = new Paint(Paint.ANTI_ALIAS_FLAG);
            paintProgressTrack.setColor(COLOR_PROGRESS_TRACK);
            paintProgressTrack.setStyle(Paint.Style.FILL);

            paintProgressFill = new Paint(Paint.ANTI_ALIAS_FLAG);
            paintProgressFill.setColor(COLOR_PROGRESS_FILL);
            paintProgressFill.setStyle(Paint.Style.FILL);

            paintProgressThumb = new Paint(Paint.ANTI_ALIAS_FLAG);
            paintProgressThumb.setColor(0xFFFFFFFF);
            paintProgressThumb.setStyle(Paint.Style.FILL);

            paintTimeText = new Paint(Paint.ANTI_ALIAS_FLAG);
            paintTimeText.setColor(COLOR_TEXT_SECONDARY);
            if (fontBody != null) paintTimeText.setTypeface(fontBody);
            paintTimeText.setTextSize(13.0f);

            paintLyricActive = new Paint(Paint.ANTI_ALIAS_FLAG);
            paintLyricActive.setColor(COLOR_ACCENT_CYAN);
            if (fontBody != null) paintLyricActive.setTypeface(fontBody);
            paintLyricActive.setTextSize(20.0f);
            paintLyricActive.setFakeBoldText(true);

            paintLyricInactive = new Paint(Paint.ANTI_ALIAS_FLAG);
            paintLyricInactive.setColor(COLOR_TEXT_MUTED);
            if (fontBody != null) paintLyricInactive.setTypeface(fontBody);
            paintLyricInactive.setTextSize(16.0f);

            paintOverlay = new Paint();
            paintOverlay.setColor(COLOR_OVERLAY_BACKDROP);
            paintOverlay.setStyle(Paint.Style.FILL);

            paintQrisModalBg = new Paint(Paint.ANTI_ALIAS_FLAG);
            paintQrisModalBg.setColor(0xFFFFFFFF);
            paintQrisModalBg.setStyle(Paint.Style.FILL);

            paintChipBg = new Paint(Paint.ANTI_ALIAS_FLAG);
            paintChipBg.setColor(0x2800F0FF);
            paintChipBg.setStyle(Paint.Style.FILL);

            paintChipText = new Paint(Paint.ANTI_ALIAS_FLAG);
            paintChipText.setColor(COLOR_ACCENT_CYAN);
            if (fontBody != null) paintChipText.setTypeface(fontBody);
            paintChipText.setTextSize(11.0f);
            paintChipText.setFakeBoldText(true);
        } catch (Throwable ignored) {
            // Graceful fallback when executed on desktop JVM with android.jar stubs
        }
    }

    public Typeface getFontHeader() {
        return fontHeader;
    }

    public Typeface getFontBody() {
        return fontBody;
    }
}
