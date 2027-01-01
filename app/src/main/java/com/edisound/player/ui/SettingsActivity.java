package com.edisound.player.ui;

import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.support.v7.app.ActionBarActivity;
import android.util.DisplayMetrics;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ViewFlipper;

import com.edisound.player.BuildConfig;
import com.edisound.player.R;
import com.edisound.player.data.MusicRepository;
import com.edisound.player.model.Track;
import com.edisound.player.skins.zune.QwertyRotaryDecoder;
import com.edisound.player.skins.zune.TrackpadRotaryWheelDetector;
import com.edisound.player.ui.widget.DialogStyler;
import com.edisound.player.ui.widget.FolderChooserDialog;
import com.edisound.player.ui.widget.LockMarkDrawable;
import com.edisound.player.utils.ThemeUtils;

import java.io.File;
import java.util.List;

public class SettingsActivity extends ActionBarActivity implements MusicRepository.DataObserver {
    public static final String EXTRA_OPEN_SKINS = "extra_open_skins";
    private ViewFlipper mFlipper;
    private ScrollView mCategories;
    private ScrollView mScrollAppearance;
    private TextView mTitle;
    private TextView mModeDefault;
    private TextView mModeRetro;
    private TextView mTxtFolderPath;
    private TextView mTxtTrackCount;
    private Button mBtnChangeFolder;
    private Button mBtnRescan;
    private MusicRepository mRepository;
    private TextView mValueAppearance;
    private TextView mValueLibrary;
    private TextView mValueVolume;
    private TextView mValueAbout;
    private TextView mTxtVolumeValue;
    private SeekBar mSeekVolume;
    private AudioManager mAudioManager;
    private TextView mRetroAccentLabel;
    private LinearLayout mRetroAccentSwatches;
    private TextView mRetroAccentValue;
    private TextView mRetroSecondaryAccentLabel;
    private LinearLayout mRetroSecondaryAccentSwatches;
    private TextView mRetroSecondaryAccentValue;
    private TextView mSkinDefault;
    private TextView mSkinTurntable;
    private TextView mSkinZune;
    private TextView mSkinScanStatus;
    private boolean mThemeUpdating;
    private static final int[] RETRO_SWATCH_IDS = { R.id.swatch_accent_emerald, R.id.swatch_accent_lime, R.id.swatch_accent_amber, R.id.swatch_accent_yellow, R.id.swatch_accent_crimson, R.id.swatch_accent_coral, R.id.swatch_accent_cyan, R.id.swatch_accent_blue, R.id.swatch_accent_ultraviolet, R.id.swatch_accent_magenta, R.id.swatch_accent_mint, R.id.swatch_accent_white };
    private static final int[] RETRO_SECONDARY_SWATCH_IDS = { R.id.swatch_secondary_0, R.id.swatch_secondary_1, R.id.swatch_secondary_2, R.id.swatch_secondary_3, R.id.swatch_secondary_4, R.id.swatch_secondary_5, R.id.swatch_secondary_6, R.id.swatch_secondary_7, R.id.swatch_secondary_8, R.id.swatch_secondary_9, R.id.swatch_secondary_10, R.id.swatch_secondary_11 };
    private static final String[] RETRO_SWATCH_HEX = ThemeUtils.RETRO_TERMINAL_HEX;

    // Support Project components
    private Bitmap mThumbnailBitmap;
    private ImageView mImgQrisThumbnail;
    private View mCardQrisThumbnail;
    private Button mBtnOpenSociaBuzz;

    // Physical QWERTY & Q20 Optical Trackpad State
    private final QwertyRotaryDecoder mRotaryDecoder = new QwertyRotaryDecoder();
    private final TrackpadRotaryWheelDetector mTrackpadDetector = new TrackpadRotaryWheelDetector();
    private final TrackpadRotaryWheelDetector.Listener mTrackpadListener = new TrackpadRotaryWheelDetector.Listener() {
        @Override
        public void onRotaryTick(int direction) {
            stepSettingsScrollOrCategory(direction);
        }

        @Override
        public void onLinearVertical(int direction) {
            stepSettingsScrollOrCategory(direction);
        }

        @Override
        public void onLinearHorizontal(int direction) {
            if (direction < 0 && mFlipper != null && mFlipper.getVisibility() == View.VISIBLE) {
                showCategories();
            }
        }

        @Override
        public void onCenterClick() {
            mRotaryDecoder.reset();
            activateFocusedSettingsItem();
        }
    };
    private View[] mCategoryCards;
    private int mFocusedCategoryIndex = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeUtils.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        mRepository = MusicRepository.getInstance(this);
        mRepository.addObserver(this);
        initViews();
        setupCategories();
        setupAppearance();
        setupLibrary();
        setupVolume();
        setupSupport();
        if (getIntent() != null && getIntent().getBooleanExtra(EXTRA_OPEN_SKINS, false)) {
            showDetail(0, "Appearance");
            if (mScrollAppearance != null) {
                mScrollAppearance.post(new Runnable() {
                    @Override public void run() {
                        if (mScrollAppearance != null) {
                            mScrollAppearance.fullScroll(View.FOCUS_DOWN);
                        }
                    }
                });
            }
        }
    }

    private void initViews() {
        mTitle = (TextView) findViewById(R.id.txt_settings_title);
        mFlipper = (ViewFlipper) findViewById(R.id.flipper_settings);
        mCategories = (ScrollView) findViewById(R.id.scroll_settings_categories);
        mScrollAppearance = (ScrollView) findViewById(R.id.scroll_settings_appearance);
        ImageButton back = (ImageButton) findViewById(R.id.btn_settings_back);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                if (mFlipper.getVisibility() == View.VISIBLE) showCategories();
                else finish();
            }
        });
        mModeDefault = (TextView) findViewById(R.id.option_mode_default);
        mModeRetro = (TextView) findViewById(R.id.option_mode_retro);
        mValueAppearance = (TextView) findViewById(R.id.value_setting_appearance);
        mValueLibrary = (TextView) findViewById(R.id.value_setting_library);
        mValueVolume = (TextView) findViewById(R.id.value_setting_volume);
        mValueAbout = (TextView) findViewById(R.id.value_setting_about);
        mTxtVolumeValue = (TextView) findViewById(R.id.txt_settings_volume_value);
        mSeekVolume = (SeekBar) findViewById(R.id.seekbar_settings_volume);
        mAudioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        mRetroAccentLabel = (TextView) findViewById(R.id.txt_retro_accent_label);
        mRetroAccentSwatches = (LinearLayout) findViewById(R.id.retro_accent_swatches);
        mRetroAccentValue = (TextView) findViewById(R.id.txt_retro_accent_value);
        mRetroSecondaryAccentLabel = (TextView) findViewById(R.id.txt_retro_secondary_accent_label);
        mRetroSecondaryAccentSwatches = (LinearLayout) findViewById(R.id.retro_secondary_accent_swatches);
        mRetroSecondaryAccentValue = (TextView) findViewById(R.id.txt_retro_secondary_accent_value);
        mSkinDefault = (TextView) findViewById(R.id.option_skin_default);
        mSkinTurntable = (TextView) findViewById(R.id.option_skin_turntable);
        mSkinZune = (TextView) findViewById(R.id.option_skin_zune);
        mSkinScanStatus = (TextView) findViewById(R.id.txt_skin_scan_status);
        updateCategoryValues();
    }

    private void setupCategories() {
        findViewById(R.id.card_setting_appearance).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { showDetail(0, "Appearance"); }
        });
        findViewById(R.id.card_setting_library).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { showDetail(1, "Library & Storage"); updateLibraryInfo(); }
        });
        View cardVolume = findViewById(R.id.card_setting_volume);
        if (cardVolume != null) {
            cardVolume.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) { showDetail(4, "Volume"); updateVolumeUi(); }
            });
        }
        findViewById(R.id.card_setting_about).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { showDetail(2, "About EdiSound"); }
        });
        findViewById(R.id.card_setting_keyboard).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                showInfo("Physical Keyboard", "Space: Play/Pause\nN: Next track\nP: Previous track\nL: Lyrics\nS: Search library");
            }
        });

        View cardSupport = findViewById(R.id.card_setting_support);
        if (cardSupport != null) {
            cardSupport.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) { showDetail(3, "Support Project"); }
            });
            cardSupport.setOnKeyListener(new View.OnKeyListener() {
                @Override public boolean onKey(View v, int keyCode, KeyEvent event) {
                    if (event.getAction() == KeyEvent.ACTION_UP &&
                        (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER)) {
                        showDetail(3, "Support Project");
                        return true;
                    }
                    return false;
                }
            });
        }

        mCategoryCards = new View[] {
                findViewById(R.id.card_setting_appearance),
                findViewById(R.id.card_setting_library),
                cardVolume,
                findViewById(R.id.card_setting_keyboard),
                findViewById(R.id.card_setting_about),
                cardSupport
        };
        updateCategorySelectionHighlight();

        View btnAboutSupport = findViewById(R.id.btn_about_open_support);
        if (btnAboutSupport != null) {
            btnAboutSupport.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) { showDetail(3, "Support Project"); }
            });
        }
    }

    private void updateCategorySelectionHighlight() {
        if (mCategoryCards == null) return;
        for (int i = 0; i < mCategoryCards.length; i++) {
            View c = mCategoryCards[i];
            if (c == null) continue;
            c.setAlpha(i == mFocusedCategoryIndex ? 1.0f : 0.78f);
        }
    }

    private void showInfo(String title, String message) {
        View content = getLayoutInflater().inflate(R.layout.dialog_message, null);
        ((TextView) content.findViewById(R.id.txt_dialog_title)).setText(title);
        ((TextView) content.findViewById(R.id.txt_dialog_message)).setText(message);
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        dialog.setContentView(content);
        DialogStyler.apply(dialog, this);
        content.findViewById(R.id.btn_dialog_ok).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { dialog.dismiss(); }
        });
        dialog.show();
    }

    private void showDetail(int page, String title) {
        mRotaryDecoder.reset();
        mTrackpadDetector.reset();
        mCategories.setVisibility(View.GONE);
        mFlipper.setVisibility(View.VISIBLE);
        mFlipper.setDisplayedChild(page);
        mTitle.setText(title);
        if (page == 3) {
            loadQrisThumbnail();
        }
    }

    private void showCategories() {
        mRotaryDecoder.reset();
        mTrackpadDetector.reset();
        mFlipper.setVisibility(View.GONE);
        mCategories.setVisibility(View.VISIBLE);
        mTitle.setText(R.string.settings);
        updateCategorySelectionHighlight();
    }

    private boolean isInputActive() {
        View focus = getCurrentFocus();
        if (focus == null || !focus.isShown()) return false;
        if (focus instanceof EditText) return true;
        return focus.onCheckIsTextEditor();
    }

    private void stepSettingsScrollOrCategory(int dir) {
        int stepDir = dir > 0 ? 1 : -1;
        if (mFlipper != null && mFlipper.getVisibility() == View.VISIBLE) {
            View child = mFlipper.getCurrentView();
            if (child instanceof ScrollView) {
                ((ScrollView) child).smoothScrollBy(0, stepDir * dp(44));
            }
        } else if (mCategoryCards != null && mCategoryCards.length > 0) {
            mFocusedCategoryIndex = Math.max(0, Math.min(mCategoryCards.length - 1, mFocusedCategoryIndex + stepDir));
            updateCategorySelectionHighlight();
            View target = mCategoryCards[mFocusedCategoryIndex];
            if (target != null && mCategories != null) {
                target.requestFocus();
                mCategories.smoothScrollTo(0, Math.max(0, target.getTop() - dp(40)));
            }
        }
    }

    private boolean activateFocusedSettingsItem() {
        if (mFlipper != null && mFlipper.getVisibility() == View.VISIBLE) {
            View focus = getCurrentFocus();
            if (focus != null && focus.isClickable()) {
                focus.performClick();
                return true;
            }
        } else if (mCategoryCards != null && mFocusedCategoryIndex >= 0 && mFocusedCategoryIndex < mCategoryCards.length) {
            View card = mCategoryCards[mFocusedCategoryIndex];
            if (card != null) {
                card.performClick();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (!isInputActive()
                && mTrackpadDetector.onMotionEvent(event, android.os.SystemClock.uptimeMillis(), mTrackpadListener)) {
            return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }

    @Override
    public boolean dispatchTrackballEvent(MotionEvent event) {
        if (!isInputActive()
                && mTrackpadDetector.onMotionEvent(event, android.os.SystemClock.uptimeMillis(), mTrackpadListener)) {
            return true;
        }
        return super.dispatchTrackballEvent(event);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (isInputActive()) {
            return super.dispatchKeyEvent(event);
        }
        int action = event.getAction();
        int keyCode = event.getKeyCode();
        long nowMs = android.os.SystemClock.uptimeMillis();

        if (QwertyRotaryDecoder.isRingKeyEvent(event)) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                int step = mRotaryDecoder.decodeMenuStep(event, nowMs);
                if (step != 0) {
                    stepSettingsScrollOrCategory(step);
                }
            }
            return true;
        }

        if (QwertyRotaryDecoder.isSpaceKey(event)) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0
                    && !mRotaryDecoder.isRecentlySpinning(nowMs)) {
                mRotaryDecoder.reset();
                mTrackpadDetector.reset();
                if (activateFocusedSettingsItem()) return true;
            }
            return true;
        }

        if (TrackpadRotaryWheelDetector.isDpadKeyCode(keyCode)) {
            if (action == KeyEvent.ACTION_DOWN) {
                if (keyCode != KeyEvent.KEYCODE_DPAD_CENTER || event.getRepeatCount() == 0) {
                    mTrackpadDetector.onDpadKey(keyCode, nowMs, mTrackpadListener);
                }
            }
            return true;
        }

        if (QwertyRotaryDecoder.isEnterKey(event)) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                mRotaryDecoder.reset();
                mTrackpadDetector.reset();
                if (activateFocusedSettingsItem()) return true;
            }
            return true;
        }

        if (QwertyRotaryDecoder.isBackOrDeleteKey(event)) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                mRotaryDecoder.reset();
                mTrackpadDetector.reset();
                if (mFlipper != null && mFlipper.getVisibility() == View.VISIBLE) {
                    showCategories();
                } else {
                    finish();
                }
            }
            return true;
        }

        return super.dispatchKeyEvent(event);
    }

    @Override
    public void onBackPressed() {
        if (mFlipper != null && mFlipper.getVisibility() == View.VISIBLE) {
            showCategories();
            return;
        }
        super.onBackPressed();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (com.edisound.player.skins.zune.QwertyRotaryDecoder.isBackOrDeleteKey(event)
                || keyCode == KeyEvent.KEYCODE_BACK) {
            if (mFlipper != null && mFlipper.getVisibility() == View.VISIBLE) {
                showCategories();
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    private void setupAppearance() {
        mThemeUpdating = true;
        updateAppearanceChoices();
        mThemeUpdating = false;
        mModeDefault.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { setPlayerMode(ThemeUtils.MODE_DEFAULT); }
        });
        mModeRetro.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { setPlayerMode(ThemeUtils.MODE_RETRO); }
        });
        setupRetroAccentSwatches();
        setupSkinChoices();
    }

    private void setPlayerMode(String mode) {
        ThemeUtils.setPlayerMode(this, mode);
        ThemeUtils.setPlayerSkin(this, ThemeUtils.SKIN_DEFAULT);
        updateAppearanceChoices();
        Toast.makeText(this, "Player mode saved", Toast.LENGTH_SHORT).show();
    }

    private void setupRetroAccentSwatches() {
        if (mRetroAccentSwatches != null) {
            for (int i = 0; i < RETRO_SWATCH_IDS.length; i++) {
                final String hexColor = RETRO_SWATCH_HEX[i];
                View swatch = findViewById(RETRO_SWATCH_IDS[i]);
                if (swatch == null) continue;
                swatch.setBackground(createSwatch(Color.parseColor(hexColor), false));
                swatch.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View view) {
                        ThemeUtils.setRetroAccent(SettingsActivity.this, hexColor);
                        updateAccentSwatches();
                        Toast.makeText(SettingsActivity.this,
                                "Primary: " + ThemeUtils.getRetroAccentLabel(SettingsActivity.this),
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }
        if (mRetroSecondaryAccentSwatches != null) {
            for (int i = 0; i < RETRO_SECONDARY_SWATCH_IDS.length; i++) {
                final String hexColor = RETRO_SWATCH_HEX[i];
                View swatch = findViewById(RETRO_SECONDARY_SWATCH_IDS[i]);
                if (swatch == null) continue;
                swatch.setBackground(createSwatch(Color.parseColor(hexColor), false));
                swatch.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View view) {
                        ThemeUtils.setRetroSecondaryAccent(SettingsActivity.this, hexColor);
                        updateAccentSwatches();
                        Toast.makeText(SettingsActivity.this,
                                "Secondary: " + ThemeUtils.getRetroSecondaryAccentLabel(SettingsActivity.this),
                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
        }
        updateAccentSwatches();
    }

    private GradientDrawable createSwatch(int color, boolean selected) {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.RECTANGLE);
        shape.setColor(color);
        shape.setCornerRadius(dp(5));
        shape.setStroke(dp(selected ? 2 : 1), selected ? Color.WHITE : getResources().getColor(R.color.bg_card_stroke));
        return shape;
    }

    private void updateAccentSwatches() {
        String current = ThemeUtils.getRetroAccent(this);
        for (int i = 0; i < RETRO_SWATCH_IDS.length; i++) {
            View swatch = findViewById(RETRO_SWATCH_IDS[i]);
            if (swatch != null) {
                swatch.setBackground(createSwatch(Color.parseColor(RETRO_SWATCH_HEX[i]), RETRO_SWATCH_HEX[i].equals(current)));
            }
        }
        if (mRetroAccentValue != null) {
            mRetroAccentValue.setText("Primary: " + ThemeUtils.getRetroAccentLabel(this) + "  " + current);
        }

        String secondary = ThemeUtils.getRetroSecondaryAccent(this);
        for (int i = 0; i < RETRO_SECONDARY_SWATCH_IDS.length; i++) {
            View swatch = findViewById(RETRO_SECONDARY_SWATCH_IDS[i]);
            if (swatch != null) {
                swatch.setBackground(createSwatch(Color.parseColor(RETRO_SWATCH_HEX[i]), RETRO_SWATCH_HEX[i].equals(secondary)));
            }
        }
        if (mRetroSecondaryAccentValue != null) {
            mRetroSecondaryAccentValue.setText("Secondary: " + ThemeUtils.getRetroSecondaryAccentLabel(this) + "  " + secondary);
        }
    }
    private void setupSkinChoices() {
        View.OnClickListener defaultClick = new View.OnClickListener() {
            @Override public void onClick(View view) { chooseSkin(ThemeUtils.SKIN_DEFAULT); }
        };
        View.OnClickListener turntableClick = new View.OnClickListener() {
            @Override public void onClick(View view) { chooseSkin(ThemeUtils.SKIN_TURNTABLE_AIR); }
        };
        View.OnClickListener zuneClick = new View.OnClickListener() {
            @Override public void onClick(View view) { chooseSkin(ThemeUtils.SKIN_ZUNE_3D); }
        };
        mSkinDefault.setOnClickListener(defaultClick);
        mSkinTurntable.setOnClickListener(turntableClick);
        mSkinZune.setOnClickListener(zuneClick);
        updateSkinLockState();
    }

    private boolean areAlternateSkinsUnlocked() {
        return ThemeUtils.isSkinsUnlocked(this)
                || (mRepository != null && mRepository.isLibraryScanCompleted() && mRepository.getTrackCount() > 0);
    }

    private void chooseSkin(String skin) {
        if (!ThemeUtils.SKIN_DEFAULT.equals(skin) && !areAlternateSkinsUnlocked()) {
            Toast.makeText(this, "Complete 1st full folder scan to unlock "
                    + (ThemeUtils.SKIN_TURNTABLE_AIR.equals(skin) ? "Turntable Air" : "Zune 3D"),
                    Toast.LENGTH_SHORT).show();
            updateSkinLockState();
            return;
        }
        String current = ThemeUtils.getPlayerSkin(this);
        if (skin.equals(current)) {
            updateAppearanceChoices();
            updateSkinLockState();
            return;
        }
        ThemeUtils.setPlayerSkin(this, skin);
        setResult(RESULT_OK);
        if (!ThemeUtils.SKIN_DEFAULT.equals(skin)) {
            ThemeUtils.setPendingOpenSkinsMenu(this, true);
            finish();
            return;
        }
        updateAppearanceChoices();
        updateSkinLockState();
    }

    private void updateSkinLockState() {
        if (mSkinDefault == null || mSkinTurntable == null || mSkinZune == null) return;
        String skin = ThemeUtils.getPlayerSkin(this);
        boolean unlocked = areAlternateSkinsUnlocked();
        boolean scanning = (mRepository != null && mRepository.isScanning());
        int trackCount = (mRepository != null) ? mRepository.getTrackCount() : 0;

        styleChoice(mSkinDefault, ThemeUtils.SKIN_DEFAULT.equals(skin));
        styleChoice(mSkinTurntable, unlocked && ThemeUtils.SKIN_TURNTABLE_AIR.equals(skin));
        styleChoice(mSkinZune, unlocked && ThemeUtils.SKIN_ZUNE_3D.equals(skin));
        setSkinStyle(mSkinDefault, ThemeUtils.SKIN_DEFAULT.equals(skin), "Default EdiSound Mode", true);
        setSkinStyle(mSkinTurntable, unlocked && ThemeUtils.SKIN_TURNTABLE_AIR.equals(skin), "Turntable Air", unlocked);
        setSkinStyle(mSkinZune, unlocked && ThemeUtils.SKIN_ZUNE_3D.equals(skin), "Zune 3D", unlocked);
        if (mSkinScanStatus != null) {
            if (!unlocked) {
                if (scanning) {
                    mSkinScanStatus.setText("Scanning library (" + trackCount + " tracks)... Finish scan to unlock Skins");
                } else {
                    mSkinScanStatus.setText("Locked: Select & complete 1st full folder scan in Library first");
                }
            } else {
                mSkinScanStatus.setText("Select active player interface");
            }
        }
    }

    private void setSkinStyle(TextView item, boolean active, String label, boolean unlocked) {
        if (!unlocked) {
            item.setText(label);
            item.setAlpha(0.55f);
            LockMarkDrawable lock = new LockMarkDrawable(getResources().getColor(R.color.text_secondary));
            lock.setBounds(0, 0, dp(16), dp(16));
            item.setCompoundDrawables(null, null, lock, null);
        } else {
            item.setText(label);
            item.setAlpha(1f);
            item.setCompoundDrawablesWithIntrinsicBounds(null, null, null, null);
        }
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void updateAppearanceChoices() {
        boolean retro = ThemeUtils.isRetroMode(this);
        styleChoice(mModeDefault, !retro);
        styleChoice(mModeRetro, retro);
        int accentVisibility = retro ? View.VISIBLE : View.GONE;
        if (mRetroAccentLabel != null) mRetroAccentLabel.setVisibility(accentVisibility);
        if (mRetroAccentSwatches != null) mRetroAccentSwatches.setVisibility(accentVisibility);
        if (mRetroAccentValue != null) mRetroAccentValue.setVisibility(accentVisibility);
        if (mRetroSecondaryAccentLabel != null) mRetroSecondaryAccentLabel.setVisibility(accentVisibility);
        if (mRetroSecondaryAccentSwatches != null) mRetroSecondaryAccentSwatches.setVisibility(accentVisibility);
        if (mRetroSecondaryAccentValue != null) mRetroSecondaryAccentValue.setVisibility(accentVisibility);
        if (retro) updateAccentSwatches();
        updateSkinLockState();
    }

    private void styleChoice(TextView choice, boolean selected) {
        if (choice == null) return;
        choice.setSelected(selected);
        choice.setTextColor(getResources().getColor(selected ? R.color.accent_primary : R.color.text_primary));
        choice.setBackgroundResource(selected ? R.drawable.bg_pill_secondary : R.drawable.bg_setting_card);
        String label = choice.getText().toString().replace("   ✓", "");
        choice.setText(label);
    }

    private void setupLibrary() {
        mTxtFolderPath = (TextView) findViewById(R.id.txt_settings_folder_path);
        mTxtTrackCount = (TextView) findViewById(R.id.txt_settings_track_count);
        mBtnChangeFolder = (Button) findViewById(R.id.btn_settings_change_folder);
        mBtnRescan = (Button) findViewById(R.id.btn_settings_rescan);
        updateLibraryInfo();
        mBtnChangeFolder.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                String current = mRepository.getSavedFolder();
                new FolderChooserDialog(SettingsActivity.this, current, new FolderChooserDialog.OnFolderSelectedListener() {
                    @Override public void onFolderSelected(File folder) {
                        mRepository.scanFolderAsync(folder.getAbsolutePath());
                        updateLibraryInfo();
                        Toast.makeText(SettingsActivity.this, "Folder selected: " + folder.getName(), Toast.LENGTH_SHORT).show();
                    }
                }).show();
            }
        });
        mBtnRescan.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                mRepository.rescanFolderAsync();
                Toast.makeText(SettingsActivity.this, "Rescanning music folder...", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupVolume() {
        updateVolumeUi();
        if (mSeekVolume != null) {
            mSeekVolume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser && mAudioManager != null) {
                        int max = mAudioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                        int target = Math.round((progress / 100f) * max);
                        try {
                            mAudioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0);
                        } catch (Throwable ignored) {}
                    }
                    String pct = progress + "%";
                    if (mTxtVolumeValue != null) mTxtVolumeValue.setText(pct);
                    if (mValueVolume != null) mValueVolume.setText(pct);
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {}

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {}
            });
        }
    }

    private void updateVolumeUi() {
        if (mAudioManager == null) return;
        int max = Math.max(1, mAudioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        int cur = mAudioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        int pct = Math.max(0, Math.min(100, Math.round((cur * 100f) / max)));
        if (mSeekVolume != null) mSeekVolume.setProgress(pct);
        if (mTxtVolumeValue != null) mTxtVolumeValue.setText(pct + "%");
        if (mValueVolume != null) mValueVolume.setText(pct + "%");
    }

    private void setupSupport() {
        mImgQrisThumbnail = (ImageView) findViewById(R.id.img_qris_thumbnail);
        mCardQrisThumbnail = findViewById(R.id.card_qris_thumbnail);
        mBtnOpenSociaBuzz = (Button) findViewById(R.id.btn_open_sociabuzz);

        loadQrisThumbnail();

        View.OnClickListener openLightbox = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showQrisLightbox();
            }
        };

        if (mCardQrisThumbnail != null) {
            mCardQrisThumbnail.setOnClickListener(openLightbox);
            mCardQrisThumbnail.setOnKeyListener(new View.OnKeyListener() {
                @Override
                public boolean onKey(View v, int keyCode, KeyEvent event) {
                    if (event.getAction() == KeyEvent.ACTION_UP &&
                        (keyCode == KeyEvent.KEYCODE_ENTER ||
                         keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                         keyCode == KeyEvent.KEYCODE_SPACE)) {
                        showQrisLightbox();
                        return true;
                    }
                    return false;
                }
            });
        }

        if (mBtnOpenSociaBuzz != null) {
            View.OnClickListener openUrl = new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openSociaBuzzUrl();
                }
            };
            mBtnOpenSociaBuzz.setOnClickListener(openUrl);
            mBtnOpenSociaBuzz.setOnKeyListener(new View.OnKeyListener() {
                @Override
                public boolean onKey(View v, int keyCode, KeyEvent event) {
                    if (event.getAction() == KeyEvent.ACTION_UP &&
                        (keyCode == KeyEvent.KEYCODE_ENTER ||
                         keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                         keyCode == KeyEvent.KEYCODE_SPACE)) {
                        openSociaBuzzUrl();
                        return true;
                    }
                    return false;
                }
            });
        }
    }

    private void openSociaBuzzUrl() {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://sociabuzz.com/irfanae"));
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No browser found. Visit sociabuzz.com/irfanae", Toast.LENGTH_LONG).show();
        }
    }

    private void loadQrisThumbnail() {
        if (mImgQrisThumbnail == null) return;
        if (mThumbnailBitmap == null || mThumbnailBitmap.isRecycled()) {
            // Memory safe load for 64MB Dalvik heap (bounded to 240px, RGB_565)
            mThumbnailBitmap = decodeSampledBitmapFromResource(getResources(), R.drawable.qris_support, 240, 240);
        }
        if (mThumbnailBitmap != null) {
            mImgQrisThumbnail.setImageBitmap(mThumbnailBitmap);
        }
    }

    private void showQrisLightbox() {
        final Dialog dialog = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen);
        dialog.setContentView(R.layout.dialog_qris_zoom);

        DisplayMetrics dm = getResources().getDisplayMetrics();
        final int targetW = (int) (dm.widthPixels * 0.70f);
        final int targetH = (int) (dm.heightPixels * 0.70f);

        FrameLayout whiteFrame = (FrameLayout) dialog.findViewById(R.id.frame_qris_white);
        if (whiteFrame != null) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) whiteFrame.getLayoutParams();
            lp.width = targetW;
            lp.height = targetH;
            whiteFrame.setLayoutParams(lp);

            // Tapping inside the white QRIS image frame does NOT close it
            whiteFrame.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    // Intentionally consumed
                }
            });
        }

        final ImageView ivZoom = (ImageView) dialog.findViewById(R.id.img_qris_zoomed);
        // Load zoom bitmap safely bounded to max 600px with RGB_565
        final Bitmap zoomBitmap = decodeSampledBitmapFromResource(getResources(), R.drawable.qris_support, Math.min(600, targetW), Math.min(600, targetH));
        if (ivZoom != null && zoomBitmap != null) {
            ivZoom.setImageBitmap(zoomBitmap);
        }

        // Tapping anywhere on the dark backdrop outside the white QRIS container immediately dismisses the dialog
        View root = dialog.findViewById(R.id.layout_lightbox_root);
        if (root != null) {
            root.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dialog.dismiss();
                }
            });
        }

        // Strict keyboard dismissal: Space, Backspace, Escape, Back dismiss dialog
        dialog.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(DialogInterface d, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_UP) {
                    if (keyCode == KeyEvent.KEYCODE_SPACE ||
                        keyCode == KeyEvent.KEYCODE_DEL ||
                        keyCode == KeyEvent.KEYCODE_ESCAPE ||
                        keyCode == KeyEvent.KEYCODE_BACK) {
                        dialog.dismiss();
                        return true;
                    }
                }
                return false;
            }
        });

        // Recycle temporary bitmap cleanly when the zoom dialog closes
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                if (ivZoom != null) {
                    ivZoom.setImageDrawable(null);
                }
                if (zoomBitmap != null && !zoomBitmap.isRecycled()) {
                    zoomBitmap.recycle();
                }
            }
        });

        dialog.show();
    }

    public static Bitmap decodeSampledBitmapFromResource(android.content.res.Resources res, int resId, int reqWidth, int reqHeight) {
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeResource(res, resId, options);

            int inSampleSize = 1;
            if (options.outHeight > reqHeight || options.outWidth > reqWidth) {
                final int halfHeight = options.outHeight / 2;
                final int halfWidth = options.outWidth / 2;
                while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                    inSampleSize *= 2;
                }
            }

            options.inSampleSize = Math.max(1, inSampleSize);
            options.inJustDecodeBounds = false;
            options.inPreferredConfig = Bitmap.Config.RGB_565;
            options.inPurgeable = true;
            return BitmapFactory.decodeResource(res, resId, options);
        } catch (Throwable t) {
            return null;
        }
    }

    private void updateLibraryInfo() {
        if (mTxtFolderPath != null) {
            String path = mRepository.getSavedFolder();
            mTxtFolderPath.setText(path != null && !path.trim().isEmpty() ? path : "(No folder selected)");
        }
        if (mTxtTrackCount != null) mTxtTrackCount.setText("Total songs: " + mRepository.getTrackCount());
        if (mValueLibrary != null) mValueLibrary.setText(mRepository.getTrackCount() + " TRACKS");
    }

    private void updateCategoryValues() {
        if (mValueAppearance != null) {
            String skin = ThemeUtils.getPlayerSkin(this);
            if (ThemeUtils.SKIN_TURNTABLE_AIR.equals(skin)) mValueAppearance.setText("TURNTABLE");
            else if (ThemeUtils.SKIN_ZUNE_3D.equals(skin)) mValueAppearance.setText("ZUNE 3D");
            else mValueAppearance.setText(ThemeUtils.isRetroMode(this) ? "RETRO" : "DEFAULT");
        }
        if (mValueAbout != null) mValueAbout.setText(BuildConfig.VERSION_NAME);
    }

    @Override protected void onResume() {
        super.onResume();
        updateCategoryValues();
        if (mRepository != null) updateLibraryInfo();
    }

    private void recreateActivity() {
        finish();
        startActivity(getIntent());
    }

    @Override public void onDataLoaded(List<Track> tracks) { updateLibraryInfo(); updateSkinLockState(); }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (mRepository != null) mRepository.removeObserver(this);
        if (mThumbnailBitmap != null && !mThumbnailBitmap.isRecycled()) {
            mThumbnailBitmap.recycle();
            mThumbnailBitmap = null;
        }
        if (mImgQrisThumbnail != null) {
            mImgQrisThumbnail.setImageDrawable(null);
        }
    }
}
