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
import com.edisound.player.model.Track;
import com.edisound.player.utils.ThemeUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter for Retro Deck Queue list view.
 * Matches Sonicplay DAP styling: phosphor green monospace with dark green active row box highlight.
 */
public class RetroQueueAdapter extends BaseAdapter {

    private final Context mContext;
    private final List<Track> mTracks = new ArrayList<Track>();
    private int mCurrentIndex = -1;
    private int mAccentColor;
    private int mDimAccentColor;
    private int mSecondaryColor;
    private int mSecondaryFillColor;

    public RetroQueueAdapter(Context context) {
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

    public void setTracks(List<Track> tracks, int currentIndex) {
        mTracks.clear();
        if (tracks != null) {
            mTracks.addAll(tracks);
        }
        mCurrentIndex = currentIndex;
        notifyDataSetChanged();
    }

    public void setCurrentIndex(int currentIndex) {
        if (mCurrentIndex != currentIndex) {
            mCurrentIndex = currentIndex;
            notifyDataSetChanged();
        }
    }

    @Override
    public int getCount() {
        return mTracks.size();
    }

    @Override
    public Track getItem(int position) {
        if (position >= 0 && position < mTracks.size()) {
            return mTracks.get(position);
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

        Track track = getItem(position);
        if (track != null) {
            boolean isActive = (position == mCurrentIndex);
            String prefix = isActive ? "► " : "  ";
            String title = track.getTitle();
            String artist = track.getArtist();
            holder.text.setText(prefix + (position + 1) + ". " + title + " - " + artist);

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
