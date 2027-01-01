package com.edisound.player.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.SectionIndexer;
import android.widget.TextView;

import com.edisound.player.R;
import com.edisound.player.model.Track;
import com.edisound.player.ui.widget.RoundedArtworkView;
import com.edisound.player.utils.AlbumArtHelper;
import com.edisound.player.utils.ThemeUtils;
import com.edisound.player.utils.TimeUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Ultra high-performance 60 FPS ListView adapter for BlackBerry Q10.
 * Features:
 * 1. Flat RelativeLayout row binding with zero background overdraw.
 * 2. SectionIndexer implementation for instant A-Z fast scroll thumb jumping.
 * 3. Zero string concatenation or formatting in getView() via Track.getCachedSubtitle().
 * 4. Memory-only instant artwork lookup with zero disk/JNI I/O during scroll.
 */
public class TrackAdapter extends BaseAdapter implements SectionIndexer {

    private final Context mContext;
    private final LayoutInflater mInflater;
    private final AlbumArtHelper mArtHelper;
    private final int mColorAccent;
    private final int mColorTextPrimary;

    private List<Track> mTracks = new ArrayList<Track>();
    private Track mCurrentTrack = null;

    // Fast-scroll A-Z index maps
    private String[] mSections = new String[0];
    private int[] mSectionPositions = new int[0];
    private int[] mPositionToSection = new int[0];

    private boolean mIsFullTouchPortrait = false;

    public void setFullTouchPortrait(boolean fullTouch) {
        if (mIsFullTouchPortrait != fullTouch) {
            mIsFullTouchPortrait = fullTouch;
            notifyDataSetChanged();
        }
    }

    private int dp(int v) {
        return Math.round(v * mContext.getResources().getDisplayMetrics().density);
    }

    public TrackAdapter(Context context) {
        this.mContext = context;
        this.mInflater = LayoutInflater.from(context);
        this.mArtHelper = AlbumArtHelper.getInstance(context);
        this.mColorAccent = context.getResources().getColor(R.color.accent_primary);
        this.mColorTextPrimary = context.getResources().getColor(R.color.text_primary);
    }

    public void setTracks(List<Track> tracks) {
        this.mTracks = (tracks != null) ? tracks : new ArrayList<Track>();
        buildSectionIndexer();
        notifyDataSetChanged();
    }

    public List<Track> getTracks() {
        return mTracks != null ? mTracks : new ArrayList<Track>();
    }

    private void buildSectionIndexer() {
        if (mTracks == null || mTracks.isEmpty()) {
            mSections = new String[0];
            mSectionPositions = new int[0];
            mPositionToSection = new int[0];
            return;
        }

        List<String> sectionList = new ArrayList<String>();
        List<Integer> sectionPositionList = new ArrayList<Integer>();
        int size = mTracks.size();
        mPositionToSection = new int[size];

        String currentSection = null;
        for (int i = 0; i < size; i++) {
            Track t = mTracks.get(i);
            String title = (t != null && t.getTitle() != null) ? t.getTitle().trim() : "";
            String section = "#";
            if (!title.isEmpty()) {
                char firstChar = Character.toUpperCase(title.charAt(0));
                if (firstChar >= 'A' && firstChar <= 'Z') {
                    section = String.valueOf(firstChar);
                } else {
                    section = "#";
                }
            }

            if (!section.equals(currentSection)) {
                currentSection = section;
                sectionList.add(currentSection);
                sectionPositionList.add(i);
            }
            mPositionToSection[i] = sectionList.size() - 1;
        }

        mSections = sectionList.toArray(new String[sectionList.size()]);
        mSectionPositions = new int[sectionPositionList.size()];
        for (int i = 0; i < sectionPositionList.size(); i++) {
            mSectionPositions[i] = sectionPositionList.get(i);
        }
    }

    public void setCurrentPlayingTrack(Track track) {
        this.mCurrentTrack = track;
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return mTracks.size();
    }

    @Override
    public Object getItem(int position) {
        return mTracks.get(position);
    }

    public Track getTrack(int position) {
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
            convertView = mInflater.inflate(R.layout.item_track, parent, false);
            holder = new ViewHolder();
            holder.root = convertView;
            holder.art = (ImageView) convertView.findViewById(R.id.img_track_art);
            ((RoundedArtworkView) holder.art).setCornerRadiusDp(8f);
            holder.title = (TextView) convertView.findViewById(R.id.txt_track_title);
            holder.subtitle = (TextView) convertView.findViewById(R.id.txt_track_subtitle);
            holder.duration = (TextView) convertView.findViewById(R.id.txt_track_duration);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        Track track = getTrack(position);
        if (track != null) {
            holder.title.setText(track.getTitle());

            boolean isPlaying = (mCurrentTrack != null && mCurrentTrack.getPath() != null && track.getPath() != null && mCurrentTrack.getPath().equals(track.getPath()));
            String currentSkin = ThemeUtils.getPlayerSkin(mContext);
            boolean isTurntableAir = ThemeUtils.SKIN_TURNTABLE_AIR.equals(currentSkin);
            boolean isZune3D = ThemeUtils.SKIN_ZUNE_3D.equals(currentSkin);

            if (isTurntableAir) {
                holder.subtitle.setText(track.getArtist());
                holder.subtitle.setTextColor(0xFF64748B);
                holder.title.setTextColor(0xFF0F172A);
                if (holder.duration != null) {
                    holder.duration.setVisibility(View.VISIBLE);
                    long dur = track.getDuration();
                    holder.duration.setText(dur > 0 ? TimeUtils.formatDuration(dur) : "0:00");
                    holder.duration.setTextColor(0xFF64748B);
                }
                if (holder.root != null) {
                    holder.root.setBackgroundResource(isPlaying ? R.drawable.bg_ta_track_card : 0);
                    int vPad = dp(mIsFullTouchPortrait ? 10 : 6);
                    holder.root.setPadding(holder.root.getPaddingLeft(), vPad, holder.root.getPaddingRight(), vPad);
                    android.view.ViewGroup.LayoutParams rlp = holder.root.getLayoutParams();
                    int minH = dp(mIsFullTouchPortrait ? 72 : 52);
                    if (rlp != null && rlp.height != android.view.ViewGroup.LayoutParams.WRAP_CONTENT && rlp.height != minH) {
                        rlp.height = minH;
                        holder.root.setLayoutParams(rlp);
                    }
                    holder.root.setMinimumHeight(minH);
                }
                if (holder.art != null) {
                    int artPx = dp(mIsFullTouchPortrait ? 56 : 42);
                    android.view.ViewGroup.LayoutParams alp = holder.art.getLayoutParams();
                    if (alp != null && (alp.width != artPx || alp.height != artPx)) {
                        alp.width = artPx;
                        alp.height = artPx;
                        holder.art.setLayoutParams(alp);
                    }
                }
            } else {
                holder.subtitle.setText(track.getCachedSubtitle());
                if (holder.duration != null) {
                    holder.duration.setVisibility(View.GONE);
                }
                if (holder.root != null) {
                    holder.root.setBackgroundColor(isZune3D && isPlaying ? 0x1AFFFFFF : 0x00000000);
                }
                int normalTitleColor = isZune3D ? 0xFFFFFFFF : mColorTextPrimary;
                int playingColor = isZune3D ? 0xFFFF2A6D : mColorAccent;
                holder.title.setTextColor(isPlaying ? playingColor : normalTitleColor);
                holder.subtitle.setTextColor(isZune3D ? 0xFF888888 : mContext.getResources().getColor(R.color.text_secondary));
            }

            holder.art.setTag(track.getPath());
            Bitmap cached = mArtHelper.getCachedThumbnail(track.getPath());
            if (cached != null) {
                holder.art.setImageBitmap(cached);
                holder.art.clearColorFilter();
            } else {
                holder.art.setColorFilter(mContext.getResources().getColor(R.color.text_muted), android.graphics.PorterDuff.Mode.SRC_IN);
                holder.art.setImageResource(R.drawable.ic_cover_placeholder);
                mArtHelper.loadThumbnailIntoView(track, holder.art);
            }
        }

        return convertView;
    }

    // --- SectionIndexer Implementation (A-Z Fast Scroll Thumb) ---

    @Override
    public Object[] getSections() {
        return mSections;
    }

    @Override
    public int getPositionForSection(int sectionIndex) {
        if (mSectionPositions == null || mSectionPositions.length == 0) return 0;
        if (sectionIndex <= 0) return 0;
        if (sectionIndex >= mSectionPositions.length) return mTracks.size() - 1;
        return mSectionPositions[sectionIndex];
    }

    @Override
    public int getSectionForPosition(int position) {
        if (mPositionToSection == null || mPositionToSection.length == 0) return 0;
        if (position <= 0) return 0;
        if (position >= mPositionToSection.length) return mSections.length - 1;
        return mPositionToSection[position];
    }

    static class ViewHolder {
        View root;
        ImageView art;
        TextView title;
        TextView subtitle;
        TextView duration;
    }
}
