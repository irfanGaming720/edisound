package com.edisound.player.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.animation.AlphaAnimation;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import com.edisound.player.R;
import com.edisound.player.model.Track;
import com.edisound.player.ui.widget.RoundedArtworkView;
import com.edisound.player.utils.AlbumArtHelper;
import com.edisound.player.utils.TimeUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Virtualized Home suggestions list. Artwork extraction always runs off the UI thread. */
public class HomeSuggestedAdapter extends BaseAdapter {
    public interface Listener {
        void onPlayTrack(Track track);
        void onAddToPlaylist(Track track);
        void onToggleFavorite(Track track);
        void onMore(Track track);
    }

    private final Context mContext;
    private final LayoutInflater mInflater;
    private final AlbumArtHelper mArtwork;
    private final Listener mListener;
    private final int mAccent;
    private final int mPrimary;
    private final int mSecondary;
    private final Set<String> mFavorites = new HashSet<String>();
    private final Set<String> mPendingAnimationPaths = new HashSet<String>();
    private List<Track> mTracks = new ArrayList<Track>();
    private String mCurrentPath;

    public HomeSuggestedAdapter(Context context, Listener listener) {
        mContext = context;
        mInflater = LayoutInflater.from(context);
        mArtwork = AlbumArtHelper.getInstance(context);
        mListener = listener;
        mAccent = context.getResources().getColor(R.color.accent_emerald_bright);
        mPrimary = context.getResources().getColor(R.color.text_primary);
        mSecondary = context.getResources().getColor(R.color.text_secondary);
    }

    public void setTracks(List<Track> tracks, boolean animateNewItems) {
        List<Track> updated = tracks == null ? new ArrayList<Track>() : new ArrayList<Track>(tracks);
        int oldSize = mTracks.size();
        if (animateNewItems && updated.size() > oldSize) {
            for (int i = oldSize; i < updated.size(); i++) {
                String path = updated.get(i).getPath();
                if (path != null) mPendingAnimationPaths.add(path);
            }
        }
        mTracks = updated;
        notifyDataSetChanged();
    }

    public void setCurrentTrack(Track track) {
        mCurrentPath = track == null ? null : track.getPath();
        notifyDataSetChanged();
    }

    public void setFavorite(String path, boolean favorite) {
        if (path == null) return;
        if (favorite) mFavorites.add(path); else mFavorites.remove(path);
        notifyDataSetChanged();
    }

    public void setFavoritePaths(Set<String> paths) {
        mFavorites.clear();
        if (paths != null) mFavorites.addAll(paths);
        notifyDataSetChanged();
    }

    @Override public int getCount() { return mTracks.size(); }
    @Override public Track getItem(int position) { return mTracks.get(position); }
    @Override public long getItemId(int position) { return position; }

    @Override public View getView(int position, View convertView, ViewGroup parent) {
        final Holder holder;
        if (convertView == null) {
            convertView = mInflater.inflate(R.layout.item_home_suggested, parent, false);
            holder = new Holder();
            holder.row = convertView;
            holder.art = (RoundedArtworkView) convertView.findViewById(R.id.img_home_suggested_art);
            holder.title = (TextView) convertView.findViewById(R.id.txt_home_suggested_title);
            holder.subtitle = (TextView) convertView.findViewById(R.id.txt_home_suggested_subtitle);
            holder.add = (ImageButton) convertView.findViewById(R.id.btn_home_suggested_add);
            holder.favorite = (ImageButton) convertView.findViewById(R.id.btn_home_suggested_favorite);
            holder.more = (ImageButton) convertView.findViewById(R.id.btn_home_suggested_more);
            holder.art.setCornerRadiusDp(8f);
            convertView.setTag(holder);
        } else {
            holder = (Holder) convertView.getTag();
        }

        final Track track = getItem(position);
        final String path = track.getPath();
        final boolean isPlaying = path != null && path.equals(mCurrentPath);
        holder.row.setSelected(isPlaying);
        holder.title.setText(track.getTitle());
        holder.title.setTextColor(isPlaying ? mAccent : mPrimary);
        String artist = track.getArtist() == null || track.getArtist().trim().isEmpty()
                ? "Unknown Artist" : track.getArtist();
        holder.subtitle.setText(artist + " • " + TimeUtils.formatDuration(track.getDuration()));
        bindArtwork(holder.art, track, path);

        holder.add.setColorFilter(mSecondary, android.graphics.PorterDuff.Mode.SRC_IN);
        final boolean isFavorite = mFavorites.contains(path);
        holder.favorite.setSelected(isFavorite);
        holder.favorite.setImageResource(isFavorite ? R.drawable.ic_fav_active : R.drawable.ic_fav);
        holder.favorite.setColorFilter(isFavorite ? mAccent : mSecondary, android.graphics.PorterDuff.Mode.SRC_IN);
        holder.more.setColorFilter(mSecondary, android.graphics.PorterDuff.Mode.SRC_IN);
        holder.row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (mListener != null) mListener.onPlayTrack(track); }
        });
        holder.add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (mListener != null) mListener.onAddToPlaylist(track);
                else Toast.makeText(mContext, "Add to playlist", Toast.LENGTH_SHORT).show();
            }
        });
        holder.favorite.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (mListener != null) mListener.onToggleFavorite(track);
            }
        });
        holder.more.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (mListener != null) mListener.onMore(track);
                else Toast.makeText(mContext, track.getTitle(), Toast.LENGTH_SHORT).show();
            }
        });
        if (path != null && mPendingAnimationPaths.remove(path)) {
            AlphaAnimation fadeIn = new AlphaAnimation(0.3f, 1.0f);
            fadeIn.setDuration(250);
            convertView.startAnimation(fadeIn);
        }
        return convertView;
    }

    private void bindArtwork(final RoundedArtworkView image, final Track track, final String path) {
        image.setTag(path);
        image.setColorFilter(mSecondary, android.graphics.PorterDuff.Mode.SRC_IN);
        Bitmap cached = mArtwork.getCachedThumbnail(path);
        if (cached != null) {
            image.setImageBitmap(cached);
            image.clearColorFilter();
            return;
        }
        image.setImageResource(R.drawable.ic_cover_placeholder);
        mArtwork.loadThumbnailIntoView(track, image);
    }

    private static class Holder {
        View row;
        RoundedArtworkView art;
        TextView title;
        TextView subtitle;
        ImageButton add, favorite, more;
    }
}
