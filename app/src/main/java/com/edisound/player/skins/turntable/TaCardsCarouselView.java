package com.edisound.player.skins.turntable;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.edisound.player.R;
import com.edisound.player.data.CustomPlaylistStore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Interactive touch-swipeable & spring-animated 3D-scale Cards Carousel for Turntable Air.
 * Ported from CD/src/components/menu/MenuLayoutCards.tsx with continuous horizontal drag,
 * velocity fling snap, smooth DecelerateInterpolator animation, and non-clipped square sizing.
 */
public class TaCardsCarouselView extends FrameLayout {

    public interface OnCarouselListener {
        void onCenterCardClicked(int index);
        void onSelectionChanged(int index);
    }

    private static final int[][] THEME_COLORS = new int[][]{
            {0xFF334155, 0xFF0F172A, 0xFF818CF8}, // Slate/Indigo
            {0xFF7C2D12, 0xFF451A03, 0xFFFBBF24}, // Amber/Warm brown (like Image 7)
            {0xFF065F46, 0xFF022C22, 0xFF34D399}, // Emerald/Sage
            {0xFF4C1D95, 0xFF2E1065, 0xFFC084FC}, // Violet
            {0xFF1E3A8A, 0xFF0F172A, 0xFF60A5FA}  // Royal Blue
    };

    private List<CustomPlaylistStore.Playlist> mPlaylists = Collections.emptyList();
    private int mLikedCount = 0;
    private int mSelectedIdx = 0;
    private float mScrollPos = 0f;

    private final List<View> mCardViews = new ArrayList<View>();
    private OnCarouselListener mListener;
    private ValueAnimator mSnapAnimator;

    private int mTouchSlop;
    private float mDownX;
    private float mDownY;
    private float mLastX;
    private float mDragStartScroll;
    private boolean mIsDragging = false;
    private VelocityTracker mVelocityTracker;

    private int mCardWidthPx;
    private int mCardHeightPx;
    private float mCardSpacingPx;
    private boolean mIsFullTouchPortrait = false;

    public void setFullTouchPortrait(boolean fullTouch) {
        if (mIsFullTouchPortrait == fullTouch) return;
        mIsFullTouchPortrait = fullTouch;
        post(new Runnable() {
            @Override
            public void run() {
                if (getWidth() > 0 && getHeight() > 0) {
                    rebuildCardViews();
                    layoutCardsForScroll();
                    requestLayout();
                }
            }
        });
    }

    public TaCardsCarouselView(Context context) {
        this(context, null);
    }

    public TaCardsCarouselView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public TaCardsCarouselView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        mTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setClipChildren(false);
        setClipToPadding(false);
    }

    public void releaseResources() {
        if (mSnapAnimator != null) {
            mSnapAnimator.cancel();
            mSnapAnimator = null;
        }
        if (mVelocityTracker != null) {
            mVelocityTracker.recycle();
            mVelocityTracker = null;
        }
        mIsDragging = false;
    }

    @Override
    protected void onDetachedFromWindow() {
        releaseResources();
        super.onDetachedFromWindow();
    }

    public void setOnCarouselListener(OnCarouselListener listener) {
        mListener = listener;
    }

    public int getSelectedIndex() {
        return mSelectedIdx;
    }

    public int getTotalCards() {
        return 2 + mPlaylists.size();
    }

    public void setData(List<CustomPlaylistStore.Playlist> playlists, int likedCount, int selectedIndex) {
        mPlaylists = playlists != null ? playlists : Collections.<CustomPlaylistStore.Playlist>emptyList();
        mLikedCount = Math.max(0, likedCount);
        int total = getTotalCards();
        if (selectedIndex < 0 || selectedIndex >= total) selectedIndex = 0;
        mSelectedIdx = selectedIndex;
        mScrollPos = selectedIndex;
        rebuildCardViews();
        layoutCardsForScroll();
    }

    public void smoothStep(int delta) {
        int total = getTotalCards();
        if (total <= 0) return;
        float target = Math.round(mScrollPos) + delta;
        animateToContinuous(target);
    }

    public void smoothScrollToIndex(int targetIndex) {
        int total = getTotalCards();
        if (total <= 0) return;
        targetIndex = ((targetIndex % total) + total) % total;
        float curMod = ((mScrollPos % total) + total) % total;
        float diff = targetIndex - curMod;
        if (diff > total * 0.5f) diff -= total;
        if (diff < -total * 0.5f) diff += total;
        animateToContinuous(mScrollPos + diff);
    }

    private void animateToContinuous(float targetContinuous) {
        if (mSnapAnimator != null) {
            mSnapAnimator.cancel();
        }
        final int total = getTotalCards();
        int normalizedTarget = ((Math.round(targetContinuous) % total) + total) % total;
        if (mSelectedIdx != normalizedTarget) {
            mSelectedIdx = normalizedTarget;
            if (mListener != null) mListener.onSelectionChanged(mSelectedIdx);
        }

        mSnapAnimator = ValueAnimator.ofFloat(mScrollPos, targetContinuous);
        mSnapAnimator.setDuration(250);
        mSnapAnimator.setInterpolator(new DecelerateInterpolator(2.0f));
        mSnapAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                mScrollPos = (Float) animation.getAnimatedValue();
                layoutCardsForScroll();
            }
        });
        mSnapAnimator.start();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0) {
            post(new Runnable() {
                @Override
                public void run() {
                    rebuildCardViews();
                    layoutCardsForScroll();
                    requestLayout();
                }
            });
        }
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void computeCardMetrics() {
        int vw = getWidth();
        int vh = getHeight();
        if (vh <= 0) vh = dp(196);
        if (vw <= 0) vw = dp(336);

        if (mIsFullTouchPortrait) {
            int maxH = Math.max(dp(220), Math.round(vh * 0.78f));
            int targetW = Math.round(vw * 0.72f);
            mCardWidthPx = Math.min(targetW, Math.round(maxH * 0.84f));
            mCardHeightPx = Math.min(maxH, Math.round(mCardWidthPx * 1.18f));
            mCardSpacingPx = mCardWidthPx * 0.88f;
        } else {
            int maxH = Math.max(dp(132), vh - dp(10));
            mCardHeightPx = Math.min(dp(232), maxH);
            mCardWidthPx = Math.round(mCardHeightPx * 0.80f);
            mCardSpacingPx = mCardWidthPx * 0.78f;
        }
    }

    private void rebuildCardViews() {
        removeAllViews();
        mCardViews.clear();
        computeCardMetrics();

        int total = getTotalCards();
        int artSize = Math.round(mCardWidthPx * 0.76f);

        for (int i = 0; i < total; i++) {
            final int cardIdx = i;
            LinearLayout card = new LinearLayout(getContext());
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            int pad = dp(8);
            card.setPadding(pad, pad, pad, pad);

            FrameLayout artBox = new FrameLayout(getContext());
            LinearLayout.LayoutParams artLp = new LinearLayout.LayoutParams(artSize, artSize);
            card.addView(artBox, artLp);

            TextView title = new TextView(getContext());
            title.setTextColor(0xFF0F172A);
            title.setTextSize(11.5f);
            title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            title.setGravity(Gravity.CENTER);
            title.setSingleLine(true);
            title.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            tLp.topMargin = dp(5);
            card.addView(title, tLp);

            TextView sub = new TextView(getContext());
            sub.setTextColor(0xFF64748B);
            sub.setTextSize(9.5f);
            sub.setGravity(Gravity.CENTER);
            sub.setSingleLine(true);
            card.addView(sub, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

            TextView actionPill = new TextView(getContext());
            actionPill.setTextSize(9f);
            actionPill.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            actionPill.setGravity(Gravity.CENTER);
            actionPill.setPadding(dp(10), dp(2.5f), dp(10), dp(2.5f));
            LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            aLp.topMargin = dp(4);
            card.addView(actionPill, aLp);

            if (cardIdx == 0) {
                // Liked Music Card
                card.setBackgroundResource(R.drawable.bg_turntable_card);
                artBox.setBackgroundResource(R.drawable.bg_ta_liked_card_art);

                TextView heart = new TextView(getContext());
                heart.setText("♥");
                heart.setTextColor(0xFFFFFFFF);
                heart.setTextSize(32f);
                heart.setGravity(Gravity.CENTER);
                artBox.addView(heart, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER));

                TextView badge = new TextView(getContext());
                badge.setText("FAVORITES");
                badge.setTextColor(0xFFFFFFFF);
                badge.setTextSize(7f);
                badge.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                badge.setBackgroundResource(R.drawable.bg_ta_tab_active);
                badge.setPadding(dp(5), dp(1.5f), dp(5), dp(1.5f));
                LayoutParams bLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.LEFT);
                bLp.leftMargin = dp(6);
                bLp.bottomMargin = dp(6);
                artBox.addView(badge, bLp);

                title.setText("Liked Music");
                sub.setText(mLikedCount + (mLikedCount == 1 ? " Liked Song" : " Liked Songs"));
                actionPill.setText("Tap to Open");
                actionPill.setBackgroundResource(R.drawable.bg_ta_rose_pill);
                actionPill.setTextColor(0xFFBE123C);
            } else if (cardIdx == total - 1) {
                // Create Playlist Card
                card.setBackgroundResource(R.drawable.bg_ta_dashed_card);
                artBox.setBackgroundResource(R.drawable.bg_ta_icon_box);

                TextView plus = new TextView(getContext());
                plus.setText("+");
                plus.setTextColor(0xFF475569);
                plus.setTextSize(28f);
                plus.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                artBox.addView(plus, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER));

                title.setText("Create Playlist");
                sub.setText("Tap to build new mix");
                actionPill.setText("+ New Playlist");
                actionPill.setBackgroundResource(R.drawable.bg_ta_tab_active);
                actionPill.setTextColor(0xFFFFFFFF);
            } else {
                // User Playlist Card with vinyl theme styling
                CustomPlaylistStore.Playlist pl = mPlaylists.get(cardIdx - 1);
                int[] theme = THEME_COLORS[(cardIdx - 1) % THEME_COLORS.length];

                card.setBackgroundResource(R.drawable.bg_turntable_card);
                GradientDrawable artBg = new GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        new int[]{theme[0], theme[1]});
                artBg.setCornerRadius(dp(12));
                artBox.setBackgroundDrawable(artBg);

                // Subtle center emblem circle
                LinearLayout discRing = new LinearLayout(getContext());
                discRing.setOrientation(LinearLayout.VERTICAL);
                discRing.setGravity(Gravity.CENTER);
                GradientDrawable ringBg = new GradientDrawable();
                ringBg.setShape(GradientDrawable.OVAL);
                ringBg.setColor(0x1FFFFFFF);
                ringBg.setStroke(dp(1), Color.argb(90, Color.red(theme[2]), Color.green(theme[2]), Color.blue(theme[2])));
                discRing.setBackgroundDrawable(ringBg);
                int emblemSize = Math.round(artSize * 0.44f);
                artBox.addView(discRing, new LayoutParams(emblemSize, emblemSize, Gravity.CENTER));

                String initials = pl.name.length() >= 2 ? pl.name.substring(0, 2).toUpperCase() : pl.name.toUpperCase();
                TextView initTv = new TextView(getContext());
                initTv.setText(initials);
                initTv.setTextColor(0xFFFFFFFF);
                initTv.setTextSize(13f);
                initTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
                discRing.addView(initTv);

                TextView badge = new TextView(getContext());
                badge.setText("PLAYLIST");
                badge.setTextColor(0xFFFFFFFF);
                badge.setTextSize(7f);
                badge.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                badge.setBackgroundResource(R.drawable.bg_ta_tab_active);
                badge.setPadding(dp(5), dp(1.5f), dp(5), dp(1.5f));
                LayoutParams bLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.LEFT);
                bLp.leftMargin = dp(6);
                bLp.bottomMargin = dp(6);
                artBox.addView(badge, bLp);

                title.setText(pl.name);
                int sz = pl.trackPaths.size();
                sub.setText(sz + (sz == 1 ? " Song" : " Songs"));
                actionPill.setText("Tap to Open");
                actionPill.setBackgroundResource(R.drawable.bg_ta_tab_inactive);
                actionPill.setTextColor(0xFF334155);
            }

            card.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (cardIdx == mSelectedIdx) {
                        if (mListener != null) mListener.onCenterCardClicked(cardIdx);
                    } else {
                        smoothScrollToIndex(cardIdx);
                    }
                }
            });

            LayoutParams cardLp = new LayoutParams(mCardWidthPx, mCardHeightPx, Gravity.CENTER);
            addView(card, cardLp);
            mCardViews.add(card);
        }
    }

    private void layoutCardsForScroll() {
        int total = mCardViews.size();
        if (total == 0) return;

        float normScroll = ((mScrollPos % total) + total) % total;
        View topCard = null;
        float minAbsDiff = Float.MAX_VALUE;
        View secondCard = null;
        float secondAbsDiff = Float.MAX_VALUE;

        for (int i = 0; i < total; i++) {
            View card = mCardViews.get(i);
            float diff = i - normScroll;
            // Shortest cyclic distance in [-total/2, total/2]
            if (diff > total * 0.5f) diff -= total;
            if (diff < -total * 0.5f) diff += total;

            float absDiff = Math.abs(diff);
            if (absDiff < minAbsDiff) {
                secondAbsDiff = minAbsDiff;
                secondCard = topCard;
                minAbsDiff = absDiff;
                topCard = card;
            } else if (absDiff < secondAbsDiff) {
                secondAbsDiff = absDiff;
                secondCard = card;
            }

            if (absDiff > 1.75f) {
                card.setVisibility(View.INVISIBLE);
                continue;
            }
            card.setVisibility(View.VISIBLE);

            float tx = diff * mCardSpacingPx;
            float scale = Math.max(0.68f, 1.0f - absDiff * 0.19f);
            float alpha = Math.max(0f, Math.min(1f, 1.0f - absDiff * 0.52f));

            card.setTranslationX(tx);
            card.setScaleX(scale);
            card.setScaleY(scale);
            card.setAlpha(alpha);
        }

        if (secondCard != null) secondCard.bringToFront();
        if (topCard != null) topCard.bringToFront();
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mDownX = ev.getX();
                mDownY = ev.getY();
                mLastX = mDownX;
                mDragStartScroll = mScrollPos;
                mIsDragging = false;
                if (mVelocityTracker == null) mVelocityTracker = VelocityTracker.obtain();
                else mVelocityTracker.clear();
                mVelocityTracker.addMovement(ev);
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = Math.abs(ev.getX() - mDownX);
                float dy = Math.abs(ev.getY() - mDownY);
                if (dx > mTouchSlop && dx > dy * 0.9f) {
                    mIsDragging = true;
                    if (mSnapAnimator != null) mSnapAnimator.cancel();
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                mIsDragging = false;
                break;
        }
        return super.onInterceptTouchEvent(ev);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (mVelocityTracker == null) mVelocityTracker = VelocityTracker.obtain();
        mVelocityTracker.addMovement(ev);

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mDownX = ev.getX();
                mDownY = ev.getY();
                mLastX = mDownX;
                mDragStartScroll = mScrollPos;
                if (mSnapAnimator != null) mSnapAnimator.cancel();
                return true;

            case MotionEvent.ACTION_MOVE:
                float totalDx = ev.getX() - mDownX;
                if (!mIsDragging && Math.abs(totalDx) > mTouchSlop) {
                    mIsDragging = true;
                    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                }
                if (mIsDragging && mCardSpacingPx > 1f) {
                    mScrollPos = mDragStartScroll - (totalDx / mCardSpacingPx);
                    layoutCardsForScroll();
                }
                mLastX = ev.getX();
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (mIsDragging) {
                    mVelocityTracker.computeCurrentVelocity(1000);
                    float vx = mVelocityTracker.getXVelocity();
                    float deltaDrag = mScrollPos - mDragStartScroll;
                    float target;
                    if (Math.abs(vx) > 380f) {
                        target = (vx < 0) ? (float) Math.ceil(mDragStartScroll + 0.15f)
                                : (float) Math.floor(mDragStartScroll - 0.15f);
                        if (vx < 0 && target <= mDragStartScroll) target = Math.round(mDragStartScroll) + 1;
                        if (vx > 0 && target >= mDragStartScroll) target = Math.round(mDragStartScroll) - 1;
                    } else if (Math.abs(deltaDrag) > 0.24f) {
                        target = Math.round(mDragStartScroll + (deltaDrag > 0 ? 1 : -1));
                    } else {
                        target = Math.round(mDragStartScroll);
                    }
                    animateToContinuous(target);
                }
                mIsDragging = false;
                if (mVelocityTracker != null) {
                    mVelocityTracker.recycle();
                    mVelocityTracker = null;
                }
                return true;
        }
        return super.onTouchEvent(ev);
    }
}
