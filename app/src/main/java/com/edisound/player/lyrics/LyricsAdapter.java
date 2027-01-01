package com.edisound.player.lyrics;

import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;

import com.edisound.player.R;
import com.edisound.player.model.LyricLine;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter for synchronized lyrics ListView with smooth active line emphasis.
 */
public class LyricsAdapter extends BaseAdapter {

    private final Context mContext;
    private final LayoutInflater mInflater;
    private List<LyricLine> mLyrics = new ArrayList<LyricLine>();
    private int mActiveIndex = -1;
    private int mActiveGeneration;
    private long mPlaybackPositionMs;

    private final int mColorActive;
    private final int mColorInactive;
    private boolean mTurntableAirMode = false;

    public LyricsAdapter(Context context) {
        this.mContext = context;
        this.mInflater = LayoutInflater.from(context);
        this.mColorActive = context.getResources().getColor(R.color.lyric_active);
        this.mColorInactive = context.getResources().getColor(R.color.lyric_inactive);
    }

    public void setTurntableAirMode(boolean enabled) {
        if (mTurntableAirMode != enabled) {
            mTurntableAirMode = enabled;
            notifyDataSetChanged();
        }
    }

    public void setLyrics(List<LyricLine> lyrics) {
        this.mLyrics = (lyrics != null) ? lyrics : new ArrayList<LyricLine>();
        this.mActiveIndex = -1;
        this.mActiveGeneration++;
        notifyDataSetChanged();
    }


    public boolean setActiveIndex(int index) {
        if (mActiveIndex != index) {
            mActiveIndex = index;
            mActiveGeneration++;
            notifyDataSetChanged();
            return true;
        }
        return false;
    }

    public int getActiveIndex() {
        return mActiveIndex;
    }

    public void setPlaybackPosition(long positionMs) {
        mPlaybackPositionMs = Math.max(0L, positionMs);
        int index = mActiveIndex;
        if (index >= 0 && index < mLyrics.size()) {
            long start = mLyrics.get(index).getTimestampMs();
            long end = index + 1 < mLyrics.size() ? mLyrics.get(index + 1).getTimestampMs() : start + 3000L;
            float progress = compactSweepProgress(mPlaybackPositionMs, start, end);
            // Touch only the visible active row; no adapter-wide rebind on the 80ms playback tick.
            if (mAttachedList != null) {
                int child = index - mAttachedList.getFirstVisiblePosition();
                if (child >= 0 && child < mAttachedList.getChildCount()) {
                    View row = mAttachedList.getChildAt(child);
                    KaraokeLyricTextView text = (KaraokeLyricTextView) row.findViewById(R.id.txt_lyric_line);
                    if (text != null) text.setSweepProgress(progress);
                }
            }
        }
    }

    private android.widget.ListView mAttachedList;

    public void attachListView(android.widget.ListView listView) {
        mAttachedList = listView;
    }

    public void cancelVisibleAnimations() {
        if (mAttachedList == null) return;
        for (int i = 0; i < mAttachedList.getChildCount(); i++) {
            View child = mAttachedList.getChildAt(i);
            if (child == null) continue;
            KaraokeLyricTextView text = (KaraokeLyricTextView) child.findViewById(R.id.txt_lyric_line);
            if (text != null) text.cancelAnimations();
        }
    }

    @Override
    public int getCount() {
        return mLyrics.size();
    }

    @Override
    public Object getItem(int position) {
        return mLyrics.get(position);
    }

    public LyricLine getLyric(int position) {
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
            convertView = mInflater.inflate(R.layout.item_lyric, parent, false);
            holder = new ViewHolder();
            holder.text = (KaraokeLyricTextView) convertView.findViewById(R.id.txt_lyric_line);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        LyricLine line = getLyric(position);
        if (line != null) {
            holder.text.setText(line.getText());
        }

        int targetStyleMode = mTurntableAirMode ? 1 : 0;
        if (mTurntableAirMode) {
            if (holder.boundStyleMode != 1) {
                holder.boundStyleMode = 1;
                convertView.setBackgroundDrawable(null);
                if (convertView instanceof android.widget.LinearLayout) {
                    ((android.widget.LinearLayout) convertView).setGravity(android.view.Gravity.LEFT | android.view.Gravity.CENTER_VERTICAL);
                }
                holder.text.setGravity(android.view.Gravity.LEFT | android.view.Gravity.CENTER_VERTICAL);
                holder.text.setCustomColors(0xFF0F172A, 0xFF94A3B8);
            }
            if (position == mActiveIndex) {
                holder.text.setTextColor(0xFF0F172A);
                holder.text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
                holder.text.setTypeface(Typeface.DEFAULT_BOLD);
                holder.text.setAlpha(1.0f);
                holder.text.setKaraokeActive(true);
                holder.text.setSweepProgress(progressFor(position));
                if (holder.activeGeneration != mActiveGeneration) {
                    holder.activeGeneration = mActiveGeneration;
                    holder.text.startWave();
                }
            } else {
                holder.text.setKaraokeActive(false);
                holder.text.setTextColor(0xFF94A3B8);
                holder.text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                holder.text.setTypeface(Typeface.DEFAULT);
                holder.text.setAlpha(0.90f);
                holder.activeGeneration = -1;
            }
            return convertView;
        }

        if (holder.boundStyleMode != targetStyleMode) {
            holder.boundStyleMode = targetStyleMode;
            convertView.setBackgroundResource(R.drawable.item_track_background);
            if (convertView instanceof android.widget.LinearLayout) {
                ((android.widget.LinearLayout) convertView).setGravity(android.view.Gravity.CENTER);
            }
            holder.text.setGravity(android.view.Gravity.CENTER);
            holder.text.setCustomColors(0xffffffff, 0x668c968e);
        }

        if (position == mActiveIndex) {
            holder.text.setTextColor(mColorActive);
            holder.text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
            holder.text.setTypeface(Typeface.DEFAULT_BOLD);
            holder.text.setAlpha(1.0f);
            holder.text.setKaraokeActive(true);
            holder.text.setSweepProgress(progressFor(position));
            if (holder.activeGeneration != mActiveGeneration) {
                holder.activeGeneration = mActiveGeneration;
                holder.text.startWave();
            }
        } else {
            holder.text.setKaraokeActive(false);
            holder.text.setTextColor(mColorInactive);
            holder.text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            holder.text.setTypeface(Typeface.DEFAULT);
            holder.text.setAlpha(0.35f);
            holder.activeGeneration = -1;
        }

        return convertView;
    }

    private float progressFor(int position) {
        if (position < 0 || position >= mLyrics.size()) return 0f;
        long start = mLyrics.get(position).getTimestampMs();
        long end = position + 1 < mLyrics.size() ? mLyrics.get(position + 1).getTimestampMs() : start + 3000L;
        return compactSweepProgress(mPlaybackPositionMs, start, end);
    }

    private static float compactSweepProgress(long currentMs, long startMs, long endMs) {
        long lineDurationMs = endMs - startMs;
        long activeDuration = Math.min((long) (lineDurationMs * 0.50f), 1500L);
        float progress = 1.0f;
        if (activeDuration > 0L) {
            progress = (float) (currentMs - startMs) / (float) activeDuration;
            if (progress > 1.0f) progress = 1.0f;
            if (progress < 0.0f) progress = 0.0f;
        }
        return progress;
    }

    static class ViewHolder {
        KaraokeLyricTextView text;
        int activeGeneration = -1;
        int boundStyleMode = -1;
    }
}
