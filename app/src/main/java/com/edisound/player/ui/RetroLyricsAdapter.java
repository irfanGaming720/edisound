package com.edisound.player.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import com.edisound.player.R;
import com.edisound.player.model.LyricLine;
import com.edisound.player.utils.ThemeUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter for Retro Deck Synced Lyrics list view.
 * Matches Sonicplay DAP styling: phosphor green monospace with dark green active row box highlight.
 */
public class RetroLyricsAdapter extends BaseAdapter {

    private final Context mContext;
    private final List<LyricLine> mLyrics = new ArrayList<LyricLine>();
    private int mActiveIndex = -1;
    private int mAccentColor;
    private int mDimAccentColor;
    private int mSecondaryColor;
    private int mSecondaryFillColor;

    public RetroLyricsAdapter(Context context) {
        this.mContext = context;
        updateAccentColors();
    }

    public void refreshAccent() {
        updateAccentColors();
        notifyDataSetChanged();
    }

    private void updateAccentColors() {
        mAccentColor = ThemeUtils.getRetroAccentColor(mContext);
        mDimAccentColor = ThemeUtils.getRetroAccentDimColor(mContext);
        mSecondaryColor = ThemeUtils.getRetroSecondaryAccentColor(mContext);
        mSecondaryFillColor = ThemeUtils.getRetroSecondaryAccentFillColor(mContext);
    }

    public void setLyrics(List<LyricLine> lyrics) {
        mLyrics.clear();
        if (lyrics != null) {
            mLyrics.addAll(lyrics);
        }
        mActiveIndex = -1;
        notifyDataSetChanged();
    }

    public boolean setActiveIndex(int activeIndex) {
        if (mActiveIndex != activeIndex) {
            mActiveIndex = activeIndex;
            notifyDataSetChanged();
            return true;
        }
        return false;
    }

    public int getActiveIndex() {
        return mActiveIndex;
    }

    @Override
    public int getCount() {
        return mLyrics.size();
    }

    @Override
    public LyricLine getItem(int position) {
        if (position >= 0 && position < mLyrics.size()) {
            return mLyrics.get(position);
        }
        return null;
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;
        if (convertView == null) {
            convertView = LayoutInflater.from(mContext).inflate(R.layout.item_retro_row, parent, false);
            holder = new ViewHolder();
            holder.text = (TextView) convertView.findViewById(R.id.txt_retro_item_text);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        LyricLine line = getItem(position);
        if (line != null) {
            boolean isActive = (position == mActiveIndex);
            String prefix = isActive ? "► " : "   ";
            holder.text.setText(prefix + line.getText());

            if (isActive) {
                convertView.setBackgroundResource(R.drawable.bg_retro_active_row);
                holder.text.setTextColor(mSecondaryColor);
                holder.text.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
                android.graphics.drawable.Drawable background = convertView.getBackground();
                if (background instanceof android.graphics.drawable.GradientDrawable) {
                    android.graphics.drawable.GradientDrawable shape = (android.graphics.drawable.GradientDrawable) background.mutate();
                    shape.setColor(mSecondaryFillColor);
                    shape.setStroke(1, mSecondaryColor);
                    convertView.setBackgroundDrawable(shape);
                }
            } else {
                convertView.setBackgroundColor(Color.TRANSPARENT);
                holder.text.setTextColor(mDimAccentColor);
                holder.text.setTypeface(Typeface.MONOSPACE, Typeface.NORMAL);
            }
        }

        return convertView;
    }

    private static class ViewHolder {
        TextView text;
    }
}
