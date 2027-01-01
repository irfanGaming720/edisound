package com.edisound.player.ui;

import android.content.Context;
import android.util.AttributeSet;

/**
 * Compatibility wrapper for XML layouts referencing com.edisound.player.ui.RoundedArtworkView.
 */
public class RoundedArtworkView extends com.edisound.player.ui.widget.RoundedArtworkView {

    public RoundedArtworkView(Context context) {
        super(context);
    }

    public RoundedArtworkView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public RoundedArtworkView(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
    }
}
