package com.edisound.player.ui;

import com.edisound.player.App;

import android.content.BroadcastReceiver;
import android.content.ComponentCallbacks2;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.TransitionDrawable;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.animation.ValueAnimator;
import android.support.v7.app.ActionBarActivity;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewStub;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ViewFlipper;
import android.widget.ScrollView;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.LinearInterpolator;

import com.edisound.player.R;
import com.edisound.player.data.MusicRepository;
import com.edisound.player.data.MusicScanner;
import com.edisound.player.data.CustomPlaylistStore;
import com.edisound.player.data.PlaybackStatsStore;
import com.edisound.player.lyrics.LrcParser;
import com.edisound.player.lyrics.LyricsResolver;
import com.edisound.player.lyrics.LyricsAdapter;
import com.edisound.player.model.LyricLine;
import com.edisound.player.model.Track;
import com.edisound.player.service.PlaybackService;
import com.edisound.player.ui.widget.FolderChooserDialog;
import com.edisound.player.ui.widget.DialogStyler;
import com.edisound.player.ui.widget.RoundedArtworkView;
import com.edisound.player.utils.AlbumArtHelper;
import com.edisound.player.utils.AlbumArtMemoryCache;
import com.edisound.player.utils.ThemeUtils;
import com.edisound.player.utils.TimeUtils;
import com.edisound.player.utils.ZuneAlbumArtCache;
import com.edisound.player.skins.turntable.FrostedTurntableView;
import com.edisound.player.skins.turntable.MarketAsset;
import com.edisound.player.skins.turntable.MarketAssetsData;
import com.edisound.player.skins.turntable.MarketAssetAdapter;
import com.edisound.player.skins.turntable.MarketOscilloscopeView;
import com.edisound.player.skins.turntable.TaCardsCarouselView;
import com.edisound.player.skins.zune.QwertyRotaryDecoder;
import com.edisound.player.skins.zune.TrackpadRotaryWheelDetector;
import com.edisound.player.skins.zune.ZuneBlurHelper;
import com.edisound.player.skins.zune.ZuneCoverFlowView;
import com.edisound.player.skins.zune.ZuneKenBurnsView;
import com.edisound.player.skins.zune.ZuneLyricWaveView;

import android.graphics.Typeface;
import android.net.Uri;
import android.util.Log;
import android.widget.HorizontalScrollView;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Main Activity for EdiSound.
 * Supports BlackBerry Q10 720x720 1:1 square display with zero vertical clipping.
 * Features:
 * - Auxio-inspired Material You/M3 tonal aesthetic (Default Mode)
 * - Retro Deck DAC/DAP green phosphor LCD mode
 * - Synced LRC lyrics with click-to-seek
 * - Physical QWERTY keyboard shortcuts
 */
public class MainActivity extends ActionBarActivity implements MusicRepository.DataObserver {

    private static final String TAG = "MainActivity";

    private static final int PAGE_LIBRARY = 0;
    private static final int PAGE_NOW_PLAYING = 1;
    private static final int PAGE_LYRICS = 2;

    private ViewFlipper mViewFlipper;
    private MusicRepository mRepository;
    private PlaybackService mService;
    private boolean mIsBound = false;

    private String mActiveTheme;
    private String mActivePlayerMode;
    private String mActivePlayerSkin;

    // Library Views
    private ListView mListTracks;
    private TrackAdapter mTrackAdapter;
    private ListView mListHomeSuggested;
    private View mHomeHeader;
    private HomeSuggestedAdapter mHomeSuggestedAdapter;
    private HomeSuggestedAdapter mHomeCarouselAdapter;
    private LinearLayout mHomeCarousel;
    private android.widget.HorizontalScrollView mHomeCarouselScrollView;
    private List<Track> mHomeCarouselTracks = Collections.emptyList();
    private int mHomeCarouselRenderedCount;
    private int mHomeCarouselGeneration;
    private TextView mTxtSuggestedScanning;
    private View mHomeFooter;
    private LinearLayout mMostPlayedRows, mFavoriteRows;
    private PlaybackStatsStore mPlaybackStats;
    private final android.os.Handler mHomeStatsHandler = new android.os.Handler(Looper.getMainLooper());
    private final ExecutorService mHomeStatsExecutor = Executors.newSingleThreadExecutor();
    private boolean mActivityDestroyed;
    private AlphaAnimation mScanningPulse;
    private TextView mTxtTrackCount;
    private LinearLayout mLayoutSearchBar;
    private EditText mEditSearch;
    private ImageButton mBtnSearchToggle;
    private ImageButton mBtnCloseSearch;
    private ImageButton mBtnHeaderRescan;
    private ImageButton mBtnHeaderSettings;
    private LinearLayout mLayoutMiniPlayer;
    private ImageView mImgMiniArt;
    private TextView mTxtMiniTitle;
    private TextView mTxtMiniArtist;
    private ImageView mBtnMiniPlayPause;
    private ImageButton mBtnMiniNext;
    private LinearLayout mLayoutEmpty;

    // SonicPlay 3-Tab Navigation (Home, Playlists, Songs)
    private ViewFlipper mFlipperLibraryTabs;
    private View mNavTabHome;
    private View mNavTabPlaylists;
    private View mNavTabSongs;
    private TextView mTxtNavHome;
    private TextView mTxtNavPlaylists;
    private TextView mTxtNavSongs;
    private TextView mTxtMiniSpec;
    private FrameLayout mContainerMiniPlayPause;

    // Home Tab Recent Cards & Actions
    private View mCardRecent1, mCardRecent2, mCardRecent3;
    private ImageView mImgRecent1, mImgRecent2, mImgRecent3;
    private View mBtnRecentPlay1, mBtnRecentPlay2, mBtnRecentPlay3;
    private TextView mTxtRecentTitle1, mTxtRecentTitle2, mTxtRecentTitle3;
    private TextView mTxtRecentArtist1, mTxtRecentArtist2, mTxtRecentArtist3;
    private Track mRecentTrack1, mRecentTrack2, mRecentTrack3;

    // Playlists Tab (Smart Playlists Format Cards)
    private View mCardFormatOpus;
    private View mCardFormatFavorites;
    private View mCardFormatFlac;
    private View mCardFormatMp3;
    private View mCardFormatAac;
    private View mCardFormatWav;
    private View mCardFormatOgg;
    private TextView mTxtCountOpus;
    private TextView mTxtCountFlac;
    private TextView mTxtCountMp3;
    private TextView mTxtCountAac;
    private TextView mTxtCountWav;
    private TextView mTxtCountOgg;
    private CustomPlaylistStore mCustomPlaylistStore;
    private LinearLayout mCustomPlaylistContainer;
    private TextView mTxtNoCustomPlaylists;

    // SonicPlay Now Playing Controls & Quick Actions
    private TextView mTxtPlayerFormatBadge;
    private TextView mTxtPlayerSpec;
    private TextView mTxtPlayerAudioMode;
    private TextView mTxtPlayerAlbumBadge;
    private View mBtnPlayerHandle;
    private View mBtnSleepTimer;
    private View mBtnQuickFav;
    private ImageView mImgQuickFav;
    private TextView mTxtQuickFav;
    private View mBtnQuickLyrics;
    private ImageView mImgQuickLyrics;
    private TextView mTxtQuickLyrics;
    private View mBtnQuickRetro;
    private ImageView mImgQuickRetro;
    private TextView mTxtQuickRetro;
    private View mBtnQuickLibrary;
    private ImageView mImgQuickLibrary;
    private TextView mTxtQuickLibrary;

    // Now Playing Mode Flipper & Root Containers
    private ViewFlipper mFlipperNowPlayingStyle;
    private View mContainerDefaultEdisound;
    private View mContainerTurntableAir;
    private View mLayoutZuneVirtualWheelDock;
    private com.edisound.player.skins.zune.ZuneVirtualRotaryWheelView mViewZuneVirtualWheel;
    private View mBtnZuneRotaryBack;
    private boolean mIsFullTouchPortrait = false;
    private int mLastRootW = -1;
    private int mLastRootH = -1;

    private View mContainerZune3D;

    // Turntable Air Full Skin Components
    private ViewFlipper mFlipperTaMain;
    private TextView mBtnTaTabList;
    private TextView mBtnTaTabCards;
    private TextView mBtnTaTabMarket;
    private TextView mBtnTaTabSettings;
    private ImageButton mBtnTaSearchToggle;
    private View mLayoutTaSearchBar;
    private EditText mEditTaSearch;
    private ImageButton mBtnTaSearchClear;
    private ListView mListTaTracks;
    private TextView mBtnTaMktIdx;
    private TextView mBtnTaMktGlobal;
    private TextView mBtnTaMktCrypto;
    private TextView mBtnTaMktForex;
    private TextView mBtnTaVizBass;
    private TextView mBtnTaVizMid;
    private TextView mBtnTaVizFull;
    private TextView mBtnTaVizWave;
    private TextView mBtnTaVizMax;
    private View mCardTaMarketMain;
    private View mLayoutTaMarketLyrics;
    private ListView mListTaMarketLyrics;
    private MarketOscilloscopeView mViewTaMarketOscilloscope;
    private TextView mTxtTaMktTicker;
    private TextView mTxtTaMktName;
    private TextView mTxtTaMktPrice;
    private TextView mTxtTaMktChange;
    private View mBarTaTopHeader;
    private View mViewTaTopDivider;
    private View mLayoutTaScanBanner;
    private TextView mTxtTaScanStatus;
    private TextView mTxtTaScanPct;
    private ProgressBar mProgressTaScan;
    private View mBtnTaPlayerBack;
    private TextView mBtnTaToggleLyrics;
    private TextView mBtnTaLyricsBack;
    private TextView mTxtTaLyricsTitle;
    private TextView mTxtTaLyricsArtist;
    private View mLayoutTaPlayerMeta;
    private ViewFlipper mFlipperTaPlayerContent;
    private FrostedTurntableView mViewTaFrostedTurntable;
    private View mLayoutTaLiveLyric;
    private TextView mTxtTaLyric;
    private TextView mTxtTaTitle;
    private TextView mTxtTaArtist;
    private TextView mTxtTaCodec;
    private TextView mTxtTaSampleRate;
    private SeekBar mSeekbarTa;
    private TextView mTxtTaTime;
    private TextView mTxtTaTotalTime;
    private ImageButton mBtnTaShuffle;
    private ImageButton mBtnTaMode;
    private ImageButton mBtnTaPrev;
    private FrameLayout mBtnTaPlayPause;
    private ImageView mImgTaPlayIcon;
    private ImageButton mBtnTaNext;
    private ImageButton mBtnTaFav;
    private ImageButton mBtnTaAddPlaylist;
    private ListView mListTaLyrics;
    private View mLayoutTaMiniPlayer;
    private RoundedArtworkView mImgTaMiniArt;
    private TextView mTxtTaMiniTitle;
    private TextView mTxtTaMiniArtist;
    private ImageButton mBtnTaMiniFav;
    private ImageButton mBtnTaMiniPlayPause;
    private ImageButton mBtnTaMiniPlaylist;
    private ProgressBar mProgressTaMini;
    private int mTaPreviousPage = 0;

    // Turntable Air 1:1 Web Parity Views
    private TextView mTxtTaHeaderTitle;
    private TextView mTxtTaHeaderBadge;
    private ViewFlipper mFlipperTaCards;
    private TextView mTxtTaCardsCollectionsBadge;
    private TaCardsCarouselView mCarouselTaCards;
    private TextView mBtnTaCardsCarouselPrev;
    private TextView mBtnTaCardsCarouselNext;
    private LinearLayout mLayoutTaCardsDots;
    private int mTaSelectedCardIdx = 0;
    private String mTaOpenedCollectionId = null;
    private TextView mBtnTaCardDetailBack;
    private TextView mTxtTaCardDetailTitle;
    private TextView mTxtTaCardDetailSub;
    private TextView mBtnTaCardDetailPlayAll;
    private TextView mBtnTaCardDetailDelete;
    private ListView mListTaCardDetailTracks;
    private TrackAdapter mTaDetailTrackAdapter;

    // Turntable Air Market Parity Views
    private TextView mBtnTaMktFilter;
    private View mBtnTaMktPriceEditTarget;
    private int mTaPriceTapCount = 0;
    private long mTaPriceLastTapMs = 0L;
    private TextView mTxtTaMktEqualsLabel;
    private TextView mTxtTaMktCurrencyUnit;
    private TextView mTxtTaMktSubMeta;
    private TextView mTxtTaMktVizLabel;
    private EditText mEditTaMktAmount;
    private View mBtnTaMktAssetSelector;
    private ImageView mImgTaMktAssetIcon;
    private TextView mTxtTaMktConvertedValue;
    private View mBtnTaMktCurrencySelector;
    private TextView mTxtTaMktTargetFlag;
    private TextView mTxtTaMktTargetCode;
    private TextView mTxtTaMktTargetName;
    private TextView mTxtTaMktQueueStatus;
    private ImageButton mBtnTaMktShuf;
    private ImageButton mBtnTaMktPrev;
    private ImageButton mBtnTaMktNext;
    private String mTaActiveMarketCategory = MarketAssetsData.CAT_IDX;
    private MarketAsset mTaSelectedAsset = null;
    private String mTaTargetCurrency = "IDR";
    private double mTaMarketAmount = 1.0;

    // Turntable Air Settings Parity Views
    private ViewFlipper mFlipperTaSettings;
    private View mBtnTaSkinTurntableCard;
    private View mBtnTaSkinDefaultCard;
    private View mBtnTaSkinZuneCard;
    private TextView mTxtTaSkinTurntableBadge;
    private TextView mRadioTaSkinTurntable;
    private TextView mTxtTaSkinDefaultCheck;
    private TextView mTxtTaSkinZuneCheck;
    private TextView mTxtTaLibFolderPath;
    private TextView mTxtTaLibCount;
    private TextView mTxtTaBrightVal;

    // Zune 3D Full Skin Components
    private ViewFlipper mFlipperZuneMain;
    private TextView mTxtZuneTabCollection;
    private TextView mTxtZuneTabPlayer;
    private TextView mTxtZuneTabPlaylists;
    private TextView mTxtZuneTabSettings;
    private TextView mTxtZuneTabSkins;
    private ZuneKenBurnsView mViewZuneKenBurns;
    private int mZuneKbVariant = 0;
    private String mZuneLastBackdropPath = null;
    private View mLayoutZuneScanBanner;
    private TextView mTxtZuneScanStatus;
    private TextView mTxtZuneScanPct;
    private ProgressBar mProgressZuneScan;
    private boolean mZuneWasScanning = false;
    private String mZuneWallSignature = "";
    private boolean mZuneWallReady = false;
    private boolean mZuneWallPrewarming = false;
    private int mCachedZuneAlbumCount = 0;
    private int mCachedZuneFavCount = 0;
    private Typeface mZuneFontFredoka;
    private Typeface mZuneFontRubik;
    private Typeface mZuneFontRubikBold;
    private ZuneCoverFlowView mViewZuneCoverflow3D;
    private ZuneLyricWaveView mViewZuneLyricWave;
    private RoundedArtworkView mImgZuneCfPrev;
    private RoundedArtworkView mImgZuneCfCurrent;
    private RoundedArtworkView mImgZuneCfNext;
    private TextView mTxtZuneSubSongs;
    private TextView mTxtZuneSubArtists;
    private TextView mTxtZuneSubAlbums;
    private ListView mListZuneTracks;
    private RoundedArtworkView mImgZuneMainArt;
    private TextView mTxtZuneMainSpec;
    private TextView mTxtZuneMainTitle;
    private TextView mTxtZuneMainArtist;
    private SeekBar mSeekbarZuneMain;
    private TextView mTxtZuneMainTime;
    private TextView mBtnZuneMainShuf;
    private ImageButton mBtnZuneMainPrev;
    private FrameLayout mBtnZuneMainPlayPause;
    private ImageView mImgZuneMainPlayIcon;
    private ImageButton mBtnZuneMainNext;
    private TextView mBtnZuneMainRep;
    private TextView mBtnZuneMainFav;
    private TextView mBtnZuneMainLyrics;
    private View mCardZunePlLiked;
    private TextView mTxtZunePlLikedCount;
    private View mCardZunePlOpus;
    private TextView mTxtZunePlOpusCount;
    private View mCardZunePlFlac;
    private TextView mTxtZunePlFlacCount;
    private View mBtnZuneGotoSkins;
    private View mBtnZuneSkinDefault;
    private View mBtnZuneSkinZune;
    private View mBtnZuneSkinTurntable;
    private TextView mTxtZuneSkinDefaultTri;
    private TextView mTxtZuneSkinDefaultBadge;
    private TextView mTxtZuneSkinZuneTri;
    private TextView mTxtZuneSkinZuneBadge;
    private TextView mTxtZuneSkinTurntableTri;
    private TextView mTxtZuneSkinTurntableBadge;
    private TextView mBtnZuneSkinsOk;
    private TextView mBtnZuneLyricsBack;
    private ListView mListZuneLyrics;
    private String mZuneSelectedSkin = ThemeUtils.SKIN_ZUNE_3D;

    // Additional Zune 3D Panorama & Subsystem Views
    private HorizontalScrollView mScrollZuneHeader;
    private TextView mTxtZuneTabPhotos;
    private View mBtnZuneMenuWall;
    private View mBtnZuneMenuPlayAlbum;
    private View mBtnZuneMenuShuffle;
    private View mBtnZuneMenuNowPlaying;
    private TextView mTxtZuneMenuWallChip;
    private TextView mTxtZuneMenuAlbumChip;
    private TextView mTxtZuneMenuNpChip;
    private View mCardZuneMusicQuickplay;
    private TextView mTxtZuneQuickplayTitle;
    private TextView mTxtZuneQuickplayArtist;
    private View mBtnZuneMenuGallery;
    private View mBtnZuneMenuAddPhoto;
    private View mBtnZuneMenuWallpaperMode;
    private TextView mTxtZuneGalleryCount;
    private TextView mTxtZuneWallpaperModeChip;
    private View mCardZunePhotoPreview;
    private ImageView mImgZunePhotoPreview;
    private View mBtnZuneSetLibrary;
    private View mBtnZuneSetBrightness;
    private View mBtnZuneSetKeyboard;
    private View mBtnZuneSetAbout;
    private TextView mTxtZuneSetSkinChip;
    private TextView mTxtZuneSetLibraryChip;
    private TextView mTxtZuneSetBrightnessChip;
    private View mCardZunePlCreate;
    private TextView mTxtZuneMainAlbum;
    private TextView mBtnZuneMainPlaylist;
    private TextView mTxtZuneMainTimeRem;
    private View mCardZuneSupport;
    private View mCardZuneSupportQris;
    private ImageView mImgZuneQrisThumb;
    private TextView mBtnZuneSupportBack;
    private TextView mBtnZuneSkinsBack;
    private TextView mBtnZuneSociabuzz;

    // First-Run Skin Selector Onboarding (Hero Peeking Carousel)
    private View mOnboardingOverlay;
    private com.edisound.player.ui.widget.SkinCarouselOnboardingView mOnboardingCarousel;
    private android.widget.Button mBtnOnboardingConfirm;
    private int mOnboardingSelectedIdx = 0;

    private static final int REQ_PICK_ZUNE_PHOTO = 9011;
    private com.edisound.player.skins.zune.ZunePhotoStore mZunePhotoStore;
    private TextView mTxtZunePhotoName;
    private TextView mTxtZunePhotoModeSub;
    private TextView mTxtZuneNpLyricCur;
    private TextView mTxtZuneNpLyricNext;
    private boolean mZuneLyricsInlineActive = false;
    private ZuneCoverFlowView mViewZuneWallCoverflow;
    private TextView mTxtZuneWallAlbum;
    private TextView mTxtZuneWallArtist;
    private TextView mTxtZuneWallCounter;
    private TextView mBtnZuneWallBack;
    private final List<List<Track>> mZuneAlbumGroups = new ArrayList<List<Track>>();
    private final List<String> mZuneAlbumTitles = new ArrayList<String>();
    private final List<String> mZuneAlbumArtists = new ArrayList<String>();
    private final Runnable mZuneWallpaperShuffleRunnable = new Runnable() {
        @Override
        public void run() {
            if (ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin) && mZunePhotoStore != null && mZunePhotoStore.isShuffleMode() && mZunePhotoStore.getPhotoCount() > 1) {
                mZunePhotoStore.advanceShuffleWallpaper();
                refreshZunePhotoWallpaper(true);
                mHandler.postDelayed(this, 10000L);
            }
        }
    };

    // Global Physical QWERTY Rotary Ring Decoder & Q20 Trackpad Engine + 1:1 Zune 3D UI State
    private final QwertyRotaryDecoder mRotaryDecoder = new QwertyRotaryDecoder();
    private final TrackpadRotaryWheelDetector mTrackpadDetector = new TrackpadRotaryWheelDetector();
    private final TrackpadRotaryWheelDetector.Listener mTrackpadListener = new TrackpadRotaryWheelDetector.Listener() {
        @Override
        public void onRotaryTick(int direction) {
            if (ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin) && mFlipperZuneMain != null) {
                handleZuneRotaryStep(direction);
            } else {
                handleNonZuneRotaryStep(direction);
            }
        }

        @Override
        public void onLinearVertical(int direction) {
            if (ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin) && mFlipperZuneMain != null) {
                if (mFlipperZuneMain.getDisplayedChild() == 4) {
                    if (!mZuneLyricsInlineActive) {
                        stepZuneAlbumTrack(direction);
                    }
                } else {
                    handleZuneRotaryStep(direction);
                }
            } else {
                handleNonZuneRotaryStep(direction);
            }
        }

        @Override
        public void onLinearHorizontal(int direction) {
            if (ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin) && mFlipperZuneMain != null) {
                handleZuneHorizontalStep(direction);
            } else {
                handleNonZuneHorizontalStep(direction);
            }
        }

        @Override
        public void onCenterClick() {
            mRotaryDecoder.reset();
            if (ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin) && mFlipperZuneMain != null) {
                handleZuneSelect();
            } else {
                handleNonZuneCenterClick();
            }
        }
    };
    private ScrollView mScrollZuneSettings;
    private ScrollView mScrollZunePlaylists;
    private int mZunePlDetailFocus = 0;
    private final ExecutorService mZuneWallCoordinatorExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService mZuneWallExecutor = Executors.newFixedThreadPool(
            Math.max(2, Runtime.getRuntime().availableProcessors()));
    private volatile int mZuneWallLoadGen = 0;

    private int mZuneMusicFocus = 0;
    private int mZunePhotosFocus = 0;
    private int mZuneSettingsFocus = 0;
    private int mZunePlaylistsFocus = 0;
    private int mZuneSkinFocus = 1;
    private int mZuneStorageFocus = 0;
    private int mZuneSupportFocus = 0;
    private int mZuneBrightnessVal = 75;
    private int mZuneReturnPage = 0;
    private String mZuneActivePlaylistId = "liked-music";

    private final View[] mZuneMusicRows = new View[4];
    private final TextView[] mZuneMusicTris = new TextView[4];
    private final TextView[] mZuneMusicLbls = new TextView[4];

    private final View[] mZunePhotosRows = new View[3];
    private final TextView[] mZunePhotosTris = new TextView[3];
    private final TextView[] mZunePhotosLbls = new TextView[3];
    private View mLayoutZunePhotoEmpty;

    private final View[] mZuneSettingsRows = new View[7];
    private final TextView[] mZuneSettingsTris = new TextView[7];
    private final TextView[] mZuneSettingsLbls = new TextView[7];

    private LinearLayout mLayoutZuneCustomPlaylists;
    private TextView mTxtZunePlLikedTitle;
    private FrameLayout mBoxZunePlPreviewArt;
    private TextView mTxtZunePlPreviewGlyph;
    private TextView mTxtZunePlPreviewTitle;
    private TextView mTxtZunePlPreviewSub;

    private View mLayoutZuneNpMetaBlock;
    private View mLayoutZuneNpLyricsPanel;
    private ListView mListZuneNpInlineLyrics;
    private TextView mTxtZuneNpLyricsEmpty;
    private ZuneInlineLyricsAdapter mZuneInlineLyricsAdapter;
    private int mZuneLastInlineLyricIdx = -1;







    private TextView mTxtZuneStoragePath;
    private TextView mTxtZuneStorageCount;
    private View mBtnZuneStorageBrowse;
    private View mBtnZuneStorageRescan;
    private TextView mTxtZuneStorageTri0;
    private TextView mTxtZuneStorageTri1;
    private TextView mBtnZuneStorageDone;

    private TextView mTxtZuneBrightSub;
    private TextView mTxtZuneBrightBig;
    private SeekBar mSeekZuneBrightness;
    private TextView mBtnZuneBrightDone;

    private TextView mBtnZuneKeyboardOk;
    private TextView mBtnZuneAboutOk;

    private FrameLayout mBoxZunePlDetailArt;
    private TextView mTxtZunePlDetailGlyph;
    private TextView mTxtZunePlDetailTitle;
    private TextView mTxtZunePlDetailSub;
    private TextView mBtnZunePlPlayAll;
    private TextView mBtnZunePlShuffle;
    private TextView mBtnZunePlAddSongs;
    private TextView mBtnZunePlDelete;
    private ListView mListZunePlDetailTracks;
    private TextView mBtnZunePlDetailBack;
    private ZunePlaylistTracksAdapter mZunePlDetailAdapter;

    private View mLayoutZuneToastHud;
    private TextView mTxtZuneToastMsg;
    private final Runnable mZuneHideToastRunnable = new Runnable() {
        @Override
        public void run() {
            if (mLayoutZuneToastHud != null) {
                mLayoutZuneToastHud.setVisibility(View.GONE);
            }
        }
    };

    private View mLayoutDefaultAuxio;
    private View mLayoutRetroDeck;
    private boolean mIsCurrentlyRetro = false;

    // Now Playing Views (Default Auxio Style)
    private ImageButton mBtnPlayerBack;
    private ImageButton mBtnPlayerLyrics;
    private ImageView mImgPlayerArt;
    private TextView mTxtPlayerTitle;
    private TextView mTxtPlayerArtist;
    private TextView mTxtCurrentTime;
    private TextView mTxtTotalTime;
    private SeekBar mSeekbarPlayback;
    private ImageButton mBtnShuffle;
    private ImageButton mBtnPrev;
    private FrameLayout mContainerPlayPause;
    private ImageView mBtnPlayPause;
    private ImageButton mBtnNext;
    private ImageButton mBtnRepeat;

    // Now Playing Views (Retro Deck Style - Sonicplay DAP)
    private ImageButton mBtnRetroBack;
    private ImageButton mBtnRetroSettings;
    private TextView mTxtRetroPlayStatus;
    private TextView mTxtRetroChipSpec;
    private TextView mTxtRetroTitle;
    private TextView mTxtRetroArtist;
    private TextView mTxtRetroDigitalClock;
    private TextView mTxtRetroTime;
    private TextView mTxtRetroBadge;
    private TextView mTabRetroQueue;
    private TextView mTabRetroLyrics;
    private TextView mTxtRetroTabInfo;
    private ViewFlipper mFlipperRetroContent;
    private ListView mListRetroQueue;
    private ListView mListRetroLyrics;
    private TextView mTxtRetroNoLyrics;
    private RetroQueueAdapter mRetroQueueAdapter;
    private RetroLyricsAdapter mRetroLyricsAdapter;
    private SeekBar mSeekbarRetro;
    private ImageButton mBtnRetroPrev;
    private ImageButton mBtnRetroPlayPause;
    private ImageButton mBtnRetroNext;
    private TextView mBtnRetroShuf;
    private TextView mBtnRetroRep;
    private TextView mBtnRetroPl;

    // Now Playing Views (Turntable Air Style)
    private View mLayoutTurntableAir;
    private ImageButton mBtnTurntableBack;
    private ImageButton mBtnTurntableSettings;
    private View mViewTurntablePlatterBg;
    private RoundedArtworkView mImgTurntableArt;
    private View mViewTurntableSpindle;
    private View mViewTurntableTonearm;
    private TextView mTxtTurntableLyric;
    private TextView mTxtTurntableCodec;
    private TextView mTxtTurntableTitle;
    private TextView mTxtTurntableArtist;
    private SeekBar mSeekbarTurntable;
    private TextView mTxtTurntableTime;
    private ImageButton mBtnTurntableShuf;
    private ImageButton mBtnTurntablePrev;
    private FrameLayout mBtnTurntablePlayPause;
    private ImageView mImgTurntablePlayIcon;
    private ImageButton mBtnTurntableNext;
    private ImageButton mBtnTurntableRep;
    private ImageButton mBtnTurntableFav;
    private ImageButton mBtnTurntableLyrics;
    private ImageButton mBtnTurntablePl;
    private ImageButton mBtnTurntableQueue;
    private ValueAnimator mTurntableDiscAnimator;

    // Now Playing Views (Zune 3D Style)
    private View mLayoutZune3D;
    private ImageButton mBtnZuneBack;
    private ImageButton mBtnZuneSettings;
    private RoundedArtworkView mImgZuneArt;
    private TextView mTxtZuneChipSpec;
    private TextView mTxtZuneTitle;
    private TextView mTxtZuneArtist;
    private SeekBar mSeekbarZune;
    private TextView mTxtZuneTime;
    private TextView mBtnZuneShuf;
    private ImageButton mBtnZunePrev;
    private FrameLayout mBtnZunePlayPause;
    private ImageView mImgZunePlayIcon;
    private ImageButton mBtnZuneNext;
    private TextView mBtnZuneRep;
    private TextView mBtnZuneFav;
    private TextView mBtnZuneLyrics;
    private TextView mBtnZunePl;
    private TextView mBtnZuneQueue;

    private int mLastDefaultPlayerW = -1;
    private int mLastDefaultPlayerH = -1;
    private boolean mLastDefaultAlbumBadgeVisible = false;

    // Lyrics Views
    private ImageButton mBtnLyricsBack;
    private ImageButton mBtnLyricsProviderPrevious;
    private ImageButton mBtnLyricsProviderNext;
    private TextView mTxtLyricsProvider;
    private TextView mTxtStaticLyrics;
    private TextView mTxtStaticLyricsNotice;
    private android.widget.ScrollView mScrollStaticLyrics;
    private TextView mTxtLyricsSongTitle;
    private ListView mListLyrics;
    private TextView mTxtNoLyrics;
    private LyricsAdapter mLyricsAdapter;
    private TextView mTxtLyricsTime;
    private SeekBar mSeekbarLyrics;
    private ImageButton mBtnLyricsPlayPause;

    // Progress update handler
    private final Handler mHandler = new Handler();
    private final Handler lyricHandler = new Handler();
    private ValueAnimator currentScrollAnimator;
    private ValueAnimator currentWaveAnimator;
    private AsyncTask<Track, Void, Bitmap[]> mArtworkTask;
    private AsyncTask<Track, Void, LyricsResolver.Resolution> mLyricsTask;
    private boolean mUserIsSeeking = false;
    private Track mCurrentTrack = null;
    private List<LyricLine> mCurrentLyrics = null;
    private String mLyricsLookupPath;
    private int mLyricsProviderIndex = 0;

    private final ServiceConnection mConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            PlaybackService.LocalBinder binder = (PlaybackService.LocalBinder) service;
            mService = binder.getService();
            mIsBound = true;
            syncWithService();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mIsBound = false;
            mService = null;
        }
    };

    private final BroadcastReceiver mReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (PlaybackService.BROADCAST_TRACK_CHANGED.equals(intent.getAction())) {
                Track track = (Track) intent.getSerializableExtra("track");
                onTrackChanged(track);
            } else if (PlaybackService.BROADCAST_STATE_CHANGED.equals(intent.getAction())) {
                updatePlaybackControls();
            } else if (PlaybackService.BROADCAST_STATS_CHANGED.equals(intent.getAction())) {
                renderHomeStatSections();
            }
        }
    };

    private static final int PROGRESS_INTERVAL_MS = 500; // Seekbar and digital clock every 500ms
    private static final int LYRICS_INTERVAL_MS = 80;    // Smooth synced-lyrics polling for API 18

    private int mLastLyricLineIndex = -1;
    private int mLastRetroLyricLineIndex = -1;

    private final Runnable mProgressRunnable = new Runnable() {
        @Override
        public void run() {
            if (mIsBound && mService != null && mService.isPlaying()) {
                if (!mUserIsSeeking) {
                    long currentPos = mService.getCurrentPosition();
                    long duration = mService.getDuration();
                    updateProgress(currentPos, duration);
                }
                mHandler.postDelayed(this, PROGRESS_INTERVAL_MS);
            }
        }
    };

    private final Runnable mLyricsRunnable = new Runnable() {
        @Override
        public void run() {
            if (mIsBound && mService != null && mService.isPlaying()) {
                if (mCurrentLyrics != null && !mCurrentLyrics.isEmpty()) {
                    long currentPos = mService.getCurrentPosition();
                    syncLyrics(currentPos);
                }
                lyricHandler.postDelayed(this, LYRICS_INTERVAL_MS);
            }
        }
    };

    private void showLastCrashIfAny() {
        try {
            final android.content.SharedPreferences prefs = getSharedPreferences(App.PREF_CRASH, MODE_PRIVATE);
            boolean hasPending = prefs.getBoolean(App.KEY_HAS_PENDING_CRASH, false);
            java.io.File internalFile = new java.io.File(getFilesDir(), App.CRASH_FILE_NAME);
            java.io.File legacyFile = new java.io.File(getFilesDir(), "crash-last.txt");
            java.io.File extFile = null;
            try {
                java.io.File extDir = getExternalFilesDir(null);
                if (extDir != null) extFile = new java.io.File(extDir, App.CRASH_FILE_NAME);
            } catch (Throwable ignored) {}

            java.io.File target = null;
            if (internalFile.exists() && internalFile.length() > 0) target = internalFile;
            else if (extFile != null && extFile.exists() && extFile.length() > 0) target = extFile;
            else if (legacyFile.exists() && legacyFile.length() > 0) target = legacyFile;

            if (!hasPending && target == null) return;
            if (target == null) {
                prefs.edit().putBoolean(App.KEY_HAS_PENDING_CRASH, false).commit();
                return;
            }

            java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(target));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            br.close();
            final String trace = sb.toString().trim();
            if (trace.isEmpty()) {
                prefs.edit().putBoolean(App.KEY_HAS_PENDING_CRASH, false).commit();
                return;
            }

            final java.io.File fInternal = internalFile;
            final java.io.File fLegacy = legacyFile;
            final java.io.File fExt = extFile;

            android.widget.ScrollView scroll = new android.widget.ScrollView(this);
            int pad = dp(12);
            scroll.setPadding(pad, pad, pad, pad);
            android.widget.TextView tv = new android.widget.TextView(this);
            tv.setText(trace);
            tv.setTextSize(11f);
            tv.setTypeface(android.graphics.Typeface.MONOSPACE);
            tv.setTextIsSelectable(true);
            scroll.addView(tv);

            new android.app.AlertDialog.Builder(this)
                    .setTitle("EdiSound Crash Report")
                    .setView(scroll)
                    .setCancelable(false)
                    .setNeutralButton("Copy", new android.content.DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(android.content.DialogInterface dialog, int which) {
                            try {
                                android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                                if (cm != null) {
                                    cm.setPrimaryClip(android.content.ClipData.newPlainText("EdiSound Crash", trace));
                                    Toast.makeText(MainActivity.this, "Crash log copied", Toast.LENGTH_SHORT).show();
                                }
                            } catch (Throwable ignored) {}
                        }
                    })
                    .setPositiveButton("Dismiss", new android.content.DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(android.content.DialogInterface dialog, int which) {
                            prefs.edit().putBoolean(App.KEY_HAS_PENDING_CRASH, false).commit();
                            try { fInternal.delete(); } catch (Throwable ignored) {}
                            try { fLegacy.delete(); } catch (Throwable ignored) {}
                            try { if (fExt != null) fExt.delete(); } catch (Throwable ignored) {}
                        }
                    })
                    .show();
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeUtils.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        showLastCrashIfAny();

        mActiveTheme = ThemeUtils.getTheme(this);
        mIsCurrentlyRetro = ThemeUtils.isRetroMode(this);
        mActivePlayerMode = mIsCurrentlyRetro ? ThemeUtils.MODE_RETRO : ThemeUtils.MODE_DEFAULT;
        mActivePlayerSkin = ThemeUtils.getPlayerSkin(this);

        mRepository = MusicRepository.getInstance(this);
        mCustomPlaylistStore = new CustomPlaylistStore(this);
        mPlaybackStats = new PlaybackStatsStore(this);
        mTrackAdapter = new TrackAdapter(this);
        mLyricsAdapter = new LyricsAdapter(this);
        mRetroQueueAdapter = new RetroQueueAdapter(this);
        mRetroLyricsAdapter = new RetroLyricsAdapter(this);

        // Dynamic aspect-ratio detector (Q10/Q20 1:1 vs Z30 16:9 full-touch portrait)
        final View rootContainer = findViewById(R.id.root_main_container);
        if (rootContainer != null) {
            rootContainer.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override
                public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                           int oldLeft, int oldTop, int oldRight, int oldBottom) {
                    int w = right - left;
                    int h = bottom - top;
                    if (w > 0 && h > 0 && (w != mLastRootW || h != mLastRootH)) {
                        updateFullTouchPortraitLayouts(w, h);
                    }
                }
            });
        }

        // Lazy-inflate ONLY the currently active skin ViewStub!
        applyPlayerSkin();

        boolean needsOnboarding = !ThemeUtils.hasSelectedInitialSkin(this);
        if (needsOnboarding) {
            setupInitialSkinOnboarding();
        }

        mRepository.addObserver(this);

        // Defer initial library loading until after the first UI frame renders so BB10
        // dismisses its launch loading bar immediately instead of stalling on disk I/O.
        if (!needsOnboarding) {
            getWindow().getDecorView().post(new Runnable() {
                @Override
                public void run() {
                    if (!mActivityDestroyed && !isFinishing()) {
                        checkInitialFolder();
                    }
                }
            });
        }

        // Bind PlaybackService without unconditionally starting a sticky background service
        Intent serviceIntent = new Intent(this, PlaybackService.class);
        bindService(serviceIntent, mConnection, Context.BIND_AUTO_CREATE);

        // Register BroadcastReceiver
        IntentFilter filter = new IntentFilter();
        filter.addAction(PlaybackService.BROADCAST_TRACK_CHANGED);
        filter.addAction(PlaybackService.BROADCAST_STATE_CHANGED);
        filter.addAction(PlaybackService.BROADCAST_STATS_CHANGED);
        registerReceiver(mReceiver, filter);
    }

    private void checkInitialFolder() {
        if (mRepository.hasLoadedTracksInMemory()) {
            onDataLoaded(mRepository.getFilteredTracks());
            return;
        }

        final Runnable fallbackMissingCache = new Runnable() {
            @Override
            public void run() {
                if (mActivityDestroyed || isFinishing()) return;
                String savedFolder = mRepository.getSavedFolder();
                if (savedFolder == null || savedFolder.trim().isEmpty() || !(new File(savedFolder).exists())) {
                    promptSelectFolder();
                } else {
                    mRepository.rescanFolderAsync();
                }
            }
        };

        if (mRepository.hasLocalCache()) {
            mRepository.loadFromCacheAsync(fallbackMissingCache);
            return;
        }

        fallbackMissingCache.run();
    }

    private void promptSelectFolder() {
        String current = mRepository.getSavedFolder();
        new FolderChooserDialog(this, current, new FolderChooserDialog.OnFolderSelectedListener() {
            @Override
            public void onFolderSelected(File folder) {
                if (ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin)) {
                    invalidateZuneAlbumWallForScan();
                    mZuneWasScanning = true;
                    mRepository.scanFolderAsync(folder.getAbsolutePath());
                    updateZuneScanBanner();
                    showZuneToast("Scanning: " + folder.getName());
                } else if (ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin)) {
                    clearTaTracksForScan(folder.getAbsolutePath());
                    mRepository.scanFolderAsync(folder.getAbsolutePath());
                    updateTaScanBanner();
                } else {
                    mRepository.scanFolderAsync(folder.getAbsolutePath());
                    Toast.makeText(MainActivity.this, "Scanning: " + folder.getName(), Toast.LENGTH_SHORT).show();
                }
            }
        }).show();
    }

    private void rescanOrPromptFolder() {
        String saved = mRepository.getSavedFolder();
        if (saved == null || saved.trim().isEmpty() || !(new File(saved).exists())) {
            promptSelectFolder();
        } else {
            mRepository.rescanFolderAsync();
            Toast.makeText(this, "Rescanning music folder...", Toast.LENGTH_SHORT).show();
        }
    }

    private void initLibraryViews() {
        mListHomeSuggested = (ListView) findViewById(R.id.tab_view_home);
        if (mListHomeSuggested != null) {
            mHomeHeader = getLayoutInflater().inflate(R.layout.view_home_header, mListHomeSuggested, false);
            if (mHomeHeader != null) {
                mListHomeSuggested.addHeaderView(mHomeHeader, null, false);
                mTxtSuggestedScanning = (TextView) mHomeHeader.findViewById(R.id.txt_suggested_scanning);
                mHomeCarousel = (LinearLayout) mHomeHeader.findViewById(R.id.layout_home_suggested_carousel);
                mHomeCarouselScrollView = (android.widget.HorizontalScrollView) mHomeHeader.findViewById(R.id.scroll_home_suggested_carousel);
                if (mHomeCarouselScrollView != null) {
                    mHomeCarouselScrollView.getViewTreeObserver().addOnScrollChangedListener(new android.view.ViewTreeObserver.OnScrollChangedListener() {
                        @Override public void onScrollChanged() {
                            if (mHomeCarouselScrollView == null || mHomeCarousel == null) return;
                            int edge = mHomeCarouselScrollView.getScrollX() + mHomeCarouselScrollView.getWidth();
                            if (edge >= mHomeCarousel.getWidth() - mHomeCarouselScrollView.getWidth() / 2) appendSuggestedCarouselColumn();
                        }
                    });
                }
            }
            mHomeFooter = getLayoutInflater().inflate(R.layout.view_home_footer, mListHomeSuggested, false);
            if (mHomeFooter != null) {
                mListHomeSuggested.addFooterView(mHomeFooter, null, false);
                mMostPlayedRows = (LinearLayout) mHomeFooter.findViewById(R.id.layout_home_most_played);
                mFavoriteRows = (LinearLayout) mHomeFooter.findViewById(R.id.layout_home_favorites);
                View btnMp = mHomeFooter.findViewById(R.id.btn_home_most_played_all);
                if (btnMp != null) {
                    btnMp.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            if (mPlaybackStats != null && mRepository != null) {
                                showHomeTrackList("Most Played", mPlaybackStats.orderedTracks(mRepository.getMasterTracks(), false, 0));
                            }
                        }
                    });
                }
                View btnFav = mHomeFooter.findViewById(R.id.btn_home_favorites_all);
                if (btnFav != null) {
                    btnFav.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            if (mPlaybackStats != null && mRepository != null) {
                                showHomeTrackList("Favorites", mPlaybackStats.orderedTracks(mRepository.getMasterTracks(), true, 0));
                            }
                        }
                    });
                }
            }
            HomeSuggestedAdapter.Listener homeListener = new HomeSuggestedAdapter.Listener() {
                @Override public void onPlayTrack(Track track) {
                    playRecentCardTrack(track);
                }
                @Override public void onAddToPlaylist(Track track) {
                    showAddToPlaylistDialog(track);
                }
                @Override public void onToggleFavorite(Track track) { toggleFavorite(track); }
                @Override public void onMore(Track track) {
                    Toast.makeText(MainActivity.this, track.getTitle() + " • " + track.getFormat(), Toast.LENGTH_SHORT).show();
                }
            };
            mHomeSuggestedAdapter = new HomeSuggestedAdapter(this, homeListener);
            mHomeCarouselAdapter = new HomeSuggestedAdapter(this, homeListener);
            mListHomeSuggested.setAdapter(mHomeSuggestedAdapter);
        }

        mListTracks = (ListView) findViewById(R.id.list_tracks);
        mTxtTrackCount = (TextView) findViewById(R.id.txt_track_count_badge);
        mLayoutEmpty = (LinearLayout) findViewById(R.id.layout_empty);

        if (mTrackAdapter == null) {
            mTrackAdapter = new TrackAdapter(this);
        }
        if (mListTracks != null) {
            mListTracks.setAdapter(mTrackAdapter);
            mListTracks.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                    Track track = mTrackAdapter.getTrack(position);
                    if (track != null) {
                        onTrackClick(track, position);
                    }
                }
            });
        }

        // Header Buttons: Search, Rescan, Settings
        mLayoutSearchBar = (LinearLayout) findViewById(R.id.layout_search_bar);
        mEditSearch = (EditText) findViewById(R.id.edit_search);
        mBtnSearchToggle = (ImageButton) findViewById(R.id.btn_search_toggle);
        mBtnCloseSearch = (ImageButton) findViewById(R.id.btn_close_search);
        mBtnHeaderRescan = (ImageButton) findViewById(R.id.btn_rescan);
        mBtnHeaderSettings = (ImageButton) findViewById(R.id.btn_settings);

        if (mBtnSearchToggle != null) {
            mBtnSearchToggle.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (mLayoutSearchBar.getVisibility() == View.VISIBLE) {
                        closeSearch();
                    } else {
                        openSearch();
                    }
                }
            });
        }

        if (mBtnCloseSearch != null) {
            mBtnCloseSearch.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    closeSearch();
                }
            });
        }

        if (mBtnHeaderRescan != null) {
            mBtnHeaderRescan.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    rescanOrPromptFolder();
                }
            });
        }

        if (mBtnHeaderSettings != null) {
            mBtnHeaderSettings.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(MainActivity.this, SettingsActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    startActivity(intent);
                }
            });
        }

        if (mEditSearch != null) {
            mEditSearch.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    mRepository.setSearchQuery(s.toString());
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });
        }

        findViewById(R.id.btn_empty_scan).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                rescanOrPromptFolder();
            }
        });

        // Floating Mini-Player
        mLayoutMiniPlayer = (LinearLayout) findViewById(R.id.layout_miniplayer);
        mImgMiniArt = (ImageView) findViewById(R.id.img_mini_art);
        mTxtMiniTitle = (TextView) findViewById(R.id.txt_mini_title);
        mTxtMiniArtist = (TextView) findViewById(R.id.txt_mini_artist);
        mTxtMiniSpec = (TextView) findViewById(R.id.txt_mini_spec);
        mContainerMiniPlayPause = (FrameLayout) findViewById(R.id.container_mini_play_pause);
        mBtnMiniPlayPause = (ImageView) findViewById(R.id.btn_mini_play_pause);
        mBtnMiniNext = (ImageButton) findViewById(R.id.btn_mini_next);

        mLayoutMiniPlayer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPage(PAGE_NOW_PLAYING);
            }
        });

        if (mContainerMiniPlayPause != null) {
            mContainerMiniPlayPause.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (mIsBound && mService != null) mService.togglePlayPause();
                }
            });
        }

        if (mBtnMiniPlayPause != null) {
            mBtnMiniPlayPause.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (mIsBound && mService != null) mService.togglePlayPause();
                }
            });
        }

        mBtnMiniNext.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mIsBound && mService != null) mService.playNext();
            }
        });

        // SonicPlay 3-Tab Bottom Navigation (Home, Playlists, Songs)
        mFlipperLibraryTabs = (ViewFlipper) findViewById(R.id.flipper_library_tabs);
        mNavTabHome = findViewById(R.id.nav_tab_home);
        mNavTabPlaylists = findViewById(R.id.nav_tab_playlists);
        mNavTabSongs = findViewById(R.id.nav_tab_songs);
        mTxtNavHome = (TextView) findViewById(R.id.txt_nav_home);
        mTxtNavPlaylists = (TextView) findViewById(R.id.txt_nav_playlists);
        mTxtNavSongs = (TextView) findViewById(R.id.txt_nav_songs);

        if (mNavTabHome != null) {
            mNavTabHome.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectLibraryTab(0);
                }
            });
        }
        if (mNavTabPlaylists != null) {
            mNavTabPlaylists.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectLibraryTab(1);
                }
            });
        }
        if (mNavTabSongs != null) {
            mNavTabSongs.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectLibraryTab(2);
                }
            });
        }

        // Tab 0: Home Views & Recent Cards
        mCardRecent1 = mHomeHeader.findViewById(R.id.card_recent_1);
        mCardRecent2 = mHomeHeader.findViewById(R.id.card_recent_2);
        mCardRecent3 = mHomeHeader.findViewById(R.id.card_recent_3);
        mImgRecent1 = (ImageView) mHomeHeader.findViewById(R.id.img_recent_1);
        mImgRecent2 = (ImageView) mHomeHeader.findViewById(R.id.img_recent_2);
        mImgRecent3 = (ImageView) mHomeHeader.findViewById(R.id.img_recent_3);
        ((RoundedArtworkView) mImgRecent1).setCornerRadiusDp(12f);
        ((RoundedArtworkView) mImgRecent2).setCornerRadiusDp(12f);
        ((RoundedArtworkView) mImgRecent3).setCornerRadiusDp(12f);
        mBtnRecentPlay1 = mHomeHeader.findViewById(R.id.btn_recent_play_1);
        mBtnRecentPlay2 = mHomeHeader.findViewById(R.id.btn_recent_play_2);
        mBtnRecentPlay3 = mHomeHeader.findViewById(R.id.btn_recent_play_3);
        mTxtRecentTitle1 = (TextView) mHomeHeader.findViewById(R.id.txt_recent_title_1);
        mTxtRecentTitle2 = (TextView) mHomeHeader.findViewById(R.id.txt_recent_title_2);
        mTxtRecentTitle3 = (TextView) mHomeHeader.findViewById(R.id.txt_recent_title_3);
        mTxtRecentArtist1 = (TextView) mHomeHeader.findViewById(R.id.txt_recent_artist_1);
        mTxtRecentArtist2 = (TextView) mHomeHeader.findViewById(R.id.txt_recent_artist_2);
        mTxtRecentArtist3 = (TextView) mHomeHeader.findViewById(R.id.txt_recent_artist_3);

        if (mCardRecent1 != null) {
            mCardRecent1.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    playRecentCardTrack(mRecentTrack1);
                }
            });
        }
        if (mBtnRecentPlay1 != null) {
            mBtnRecentPlay1.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    playRecentCardTrack(mRecentTrack1);
                }
            });
        }
        if (mCardRecent2 != null) {
            mCardRecent2.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    playRecentCardTrack(mRecentTrack2);
                }
            });
        }
        if (mBtnRecentPlay2 != null) {
            mBtnRecentPlay2.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    playRecentCardTrack(mRecentTrack2);
                }
            });
        }
        if (mCardRecent3 != null) {
            mCardRecent3.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    playRecentCardTrack(mRecentTrack3);
                }
            });
        }
        if (mBtnRecentPlay3 != null) {
            mBtnRecentPlay3.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    playRecentCardTrack(mRecentTrack3);
                }
            });
        }

        // Tab 1: Smart Playlists / Formats Cards
        mCardFormatOpus = findViewById(R.id.card_format_opus);
        mCardFormatFavorites = findViewById(R.id.card_format_favorites);
        mCardFormatFlac = findViewById(R.id.card_format_flac);
        mCardFormatMp3 = findViewById(R.id.card_format_mp3);
        mCardFormatAac = findViewById(R.id.card_format_all);
        mCardFormatWav = findViewById(R.id.card_format_wav);
        mCardFormatOgg = findViewById(R.id.card_format_ogg);
        mTxtCountOpus = (TextView) findViewById(R.id.txt_count_opus);
        mTxtCountFlac = (TextView) findViewById(R.id.txt_count_flac);
        mTxtCountMp3 = (TextView) findViewById(R.id.txt_count_mp3);
        mTxtCountAac = (TextView) findViewById(R.id.txt_count_all);
        mTxtCountWav = (TextView) findViewById(R.id.txt_count_wav);
        mTxtCountOgg = (TextView) findViewById(R.id.txt_count_ogg);

        if (mCardFormatFavorites != null) mCardFormatFavorites.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                showHomeTrackList("Favorites", mPlaybackStats.orderedTracks(mRepository.getMasterTracks(), true, 0));
            }
        });
        refreshFavoriteSmartPlaylist();

        if (mCardFormatOpus != null) {
            mCardFormatOpus.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    mRepository.setFilter("OPUS");
                    selectLibraryTab(2);
                }
            });
        }
        if (mCardFormatFlac != null) {
            mCardFormatFlac.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    mRepository.setFilter("FLAC");
                    selectLibraryTab(2);
                }
            });
        }
        if (mCardFormatMp3 != null) {
            mCardFormatMp3.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    mRepository.setFilter("MP3");
                    selectLibraryTab(2);
                }
            });
        }
        if (mCardFormatAac != null) {
            mCardFormatAac.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    mRepository.setFilter("AAC");
                    selectLibraryTab(2);
                }
            });
        }
        if (mCardFormatWav != null) {
            mCardFormatWav.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { mRepository.setFilter("WAV"); selectLibraryTab(2); }
            });
        }
        if (mCardFormatOgg != null) {
            mCardFormatOgg.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { mRepository.setFilter("OGG"); selectLibraryTab(2); }
            });
        }
        mCustomPlaylistContainer = (LinearLayout) findViewById(R.id.container_custom_playlists);
        mTxtNoCustomPlaylists = (TextView) findViewById(R.id.txt_no_custom_playlists);
        renderCustomPlaylists();
        View createPlaylist = findViewById(R.id.btn_create_playlist);
        if (createPlaylist != null) {
            createPlaylist.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    showCreatePlaylistDialog(null);
                }
            });
        }

        // Default to Tab 0 (Home)
        selectLibraryTab(0);
        updateHomeTabViews();
        updateFormatCounts();
    }

    private void showCreatePlaylistDialog(final Track addAfterCreate) {
        if (ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin)) {
            final Dialog dialog = new Dialog(MainActivity.this);
            dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

            android.graphics.drawable.GradientDrawable cardBg = new android.graphics.drawable.GradientDrawable();
            cardBg.setColor(0xFFFFFFFF);
            cardBg.setCornerRadius(dp(18));
            cardBg.setStroke(dp(1), 0xFFE2E8F0);

            LinearLayout root = new LinearLayout(MainActivity.this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(16), dp(14), dp(16), dp(14));
            root.setBackgroundDrawable(cardBg);

            LinearLayout header = new LinearLayout(MainActivity.this);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(android.view.Gravity.CENTER_VERTICAL);
            TextView title = new TextView(MainActivity.this);
            title.setText("Create Playlist");
            title.setTextColor(0xFF0F172A);
            title.setTextSize(14.5f);
            title.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
            header.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView closeBtn = new TextView(MainActivity.this);
            closeBtn.setText("×");
            closeBtn.setTextColor(0xFF64748B);
            closeBtn.setTextSize(15f);
            closeBtn.setGravity(android.view.Gravity.CENTER);
            android.graphics.drawable.GradientDrawable closeBg = new android.graphics.drawable.GradientDrawable();
            closeBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            closeBg.setColor(0xFFF1F5F9);
            closeBtn.setBackgroundDrawable(closeBg);
            closeBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { dialog.dismiss(); }
            });
            header.addView(closeBtn, new LinearLayout.LayoutParams(dp(26), dp(26)));
            root.addView(header);

            final EditText input = new EditText(MainActivity.this);
            input.setHint("Playlist name...");
            input.setHintTextColor(0xFF94A3B8);
            input.setTextColor(0xFF0F172A);
            input.setTextSize(12.5f);
            input.setSingleLine(true);
            input.setPadding(dp(12), dp(10), dp(12), dp(10));
            android.graphics.drawable.GradientDrawable inputBg = new android.graphics.drawable.GradientDrawable();
            inputBg.setColor(0xFFF8FAFC);
            inputBg.setCornerRadius(dp(10));
            inputBg.setStroke(dp(1), 0xFFCBD5E1);
            input.setBackgroundDrawable(inputBg);
            LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            inputLp.topMargin = dp(12);
            inputLp.bottomMargin = dp(12);
            root.addView(input, inputLp);

            LinearLayout footer = new LinearLayout(MainActivity.this);
            footer.setOrientation(LinearLayout.HORIZONTAL);
            footer.setGravity(android.view.Gravity.RIGHT | android.view.Gravity.CENTER_VERTICAL);

            TextView cancelBtn = new TextView(MainActivity.this);
            cancelBtn.setText("Cancel");
            cancelBtn.setTextColor(0xFF475569);
            cancelBtn.setTextSize(11.5f);
            cancelBtn.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
            cancelBtn.setGravity(android.view.Gravity.CENTER);
            cancelBtn.setPadding(dp(14), dp(8), dp(14), dp(8));
            android.graphics.drawable.GradientDrawable cancelBg = new android.graphics.drawable.GradientDrawable();
            cancelBg.setColor(0xFFF1F5F9);
            cancelBg.setCornerRadius(dp(10));
            cancelBtn.setBackgroundDrawable(cancelBg);
            cancelBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { dialog.dismiss(); }
            });
            LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cancelLp.rightMargin = dp(8);
            footer.addView(cancelBtn, cancelLp);

            TextView createBtn = new TextView(MainActivity.this);
            createBtn.setText("Create");
            createBtn.setTextColor(0xFFFFFFFF);
            createBtn.setTextSize(11.5f);
            createBtn.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
            createBtn.setGravity(android.view.Gravity.CENTER);
            createBtn.setPadding(dp(16), dp(8), dp(16), dp(8));
            android.graphics.drawable.GradientDrawable createBg = new android.graphics.drawable.GradientDrawable();
            createBg.setColor(0xFF0F172A);
            createBg.setCornerRadius(dp(10));
            createBtn.setBackgroundDrawable(createBg);
            createBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    String playlistName = input.getText().toString().trim();
                    CustomPlaylistStore.Playlist playlist = mCustomPlaylistStore.createPlaylist(playlistName);
                    if (playlist == null) {
                        Toast.makeText(MainActivity.this, "Enter a unique playlist name", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    boolean added = addAfterCreate != null && mCustomPlaylistStore.addTrack(playlist.id, addAfterCreate.getPath());
                    renderCustomPlaylists();
                    Toast.makeText(MainActivity.this, added
                            ? "Added to " + playlist.name
                            : "Playlist created: " + playlist.name, Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                }
            });
            footer.addView(createBtn);
            root.addView(footer);

            dialog.setContentView(root);
            android.view.Window w = dialog.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.85f),
                        android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            }
            dialog.show();
            return;
        }

        if (ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin)) {
            final Dialog dialog = new Dialog(MainActivity.this);
            dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

            android.graphics.drawable.GradientDrawable cardBg = new android.graphics.drawable.GradientDrawable();
            cardBg.setColor(0xFF0C0C0F);
            cardBg.setCornerRadius(dp(6));
            cardBg.setStroke(dp(1), 0xFF00F0FF);

            LinearLayout root = new LinearLayout(MainActivity.this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(16), dp(14), dp(16), dp(14));
            root.setBackgroundDrawable(cardBg);

            LinearLayout header = new LinearLayout(MainActivity.this);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(android.view.Gravity.CENTER_VERTICAL);
            TextView title = new TextView(MainActivity.this);
            title.setText("Create Playlist");
            title.setTextColor(0xFFFFFFFF);
            title.setTextSize(15f);
            title.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
            header.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView closeBtn = new TextView(MainActivity.this);
            closeBtn.setText("×");
            closeBtn.setTextColor(0xFF00F0FF);
            closeBtn.setTextSize(16f);
            closeBtn.setGravity(android.view.Gravity.CENTER);
            closeBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { dialog.dismiss(); }
            });
            header.addView(closeBtn, new LinearLayout.LayoutParams(dp(26), dp(26)));
            root.addView(header);

            final EditText input = new EditText(MainActivity.this);
            input.setHint("Playlist name...");
            input.setHintTextColor(0x66FFFFFF);
            input.setTextColor(0xFFFFFFFF);
            input.setTextSize(12.5f);
            input.setSingleLine(true);
            input.setPadding(dp(12), dp(10), dp(12), dp(10));
            android.graphics.drawable.GradientDrawable inputBg = new android.graphics.drawable.GradientDrawable();
            inputBg.setColor(0xFF16161C);
            inputBg.setCornerRadius(dp(4));
            inputBg.setStroke(dp(1), 0x6600F0FF);
            input.setBackgroundDrawable(inputBg);
            LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            inputLp.topMargin = dp(12);
            inputLp.bottomMargin = dp(14);
            root.addView(input, inputLp);

            LinearLayout footer = new LinearLayout(MainActivity.this);
            footer.setOrientation(LinearLayout.HORIZONTAL);
            footer.setGravity(android.view.Gravity.RIGHT | android.view.Gravity.CENTER_VERTICAL);

            TextView cancelBtn = new TextView(MainActivity.this);
            cancelBtn.setText("Cancel");
            cancelBtn.setTextColor(0xB3FFFFFF);
            cancelBtn.setTextSize(11f);
            cancelBtn.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
            cancelBtn.setGravity(android.view.Gravity.CENTER);
            cancelBtn.setPadding(dp(14), dp(8), dp(14), dp(8));
            android.graphics.drawable.GradientDrawable cancelBg = new android.graphics.drawable.GradientDrawable();
            cancelBg.setColor(0xFF1C1C24);
            cancelBg.setCornerRadius(dp(16));
            cancelBtn.setBackgroundDrawable(cancelBg);
            cancelBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { dialog.dismiss(); }
            });
            LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cancelLp.rightMargin = dp(8);
            footer.addView(cancelBtn, cancelLp);

            TextView createBtn = new TextView(MainActivity.this);
            createBtn.setText("Create");
            createBtn.setTextColor(0xFFFFFFFF);
            createBtn.setTextSize(11f);
            createBtn.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
            createBtn.setGravity(android.view.Gravity.CENTER);
            createBtn.setPadding(dp(16), dp(8), dp(16), dp(8));
            android.graphics.drawable.GradientDrawable createBg = new android.graphics.drawable.GradientDrawable();
            createBg.setColor(0xFFFF2E88);
            createBg.setCornerRadius(dp(16));
            createBtn.setBackgroundDrawable(createBg);
            createBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    String playlistName = input.getText().toString().trim();
                    CustomPlaylistStore.Playlist playlist = mCustomPlaylistStore.createPlaylist(playlistName);
                    if (playlist == null) {
                        showZuneToast("Enter a unique playlist name");
                        return;
                    }
                    boolean added = addAfterCreate != null && mCustomPlaylistStore.addTrack(playlist.id, addAfterCreate.getPath());
                    renderCustomPlaylists();
                    showZuneToast(added ? "Added to " + playlist.name : "Playlist created: " + playlist.name);
                    dialog.dismiss();
                }
            });
            footer.addView(createBtn);
            root.addView(footer);

            dialog.setContentView(root);
            android.view.Window w = dialog.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.85f),
                        android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            }
            dialog.show();
            return;
        }

        View content = getLayoutInflater().inflate(R.layout.dialog_create_playlist, null);
        final EditText name = (EditText) content.findViewById(R.id.edit_playlist_name);
        final Dialog dialog = new Dialog(MainActivity.this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        dialog.setContentView(content);
        DialogStyler.apply(dialog, MainActivity.this);
        content.findViewById(R.id.btn_dialog_cancel).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { dialog.dismiss(); }
        });
        content.findViewById(R.id.btn_dialog_create).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                String playlistName = name.getText().toString().trim();
                CustomPlaylistStore.Playlist playlist = mCustomPlaylistStore.createPlaylist(playlistName);
                if (playlist == null) {
                    Toast.makeText(MainActivity.this, "Enter a unique playlist name", Toast.LENGTH_SHORT).show();
                    return;
                }
                boolean added = addAfterCreate != null && mCustomPlaylistStore.addTrack(playlist.id, addAfterCreate.getPath());
                renderCustomPlaylists();
                Toast.makeText(MainActivity.this, added
                        ? "Added to " + playlist.name
                        : "Playlist created: " + playlist.name, Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            }
        });
        dialog.show();
    }

    private void renderCustomPlaylists() {
        renderTaCardsCarousel();
        if (ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin)) {
            renderZunePlaylists();
        }
        if (mCustomPlaylistContainer == null || mCustomPlaylistStore == null) return;
        mCustomPlaylistContainer.removeAllViews();
        List<CustomPlaylistStore.Playlist> playlists = mCustomPlaylistStore.getPlaylists();
        boolean empty = playlists.isEmpty();
        if (mTxtNoCustomPlaylists != null) mTxtNoCustomPlaylists.setVisibility(empty ? View.VISIBLE : View.GONE);
        for (final CustomPlaylistStore.Playlist playlist : playlists) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(7), dp(10), dp(7));
            row.setBackgroundResource(R.drawable.bg_setting_card);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(42));
            rowParams.bottomMargin = dp(5);
            mCustomPlaylistContainer.addView(row, rowParams);

            TextView title = new TextView(this);
            title.setText(playlist.name);
            title.setTextColor(getResources().getColor(R.color.text_primary));
            title.setTextSize(11f);
            title.setSingleLine(true);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView count = new TextView(this);
            count.setText(playlist.trackPaths.size() + " tracks");
            count.setTextColor(getResources().getColor(R.color.text_secondary));
            count.setTextSize(9f);
            count.setPadding(dp(8), 0, 0, 0);
            row.addView(count, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) { showPlaylistContents(playlist); }
            });
        }
    }

    private void showPlaylistContents(final CustomPlaylistStore.Playlist playlist) {
        final ArrayList<Track> tracks = new ArrayList<Track>();
        List<Track> master = mRepository.getMasterTracks();
        if (master != null) {
            for (String path : playlist.trackPaths) {
                int index = mRepository.findTrackIndex(master, path);
                if (index >= 0) tracks.add(master.get(index));
            }
        }
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(12));
        content.setBackgroundResource(R.drawable.bg_dialog_card);
        TextView heading = new TextView(this);
        heading.setText(playlist.name);
        heading.setTextColor(getResources().getColor(R.color.text_primary));
        heading.setTextSize(15f);
        heading.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        content.addView(heading);
        ScrollView scroll = new ScrollView(this);
        LinearLayout entries = new LinearLayout(this);
        entries.setOrientation(LinearLayout.VERTICAL);
        entries.setPadding(0, dp(8), 0, dp(4));
        if (tracks.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("This playlist is empty");
            empty.setTextColor(getResources().getColor(R.color.text_secondary));
            empty.setPadding(0, dp(12), 0, dp(12));
            entries.addView(empty);
        } else {
            for (int i = 0; i < tracks.size(); i++) {
                TextView entry = new TextView(this);
                entry.setText(tracks.get(i).getTitle() + "  •  " + tracks.get(i).getArtist());
                entry.setTextColor(getResources().getColor(R.color.text_primary));
                entry.setTextSize(10f);
                entry.setSingleLine(true);
                entry.setEllipsize(android.text.TextUtils.TruncateAt.END);
                entry.setPadding(dp(9), dp(11), dp(9), dp(11));
                entry.setBackgroundResource(R.drawable.bg_setting_card);
                LinearLayout.LayoutParams entryParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                entryParams.bottomMargin = dp(4);
                entries.addView(entry, entryParams);
                final int trackIndex = i;
                entry.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View view) {
                        if (mService != null && !tracks.isEmpty()) {
                            mService.setPlaylist(tracks, trackIndex);
                            showPage(PAGE_NOW_PLAYING);
                        }
                        ((Dialog) view.getTag()).dismiss();
                    }
                });
            }
        }
        scroll.addView(entries);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(190));
        scrollParams.topMargin = dp(8);
        content.addView(scroll, scrollParams);
        TextView close = new TextView(this);
        close.setText("Close");
        close.setTextColor(getResources().getColor(R.color.accent_emerald_bright));
        close.setGravity(android.view.Gravity.RIGHT | android.view.Gravity.CENTER_VERTICAL);
        close.setPadding(dp(8), dp(12), dp(4), dp(4));
        content.addView(close);
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        dialog.setContentView(content);
        DialogStyler.apply(dialog, this);
        for (int i = 0; i < entries.getChildCount(); i++) entries.getChildAt(i).setTag(dialog);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { dialog.dismiss(); }
        });
        dialog.show();
    }

    private void showAddToPlaylistDialog(final Track track) {
        if (track == null) {
            Toast.makeText(this, "No track is playing", Toast.LENGTH_SHORT).show();
            return;
        }
        final boolean isTaLight = ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin);
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        if (isTaLight) {
            android.graphics.drawable.GradientDrawable cardBg = new android.graphics.drawable.GradientDrawable();
            cardBg.setColor(0xFFFFFFFF);
            cardBg.setCornerRadius(dp(18));
            cardBg.setStroke(dp(1), 0xFFE2E8F0);

            LinearLayout content = new LinearLayout(this);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(14), dp(14), dp(14), dp(12));
            content.setBackgroundDrawable(cardBg);

            // Header row: [♪] [Add to Playlist / Title • Artist] [×]
            LinearLayout header = new LinearLayout(this);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(android.view.Gravity.CENTER_VERTICAL);

            TextView leadIcon = new TextView(this);
            leadIcon.setText("♪");
            leadIcon.setTextColor(0xFF0F172A);
            leadIcon.setTextSize(14f);
            leadIcon.setGravity(android.view.Gravity.CENTER);
            android.graphics.drawable.GradientDrawable leadBg = new android.graphics.drawable.GradientDrawable();
            leadBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            leadBg.setColor(0xFFF1F5F9);
            leadIcon.setBackgroundDrawable(leadBg);
            LinearLayout.LayoutParams leadLp = new LinearLayout.LayoutParams(dp(32), dp(32));
            leadLp.rightMargin = dp(10);
            header.addView(leadIcon, leadLp);

            LinearLayout titleCol = new LinearLayout(this);
            titleCol.setOrientation(LinearLayout.VERTICAL);
            TextView heading = new TextView(this);
            heading.setText("Add to Playlist");
            heading.setTextColor(0xFF0F172A);
            heading.setTextSize(14f);
            heading.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
            titleCol.addView(heading);

            TextView sub = new TextView(this);
            sub.setText(track.getTitle() + " • " + track.getArtist());
            sub.setTextColor(0xFF64748B);
            sub.setTextSize(10f);
            sub.setSingleLine(true);
            sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
            titleCol.addView(sub);
            header.addView(titleCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView closeBtn = new TextView(this);
            closeBtn.setText("×");
            closeBtn.setTextColor(0xFF64748B);
            closeBtn.setTextSize(15f);
            closeBtn.setGravity(android.view.Gravity.CENTER);
            android.graphics.drawable.GradientDrawable closeBg = new android.graphics.drawable.GradientDrawable();
            closeBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            closeBg.setColor(0xFFF1F5F9);
            closeBtn.setBackgroundDrawable(closeBg);
            closeBtn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { dialog.dismiss(); }
            });
            header.addView(closeBtn, new LinearLayout.LayoutParams(dp(26), dp(26)));
            content.addView(header);

            ScrollView scroll = new ScrollView(this);
            final LinearLayout entries = new LinearLayout(this);
            entries.setOrientation(LinearLayout.VERTICAL);
            entries.setPadding(0, dp(10), 0, dp(6));

            final int[] badgePalette = new int[] {
                    0xFF3B82F6, 0xFF10B981, 0xFF8B5CF6, 0xFFF59E0B, 0xFFEC4899, 0xFF06B6D4
            };
            final Runnable[] rebuildRef = new Runnable[1];
            rebuildRef[0] = new Runnable() {
                @Override
                public void run() {
                    entries.removeAllViews();
                    List<CustomPlaylistStore.Playlist> playlists = mCustomPlaylistStore.getPlaylists();
                    if (playlists.isEmpty()) {
                        TextView empty = new TextView(MainActivity.this);
                        empty.setText("No playlists yet — create one below");
                        empty.setTextColor(0xFF64748B);
                        empty.setTextSize(11f);
                        empty.setGravity(android.view.Gravity.CENTER);
                        empty.setPadding(0, dp(16), 0, dp(16));
                        entries.addView(empty);
                        return;
                    }
                    for (int i = 0; i < playlists.size(); i++) {
                        final CustomPlaylistStore.Playlist playlist = playlists.get(i);
                        final boolean alreadyIn = playlist.trackPaths != null && playlist.trackPaths.contains(track.getPath());

                        LinearLayout row = new LinearLayout(MainActivity.this);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                        row.setPadding(dp(10), dp(9), dp(10), dp(9));

                        android.graphics.drawable.GradientDrawable rowBg = new android.graphics.drawable.GradientDrawable();
                        rowBg.setCornerRadius(dp(12));
                        if (alreadyIn) {
                            rowBg.setColor(0xFF0F172A);
                        } else {
                            rowBg.setColor(0xFFF8FAFC);
                            rowBg.setStroke(dp(1), 0xFFE2E8F0);
                        }
                        row.setBackgroundDrawable(rowBg);

                        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                        rowLp.bottomMargin = dp(6);

                        // Colored 2-letter rounded square icon
                        String trimmed = playlist.name != null ? playlist.name.trim() : "";
                        String initials = "PL";
                        if (trimmed.length() >= 2) {
                            initials = trimmed.substring(0, 2).toUpperCase(java.util.Locale.US);
                        } else if (trimmed.length() == 1) {
                            initials = trimmed.toUpperCase(java.util.Locale.US);
                        }
                        TextView avatar = new TextView(MainActivity.this);
                        avatar.setText(initials);
                        avatar.setTextColor(0xFFFFFFFF);
                        avatar.setTextSize(10.5f);
                        avatar.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
                        avatar.setGravity(android.view.Gravity.CENTER);
                        android.graphics.drawable.GradientDrawable avatarBg = new android.graphics.drawable.GradientDrawable();
                        avatarBg.setCornerRadius(dp(9));
                        avatarBg.setColor(badgePalette[Math.abs(playlist.name != null ? playlist.name.hashCode() : i) % badgePalette.length]);
                        avatar.setBackgroundDrawable(avatarBg);
                        LinearLayout.LayoutParams avatarLp = new LinearLayout.LayoutParams(dp(32), dp(32));
                        avatarLp.rightMargin = dp(10);
                        row.addView(avatar, avatarLp);

                        LinearLayout infoCol = new LinearLayout(MainActivity.this);
                        infoCol.setOrientation(LinearLayout.VERTICAL);
                        TextView label = new TextView(MainActivity.this);
                        label.setText(playlist.name);
                        label.setTextColor(alreadyIn ? 0xFFFFFFFF : 0xFF0F172A);
                        label.setTextSize(12f);
                        label.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
                        label.setSingleLine(true);
                        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
                        infoCol.addView(label);

                        int count = playlist.trackPaths != null ? playlist.trackPaths.size() : 0;
                        TextView countTxt = new TextView(MainActivity.this);
                        countTxt.setText(count + (count == 1 ? " song" : " songs"));
                        countTxt.setTextColor(alreadyIn ? 0xFFCBD5E1 : 0xFF64748B);
                        countTxt.setTextSize(10f);
                        infoCol.addView(countTxt);
                        row.addView(infoCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                        // Circular radio/check on right
                        TextView checkCircle = new TextView(MainActivity.this);
                        checkCircle.setText(alreadyIn ? "✓" : "");
                        checkCircle.setTextColor(0xFF0F172A);
                        checkCircle.setTextSize(11f);
                        checkCircle.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
                        checkCircle.setGravity(android.view.Gravity.CENTER);
                        android.graphics.drawable.GradientDrawable checkBg = new android.graphics.drawable.GradientDrawable();
                        checkBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                        if (alreadyIn) {
                            checkBg.setColor(0xFFFFFFFF);
                        } else {
                            checkBg.setColor(0x00000000);
                            checkBg.setStroke(dp(1), 0xFFCBD5E1);
                        }
                        checkCircle.setBackgroundDrawable(checkBg);
                        row.addView(checkCircle, new LinearLayout.LayoutParams(dp(20), dp(20)));

                        row.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View view) {
                                if (alreadyIn) {
                                    mCustomPlaylistStore.removeTrack(playlist.id, track.getPath());
                                } else {
                                    mCustomPlaylistStore.addTrack(playlist.id, track.getPath());
                                }
                                renderCustomPlaylists();
                                if (mTaOpenedCollectionId != null && mTaOpenedCollectionId.equals(playlist.id)) {
                                    openTaCollection(playlist.id);
                                }
                                rebuildRef[0].run();
                            }
                        });
                        entries.addView(row, rowLp);
                    }
                }
            };
            rebuildRef[0].run();

            scroll.addView(entries);
            content.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(180)));

            // Switchable Footer: Normal ([ + Create New Playlist ] [ Done ]) vs Inline ([ name... ] [ Create ] [ × ])
            final LinearLayout footerNormal = new LinearLayout(this);
            footerNormal.setOrientation(LinearLayout.HORIZONTAL);
            footerNormal.setGravity(android.view.Gravity.CENTER_VERTICAL);
            footerNormal.setPadding(0, dp(8), 0, 0);

            final LinearLayout footerInlineCreate = new LinearLayout(this);
            footerInlineCreate.setOrientation(LinearLayout.HORIZONTAL);
            footerInlineCreate.setGravity(android.view.Gravity.CENTER_VERTICAL);
            footerInlineCreate.setPadding(0, dp(8), 0, 0);
            footerInlineCreate.setVisibility(View.GONE);

            TextView btnShowCreate = new TextView(this);
            btnShowCreate.setText("+ Create New Playlist");
            btnShowCreate.setTextColor(0xFF0F172A);
            btnShowCreate.setTextSize(11f);
            btnShowCreate.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
            btnShowCreate.setGravity(android.view.Gravity.CENTER);
            btnShowCreate.setPadding(dp(10), dp(9), dp(10), dp(9));
            android.graphics.drawable.GradientDrawable newBtnBg = new android.graphics.drawable.GradientDrawable();
            newBtnBg.setColor(0xFFF1F5F9);
            newBtnBg.setCornerRadius(dp(10));
            btnShowCreate.setBackgroundDrawable(newBtnBg);
            LinearLayout.LayoutParams newBtnLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            newBtnLp.rightMargin = dp(8);
            footerNormal.addView(btnShowCreate, newBtnLp);

            TextView btnDone = new TextView(this);
            btnDone.setText("Done");
            btnDone.setTextColor(0xFFFFFFFF);
            btnDone.setTextSize(11f);
            btnDone.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
            btnDone.setGravity(android.view.Gravity.CENTER);
            btnDone.setPadding(dp(16), dp(9), dp(16), dp(9));
            android.graphics.drawable.GradientDrawable doneBg = new android.graphics.drawable.GradientDrawable();
            doneBg.setColor(0xFF0F172A);
            doneBg.setCornerRadius(dp(10));
            btnDone.setBackgroundDrawable(doneBg);
            btnDone.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { dialog.dismiss(); }
            });
            footerNormal.addView(btnDone);

            final EditText inlineInput = new EditText(this);
            inlineInput.setHint("Playlist name...");
            inlineInput.setHintTextColor(0xFF94A3B8);
            inlineInput.setTextColor(0xFF0F172A);
            inlineInput.setTextSize(11.5f);
            inlineInput.setSingleLine(true);
            inlineInput.setPadding(dp(10), dp(8), dp(10), dp(8));
            android.graphics.drawable.GradientDrawable inlineInputBg = new android.graphics.drawable.GradientDrawable();
            inlineInputBg.setColor(0xFFF8FAFC);
            inlineInputBg.setCornerRadius(dp(10));
            inlineInputBg.setStroke(dp(1), 0xFFCBD5E1);
            inlineInput.setBackgroundDrawable(inlineInputBg);
            LinearLayout.LayoutParams inlineInputLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            inlineInputLp.rightMargin = dp(6);
            footerInlineCreate.addView(inlineInput, inlineInputLp);

            TextView inlineCreateBtn = new TextView(this);
            inlineCreateBtn.setText("Create");
            inlineCreateBtn.setTextColor(0xFFFFFFFF);
            inlineCreateBtn.setTextSize(11f);
            inlineCreateBtn.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
            inlineCreateBtn.setGravity(android.view.Gravity.CENTER);
            inlineCreateBtn.setPadding(dp(12), dp(8), dp(12), dp(8));
            android.graphics.drawable.GradientDrawable inlineCreateBg = new android.graphics.drawable.GradientDrawable();
            inlineCreateBg.setColor(0xFF0F172A);
            inlineCreateBg.setCornerRadius(dp(10));
            inlineCreateBtn.setBackgroundDrawable(inlineCreateBg);
            LinearLayout.LayoutParams inlineCreateLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            inlineCreateLp.rightMargin = dp(6);
            footerInlineCreate.addView(inlineCreateBtn, inlineCreateLp);

            TextView inlineCancelBtn = new TextView(this);
            inlineCancelBtn.setText("×");
            inlineCancelBtn.setTextColor(0xFF64748B);
            inlineCancelBtn.setTextSize(14f);
            inlineCancelBtn.setGravity(android.view.Gravity.CENTER);
            android.graphics.drawable.GradientDrawable inlineCancelBg = new android.graphics.drawable.GradientDrawable();
            inlineCancelBg.setColor(0xFFF1F5F9);
            inlineCancelBg.setCornerRadius(dp(10));
            inlineCancelBtn.setBackgroundDrawable(inlineCancelBg);
            footerInlineCreate.addView(inlineCancelBtn, new LinearLayout.LayoutParams(dp(32), dp(32)));

            btnShowCreate.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    footerNormal.setVisibility(View.GONE);
                    footerInlineCreate.setVisibility(View.VISIBLE);
                    inlineInput.requestFocus();
                }
            });
            inlineCancelBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    inlineInput.setText("");
                    footerInlineCreate.setVisibility(View.GONE);
                    footerNormal.setVisibility(View.VISIBLE);
                }
            });
            inlineCreateBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    String name = inlineInput.getText().toString().trim();
                    CustomPlaylistStore.Playlist created = mCustomPlaylistStore.createPlaylist(name);
                    if (created == null) {
                        Toast.makeText(MainActivity.this, "Enter a unique playlist name", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    mCustomPlaylistStore.addTrack(created.id, track.getPath());
                    inlineInput.setText("");
                    footerInlineCreate.setVisibility(View.GONE);
                    footerNormal.setVisibility(View.VISIBLE);
                    renderCustomPlaylists();
                    rebuildRef[0].run();
                }
            });

            content.addView(footerNormal);
            content.addView(footerInlineCreate);
            dialog.setContentView(content);
            android.view.Window w = dialog.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.88f),
                        android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            }
            dialog.show();
            return;
        }

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(12));
        content.setBackgroundResource(R.drawable.bg_dialog_card);

        TextView heading = new TextView(this);
        heading.setText("Add to Playlist");
        heading.setTextColor(getResources().getColor(R.color.text_primary));
        heading.setTextSize(15f);
        heading.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        content.addView(heading);

        ScrollView scroll = new ScrollView(this);
        LinearLayout entries = new LinearLayout(this);
        entries.setOrientation(LinearLayout.VERTICAL);
        entries.setPadding(0, dp(8), 0, dp(4));
        List<CustomPlaylistStore.Playlist> playlists = mCustomPlaylistStore.getPlaylists();
        for (final CustomPlaylistStore.Playlist playlist : playlists) {
            TextView choice = new TextView(this);
            choice.setText(playlist.name + "  •  " + playlist.trackPaths.size() + " tracks");
            choice.setTextColor(getResources().getColor(R.color.text_primary));
            choice.setTextSize(11f);
            choice.setSingleLine(true);
            choice.setEllipsize(android.text.TextUtils.TruncateAt.END);
            choice.setPadding(dp(10), dp(12), dp(10), dp(12));
            choice.setBackgroundResource(R.drawable.bg_setting_card);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = dp(5);
            entries.addView(choice, params);
            choice.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    if (mCustomPlaylistStore.addTrack(playlist.id, track.getPath())) {
                        Toast.makeText(MainActivity.this, "Added to " + playlist.name, Toast.LENGTH_SHORT).show();
                        renderCustomPlaylists();
                    } else {
                        Toast.makeText(MainActivity.this, "Already in " + playlist.name, Toast.LENGTH_SHORT).show();
                    }
                    dialog.dismiss();
                }
            });
        }
        if (playlists.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No playlists yet — create one below");
            empty.setTextColor(getResources().getColor(R.color.text_secondary));
            empty.setPadding(0, dp(12), 0, dp(12));
            entries.addView(empty);
        }
        scroll.addView(entries);
        content.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(165)));
        TextView create = new TextView(this);
        create.setText("+ Create New Playlist");
        create.setTextColor(getResources().getColor(R.color.accent_emerald_bright));
        create.setTextSize(11f);
        create.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        create.setGravity(android.view.Gravity.CENTER);
        create.setPadding(dp(8), dp(10), dp(8), dp(8));
        content.addView(create);
        TextView cancel = new TextView(this);
        cancel.setText("Close");
        cancel.setTextColor(getResources().getColor(R.color.text_secondary));
        cancel.setGravity(android.view.Gravity.RIGHT | android.view.Gravity.CENTER_VERTICAL);
        cancel.setPadding(dp(8), dp(8), dp(4), dp(4));
        content.addView(cancel);
        dialog.setContentView(content);
        DialogStyler.apply(dialog, this);
        create.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                dialog.dismiss();
                showCreatePlaylistDialog(track);
            }
        });
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { dialog.dismiss(); }
        });
        dialog.show();
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void playRecentCardTrack(Track track) {
        if (track == null) return;
        List<Track> master = mRepository.getMasterTracks();
        if (master != null && !master.isEmpty() && mIsBound && mService != null) {
            int idx = mRepository.findTrackIndex(master, track.getPath());
            if (idx >= 0) {
                mRepository.setFilter("ALL");
                mService.setPlaylist(master, idx);
                showPage(PAGE_NOW_PLAYING);
            }
        }
    }

    private void selectLibraryTab(int tabIndex) {
        if (mFlipperLibraryTabs != null) {
            int prevTab = mFlipperLibraryTabs.getDisplayedChild();
            if (prevTab != tabIndex) {
                mFlipperLibraryTabs.setDisplayedChild(tabIndex);
                UiMicroAnim.tabSlide(mFlipperLibraryTabs.getCurrentView(), tabIndex >= prevTab ? 1 : -1);
            }
        }
        if (mNavTabHome != null) mNavTabHome.setSelected(tabIndex == 0);
        if (mNavTabPlaylists != null) mNavTabPlaylists.setSelected(tabIndex == 1);
        if (mNavTabSongs != null) mNavTabSongs.setSelected(tabIndex == 2);

        int accent = getResources().getColor(R.color.accent_primary);
        int secondary = getResources().getColor(R.color.text_secondary);

        if (mTxtNavHome != null) {
            mTxtNavHome.setTextColor(tabIndex == 0 ? accent : secondary);
        }
        if (mTxtNavPlaylists != null) {
            mTxtNavPlaylists.setTextColor(tabIndex == 1 ? accent : secondary);
        }
        if (mTxtNavSongs != null) {
            mTxtNavSongs.setTextColor(tabIndex == 2 ? accent : secondary);
        }
        tintNavigationIcon(R.id.img_nav_home, R.drawable.ic_nav_home, tabIndex == 0, accent, secondary);
        tintNavigationIcon(R.id.img_nav_playlists, R.drawable.ic_nav_playlists, tabIndex == 1, accent, secondary);
        tintNavigationIcon(R.id.img_nav_songs, R.drawable.ic_nav_songs, tabIndex == 2, accent, secondary);

        if (tabIndex == 0) {
            updateHomeTabViews();
        } else if (tabIndex == 1) {
            updateFormatCounts();
        }
    }

    private void tintNavigationIcon(int viewId, int drawableId, boolean active, int activeColor, int inactiveColor) {
        ImageView icon = (ImageView) findViewById(viewId);
        if (icon == null) return;
        icon.setImageResource(drawableId);
        icon.setColorFilter(active ? activeColor : inactiveColor, android.graphics.PorterDuff.Mode.SRC_IN);
    }

    private void updateQuickActionColors(boolean lyricsActive) {
        int activeColor = getResources().getColor(R.color.accent_emerald_bright);
        int inactiveColor = getResources().getColor(R.color.text_secondary);
        tintQuickAction(mImgQuickFav, mTxtQuickFav, mBtnQuickFav != null && mBtnQuickFav.isSelected(), activeColor, inactiveColor);
        tintQuickAction(mImgQuickLyrics, mTxtQuickLyrics, lyricsActive, activeColor, inactiveColor);
        tintQuickAction(mImgQuickLibrary, mTxtQuickLibrary, false, activeColor, inactiveColor);
        tintQuickAction(mImgQuickRetro, mTxtQuickRetro, false, activeColor, inactiveColor);
    }

    private void tintQuickAction(ImageView icon, TextView label, boolean active, int activeColor, int inactiveColor) {
        int color = active ? activeColor : inactiveColor;
        if (icon != null) icon.setColorFilter(color, android.graphics.PorterDuff.Mode.SRC_IN);
        if (label != null) label.setTextColor(color);
    }

    private void updateHomeTabViews() {
        List<Track> master = mRepository.getMasterTracks();
        if (mHomeSuggestedAdapter != null) mHomeSuggestedAdapter.setCurrentTrack(mCurrentTrack);
        if (mHomeCarouselAdapter != null) mHomeCarouselAdapter.setCurrentTrack(mCurrentTrack);

        if (master == null || master.isEmpty()) {
            if (mCardRecent1 != null) mCardRecent1.setVisibility(View.GONE);
            if (mCardRecent2 != null) mCardRecent2.setVisibility(View.GONE);
            if (mCardRecent3 != null) mCardRecent3.setVisibility(View.GONE);
            return;
        }

        Track t1 = mCurrentTrack != null ? mCurrentTrack : master.get(0);
        Track t2 = null;
        Track t3 = null;

        for (Track t : master) {
            if (t2 == null && !t.getPath().equals(t1.getPath())) {
                t2 = t;
            } else if (t2 != null && t3 == null && !t.getPath().equals(t1.getPath()) && !t.getPath().equals(t2.getPath())) {
                t3 = t;
                break;
            }
        }
        if (t2 == null && master.size() > 1) t2 = master.get(1);
        if (t3 == null && master.size() > 2) t3 = master.get(2);

        mRecentTrack1 = t1;
        mRecentTrack2 = t2;
        mRecentTrack3 = t3;

        // Card 1
        if (mCardRecent1 != null) {
            mCardRecent1.setVisibility(View.VISIBLE);
            if (mTxtRecentTitle1 != null) mTxtRecentTitle1.setText(t1.getTitle());
            if (mTxtRecentArtist1 != null) mTxtRecentArtist1.setText(t1.getArtist());
            bindRecentArtwork(t1, mImgRecent1);
        }

        // Card 2
        if (mCardRecent2 != null) {
            if (t2 != null) {
                mCardRecent2.setVisibility(View.VISIBLE);
                if (mTxtRecentTitle2 != null) mTxtRecentTitle2.setText(t2.getTitle());
                if (mTxtRecentArtist2 != null) mTxtRecentArtist2.setText(t2.getArtist());
                bindRecentArtwork(t2, mImgRecent2);
            } else {
                mCardRecent2.setVisibility(View.GONE);
            }
        }

        // Card 3
        if (mCardRecent3 != null) {
            if (t3 != null) {
                mCardRecent3.setVisibility(View.VISIBLE);
                if (mTxtRecentTitle3 != null) mTxtRecentTitle3.setText(t3.getTitle());
                if (mTxtRecentArtist3 != null) mTxtRecentArtist3.setText(t3.getArtist());
                bindRecentArtwork(t3, mImgRecent3);
            } else {
                mCardRecent3.setVisibility(View.GONE);
            }
        }
        renderHomeStatSections();
    }

    private void toggleFavorite(Track track) {
        if (track == null || track.getPath() == null) return;
        boolean favorite = mPlaybackStats.toggleFavorite(track.getPath());
        if (mBtnQuickFav != null && mService != null && mService.getCurrentTrack() != null
                && track.getPath().equals(mService.getCurrentTrack().getPath())) {
            mBtnQuickFav.setSelected(favorite);
            if (mImgQuickFav != null) mImgQuickFav.setImageResource(favorite ? R.drawable.ic_fav_active : R.drawable.ic_fav);
            if (mBtnTurntableFav != null) {
                mBtnTurntableFav.setImageResource(favorite ? R.drawable.ic_fav_active : R.drawable.ic_fav);
                mBtnTurntableFav.setColorFilter(favorite ? getResources().getColor(R.color.turntable_accent_rose) : getResources().getColor(R.color.turntable_text_secondary));
            }
            if (mBtnTaFav != null) {
                mBtnTaFav.setImageResource(favorite ? R.drawable.ic_fav_active : R.drawable.ic_fav);
                mBtnTaFav.setColorFilter(favorite ? getResources().getColor(R.color.turntable_accent_rose) : getResources().getColor(R.color.turntable_text_secondary));
            }
            if (mBtnZuneFav != null) {
                mBtnZuneFav.setBackgroundResource(favorite ? R.drawable.bg_zune_feature_btn_active : R.drawable.bg_zune_feature_btn);
                mBtnZuneFav.setTextColor(favorite ? getResources().getColor(R.color.zune_cyan) : getResources().getColor(R.color.zune_text_secondary));
                mBtnZuneFav.setText(favorite ? "[♥]" : "[FAV]");
            }
            if (mBtnZuneMainFav != null) {
                mBtnZuneMainFav.setBackgroundResource(favorite ? R.drawable.bg_zune_feature_btn_active : R.drawable.bg_zune_feature_btn);
                mBtnZuneMainFav.setTextColor(favorite ? 0xFFFF2A6D : 0xFFE2E8F0);
                mBtnZuneMainFav.setText(favorite ? "♥ Liked" : "♡ Like");
            }
            if (mPlaybackStats != null && mRepository != null) {
                mCachedZuneFavCount = mPlaybackStats.orderedTracks(mRepository.getMasterTracks(), true, 0).size();
                if (mTxtZunePlLikedCount != null) {
                    mTxtZunePlLikedCount.setText(mCachedZuneFavCount + (mCachedZuneFavCount == 1 ? " TRACK" : " TRACKS"));
                }
            }
            if (mBtnQuickFav != null) {
                AlphaAnimation tap = new AlphaAnimation(0.65f, 1.0f); tap.setDuration(160); mBtnQuickFav.startAnimation(tap);
            }
            updateQuickActionColors(mViewFlipper != null && mViewFlipper.getDisplayedChild() == PAGE_LYRICS);
        }
        if (mHomeSuggestedAdapter != null) mHomeSuggestedAdapter.setFavorite(track.getPath(), favorite);
        if (mHomeCarouselAdapter != null) mHomeCarouselAdapter.setFavorite(track.getPath(), favorite);
        renderSuggestedCarousel(mHomeCarouselTracks);
        renderHomeStatSections();
        refreshFavoriteSmartPlaylist();
        if (mTxtZunePlLikedCount != null && mPlaybackStats != null) {
            mTxtZunePlLikedCount.setText((mRepository != null ? mPlaybackStats.orderedTracks(mRepository.getMasterTracks(), true, 0).size() : 0) + " songs");
        }
        Toast.makeText(this, favorite ? "Added to Favorites" : "Removed from Favorites", Toast.LENGTH_SHORT).show();
    }

    private void renderSuggestedCarousel(List<Track> tracks) {
        if (mHomeCarousel == null || mHomeCarouselAdapter == null) return;
        mHomeCarousel.removeAllViews();
        mHomeCarouselTracks = tracks == null ? Collections.<Track>emptyList() : new ArrayList<Track>(tracks);
        boolean hasSuggested = !mHomeCarouselTracks.isEmpty() || (mRepository != null && mRepository.isScanning());
        if (mHomeHeader != null) {
            View sugHeader = mHomeHeader.findViewById(R.id.layout_home_suggested_header);
            if (sugHeader != null) sugHeader.setVisibility(hasSuggested ? View.VISIBLE : View.GONE);
        }
        if (mHomeCarouselScrollView != null) {
            mHomeCarouselScrollView.setVisibility(hasSuggested ? View.VISIBLE : View.GONE);
        }
        mHomeCarouselRenderedCount = 0;
        mHomeCarouselAdapter.setTracks(mHomeCarouselTracks, mRepository != null && mRepository.isScanning());
        final int generation = ++mHomeCarouselGeneration;
        if (mHomeCarouselScrollView != null) mHomeCarouselScrollView.post(new Runnable() {
            @Override public void run() {
                if (generation != mHomeCarouselGeneration) return;
                if (mHomeCarouselScrollView != null) mHomeCarouselScrollView.scrollTo(0, 0);
                for (int i = 0; i < 3; i++) appendSuggestedCarouselColumn();
            }
        });
    }

    private void appendSuggestedCarouselColumn() {
        if (mHomeCarousel == null || mHomeCarouselAdapter == null || mHomeCarouselRenderedCount >= mHomeCarouselTracks.size()) return;
        int width = mHomeCarouselScrollView == null ? 0 : mHomeCarouselScrollView.getWidth();
        if (width <= 0) return;
        LinearLayout column = new LinearLayout(this); column.setOrientation(LinearLayout.VERTICAL);
        int end = Math.min(mHomeCarouselRenderedCount + 4, mHomeCarouselTracks.size());
        for (int i = mHomeCarouselRenderedCount; i < end; i++) {
            View row = mHomeCarouselAdapter.getView(i, null, column);
            column.addView(row, new LinearLayout.LayoutParams(width, -2));
        }
        mHomeCarousel.addView(column, new LinearLayout.LayoutParams(width, -2));
        mHomeCarouselRenderedCount = end;
    }

    private void renderHomeStatSections() {
        if (mPlaybackStats == null || mMostPlayedRows == null || mFavoriteRows == null || mRepository == null) return;
        final List<Track> all = mRepository.getMasterTracks();
        mHomeStatsExecutor.execute(new Runnable() {
            @Override public void run() {
                final List<Track> mostPlayed = mPlaybackStats.orderedTracks(all, false, 4);
                final List<Track> favorites = mPlaybackStats.orderedTracks(all, true, 10);
                mHomeStatsHandler.post(new Runnable() {
                    @Override public void run() {
                        if (mActivityDestroyed) return;
                        renderHomeTrackRows(mMostPlayedRows, mostPlayed);
                        renderHomeTrackRows(mFavoriteRows, favorites);
                        updateFavoriteCount(favorites.size());
                    }
                });
            }
        });
    }

    private void renderHomeTrackRows(LinearLayout container, List<Track> tracks) {
        container.removeAllViews();
        if (tracks == null || tracks.isEmpty()) {
            TextView empty = new TextView(this); empty.setText("No tracks yet");
            empty.setTextColor(getResources().getColor(R.color.text_secondary)); empty.setTextSize(10); empty.setPadding(8, 6, 8, 8);
            container.addView(empty); return;
        }
        for (final Track track : tracks) {
            LinearLayout row = new LinearLayout(this); row.setGravity(android.view.Gravity.CENTER_VERTICAL); row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(6, 5, 6, 5);
            RoundedArtworkView art = new RoundedArtworkView(this, null); art.setCornerRadiusDp(7f); art.setImageResource(R.drawable.ic_cover_placeholder);
            int size = (int) (42 * getResources().getDisplayMetrics().density);
            row.addView(art, new LinearLayout.LayoutParams(size, size));
            AlbumArtHelper.getInstance(this).loadThumbnailIntoView(track, art);
            LinearLayout labels = new LinearLayout(this); labels.setOrientation(LinearLayout.VERTICAL); labels.setPadding(9, 0, 0, 0);
            TextView title = new TextView(this); title.setText(track.getTitle()); title.setSingleLine(true); title.setTextColor(getResources().getColor(R.color.text_primary)); title.setTextSize(12); title.setTypeface(null, android.graphics.Typeface.BOLD);
            TextView subtitle = new TextView(this); subtitle.setText(track.getArtist() + " • " + TimeUtils.formatDuration(track.getDuration())); subtitle.setSingleLine(true); subtitle.setTextColor(getResources().getColor(R.color.text_secondary)); subtitle.setTextSize(9);
            labels.addView(title); labels.addView(subtitle);
            row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
            row.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { playRecentCardTrack(track); } });
            container.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private void showHomeTrackList(String title, List<Track> tracks) {
        final Dialog dialog = new Dialog(this); DialogStyler.apply(dialog, this);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(18, 16, 18, 14);
        TextView heading = new TextView(this); heading.setText(title); heading.setTextColor(getResources().getColor(R.color.text_primary)); heading.setTextSize(17); heading.setTypeface(null, android.graphics.Typeface.BOLD); root.addView(heading);
        ScrollView scroll = new ScrollView(this); LinearLayout list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL);
        if (tracks != null) for (final Track track : tracks) {
            TextView item = new TextView(this); item.setText(track.getTitle() + "\n" + track.getArtist()); item.setTextColor(getResources().getColor(R.color.text_primary)); item.setTextSize(12); item.setPadding(8, 10, 8, 10);
            item.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { playRecentCardTrack(track); dialog.dismiss(); } }); list.addView(item);
        }
        scroll.addView(list); root.addView(scroll, new LinearLayout.LayoutParams(-1, (int)(getResources().getDisplayMetrics().heightPixels * 0.55f)));
        dialog.setContentView(root); dialog.show(); DialogStyler.sizeWindow(dialog, this);
    }

    private void refreshFavoriteSmartPlaylist() {
        if (mPlaybackStats == null || mRepository == null) return;
        final List<Track> all = mRepository.getMasterTracks();
        mHomeStatsExecutor.execute(new Runnable() {
            @Override public void run() { final int count = mPlaybackStats.orderedTracks(all, true, 0).size(); mHomeStatsHandler.post(new Runnable() {
                @Override public void run() { if (!mActivityDestroyed) updateFavoriteCount(count); }
            }); }
        });
    }

    private void updateFavoriteCount(int countValue) {
        TextView count = (TextView) findViewById(R.id.txt_count_favorites);
        if (count != null) count.setText(countValue + " tracks");
    }

    private void refreshCurrentFavorite(final Track track) {
        if (track == null || track.getPath() == null || mPlaybackStats == null) return;
        final String path = track.getPath();
        mHomeStatsExecutor.execute(new Runnable() {
            @Override public void run() {
                final boolean favorite = mPlaybackStats.isFavorite(path);
                mHomeStatsHandler.post(new Runnable() {
                    @Override public void run() {
                        if (mActivityDestroyed || mCurrentTrack == null || !path.equals(mCurrentTrack.getPath())) return;
                        if (mBtnQuickFav != null) mBtnQuickFav.setSelected(favorite);
                        if (mImgQuickFav != null) mImgQuickFav.setImageResource(favorite ? R.drawable.ic_fav_active : R.drawable.ic_fav);
                        if (mBtnTurntableFav != null) {
                            mBtnTurntableFav.setImageResource(favorite ? R.drawable.ic_fav_active : R.drawable.ic_fav);
                            mBtnTurntableFav.setColorFilter(favorite ? getResources().getColor(R.color.turntable_accent_rose) : getResources().getColor(R.color.turntable_text_secondary));
                        }
                        if (mBtnTaFav != null) {
                            mBtnTaFav.setImageResource(favorite ? R.drawable.ic_fav_active : R.drawable.ic_fav);
                            mBtnTaFav.setColorFilter(favorite ? 0xFFF43F5E : 0xFF0F172A);
                        }
                        if (mBtnTaMiniFav != null) {
                            mBtnTaMiniFav.setImageResource(favorite ? R.drawable.ic_fav_active : R.drawable.ic_fav);
                            if (favorite) {
                                mBtnTaMiniFav.setColorFilter(0xFFF43F5E);
                            } else {
                                mBtnTaMiniFav.setColorFilter(0xFF0F172A);
                            }
                        }
                        renderTaCardsCarousel();
                        if (mBtnZuneFav != null) {
                            mBtnZuneFav.setBackgroundResource(favorite ? R.drawable.bg_zune_feature_btn_active : R.drawable.bg_zune_feature_btn);
                            mBtnZuneFav.setTextColor(favorite ? getResources().getColor(R.color.zune_cyan) : getResources().getColor(R.color.zune_text_secondary));
                            mBtnZuneFav.setText(favorite ? "[♥]" : "[FAV]");
                        }
                        if (mBtnZuneMainFav != null) {
                            mBtnZuneMainFav.setBackgroundResource(favorite ? R.drawable.bg_zune_feature_btn_active : R.drawable.bg_zune_feature_btn);
                            mBtnZuneMainFav.setTextColor(favorite ? 0xFFFF2A6D : 0xFFE2E8F0);
                            mBtnZuneMainFav.setText(favorite ? "♥ Liked" : "♡ Like");
                        }
                        if (mTxtZunePlLikedCount != null && mPlaybackStats != null) {
                            mTxtZunePlLikedCount.setText((mRepository != null ? mPlaybackStats.orderedTracks(mRepository.getMasterTracks(), true, 0).size() : 0) + " songs");
                        }
                        updateQuickActionColors(mViewFlipper != null && mViewFlipper.getDisplayedChild() == PAGE_LYRICS);
                        if (mHomeCarouselAdapter != null) mHomeCarouselAdapter.setFavorite(path, favorite);
                    }
                });
            }
        });
    }

    private void refreshCarouselFavorites(final List<Track> tracks) {
        if (mPlaybackStats == null) return;
        mHomeStatsExecutor.execute(new Runnable() {
            @Override public void run() {
                Set<String> paths = new HashSet<String>();
                for (Track track : mPlaybackStats.orderedTracks(tracks, true, 0)) if (track.getPath() != null) paths.add(track.getPath());
                final Set<String> snapshot = paths;
                mHomeStatsHandler.post(new Runnable() {
                    @Override public void run() {
                        if (mActivityDestroyed) return;
                        mHomeSuggestedAdapter.setFavoritePaths(snapshot);
                        mHomeCarouselAdapter.setFavoritePaths(snapshot);
                        renderSuggestedCarousel(mHomeCarouselTracks);
                    }
                });
            }
        });
    }

    private void bindRecentArtwork(final Track track, final ImageView image) {
        if (track == null || image == null) return;
        final String path = track.getPath();
        image.setTag(path);
        Bitmap cached = AlbumArtHelper.getInstance(this).getCachedThumbnail(path);
        if (cached != null) {
            image.setImageBitmap(cached);
            return;
        }
        image.setImageResource(R.drawable.ic_cover_placeholder);
        AlbumArtHelper.getInstance(this).loadThumbnailIntoView(track, image);
    }

    private void updateFormatCounts() {
        List<Track> all = mRepository.getMasterTracks();
        if (all == null) all = mRepository.getFilteredTracks();
        int countOpus = 0;
        int countFlac = 0;
        int countMp3 = 0;
        int countAac = 0;
        int countWav = 0;
        int countOgg = 0;
        if (all != null) {
            for (Track t : all) {
                if (t.isOpus()) countOpus++;
                else if (t.isFlac()) countFlac++;
                else if (t.isMp3()) countMp3++;
                else if ("AAC".equalsIgnoreCase(t.getFormat())) countAac++;
                else if ("WAV".equalsIgnoreCase(t.getFormat())) countWav++;
                else if ("OGG".equalsIgnoreCase(t.getFormat())) countOgg++;
            }
        }
        if (mTxtCountOpus != null) {
            mTxtCountOpus.setText(countOpus + " tracks • Hi-Res 48.0kHz");
        }
        if (mTxtCountFlac != null) {
            mTxtCountFlac.setText(countFlac + " tracks • Lossless Studio");
        }
        if (mTxtCountMp3 != null) {
            mTxtCountMp3.setText(countMp3 + " tracks • Compressed Audio");
        }
        if (mTxtCountAac != null) {
            mTxtCountAac.setText(countAac + " audio files");
        }
        if (mTxtCountWav != null) mTxtCountWav.setText(countWav + " audio files");
        if (mTxtCountOgg != null) mTxtCountOgg.setText(countOgg + " audio files");
    }

    private void initNowPlayingViews() {
        mFlipperNowPlayingStyle = (ViewFlipper) findViewById(R.id.flipper_now_playing_style);
        mLayoutDefaultAuxio = findViewById(R.id.layout_default_auxio);
        mLayoutRetroDeck = findViewById(R.id.layout_retro_deck);

        // 1. Auxio Default Views
        mBtnPlayerBack = (ImageButton) findViewById(R.id.btn_player_back);
        mBtnPlayerLyrics = (ImageButton) findViewById(R.id.btn_player_lyrics);
        mBtnPlayerHandle = findViewById(R.id.btn_player_handle);
        mBtnSleepTimer = findViewById(R.id.btn_sleep_timer);
        mImgPlayerArt = (ImageView) findViewById(R.id.img_player_art);
        if (mLayoutDefaultAuxio != null) {
            mLastDefaultPlayerW = -1;
            mLastDefaultPlayerH = -1;
            mLayoutDefaultAuxio.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override
                public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                           int oldLeft, int oldTop, int oldRight, int oldBottom) {
                    int w = right - left;
                    int h = bottom - top;
                    if (w > 0 && h > 0 && (w != mLastDefaultPlayerW || h != mLastDefaultPlayerH)) {
                        applyResponsiveDefaultPlayerLayout(w, h);
                    }
                }
            });
            mLayoutDefaultAuxio.post(new Runnable() {
                @Override
                public void run() {
                    if (mLayoutDefaultAuxio != null) {
                        applyResponsiveDefaultPlayerLayout(mLayoutDefaultAuxio.getWidth(), mLayoutDefaultAuxio.getHeight());
                    }
                }
            });
        }
        mTxtPlayerTitle = (TextView) findViewById(R.id.txt_player_title);
        mTxtPlayerArtist = (TextView) findViewById(R.id.txt_player_artist);
        mTxtPlayerAlbumBadge = (TextView) findViewById(R.id.txt_player_album_badge);
        mTxtCurrentTime = (TextView) findViewById(R.id.txt_current_time);
        mTxtTotalTime = (TextView) findViewById(R.id.txt_total_time);
        mSeekbarPlayback = (SeekBar) findViewById(R.id.seekbar_playback);
        mBtnShuffle = (ImageButton) findViewById(R.id.btn_shuffle);
        mBtnPrev = (ImageButton) findViewById(R.id.btn_prev);
        mContainerPlayPause = (FrameLayout) findViewById(R.id.container_play_pause);
        mBtnPlayPause = (ImageView) findViewById(R.id.btn_play_pause);
        mBtnNext = (ImageButton) findViewById(R.id.btn_next);
        mBtnRepeat = (ImageButton) findViewById(R.id.btn_repeat);

        if (mTxtPlayerTitle != null) {
            mTxtPlayerTitle.setSelected(true);
        }

        if (mBtnPlayerHandle != null) {
            mBtnPlayerHandle.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showPage(PAGE_LIBRARY);
                }
            });
        }
        if (mLayoutDefaultAuxio != null) {
            final float[] swipeStartY = new float[] { -1f };
            final float[] swipeStartX = new float[] { -1f };
            mLayoutDefaultAuxio.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View v, android.view.MotionEvent event) {
                    if (!mIsFullTouchPortrait) return false;
                    int act = event.getActionMasked();
                    if (act == android.view.MotionEvent.ACTION_DOWN) {
                        swipeStartX[0] = event.getRawX();
                        swipeStartY[0] = event.getRawY();
                        return true;
                    } else if (act == android.view.MotionEvent.ACTION_UP) {
                        float dx = event.getRawX() - swipeStartX[0];
                        float dy = event.getRawY() - swipeStartY[0];
                        swipeStartY[0] = -1f;
                        if (dy > dp(68) && Math.abs(dy) > Math.abs(dx) * 1.2f) {
                            showPage(PAGE_LIBRARY);
                            return true;
                        }
                    }
                    return false;
                }
            });
        }

        if (mBtnSleepTimer != null) {
            mBtnSleepTimer.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showSleepTimerDialog();
                }
            });
        }

        if (mBtnPlayerBack != null) {
            mBtnPlayerBack.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showPage(PAGE_LIBRARY);
                }
            });
        }

        if (mBtnPlayerLyrics != null) {
            mBtnPlayerLyrics.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showPage(PAGE_LYRICS);
                }
            });
        }

        if (mContainerPlayPause != null) {
            mContainerPlayPause.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    UiMicroAnim.tapBounce(v);
                    if (mIsBound && mService != null) mService.togglePlayPause();
                }
            });
        }

        if (mBtnPrev != null) {
            mBtnPrev.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    UiMicroAnim.tapBounce(v);
                    if (mIsBound && mService != null) mService.playPrevious();
                }
            });
        }

        if (mBtnNext != null) {
            mBtnNext.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    UiMicroAnim.tapBounce(v);
                    if (mIsBound && mService != null) mService.playNext();
                }
            });
        }

        if (mBtnShuffle != null) {
            mBtnShuffle.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (mIsBound && mService != null) {
                        mService.toggleShuffle();
                        UiMicroAnim.togglePulse(v);
                        updatePlaybackControls();
                    }
                }
            });
        }

        if (mBtnRepeat != null) {
            mBtnRepeat.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (mIsBound && mService != null) {
                        mService.cycleRepeatMode();
                        UiMicroAnim.togglePulse(v);
                        updatePlaybackControls();
                    }
                }
            });
        }

        if (mSeekbarPlayback != null) {
            mSeekbarPlayback.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser && mTxtCurrentTime != null) {
                        mTxtCurrentTime.setText(TimeUtils.formatDuration(progress));
                    }
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {
                    mUserIsSeeking = true;
                }

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {
                    mUserIsSeeking = false;
                    if (mIsBound && mService != null) {
                        mService.seekTo(seekBar.getProgress());
                    }
                }
            });
        }

        // SonicPlay Format Badge & Quick Actions Row
        mTxtPlayerFormatBadge = (TextView) findViewById(R.id.txt_player_format_badge);
        mTxtPlayerSpec = (TextView) findViewById(R.id.txt_player_spec);
        mTxtPlayerAudioMode = (TextView) findViewById(R.id.txt_player_audio_mode);

        mBtnQuickFav = findViewById(R.id.btn_quick_fav);
        mImgQuickFav = (ImageView) findViewById(R.id.img_quick_fav);
        mTxtQuickFav = (TextView) findViewById(R.id.txt_quick_fav);

        mBtnQuickLyrics = findViewById(R.id.btn_quick_lyrics);
        mImgQuickLyrics = (ImageView) findViewById(R.id.img_quick_lyrics);
        mTxtQuickLyrics = (TextView) findViewById(R.id.txt_quick_lyrics);

        mBtnQuickLibrary = findViewById(R.id.btn_quick_library);
        mImgQuickLibrary = (ImageView) findViewById(R.id.img_quick_library);
        mTxtQuickLibrary = (TextView) findViewById(R.id.txt_quick_library);

        mBtnQuickRetro = findViewById(R.id.btn_quick_retro);
        mImgQuickRetro = (ImageView) findViewById(R.id.img_quick_retro);
        mTxtQuickRetro = (TextView) findViewById(R.id.txt_quick_retro);
        updateQuickActionColors(false);

        if (mBtnQuickFav != null) {
            mBtnQuickFav.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    boolean newSelected = !mBtnQuickFav.isSelected();
                    Track cur = (mService != null) ? mService.getCurrentTrack() : null;
                    if (cur != null) {
                        toggleFavorite(cur);
                    }
                }
            });
        }

        if (mBtnQuickLyrics != null) {
            mBtnQuickLyrics.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showPage(PAGE_LYRICS);
                }
            });
        }

        if (mBtnQuickLibrary != null) {
            mBtnQuickLibrary.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Track current = mService != null ? mService.getCurrentTrack() : mCurrentTrack;
                    showAddToPlaylistDialog(current);
                }
            });
        }

        if (mBtnQuickRetro != null) {
            mBtnQuickRetro.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showPage(PAGE_LIBRARY);
                    selectLibraryTab(2); // Songs Queue tab
                }
            });
            mBtnQuickRetro.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    boolean curRetro = ThemeUtils.isRetroMode(MainActivity.this);
                    ThemeUtils.setRetroMode(MainActivity.this, !curRetro);
                    updatePlayerModeStyle();
                    Toast.makeText(MainActivity.this, !curRetro ? "DAP Retro Deck Active" : "Modern Deck Active", Toast.LENGTH_SHORT).show();
                    return true;
                }
            });
        }

        // 2. Retro Deck Views (Sonicplay DAP)
        mBtnRetroBack = (ImageButton) findViewById(R.id.btn_retro_back);
        mBtnRetroSettings = (ImageButton) findViewById(R.id.btn_retro_settings);
        mTxtRetroPlayStatus = (TextView) findViewById(R.id.txt_retro_play_status);
        mTxtRetroChipSpec = (TextView) findViewById(R.id.txt_retro_chip_spec);
        mTxtRetroTitle = (TextView) findViewById(R.id.txt_retro_title);
        mTxtRetroArtist = (TextView) findViewById(R.id.txt_retro_artist);
        mTxtRetroDigitalClock = (TextView) findViewById(R.id.txt_retro_digital_clock);
        mTxtRetroTime = (TextView) findViewById(R.id.txt_retro_time);
        mTxtRetroBadge = (TextView) findViewById(R.id.txt_retro_badge);

        mTabRetroQueue = (TextView) findViewById(R.id.tab_retro_queue);
        mTabRetroLyrics = (TextView) findViewById(R.id.tab_retro_lyrics);
        mTxtRetroTabInfo = (TextView) findViewById(R.id.txt_retro_tab_info);
        mFlipperRetroContent = (ViewFlipper) findViewById(R.id.flipper_retro_content);
        mListRetroQueue = (ListView) findViewById(R.id.list_retro_queue);
        mListRetroLyrics = (ListView) findViewById(R.id.list_retro_lyrics);
        mTxtRetroNoLyrics = (TextView) findViewById(R.id.txt_retro_no_lyrics);

        mSeekbarRetro = (SeekBar) findViewById(R.id.seekbar_retro);
        mBtnRetroPrev = (ImageButton) findViewById(R.id.btn_retro_prev);
        mBtnRetroPlayPause = (ImageButton) findViewById(R.id.btn_retro_play_pause);
        mBtnRetroNext = (ImageButton) findViewById(R.id.btn_retro_next);
        mBtnRetroShuf = (TextView) findViewById(R.id.btn_retro_shuf);
        mBtnRetroRep = (TextView) findViewById(R.id.btn_retro_rep);
        mBtnRetroPl = (TextView) findViewById(R.id.btn_retro_pl);

        if (mTxtRetroTitle != null) {
            mTxtRetroTitle.setSelected(true);
        }

        mRetroQueueAdapter = new RetroQueueAdapter(this);
        if (mListRetroQueue != null) {
            mListRetroQueue.setAdapter(mRetroQueueAdapter);
            mListRetroQueue.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                    if (mIsBound && mService != null) {
                        mService.setPlaylist(mService.getPlaylist(), position);
                    }
                }
            });
        }

        mRetroLyricsAdapter = new RetroLyricsAdapter(this);
        if (mListRetroLyrics != null) {
            mListRetroLyrics.setAdapter(mRetroLyricsAdapter);
            mListRetroLyrics.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                    LyricLine line = mRetroLyricsAdapter.getItem(position);
                    if (line != null && mIsBound && mService != null) {
                        mService.seekTo(line.getTimestampMs());
                    }
                }
            });
        }

        if (mTabRetroQueue != null) {
            mTabRetroQueue.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showRetroTab(0);
                }
            });
        }

        if (mTabRetroLyrics != null) {
            mTabRetroLyrics.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showRetroTab(1);
                }
            });
        }

        if (mBtnRetroBack != null) {
            mBtnRetroBack.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showPage(PAGE_LIBRARY);
                }
            });
        }

        if (mBtnRetroSettings != null) {
            mBtnRetroSettings.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(MainActivity.this, SettingsActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    startActivity(intent);
                }
            });
        }

        if (mBtnRetroPlayPause != null) {
            mBtnRetroPlayPause.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (mIsBound && mService != null) mService.togglePlayPause();
                }
            });
        }

        if (mBtnRetroPrev != null) {
            mBtnRetroPrev.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (mIsBound && mService != null) mService.playPrevious();
                }
            });
        }

        if (mBtnRetroNext != null) {
            mBtnRetroNext.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (mIsBound && mService != null) mService.playNext();
                }
            });
        }

        if (mBtnRetroShuf != null) {
            mBtnRetroShuf.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (mIsBound && mService != null) {
                        mService.toggleShuffle();
                        updatePlaybackControls();
                    }
                }
            });
        }

        if (mBtnRetroRep != null) {
            mBtnRetroRep.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (mIsBound && mService != null) {
                        mService.cycleRepeatMode();
                        updatePlaybackControls();
                    }
                }
            });
        }

        if (mBtnRetroPl != null) {
            mBtnRetroPl.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showPage(PAGE_LIBRARY);
                }
            });
        }

        if (mSeekbarRetro != null) {
            mSeekbarRetro.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser && mCurrentTrack != null) {
                        if (mTxtRetroDigitalClock != null) {
                            mTxtRetroDigitalClock.setText(TimeUtils.formatDuration(progress));
                        }
                    }
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {
                    mUserIsSeeking = true;
                }

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {
                    mUserIsSeeking = false;
                    if (mIsBound && mService != null) {
                        mService.seekTo(seekBar.getProgress());
                    }
                }
            });
        }

        showRetroTab(0);
        updatePlayerModeStyle();
    }

    private void showRetroTab(int tabIndex) {
        if (mFlipperRetroContent != null) {
            mFlipperRetroContent.setDisplayedChild(tabIndex);
        }
        if (tabIndex == 0 && mService != null && mListRetroQueue != null) {
            mListRetroQueue.setSelection(Math.max(0, mService.getCurrentIndex() - 1));
        } else if (tabIndex == 1 && mListRetroLyrics != null && mRetroLyricsAdapter != null) {
            final int activeIdx = mRetroLyricsAdapter.getActiveIndex();
            if (activeIdx >= 0) {
                mListRetroLyrics.post(new Runnable() {
                    @Override
                    public void run() {
                        if (mListRetroLyrics != null) {
                            int listHeight = mListRetroLyrics.getHeight();
                            int offset = Math.max(0, (listHeight > 0 ? listHeight / 3 : 0));
                            mListRetroLyrics.setSelectionFromTop(activeIdx, offset);
                        }
                    }
                });
            }
        }
        applyRetroDeckAccent();
    }

    private void updatePlayerModeStyle() {
        boolean isRetro = ThemeUtils.isRetroMode(this);
        mIsCurrentlyRetro = isRetro;
        mActivePlayerMode = isRetro ? ThemeUtils.MODE_RETRO : ThemeUtils.MODE_DEFAULT;
        applyPlayerSkin();
    }

    private void applyRetroDeckAccent() {
        if (mLayoutRetroDeck == null) return;
        int primary = ThemeUtils.getRetroAccentColor(this);
        int dimPrimary = ThemeUtils.getRetroAccentDimColor(this);
        int secondary = ThemeUtils.getRetroSecondaryAccentColor(this);
        int dimSecondary = ThemeUtils.getRetroSecondaryAccentDimColor(this);
        int secondaryFill = ThemeUtils.getRetroSecondaryAccentFillColor(this);
        int darkFill = Color.parseColor("#141914");

        setRetroTextColor(R.id.txt_retro_header, primary);
        setRetroTextColor(R.id.txt_retro_play_status, primary);
        setRetroTextColor(R.id.txt_retro_chip_spec, primary);
        setRetroTextColor(R.id.txt_retro_title, primary);
        setRetroTextColor(R.id.txt_retro_artist, dimPrimary);
        setRetroTextColor(R.id.txt_retro_digital_clock, primary);
        setRetroTextColor(R.id.txt_retro_time, dimPrimary);
        setRetroTextColor(R.id.txt_retro_tab_info, dimSecondary);
        setRetroTextColor(R.id.txt_retro_no_lyrics, dimPrimary);

        setRetroStroke(R.id.layout_retro_lcd, primary, 2);
        setRetroStroke(R.id.layout_retro_frame, primary, 1);
        setRetroBoxStyle(R.id.btn_retro_back, darkFill, primary, 1);
        setRetroBoxStyle(R.id.btn_retro_settings, darkFill, primary, 1);
        if (mBtnRetroBack != null) mBtnRetroBack.setColorFilter(primary, android.graphics.PorterDuff.Mode.SRC_IN);
        if (mBtnRetroSettings != null) mBtnRetroSettings.setColorFilter(primary, android.graphics.PorterDuff.Mode.SRC_IN);

        setRetroTextColor(R.id.txt_retro_badge, primary);
        setRetroBoxStyle(R.id.txt_retro_badge, darkFill, primary, 1);

        int activeTab = (mFlipperRetroContent != null) ? mFlipperRetroContent.getDisplayedChild() : 0;
        if (mTabRetroQueue != null) {
            boolean qActive = (activeTab == 0);
            mTabRetroQueue.setTextColor(qActive ? secondary : dimPrimary);
            setRetroBoxStyle(R.id.tab_retro_queue, qActive ? secondaryFill : Color.TRANSPARENT, qActive ? secondary : primary, 1);
        }
        if (mTabRetroLyrics != null) {
            boolean lActive = (activeTab != 0);
            mTabRetroLyrics.setTextColor(lActive ? secondary : dimPrimary);
            setRetroBoxStyle(R.id.tab_retro_lyrics, lActive ? secondaryFill : Color.TRANSPARENT, lActive ? secondary : primary, 1);
        }

        boolean isShuf = mService != null && mService.isShuffle();
        boolean isRep = mService != null && mService.getRepeatMode() != PlaybackService.RepeatMode.OFF;
        if (mBtnRetroShuf != null) {
            mBtnRetroShuf.setTextColor(isShuf ? secondary : dimPrimary);
            setRetroBoxStyle(R.id.btn_retro_shuf, isShuf ? secondaryFill : darkFill, isShuf ? secondary : primary, isShuf ? 2 : 1);
        }
        if (mBtnRetroRep != null) {
            mBtnRetroRep.setTextColor(isRep ? secondary : dimPrimary);
            setRetroBoxStyle(R.id.btn_retro_rep, isRep ? secondaryFill : darkFill, isRep ? secondary : primary, isRep ? 2 : 1);
        }
        if (mBtnRetroPl != null) {
            mBtnRetroPl.setTextColor(secondary);
            setRetroBoxStyle(R.id.btn_retro_pl, darkFill, primary, 1);
        }

        if (mSeekbarRetro != null) {
            android.graphics.drawable.Drawable progress = mSeekbarRetro.getProgressDrawable();
            if (progress != null) {
                progress = progress.mutate();
                if (progress instanceof android.graphics.drawable.LayerDrawable) {
                    android.graphics.drawable.LayerDrawable layers = (android.graphics.drawable.LayerDrawable) progress;
                    android.graphics.drawable.Drawable active = layers.findDrawableByLayerId(android.R.id.progress);
                    android.graphics.drawable.Drawable track = layers.findDrawableByLayerId(android.R.id.background);
                    if (active != null) active.setColorFilter(primary, android.graphics.PorterDuff.Mode.SRC_IN);
                    if (track != null) track.setColorFilter(dimPrimary, android.graphics.PorterDuff.Mode.SRC_IN);
                }
                mSeekbarRetro.setProgressDrawable(progress);
            }
            android.graphics.drawable.Drawable thumb = mSeekbarRetro.getThumb();
            if (thumb != null) thumb.mutate().setColorFilter(primary, android.graphics.PorterDuff.Mode.SRC_IN);
        }
        setRetroBoxStyle(R.id.btn_retro_prev, darkFill, dimPrimary, 1);
        setRetroBoxStyle(R.id.btn_retro_play_pause, darkFill, dimPrimary, 1);
        setRetroBoxStyle(R.id.btn_retro_next, darkFill, dimPrimary, 1);
        if (mBtnRetroPlayPause != null) mBtnRetroPlayPause.setColorFilter(primary, android.graphics.PorterDuff.Mode.SRC_IN);
        if (mBtnRetroPrev != null) mBtnRetroPrev.setColorFilter(primary, android.graphics.PorterDuff.Mode.SRC_IN);
        if (mBtnRetroNext != null) mBtnRetroNext.setColorFilter(primary, android.graphics.PorterDuff.Mode.SRC_IN);
        if (mRetroQueueAdapter != null) mRetroQueueAdapter.refreshAccent();
        if (mRetroLyricsAdapter != null) mRetroLyricsAdapter.refreshAccent();
    }

    public void switchSkinCleanly(final String newSkin) {
        switchSkinCleanly(newSkin, false);
    }

    public void switchSkinCleanly(final String newSkin, final boolean openSkinsMenu) {
        if (newSkin == null || newSkin.equals(mActivePlayerSkin)) return;
        ThemeUtils.setPlayerSkin(this, newSkin);
        mActivePlayerSkin = newSkin;
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                applyPlayerSkin();
                if (openSkinsMenu) {
                    navigateToActiveSkinSkinsMenu();
                }
            }
        });
    }

    private void navigateToActiveSkinSkinsMenu() {
        if (ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin)) {
            updateZuneSkinSelection(ThemeUtils.SKIN_ZUNE_3D);
            showZunePage(6);
        } else if (ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin)) {
            showTaPage(3);
            updateTaSettingsSkinCards();
            if (mFlipperTaSettings != null) {
                mFlipperTaSettings.setDisplayedChild(1);
            }
        } else {
            Intent intent = new Intent(MainActivity.this, SettingsActivity.class);
            intent.putExtra(SettingsActivity.EXTRA_OPEN_SKINS, true);
            startActivity(intent);
        }
    }

    private void teardownInactiveSkins(String activeSkin) {
        if (!ThemeUtils.SKIN_TURNTABLE_AIR.equals(activeSkin)) {
            if (mTurntableDiscAnimator != null) {
                mTurntableDiscAnimator.cancel();
                mTurntableDiscAnimator = null;
            }
            if (mViewTaFrostedTurntable != null) {
                mViewTaFrostedTurntable.releaseResources();
            }
            if (mViewTaMarketOscilloscope != null) {
                mViewTaMarketOscilloscope.releaseResources();
            }
            if (mCarouselTaCards != null) {
                mCarouselTaCards.releaseResources();
            }
            if (mImgTaMiniArt != null) {
                mImgTaMiniArt.setImageDrawable(null);
            }
            if (mImgTurntableArt != null) {
                mImgTurntableArt.setImageDrawable(null);
            }
        }
        if (!ThemeUtils.SKIN_ZUNE_3D.equals(activeSkin)) {
            mHandler.removeCallbacks(mZuneWallpaperShuffleRunnable);
            if (mViewZuneKenBurns != null) {
                mViewZuneKenBurns.releaseResources();
            }
            mZuneLastBackdropPath = null;
            if (mViewZuneWallCoverflow != null) {
                mViewZuneWallCoverflow.releaseResources();
            }
            if (mViewZuneCoverflow3D != null) {
                mViewZuneCoverflow3D.releaseResources();
            }
            mZuneWallReady = false;
            mZuneWallSignature = "";
            if (mViewZuneLyricWave != null) {
                mViewZuneLyricWave.releaseResources();
            }
            if (mImgZunePhotoPreview != null) {
                mImgZunePhotoPreview.setImageDrawable(null);
            }
            if (mImgZuneArt != null) {
                mImgZuneArt.setImageDrawable(null);
            }
            if (mImgZuneMainArt != null) {
                mImgZuneMainArt.setImageDrawable(null);
            }
        }
        if (!ThemeUtils.SKIN_DEFAULT.equals(activeSkin)) {
            if (currentScrollAnimator != null) {
                currentScrollAnimator.cancel();
                currentScrollAnimator = null;
            }
            if (currentWaveAnimator != null) {
                currentWaveAnimator.cancel();
                currentWaveAnimator = null;
            }
            if (mLyricsAdapter != null) {
                mLyricsAdapter.cancelVisibleAnimations();
            }
        }
    }

    private void applyPlayerSkin() {
        String skin = ThemeUtils.getPlayerSkin(this);
        mActivePlayerSkin = skin;
        boolean isRetro = ThemeUtils.isRetroMode(this);

        stopTurntableAnimation();
        teardownInactiveSkins(skin);

        ensureSkinInflated(skin);

        if (mLyricsAdapter != null) {
            mLyricsAdapter.setTurntableAirMode(ThemeUtils.SKIN_TURNTABLE_AIR.equals(skin));
        }

        if (ThemeUtils.SKIN_TURNTABLE_AIR.equals(skin)) {
            UiMicroAnim.resetAndCancel(mContainerDefaultEdisound);
            UiMicroAnim.resetAndCancel(mContainerZune3D);
            if (mContainerDefaultEdisound != null) mContainerDefaultEdisound.setVisibility(View.GONE);
            if (mContainerZune3D != null) mContainerZune3D.setVisibility(View.GONE);
            if (mContainerTurntableAir != null) {
                mContainerTurntableAir.setVisibility(View.VISIBLE);
                UiMicroAnim.skinEnter(mContainerTurntableAir);
            }

            if (mListTaTracks != null && mTrackAdapter != null) {
                mListTaTracks.setAdapter(mTrackAdapter);
                mTrackAdapter.notifyDataSetChanged();
            }
            if (mListTaLyrics != null && mLyricsAdapter != null) {
                mListTaLyrics.setAdapter(mLyricsAdapter);
                mLyricsAdapter.attachListView(mListTaLyrics);
            }
            if (mTxtTaHeaderBadge != null && mFlipperTaMain != null && mFlipperTaMain.getDisplayedChild() <= 1 && mTrackAdapter != null) {
                mTxtTaHeaderBadge.setText(String.valueOf(mTrackAdapter.getCount()));
            }
            updateTaSettingsSkinCards();
            updateTaScanBanner();
            renderTaCardsCarousel();
            updateTaMarketDisplay();
            if (mCurrentTrack != null) {
                updateTurntableAirViews(mCurrentTrack);
                loadArtworkForCurrentTrack(mCurrentTrack);
            } else {
                if (mLayoutTaMiniPlayer != null) mLayoutTaMiniPlayer.setVisibility(View.GONE);
            }
            if (mService != null) {
                updateProgress(mService.getCurrentPosition(), mService.getDuration());
                updatePlaybackControls();
                if (mService.isPlaying()) startTurntableAnimation();
            }
            if (mLastRootW > 0 && mLastRootH > 0) {
                updateFullTouchPortraitLayouts(mLastRootW, mLastRootH);
            }
        } else if (ThemeUtils.SKIN_ZUNE_3D.equals(skin)) {
            UiMicroAnim.resetAndCancel(mContainerDefaultEdisound);
            UiMicroAnim.resetAndCancel(mContainerTurntableAir);
            if (mContainerDefaultEdisound != null) mContainerDefaultEdisound.setVisibility(View.GONE);
            if (mContainerTurntableAir != null) mContainerTurntableAir.setVisibility(View.GONE);
            if (mContainerZune3D != null) {
                mContainerZune3D.setVisibility(View.VISIBLE);
                UiMicroAnim.skinEnter(mContainerZune3D);
            }
            if (mZuneLastBackdropPath == null) {
                refreshZunePhotoWallpaper(true);
            } else if (mViewZuneKenBurns != null) {
                mViewZuneKenBurns.resumeMotion();
            }
            restartZuneWallpaperShuffleIfNeeded();
            if (!isZuneLibraryScanning()) {
                prewarmZuneAlbumWallAsync();
            }
            updateZuneScanBanner();

            if (mListZuneTracks != null && mTrackAdapter != null) {
                mListZuneTracks.setAdapter(mTrackAdapter);
            }
            if (mListZuneLyrics != null && mLyricsAdapter != null) {
                mListZuneLyrics.setAdapter(mLyricsAdapter);
                mLyricsAdapter.attachListView(mListZuneLyrics);
            }
            if (mCurrentTrack != null) {
                updateZune3DViews(mCurrentTrack);
                loadArtworkForCurrentTrack(mCurrentTrack);
            }
            if (mService != null) {
                updateProgress(mService.getCurrentPosition(), mService.getDuration());
                updatePlaybackControls();
            }
            if (mLastRootW > 0 && mLastRootH > 0) {
                updateFullTouchPortraitLayouts(mLastRootW, mLastRootH);
            }
        } else {
            // Default EdiSound Mode
            UiMicroAnim.resetAndCancel(mContainerTurntableAir);
            UiMicroAnim.resetAndCancel(mContainerZune3D);
            if (mContainerTurntableAir != null) mContainerTurntableAir.setVisibility(View.GONE);
            if (mContainerZune3D != null) mContainerZune3D.setVisibility(View.GONE);
            if (mContainerDefaultEdisound != null) {
                mContainerDefaultEdisound.setVisibility(View.VISIBLE);
                UiMicroAnim.skinEnter(mContainerDefaultEdisound);
            }

            if (mListTracks != null && mTrackAdapter != null) {
                mListTracks.setAdapter(mTrackAdapter);
            }
            if (mListLyrics != null && mLyricsAdapter != null) {
                mLyricsAdapter.attachListView(mListLyrics);
            }
            int child = isRetro ? 1 : 0;
            if (mFlipperNowPlayingStyle != null) mFlipperNowPlayingStyle.setDisplayedChild(child);
            if (mLayoutDefaultAuxio != null) mLayoutDefaultAuxio.setVisibility(isRetro ? View.GONE : View.VISIBLE);
            if (mLayoutRetroDeck != null) mLayoutRetroDeck.setVisibility(isRetro ? View.VISIBLE : View.GONE);

            if (isRetro) {
                showRetroTab(0);
                if (mCurrentTrack != null) updateRetroDeckViews(mCurrentTrack);
                applyRetroDeckAccent();
            } else {
                if (mCurrentTrack != null) updateNowPlayingViews(mCurrentTrack);
            }
            if (mCurrentTrack != null) loadArtworkForCurrentTrack(mCurrentTrack);
            if (mService != null) {
                updateProgress(mService.getCurrentPosition(), mService.getDuration());
                updatePlaybackControls();
            }
        }
    }

    private void startTurntableAnimation() {
        if (!ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin)) return;
        if (mViewTaFrostedTurntable != null) mViewTaFrostedTurntable.setPlaying(true);
        if (mViewTurntableTonearm != null) mViewTurntableTonearm.setRotation(18f);
        if (mTurntableDiscAnimator != null && mTurntableDiscAnimator.isRunning()) return;
        if (mTurntableDiscAnimator == null) {
            mTurntableDiscAnimator = ValueAnimator.ofFloat(0f, 360f);
            mTurntableDiscAnimator.setDuration(4200);
            mTurntableDiscAnimator.setRepeatCount(ValueAnimator.INFINITE);
            mTurntableDiscAnimator.setInterpolator(new LinearInterpolator());
            mTurntableDiscAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator animation) {
                    float val = (Float) animation.getAnimatedValue();
                    if (mImgTaMiniArt != null) mImgTaMiniArt.setRotation(val);
                    if (mImgTurntableArt != null) mImgTurntableArt.setRotation(val);
                    if (mViewTurntablePlatterBg != null) mViewTurntablePlatterBg.setRotation(val);
                }
            });
        }
        mTurntableDiscAnimator.start();
    }

    private void stopTurntableAnimation() {
        if (mTurntableDiscAnimator != null) {
            mTurntableDiscAnimator.cancel();
        }
        if (mViewTaFrostedTurntable != null) mViewTaFrostedTurntable.setPlaying(false);
        if (mViewTurntableTonearm != null) mViewTurntableTonearm.setRotation(-4f);
    }

    private void initSkinContainers() {
        // Handled via lazy ViewStub inflation in ensureSkinInflated()
    }

    private void ensureSkinInflated(String skin) {
        if (ThemeUtils.SKIN_TURNTABLE_AIR.equals(skin)) {
            if (mContainerTurntableAir == null) {
                ViewStub stub = (ViewStub) findViewById(R.id.stub_turntable_air);
                if (stub != null) {
                    mContainerTurntableAir = stub.inflate();
                } else {
                    mContainerTurntableAir = findViewById(R.id.container_turntable_air);
                }
                initTurntableAirSkin();
            }
        } else if (ThemeUtils.SKIN_ZUNE_3D.equals(skin)) {
            if (mContainerZune3D == null) {
                ViewStub stub = (ViewStub) findViewById(R.id.stub_zune_3d);
                if (stub != null) {
                    mContainerZune3D = stub.inflate();
                } else {
                    mContainerZune3D = findViewById(R.id.container_zune_3d);
                }
                initZune3DSkin();
            }
        } else {
            if (mContainerDefaultEdisound == null) {
                ViewStub stub = (ViewStub) findViewById(R.id.stub_default_edisound);
                if (stub != null) {
                    mContainerDefaultEdisound = stub.inflate();
                } else {
                    mContainerDefaultEdisound = findViewById(R.id.container_default_edisound);
                }
                initDefaultEdisoundSkin();
            }
        }
    }

    private void initDefaultEdisoundSkin() {
        if (mContainerDefaultEdisound == null) return;
        mViewFlipper = (ViewFlipper) mContainerDefaultEdisound.findViewById(R.id.view_flipper_main);
        initLibraryViews();
        initNowPlayingViews();
        initLyricsViews();
        if (mTrackAdapter != null && mRepository != null) {
            List<Track> filtered = mRepository.getFilteredTracks();
            if (filtered != null && !filtered.isEmpty()) {
                mTrackAdapter.setTracks(filtered);
            } else if (mRepository.getMasterTracks() != null) {
                mTrackAdapter.setTracks(mRepository.getMasterTracks());
            }
        }
    }

    private void showTaPage(int page) {
        if (mFlipperTaMain == null) return;
        int prev = mFlipperTaMain.getDisplayedChild();
        if (prev < 4) {
            mTaPreviousPage = prev;
        }
        mFlipperTaMain.setDisplayedChild(page);
        if (prev != page) {
            View incoming = mFlipperTaMain.getCurrentView();
            if (page == 4) {
                UiMicroAnim.modalOpen(incoming);
            } else {
                UiMicroAnim.tabSlide(incoming, page >= prev ? 1 : -1);
            }
        }

        // Hide Menu Header & Divider on Full Now Playing overlay (1:1 PlayerView behavior)
        boolean isFullPlayer = (page == 4);
        if (mBarTaTopHeader != null) {
            mBarTaTopHeader.setVisibility(isFullPlayer ? View.GONE : View.VISIBLE);
        }
        if (mViewTaTopDivider != null) {
            mViewTaTopDivider.setVisibility(isFullPlayer ? View.GONE : View.VISIBLE);
        }
        if (isFullPlayer && mLayoutTaSearchBar != null) {
            mLayoutTaSearchBar.setVisibility(View.GONE);
        }
        if (isFullPlayer && prev != 4 && mFlipperTaPlayerContent != null) {
            mFlipperTaPlayerContent.setDisplayedChild(0);
            if (mLayoutTaPlayerMeta != null) mLayoutTaPlayerMeta.setVisibility(View.VISIBLE);
            if (mBtnTaToggleLyrics != null) mBtnTaToggleLyrics.setText("♪");
        }

        // Update Top Header Title & Badge (Music [N] / Market [Live] / Settings [System])
        if (mTxtTaHeaderTitle != null) {
            if (page == 2) mTxtTaHeaderTitle.setText("Market");
            else if (page == 3) mTxtTaHeaderTitle.setText("Settings");
            else mTxtTaHeaderTitle.setText("Music");
        }
        if (mTxtTaHeaderBadge != null) {
            if (page == 2) {
                mTxtTaHeaderBadge.setText("Live");
            } else if (page == 3) {
                mTxtTaHeaderBadge.setText("System");
            } else {
                int count = (mRepository != null && mRepository.getMasterTracks() != null)
                        ? mRepository.getMasterTracks().size()
                        : (mTrackAdapter != null ? mTrackAdapter.getCount() : 0);
                mTxtTaHeaderBadge.setText(String.valueOf(count));
            }
        }

        // Update 4 capsule pills: List (0), Cards (1), Market (2), Settings (3)
        if (mBtnTaTabList != null) {
            mBtnTaTabList.setBackgroundResource(page == 0 ? R.drawable.bg_ta_nav_pill_active : 0);
            mBtnTaTabList.setTextColor(page == 0 ? 0xFF0F172A : 0xFF64748B);
        }
        if (mBtnTaTabCards != null) {
            mBtnTaTabCards.setBackgroundResource(page == 1 ? R.drawable.bg_ta_nav_pill_active : 0);
            mBtnTaTabCards.setTextColor(page == 1 ? 0xFF0F172A : 0xFF64748B);
        }
        if (mBtnTaTabMarket != null) {
            mBtnTaTabMarket.setBackgroundResource(page == 2 ? R.drawable.bg_ta_nav_pill_market_active : 0);
            mBtnTaTabMarket.setTextColor(page == 2 ? 0xFF15803D : 0xFF64748B);
        }
        if (mBtnTaTabSettings != null) {
            mBtnTaTabSettings.setBackgroundResource(page == 3 ? R.drawable.bg_ta_nav_pill_active : 0);
            mBtnTaTabSettings.setTextColor(page == 3 ? 0xFF0F172A : 0xFF64748B);
        }

        if (page == 1) {
            renderTaCardsCarousel();
        } else if (page == 2) {
            updateTaMarketDisplay();
        } else if (page == 3) {
            if (mFlipperTaSettings != null) mFlipperTaSettings.setDisplayedChild(0);
            updateTaSettingsSkinCards();
        }

        // Persistent MiniPlayerBar visible across all 4 menu views (hidden only on full player page 4)
        if (mLayoutTaMiniPlayer != null) {
            mLayoutTaMiniPlayer.setVisibility((page == 4 || mCurrentTrack == null) ? View.GONE : View.VISIBLE);
        }

        // Keep Market oscilloscope & ticker warm in memory while playing in foreground
        if (mViewTaMarketOscilloscope != null) {
            boolean active = (mService != null && mService.isPlaying());
            if (active) {
                mViewTaMarketOscilloscope.attachAudioSession(mService.getAudioSessionId());
            }
            mViewTaMarketOscilloscope.setPlaying(active);
            if (page == 2) {
                double livePrice = mViewTaMarketOscilloscope.getLivePrice();
                double deltaPct = mViewTaMarketOscilloscope.getDeltaPct();
                if (livePrice > 0) {
                    String formatted = MarketAssetsData.formatCurrencyValue(livePrice * mTaMarketAmount, mTaTargetCurrency);
                    if (mTxtTaMktPrice != null) mTxtTaMktPrice.setText(formatted);
                    if (mTxtTaMktConvertedValue != null) mTxtTaMktConvertedValue.setText(formatted);
                }
                if (mTxtTaMktChange != null) {
                    mTxtTaMktChange.setText((deltaPct >= 0 ? "↗ +" : "↘ ")
                            + String.format(java.util.Locale.US, "%.2f%%", deltaPct));
                    mTxtTaMktChange.setTextColor(deltaPct >= 0 ? 0xFF15803D : 0xFFBE123C);
                }
            }
        }
        clearTaInputFocus();
    }

    private void setTaMarketCategory(String category) {
        try {
            mTaPriceTapCount = 0;
            mTaPriceLastTapMs = 0L;
            mTaActiveMarketCategory = category;
            TextView[] catBtns = new TextView[] { mBtnTaMktIdx, mBtnTaMktGlobal, mBtnTaMktCrypto, mBtnTaMktForex };
            String[] cats = new String[] { MarketAssetsData.CAT_IDX, MarketAssetsData.CAT_GLOBAL, MarketAssetsData.CAT_CRYPTO, MarketAssetsData.CAT_FOREX };
            for (int i = 0; i < catBtns.length; i++) {
                if (catBtns[i] != null) {
                    boolean active = cats[i].equals(category);
                    catBtns[i].setBackgroundResource(active ? R.drawable.bg_ta_nav_pill_active : 0);
                    catBtns[i].setTextColor(active ? 0xFF0F172A : 0xFF64748B);
                }
            }
            List<MarketAsset> list = MarketAssetsData.getAssetsByCategory(category, true);
            if (list.isEmpty()) {
                list = MarketAssetsData.getAssetsByCategory(category, false);
            }
            if (!list.isEmpty()) {
                mTaSelectedAsset = list.get(0);
            }
            UiMicroAnim.contentSwap(mTxtTaMktPrice);
            UiMicroAnim.contentSwap(mViewTaMarketOscilloscope);
            updateTaMarketDisplay();
        } catch (Throwable t) {
            App.recordCaughtCrash(this, "setTaMarketCategory", t);
        }
    }

    private void setTaVizMode(String mode) {
        TextView[] vizBtns = new TextView[] { mBtnTaVizBass, mBtnTaVizMid, mBtnTaVizFull, mBtnTaVizWave, mBtnTaVizMax };
        String[] modes = new String[] { MarketOscilloscopeView.MODE_BASS, MarketOscilloscopeView.MODE_MID, MarketOscilloscopeView.MODE_FULL, MarketOscilloscopeView.MODE_WAVE, MarketOscilloscopeView.MODE_MAX };
        for (int i = 0; i < vizBtns.length; i++) {
            if (vizBtns[i] != null) {
                boolean active = modes[i].equals(mode);
                vizBtns[i].setBackgroundResource(active ? R.drawable.bg_ta_nav_pill_active : 0);
                vizBtns[i].setTextColor(active ? 0xFF0F172A : 0xFF64748B);
            }
        }
        if (mTxtTaMktVizLabel != null) {
            boolean isSpec = MarketOscilloscopeView.MODE_BASS.equals(mode) || MarketOscilloscopeView.MODE_MAX.equals(mode);
            mTxtTaMktVizLabel.setText(isSpec ? "Spectrum" : "Oscilloscope");
        }
        if (mViewTaMarketOscilloscope != null) {
            mViewTaMarketOscilloscope.setMode(mode);
        }
    }

    private void updateTaMarketDisplay() {
        MarketAssetsData.ensureLoaded(this);
        if (mTaSelectedAsset == null) {
            List<MarketAsset> list = MarketAssetsData.getAssetsByCategory(mTaActiveMarketCategory, true);
            if (!list.isEmpty()) mTaSelectedAsset = list.get(0);
        }
        if (mTaSelectedAsset == null) return;

        double unitPrice = MarketAssetsData.convertAssetPrice(mTaSelectedAsset, mTaTargetCurrency);
        double totalConverted = unitPrice * mTaMarketAmount;
        String formattedTotal = MarketAssetsData.formatCurrencyValue(totalConverted, mTaTargetCurrency);

        if (mTxtTaMktEqualsLabel != null) {
            mTxtTaMktEqualsLabel.setText("1 " + mTaSelectedAsset.getName() + " equals");
        }
        if (mTxtTaMktPrice != null) {
            mTxtTaMktPrice.setText(formattedTotal);
        }
        if (mTxtTaMktCurrencyUnit != null) {
            mTxtTaMktCurrencyUnit.setText(mTaTargetCurrency);
        }
        if (mTxtTaMktChange != null) {
            double c = mTaSelectedAsset.getChange24hPercent();
            if (Double.isNaN(c) || Double.isInfinite(c)) c = 0.0;
            mTxtTaMktChange.setText((c >= 0 ? "↗ +" : "↘ ") + String.format(java.util.Locale.US, "%.2f%%", c));
            mTxtTaMktChange.setTextColor(c >= 0 ? 0xFF15803D : 0xFFBE123C);
        }
        if (mTxtTaMktSubMeta != null) {
            String trackName = (mCurrentTrack != null) ? mCurrentTrack.getTitle() : "EdiSound";
            mTxtTaMktSubMeta.setText("● Live Audio · " + trackName + " · " + mTaSelectedAsset.getTicker());
        }
        if (mTxtTaMktTicker != null) {
            mTxtTaMktTicker.setText(mTaSelectedAsset.getTicker());
        }
        if (mTxtTaMktName != null) {
            mTxtTaMktName.setText(mTaSelectedAsset.getName());
        }
        if (mImgTaMktAssetIcon != null) {
            Bitmap bm = MarketAssetsData.loadAssetIcon(this, mTaSelectedAsset);
            if (bm != null) {
                mImgTaMktAssetIcon.setVisibility(View.VISIBLE);
                mImgTaMktAssetIcon.setImageBitmap(bm);
            } else {
                mImgTaMktAssetIcon.setVisibility(View.GONE);
            }
        }
        if (mTxtTaMktConvertedValue != null) {
            mTxtTaMktConvertedValue.setText(formattedTotal);
        }
        MarketAssetsData.CurrencyInfo curInfo = MarketAssetsData.getCurrencyInfo(mTaTargetCurrency);
        if (mTxtTaMktTargetFlag != null) {
            mTxtTaMktTargetFlag.setText(mTaTargetCurrency.length() >= 2 ? mTaTargetCurrency.substring(0, 2) : mTaTargetCurrency);
        }
        if (mTxtTaMktTargetCode != null) {
            mTxtTaMktTargetCode.setText(mTaTargetCurrency);
        }
        if (mTxtTaMktTargetName != null) {
            mTxtTaMktTargetName.setText(curInfo.name);
        }
        if (mTxtTaMktQueueStatus != null && mService != null) {
            mTxtTaMktQueueStatus.setText("Queue • " + (mService.isShuffle() ? "Shuffled" : "Sequential"));
        }
        if (mViewTaMarketOscilloscope != null) {
            String trackLabel = (mCurrentTrack != null) ? (mCurrentTrack.getTitle() + " - " + mCurrentTrack.getArtist()) : "";
            mViewTaMarketOscilloscope.setMarketContext(unitPrice, mTaTargetCurrency, trackLabel);
        }
    }

    private void renderTaCardsCarousel() {
        if (mCarouselTaCards == null) return;
        List<CustomPlaylistStore.Playlist> playlists = (mCustomPlaylistStore != null)
                ? mCustomPlaylistStore.getPlaylists()
                : Collections.<CustomPlaylistStore.Playlist>emptyList();
        int totalCards = 2 + playlists.size();
        if (mTaSelectedCardIdx < 0 || mTaSelectedCardIdx >= totalCards) {
            mTaSelectedCardIdx = 0;
        }
        if (mTxtTaCardsCollectionsBadge != null) {
            mTxtTaCardsCollectionsBadge.setText((1 + playlists.size()) + " COLLECTIONS");
        }

        int likedCount = (mPlaybackStats != null && mRepository != null)
                ? mPlaybackStats.orderedTracks(mRepository.getMasterTracks(), true, 0).size()
                : 0;

        mCarouselTaCards.setData(playlists, likedCount, mTaSelectedCardIdx);
        updateTaCarouselDots(totalCards);
    }

    private void updateTaCarouselDots(int totalCards) {
        if (mLayoutTaCardsDots == null) return;
        mLayoutTaCardsDots.removeAllViews();
        for (int i = 0; i < totalCards; i++) {
            View dot = new View(this);
            boolean active = (i == mTaSelectedCardIdx);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    dp(active ? 18 : 6), dp(5));
            lp.leftMargin = dp(3);
            lp.rightMargin = dp(3);
            dot.setBackgroundResource(active ? R.drawable.bg_ta_dot_active : R.drawable.bg_ta_dot_inactive);
            final int targetIdx = i;
            dot.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (mCarouselTaCards != null) mCarouselTaCards.smoothScrollToIndex(targetIdx);
                }
            });
            mLayoutTaCardsDots.addView(dot, lp);
        }
    }

    private void onTaCarouselCardClicked(int cardIdx) {
        List<CustomPlaylistStore.Playlist> playlists = (mCustomPlaylistStore != null)
                ? mCustomPlaylistStore.getPlaylists()
                : Collections.<CustomPlaylistStore.Playlist>emptyList();
        int totalCards = 2 + playlists.size();
        if (cardIdx == 0) {
            openTaCollection("liked");
        } else if (cardIdx == totalCards - 1) {
            showCreatePlaylistDialog(mCurrentTrack);
        } else if (cardIdx - 1 < playlists.size()) {
            openTaCollection(playlists.get(cardIdx - 1).id);
        }
    }

    private void openTaCollection(String collectionId) {
        if (mFlipperTaCards == null || mRepository == null) return;
        mTaOpenedCollectionId = collectionId;
        List<Track> resolved = new ArrayList<Track>();
        if ("liked".equals(collectionId)) {
            if (mPlaybackStats != null) {
                resolved = mPlaybackStats.orderedTracks(mRepository.getMasterTracks(), true, 0);
            }
            if (mTxtTaCardDetailTitle != null) mTxtTaCardDetailTitle.setText("Liked Music");
            if (mTxtTaCardDetailSub != null) mTxtTaCardDetailSub.setText(resolved.size() + " Liked Songs");
            if (mBtnTaCardDetailDelete != null) mBtnTaCardDetailDelete.setVisibility(View.GONE);
        } else if (mCustomPlaylistStore != null) {
            CustomPlaylistStore.Playlist target = null;
            for (CustomPlaylistStore.Playlist p : mCustomPlaylistStore.getPlaylists()) {
                if (collectionId.equals(p.id)) {
                    target = p;
                    break;
                }
            }
            if (target == null) return;
            for (String p : target.trackPaths) {
                Track t = mRepository.findTrackByPath(p);
                if (t != null) resolved.add(t);
            }
            if (mTxtTaCardDetailTitle != null) mTxtTaCardDetailTitle.setText(target.name);
            if (mTxtTaCardDetailSub != null) mTxtTaCardDetailSub.setText(resolved.size() + " Songs");
            if (mBtnTaCardDetailDelete != null) mBtnTaCardDetailDelete.setVisibility(View.VISIBLE);
        }

        if (mTaDetailTrackAdapter == null) {
            mTaDetailTrackAdapter = new TrackAdapter(this);
        }
        mTaDetailTrackAdapter.setTracks(resolved);
        mTaDetailTrackAdapter.setCurrentPlayingTrack(mCurrentTrack);
        if (mListTaCardDetailTracks != null) {
            mListTaCardDetailTracks.setAdapter(mTaDetailTrackAdapter);
        }
        mFlipperTaCards.setDisplayedChild(1);
    }

    private void updateTaSettingsSkinCards() {
        String active = ThemeUtils.getPlayerSkin(this);
        boolean isTa = ThemeUtils.SKIN_TURNTABLE_AIR.equals(active);
        boolean isDef = ThemeUtils.SKIN_DEFAULT.equals(active);
        boolean isZune = ThemeUtils.SKIN_ZUNE_3D.equals(active);

        if (mBtnTaSkinTurntableCard != null) {
            mBtnTaSkinTurntableCard.setBackgroundResource(isTa ? R.drawable.bg_ta_skin_card_selected : R.drawable.bg_turntable_card);
        }
        if (mTxtTaSkinTurntableBadge != null) {
            mTxtTaSkinTurntableBadge.setVisibility(isTa ? View.VISIBLE : View.GONE);
        }
        if (mRadioTaSkinTurntable != null) {
            mRadioTaSkinTurntable.setBackgroundResource(isTa ? R.drawable.bg_ta_radio_selected : R.drawable.bg_ta_radio_unselected);
            mRadioTaSkinTurntable.setText(isTa ? "✓" : "");
        }

        if (mBtnTaSkinDefaultCard != null) {
            mBtnTaSkinDefaultCard.setBackgroundResource(isDef ? R.drawable.bg_ta_skin_card_selected : R.drawable.bg_turntable_card);
        }
        if (mTxtTaSkinDefaultCheck != null) {
            mTxtTaSkinDefaultCheck.setBackgroundResource(isDef ? R.drawable.bg_ta_radio_selected : R.drawable.bg_ta_radio_unselected);
            mTxtTaSkinDefaultCheck.setText(isDef ? "✓" : "");
        }

        if (mBtnTaSkinZuneCard != null) {
            mBtnTaSkinZuneCard.setBackgroundResource(isZune ? R.drawable.bg_ta_skin_card_selected : R.drawable.bg_turntable_card);
        }
        if (mTxtTaSkinZuneCheck != null) {
            mTxtTaSkinZuneCheck.setBackgroundResource(isZune ? R.drawable.bg_ta_radio_selected : R.drawable.bg_ta_radio_unselected);
            mTxtTaSkinZuneCheck.setText(isZune ? "✓" : "");
        }
    }

    private void showTaAssetPickerDialog() {
        MarketAssetsData.ensureLoaded(this);
        final List<MarketAsset> categoryAssets = MarketAssetsData.getAssetsByCategory(mTaActiveMarketCategory, true);
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_ta_picker);
        android.view.Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int size = (int) (getResources().getDisplayMetrics().widthPixels * 0.88f);
            w.setLayout(size, (int) (getResources().getDisplayMetrics().heightPixels * 0.78f));
        }

        TextView title = (TextView) dialog.findViewById(R.id.txt_ta_picker_title);
        if (title != null) title.setText("Select Asset (" + categoryAssets.size() + " Visible)");
        View closeBtn = dialog.findViewById(R.id.btn_ta_picker_close);
        if (closeBtn != null) closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });

        final MarketAssetAdapter pickerAdapter = new MarketAssetAdapter(this);
        pickerAdapter.setTargetCurrency(mTaTargetCurrency);
        pickerAdapter.setSelectedAssetId(mTaSelectedAsset != null ? mTaSelectedAsset.getId() : "");
        pickerAdapter.setAssets(categoryAssets);

        ListView lv = (ListView) dialog.findViewById(R.id.list_ta_picker_items);
        if (lv != null) {
            lv.setAdapter(pickerAdapter);
            lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                    MarketAsset chosen = (MarketAsset) pickerAdapter.getItem(position);
                    if (chosen != null) {
                        mTaPriceTapCount = 0;
                        mTaPriceLastTapMs = 0L;
                        mTaSelectedAsset = chosen;
                        updateTaMarketDisplay();
                    }
                    dialog.dismiss();
                }
            });
        }

        EditText search = (EditText) dialog.findViewById(R.id.edit_ta_picker_search);
        if (search != null) {
            search.setHint("Search ticker or name...");
            search.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    String q = s.toString().trim().toLowerCase();
                    if (q.isEmpty()) {
                        pickerAdapter.setAssets(categoryAssets);
                    } else {
                        List<MarketAsset> filtered = new ArrayList<MarketAsset>();
                        for (MarketAsset a : categoryAssets) {
                            if (a.getTicker().toLowerCase().contains(q) || a.getName().toLowerCase().contains(q)) {
                                filtered.add(a);
                            }
                        }
                        pickerAdapter.setAssets(filtered);
                    }
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }
        dialog.show();
    }

    private double parseEditedMarketPrice(String raw) {
        if (raw == null) return -1.0;
        String s = raw.trim().replace(" ", "");
        if (s.isEmpty()) return -1.0;
        int dotCount = 0;
        int commaCount = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '.') dotCount++;
            else if (ch == ',') commaCount++;
        }
        String normalized;
        if (dotCount > 0 && commaCount > 0) {
            if (s.lastIndexOf(',') > s.lastIndexOf('.')) {
                normalized = s.replace(".", "").replace(',', '.');
            } else {
                normalized = s.replace(",", "");
            }
        } else if (dotCount > 1) {
            normalized = s.replace(".", "");
        } else if (commaCount > 1) {
            normalized = s.replace(",", "");
        } else {
            normalized = s.replace(',', '.');
        }
        try {
            double val = Double.parseDouble(normalized);
            if (!Double.isNaN(val) && !Double.isInfinite(val) && val > 0.0) {
                return val;
            }
        } catch (Exception ignored) {}
        return -1.0;
    }

    private void showTaEditPriceDialog() {
        MarketAssetsData.ensureLoaded(this);
        final MarketAsset asset = mTaSelectedAsset;
        if (asset == null) return;

        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_ta_edit_price);
        android.view.Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.88f);
            w.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }

        TextView txtTitle = (TextView) dialog.findViewById(R.id.txt_ta_edit_price_title);
        TextView txtSub = (TextView) dialog.findViewById(R.id.txt_ta_edit_price_sub);
        final EditText editPrice = (EditText) dialog.findViewById(R.id.edit_ta_price_value);
        final TextView txtHint = (TextView) dialog.findViewById(R.id.txt_ta_edit_price_hint);
        View btnClose = dialog.findViewById(R.id.btn_ta_edit_price_close);
        View btnCancel = dialog.findViewById(R.id.btn_ta_edit_price_cancel);
        View btnReset = dialog.findViewById(R.id.btn_ta_edit_price_reset);
        View btnSave = dialog.findViewById(R.id.btn_ta_edit_price_save);

        if (txtTitle != null) {
            txtTitle.setText("Edit Price · " + asset.getTicker());
        }
        if (txtSub != null) {
            txtSub.setText("1 " + asset.getName() + " (" + mTaTargetCurrency + ")");
        }
        if (editPrice != null) {
            double unitPrice = MarketAssetsData.convertAssetPrice(asset, mTaTargetCurrency);
            editPrice.setText(MarketAssetsData.formatEditableNumber(unitPrice));
            editPrice.setSelection(editPrice.getText().length());
            editPrice.selectAll();
            editPrice.requestFocus();
        }

        final Runnable saveAction = new Runnable() {
            @Override
            public void run() {
                if (editPrice == null) return;
                double parsed = parseEditedMarketPrice(editPrice.getText().toString());
                if (parsed <= 0.0) {
                    if (txtHint != null) {
                        txtHint.setText("Enter a valid price greater than 0");
                        txtHint.setTextColor(0xFFBE123C);
                    }
                    return;
                }
                MarketAssetsData.setAssetCustomPriceInCurrency(MainActivity.this, asset, parsed, mTaTargetCurrency);
                updateTaMarketDisplay();
                InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.hideSoftInputFromWindow(editPrice.getWindowToken(), 0);
                }
                dialog.dismiss();
            }
        };

        if (btnSave != null) {
            btnSave.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { saveAction.run(); }
            });
        }
        if (editPrice != null) {
            editPrice.setOnEditorActionListener(new TextView.OnEditorActionListener() {
                @Override
                public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                    if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                            || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                            && event.getAction() == KeyEvent.ACTION_DOWN)) {
                        saveAction.run();
                        return true;
                    }
                    return false;
                }
            });
        }
        if (btnReset != null) {
            btnReset.setVisibility(asset.hasCustomPrice() ? View.VISIBLE : View.GONE);
            btnReset.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    MarketAssetsData.resetAssetCustomPrice(MainActivity.this, asset);
                    updateTaMarketDisplay();
                    if (editPrice != null) {
                        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                        if (imm != null) imm.hideSoftInputFromWindow(editPrice.getWindowToken(), 0);
                    }
                    dialog.dismiss();
                }
            });
        }

        View.OnClickListener dismissListener = new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (editPrice != null) {
                    InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                    if (imm != null) imm.hideSoftInputFromWindow(editPrice.getWindowToken(), 0);
                }
                dialog.dismiss();
            }
        };
        if (btnCancel != null) btnCancel.setOnClickListener(dismissListener);
        if (btnClose != null) btnClose.setOnClickListener(dismissListener);

        dialog.show();
    }

    private void showTaCurrencyPickerDialog() {
        MarketAssetsData.ensureLoaded(this);
        final List<String> allCodes = MarketAssetsData.getAllCurrencyCodes();
        final List<String> shownCodes = new ArrayList<String>(allCodes);

        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_ta_picker);
        android.view.Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int size = (int) (getResources().getDisplayMetrics().widthPixels * 0.88f);
            w.setLayout(size, (int) (getResources().getDisplayMetrics().heightPixels * 0.78f));
        }

        TextView title = (TextView) dialog.findViewById(R.id.txt_ta_picker_title);
        if (title != null) title.setText("Select Target Currency (" + allCodes.size() + ")");
        View closeBtn = dialog.findViewById(R.id.btn_ta_picker_close);
        if (closeBtn != null) closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });

        final BaseAdapter curAdapter = new BaseAdapter() {
            @Override public int getCount() { return shownCodes.size(); }
            @Override public Object getItem(int position) { return shownCodes.get(position); }
            @Override public long getItemId(int position) { return position; }
            @Override public View getView(int position, View convertView, ViewGroup parent) {
                View row = convertView;
                if (row == null) {
                    row = getLayoutInflater().inflate(R.layout.item_market_asset, parent, false);
                }
                String code = shownCodes.get(position);
                MarketAssetsData.CurrencyInfo info = MarketAssetsData.getCurrencyInfo(code);
                TextView flag = (TextView) row.findViewById(R.id.txt_item_mkt_flag);
                ImageView icon = (ImageView) row.findViewById(R.id.img_item_mkt_icon);
                TextView ticker = (TextView) row.findViewById(R.id.txt_item_mkt_ticker);
                TextView price = (TextView) row.findViewById(R.id.txt_item_mkt_price);
                TextView name = (TextView) row.findViewById(R.id.txt_item_mkt_name);
                TextView check = (TextView) row.findViewById(R.id.txt_item_mkt_check);
                if (icon != null) icon.setVisibility(View.GONE);
                if (flag != null) {
                    flag.setVisibility(View.VISIBLE);
                    flag.setText(code.length() >= 2 ? code.substring(0, 2) : code);
                }
                if (ticker != null) ticker.setText(code);
                if (price != null) price.setText("(" + info.symbol + ")");
                if (name != null) name.setText(info.name);
                if (check != null) check.setVisibility(code.equals(mTaTargetCurrency) ? View.VISIBLE : View.GONE);
                return row;
            }
        };

        ListView lv = (ListView) dialog.findViewById(R.id.list_ta_picker_items);
        if (lv != null) {
            lv.setAdapter(curAdapter);
            lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                    String chosen = shownCodes.get(position);
                    mTaTargetCurrency = chosen;
                    MarketAssetsData.saveTargetCurrency(MainActivity.this, chosen);
                    updateTaMarketDisplay();
                    dialog.dismiss();
                }
            });
        }

        EditText search = (EditText) dialog.findViewById(R.id.edit_ta_picker_search);
        if (search != null) {
            search.setHint("Search currency code or country...");
            search.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    String q = s.toString().trim().toLowerCase();
                    shownCodes.clear();
                    for (String c : allCodes) {
                        MarketAssetsData.CurrencyInfo info = MarketAssetsData.getCurrencyInfo(c);
                        if (q.isEmpty() || c.toLowerCase().contains(q) || info.name.toLowerCase().contains(q)) {
                            shownCodes.add(c);
                        }
                    }
                    curAdapter.notifyDataSetChanged();
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }
        dialog.show();
    }

    private void showTaAssetFilterDialog() {
        MarketAssetsData.ensureLoaded(this);
        final List<MarketAsset> catAssets = MarketAssetsData.getAssetsByCategory(mTaActiveMarketCategory, false);
        final List<MarketAsset> shown = new ArrayList<MarketAsset>(catAssets);

        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_ta_picker);
        android.view.Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int size = (int) (getResources().getDisplayMetrics().widthPixels * 0.88f);
            w.setLayout(size, (int) (getResources().getDisplayMetrics().heightPixels * 0.78f));
        }

        TextView title = (TextView) dialog.findViewById(R.id.txt_ta_picker_title);
        if (title != null) title.setText("Filter Assets (" + catAssets.size() + " Total)");
        View closeBtn = dialog.findViewById(R.id.btn_ta_picker_close);
        if (closeBtn != null) closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });

        final BaseAdapter filterAdapter = new BaseAdapter() {
            @Override public int getCount() { return shown.size(); }
            @Override public Object getItem(int position) { return shown.get(position); }
            @Override public long getItemId(int position) { return position; }
            @Override public View getView(int position, View convertView, ViewGroup parent) {
                View row = convertView;
                if (row == null) row = getLayoutInflater().inflate(R.layout.item_market_asset, parent, false);
                MarketAsset a = shown.get(position);
                TextView flag = (TextView) row.findViewById(R.id.txt_item_mkt_flag);
                ImageView icon = (ImageView) row.findViewById(R.id.img_item_mkt_icon);
                TextView ticker = (TextView) row.findViewById(R.id.txt_item_mkt_ticker);
                TextView price = (TextView) row.findViewById(R.id.txt_item_mkt_price);
                TextView name = (TextView) row.findViewById(R.id.txt_item_mkt_name);
                TextView check = (TextView) row.findViewById(R.id.txt_item_mkt_check);
                Bitmap bm = MarketAssetsData.loadAssetIcon(MainActivity.this, a);
                if (bm != null && icon != null) {
                    icon.setVisibility(View.VISIBLE);
                    icon.setImageBitmap(bm);
                    if (flag != null) flag.setVisibility(View.GONE);
                } else if (flag != null) {
                    if (icon != null) icon.setVisibility(View.GONE);
                    flag.setVisibility(View.VISIBLE);
                    flag.setText(a.getFlagEmoji());
                }
                if (ticker != null) ticker.setText(a.getTicker());
                if (price != null) price.setText(a.isVisible() ? "VISIBLE" : "HIDDEN");
                if (name != null) name.setText(a.getName());
                if (check != null) check.setVisibility(a.isVisible() ? View.VISIBLE : View.GONE);
                return row;
            }
        };

        ListView lv = (ListView) dialog.findViewById(R.id.list_ta_picker_items);
        if (lv != null) {
            lv.setAdapter(filterAdapter);
            lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                    MarketAsset a = shown.get(position);
                    a.setVisible(!a.isVisible());
                    MarketAssetsData.saveVisibility(MainActivity.this);
                    filterAdapter.notifyDataSetChanged();
                }
            });
        }

        EditText search = (EditText) dialog.findViewById(R.id.edit_ta_picker_search);
        if (search != null) {
            search.setHint("Filter ticker or company...");
            search.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    String q = s.toString().trim().toLowerCase();
                    shown.clear();
                    for (MarketAsset a : catAssets) {
                        if (q.isEmpty() || a.getTicker().toLowerCase().contains(q) || a.getName().toLowerCase().contains(q)) {
                            shown.add(a);
                        }
                    }
                    filterAdapter.notifyDataSetChanged();
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }
        dialog.show();
    }

    private void initTurntableAirSkin() {
        if (mContainerTurntableAir == null) return;
        MarketAssetsData.ensureLoaded(this);
        mTaTargetCurrency = MarketAssetsData.getSavedTargetCurrency(this);

        mFlipperTaMain = (ViewFlipper) findViewById(R.id.flipper_ta_main);

        // Top Header Views
        mLayoutTaScanBanner = findViewById(R.id.layout_ta_scan_banner);
        mTxtTaScanStatus = (TextView) findViewById(R.id.txt_ta_scan_status);
        mTxtTaScanPct = (TextView) findViewById(R.id.txt_ta_scan_pct);
        mProgressTaScan = (ProgressBar) findViewById(R.id.progress_ta_scan);
        mBarTaTopHeader = findViewById(R.id.bar_ta_top_header);
        mViewTaTopDivider = findViewById(R.id.view_ta_top_divider);
        mTxtTaHeaderTitle = (TextView) findViewById(R.id.txt_ta_header_title);
        mTxtTaHeaderBadge = (TextView) findViewById(R.id.txt_ta_header_badge);
        mBtnTaTabList = (TextView) findViewById(R.id.btn_ta_tab_list);
        mBtnTaTabCards = (TextView) findViewById(R.id.btn_ta_tab_cards);
        mBtnTaTabMarket = (TextView) findViewById(R.id.btn_ta_tab_market);
        mBtnTaTabSettings = (TextView) findViewById(R.id.btn_ta_tab_settings);
        mBtnTaSearchToggle = (ImageButton) findViewById(R.id.btn_ta_search_toggle);
        mLayoutTaSearchBar = findViewById(R.id.layout_ta_search_bar);
        mEditTaSearch = (EditText) findViewById(R.id.edit_ta_search);
        mBtnTaSearchClear = (ImageButton) findViewById(R.id.btn_ta_search_clear);

        // List Tab
        mListTaTracks = (ListView) findViewById(R.id.list_ta_tracks);

        // Cards Carousel Tab
        mFlipperTaCards = (ViewFlipper) findViewById(R.id.flipper_ta_cards);
        mTxtTaCardsCollectionsBadge = (TextView) findViewById(R.id.txt_ta_cards_collections_badge);
        mCarouselTaCards = (TaCardsCarouselView) findViewById(R.id.carousel_ta_cards);
        mBtnTaCardsCarouselPrev = (TextView) findViewById(R.id.btn_ta_cards_carousel_prev);
        mBtnTaCardsCarouselNext = (TextView) findViewById(R.id.btn_ta_cards_carousel_next);
        mLayoutTaCardsDots = (LinearLayout) findViewById(R.id.layout_ta_cards_dots);
        mBtnTaCardDetailBack = (TextView) findViewById(R.id.btn_ta_card_detail_back);
        mTxtTaCardDetailTitle = (TextView) findViewById(R.id.txt_ta_card_detail_title);
        mTxtTaCardDetailSub = (TextView) findViewById(R.id.txt_ta_card_detail_sub);
        mBtnTaCardDetailPlayAll = (TextView) findViewById(R.id.btn_ta_card_detail_play_all);
        mBtnTaCardDetailDelete = (TextView) findViewById(R.id.btn_ta_card_detail_delete);
        mListTaCardDetailTracks = (ListView) findViewById(R.id.list_ta_card_detail_tracks);

        // Market Tab
        mBtnTaMktIdx = (TextView) findViewById(R.id.btn_ta_mkt_idx);
        mBtnTaMktGlobal = (TextView) findViewById(R.id.btn_ta_mkt_global);
        mBtnTaMktCrypto = (TextView) findViewById(R.id.btn_ta_mkt_crypto);
        mBtnTaMktForex = (TextView) findViewById(R.id.btn_ta_mkt_forex);
        mBtnTaMktFilter = (TextView) findViewById(R.id.btn_ta_mkt_filter);
        mBtnTaMktPriceEditTarget = findViewById(R.id.btn_ta_mkt_price_edit_target);
        mTxtTaMktEqualsLabel = (TextView) findViewById(R.id.txt_ta_mkt_equals_label);
        mTxtTaMktPrice = (TextView) findViewById(R.id.txt_ta_mkt_price);
        mTxtTaMktCurrencyUnit = (TextView) findViewById(R.id.txt_ta_mkt_currency_unit);
        mTxtTaMktChange = (TextView) findViewById(R.id.txt_ta_mkt_change);
        mTxtTaMktSubMeta = (TextView) findViewById(R.id.txt_ta_mkt_sub_meta);
        mTxtTaMktVizLabel = (TextView) findViewById(R.id.txt_ta_mkt_viz_label);
        mBtnTaVizBass = (TextView) findViewById(R.id.btn_ta_viz_bass);
        mBtnTaVizMid = (TextView) findViewById(R.id.btn_ta_viz_mid);
        mBtnTaVizFull = (TextView) findViewById(R.id.btn_ta_viz_full);
        mBtnTaVizWave = (TextView) findViewById(R.id.btn_ta_viz_wave);
        mBtnTaVizMax = (TextView) findViewById(R.id.btn_ta_viz_max);
        mCardTaMarketMain = findViewById(R.id.card_ta_market_main);
        mLayoutTaMarketLyrics = findViewById(R.id.layout_ta_market_lyrics);
        mListTaMarketLyrics = (ListView) findViewById(R.id.list_ta_market_lyrics);
        mViewTaMarketOscilloscope = (MarketOscilloscopeView) findViewById(R.id.view_ta_market_oscilloscope);
        mEditTaMktAmount = (EditText) findViewById(R.id.edit_ta_mkt_amount);
        mBtnTaMktAssetSelector = findViewById(R.id.btn_ta_mkt_asset_selector);
        mImgTaMktAssetIcon = (ImageView) findViewById(R.id.img_ta_mkt_asset_icon);
        mTxtTaMktTicker = (TextView) findViewById(R.id.txt_ta_mkt_ticker);
        mTxtTaMktName = (TextView) findViewById(R.id.txt_ta_mkt_name);
        mTxtTaMktConvertedValue = (TextView) findViewById(R.id.txt_ta_mkt_converted_value);
        mBtnTaMktCurrencySelector = findViewById(R.id.btn_ta_mkt_currency_selector);
        mTxtTaMktTargetFlag = (TextView) findViewById(R.id.txt_ta_mkt_target_flag);
        mTxtTaMktTargetCode = (TextView) findViewById(R.id.txt_ta_mkt_target_code);
        mTxtTaMktTargetName = (TextView) findViewById(R.id.txt_ta_mkt_target_name);
        mTxtTaMktQueueStatus = (TextView) findViewById(R.id.txt_ta_mkt_queue_status);
        mBtnTaMktShuf = (ImageButton) findViewById(R.id.btn_ta_mkt_shuf);
        mBtnTaMktPrev = (ImageButton) findViewById(R.id.btn_ta_mkt_prev);
        mBtnTaMktNext = (ImageButton) findViewById(R.id.btn_ta_mkt_next);

        // Settings Tab & Sub-Views
        mFlipperTaSettings = (ViewFlipper) findViewById(R.id.flipper_ta_settings);
        mBtnTaSkinTurntableCard = findViewById(R.id.btn_ta_skin_turntable);
        mBtnTaSkinDefaultCard = findViewById(R.id.btn_ta_skin_default);
        mBtnTaSkinZuneCard = findViewById(R.id.btn_ta_skin_zune);
        mTxtTaSkinTurntableBadge = (TextView) findViewById(R.id.txt_ta_skin_turntable_check);
        mRadioTaSkinTurntable = (TextView) findViewById(R.id.radio_ta_skin_turntable);
        mTxtTaSkinDefaultCheck = (TextView) findViewById(R.id.txt_ta_skin_default_check);
        mTxtTaSkinZuneCheck = (TextView) findViewById(R.id.txt_ta_skin_zune_check);
        mTxtTaLibFolderPath = (TextView) findViewById(R.id.txt_ta_lib_folder_path);
        mTxtTaLibCount = (TextView) findViewById(R.id.txt_ta_lib_count);
        mTxtTaBrightVal = (TextView) findViewById(R.id.txt_ta_bright_val);

        // Full Player Overlay (Page 4)
        mBtnTaPlayerBack = findViewById(R.id.btn_ta_player_back);
        mBtnTaToggleLyrics = (TextView) findViewById(R.id.btn_ta_toggle_lyrics);
        mBtnTaLyricsBack = (TextView) findViewById(R.id.btn_ta_lyrics_back);
        mTxtTaLyricsTitle = (TextView) findViewById(R.id.txt_ta_lyrics_title);
        mTxtTaLyricsArtist = (TextView) findViewById(R.id.txt_ta_lyrics_artist);
        mLayoutTaPlayerMeta = findViewById(R.id.layout_ta_player_meta);
        mFlipperTaPlayerContent = (ViewFlipper) findViewById(R.id.flipper_ta_player_content);
        mViewTaFrostedTurntable = (FrostedTurntableView) findViewById(R.id.view_ta_frosted_turntable);
        mLayoutTaLiveLyric = findViewById(R.id.layout_ta_live_lyric);
        mTxtTaLyric = (TextView) findViewById(R.id.txt_ta_lyric);
        mListTaLyrics = (ListView) findViewById(R.id.list_ta_lyrics);
        mTxtTaTitle = (TextView) findViewById(R.id.txt_ta_title);
        mTxtTaArtist = (TextView) findViewById(R.id.txt_ta_artist);
        mTxtTaCodec = (TextView) findViewById(R.id.txt_ta_codec);
        mTxtTaSampleRate = (TextView) findViewById(R.id.txt_ta_sample_rate);
        mSeekbarTa = (SeekBar) findViewById(R.id.seekbar_ta);
        mTxtTaTime = (TextView) findViewById(R.id.txt_ta_time);
        mTxtTaTotalTime = (TextView) findViewById(R.id.txt_ta_total_time);
        mBtnTaShuffle = (ImageButton) findViewById(R.id.btn_ta_shuffle);
        mBtnTaMode = (ImageButton) findViewById(R.id.btn_ta_mode);
        mBtnTaPrev = (ImageButton) findViewById(R.id.btn_ta_prev);
        mBtnTaPlayPause = (FrameLayout) findViewById(R.id.btn_ta_play_pause);
        mImgTaPlayIcon = (ImageView) findViewById(R.id.img_ta_play_icon);
        mBtnTaNext = (ImageButton) findViewById(R.id.btn_ta_next);
        mBtnTaFav = (ImageButton) findViewById(R.id.btn_ta_fav);
        mBtnTaAddPlaylist = (ImageButton) findViewById(R.id.btn_ta_add_playlist);


        // Persistent Bottom MiniPlayerBar
        mLayoutTaMiniPlayer = findViewById(R.id.layout_ta_mini_player);
        if (mLayoutTaMiniPlayer != null) {
            mLayoutTaMiniPlayer.setVisibility(mCurrentTrack != null ? View.VISIBLE : View.GONE);
        }
        mProgressTaMini = (ProgressBar) findViewById(R.id.progress_ta_mini);
        mImgTaMiniArt = (RoundedArtworkView) findViewById(R.id.img_ta_mini_art);
        mTxtTaMiniTitle = (TextView) findViewById(R.id.txt_ta_mini_title);
        mTxtTaMiniArtist = (TextView) findViewById(R.id.txt_ta_mini_artist);
        mBtnTaMiniFav = (ImageButton) findViewById(R.id.btn_ta_mini_fav);
        mBtnTaMiniPlayPause = (ImageButton) findViewById(R.id.btn_ta_mini_play_pause);
        mBtnTaMiniPlaylist = (ImageButton) findViewById(R.id.btn_ta_mini_playlist);

        if (mImgTaMiniArt != null) mImgTaMiniArt.setCornerRadiusDp(20f);
        if (mTxtTaLyric != null) mTxtTaLyric.setSelected(true);

        // Explicit API-18 SRC_IN dark slate tinting so white/light icons never wash out on white cards
        ImageView[] darkTaIcons = new ImageView[] {
                mBtnTaSearchToggle, mBtnTaSearchClear,
                (mBtnTaPlayerBack instanceof ImageView ? (ImageView) mBtnTaPlayerBack : null),
                mBtnTaShuffle, mBtnTaMode, mBtnTaPrev, mBtnTaNext, mBtnTaAddPlaylist,
                mBtnTaMiniPlayPause, mBtnTaMiniPlaylist,
                mBtnTaMktShuf, mBtnTaMktPrev, mBtnTaMktNext
        };
        for (ImageView iv : darkTaIcons) {
            if (iv != null) iv.setColorFilter(0xFF0F172A, android.graphics.PorterDuff.Mode.SRC_IN);
        }

        // List Tab Track Adapter binding
        if (mListTaTracks != null && mTrackAdapter != null) {
            mListTaTracks.setAdapter(mTrackAdapter);
            mListTaTracks.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                    if (mTrackAdapter == null) return;
                    List<Track> tracks = mTrackAdapter.getTracks();
                    if (tracks == null || position < 0 || position >= tracks.size()) return;
                    Track t = tracks.get(position);
                    if (t != null && mIsBound && mService != null) {
                        try {
                            boolean wasSame = (mCurrentTrack != null && t.getPath() != null && t.getPath().equals(mCurrentTrack.getPath()));
                            if (!wasSame) {
                                mService.setPlaylist(tracks, position);
                            } else {
                                showTaPage(4);
                            }
                        } catch (Throwable ignored) {}
                    }
                }
            });
        }

        if (mListTaLyrics != null && mLyricsAdapter != null) {
            mListTaLyrics.setAdapter(mLyricsAdapter);
            mListTaLyrics.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                    if (mLyricsAdapter != null) {
                        LyricLine line = mLyricsAdapter.getLyric(position);
                        if (line != null) onLyricClick(line, position);
                    }
                }
            });
        }

        if (mListTaMarketLyrics != null && mLyricsAdapter != null) {
            mListTaMarketLyrics.setAdapter(mLyricsAdapter);
            mListTaMarketLyrics.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                    if (mLyricsAdapter != null) {
                        LyricLine line = mLyricsAdapter.getLyric(position);
                        if (line != null) onLyricClick(line, position);
                    }
                }
            });
            mListTaMarketLyrics.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    if (event.getAction() == MotionEvent.ACTION_DOWN
                            || event.getAction() == MotionEvent.ACTION_MOVE) {
                        if (v.getParent() != null) {
                            v.getParent().requestDisallowInterceptTouchEvent(true);
                        }
                    } else if (event.getAction() == MotionEvent.ACTION_UP
                            || event.getAction() == MotionEvent.ACTION_CANCEL) {
                        if (v.getParent() != null) {
                            v.getParent().requestDisallowInterceptTouchEvent(false);
                        }
                    }
                    return false;
                }
            });
        }

        // Cards Carousel Listeners (Touch Swipe + Chevrons + Center Tap)
        if (mCarouselTaCards != null) {
            mCarouselTaCards.setOnCarouselListener(new TaCardsCarouselView.OnCarouselListener() {
                @Override
                public void onCenterCardClicked(int index) {
                    mTaSelectedCardIdx = index;
                    onTaCarouselCardClicked(index);
                }

                @Override
                public void onSelectionChanged(int index) {
                    mTaSelectedCardIdx = index;
                    int total = mCarouselTaCards != null ? mCarouselTaCards.getTotalCards() : 2;
                    updateTaCarouselDots(total);
                }
            });
        }
        if (mBtnTaCardsCarouselPrev != null) {
            mBtnTaCardsCarouselPrev.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (mCarouselTaCards != null) mCarouselTaCards.smoothStep(-1);
                }
            });
        }
        if (mBtnTaCardsCarouselNext != null) {
            mBtnTaCardsCarouselNext.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (mCarouselTaCards != null) mCarouselTaCards.smoothStep(1);
                }
            });
        }
        if (mBtnTaCardDetailBack != null) {
            mBtnTaCardDetailBack.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (mFlipperTaCards != null) mFlipperTaCards.setDisplayedChild(0);
                    mTaOpenedCollectionId = null;
                }
            });
        }
        if (mBtnTaCardDetailPlayAll != null) {
            mBtnTaCardDetailPlayAll.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (mTaDetailTrackAdapter != null && mTaDetailTrackAdapter.getCount() > 0 && mIsBound && mService != null) {
                        mService.setPlaylist(mTaDetailTrackAdapter.getTracks(), 0);
                        showTaPage(4);
                    }
                }
            });
        }
        if (mBtnTaCardDetailDelete != null) {
            mBtnTaCardDetailDelete.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (mTaOpenedCollectionId != null && !"liked".equals(mTaOpenedCollectionId) && mCustomPlaylistStore != null) {
                        mCustomPlaylistStore.deletePlaylist(mTaOpenedCollectionId);
                        mTaOpenedCollectionId = null;
                        if (mFlipperTaCards != null) mFlipperTaCards.setDisplayedChild(0);
                        renderCustomPlaylists();
                        Toast.makeText(MainActivity.this, "Playlist deleted", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }
        if (mListTaCardDetailTracks != null) {
            mListTaCardDetailTracks.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                    if (mTaDetailTrackAdapter != null && mIsBound && mService != null) {
                        List<Track> list = mTaDetailTrackAdapter.getTracks();
                        if (position >= 0 && position < list.size()) {
                            mService.setPlaylist(list, position);
                            showTaPage(4);
                        }
                    }
                }
            });
        }
        renderTaCardsCarousel();

        // Top Navigation Tabs Switching
        if (mBtnTaTabList != null) mBtnTaTabList.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTaPage(0); }
        });
        if (mBtnTaTabCards != null) mBtnTaTabCards.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTaPage(1); }
        });
        if (mBtnTaTabMarket != null) mBtnTaTabMarket.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTaPage(2); }
        });
        if (mBtnTaTabSettings != null) mBtnTaTabSettings.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTaPage(3); }
        });

        // Search Toggle & Input
        if (mBtnTaSearchToggle != null) {
            mBtnTaSearchToggle.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (mLayoutTaSearchBar != null) {
                        boolean visible = mLayoutTaSearchBar.getVisibility() == View.VISIBLE;
                        mLayoutTaSearchBar.setVisibility(visible ? View.GONE : View.VISIBLE);
                        if (!visible && mEditTaSearch != null) {
                            mEditTaSearch.requestFocus();
                            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                            if (imm != null) imm.showSoftInput(mEditTaSearch, InputMethodManager.SHOW_IMPLICIT);
                        }
                    }
                }
            });
        }
        if (mBtnTaSearchClear != null && mEditTaSearch != null) {
            mBtnTaSearchClear.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    mEditTaSearch.setText("");
                    if (mLayoutTaSearchBar != null) mLayoutTaSearchBar.setVisibility(View.GONE);
                    if (mRepository != null && mTrackAdapter != null) {
                        mTrackAdapter.setTracks(mRepository.getMasterTracks());
                    }
                }
            });
            mEditTaSearch.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    if (mRepository != null) mRepository.setSearchQuery(s.toString());
                    if (mTrackAdapter != null && mRepository != null) mTrackAdapter.setTracks(mRepository.getFilteredTracks());
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }

        // Market Category & Filter & Picker Controls
        if (mBtnTaMktIdx != null) mBtnTaMktIdx.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setTaMarketCategory(MarketAssetsData.CAT_IDX); }
        });
        if (mBtnTaMktGlobal != null) mBtnTaMktGlobal.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setTaMarketCategory(MarketAssetsData.CAT_GLOBAL); }
        });
        if (mBtnTaMktCrypto != null) mBtnTaMktCrypto.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setTaMarketCategory(MarketAssetsData.CAT_CRYPTO); }
        });
        if (mBtnTaMktForex != null) mBtnTaMktForex.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setTaMarketCategory(MarketAssetsData.CAT_FOREX); }
        });
        if (mBtnTaMktFilter != null) mBtnTaMktFilter.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTaAssetFilterDialog(); }
        });
        if (mBtnTaMktPriceEditTarget != null) mBtnTaMktPriceEditTarget.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                long now = android.os.SystemClock.uptimeMillis();
                if (now - mTaPriceLastTapMs > 800L) {
                    mTaPriceTapCount = 0;
                }
                mTaPriceLastTapMs = now;
                mTaPriceTapCount++;
                if (mTaPriceTapCount >= 3) {
                    mTaPriceTapCount = 0;
                    mTaPriceLastTapMs = 0L;
                    showTaEditPriceDialog();
                }
            }
        });
        if (mBtnTaMktAssetSelector != null) mBtnTaMktAssetSelector.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTaAssetPickerDialog(); }
        });
        if (mBtnTaMktCurrencySelector != null) mBtnTaMktCurrencySelector.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTaCurrencyPickerDialog(); }
        });
        if (mEditTaMktAmount != null) {
            mEditTaMktAmount.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    try {
                        double val = Double.parseDouble(s.toString().trim());
                        if (val > 0 && !Double.isNaN(val) && !Double.isInfinite(val)) {
                            mTaMarketAmount = val;
                            updateTaMarketDisplay();
                        }
                    } catch (Exception ignored) {}
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }
        if (mBtnTaMktShuf != null) mBtnTaMktShuf.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (mIsBound && mService != null) {
                    mService.toggleShuffle();
                    UiMicroAnim.togglePulse(v);
                    updatePlaybackControls();
                    updateTaMarketDisplay();
                }
            }
        });
        if (mBtnTaMktPrev != null) mBtnTaMktPrev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                UiMicroAnim.tapBounce(v);
                if (mIsBound && mService != null) mService.playPrevious();
            }
        });
        if (mBtnTaMktNext != null) mBtnTaMktNext.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                UiMicroAnim.tapBounce(v);
                if (mIsBound && mService != null) mService.playNext();
            }
        });

        // Market Viz Modes
        if (mBtnTaVizBass != null) mBtnTaVizBass.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setTaVizMode(MarketOscilloscopeView.MODE_BASS); }
        });
        if (mBtnTaVizMid != null) mBtnTaVizMid.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setTaVizMode(MarketOscilloscopeView.MODE_MID); }
        });
        if (mBtnTaVizFull != null) mBtnTaVizFull.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setTaVizMode(MarketOscilloscopeView.MODE_FULL); }
        });
        if (mBtnTaVizWave != null) mBtnTaVizWave.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setTaVizMode(MarketOscilloscopeView.MODE_WAVE); }
        });
        if (mBtnTaVizMax != null) mBtnTaVizMax.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setTaVizMode(MarketOscilloscopeView.MODE_MAX); }
        });
        if (mViewTaMarketOscilloscope != null) {
            mViewTaMarketOscilloscope.setAudioSnapshotSource(new MarketOscilloscopeView.AudioSnapshotSource() {
                @Override
                public boolean copyAudioSnapshot(float[] outWave128, float[] outBands64, float[] outMetrics4) {
                    return mService != null && mService.copyAudioSnapshot(outWave128, outBands64, outMetrics4);
                }
            });
            mViewTaMarketOscilloscope.setOnLiveMarketListener(new MarketOscilloscopeView.OnLiveMarketListener() {
                @Override
                public void onLiveMarketTick(final int dominantHz, final double livePrice, final double deltaPercent) {
                    if (isFinishing() || mActivityDestroyed) return;
                    if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                onLiveMarketTick(dominantHz, livePrice, deltaPercent);
                            }
                        });
                        return;
                    }
                    try {
                        if (!ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin)) return;
                        if (mService == null || !mService.isPlaying()) return;
                        if (mFlipperTaMain == null || mFlipperTaMain.getDisplayedChild() != 2) return;
                        double totalLive = livePrice * mTaMarketAmount;
                        String formatted = MarketAssetsData.formatCurrencyValue(totalLive, mTaTargetCurrency);
                        if (mTxtTaMktPrice != null) mTxtTaMktPrice.setText(formatted);
                        if (mTxtTaMktConvertedValue != null) mTxtTaMktConvertedValue.setText(formatted);
                        if (mTxtTaMktChange != null) {
                            double safeDelta = (Double.isNaN(deltaPercent) || Double.isInfinite(deltaPercent)) ? 0.0 : deltaPercent;
                            mTxtTaMktChange.setText((safeDelta >= 0 ? "↗ +" : "↘ ")
                                    + String.format(java.util.Locale.US, "%.2f%%", safeDelta));
                            mTxtTaMktChange.setTextColor(safeDelta >= 0 ? 0xFF15803D : 0xFFBE123C);
                        }
                        if (mTxtTaMktSubMeta != null && mTaSelectedAsset != null) {
                            String hzText = dominantHz > 0 ? (dominantHz + " Hz") : "Live Audio";
                            String trk = (mCurrentTrack != null) ? mCurrentTrack.getTitle() : "EdiSound";
                            mTxtTaMktSubMeta.setText("● " + hzText + " · " + trk + " · " + mTaSelectedAsset.getTicker());
                        }
                    } catch (Throwable t) {
                        App.recordCaughtCrash(MainActivity.this, "onLiveMarketTick", t);
                    }
                }
            });
        }
        setTaMarketCategory(MarketAssetsData.CAT_IDX);

        // Settings Menu Navigation (Image 8 -> Sub-views)
        View btnMenuSkins = findViewById(R.id.btn_ta_menu_skins);
        if (btnMenuSkins != null) btnMenuSkins.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                updateTaSettingsSkinCards();
                if (mFlipperTaSettings != null) mFlipperTaSettings.setDisplayedChild(1);
            }
        });
        View btnMenuLib = findViewById(R.id.btn_ta_menu_library);
        if (btnMenuLib != null) btnMenuLib.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (mTxtTaLibFolderPath != null && mRepository != null) {
                    String folder = mRepository.getSavedFolder();
                    mTxtTaLibFolderPath.setText(folder != null ? folder : "/mnt/sdcard/Music");
                }
                if (mTxtTaLibCount != null && mRepository != null) {
                    mTxtTaLibCount.setText(mRepository.getTrackCount() + " tracks indexed");
                }
                if (mFlipperTaSettings != null) mFlipperTaSettings.setDisplayedChild(2);
            }
        });
        View btnMenuBright = findViewById(R.id.btn_ta_menu_brightness);
        if (btnMenuBright != null) btnMenuBright.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                syncTaVolumeViews();
                if (mFlipperTaSettings != null) mFlipperTaSettings.setDisplayedChild(3);
            }
        });
        View btnMenuKbd = findViewById(R.id.btn_ta_menu_keyboard);
        if (btnMenuKbd != null) btnMenuKbd.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (mFlipperTaSettings != null) mFlipperTaSettings.setDisplayedChild(4); }
        });
        View btnMenuAbout = findViewById(R.id.btn_ta_menu_about);
        if (btnMenuAbout != null) btnMenuAbout.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (mFlipperTaSettings != null) mFlipperTaSettings.setDisplayedChild(5); }
        });
        View btnMenuSupport = findViewById(R.id.btn_ta_menu_support);
        if (btnMenuSupport != null) btnMenuSupport.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (mFlipperTaSettings != null) mFlipperTaSettings.setDisplayedChild(6); }
        });

        // Settings Sub-View Back Buttons
        View.OnClickListener taSettingsBack = new View.OnClickListener() {
            @Override public void onClick(View v) { if (mFlipperTaSettings != null) mFlipperTaSettings.setDisplayedChild(0); }
        };
        int[] backIds = new int[] { R.id.btn_ta_skins_back, R.id.btn_ta_lib_back, R.id.btn_ta_bright_back, R.id.btn_ta_kbd_back, R.id.btn_ta_about_back, R.id.btn_ta_support_back };
        for (int bid : backIds) {
            View bv = findViewById(bid);
            if (bv != null) bv.setOnClickListener(taSettingsBack);
        }

        // Settings -> Skins Selection Cards (Image 9)
        if (mBtnTaSkinTurntableCard != null) mBtnTaSkinTurntableCard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchSkinCleanly(ThemeUtils.SKIN_TURNTABLE_AIR, true); }
        });
        if (mBtnTaSkinDefaultCard != null) mBtnTaSkinDefaultCard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchSkinCleanly(ThemeUtils.SKIN_DEFAULT, true); }
        });
        if (mBtnTaSkinZuneCard != null) mBtnTaSkinZuneCard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { switchSkinCleanly(ThemeUtils.SKIN_ZUNE_3D, true); }
        });

        // Settings -> Library & Storage Actions
        View btnLibBrowse = findViewById(R.id.btn_ta_lib_browse);
        if (btnLibBrowse != null) btnLibBrowse.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { promptSelectFolder(); }
        });
        View btnLibRescan = findViewById(R.id.btn_ta_lib_rescan);
        if (btnLibRescan != null) btnLibRescan.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (mRepository == null) return;
                String saved = mRepository.getSavedFolder();
                if (saved == null || saved.trim().isEmpty() || !(new File(saved).exists())) {
                    promptSelectFolder();
                } else {
                    clearTaTracksForScan(saved);
                    mRepository.scanFolderAsync(saved);
                    updateTaScanBanner();
                }
            }
        });

        // Settings -> Volume SeekBar (replaces Display Brightness across all skins)
        SeekBar sbBright = (SeekBar) findViewById(R.id.seekbar_ta_brightness);
        if (sbBright != null) {
            sbBright.setMax(100);
            syncTaVolumeViews();
            sbBright.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    int pct = Math.max(0, Math.min(100, progress));
                    if (mTxtTaBrightVal != null) mTxtTaBrightVal.setText(pct + "%");
                    if (fromUser) {
                        setSystemMediaVolumePercent(pct);
                    }
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            });
        }

        // Settings -> Support QRIS & SociaBuzz
        View cardTaSupport = findViewById(R.id.card_ta_support);
        if (cardTaSupport != null) cardTaSupport.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { QrisLightboxHelper.show(MainActivity.this); }
        });
        View btnTaSociabuzz = findViewById(R.id.btn_ta_sociabuzz);
        if (btnTaSociabuzz != null) btnTaSociabuzz.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://sociabuzz.com/irfanae")));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "sociabuzz.com/irfanae", Toast.LENGTH_LONG).show();
                }
            }
        });

        // Full Player Overlay (Page 4)
        if (mBtnTaPlayerBack != null) mBtnTaPlayerBack.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTaPage(mTaPreviousPage); }
        });
        View.OnClickListener toggleLyricsListener = new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (mFlipperTaPlayerContent != null) {
                    int child = mFlipperTaPlayerContent.getDisplayedChild() == 0 ? 1 : 0;
                    mFlipperTaPlayerContent.setDisplayedChild(child);
                    if (mLayoutTaPlayerMeta != null) {
                        mLayoutTaPlayerMeta.setVisibility(child == 1 ? View.GONE : View.VISIBLE);
                    }
                    if (mBtnTaToggleLyrics != null) {
                        mBtnTaToggleLyrics.setText(child == 1 ? "◉" : "♪");
                    }
                }
            }
        };
        if (mBtnTaToggleLyrics != null) mBtnTaToggleLyrics.setOnClickListener(toggleLyricsListener);
        if (mViewTaFrostedTurntable != null) mViewTaFrostedTurntable.setOnClickListener(toggleLyricsListener);
        if (mLayoutTaLiveLyric != null) mLayoutTaLiveLyric.setOnClickListener(toggleLyricsListener);
        if (mBtnTaLyricsBack != null) mBtnTaLyricsBack.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (mFlipperTaPlayerContent != null) mFlipperTaPlayerContent.setDisplayedChild(0);
                if (mLayoutTaPlayerMeta != null) mLayoutTaPlayerMeta.setVisibility(View.VISIBLE);
                if (mBtnTaToggleLyrics != null) mBtnTaToggleLyrics.setText("♪");
            }
        });

        // Full Player Transport Controls (5 symmetric controls)
        if (mBtnTaPlayPause != null) mBtnTaPlayPause.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                UiMicroAnim.tapBounce(v);
                safeTogglePlayPause();
            }
        });
        if (mBtnTaPrev != null) mBtnTaPrev.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                UiMicroAnim.tapBounce(v);
                if (mIsBound && mService != null) mService.playPrevious();
            }
        });
        if (mBtnTaNext != null) mBtnTaNext.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                UiMicroAnim.tapBounce(v);
                if (mIsBound && mService != null) mService.playNext();
            }
        });
        if (mBtnTaShuffle != null) mBtnTaShuffle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (mIsBound && mService != null) {
                    mService.toggleShuffle();
                    UiMicroAnim.togglePulse(v);
                    updatePlaybackControls();
                    updateTaMarketDisplay();
                }
            }
        });
        if (mBtnTaMode != null) mBtnTaMode.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (mIsBound && mService != null) {
                    mService.cycleRepeatMode();
                    UiMicroAnim.togglePulse(v);
                    updatePlaybackControls();
                }
            }
        });
        if (mBtnTaFav != null) mBtnTaFav.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Track cur = (mService != null) ? mService.getCurrentTrack() : null;
                if (cur != null) toggleFavorite(cur);
            }
        });
        if (mBtnTaAddPlaylist != null) mBtnTaAddPlaylist.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Track cur = (mService != null) ? mService.getCurrentTrack() : mCurrentTrack;
                if (cur != null) showAddToPlaylistDialog(cur);
            }
        });
        // Seekbar
        if (mSeekbarTa != null) {
            mSeekbarTa.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser && mTxtTaTime != null) {
                        mTxtTaTime.setText(TimeUtils.formatDuration(progress));
                    }
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) { mUserIsSeeking = true; }
                @Override public void onStopTrackingTouch(SeekBar seekBar) {
                    mUserIsSeeking = false;
                    if (mIsBound && mService != null) mService.seekTo(seekBar.getProgress());
                }
            });
        }

        // Persistent MiniPlayerBar
        if (mLayoutTaMiniPlayer != null) mLayoutTaMiniPlayer.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTaPage(4); }
        });
        if (mBtnTaMiniFav != null) mBtnTaMiniFav.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Track cur = (mService != null) ? mService.getCurrentTrack() : null;
                if (cur != null) toggleFavorite(cur);
            }
        });
        if (mBtnTaMiniPlayPause != null) mBtnTaMiniPlayPause.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { safeTogglePlayPause(); }
        });
        if (mBtnTaMiniPlaylist != null) mBtnTaMiniPlaylist.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Track cur = (mService != null) ? mService.getCurrentTrack() : mCurrentTrack;
                if (cur != null) showAddToPlaylistDialog(cur);
            }
        });
    }

    private void showZuneToast(String msg) {
        if (mLayoutZuneToastHud == null || mTxtZuneToastMsg == null || msg == null) return;
        mHandler.removeCallbacks(mZuneHideToastRunnable);
        if (mZuneFontRubikBold != null) {
            mTxtZuneToastMsg.setTypeface(mZuneFontRubikBold, Typeface.NORMAL);
        } else if (mZuneFontRubik != null) {
            mTxtZuneToastMsg.setTypeface(mZuneFontRubik, Typeface.BOLD);
        }
        mTxtZuneToastMsg.setText(msg);
        mLayoutZuneToastHud.setVisibility(View.VISIBLE);
        mLayoutZuneToastHud.bringToFront();
        mHandler.postDelayed(mZuneHideToastRunnable, 1800L);
    }

    private void clearNonEditFocusInZune() {
        View curFocus = getCurrentFocus();
        if (curFocus != null && !(curFocus instanceof EditText)) {
            curFocus.clearFocus();
        }
    }

    private void showZunePage(int page) {
        if (mFlipperZuneMain == null) return;
        if (page == 8 && isZuneAlbumWallLocked()) {
            return;
        }
        mRotaryDecoder.reset();
        mTrackpadDetector.reset();
        clearNonEditFocusInZune();
        int prevPage = mFlipperZuneMain.getDisplayedChild();
        if (prevPage == 8 && page != 8 && mViewZuneWallCoverflow != null) {
            mViewZuneWallCoverflow.stopPhysics();
        }
        if (prevPage != page) {
            boolean forward = (page > prevPage);
            android.view.animation.TranslateAnimation inAnim = new android.view.animation.TranslateAnimation(
                    android.view.animation.Animation.RELATIVE_TO_SELF, forward ? 0.14f : -0.14f,
                    android.view.animation.Animation.RELATIVE_TO_SELF, 0f,
                    android.view.animation.Animation.RELATIVE_TO_SELF, 0f,
                    android.view.animation.Animation.RELATIVE_TO_SELF, 0f);
            inAnim.setDuration(130);
            inAnim.setInterpolator(new android.view.animation.DecelerateInterpolator());
            android.view.animation.AlphaAnimation outAnim = new android.view.animation.AlphaAnimation(1.0f, 0.0f);
            outAnim.setDuration(90);
            mFlipperZuneMain.setInAnimation(inAnim);
            mFlipperZuneMain.setOutAnimation(outAnim);
            mFlipperZuneMain.setDisplayedChild(page);
        }
        if (page == 3) {
            renderZunePlaylists();
        } else if (page == 6) {
            updateZuneSkinSelection(mActivePlayerSkin);
        } else if (page == 8) {
            populateZuneAlbumWall();
        } else if (page == 10) {
            refreshZuneStorageViews();
        } else if (page == 11) {
            refreshZuneBrightnessViews();
        }
        if (mScrollZuneHeader != null) {
            mScrollZuneHeader.setVisibility((page >= 4) ? View.GONE : View.VISIBLE);
        }
        int activeColor = 0xFFFFFFFF;
        int inactiveColor = getResources().getColor(R.color.zune_header_inactive);

        if (mTxtZuneTabCollection != null) mTxtZuneTabCollection.setTextColor(page == 0 ? activeColor : inactiveColor);
        if (mTxtZuneTabPhotos != null) mTxtZuneTabPhotos.setTextColor(page == 1 ? activeColor : inactiveColor);
        if (mTxtZuneTabSettings != null) mTxtZuneTabSettings.setTextColor(page == 2 ? activeColor : inactiveColor);
        if (mTxtZuneTabPlaylists != null) mTxtZuneTabPlaylists.setTextColor(page == 3 ? activeColor : inactiveColor);
        if (mTxtZuneTabPlayer != null) mTxtZuneTabPlayer.setTextColor(page == 4 ? activeColor : inactiveColor);

        if (mScrollZuneHeader != null && page < 4) {
            View targetTab = null;
            if (page == 0) targetTab = mTxtZuneTabCollection;
            else if (page == 1) targetTab = mTxtZuneTabPhotos;
            else if (page == 2) targetTab = mTxtZuneTabSettings;
            else if (page == 3) targetTab = mTxtZuneTabPlaylists;

            if (targetTab != null) {
                final int scrollX = Math.max(0, targetTab.getLeft() - dp(16));
                mScrollZuneHeader.post(new Runnable() {
                    @Override
                    public void run() {
                        if (mScrollZuneHeader != null) {
                            mScrollZuneHeader.smoothScrollTo(scrollX, 0);
                        }
                    }
                });
            }
        }
        updateZuneFocusHighlights();
    }

    private void updateZuneSkinSelection(String skin) {
        mZuneSelectedSkin = skin;
        boolean isDef = ThemeUtils.SKIN_DEFAULT.equals(skin);
        boolean isZune = ThemeUtils.SKIN_ZUNE_3D.equals(skin);
        boolean isTa = ThemeUtils.SKIN_TURNTABLE_AIR.equals(skin);
        mZuneSkinFocus = isDef ? 0 : (isZune ? 1 : 2);

        if (mTxtZuneSkinDefaultTri != null) mTxtZuneSkinDefaultTri.setVisibility(isDef ? View.VISIBLE : View.INVISIBLE);
        if (mTxtZuneSkinDefaultBadge != null) mTxtZuneSkinDefaultBadge.setVisibility(isDef ? View.VISIBLE : View.GONE);
        if (mBtnZuneSkinDefault != null) {
            mBtnZuneSkinDefault.setBackgroundResource(isDef ? R.drawable.bg_zune_active_skin_card : R.drawable.bg_zune_card_surface);
        }

        if (mTxtZuneSkinZuneTri != null) mTxtZuneSkinZuneTri.setVisibility(isZune ? View.VISIBLE : View.INVISIBLE);
        if (mTxtZuneSkinZuneBadge != null) mTxtZuneSkinZuneBadge.setVisibility(isZune ? View.VISIBLE : View.GONE);
        if (mBtnZuneSkinZune != null) {
            mBtnZuneSkinZune.setBackgroundResource(isZune ? R.drawable.bg_zune_active_skin_card : R.drawable.bg_zune_card_surface);
        }

        if (mTxtZuneSkinTurntableTri != null) mTxtZuneSkinTurntableTri.setVisibility(isTa ? View.VISIBLE : View.INVISIBLE);
        if (mTxtZuneSkinTurntableBadge != null) mTxtZuneSkinTurntableBadge.setVisibility(isTa ? View.VISIBLE : View.GONE);
        if (mBtnZuneSkinTurntable != null) {
            mBtnZuneSkinTurntable.setBackgroundResource(isTa ? R.drawable.bg_zune_active_skin_card : R.drawable.bg_zune_card_surface);
        }
    }

    private void applyZune3DCoverFlowTransforms() {
        try {
            if (mImgZuneCfPrev != null) {
                mImgZuneCfPrev.setRotationY(28f);
                mImgZuneCfPrev.setScaleX(0.82f);
                mImgZuneCfPrev.setScaleY(0.82f);
                mImgZuneCfPrev.setAlpha(0.65f);
            }
            if (mImgZuneCfCurrent != null) {
                mImgZuneCfCurrent.setRotationY(0f);
                mImgZuneCfCurrent.setScaleX(1.0f);
                mImgZuneCfCurrent.setScaleY(1.0f);
                mImgZuneCfCurrent.setAlpha(1.0f);
            }
            if (mImgZuneCfNext != null) {
                mImgZuneCfNext.setRotationY(-28f);
                mImgZuneCfNext.setScaleX(0.82f);
                mImgZuneCfNext.setScaleY(0.82f);
                mImgZuneCfNext.setAlpha(0.65f);
            }
        } catch (Throwable ignored) {}
    }

    private void initZune3DSkin() {
        if (mContainerZune3D == null) return;
        mFlipperZuneMain = (ViewFlipper) findViewById(R.id.flipper_zune_main);
        mScrollZuneHeader = (HorizontalScrollView) findViewById(R.id.scroll_zune_header);
        mTxtZuneTabCollection = (TextView) findViewById(R.id.txt_zune_tab_collection);
        mTxtZuneTabPhotos = (TextView) findViewById(R.id.txt_zune_tab_photos);
        mTxtZuneTabSettings = (TextView) findViewById(R.id.txt_zune_tab_settings);
        mTxtZuneTabPlaylists = (TextView) findViewById(R.id.txt_zune_tab_playlists);
        mTxtZuneTabPlayer = (TextView) findViewById(R.id.txt_zune_tab_player);
        mTxtZuneTabSkins = (TextView) findViewById(R.id.txt_zune_tab_skins);

        mLayoutZuneToastHud = findViewById(R.id.layout_zune_toast_hud);
        mTxtZuneToastMsg = (TextView) findViewById(R.id.txt_zune_toast_msg);

        mLayoutZuneScanBanner = findViewById(R.id.layout_zune_scan_banner);
        mTxtZuneScanStatus = (TextView) findViewById(R.id.txt_zune_scan_status);
        mTxtZuneScanPct = (TextView) findViewById(R.id.txt_zune_scan_pct);
        mProgressZuneScan = (ProgressBar) findViewById(R.id.progress_zune_scan);

        mViewZuneKenBurns = (ZuneKenBurnsView) findViewById(R.id.view_zune_kenburns);
        mViewZuneCoverflow3D = (ZuneCoverFlowView) findViewById(R.id.view_zune_coverflow_3d);
        mViewZuneLyricWave = (ZuneLyricWaveView) findViewById(R.id.view_zune_lyric_wave);

        mLayoutZuneVirtualWheelDock = findViewById(R.id.layout_zune_virtual_wheel_dock);
        mViewZuneVirtualWheel = (com.edisound.player.skins.zune.ZuneVirtualRotaryWheelView)
                findViewById(R.id.view_zune_virtual_wheel);
        mBtnZuneRotaryBack = findViewById(R.id.btn_zune_rotary_back);
        if (mViewZuneVirtualWheel != null) {
            mViewZuneVirtualWheel.setListener(
                    new com.edisound.player.skins.zune.ZuneVirtualRotaryWheelView.Listener() {
                        @Override
                        public void onRotaryTick(int direction) {
                            handleZuneRotaryStep(direction);
                        }

                        @Override
                        public void onOkClicked() {
                            handleZuneSelect();
                        }
                    });
        }
        if (mBtnZuneRotaryBack != null) {
            mBtnZuneRotaryBack.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    handleZuneBack();
                }
            });
        }
        if (mLayoutZuneVirtualWheelDock != null) {
            mLayoutZuneVirtualWheelDock.setVisibility(mIsFullTouchPortrait ? View.VISIBLE : View.GONE);
        }

        mImgZuneCfPrev = (RoundedArtworkView) findViewById(R.id.img_zune_cf_prev);
        mImgZuneCfCurrent = (RoundedArtworkView) findViewById(R.id.img_zune_cf_current);
        mImgZuneCfNext = (RoundedArtworkView) findViewById(R.id.img_zune_cf_next);
        mTxtZuneSubSongs = (TextView) findViewById(R.id.txt_zune_sub_songs);
        mTxtZuneSubArtists = (TextView) findViewById(R.id.txt_zune_sub_artists);
        mTxtZuneSubAlbums = (TextView) findViewById(R.id.txt_zune_sub_albums);
        mListZuneTracks = (ListView) findViewById(R.id.list_zune_tracks);

        // Music Panel Items
        mBtnZuneMenuWall = findViewById(R.id.btn_zune_menu_wall);
        mBtnZuneMenuPlayAlbum = findViewById(R.id.btn_zune_menu_play_album);
        mBtnZuneMenuShuffle = findViewById(R.id.btn_zune_menu_shuffle);
        mBtnZuneMenuNowPlaying = findViewById(R.id.btn_zune_menu_now_playing);
        mZuneMusicRows[0] = mBtnZuneMenuWall;
        mZuneMusicRows[1] = mBtnZuneMenuPlayAlbum;
        mZuneMusicRows[2] = mBtnZuneMenuShuffle;
        mZuneMusicRows[3] = mBtnZuneMenuNowPlaying;
        mZuneMusicTris[0] = (TextView) findViewById(R.id.txt_zune_music_tri_0);
        mZuneMusicTris[1] = (TextView) findViewById(R.id.txt_zune_music_tri_1);
        mZuneMusicTris[2] = (TextView) findViewById(R.id.txt_zune_music_tri_2);
        mZuneMusicTris[3] = (TextView) findViewById(R.id.txt_zune_music_tri_3);
        mZuneMusicLbls[0] = (TextView) findViewById(R.id.txt_zune_music_lbl_0);
        mZuneMusicLbls[1] = (TextView) findViewById(R.id.txt_zune_music_lbl_1);
        mZuneMusicLbls[2] = (TextView) findViewById(R.id.txt_zune_music_lbl_2);
        mZuneMusicLbls[3] = (TextView) findViewById(R.id.txt_zune_music_lbl_3);

        mTxtZuneMenuWallChip = (TextView) findViewById(R.id.txt_zune_menu_wall_chip);
        mTxtZuneMenuAlbumChip = (TextView) findViewById(R.id.txt_zune_menu_album_chip);
        mTxtZuneMenuNpChip = (TextView) findViewById(R.id.txt_zune_menu_np_chip);
        mCardZuneMusicQuickplay = findViewById(R.id.card_zune_music_quickplay);
        mTxtZuneQuickplayTitle = (TextView) findViewById(R.id.txt_zune_quickplay_title);
        mTxtZuneQuickplayArtist = (TextView) findViewById(R.id.txt_zune_quickplay_artist);

        // Photos Panel Items
        mBtnZuneMenuGallery = findViewById(R.id.btn_zune_menu_gallery);
        mBtnZuneMenuAddPhoto = findViewById(R.id.btn_zune_menu_add_photo);
        mBtnZuneMenuWallpaperMode = findViewById(R.id.btn_zune_menu_wallpaper_mode);
        mZunePhotosRows[0] = mBtnZuneMenuGallery;
        mZunePhotosRows[1] = mBtnZuneMenuAddPhoto;
        mZunePhotosRows[2] = mBtnZuneMenuWallpaperMode;
        mZunePhotosTris[0] = (TextView) findViewById(R.id.txt_zune_photos_tri_0);
        mZunePhotosTris[1] = (TextView) findViewById(R.id.txt_zune_photos_tri_1);
        mZunePhotosTris[2] = (TextView) findViewById(R.id.txt_zune_photos_tri_2);
        mZunePhotosLbls[0] = (TextView) findViewById(R.id.txt_zune_photos_lbl_0);
        mZunePhotosLbls[1] = (TextView) findViewById(R.id.txt_zune_photos_lbl_1);
        mZunePhotosLbls[2] = (TextView) findViewById(R.id.txt_zune_photos_lbl_2);

        mTxtZuneGalleryCount = (TextView) findViewById(R.id.txt_zune_gallery_count);
        mTxtZuneWallpaperModeChip = (TextView) findViewById(R.id.txt_zune_wallpaper_mode_chip);
        mCardZunePhotoPreview = findViewById(R.id.card_zune_photo_preview);
        mImgZunePhotoPreview = (ImageView) findViewById(R.id.img_zune_photo_preview);
        mLayoutZunePhotoEmpty = findViewById(R.id.layout_zune_photo_empty);
        mTxtZunePhotoName = (TextView) findViewById(R.id.txt_zune_photo_name);
        mTxtZunePhotoModeSub = (TextView) findViewById(R.id.txt_zune_photo_mode_sub);
        if (mZunePhotoStore == null) {
            mZunePhotoStore = new com.edisound.player.skins.zune.ZunePhotoStore(this);
        }

        // Settings Panel Items
        mBtnZuneGotoSkins = findViewById(R.id.btn_zune_goto_skins);
        mBtnZuneSetLibrary = findViewById(R.id.btn_zune_set_library);
        mBtnZuneSetBrightness = findViewById(R.id.btn_zune_set_brightness);
        mBtnZuneSetKeyboard = findViewById(R.id.btn_zune_set_keyboard);
        mBtnZuneSetAbout = findViewById(R.id.btn_zune_set_about);
        mCardZuneSupport = findViewById(R.id.card_zune_support);

        mZuneSettingsRows[0] = mBtnZuneGotoSkins;
        mZuneSettingsRows[1] = null;
        mZuneSettingsRows[2] = mBtnZuneSetLibrary;
        mZuneSettingsRows[3] = mBtnZuneSetBrightness;
        mZuneSettingsRows[4] = mBtnZuneSetKeyboard;
        mZuneSettingsRows[5] = mBtnZuneSetAbout;
        mScrollZuneSettings = (ScrollView) findViewById(R.id.zune_section_settings);
        mScrollZunePlaylists = (ScrollView) findViewById(R.id.scroll_zune_playlists);
        mZuneSettingsRows[6] = mCardZuneSupport;
        int[] setTriIds = { R.id.txt_zune_set_tri_0, 0, R.id.txt_zune_set_tri_2,
                R.id.txt_zune_set_tri_3, R.id.txt_zune_set_tri_4, R.id.txt_zune_set_tri_5, R.id.txt_zune_set_tri_6 };
        int[] setLblIds = { R.id.txt_zune_set_lbl_0, 0, R.id.txt_zune_set_lbl_2,
                R.id.txt_zune_set_lbl_3, R.id.txt_zune_set_lbl_4, R.id.txt_zune_set_lbl_5, R.id.txt_zune_set_lbl_6 };
        for (int i = 0; i < 7; i++) {
            mZuneSettingsTris[i] = setTriIds[i] != 0 ? (TextView) findViewById(setTriIds[i]) : null;
            mZuneSettingsLbls[i] = setLblIds[i] != 0 ? (TextView) findViewById(setLblIds[i]) : null;
        }

        mTxtZuneSetSkinChip = (TextView) findViewById(R.id.txt_zune_set_skin_chip);
        mTxtZuneSetLibraryChip = (TextView) findViewById(R.id.txt_zune_set_library_chip);
        mTxtZuneSetBrightnessChip = (TextView) findViewById(R.id.txt_zune_set_brightness_chip);
        TextView txtZuneAboutChip = (TextView) findViewById(R.id.txt_zune_set_about_chip);
        if (txtZuneAboutChip != null) {
            txtZuneAboutChip.setText("V" + com.edisound.player.BuildConfig.VERSION_NAME);
        }
        TextView txtZuneAboutVer = (TextView) findViewById(R.id.txt_zune_about_version);
        if (txtZuneAboutVer != null) {
            txtZuneAboutVer.setText("EDISOUND CORE V" + com.edisound.player.BuildConfig.VERSION_NAME);
        }

        // Playlists Panel Items
        mCardZunePlLiked = findViewById(R.id.card_zune_pl_liked);
        mTxtZunePlLikedTitle = (TextView) findViewById(R.id.txt_zune_pl_liked_title);
        mTxtZunePlLikedCount = (TextView) findViewById(R.id.txt_zune_pl_liked_count);
        mCardZunePlCreate = findViewById(R.id.card_zune_pl_create);
        mLayoutZuneCustomPlaylists = (LinearLayout) findViewById(R.id.layout_zune_custom_playlists);
        mBoxZunePlPreviewArt = (FrameLayout) findViewById(R.id.box_zune_pl_preview_art);
        mTxtZunePlPreviewGlyph = (TextView) findViewById(R.id.txt_zune_pl_preview_glyph);
        mTxtZunePlPreviewTitle = (TextView) findViewById(R.id.txt_zune_pl_preview_title);
        mTxtZunePlPreviewSub = (TextView) findViewById(R.id.txt_zune_pl_preview_sub);
        mCardZunePlOpus = findViewById(R.id.card_zune_pl_opus);
        mTxtZunePlOpusCount = (TextView) findViewById(R.id.txt_zune_pl_opus_count);
        mCardZunePlFlac = findViewById(R.id.card_zune_pl_flac);
        mTxtZunePlFlacCount = (TextView) findViewById(R.id.txt_zune_pl_flac_count);

        // Now Playing Views
        mImgZuneMainArt = (RoundedArtworkView) findViewById(R.id.img_zune_main_art);
        mTxtZuneMainSpec = (TextView) findViewById(R.id.txt_zune_main_spec);
        mTxtZuneMainTitle = (TextView) findViewById(R.id.txt_zune_main_title);
        mTxtZuneMainArtist = (TextView) findViewById(R.id.txt_zune_main_artist);
        mTxtZuneMainAlbum = (TextView) findViewById(R.id.txt_zune_main_album);
        mLayoutZuneNpMetaBlock = findViewById(R.id.layout_zune_np_meta_block);
        mLayoutZuneNpLyricsPanel = findViewById(R.id.layout_zune_np_lyrics_panel);
        mListZuneNpInlineLyrics = (ListView) findViewById(R.id.list_zune_np_inline_lyrics);
        mTxtZuneNpLyricsEmpty = (TextView) findViewById(R.id.txt_zune_np_lyrics_empty);
        mSeekbarZuneMain = (SeekBar) findViewById(R.id.seekbar_zune_main);
        mTxtZuneMainTime = (TextView) findViewById(R.id.txt_zune_main_time);
        mTxtZuneMainTimeRem = (TextView) findViewById(R.id.txt_zune_main_time_rem);
        mBtnZuneMainShuf = (TextView) findViewById(R.id.btn_zune_main_shuf);
        mBtnZuneMainPrev = (ImageButton) findViewById(R.id.btn_zune_main_prev);
        mBtnZuneMainPlayPause = (FrameLayout) findViewById(R.id.btn_zune_main_play_pause);
        mImgZuneMainPlayIcon = (ImageView) findViewById(R.id.img_zune_main_play_icon);
        mBtnZuneMainNext = (ImageButton) findViewById(R.id.btn_zune_main_next);
        mBtnZuneMainRep = (TextView) findViewById(R.id.btn_zune_main_rep);
        mBtnZuneMainFav = (TextView) findViewById(R.id.btn_zune_main_fav);
        mBtnZuneMainPlaylist = (TextView) findViewById(R.id.btn_zune_main_playlist);
        mBtnZuneMainLyrics = (TextView) findViewById(R.id.btn_zune_main_lyrics);
        mTxtZuneNpLyricCur = (TextView) findViewById(R.id.txt_zune_np_lyric_cur);
        mTxtZuneNpLyricNext = (TextView) findViewById(R.id.txt_zune_np_lyric_next);
        mViewZuneWallCoverflow = (ZuneCoverFlowView) findViewById(R.id.view_zune_wall_coverflow);
        mTxtZuneWallAlbum = (TextView) findViewById(R.id.txt_zune_wall_album);
        mTxtZuneWallArtist = (TextView) findViewById(R.id.txt_zune_wall_artist);
        mTxtZuneWallCounter = (TextView) findViewById(R.id.txt_zune_wall_counter);
        mBtnZuneWallBack = (TextView) findViewById(R.id.btn_zune_wall_back);

        // Support Project Views
        mCardZuneSupportQris = findViewById(R.id.card_zune_support_qris);
        mImgZuneQrisThumb = (ImageView) findViewById(R.id.img_zune_qris_thumb);
        mBtnZuneSupportBack = (TextView) findViewById(R.id.btn_zune_support_back);
        mBtnZuneSociabuzz = (TextView) findViewById(R.id.btn_zune_sociabuzz);

        // Skins Sub-View
        mBtnZuneSkinsBack = (TextView) findViewById(R.id.btn_zune_skins_back);
        mBtnZuneSkinDefault = findViewById(R.id.btn_zune_skin_default);
        mBtnZuneSkinZune = findViewById(R.id.btn_zune_skin_zune);
        mBtnZuneSkinTurntable = findViewById(R.id.btn_zune_skin_turntable);
        mTxtZuneSkinDefaultTri = (TextView) findViewById(R.id.txt_zune_skin_default_tri);
        mTxtZuneSkinDefaultBadge = (TextView) findViewById(R.id.txt_zune_skin_default_badge);
        mTxtZuneSkinZuneTri = (TextView) findViewById(R.id.txt_zune_skin_zune_tri);
        mTxtZuneSkinZuneBadge = (TextView) findViewById(R.id.txt_zune_skin_zune_badge);
        mTxtZuneSkinTurntableTri = (TextView) findViewById(R.id.txt_zune_skin_turntable_tri);
        mTxtZuneSkinTurntableBadge = (TextView) findViewById(R.id.txt_zune_skin_turntable_badge);
        mBtnZuneSkinsOk = (TextView) findViewById(R.id.btn_zune_skins_ok);

        // Page 7 Lyrics Fallback
        mBtnZuneLyricsBack = (TextView) findViewById(R.id.btn_zune_lyrics_back);
        mListZuneLyrics = (ListView) findViewById(R.id.list_zune_lyrics);

        // Page 10: Library & Storage Overlay
        mTxtZuneStoragePath = (TextView) findViewById(R.id.txt_zune_storage_path);
        mTxtZuneStorageCount = (TextView) findViewById(R.id.txt_zune_storage_count);
        mBtnZuneStorageBrowse = findViewById(R.id.btn_zune_storage_browse);
        mBtnZuneStorageRescan = findViewById(R.id.btn_zune_storage_rescan);
        mTxtZuneStorageTri0 = (TextView) findViewById(R.id.txt_zune_storage_tri_0);
        mTxtZuneStorageTri1 = (TextView) findViewById(R.id.txt_zune_storage_tri_1);
        mBtnZuneStorageDone = (TextView) findViewById(R.id.btn_zune_storage_done);

        // Page 11: Display Brightness Overlay
        mTxtZuneBrightSub = (TextView) findViewById(R.id.txt_zune_bright_sub);
        mTxtZuneBrightBig = (TextView) findViewById(R.id.txt_zune_bright_big);
        mSeekZuneBrightness = (SeekBar) findViewById(R.id.seek_zune_brightness);
        mBtnZuneBrightDone = (TextView) findViewById(R.id.btn_zune_bright_done);

        // Page 12 & 13: Physical Keyboard & About Zune 3D Overlays
        mBtnZuneKeyboardOk = (TextView) findViewById(R.id.btn_zune_keyboard_ok);
        mBtnZuneAboutOk = (TextView) findViewById(R.id.btn_zune_about_ok);

        // Page 14: Playlist Detail Overlay
        mBoxZunePlDetailArt = (FrameLayout) findViewById(R.id.box_zune_pl_detail_art);
        mTxtZunePlDetailGlyph = (TextView) findViewById(R.id.txt_zune_pl_detail_glyph);
        mTxtZunePlDetailTitle = (TextView) findViewById(R.id.txt_zune_pl_detail_title);
        mTxtZunePlDetailSub = (TextView) findViewById(R.id.txt_zune_pl_detail_sub);
        mBtnZunePlPlayAll = (TextView) findViewById(R.id.btn_zune_pl_play_all);
        mBtnZunePlShuffle = (TextView) findViewById(R.id.btn_zune_pl_shuffle);
        mBtnZunePlAddSongs = (TextView) findViewById(R.id.btn_zune_pl_add_songs);
        mBtnZunePlDelete = (TextView) findViewById(R.id.btn_zune_pl_delete);
        mListZunePlDetailTracks = (ListView) findViewById(R.id.list_zune_pl_detail_tracks);
        mBtnZunePlDetailBack = (TextView) findViewById(R.id.btn_zune_pl_detail_back);

        // Load genuine static Fredoka & Rubik Fonts cleanly across entire Zune 3D hierarchy
        try {
            mZuneFontFredoka = Typeface.createFromAsset(getAssets(), "fonts/Fredoka-Bold.ttf");
        } catch (Throwable ignored) {}
        try {
            mZuneFontRubik = Typeface.createFromAsset(getAssets(), "fonts/Rubik-Regular.ttf");
        } catch (Throwable ignored) {}
        try {
            mZuneFontRubikBold = Typeface.createFromAsset(getAssets(), "fonts/Rubik-Bold.ttf");
        } catch (Throwable ignored) {
            try {
                mZuneFontRubikBold = Typeface.createFromAsset(getAssets(), "fonts/Rubik-SemiBold.ttf");
            } catch (Throwable ignored2) {}
        }
        Typeface zuneBodyBold = (mZuneFontRubikBold != null) ? mZuneFontRubikBold : mZuneFontRubik;

        if (mViewZuneLyricWave != null && zuneBodyBold != null) {
            mViewZuneLyricWave.setTypeface(zuneBodyBold);
        }

        if (mImgZuneMainArt != null) mImgZuneMainArt.setCornerRadiusDp(8f);
        if (mImgZuneCfCurrent != null) mImgZuneCfCurrent.setCornerRadiusDp(8f);
        if (mImgZunePhotoPreview != null && mImgZunePhotoPreview instanceof RoundedArtworkView) {
            ((RoundedArtworkView) mImgZunePhotoPreview).setCornerRadiusDp(8f);
        }
        if (mTxtZuneMainTitle != null) mTxtZuneMainTitle.setSelected(true);

        // Inline Synced Lyrics Adapter (Now Playing Page 4)
        mZuneInlineLyricsAdapter = new ZuneInlineLyricsAdapter();
        if (mListZuneNpInlineLyrics != null) {
            mListZuneNpInlineLyrics.setAdapter(mZuneInlineLyricsAdapter);
            mListZuneNpInlineLyrics.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                    LyricLine line = mZuneInlineLyricsAdapter.getLine(position);
                    if (line != null && mIsBound && mService != null) {
                        mService.seekTo((int) line.getTimestampMs());
                        mZuneLastInlineLyricIdx = -1;
                        updateZuneInlineLyrics();
                    }
                }
            });
        }

        // Playlist Detail Adapter (Page 14)
        mZunePlDetailAdapter = new ZunePlaylistTracksAdapter();
        if (mListZunePlDetailTracks != null) {
            mListZunePlDetailTracks.setAdapter(mZunePlDetailAdapter);
            mListZunePlDetailTracks.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                    List<Track> list = mZunePlDetailAdapter.getTracks();
                    if (list != null && position >= 0 && position < list.size() && mIsBound && mService != null) {
                        mService.setPlaylist(list, position);
                        mZuneReturnPage = 14;
                        showZunePage(4);
                    }
                }
            });
        }

        if (mListZuneLyrics != null && mLyricsAdapter != null) {
            mListZuneLyrics.setAdapter(mLyricsAdapter);
        }

        // Top Panorama Header Clicks
        if (mTxtZuneTabCollection != null) {
            mTxtZuneTabCollection.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showZunePage(0); }
            });
        }
        if (mTxtZuneTabPhotos != null) {
            mTxtZuneTabPhotos.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showZunePage(1); }
            });
        }
        if (mTxtZuneTabSettings != null) {
            mTxtZuneTabSettings.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showZunePage(2); }
            });
        }
        if (mTxtZuneTabPlaylists != null) {
            mTxtZuneTabPlaylists.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showZunePage(3); }
            });
        }
        if (mTxtZuneTabPlayer != null) {
            mTxtZuneTabPlayer.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { mZuneReturnPage = 0; showZunePage(4); }
            });
        }

        // Page 0: Music Menu Row Clicks
        if (mBtnZuneMenuWall != null) {
            mBtnZuneMenuWall.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    mZuneMusicFocus = 0;
                    updateZuneFocusHighlights();
                    if (isZuneAlbumWallLocked()) return;
                    showZunePage(8);
                }
            });
        }
        if (mBtnZuneMenuPlayAlbum != null) {
            mBtnZuneMenuPlayAlbum.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    mZuneMusicFocus = 1;
                    updateZuneFocusHighlights();
                    if (isZuneLibraryScanning()) return;
                    playZuneCurrentAlbumOrAll();
                }
            });
        }
        if (mBtnZuneMenuShuffle != null) {
            mBtnZuneMenuShuffle.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    mZuneMusicFocus = 2;
                    updateZuneFocusHighlights();
                    if (isZuneLibraryScanning()) return;
                    shuffleZuneLibrary();
                }
            });
        }
        if (mBtnZuneMenuNowPlaying != null) {
            mBtnZuneMenuNowPlaying.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    mZuneMusicFocus = 3;
                    updateZuneFocusHighlights();
                    mZuneReturnPage = 0;
                    showZunePage(4);
                }
            });
        }
        if (mCardZuneMusicQuickplay != null) {
            mCardZuneMusicQuickplay.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (isZuneLibraryScanning()) return;
                    playZuneCurrentAlbumOrAll();
                }
            });
        }

        // Page 8: 3D Album Wall Listeners
        if (mViewZuneWallCoverflow != null) {
            mViewZuneWallCoverflow.setOnCoverFlowListener(new ZuneCoverFlowView.OnCoverFlowListener() {
                @Override
                public void onCoverFocused(int index) {
                    updateZuneWallMeta(index);
                }
                @Override
                public void onCoverActivated(int index) {
                    playZuneAlbumAtIndex(index);
                }
            });
        }
        if (mTxtZuneWallCounter != null) {
            mTxtZuneWallCounter.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showZunePage(0); }
            });
        }

        // Page 1: Photos Panel Clicks
        if (mBtnZuneMenuGallery != null) {
            mBtnZuneMenuGallery.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    mZunePhotosFocus = 0;
                    updateZuneFocusHighlights();
                    showZunePhotoGalleryDialog();
                }
            });
        }
        if (mBtnZuneMenuAddPhoto != null) {
            mBtnZuneMenuAddPhoto.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    mZunePhotosFocus = 1;
                    updateZuneFocusHighlights();
                    launchZunePhotoPicker();
                }
            });
        }
        if (mBtnZuneMenuWallpaperMode != null) {
            mBtnZuneMenuWallpaperMode.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    mZunePhotosFocus = 2;
                    updateZuneFocusHighlights();
                    toggleZuneWallpaperMode();
                }
            });
        }
        if (mCardZunePhotoPreview != null) {
            mCardZunePhotoPreview.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (mZunePhotoStore != null && mZunePhotoStore.getPhotoCount() > 0) {
                        showZunePhotoGalleryDialog();
                    } else {
                        launchZunePhotoPicker();
                    }
                }
            });
        }
        refreshZunePhotoWallpaper(true);
        restartZuneWallpaperShuffleIfNeeded();

        // Page 2: Settings 7 Rows
        for (int i = 0; i < 7; i++) {
            final int idx = i;
            if (mZuneSettingsRows[i] != null) {
                mZuneSettingsRows[i].setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        mZuneSettingsFocus = idx;
                        updateZuneFocusHighlights();
                        openZuneSettingsItem(idx);
                    }
                });
            }
        }

        // Page 3: Playlists Panel
        if (mCardZunePlLiked != null) {
            mCardZunePlLiked.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    mZunePlaylistsFocus = 0;
                    renderZunePlaylists();
                    openZunePlaylistDetail("liked-music");
                }
            });
        }
        if (mCardZunePlCreate != null) {
            mCardZunePlCreate.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    mZunePlaylistsFocus = 1;
                    renderZunePlaylists();
                    showCreatePlaylistDialog(null);
                }
            });
        }
        renderZunePlaylists();

        // Page 4: Now Playing Controls
        View npTopBack = findViewById(R.id.txt_zune_np_top_back);
        if (npTopBack != null) {
            npTopBack.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showZunePage(mZuneReturnPage); }
            });
        }
        if (mBtnZuneMainPlayPause != null) {
            mBtnZuneMainPlayPause.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (mIsBound && mService != null) mService.togglePlayPause();
                }
            });
        }
        View.OnTouchListener zuneNpAlbumSwipeListener = new View.OnTouchListener() {
            private float downX = 0f;
            private float downY = 0f;
            private boolean handled = false;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX();
                        downY = event.getRawY();
                        handled = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (!handled) {
                            float dx = event.getRawX() - downX;
                            float dy = event.getRawY() - downY;
                            if (Math.abs(dy) >= dp(36) && Math.abs(dy) > Math.abs(dx) * 1.25f) {
                                handled = true;
                                stepZuneAlbumTrack(dy < 0 ? 1 : -1);
                            }
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        return handled;
                }
                return false;
            }
        };
        if (mImgZuneMainArt != null) {
            mImgZuneMainArt.setOnTouchListener(zuneNpAlbumSwipeListener);
        }
        if (mLayoutZuneNpMetaBlock != null) {
            mLayoutZuneNpMetaBlock.setOnTouchListener(zuneNpAlbumSwipeListener);
        }
        if (mBtnZuneMainPrev != null) {
            mBtnZuneMainPrev.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    playZunePreviousTrack();
                }
            });
        }
        if (mBtnZuneMainNext != null) {
            mBtnZuneMainNext.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    playZuneNextTrack(false);
                }
            });
        }
        if (mBtnZuneMainFav != null) {
            mBtnZuneMainFav.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Track cur = (mService != null) ? mService.getCurrentTrack() : mCurrentTrack;
                    if (cur != null) {
                        toggleFavorite(cur);
                        boolean fav = mPlaybackStats != null && mPlaybackStats.isFavorite(cur.getPath());
                        showZuneToast(fav ? "Added to Liked Music" : "Removed from Liked Music");
                        renderZunePlaylists();
                    }
                }
            });
        }
        if (mBtnZuneMainPlaylist != null) {
            mBtnZuneMainPlaylist.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Track cur = (mService != null) ? mService.getCurrentTrack() : mCurrentTrack;
                    if (cur != null) showAddToPlaylistDialog(cur);
                }
            });
        }
        if (mBtnZuneMainLyrics != null) {
            mBtnZuneMainLyrics.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    mZuneLyricsInlineActive = !mZuneLyricsInlineActive;
                    mZuneLastInlineLyricIdx = -1;
                    updateZuneInlineLyrics();
                    showZuneToast(mZuneLyricsInlineActive ? "Lyrics On" : "Lyrics Off");
                }
            });
        }
        if (mSeekbarZuneMain != null) {
            mSeekbarZuneMain.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser && mTxtZuneMainTime != null && mCurrentTrack != null) {
                        mTxtZuneMainTime.setText(TimeUtils.formatDuration(progress));
                        if (mTxtZuneMainTimeRem != null && mCurrentTrack.getDuration() >= progress) {
                            mTxtZuneMainTimeRem.setText("-" + TimeUtils.formatDuration(mCurrentTrack.getDuration() - progress));
                        }
                    }
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) { mUserIsSeeking = true; }
                @Override public void onStopTrackingTouch(SeekBar seekBar) {
                    mUserIsSeeking = false;
                    if (mIsBound && mService != null) mService.seekTo(seekBar.getProgress());
                }
            });
        }

        // Page 5: Support Project Overlay
        if (mBtnZuneSupportBack != null) {
            mBtnZuneSupportBack.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showZunePage(2); }
            });
        }
        if (mCardZuneSupportQris != null) {
            mCardZuneSupportQris.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { QrisLightboxHelper.show(MainActivity.this); }
            });
        }
        if (mImgZuneQrisThumb != null) {
            mImgZuneQrisThumb.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { QrisLightboxHelper.show(MainActivity.this); }
            });
        }
        if (mBtnZuneSociabuzz != null) {
            mBtnZuneSociabuzz.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://sociabuzz.com/irfanae")));
                    } catch (Exception e) {
                        showZuneToast("sociabuzz.com/irfanae");
                    }
                }
            });
        }

        // Page 6: Skins Overlay
        updateZuneSkinSelection(ThemeUtils.getPlayerSkin(this));
        if (mBtnZuneSkinDefault != null) {
            mBtnZuneSkinDefault.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { switchSkinCleanly(ThemeUtils.SKIN_DEFAULT, true); }
            });
        }
        if (mBtnZuneSkinZune != null) {
            mBtnZuneSkinZune.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { updateZuneSkinSelection(ThemeUtils.SKIN_ZUNE_3D); }
            });
        }
        if (mBtnZuneSkinTurntable != null) {
            mBtnZuneSkinTurntable.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { switchSkinCleanly(ThemeUtils.SKIN_TURNTABLE_AIR, true); }
            });
        }
        if (mBtnZuneSkinsOk != null) {
            mBtnZuneSkinsOk.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showZunePage(2); }
            });
        }

        // Page 10: Library & Storage Overlay
        if (mBtnZuneStorageBrowse != null) {
            mBtnZuneStorageBrowse.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    mZuneStorageFocus = 0;
                    updateZuneFocusHighlights();
                    promptSelectFolder();
                }
            });
        }
        if (mBtnZuneStorageRescan != null) {
            mBtnZuneStorageRescan.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    mZuneStorageFocus = 1;
                    updateZuneFocusHighlights();
                    invalidateZuneAlbumWallForScan();
                    mZuneWasScanning = true;
                    if (mRepository != null) mRepository.rescanFolderAsync();
                    refreshZuneStorageViews();
                    updateZuneScanBanner();
                    showZuneToast("Rescanning music library...");
                }
            });
        }
        if (mBtnZuneStorageDone != null) {
            mBtnZuneStorageDone.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showZunePage(2); }
            });
        }

        // Page 11: Volume Overlay
        if (mSeekZuneBrightness != null) {
            mSeekZuneBrightness.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser) {
                        setZuneBrightnessPercent(progress);
                    }
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            });
        }
        if (mBtnZuneBrightDone != null) {
            mBtnZuneBrightDone.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showZunePage(2); }
            });
        }

        // Page 12 & 13: Physical Keyboard & About OK pills
        if (mBtnZuneKeyboardOk != null) {
            mBtnZuneKeyboardOk.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showZunePage(2); }
            });
        }
        if (mBtnZuneAboutOk != null) {
            mBtnZuneAboutOk.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showZunePage(2); }
            });
        }

        // Page 14: Playlist Detail Buttons
        if (mBtnZunePlPlayAll != null) {
            mBtnZunePlPlayAll.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    List<Track> list = mZunePlDetailAdapter != null ? mZunePlDetailAdapter.getTracks() : null;
                    if (list == null || list.isEmpty()) {
                        showZuneToast("Playlist is empty");
                    } else if (mIsBound && mService != null) {
                        mService.setPlaylist(list, 0);
                        mZuneReturnPage = 14;
                        showZunePage(4);
                    }
                }
            });
        }
        if (mBtnZunePlShuffle != null) {
            mBtnZunePlShuffle.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    List<Track> list = mZunePlDetailAdapter != null ? mZunePlDetailAdapter.getTracks() : null;
                    if (list == null || list.isEmpty()) {
                        showZuneToast("Playlist is empty");
                    } else if (mIsBound && mService != null) {
                        if (!mService.isShuffle()) mService.toggleShuffle();
                        mService.setPlaylist(list, 0);
                        mZuneReturnPage = 14;
                        showZunePage(4);
                    }
                }
            });
        }
        if (mBtnZunePlAddSongs != null) {
            mBtnZunePlAddSongs.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    showZuneAddSongsToPlaylistDialog(mZuneActivePlaylistId);
                }
            });
        }
        if (mBtnZunePlDelete != null) {
            mBtnZunePlDelete.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (!"liked-music".equals(mZuneActivePlaylistId) && mCustomPlaylistStore != null) {
                        mCustomPlaylistStore.deletePlaylist(mZuneActivePlaylistId);
                        mZunePlaylistsFocus = 0;
                        renderZunePlaylists();
                        renderCustomPlaylists();
                        showZunePage(3);
                        showZuneToast("Playlist deleted");
                    }
                }
            });
        }
        if (mBtnZunePlDetailBack != null) {
            mBtnZunePlDetailBack.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showZunePage(3); }
            });
        }

        // Page 7: Lyrics View Clicks
        if (mBtnZuneLyricsBack != null) {
            mBtnZuneLyricsBack.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showZunePage(4); }
            });
        }

        refreshZuneBrightnessViews();
        refreshZuneStorageViews();
        updateZuneFocusHighlights();
        applyZuneTypographyTree(mContainerZune3D);
        clearNonEditFocusInZune();
        if (mRepository != null) {
            List<Track> master = mRepository.getMasterTracks();
            mCachedZuneAlbumCount = countUniqueZuneAlbums();
            if (mPlaybackStats != null) {
                mCachedZuneFavCount = mPlaybackStats.orderedTracks(master, true, 0).size();
            }
            if (!mRepository.isScanning() && master != null && !master.isEmpty()) {
                prewarmZuneAlbumWallAsync();
            }
            updateZuneScanBanner();
        }
    }

    private boolean isZuneGlyphOrSymbolView(TextView tv) {
        if (tv == null) return true;
        int id = tv.getId();
        if (id == R.id.btn_zune_main_fav
                || id == R.id.btn_zune_main_lyrics
                || id == R.id.btn_zune_main_shuf
                || id == R.id.btn_zune_main_rep
                || id == R.id.txt_zune_pl_preview_glyph
                || id == R.id.txt_zune_pl_detail_glyph) {
            return true;
        }
        CharSequence cs = tv.getText();
        if (cs == null || cs.length() == 0) return false;
        String s = cs.toString().trim();
        if (s.isEmpty()) return false;
        boolean hasAlnum = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u25B6' || c == '\u2665' || c == '\u2661' || c == '\u266A'
                    || c == '\u266B' || c == '\u2699' || c == '\u2605' || c == '\u00D7') {
                return true;
            }
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')) {
                hasAlnum = true;
            }
        }
        return !hasAlnum;
    }

    private boolean isZuneDisplayHeadingView(TextView tv) {
        if (tv == null) return false;
        int id = tv.getId();
        if (id == R.id.txt_zune_tab_collection
                || id == R.id.txt_zune_tab_photos
                || id == R.id.txt_zune_tab_settings
                || id == R.id.txt_zune_tab_playlists
                || id == R.id.txt_zune_tab_player
                || id == R.id.txt_zune_tab_skins
                || id == R.id.txt_zune_quickplay_title
                || id == R.id.txt_zune_photo_name
                || id == R.id.txt_zune_pl_preview_title
                || id == R.id.txt_zune_pl_detail_title
                || id == R.id.txt_zune_main_title
                || id == R.id.txt_zune_wall_album
                || id == R.id.txt_zune_bright_big) {
            return true;
        }
        float spPx = 17.5f * getResources().getDisplayMetrics().scaledDensity;
        return tv.getTextSize() >= spPx;
    }

    private void applyZuneTypographyTree(View root) {
        if (root == null || (mZuneFontFredoka == null && mZuneFontRubik == null && mZuneFontRubikBold == null)) return;
        if (root instanceof TextView) {
            TextView tv = (TextView) root;
            if (!isZuneGlyphOrSymbolView(tv)) {
                if (isZuneDisplayHeadingView(tv) && mZuneFontFredoka != null) {
                    tv.setTypeface(mZuneFontFredoka, Typeface.NORMAL);
                } else {
                    boolean wasBold = (tv.getTypeface() != null && tv.getTypeface().isBold());
                    if (wasBold && mZuneFontRubikBold != null) {
                        tv.setTypeface(mZuneFontRubikBold, Typeface.NORMAL);
                    } else if (mZuneFontRubik != null) {
                        tv.setTypeface(mZuneFontRubik, wasBold ? Typeface.BOLD : Typeface.NORMAL);
                    }
                }
            }
        } else if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            int count = vg.getChildCount();
            for (int i = 0; i < count; i++) {
                applyZuneTypographyTree(vg.getChildAt(i));
            }
        }
    }

    private void updateTurntableAirViews(Track track) {
        if (track == null) return;
        String title = track.getTitle();
        String codec = track.getFormat() != null && !track.getFormat().isEmpty() ? track.getFormat().toUpperCase() : "FLAC";
        String sampleRate = track.isOpus() ? "48.0 kHz" : "44.1 kHz";

        // Full Player Stage (Image 4 1:1)
        if (mTxtTaTitle != null) mTxtTaTitle.setText(title);
        if (mTxtTaArtist != null) mTxtTaArtist.setText(track.getArtist());
        if (mTxtTaLyricsTitle != null) mTxtTaLyricsTitle.setText(title);
        if (mTxtTaLyricsArtist != null) mTxtTaLyricsArtist.setText(track.getArtist());
        if (mTxtTaCodec != null) mTxtTaCodec.setText(codec);
        if (mTxtTaSampleRate != null) mTxtTaSampleRate.setText(sampleRate);
        if (mTxtTaLyric != null && (mCurrentLyrics == null || mCurrentLyrics.isEmpty())) {
            mTxtTaLyric.setText(title);
        }

        // MiniPlayerBar
        if (mTxtTaMiniTitle != null) mTxtTaMiniTitle.setText(title);
        if (mTxtTaMiniArtist != null) mTxtTaMiniArtist.setText(track.getArtist());
        UiMicroAnim.contentSwap(mTxtTaTitle);
        UiMicroAnim.contentSwap(mTxtTaArtist);
        UiMicroAnim.contentSwap(mImgTaMiniArt);

        long currentPos = (mService != null) ? mService.getCurrentPosition() : 0;
        long duration = track.getDuration();
        if (duration <= 0 && mService != null) {
            duration = mService.getDuration();
        }

        if (mSeekbarTa != null) {
            mSeekbarTa.setMax((int) duration);
            mSeekbarTa.setProgress((int) currentPos);
        }
        if (mProgressTaMini != null) {
            mProgressTaMini.setMax(1000);
            mProgressTaMini.setProgress(duration > 0 ? (int) ((currentPos * 1000L) / duration) : 0);
        }
        if (mTxtTaTime != null) {
            mTxtTaTime.setText(TimeUtils.formatDuration(currentPos));
        }
        if (mTxtTaTotalTime != null) {
            mTxtTaTotalTime.setText(TimeUtils.formatDuration(duration));
        }

        if (mLayoutTaMiniPlayer != null) {
            boolean isFullPlayer = (mFlipperTaMain != null && mFlipperTaMain.getDisplayedChild() == 4);
            mLayoutTaMiniPlayer.setVisibility(isFullPlayer ? View.GONE : View.VISIBLE);
        }

        AlbumArtHelper helper = AlbumArtHelper.getInstance(this);
        Bitmap cached = helper.getCachedArtwork(track.getPath());
        Bitmap thumb = (cached != null) ? cached : helper.getCachedThumbnail(track.getPath());

        if (mViewTaFrostedTurntable != null) {
            mViewTaFrostedTurntable.setArtworkBitmap(thumb);
            mViewTaFrostedTurntable.setTrackProgress(duration > 0 ? (float) currentPos / duration : 0f);
            mViewTaFrostedTurntable.setPlaying(mService != null && mService.isPlaying());
        }
        if (mImgTaMiniArt != null) {
            if (thumb != null) mImgTaMiniArt.setImageBitmap(thumb);
            else mImgTaMiniArt.setImageResource(R.drawable.ic_cover_placeholder);
        }

        if (mViewTaMarketOscilloscope != null) {
            boolean active = (mService != null && mService.isPlaying());
            if (active) {
                mViewTaMarketOscilloscope.attachAudioSession(mService.getAudioSessionId());
            }
            mViewTaMarketOscilloscope.setPlaying(active);
        }
        updateTaMarketDisplay();
        renderTaCardsCarousel();
        if (mTrackAdapter != null) {
            mTrackAdapter.notifyDataSetChanged();
        }
    }

    private void updateZune3DViews(Track track) {
        if (track == null) return;
        try {
            String title = track.getTitle();
            String artist = track.getArtist();
            String album = (track.getAlbum() != null && !track.getAlbum().trim().isEmpty())
                    ? track.getAlbum().trim() : title;

            if (mTxtZuneMainTitle != null) mTxtZuneMainTitle.setText(title);
            if (mTxtZuneMainArtist != null) mTxtZuneMainArtist.setText(artist);
            UiMicroAnim.contentSwap(mTxtZuneMainTitle);
            UiMicroAnim.contentSwap(mTxtZuneMainArtist);
            if (mTxtZuneMainAlbum != null) mTxtZuneMainAlbum.setText(album.toUpperCase(java.util.Locale.US));

            if (mTxtZuneQuickplayTitle != null) mTxtZuneQuickplayTitle.setText(album);
            if (mTxtZuneQuickplayArtist != null) mTxtZuneQuickplayArtist.setText(artist);
            if (mTxtZuneMenuAlbumChip != null) {
                mTxtZuneMenuAlbumChip.setText(album.toUpperCase(java.util.Locale.US));
            }
            if (mTxtZuneMenuNpChip != null) {
                boolean active = (mService != null && mService.isPlaying());
                mTxtZuneMenuNpChip.setText(active ? "ACTIVE" : "IDLE");
            }

            long currentPos = (mService != null) ? mService.getCurrentPosition() : 0;
            long duration = track.getDuration();
            if (duration <= 0 && mService != null) {
                duration = mService.getDuration();
            }

            if (mSeekbarZuneMain != null) {
                mSeekbarZuneMain.setMax((int) duration);
                mSeekbarZuneMain.setProgress((int) currentPos);
            }
            if (mTxtZuneMainTime != null) {
                mTxtZuneMainTime.setText(TimeUtils.formatDuration(currentPos));
            }
            if (mTxtZuneMainTimeRem != null && duration >= currentPos) {
                mTxtZuneMainTimeRem.setText("-" + TimeUtils.formatDuration(duration - currentPos));
            }

            if (mBtnZuneMainFav != null && mPlaybackStats != null && track.getPath() != null) {
                boolean fav = mPlaybackStats.isFavorite(track.getPath());
                mBtnZuneMainFav.setBackgroundResource(fav ? R.drawable.bg_zune_feature_btn_active : R.drawable.bg_zune_feature_btn);
                mBtnZuneMainFav.setTextColor(fav ? 0xFFFF2A6D : 0xFFFFFFFF);
                mBtnZuneMainFav.setText(fav ? "♥ Liked" : "♡ Like");
            }

            final String cachedArtPath = ZuneAlbumArtCache.resolveExistingCachedPath(this, track);
            Bitmap thumb = (cachedArtPath != null) ? ZuneAlbumArtCache.getCachedSquareInMemory(cachedArtPath, 512) : null;

            boolean hasUserWallpaper = (mZunePhotoStore != null && mZunePhotoStore.getPhotoCount() > 0);
            if (!hasUserWallpaper && mViewZuneKenBurns != null && cachedArtPath != null) {
                final String tPath = track.getPath();
                if (tPath != null && !tPath.equals(mZuneLastBackdropPath)) {
                    mZuneLastBackdropPath = tPath;
                    mZuneWallExecutor.execute(new Runnable() {
                        @Override
                        public void run() {
                            if (mActivityDestroyed) return;
                            // Strict local disk cache read only (zero .opus file I/O)
                            Bitmap src = ZuneAlbumArtCache.decodeCachedArtwork(cachedArtPath, 160);
                            if (src == null || src.isRecycled()) return;
                            final Bitmap blurred = ZuneBlurHelper.createBlurredBackdrop(src, 80, 80, 8);
                            if (blurred == null) return;
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    if (mActivityDestroyed || mViewZuneKenBurns == null) {
                                        blurred.recycle();
                                        return;
                                    }
                                    boolean stillNoWallpaper = (mZunePhotoStore == null || mZunePhotoStore.getPhotoCount() == 0);
                                    if (stillNoWallpaper && tPath.equals(mZuneLastBackdropPath)) {
                                        mZuneKbVariant = (mZuneKbVariant + 1) % 5;
                                        mViewZuneKenBurns.setPhotoBitmap(blurred, mZuneKbVariant, true, true);
                                    } else {
                                        blurred.recycle();
                                    }
                                }
                            });
                        }
                    });
                }
            }

            Bitmap initialZuneArt = (thumb != null && !thumb.isRecycled())
                    ? thumb
                    : (cachedArtPath == null ? ZuneAlbumArtCache.createGeometricPlaceholder(track.getAlbum(), track.getArtist(), 360) : null);
            if (initialZuneArt != null && !initialZuneArt.isRecycled()) {
                if (mImgZuneMainArt != null) mImgZuneMainArt.setImageBitmap(initialZuneArt);
                if (mImgZuneCfCurrent != null) mImgZuneCfCurrent.setImageBitmap(initialZuneArt);
                if (mImgZuneArt != null) mImgZuneArt.setImageBitmap(initialZuneArt);
            } else {
                if (mImgZuneMainArt != null) mImgZuneMainArt.setImageResource(R.drawable.ic_cover_placeholder);
                if (mImgZuneCfCurrent != null) mImgZuneCfCurrent.setImageResource(R.drawable.ic_cover_placeholder);
            }

            if (mTxtZunePlLikedCount != null) {
                mTxtZunePlLikedCount.setText(mCachedZuneFavCount + (mCachedZuneFavCount == 1 ? " TRACK" : " TRACKS"));
            }
            int albumCount = mCachedZuneAlbumCount > 0 ? mCachedZuneAlbumCount : countUniqueZuneAlbums();
            if (mTxtZuneMenuWallChip != null) {
                mTxtZuneMenuWallChip.setText(albumCount + (albumCount == 1 ? " ALBUM" : " ALBUMS"));
            }
            if (mTxtZuneSetLibraryChip != null && mRepository != null && mRepository.getMasterTracks() != null) {
                mTxtZuneSetLibraryChip.setText(mRepository.getMasterTracks().size() + " TRACKS");
            }
            if (mZuneLyricsInlineActive) {
                updateZuneInlineLyrics();
            }
            syncZuneAlbumWallToTrack(track);
        } catch (Throwable t) {
            Log.e(TAG, "Defensive catch in updateZune3DViews", t);
        }
    }

    private int countUniqueZuneAlbums() {
        if (mRepository == null || mRepository.getMasterTracks() == null) return 0;
        java.util.HashSet<String> set = new java.util.HashSet<String>();
        for (Track t : mRepository.getMasterTracks()) {
            if (t == null) continue;
            String alb = (t.getAlbum() != null && !t.getAlbum().trim().isEmpty()) ? t.getAlbum().trim() : t.getTitle();
            if (alb != null) set.add(alb);
        }
        return set.size();
    }

    private List<Track> buildZuneFullWallQueue() {
        List<Track> fullQueue = new ArrayList<Track>();
        for (int i = 0; i < mZuneAlbumGroups.size(); i++) {
            List<Track> grp = mZuneAlbumGroups.get(i);
            if (grp != null && !grp.isEmpty()) {
                fullQueue.addAll(grp);
            }
        }
        if (fullQueue.isEmpty() && mRepository != null && mRepository.getMasterTracks() != null) {
            fullQueue.addAll(mRepository.getMasterTracks());
        }
        if (fullQueue.isEmpty() && mTrackAdapter != null && mTrackAdapter.getCount() > 0) {
            fullQueue.addAll(mTrackAdapter.getTracks());
        }
        return fullQueue;
    }

    private void playZuneAlbumAtIndex(int albumIdx) {
        if (!mIsBound || mService == null || isZuneLibraryScanning()) return;
        if (albumIdx < 0 || albumIdx >= mZuneAlbumGroups.size()) return;
        List<Track> albumTracks = mZuneAlbumGroups.get(albumIdx);
        if (albumTracks == null || albumTracks.isEmpty()) return;

        List<Track> fullQueue = new ArrayList<Track>();
        int startTrackIdx = 0;
        for (int i = 0; i < mZuneAlbumGroups.size(); i++) {
            List<Track> grp = mZuneAlbumGroups.get(i);
            if (grp == null || grp.isEmpty()) continue;
            if (i == albumIdx) {
                startTrackIdx = fullQueue.size();
            }
            fullQueue.addAll(grp);
        }
        if (fullQueue.isEmpty()) return;

        Bitmap instantCover = (mViewZuneWallCoverflow != null) ? mViewZuneWallCoverflow.getCoverAt(albumIdx) : null;
        if (instantCover != null && !instantCover.isRecycled()) {
            if (mImgZuneMainArt != null) mImgZuneMainArt.setImageBitmap(instantCover);
            if (mImgZuneCfCurrent != null) mImgZuneCfCurrent.setImageBitmap(instantCover);
            if (mImgZuneArt != null) mImgZuneArt.setImageBitmap(instantCover);
        }
        mZuneReturnPage = 8;
        showZunePage(4);
        mService.setPlaylist(fullQueue, startTrackIdx);
    }

    private void syncZuneAlbumWallToTrack(Track track) {
        if (track == null || track.getPath() == null || mZuneAlbumGroups.isEmpty()) return;
        String path = track.getPath();
        int foundIdx = -1;
        for (int i = 0; i < mZuneAlbumGroups.size(); i++) {
            List<Track> grp = mZuneAlbumGroups.get(i);
            if (grp == null) continue;
            for (int j = 0; j < grp.size(); j++) {
                Track t = grp.get(j);
                if (t != null && path.equals(t.getPath())) {
                    foundIdx = i;
                    break;
                }
            }
            if (foundIdx >= 0) break;
        }
        if (foundIdx >= 0) {
            updateZuneWallMeta(foundIdx);
            if (mZuneWallReady && mViewZuneWallCoverflow != null) {
                if (mViewZuneWallCoverflow.getCurrentIndex() != foundIdx) {
                    mViewZuneWallCoverflow.snapToIndex(foundIdx);
                }
                Bitmap cachedCover = mViewZuneWallCoverflow.getCoverAt(foundIdx);
                if (cachedCover != null && !cachedCover.isRecycled()) {
                    if (mImgZuneMainArt != null) mImgZuneMainArt.setImageBitmap(cachedCover);
                    if (mImgZuneCfCurrent != null) mImgZuneCfCurrent.setImageBitmap(cachedCover);
                    if (mImgZuneArt != null) mImgZuneArt.setImageBitmap(cachedCover);
                }
            }
        }
    }

    private void stepZuneAlbumTrack(int direction) {
        if (!mIsBound || mService == null || mCurrentTrack == null) return;
        String curPath = mCurrentTrack.getPath();
        if (curPath == null) return;

        List<Track> albumTracks = null;
        for (int i = 0; i < mZuneAlbumGroups.size(); i++) {
            List<Track> grp = mZuneAlbumGroups.get(i);
            if (grp == null || grp.size() <= 1) continue;
            for (int j = 0; j < grp.size(); j++) {
                Track t = grp.get(j);
                if (t != null && curPath.equals(t.getPath())) {
                    albumTracks = grp;
                    break;
                }
            }
            if (albumTracks != null) break;
        }

        if (albumTracks == null && mRepository != null) {
            String curAlb = (mCurrentTrack.getAlbum() != null && !mCurrentTrack.getAlbum().trim().isEmpty())
                    ? mCurrentTrack.getAlbum().trim() : "";
            if (!curAlb.isEmpty()) {
                List<Track> master = mRepository.getMasterTracks();
                List<Track> matched = new ArrayList<Track>();
                for (int i = 0; i < master.size(); i++) {
                    Track t = master.get(i);
                    if (t != null && t.getAlbum() != null && curAlb.equalsIgnoreCase(t.getAlbum().trim())) {
                        matched.add(t);
                    }
                }
                if (matched.size() > 1) {
                    albumTracks = matched;
                }
            }
        }

        if (albumTracks == null || albumTracks.size() <= 1) return;

        int curIdx = 0;
        for (int i = 0; i < albumTracks.size(); i++) {
            Track t = albumTracks.get(i);
            if (t != null && curPath.equals(t.getPath())) {
                curIdx = i;
                break;
            }
        }
        int step = direction >= 0 ? 1 : -1;
        int nextIdx = (curIdx + step + albumTracks.size()) % albumTracks.size();
        mService.setPlaylist(albumTracks, nextIdx);
    }

    private void playZuneNextTrack(boolean auto) {
        if (!mIsBound || mService == null) return;
        List<Track> currentQueue = mService.getPlaylist();
        if (currentQueue == null || currentQueue.size() <= 1) {
            List<Track> fullQueue = buildZuneFullWallQueue();
            if (fullQueue.size() > 1) {
                int curIdx = -1;
                if (mCurrentTrack != null && mCurrentTrack.getPath() != null) {
                    String path = mCurrentTrack.getPath();
                    for (int i = 0; i < fullQueue.size(); i++) {
                        Track t = fullQueue.get(i);
                        if (t != null && path.equals(t.getPath())) {
                            curIdx = i;
                            break;
                        }
                    }
                }
                int nextIdx = (curIdx >= 0) ? ((curIdx + 1) % fullQueue.size()) : 0;
                mService.setPlaylist(fullQueue, nextIdx);
                return;
            }
        }
        mService.playNextTrack(auto);
    }

    private void playZunePreviousTrack() {
        if (!mIsBound || mService == null) return;
        List<Track> currentQueue = mService.getPlaylist();
        if (currentQueue == null || currentQueue.size() <= 1) {
            List<Track> fullQueue = buildZuneFullWallQueue();
            if (fullQueue.size() > 1) {
                int curIdx = 0;
                if (mCurrentTrack != null && mCurrentTrack.getPath() != null) {
                    String path = mCurrentTrack.getPath();
                    for (int i = 0; i < fullQueue.size(); i++) {
                        Track t = fullQueue.get(i);
                        if (t != null && path.equals(t.getPath())) {
                            curIdx = i;
                            break;
                        }
                    }
                }
                int prevIdx = (curIdx - 1 + fullQueue.size()) % fullQueue.size();
                mService.setPlaylist(fullQueue, prevIdx);
                return;
            }
        }
        mService.playPreviousTrack(true);
    }

    private void playZuneCurrentAlbumOrAll() {
        if (isZuneLibraryScanning()) return;
        List<Track> fullQueue = buildZuneFullWallQueue();
        if (fullQueue.isEmpty() || !mIsBound || mService == null) {
            showZuneToast("No tracks loaded");
            return;
        }
        int startIdx = 0;
        if (mCurrentTrack != null) {
            String curPath = mCurrentTrack.getPath();
            String curAlb = (mCurrentTrack.getAlbum() != null && !mCurrentTrack.getAlbum().trim().isEmpty())
                    ? mCurrentTrack.getAlbum().trim() : mCurrentTrack.getTitle();
            int albumFallbackIdx = -1;
            for (int i = 0; i < fullQueue.size(); i++) {
                Track t = fullQueue.get(i);
                if (t == null) continue;
                if (curPath != null && curPath.equals(t.getPath())) {
                    startIdx = i;
                    albumFallbackIdx = -1;
                    break;
                }
                if (albumFallbackIdx < 0) {
                    String tAlb = (t.getAlbum() != null && !t.getAlbum().trim().isEmpty()) ? t.getAlbum().trim() : t.getTitle();
                    if (curAlb != null && curAlb.equals(tAlb)) {
                        albumFallbackIdx = i;
                    }
                }
            }
            if (albumFallbackIdx >= 0) {
                startIdx = albumFallbackIdx;
            }
        }
        mService.setPlaylist(fullQueue, startIdx);
        mZuneReturnPage = 0;
        showZunePage(4);
    }

    private void shuffleZuneLibrary() {
        if (isZuneLibraryScanning()) return;
        if (mIsBound && mService != null) {
            if (mRepository != null && mRepository.getMasterTracks() != null && !mRepository.getMasterTracks().isEmpty()) {
                List<Track> all = new ArrayList<Track>(mRepository.getMasterTracks());
                java.util.Collections.shuffle(all);
                mService.setPlaylist(all, 0);
            } else {
                mService.toggleShuffle();
                mService.playNext();
            }
            mZuneReturnPage = 0;
            showZunePage(4);
            showZuneToast("Shuffling All Songs");
        }
    }

    private void toggleZuneWallpaperMode() {
        if (mZunePhotoStore == null) return;
        boolean nextShuffle = !mZunePhotoStore.isShuffleMode();
        mZunePhotoStore.setShuffleMode(nextShuffle);
        refreshZunePhotoWallpaper(true);
        restartZuneWallpaperShuffleIfNeeded();
        showZuneToast(nextShuffle ? "Wallpaper: Shuffle Photos" : "Wallpaper: Fixed 1 Photo");
    }

    private void openZuneSettingsItem(int idx) {
        if (idx == 0) {
            updateZuneSkinSelection(ThemeUtils.getPlayerSkin(this));
            showZunePage(6);
        } else if (idx == 2) {
            mZuneStorageFocus = 0;
            showZunePage(10);
        } else if (idx == 3) {
            showZunePage(11);
        } else if (idx == 4) {
            showZunePage(12);
        } else if (idx == 5) {
            showZunePage(13);
        } else if (idx == 6) {
            mZuneSupportFocus = 0;
            showZunePage(5);
        }
    }

    private void launchZunePhotoPicker() {
        try {
            Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
            pick.setType("image/*");
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(Intent.createChooser(pick, "Add Photo from storage"), REQ_PICK_ZUNE_PHOTO);
        } catch (Throwable t) {
            try {
                Intent fallback = new Intent(Intent.ACTION_PICK, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                startActivityForResult(fallback, REQ_PICK_ZUNE_PHOTO);
            } catch (Throwable t2) {
                showZuneToast("No image picker available");
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_ZUNE_PHOTO && resultCode == RESULT_OK && data != null) {
            android.net.Uri uri = data.getData();
            if (uri != null && mZunePhotoStore != null) {
                java.io.File saved = mZunePhotoStore.addPhotoFromUri(uri);
                if (saved != null) {
                    refreshZunePhotoWallpaper(true);
                    restartZuneWallpaperShuffleIfNeeded();
                    showZuneToast("Photo uploaded");
                } else {
                    showZuneToast("Failed to load photo");
                }
            }
        }
    }

    private void restartZuneWallpaperShuffleIfNeeded() {
        mHandler.removeCallbacks(mZuneWallpaperShuffleRunnable);
        if (ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin)
                && mZunePhotoStore != null
                && mZunePhotoStore.isShuffleMode()
                && mZunePhotoStore.getPhotoCount() > 1) {
            mHandler.postDelayed(mZuneWallpaperShuffleRunnable, 10000L);
        }
    }

    private void refreshZunePhotoWallpaper(boolean animateKenBurns) {
        if (mZunePhotoStore == null) return;
        int count = mZunePhotoStore.getPhotoCount();
        boolean isShuffle = mZunePhotoStore.isShuffleMode();
        if (mTxtZuneGalleryCount != null) {
            mTxtZuneGalleryCount.setText(count + (count == 1 ? " PHOTO" : " PHOTOS"));
        }
        if (mTxtZuneWallpaperModeChip != null) {
            mTxtZuneWallpaperModeChip.setText(isShuffle ? "SHUFFLE PHOTOS" : "FIXED 1 PHOTO");
        }
        java.io.File wpFile = mZunePhotoStore.getCurrentWallpaperFile();
        if (wpFile != null && wpFile.exists()) {
            if (mLayoutZunePhotoEmpty != null) mLayoutZunePhotoEmpty.setVisibility(View.GONE);
            if (mTxtZunePhotoName != null) mTxtZunePhotoName.setText(wpFile.getName());
            if (mTxtZunePhotoModeSub != null) {
                mTxtZunePhotoModeSub.setText(isShuffle ? "Shuffle Photos (~10s)" : "Fixed 1 Photo");
            }
            Bitmap previewBmp = com.edisound.player.skins.zune.ZunePhotoStore.loadBitmapSampled(wpFile, 240);
            if (mImgZunePhotoPreview != null && previewBmp != null) {
                mImgZunePhotoPreview.setImageBitmap(previewBmp);
            }
            Bitmap bgBmp = com.edisound.player.skins.zune.ZunePhotoStore.loadBitmapSampled(wpFile, 720);
            if (mViewZuneKenBurns != null && bgBmp != null) {
                String wpPath = wpFile.getAbsolutePath();
                boolean changed = !wpPath.equals(mZuneLastBackdropPath);
                if (changed || animateKenBurns) {
                    boolean crossFade = changed && (mZuneLastBackdropPath != null);
                    if (changed) {
                        mZuneKbVariant = (mZuneKbVariant + 1) % 5;
                    }
                    mZuneLastBackdropPath = wpPath;
                    mViewZuneKenBurns.setPhotoBitmap(bgBmp, mZuneKbVariant, crossFade, true);
                } else {
                    bgBmp.recycle();
                }
            } else if (bgBmp != null) {
                bgBmp.recycle();
            }
        } else {
            mZuneLastBackdropPath = null;
            if (mLayoutZunePhotoEmpty != null) mLayoutZunePhotoEmpty.setVisibility(View.VISIBLE);
            if (mTxtZunePhotoName != null) mTxtZunePhotoName.setText("Photo Gallery");
            if (mTxtZunePhotoModeSub != null) mTxtZunePhotoModeSub.setText("Tap to upload photo");
            if (mImgZunePhotoPreview != null) mImgZunePhotoPreview.setImageDrawable(null);
        }
    }

    private void showZunePhotoGalleryDialog() {
        if (mZunePhotoStore == null) return;
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF14161D);
        root.setPadding(dp(14), dp(14), dp(14), dp(12));

        TextView heading = new TextView(this);
        heading.setText("Photo Gallery (" + mZunePhotoStore.getPhotoCount() + ")");
        heading.setTextColor(0xFFFFFFFF);
        heading.setTextSize(15f);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(heading);

        ScrollView scroll = new ScrollView(this);
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(10), 0, dp(6));

        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = new Runnable() {
            @Override
            public void run() {
                list.removeAllViews();
                List<java.io.File> files = mZunePhotoStore.getPhotoFiles();
                if (files.isEmpty()) {
                    TextView empty = new TextView(MainActivity.this);
                    empty.setText("No photos yet. Tap + Add Photo to import from storage.");
                    empty.setTextColor(0xFF94A3B8);
                    empty.setTextSize(11.5f);
                    empty.setPadding(0, dp(16), 0, dp(16));
                    list.addView(empty);
                    return;
                }
                int activeIdx = mZunePhotoStore.getSelectedIndex();
                int cellSize = (int) ((getResources().getDisplayMetrics().widthPixels * 0.80f - dp(36)) / 3f);
                LinearLayout currentRow = null;
                for (int i = 0; i < files.size(); i++) {
                    if (i % 3 == 0) {
                        currentRow = new LinearLayout(MainActivity.this);
                        currentRow.setOrientation(LinearLayout.HORIZONTAL);
                        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                        rlp.bottomMargin = dp(8);
                        list.addView(currentRow, rlp);
                    }
                    final int idx = i;
                    final java.io.File f = files.get(i);
                    FrameLayout cell = new FrameLayout(MainActivity.this);
                    android.graphics.drawable.GradientDrawable border = new android.graphics.drawable.GradientDrawable();
                    border.setCornerRadius(dp(6));
                    border.setColor(0xFF1E2028);
                    if (idx == activeIdx) {
                        border.setStroke(dp(2), 0xFF00D8FF);
                    }
                    cell.setBackgroundDrawable(border);
                    cell.setPadding(dp(2), dp(2), dp(2), dp(2));

                    ImageView thumb = new ImageView(MainActivity.this);
                    thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    Bitmap bm = com.edisound.player.skins.zune.ZunePhotoStore.loadBitmapSampled(f, 220);
                    if (bm != null) thumb.setImageBitmap(bm);
                    cell.addView(thumb, new FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

                    TextView delBtn = new TextView(MainActivity.this);
                    delBtn.setText("×");
                    delBtn.setTextColor(0xFFFFFFFF);
                    delBtn.setTextSize(11f);
                    delBtn.setTypeface(Typeface.DEFAULT_BOLD);
                    delBtn.setGravity(android.view.Gravity.CENTER);
                    delBtn.setBackgroundColor(0xAA000000);
                    delBtn.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            mZunePhotoStore.deletePhotoAt(idx);
                            refreshZunePhotoWallpaper(true);
                            rebuild[0].run();
                            showZuneToast("Photo deleted");
                        }
                    });
                    FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(dp(20), dp(20));
                    dlp.gravity = android.view.Gravity.TOP | android.view.Gravity.RIGHT;
                    cell.addView(delBtn, dlp);

                    cell.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            mZunePhotoStore.setSelectedIndex(idx);
                            mZunePhotoStore.setShuffleMode(false);
                            refreshZunePhotoWallpaper(true);
                            restartZuneWallpaperShuffleIfNeeded();
                            dialog.dismiss();
                            showZuneToast("Wallpaper Set: Fixed 1 Photo");
                        }
                    });
                    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(cellSize, cellSize);
                    clp.rightMargin = dp(8);
                    currentRow.addView(cell, clp);
                }
            }
        };
        rebuild[0].run();
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(190)));

        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(android.view.Gravity.RIGHT);
        TextView addBtn = new TextView(this);
        addBtn.setText("+ Add Photo");
        addBtn.setTextColor(0xFF00D8FF);
        addBtn.setTextSize(12f);
        addBtn.setTypeface(Typeface.DEFAULT_BOLD);
        addBtn.setPadding(dp(10), dp(8), dp(14), dp(8));
        addBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                launchZunePhotoPicker();
            }
        });
        footer.addView(addBtn);

        TextView closeBtn = new TextView(this);
        closeBtn.setText("OK");
        closeBtn.setTextColor(0xFF0A0A0C);
        closeBtn.setTextSize(11.5f);
        closeBtn.setTypeface(Typeface.DEFAULT_BOLD);
        closeBtn.setBackgroundResource(R.drawable.bg_zune_pink_pill);
        closeBtn.setPadding(dp(16), dp(6), dp(16), dp(6));
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        footer.addView(closeBtn);
        root.addView(footer);

        dialog.setContentView(root);
        applyZuneTypographyTree(root);
        dialog.setOnKeyListener(new android.content.DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(android.content.DialogInterface d, int keyCode, KeyEvent event) {
                if (QwertyRotaryDecoder.isBackOrDeleteKey(event)) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                        dialog.dismiss();
                    }
                    return true;
                }
                return false;
            }
        });
        android.view.Window w = dialog.getWindow();
        if (w != null) {
            w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.88f),
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private String buildZuneLibrarySignature(List<Track> master) {
        if (master == null || master.isEmpty()) return "0";
        String first = master.get(0) != null ? String.valueOf(master.get(0).getPath()) : "";
        String last = master.get(master.size() - 1) != null ? String.valueOf(master.get(master.size() - 1).getPath()) : "";
        String folder = (mRepository != null && mRepository.getSavedFolder() != null) ? mRepository.getSavedFolder() : "";
        return master.size() + "|" + first + "|" + last + "|" + folder;
    }

    private boolean isZuneLibraryScanning() {
        return mRepository != null && mRepository.isScanning();
    }

    private boolean isZuneAlbumWallLocked() {
        return isZuneLibraryScanning() || mZuneWallPrewarming;
    }

    private void invalidateZuneAlbumWallForScan() {
        mZuneWallLoadGen++;
        mZuneWallReady = false;
        mZuneWallPrewarming = false;
        mZuneWallSignature = "";
        mCachedZuneAlbumCount = 0;
        mZuneAlbumGroups.clear();
        mZuneAlbumTitles.clear();
        mZuneAlbumArtists.clear();
        if (mViewZuneWallCoverflow != null) {
            mViewZuneWallCoverflow.stopPhysics();
            mViewZuneWallCoverflow.recycleOwnedBitmaps();
            mViewZuneWallCoverflow.invalidate();
        }
        if (mFlipperZuneMain != null && mFlipperZuneMain.getDisplayedChild() == 8) {
            showZunePage(0);
        }
        updateZuneLibraryLockUi();
    }

    private void updateZuneLibraryLockUi() {
        boolean scanning = isZuneLibraryScanning();
        boolean wallLocked = isZuneAlbumWallLocked();
        if (mBtnZuneMenuWall != null) {
            mBtnZuneMenuWall.setEnabled(!wallLocked);
            mBtnZuneMenuWall.setAlpha(wallLocked ? 0.40f : 1.0f);
        }
        if (mBtnZuneMenuPlayAlbum != null) {
            mBtnZuneMenuPlayAlbum.setEnabled(!scanning);
            mBtnZuneMenuPlayAlbum.setAlpha(scanning ? 0.40f : 1.0f);
        }
        if (mBtnZuneMenuShuffle != null) {
            mBtnZuneMenuShuffle.setEnabled(!scanning);
            mBtnZuneMenuShuffle.setAlpha(scanning ? 0.40f : 1.0f);
        }
        if (mCardZuneMusicQuickplay != null) {
            mCardZuneMusicQuickplay.setEnabled(!scanning);
            mCardZuneMusicQuickplay.setAlpha(scanning ? 0.40f : 1.0f);
        }
        if (mTxtZuneMenuWallChip != null) {
            if (scanning) {
                mTxtZuneMenuWallChip.setText("SCANNING...");
            } else if (mZuneWallPrewarming) {
                mTxtZuneMenuWallChip.setText("PREPARING...");
            } else {
                mTxtZuneMenuWallChip.setText(mCachedZuneAlbumCount + (mCachedZuneAlbumCount == 1 ? " ALBUM" : " ALBUMS"));
            }
        }
    }

    private void updateTaScanBanner() {
        if (mLayoutTaScanBanner == null || mRepository == null) return;
        boolean inTa = ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin);
        boolean scanning = inTa && mRepository.isScanning();
        if (scanning) {
            mLayoutTaScanBanner.setVisibility(View.VISIBLE);
            int total = mRepository.getScanTotalCount();
            int done = Math.max(mRepository.getScanProgressCount(), mRepository.getTrackCount());
            String folder = mRepository.getScanningFolderName();
            String label = (folder != null && !folder.isEmpty())
                    ? ("Scanning " + folder)
                    : "Scanning Library";
            if (total > 0) {
                int clampedDone = Math.min(done, total);
                int pct = Math.max(0, Math.min(100, (clampedDone * 100) / total));
                if (mTxtTaScanStatus != null) {
                    mTxtTaScanStatus.setText(label + " • " + clampedDone + " / " + total);
                }
                if (mTxtTaScanPct != null) mTxtTaScanPct.setText(pct + "%");
                if (mProgressTaScan != null) {
                    mProgressTaScan.setIndeterminate(false);
                    mProgressTaScan.setProgress(pct);
                }
            } else {
                if (mTxtTaScanStatus != null) {
                    mTxtTaScanStatus.setText(label + " • " + done + " tracks");
                }
                if (mTxtTaScanPct != null) mTxtTaScanPct.setText("...");
                if (mProgressTaScan != null) mProgressTaScan.setIndeterminate(true);
            }
        } else {
            mLayoutTaScanBanner.setVisibility(View.GONE);
        }
    }

    private void clearTaTracksForScan(String folderPath) {
        if (mIsBound && mService != null) {
            mService.clearPlaylistAndStop();
        }
        onTrackChanged(null);
        if (mTrackAdapter != null) {
            mTrackAdapter.setTracks(Collections.<Track>emptyList());
        }
        if (mTxtTaHeaderBadge != null && mFlipperTaMain != null && mFlipperTaMain.getDisplayedChild() <= 1) {
            mTxtTaHeaderBadge.setText("0");
        }
        if (mTxtTaLibCount != null) {
            mTxtTaLibCount.setText("Scanning... 0 tracks");
        }
        if (mTxtTaLibFolderPath != null && folderPath != null) {
            mTxtTaLibFolderPath.setText(folderPath);
        }
        mTaOpenedCollectionId = null;
        if (mFlipperTaCards != null) {
            mFlipperTaCards.setDisplayedChild(0);
        }
        renderTaCardsCarousel();
    }

    private void updateZuneScanBanner() {
        if (mLayoutZuneScanBanner == null || mRepository == null) return;
        boolean inZune = ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin);
        boolean scanning = inZune && isZuneLibraryScanning();
        boolean preparing = inZune && !scanning && mZuneWallPrewarming;
        if (scanning) {
            mZuneWasScanning = true;
            mLayoutZuneScanBanner.setVisibility(View.VISIBLE);
            int total = mRepository.getScanTotalCount();
            int done = Math.max(mRepository.getScanProgressCount(), mRepository.getTrackCount());
            String folder = mRepository.getScanningFolderName();
            String label = (folder != null && !folder.isEmpty())
                    ? ("SCANNING " + folder.toUpperCase(java.util.Locale.US))
                    : "SCANNING LIBRARY";
            if (total > 0) {
                int clampedDone = Math.min(done, total);
                int pct = Math.max(0, Math.min(100, (clampedDone * 100) / total));
                if (mTxtZuneScanStatus != null) {
                    mTxtZuneScanStatus.setText(label + " • " + clampedDone + " / " + total);
                }
                if (mTxtZuneScanPct != null) mTxtZuneScanPct.setText(pct + "%");
                if (mProgressZuneScan != null) {
                    mProgressZuneScan.setIndeterminate(false);
                    mProgressZuneScan.setProgress(pct);
                }
            } else {
                if (mTxtZuneScanStatus != null) {
                    mTxtZuneScanStatus.setText(label + " • " + done + " TRACKS");
                }
                if (mTxtZuneScanPct != null) mTxtZuneScanPct.setText("...");
                if (mProgressZuneScan != null) mProgressZuneScan.setIndeterminate(true);
            }
        } else if (preparing) {
            mLayoutZuneScanBanner.setVisibility(View.VISIBLE);
            if (mTxtZuneScanStatus != null) mTxtZuneScanStatus.setText("PREPARING HD COVERS...");
            if (mTxtZuneScanPct != null) mTxtZuneScanPct.setText("HD");
            if (mProgressZuneScan != null) mProgressZuneScan.setIndeterminate(true);
        } else {
            mLayoutZuneScanBanner.setVisibility(View.GONE);
        }
        if (inZune) {
            updateZuneLibraryLockUi();
        }
    }

    private void prewarmZuneAlbumWallAsync() {
        if (mViewZuneWallCoverflow == null || mRepository == null || mActivityDestroyed) return;
        if (isZuneLibraryScanning()) return;
        final List<Track> master = new ArrayList<Track>(mRepository.getMasterTracks());
        final String sig = buildZuneLibrarySignature(master);
        if (mZuneWallReady && sig.equals(mZuneWallSignature)) {
            mZuneWallPrewarming = false;
            updateZuneScanBanner();
            return;
        }
        final int gen = ++mZuneWallLoadGen;
        mZuneWallReady = false;
        mZuneWallPrewarming = true;
        mZuneWallSignature = sig;
        updateZuneScanBanner();

        mZuneWallCoordinatorExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                } catch (Throwable ignored) {}
                if (gen != mZuneWallLoadGen || mActivityDestroyed) return;

                final List<List<Track>> groups = new ArrayList<List<Track>>();
                final List<String> titles = new ArrayList<String>();
                final List<String> artists = new ArrayList<String>();
                final List<Bitmap> covers = new ArrayList<Bitmap>();
                final List<Bitmap> reflections = new ArrayList<Bitmap>();

                if (!master.isEmpty()) {
                    java.util.LinkedHashMap<String, List<Track>> grouped = new java.util.LinkedHashMap<String, List<Track>>();
                    for (Track t : master) {
                        if (t == null) continue;
                        String alb = (t.getAlbum() != null && !t.getAlbum().trim().isEmpty()) ? t.getAlbum().trim() : t.getTitle();
                        List<Track> bucket = grouped.get(alb);
                        if (bucket == null) {
                            bucket = new ArrayList<Track>();
                            grouped.put(alb, bucket);
                        }
                        bucket.add(t);
                    }
                    for (java.util.Map.Entry<String, List<Track>> entry : grouped.entrySet()) {
                        List<Track> list = entry.getValue();
                        Track rep = list.get(0);
                        groups.add(list);
                        titles.add(entry.getKey());
                        artists.add(rep.getArtist());
                    }

                    int count = groups.size();
                    if (count > 0) {
                        final int artSize = (count <= 28) ? 360 : ((count <= 56) ? 320 : 260);
                        final Bitmap[] coversArr = new Bitmap[count];
                        final Bitmap[] refsArr = new Bitmap[count];
                        final CountDownLatch latch = new CountDownLatch(count);
                        for (int idx = 0; idx < count; idx++) {
                            final int albumIdx = idx;
                            final List<Track> list = groups.get(idx);
                            final String albTitle = titles.get(idx);
                            final String artistName = artists.get(idx);
                            mZuneWallExecutor.execute(new Runnable() {
                                @Override
                                public void run() {
                                    try {
                                        try {
                                            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
                                        } catch (Throwable ignored) {}
                                        if (gen != mZuneWallLoadGen || mActivityDestroyed) return;
                                        // Direct local cache read ONLY (zero .opus reads, zero Bitmap.compress, crisp 1:1 square RGB_565)
                                        String artPath = null;
                                        for (int k = 0; k < list.size(); k++) {
                                            artPath = ZuneAlbumArtCache.resolveExistingCachedPath(MainActivity.this, list.get(k));
                                            if (artPath != null) break;
                                        }
                                        Bitmap cover = (artPath != null)
                                                ? ZuneAlbumArtCache.decodeCachedSquareArtwork(artPath, artSize)
                                                : null;
                                        if (cover == null || cover.isRecycled()) {
                                            cover = ZuneAlbumArtCache.createGeometricPlaceholder(albTitle, artistName, artSize);
                                        }
                                        coversArr[albumIdx] = cover;
                                        refsArr[albumIdx] = ZuneCoverFlowView.createReflectionStrip(cover);
                                    } finally {
                                        latch.countDown();
                                    }
                                }
                            });
                        }
                        try {
                            latch.await();
                        } catch (InterruptedException interrupted) {
                            Thread.currentThread().interrupt();
                        }
                        if (gen != mZuneWallLoadGen || mActivityDestroyed) {
                            for (int i = 0; i < count; i++) {
                                if (refsArr[i] != null && !refsArr[i].isRecycled()) refsArr[i].recycle();
                            }
                            return;
                        }
                        for (int i = 0; i < count; i++) {
                            covers.add(coversArr[i]);
                            reflections.add(refsArr[i]);
                        }
                    }
                }

                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (gen != mZuneWallLoadGen || mActivityDestroyed || mViewZuneWallCoverflow == null) {
                            covers.clear();
                            recycleTempList(reflections);
                            return;
                        }
                        mZuneAlbumGroups.clear();
                        mZuneAlbumGroups.addAll(groups);
                        mZuneAlbumTitles.clear();
                        mZuneAlbumTitles.addAll(titles);
                        mZuneAlbumArtists.clear();
                        mZuneAlbumArtists.addAll(artists);
                        mCachedZuneAlbumCount = groups.size();

                        int startIndex = 0;
                        String activePath = (mCurrentTrack != null) ? mCurrentTrack.getPath() : null;
                        if (activePath != null) {
                            for (int i = 0; i < mZuneAlbumGroups.size(); i++) {
                                List<Track> list = mZuneAlbumGroups.get(i);
                                boolean hit = false;
                                for (int j = 0; j < list.size(); j++) {
                                    if (activePath.equals(list.get(j).getPath())) {
                                        startIndex = i;
                                        hit = true;
                                        break;
                                    }
                                }
                                if (hit) break;
                            }
                        }
                        mViewZuneWallCoverflow.setAlbumCoversPrebaked(covers, reflections, startIndex, true);
                        updateZuneWallMeta(startIndex);
                        mZuneWallReady = true;
                        mZuneWallPrewarming = false;
                        updateZuneScanBanner();
                        if (mZuneWasScanning) {
                            mZuneWasScanning = false;
                            showZuneToast("Library Ready • " + mCachedZuneAlbumCount
                                    + (mCachedZuneAlbumCount == 1 ? " album" : " albums"));
                        }
                    }
                });
            }
        });
    }

    private static void recycleTempList(List<Bitmap> list) {
        if (list == null) return;
        for (int i = 0; i < list.size(); i++) {
            Bitmap b = list.get(i);
            if (b != null && !b.isRecycled()) b.recycle();
        }
        list.clear();
    }

    private void populateZuneAlbumWall() {
        if (mViewZuneWallCoverflow == null || mRepository == null) return;
        if (isZuneAlbumWallLocked()) return;
        List<Track> master = mRepository.getMasterTracks();
        String sig = buildZuneLibrarySignature(master);
        if (mZuneWallReady && sig.equals(mZuneWallSignature) && !mZuneAlbumGroups.isEmpty()) {
            int startIndex = 0;
            String activePath = (mCurrentTrack != null) ? mCurrentTrack.getPath() : null;
            if (activePath != null) {
                for (int i = 0; i < mZuneAlbumGroups.size(); i++) {
                    List<Track> list = mZuneAlbumGroups.get(i);
                    for (int j = 0; j < list.size(); j++) {
                        if (activePath.equals(list.get(j).getPath())) {
                            startIndex = i;
                            break;
                        }
                    }
                }
            }
            mViewZuneWallCoverflow.snapToIndex(startIndex);
            updateZuneWallMeta(startIndex);
            return;
        }
        prewarmZuneAlbumWallAsync();
    }

    private void updateZuneWallMeta(int index) {
        int total = mZuneAlbumTitles.size();
        if (total <= 0 || index < 0 || index >= total) {
            if (mTxtZuneWallAlbum != null) mTxtZuneWallAlbum.setText("No Albums");
            if (mTxtZuneWallArtist != null) mTxtZuneWallArtist.setText("EDISOUND");
            if (mTxtZuneWallCounter != null) mTxtZuneWallCounter.setText("0 / 0");
            return;
        }
        int trackCount = (index < mZuneAlbumGroups.size() && mZuneAlbumGroups.get(index) != null)
                ? mZuneAlbumGroups.get(index).size() : 0;
        String artist = mZuneAlbumArtists.get(index);
        if (mTxtZuneWallAlbum != null) mTxtZuneWallAlbum.setText(mZuneAlbumTitles.get(index));
        if (mTxtZuneWallArtist != null) {
            mTxtZuneWallArtist.setText((artist != null ? artist.toUpperCase(java.util.Locale.US) : "ARTIST")
                    + " • " + trackCount + (trackCount == 1 ? " TRACK" : " TRACKS"));
        }
        if (mTxtZuneWallCounter != null) mTxtZuneWallCounter.setText((index + 1) + " / " + total);
    }

    private void updateZuneInlineLyrics() {
        if (mBtnZuneMainLyrics != null) {
            mBtnZuneMainLyrics.setBackgroundResource(mZuneLyricsInlineActive
                    ? R.drawable.bg_zune_feature_btn_active
                    : R.drawable.bg_zune_feature_btn);
            mBtnZuneMainLyrics.setTextColor(mZuneLyricsInlineActive ? 0xFFFFFFFF : 0xFFE2E8F0);
        }
        if (mLayoutZuneNpMetaBlock != null) {
            mLayoutZuneNpMetaBlock.setVisibility(mZuneLyricsInlineActive ? View.GONE : View.VISIBLE);
        }
        if (mLayoutZuneNpLyricsPanel != null) {
            mLayoutZuneNpLyricsPanel.setVisibility(mZuneLyricsInlineActive ? View.VISIBLE : View.GONE);
        }
        if (!mZuneLyricsInlineActive) return;

        if (mTxtZuneNpLyricCur != null) {
            mTxtZuneNpLyricCur.setText(mCurrentTrack != null ? mCurrentTrack.getTitle() : "Track");
        }
        if (mTxtZuneNpLyricNext != null) {
            mTxtZuneNpLyricNext.setText(mCurrentTrack != null ? mCurrentTrack.getArtist() : "Artist");
        }

        boolean hasLyrics = (mCurrentLyrics != null && !mCurrentLyrics.isEmpty());
        if (mListZuneNpInlineLyrics != null) {
            mListZuneNpInlineLyrics.setVisibility(hasLyrics ? View.VISIBLE : View.GONE);
        }
        if (mTxtZuneNpLyricsEmpty != null) {
            mTxtZuneNpLyricsEmpty.setVisibility(hasLyrics ? View.GONE : View.VISIBLE);
        }
        if (!hasLyrics || mZuneInlineLyricsAdapter == null) return;

        mZuneInlineLyricsAdapter.setLyrics(mCurrentLyrics);
        long pos = (mService != null) ? mService.getCurrentPosition() : 0L;
        final int activeIdx = LrcParser.findLineIndex(mCurrentLyrics, pos);
        mZuneInlineLyricsAdapter.setActiveIndex(activeIdx);
        if (activeIdx >= 0 && activeIdx != mZuneLastInlineLyricIdx && mListZuneNpInlineLyrics != null) {
            mZuneLastInlineLyricIdx = activeIdx;
            mListZuneNpInlineLyrics.post(new Runnable() {
                @Override
                public void run() {
                    if (mListZuneNpInlineLyrics != null) {
                        int h = mListZuneNpInlineLyrics.getHeight();
                        int offset = h > 0 ? Math.max(0, h / 2 - dp(14)) : dp(36);
                        mListZuneNpInlineLyrics.smoothScrollToPositionFromTop(activeIdx, offset, 260);
                    }
                }
            });
        }
    }

    private void refreshZuneStorageViews() {
        if (mRepository == null) return;
        String path = mRepository.getSavedFolder();
        int count = mRepository.getTrackCount();
        if (mTxtZuneStoragePath != null) {
            mTxtZuneStoragePath.setText(path != null && !path.trim().isEmpty() ? path : "(No folder selected)");
        }
        if (mTxtZuneStorageCount != null) {
            mTxtZuneStorageCount.setText(count + (count == 1 ? " track" : " tracks"));
        }
        if (mTxtZuneSetLibraryChip != null) {
            mTxtZuneSetLibraryChip.setText(count + " TRACKS");
        }
    }

    private int getSystemMediaVolumePercent() {
        try {
            android.media.AudioManager am = (android.media.AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                int max = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC);
                int cur = am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC);
                if (max > 0) return Math.round((cur * 100f) / max);
            }
        } catch (Throwable ignored) {}
        return 75;
    }

    private void setSystemMediaVolumePercent(int pct) {
        try {
            android.media.AudioManager am = (android.media.AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                int max = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC);
                int target = Math.round((Math.max(0, Math.min(100, pct)) / 100f) * max);
                am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, target, 0);
            }
        } catch (Throwable ignored) {}
    }

    private void syncTaVolumeViews() {
        int pct = getSystemMediaVolumePercent();
        mZuneBrightnessVal = pct;
        if (mTxtTaBrightVal != null) mTxtTaBrightVal.setText(pct + "%");
        SeekBar sb = (SeekBar) findViewById(R.id.seekbar_ta_brightness);
        if (sb != null && sb.getProgress() != pct) {
            sb.setProgress(pct);
        }
    }

    private void setZuneBrightnessPercent(int pct) {
        mZuneBrightnessVal = Math.max(0, Math.min(100, pct));
        setSystemMediaVolumePercent(mZuneBrightnessVal);
        refreshZuneBrightnessViews();
    }

    private void refreshZuneBrightnessViews() {
        mZuneBrightnessVal = getSystemMediaVolumePercent();
        String pctStr = mZuneBrightnessVal + "%";
        if (mTxtZuneBrightSub != null) mTxtZuneBrightSub.setText(pctStr);
        if (mTxtZuneBrightBig != null) mTxtZuneBrightBig.setText(pctStr);
        if (mTxtZuneSetBrightnessChip != null) mTxtZuneSetBrightnessChip.setText(pctStr);
        if (mSeekZuneBrightness != null && mSeekZuneBrightness.getProgress() != mZuneBrightnessVal) {
            mSeekZuneBrightness.setProgress(mZuneBrightnessVal);
        }
    }

    private void renderZunePlaylists() {
        if (mPlaybackStats != null && mRepository != null && mTxtZunePlLikedCount != null) {
            int favCount = mPlaybackStats.orderedTracks(mRepository.getMasterTracks(), true, 0).size();
            mTxtZunePlLikedCount.setText(favCount + (favCount == 1 ? " TRACK" : " TRACKS"));
        }
        List<CustomPlaylistStore.Playlist> customList = (mCustomPlaylistStore != null)
                ? mCustomPlaylistStore.getPlaylists() : Collections.<CustomPlaylistStore.Playlist>emptyList();
        int maxFocus = 1 + customList.size();
        if (mZunePlaylistsFocus > maxFocus) mZunePlaylistsFocus = Math.max(0, maxFocus);

        if (mCardZunePlLiked != null) {
            boolean selLiked = (mZunePlaylistsFocus == 0);
            mCardZunePlLiked.setBackgroundResource(selLiked ? R.drawable.bg_zune_eq_preset_focused : R.drawable.bg_zune_card_surface);
            if (mTxtZunePlLikedTitle != null) mTxtZunePlLikedTitle.setTextColor(selLiked ? 0xFF00F0FF : 0xFFFFFFFF);
        }
        if (mCardZunePlCreate != null) {
            boolean selCreate = (mZunePlaylistsFocus == 1);
            mCardZunePlCreate.setBackgroundResource(selCreate ? R.drawable.bg_zune_eq_preset_focused : R.drawable.bg_zune_card_surface);
        }

        if (mLayoutZuneCustomPlaylists != null) {
            mLayoutZuneCustomPlaylists.removeAllViews();
            for (int i = 0; i < customList.size(); i++) {
                final int focusIdx = 2 + i;
                final CustomPlaylistStore.Playlist pl = customList.get(i);
                final boolean sel = (mZunePlaylistsFocus == focusIdx);

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                row.setPadding(dp(8), dp(6), dp(8), dp(6));
                row.setBackgroundResource(sel ? R.drawable.bg_zune_eq_preset_focused : R.drawable.bg_zune_card_surface);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(44));
                rlp.topMargin = dp(6);
                mLayoutZuneCustomPlaylists.addView(row, rlp);

                TextView badge = new TextView(this);
                String initial = (pl.name != null && !pl.name.isEmpty()) ? pl.name.substring(0, 1).toUpperCase(java.util.Locale.US) : "P";
                badge.setText(initial);
                badge.setTextColor(0xFFFFFFFF);
                badge.setTextSize(11f);
                badge.setTypeface(Typeface.DEFAULT_BOLD);
                badge.setGravity(android.view.Gravity.CENTER);
                badge.setBackgroundResource(R.drawable.bg_zune_heart_tile);
                row.addView(badge, new LinearLayout.LayoutParams(dp(24), dp(24)));

                TextView title = new TextView(this);
                title.setText(pl.name);
                title.setTextColor(sel ? 0xFF00F0FF : 0xFFFFFFFF);
                title.setTextSize(11.5f);
                title.setTypeface(mZuneFontRubik != null ? mZuneFontRubik : Typeface.DEFAULT_BOLD, Typeface.BOLD);
                title.setSingleLine(true);
                title.setEllipsize(android.text.TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                tlp.leftMargin = dp(8);
                row.addView(title, tlp);

                TextView count = new TextView(this);
                count.setText(pl.trackPaths.size() + " TRACKS");
                count.setTextColor(0xFFFF2A6D);
                count.setTextSize(7.5f);
                count.setTypeface(mZuneFontRubik != null ? mZuneFontRubik : Typeface.DEFAULT_BOLD, Typeface.BOLD);
                row.addView(count);

                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        mZunePlaylistsFocus = focusIdx;
                        renderZunePlaylists();
                        openZunePlaylistDetail(pl.id);
                    }
                });
            }
        }

        // Update right preview column for focused playlist
        if (mZunePlaylistsFocus == 0) {
            int favCount = (mPlaybackStats != null && mRepository != null)
                    ? mPlaybackStats.orderedTracks(mRepository.getMasterTracks(), true, 0).size() : 0;
            if (mBoxZunePlPreviewArt != null) mBoxZunePlPreviewArt.setBackgroundResource(R.drawable.bg_zune_heart_tile);
            if (mTxtZunePlPreviewGlyph != null) {
                mTxtZunePlPreviewGlyph.setText("♥");
                mTxtZunePlPreviewGlyph.setTextColor(0xFF00D2FF);
            }
            if (mTxtZunePlPreviewTitle != null) mTxtZunePlPreviewTitle.setText("Liked Music");
            if (mTxtZunePlPreviewSub != null) mTxtZunePlPreviewSub.setText(favCount + " favorite tracks");
        } else if (mZunePlaylistsFocus == 1) {
            if (mBoxZunePlPreviewArt != null) mBoxZunePlPreviewArt.setBackgroundResource(R.drawable.bg_zune_dashed_box);
            if (mTxtZunePlPreviewGlyph != null) {
                mTxtZunePlPreviewGlyph.setText("+");
                mTxtZunePlPreviewGlyph.setTextColor(0xFF00F0FF);
            }
            if (mTxtZunePlPreviewTitle != null) mTxtZunePlPreviewTitle.setText("Create Playlist");
            if (mTxtZunePlPreviewSub != null) mTxtZunePlPreviewSub.setText("Curate custom music list");
        } else {
            int cIdx = mZunePlaylistsFocus - 2;
            if (cIdx >= 0 && cIdx < customList.size()) {
                CustomPlaylistStore.Playlist pl = customList.get(cIdx);
                if (mBoxZunePlPreviewArt != null) mBoxZunePlPreviewArt.setBackgroundResource(R.drawable.bg_zune_heart_tile);
                if (mTxtZunePlPreviewGlyph != null) {
                    String initial = (pl.name != null && !pl.name.isEmpty()) ? pl.name.substring(0, 1).toUpperCase(java.util.Locale.US) : "P";
                    mTxtZunePlPreviewGlyph.setText(initial);
                    mTxtZunePlPreviewGlyph.setTextColor(0xFFFFFFFF);
                }
                if (mTxtZunePlPreviewTitle != null) mTxtZunePlPreviewTitle.setText(pl.name);
                if (mTxtZunePlPreviewSub != null) mTxtZunePlPreviewSub.setText(pl.trackPaths.size() + " tracks • Tap to open");
            }
        }
        if (mScrollZunePlaylists != null) {
            int scrollTarget = 0;
            if (mZunePlaylistsFocus == 1 && mCardZunePlCreate != null) {
                scrollTarget = Math.max(0, mCardZunePlCreate.getTop() - dp(30));
            } else if (mZunePlaylistsFocus >= 2 && mLayoutZuneCustomPlaylists != null) {
                scrollTarget = Math.max(0, mLayoutZuneCustomPlaylists.getTop() + (mZunePlaylistsFocus - 2) * dp(50) - dp(40));
            }
            mScrollZunePlaylists.smoothScrollTo(0, scrollTarget);
        }
    }

    private void openZunePlaylistDetail(String playlistId) {
        mZuneActivePlaylistId = playlistId != null ? playlistId : "liked-music";
        List<Track> resolvedTracks = new ArrayList<Track>();
        String title = "Liked Music";
        boolean isSystem = "liked-music".equals(mZuneActivePlaylistId);

        if (isSystem) {
            if (mPlaybackStats != null && mRepository != null) {
                resolvedTracks.addAll(mPlaybackStats.orderedTracks(mRepository.getMasterTracks(), true, 0));
            }
            if (mTxtZunePlDetailGlyph != null) {
                mTxtZunePlDetailGlyph.setText("♥");
                mTxtZunePlDetailGlyph.setTextColor(0xFF00D2FF);
            }
        } else if (mCustomPlaylistStore != null && mRepository != null) {
            List<CustomPlaylistStore.Playlist> pls = mCustomPlaylistStore.getPlaylists();
            List<Track> master = mRepository.getMasterTracks();
            for (CustomPlaylistStore.Playlist pl : pls) {
                if (mZuneActivePlaylistId.equals(pl.id)) {
                    title = pl.name;
                    if (master != null) {
                        for (String p : pl.trackPaths) {
                            int idx = mRepository.findTrackIndex(master, p);
                            if (idx >= 0) resolvedTracks.add(master.get(idx));
                        }
                    }
                    break;
                }
            }
            if (mTxtZunePlDetailGlyph != null) {
                mTxtZunePlDetailGlyph.setText(title.isEmpty() ? "P" : title.substring(0, 1).toUpperCase(java.util.Locale.US));
                mTxtZunePlDetailGlyph.setTextColor(0xFFFFFFFF);
            }
        }

        if (mTxtZunePlDetailTitle != null) mTxtZunePlDetailTitle.setText(title);
        if (mTxtZunePlDetailSub != null) {
            mTxtZunePlDetailSub.setText(resolvedTracks.size() + (resolvedTracks.size() == 1 ? " track in playlist" : " tracks in playlist"));
        }
        if (mBtnZunePlDelete != null) {
            mBtnZunePlDelete.setVisibility(isSystem ? View.GONE : View.VISIBLE);
        }
        mZunePlDetailFocus = 0;
        if (mZunePlDetailAdapter != null) {
            mZunePlDetailAdapter.setTracks(resolvedTracks);
            mZunePlDetailAdapter.setFocusedIndex(0);
        }
        showZunePage(14);
    }

    private void showZuneAddSongsToPlaylistDialog(final String playlistId) {
        if (mRepository == null || mRepository.getMasterTracks() == null) return;
        final List<Track> master = mRepository.getMasterTracks();
        final boolean isSystem = "liked-music".equals(playlistId);

        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF14161D);
        root.setPadding(dp(14), dp(14), dp(14), dp(12));

        TextView heading = new TextView(this);
        heading.setText("Add Songs");
        heading.setTextColor(0xFFFFFFFF);
        heading.setTextSize(15f);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(heading);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(8), 0, dp(6));

        int limit = Math.min(master.size(), 80);
        for (int i = 0; i < limit; i++) {
            final Track t = master.get(i);
            if (t == null || t.getPath() == null) continue;
            final TextView row = new TextView(this);
            row.setText("+ " + t.getTitle() + "  •  " + t.getArtist());
            row.setTextColor(0xFFFFFFFF);
            row.setTextSize(11f);
            row.setSingleLine(true);
            row.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.setBackgroundResource(R.drawable.bg_zune_card_surface);
            row.setPadding(dp(10), dp(8), dp(10), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(4);
            list.addView(row, lp);

            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (isSystem) {
                        if (mPlaybackStats != null && !mPlaybackStats.isFavorite(t.getPath())) {
                            mPlaybackStats.toggleFavorite(t.getPath());
                        }
                    } else if (mCustomPlaylistStore != null) {
                        mCustomPlaylistStore.addTrack(playlistId, t.getPath());
                    }
                    row.setText("✓ " + t.getTitle());
                    row.setTextColor(0xFF00F0FF);
                    openZunePlaylistDetail(playlistId);
                    renderZunePlaylists();
                    renderCustomPlaylists();
                }
            });
        }
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(200)));

        TextView okBtn = new TextView(this);
        okBtn.setText("Done");
        okBtn.setTextColor(0xFF0A0A0C);
        okBtn.setTextSize(11f);
        okBtn.setTypeface(Typeface.DEFAULT_BOLD);
        okBtn.setGravity(android.view.Gravity.CENTER);
        okBtn.setBackgroundResource(R.drawable.bg_zune_pink_pill);
        okBtn.setPadding(dp(18), dp(7), dp(18), dp(7));
        okBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        LinearLayout.LayoutParams okLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(30));
        okLp.gravity = android.view.Gravity.LEFT;
        okLp.topMargin = dp(8);
        root.addView(okBtn, okLp);

        dialog.setContentView(root);
        applyZuneTypographyTree(root);
        dialog.setOnKeyListener(new android.content.DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(android.content.DialogInterface d, int keyCode, KeyEvent event) {
                if (QwertyRotaryDecoder.isBackOrDeleteKey(event)) {
                    if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                        dialog.dismiss();
                    }
                    return true;
                }
                return false;
            }
        });
        android.view.Window w = dialog.getWindow();
        if (w != null) {
            w.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.88f),
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private void updateZuneFocusHighlights() {
        for (int i = 0; i < 4; i++) {
            boolean sel = (i == mZuneMusicFocus);
            if (mZuneMusicRows[i] != null) {
                mZuneMusicRows[i].setBackgroundResource(sel ? R.drawable.bg_zune_focus_row : 0);
            }
            if (mZuneMusicTris[i] != null) mZuneMusicTris[i].setVisibility(sel ? View.VISIBLE : View.INVISIBLE);
            if (mZuneMusicLbls[i] != null) mZuneMusicLbls[i].setTextColor(sel ? 0xFFFFFFFF : 0xA6FFFFFF);
        }
        for (int i = 0; i < 3; i++) {
            boolean sel = (i == mZunePhotosFocus);
            if (mZunePhotosRows[i] != null) {
                mZunePhotosRows[i].setBackgroundResource(sel ? R.drawable.bg_zune_focus_row : 0);
            }
            if (mZunePhotosTris[i] != null) mZunePhotosTris[i].setVisibility(sel ? View.VISIBLE : View.INVISIBLE);
            if (mZunePhotosLbls[i] != null) mZunePhotosLbls[i].setTextColor(sel ? 0xFFFFFFFF : 0xA6FFFFFF);
        }
        for (int i = 0; i < 7; i++) {
            boolean sel = (i == mZuneSettingsFocus);
            if (mZuneSettingsRows[i] != null) {
                mZuneSettingsRows[i].setBackgroundResource(sel ? R.drawable.bg_zune_focus_row : 0);
            }
            if (mZuneSettingsTris[i] != null) mZuneSettingsTris[i].setVisibility(sel ? View.VISIBLE : View.INVISIBLE);
            if (mZuneSettingsLbls[i] != null) mZuneSettingsLbls[i].setTextColor(sel ? 0xFFFFFFFF : 0xA6FFFFFF);
        }
        if (mScrollZuneSettings != null && mZuneSettingsFocus >= 0 && mZuneSettingsFocus < 7) {
            View activeSetRow = mZuneSettingsRows[mZuneSettingsFocus];
            if (activeSetRow != null) {
                mScrollZuneSettings.smoothScrollTo(0, Math.max(0, activeSetRow.getTop() - dp(80)));
            }
        }
        if (mBtnZuneStorageBrowse != null) {
            mBtnZuneStorageBrowse.setBackgroundResource(mZuneStorageFocus == 0 ? R.drawable.bg_zune_active_skin_card : R.drawable.bg_zune_card_surface);
        }
        if (mBtnZuneStorageRescan != null) {
            mBtnZuneStorageRescan.setBackgroundResource(mZuneStorageFocus == 1 ? R.drawable.bg_zune_active_skin_card : R.drawable.bg_zune_card_surface);
        }
        if (mTxtZuneStorageTri0 != null) mTxtZuneStorageTri0.setVisibility(mZuneStorageFocus == 0 ? View.VISIBLE : View.INVISIBLE);
        if (mTxtZuneStorageTri1 != null) mTxtZuneStorageTri1.setVisibility(mZuneStorageFocus == 1 ? View.VISIBLE : View.INVISIBLE);
        if (mBtnZuneStorageDone != null) {
            mBtnZuneStorageDone.setBackgroundResource(mZuneStorageFocus == 2 ? R.drawable.bg_zune_cyan_pill : R.drawable.bg_zune_pink_pill);
        }
        if (mCardZuneSupportQris != null) {
            mCardZuneSupportQris.setBackgroundResource(mZuneSupportFocus == 0 ? R.drawable.bg_zune_eq_preset_focused : 0);
        }
        if (mBtnZuneSociabuzz != null) {
            mBtnZuneSociabuzz.setBackgroundResource(mZuneSupportFocus == 1 ? R.drawable.bg_zune_cyan_pill : R.drawable.bg_zune_pink_pill);
        }
        if (mBtnZuneSupportBack != null) {
            mBtnZuneSupportBack.setBackgroundResource(mZuneSupportFocus == 2 ? R.drawable.bg_zune_cyan_pill : R.drawable.bg_zune_pink_pill);
        }
    }

    private void handleZuneRotaryStep(int step) {
        if (mFlipperZuneMain == null) return;
        int page = mFlipperZuneMain.getDisplayedChild();
        int dir = step > 0 ? 1 : -1;

        if (page == 0) {
            int next = mZuneMusicFocus + dir;
            if (next < 0) {
                mZuneMusicFocus = 0;
            } else if (next > 3) {
                mZunePhotosFocus = 0;
                showZunePage(1);
            } else {
                mZuneMusicFocus = next;
                updateZuneFocusHighlights();
            }
        } else if (page == 1) {
            int next = mZunePhotosFocus + dir;
            if (next < 0) {
                mZuneMusicFocus = 3;
                showZunePage(0);
            } else if (next > 2) {
                mZuneSettingsFocus = 0;
                showZunePage(2);
            } else {
                mZunePhotosFocus = next;
                updateZuneFocusHighlights();
            }
        } else if (page == 2) {
            int next = mZuneSettingsFocus + dir;
            if (next == 1) next += (dir >= 0 ? 1 : -1);
            if (next < 0) {
                mZunePhotosFocus = 2;
                showZunePage(1);
            } else if (next > 6) {
                mZunePlaylistsFocus = 0;
                showZunePage(3);
            } else {
                mZuneSettingsFocus = next;
                updateZuneFocusHighlights();
            }
        } else if (page == 3) {
            int customCount = (mCustomPlaylistStore != null) ? mCustomPlaylistStore.getPlaylists().size() : 0;
            int maxIdx = 1 + customCount;
            int next = mZunePlaylistsFocus + dir;
            if (next < 0) {
                mZuneSettingsFocus = 6;
                showZunePage(2);
            } else if (next <= maxIdx) {
                mZunePlaylistsFocus = next;
                renderZunePlaylists();
            }
        } else if (page == 5) {
            mZuneSupportFocus = Math.max(0, Math.min(2, mZuneSupportFocus + dir));
            updateZuneFocusHighlights();
        } else if (page == 8) {
            if (mViewZuneWallCoverflow != null) {
                mViewZuneWallCoverflow.scrollBySteps(dir);
            }
        } else if (page == 6) {
            int next = Math.max(0, Math.min(2, mZuneSkinFocus + dir));
            if (next == 0) updateZuneSkinSelection(ThemeUtils.SKIN_DEFAULT);
            else if (next == 1) updateZuneSkinSelection(ThemeUtils.SKIN_ZUNE_3D);
            else updateZuneSkinSelection(ThemeUtils.SKIN_TURNTABLE_AIR);
        } else if (page == 10) {
            mZuneStorageFocus = Math.max(0, Math.min(2, mZuneStorageFocus + dir));
            updateZuneFocusHighlights();
        } else if (page == 4) {
            if (mIsBound && mService != null) {
                long dur = mService.getDuration();
                if (dur > 0L) {
                    long target = Math.max(0L, Math.min(dur, mService.getCurrentPosition() + dir * 3000L));
                    mService.seekTo(target);
                    updateProgress(target, dur);
                }
            }
        } else if (page == 11) {
            setZuneBrightnessPercent(mZuneBrightnessVal + dir * 4);
        } else if (page == 14 && mListZunePlDetailTracks != null && mZunePlDetailAdapter != null) {
            int count = mZunePlDetailAdapter.getCount();
            if (count > 0) {
                mZunePlDetailFocus = Math.max(0, Math.min(count - 1, mZunePlDetailFocus + dir));
                mZunePlDetailAdapter.setFocusedIndex(mZunePlDetailFocus);
                mListZunePlDetailTracks.smoothScrollToPosition(mZunePlDetailFocus);
            }
        } else if (page == 7 && mListZuneLyrics != null) {
            mListZuneLyrics.smoothScrollBy(dir * dp(31), 120);
        }
    }

    private void handleZuneHorizontalStep(int dir) {
        if (mFlipperZuneMain == null) return;
        int curPage = mFlipperZuneMain.getDisplayedChild();
        boolean isRight = dir > 0;
        if (curPage == 8 && mViewZuneWallCoverflow != null) {
            mViewZuneWallCoverflow.scrollBySteps(isRight ? 1 : -1);
        } else if (curPage == 11) {
            setZuneBrightnessPercent(mZuneBrightnessVal + (isRight ? 5 : -5));
        } else if (curPage == 4) {
            if (isRight) playZuneNextTrack(false);
            else playZunePreviousTrack();
        } else if (curPage >= 0 && curPage <= 3) {
            showZunePage((curPage + (isRight ? 1 : 3)) % 4);
        }
    }

    private void handleZuneSelect() {
        if (mFlipperZuneMain == null) return;
        int page = mFlipperZuneMain.getDisplayedChild();
        if (page == 0) {
            if (mZuneMusicFocus == 0) {
                if (isZuneAlbumWallLocked()) return;
                showZunePage(8);
            } else if (mZuneMusicFocus == 1) {
                if (isZuneLibraryScanning()) return;
                playZuneCurrentAlbumOrAll();
            } else if (mZuneMusicFocus == 2) {
                if (isZuneLibraryScanning()) return;
                shuffleZuneLibrary();
            } else {
                mZuneReturnPage = 0;
                showZunePage(4);
            }
        } else if (page == 1) {
            if (mZunePhotosFocus == 0) showZunePhotoGalleryDialog();
            else if (mZunePhotosFocus == 1) launchZunePhotoPicker();
            else toggleZuneWallpaperMode();
        } else if (page == 2) {
            openZuneSettingsItem(mZuneSettingsFocus);
        } else if (page == 3) {
            if (mZunePlaylistsFocus == 0) {
                openZunePlaylistDetail("liked-music");
            } else if (mZunePlaylistsFocus == 1) {
                showCreatePlaylistDialog(null);
            } else if (mCustomPlaylistStore != null) {
                List<CustomPlaylistStore.Playlist> pls = mCustomPlaylistStore.getPlaylists();
                int idx = mZunePlaylistsFocus - 2;
                if (idx >= 0 && idx < pls.size()) {
                    openZunePlaylistDetail(pls.get(idx).id);
                }
            }
        } else if (page == 4) {
            if (mIsBound && mService != null) mService.togglePlayPause();
        } else if (page == 5) {
            if (mZuneSupportFocus == 0) {
                QrisLightboxHelper.show(MainActivity.this);
            } else if (mZuneSupportFocus == 1) {
                if (mBtnZuneSociabuzz != null) mBtnZuneSociabuzz.performClick();
            } else {
                showZunePage(2);
            }
        } else if (page == 6) {
            if (!mZuneSelectedSkin.equals(mActivePlayerSkin)) {
                switchSkinCleanly(mZuneSelectedSkin, true);
            } else {
                showZunePage(2);
            }
        } else if (page == 8) {
            if (mViewZuneWallCoverflow != null) {
                playZuneAlbumAtIndex(mViewZuneWallCoverflow.getCurrentIndex());
            }
        } else if (page == 10) {
            if (mZuneStorageFocus == 0) {
                promptSelectFolder();
            } else if (mZuneStorageFocus == 1) {
                invalidateZuneAlbumWallForScan();
                mZuneWasScanning = true;
                if (mRepository != null) mRepository.rescanFolderAsync();
                refreshZuneStorageViews();
                updateZuneScanBanner();
                showZuneToast("Rescanning music library...");
            } else {
                showZunePage(2);
            }
        } else if (page == 11 || page == 12 || page == 13) {
            showZunePage(2);
        } else if (page == 14) {
            List<Track> list = mZunePlDetailAdapter != null ? mZunePlDetailAdapter.getTracks() : null;
            if (list != null && !list.isEmpty() && mIsBound && mService != null) {
                int playIdx = Math.max(0, Math.min(list.size() - 1, mZunePlDetailFocus));
                mService.setPlaylist(list, playIdx);
                mZuneReturnPage = 14;
                showZunePage(4);
            } else {
                showZunePage(3);
            }
        }
    }

    private boolean handleZuneBack() {
        if (mFlipperZuneMain == null) return false;
        int cur = mFlipperZuneMain.getDisplayedChild();
        if (cur == 7) {
            showZunePage(4);
            return true;
        }
        if (cur == 4) {
            showZunePage(mZuneReturnPage == 8 || mZuneReturnPage == 14 ? mZuneReturnPage : 0);
            return true;
        }
        if (cur == 8) {
            showZunePage(0);
            return true;
        }
        if (cur == 14) {
            showZunePage(3);
            return true;
        }
        if (cur == 5 || cur == 6 || cur == 9 || cur == 10 || cur == 11 || cur == 12 || cur == 13) {
            showZunePage(2);
            return true;
        }
        if (cur != 0) {
            showZunePage(0);
            return true;
        }
        return false;
    }

    private final class ZuneInlineLyricsAdapter extends BaseAdapter {
        private List<LyricLine> mLines = Collections.emptyList();
        private int mActiveIdx = -1;

        public void setLyrics(List<LyricLine> lines) {
            mLines = (lines != null) ? lines : Collections.<LyricLine>emptyList();
            notifyDataSetChanged();
        }

        public void setActiveIndex(int idx) {
            if (mActiveIdx != idx) {
                mActiveIdx = idx;
                notifyDataSetChanged();
            }
        }

        public LyricLine getLine(int pos) {
            return (pos >= 0 && pos < mLines.size()) ? mLines.get(pos) : null;
        }

        @Override public int getCount() { return mLines.size(); }
        @Override public Object getItem(int position) { return mLines.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            TextView tv;
            if (convertView instanceof TextView) {
                tv = (TextView) convertView;
            } else {
                tv = new TextView(MainActivity.this);
                tv.setPadding(dp(2), dp(3), dp(2), dp(3));
            }
            LyricLine line = mLines.get(position);
            tv.setText(line != null ? line.getText() : "");
            boolean active = (position == mActiveIdx);
            if (active) {
                tv.setTextColor(0xFFFFFFFF);
                tv.setTextSize(11.5f);
                tv.setTypeface(mZuneFontRubik != null ? mZuneFontRubik : Typeface.DEFAULT_BOLD, Typeface.BOLD);
                tv.setShadowLayer(6f, 0f, 0f, 0x8000F0FF);
            } else {
                tv.setTextColor(0x6BFFFFFF);
                tv.setTextSize(9.5f);
                tv.setTypeface(mZuneFontRubik != null ? mZuneFontRubik : Typeface.DEFAULT, Typeface.NORMAL);
                tv.setShadowLayer(0f, 0f, 0f, 0);
            }
            return tv;
        }
    }

    private final class ZunePlaylistTracksAdapter extends BaseAdapter {
        private List<Track> mTracks = Collections.emptyList();
        private int mFocusedIndex = 0;

        public void setTracks(List<Track> tracks) {
            mTracks = (tracks != null) ? tracks : Collections.<Track>emptyList();
            if (mFocusedIndex >= mTracks.size()) mFocusedIndex = 0;
            notifyDataSetChanged();
        }

        public void setFocusedIndex(int idx) {
            int clamped = mTracks.isEmpty() ? 0 : Math.max(0, Math.min(mTracks.size() - 1, idx));
            if (clamped != mFocusedIndex) {
                mFocusedIndex = clamped;
                notifyDataSetChanged();
            }
        }

        public List<Track> getTracks() {
            return mTracks;
        }

        @Override public int getCount() { return mTracks.size(); }
        @Override public Object getItem(int position) { return mTracks.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout row;
            TextView numView;
            TextView titleView;
            TextView durView;
            if (convertView instanceof LinearLayout && convertView.getTag() instanceof TextView[]) {
                row = (LinearLayout) convertView;
                TextView[] views = (TextView[]) convertView.getTag();
                numView = views[0];
                titleView = views[1];
                durView = views[2];
            } else {
                row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                row.setBackgroundResource(R.drawable.bg_zune_card_surface);
                row.setPadding(dp(10), dp(7), dp(10), dp(7));

                numView = new TextView(MainActivity.this);
                numView.setTextSize(9.5f);
                numView.setTypeface(Typeface.DEFAULT_BOLD);
                row.addView(numView, new LinearLayout.LayoutParams(dp(20), LinearLayout.LayoutParams.WRAP_CONTENT));

                titleView = new TextView(MainActivity.this);
                titleView.setTextSize(10.5f);
                titleView.setTypeface(mZuneFontRubik != null ? mZuneFontRubik : Typeface.DEFAULT_BOLD, Typeface.BOLD);
                titleView.setSingleLine(true);
                titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
                row.addView(titleView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                durView = new TextView(MainActivity.this);
                durView.setTextColor(0x88FFFFFF);
                durView.setTextSize(9f);
                if (mZuneFontRubik != null) durView.setTypeface(mZuneFontRubik, Typeface.NORMAL);
                row.addView(durView);

                row.setTag(new TextView[] { numView, titleView, durView });
            }
            Track t = mTracks.get(position);
            boolean isCur = (mCurrentTrack != null && t.getPath() != null && t.getPath().equals(mCurrentTrack.getPath()));
            boolean isFocused = (position == mFocusedIndex);
            row.setBackgroundResource(isFocused ? R.drawable.bg_zune_active_skin_card : R.drawable.bg_zune_card_surface);
            if (isCur) {
                numView.setText("▶");
                numView.setTextColor(0xFFFF2A6D);
            } else if (isFocused) {
                numView.setText("▶");
                numView.setTextColor(0xFF00F0FF);
            } else {
                numView.setText(String.valueOf(position + 1));
                numView.setTextColor(0x88FFFFFF);
            }
            titleView.setText(t.getTitle() + " • " + t.getArtist());
            titleView.setTextColor((isCur || isFocused) ? 0xFF00F0FF : 0xFFFFFFFF);
            durView.setText(TimeUtils.formatDuration(t.getDuration()));
            return row;
        }
    }

    private void setRetroTextColor(int viewId, int color) {
        View view = findViewById(viewId);
        if (view instanceof TextView) ((TextView) view).setTextColor(color);
    }

    private void setRetroStroke(int viewId, int color, int widthDp) {
        View view = findViewById(viewId);
        if (view == null || !(view.getBackground() instanceof android.graphics.drawable.GradientDrawable)) return;
        android.graphics.drawable.GradientDrawable shape =
                (android.graphics.drawable.GradientDrawable) view.getBackground().mutate();
        int width = (int) (widthDp * getResources().getDisplayMetrics().density + 0.5f);
        shape.setStroke(Math.max(1, width), color);
        view.setBackgroundDrawable(shape);
    }

    private void setRetroBoxStyle(int viewId, int fillColor, int strokeColor, int widthDp) {
        View view = findViewById(viewId);
        if (view == null || !(view.getBackground() instanceof android.graphics.drawable.GradientDrawable)) return;
        android.graphics.drawable.GradientDrawable shape =
                (android.graphics.drawable.GradientDrawable) view.getBackground().mutate();
        int width = (int) (widthDp * getResources().getDisplayMetrics().density + 0.5f);
        shape.setColor(fillColor);
        shape.setStroke(Math.max(1, width), strokeColor);
        view.setBackgroundDrawable(shape);
    }

    private static void setSquareLayoutSize(View view, int sizePx) {
        if (view == null) return;
        android.view.ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp != null && (lp.width != sizePx || lp.height != sizePx)) {
            lp.width = sizePx;
            lp.height = sizePx;
            view.setLayoutParams(lp);
        }
    }

    private void updateFullTouchPortraitLayouts(int usableW, int usableH) {
        if (usableW <= 0 || usableH <= 0) return;
        mLastRootW = usableW;
        mLastRootH = usableH;
        float aspect = (float) usableH / (float) usableW;
        mIsFullTouchPortrait = (aspect > 1.25f);

        // 1. Zune 3D: virtual rotary wheel dock ONLY in full-touch portrait (aspect > 1.25f)
        if (mLayoutZuneVirtualWheelDock != null) {
            int wantVis = mIsFullTouchPortrait ? View.VISIBLE : View.GONE;
            if (mLayoutZuneVirtualWheelDock.getVisibility() != wantVis) {
                mLayoutZuneVirtualWheelDock.setVisibility(wantVis);
            }
        }
        // Hide redundant lower-left pink OK button in Zune Skins when virtual wheel OK is visible
        if (mBtnZuneSkinsOk != null) {
            int okVis = mIsFullTouchPortrait ? View.GONE : View.VISIBLE;
            if (mBtnZuneSkinsOk.getVisibility() != okVis) {
                mBtnZuneSkinsOk.setVisibility(okVis);
            }
        }
        // Comfortable vertical height for Zune Skins rows in portrait only
        int zuneSkinRowH = dp(mIsFullTouchPortrait ? 54 : 44);
        int[] zuneSkinIds = new int[] {
                R.id.btn_zune_skin_default,
                R.id.btn_zune_skin_zune,
                R.id.btn_zune_skin_turntable
        };
        for (int i = 0; i < zuneSkinIds.length; i++) {
            View row = findViewById(zuneSkinIds[i]);
            if (row != null && row.getLayoutParams() != null && row.getLayoutParams().height != zuneSkinRowH) {
                row.getLayoutParams().height = zuneSkinRowH;
                row.requestLayout();
            }
        }

        // 2. Turntable Air: strictly gated portrait refinements
        if (mTrackAdapter != null) {
            mTrackAdapter.setFullTouchPortrait(mIsFullTouchPortrait);
        }
        if (mCarouselTaCards != null) {
            mCarouselTaCards.setFullTouchPortrait(mIsFullTouchPortrait);
        }
        if (mLayoutTaMiniPlayer != null && mLayoutTaMiniPlayer.getLayoutParams() != null) {
            int miniH = dp(mIsFullTouchPortrait ? 68 : 48);
            if (mLayoutTaMiniPlayer.getLayoutParams().height != miniH) {
                mLayoutTaMiniPlayer.getLayoutParams().height = miniH;
                mLayoutTaMiniPlayer.requestLayout();
            }
        }
        // Portrait: lock Market card to 720x720 compact ratio & fill remaining space with scrollable multi-line lyrics
        if (mCardTaMarketMain != null
                && mCardTaMarketMain.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams mlp = (LinearLayout.LayoutParams) mCardTaMarketMain.getLayoutParams();
            int targetH = mIsFullTouchPortrait ? ViewGroup.LayoutParams.WRAP_CONTENT : 0;
            float targetW = mIsFullTouchPortrait ? 0f : 1f;
            if (mlp.height != targetH || mlp.weight != targetW) {
                mlp.height = targetH;
                mlp.weight = targetW;
                mCardTaMarketMain.setLayoutParams(mlp);
            }
        }
        if (mViewTaMarketOscilloscope != null
                && mViewTaMarketOscilloscope.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams olp = (LinearLayout.LayoutParams) mViewTaMarketOscilloscope.getLayoutParams();
            int targetH = mIsFullTouchPortrait ? dp(156) : 0;
            float targetW = mIsFullTouchPortrait ? 0f : 1f;
            if (olp.height != targetH || olp.weight != targetW) {
                olp.height = targetH;
                olp.weight = targetW;
                mViewTaMarketOscilloscope.setLayoutParams(olp);
            }
        }
        if (mLayoutTaMarketLyrics != null) {
            int lyricVis = mIsFullTouchPortrait ? View.VISIBLE : View.GONE;
            if (mLayoutTaMarketLyrics.getVisibility() != lyricVis) {
                mLayoutTaMarketLyrics.setVisibility(lyricVis);
            }
        }

        // Zune 3D: scale up upper panorama header, menu rows & preview card on fullscreen portrait only
        if (mScrollZuneHeader != null && mScrollZuneHeader.getLayoutParams() != null) {
            int hdrH = dp(mIsFullTouchPortrait ? 60 : 48);
            if (mScrollZuneHeader.getLayoutParams().height != hdrH) {
                mScrollZuneHeader.getLayoutParams().height = hdrH;
                mScrollZuneHeader.requestLayout();
            }
        }
        int zuneRowMinH = dp(mIsFullTouchPortrait ? 50 : 38);
        int zuneLblSp = mIsFullTouchPortrait ? 14 : 12;
        View[][] zuneRowGroups = new View[][] { mZuneMusicRows, mZunePhotosRows };
        TextView[][] zuneLblGroups = new TextView[][] { mZuneMusicLbls, mZunePhotosLbls };
        for (int g = 0; g < zuneRowGroups.length; g++) {
            for (int i = 0; i < zuneRowGroups[g].length; i++) {
                View r = zuneRowGroups[g][i];
                if (r != null) {
                    r.setMinimumHeight(zuneRowMinH);
                    if (mIsFullTouchPortrait) {
                        r.setPadding(r.getPaddingLeft(), dp(10), r.getPaddingRight(), dp(10));
                    }
                }
                TextView lbl = zuneLblGroups[g][i];
                if (lbl != null) {
                    lbl.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, zuneLblSp);
                }
            }
        }
        if (mCardZunePhotoPreview != null && mCardZunePhotoPreview.getLayoutParams() != null) {
            int previewW = dp(mIsFullTouchPortrait ? 168 : 136);
            if (mCardZunePhotoPreview.getLayoutParams().width != previewW) {
                mCardZunePhotoPreview.getLayoutParams().width = previewW;
                mCardZunePhotoPreview.requestLayout();
            }
            if (mImgZunePhotoPreview != null && mImgZunePhotoPreview.getParent() instanceof View) {
                View box = (View) mImgZunePhotoPreview.getParent();
                int boxS = dp(mIsFullTouchPortrait ? 164 : 134);
                if (box.getLayoutParams() != null
                        && (box.getLayoutParams().width != boxS || box.getLayoutParams().height != boxS)) {
                    box.getLayoutParams().width = boxS;
                    box.getLayoutParams().height = boxS;
                    box.requestLayout();
                }
            }
        }

        // 3. Default EdiSound Mode Home: expand Recently Played square cards on tall portrait only
        if (mHomeHeader != null) {
            int[] cardIds = new int[] { R.id.card_recent_1, R.id.card_recent_2, R.id.card_recent_3 };
            int[] imgIds = new int[] { R.id.img_recent_1, R.id.img_recent_2, R.id.img_recent_3 };
            int cardW = dp(mIsFullTouchPortrait ? 138 : 114);
            int cardH = dp(mIsFullTouchPortrait ? 176 : 124);
            int imgH = dp(mIsFullTouchPortrait ? 120 : 70);
            for (int i = 0; i < cardIds.length; i++) {
                View c = mHomeHeader.findViewById(cardIds[i]);
                if (c != null && c.getLayoutParams() != null
                        && (c.getLayoutParams().width != cardW || c.getLayoutParams().height != cardH)) {
                    c.getLayoutParams().width = cardW;
                    c.getLayoutParams().height = cardH;
                    c.requestLayout();
                }
                View im = mHomeHeader.findViewById(imgIds[i]);
                if (im != null && im.getLayoutParams() != null && im.getLayoutParams().height != imgH) {
                    im.getLayoutParams().height = imgH;
                    im.requestLayout();
                }
            }
        }

        // 4. Turntable Air Now Playing: FrostedTurntableView self-squares inside available height;
        //    keep MATCH_PARENT with centered gravity and expand transport targets + bottom thumb margin.
        if (mViewTaFrostedTurntable != null) {
            android.view.ViewGroup.LayoutParams lp = mViewTaFrostedTurntable.getLayoutParams();
            if (lp != null && (lp.width != android.view.ViewGroup.LayoutParams.MATCH_PARENT
                    || lp.height != android.view.ViewGroup.LayoutParams.MATCH_PARENT)) {
                lp.width = android.view.ViewGroup.LayoutParams.MATCH_PARENT;
                lp.height = android.view.ViewGroup.LayoutParams.MATCH_PARENT;
                mViewTaFrostedTurntable.setLayoutParams(lp);
            }
        }
        if (mBtnTaPlayPause != null) {
            int playPx = mIsFullTouchPortrait ? dp(54) : dp(42);
            setSquareLayoutSize(mBtnTaPlayPause, playPx);
            if (mBtnTaPlayPause.getParent() instanceof View) {
                View transportRow = (View) mBtnTaPlayPause.getParent();
                android.view.ViewGroup.LayoutParams trLp = transportRow.getLayoutParams();
                int rowH = mIsFullTouchPortrait ? dp(62) : dp(44);
                if (trLp != null && trLp.height != rowH) {
                    trLp.height = rowH;
                    transportRow.setLayoutParams(trLp);
                }
            }
        }
        if (mBtnTaPrev != null) {
            int skipPx = mIsFullTouchPortrait ? dp(40) : dp(34);
            setSquareLayoutSize(mBtnTaPrev, skipPx);
        }
        if (mBtnTaNext != null) {
            int skipPx = mIsFullTouchPortrait ? dp(40) : dp(34);
            setSquareLayoutSize(mBtnTaNext, skipPx);
        }
        if (mLayoutTaPlayerMeta != null && mLayoutTaPlayerMeta.getParent() instanceof View) {
            View bottomBlock = (View) mLayoutTaPlayerMeta.getParent();
            int padBottom = mIsFullTouchPortrait ? dp(22) : dp(6);
            if (bottomBlock.getPaddingBottom() != padBottom) {
                bottomBlock.setPadding(
                        bottomBlock.getPaddingLeft(),
                        bottomBlock.getPaddingTop(),
                        bottomBlock.getPaddingRight(),
                        padBottom);
            }
        }
    }

    private void applyResponsiveDefaultPlayerLayout(final int usableW, final int usableH) {
        if (usableW <= 0 || usableH <= 0 || mLayoutDefaultAuxio == null) return;
        mLastDefaultPlayerW = usableW;
        mLastDefaultPlayerH = usableH;

        boolean isCompactSquare = (usableH <= usableW * 1.25f);
        int padH = isCompactSquare ? dp(14) : dp(18);
        int padTop = isCompactSquare ? dp(2) : dp(6);
        int padBottom = isCompactSquare ? dp(12) : dp(16);
        if (mLayoutDefaultAuxio.getPaddingLeft() != padH
                || mLayoutDefaultAuxio.getPaddingTop() != padTop
                || mLayoutDefaultAuxio.getPaddingBottom() != padBottom) {
            mLayoutDefaultAuxio.setPadding(padH, padTop, padH, padBottom);
        }

        int handleH = isCompactSquare ? dp(8) : dp(12);
        int topBtnSize = isCompactSquare ? dp(30) : dp(36);
        int playCircleSize = isCompactSquare ? (usableH < dp(340) ? dp(46) : dp(50)) : dp(56);
        int playIconSize = (playCircleSize <= dp(46)) ? dp(19) : dp(22);
        int skipBtnSize = isCompactSquare ? dp(32) : dp(36);
        int sideBtnSize = isCompactSquare ? dp(30) : dp(34);
        int metaTopMargin = isCompactSquare ? dp(5) : dp(12);
        int minGapsPx = isCompactSquare ? dp(12) : dp(24);

        boolean changed = false;

        if (mBtnPlayerHandle != null) {
            android.view.ViewGroup.LayoutParams lp = mBtnPlayerHandle.getLayoutParams();
            if (lp != null && lp.height != handleH) {
                lp.height = handleH;
                mBtnPlayerHandle.setLayoutParams(lp);
                changed = true;
            }
        }
        setSquareLayoutSize(mBtnSleepTimer, topBtnSize);
        setSquareLayoutSize(mBtnPlayerLyrics, topBtnSize);
        setSquareLayoutSize(mBtnShuffle, sideBtnSize);
        setSquareLayoutSize(mBtnPrev, skipBtnSize);
        setSquareLayoutSize(mContainerPlayPause, playCircleSize);
        setSquareLayoutSize(mBtnPlayPause, playIconSize);
        setSquareLayoutSize(mBtnNext, skipBtnSize);
        setSquareLayoutSize(mBtnRepeat, sideBtnSize);

        View transportControls = mLayoutDefaultAuxio.findViewById(R.id.layout_transport_controls);
        if (transportControls != null) {
            android.view.ViewGroup.LayoutParams lp = transportControls.getLayoutParams();
            if (lp != null && lp.height != playCircleSize) {
                lp.height = playCircleSize;
                transportControls.setLayoutParams(lp);
                changed = true;
            }
        }

        View playerMeta = mLayoutDefaultAuxio.findViewById(R.id.layout_player_meta);
        if (playerMeta != null && playerMeta.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams mlp = (LinearLayout.LayoutParams) playerMeta.getLayoutParams();
            if (mlp.topMargin != metaTopMargin) {
                mlp.topMargin = metaTopMargin;
                playerMeta.setLayoutParams(mlp);
                changed = true;
            }
        }

        int contentW = Math.max(1, usableW - padH * 2);
        int wSpec = View.MeasureSpec.makeMeasureSpec(contentW, View.MeasureSpec.AT_MOST);
        int hSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);

        View topBar = mLayoutDefaultAuxio.findViewById(R.id.layout_player_top_bar);
        View seekBlock = mLayoutDefaultAuxio.findViewById(R.id.layout_player_seek);
        View bottomActions = mLayoutDefaultAuxio.findViewById(R.id.layout_bottom_actions);

        int nonArtPx = handleH + playCircleSize;
        if (topBar != null) {
            topBar.measure(wSpec, hSpec);
            nonArtPx += topBar.getMeasuredHeight();
        }
        if (playerMeta != null) {
            playerMeta.measure(wSpec, hSpec);
            nonArtPx += metaTopMargin + dp(2) + playerMeta.getMeasuredHeight();
        }
        if (seekBlock != null) {
            seekBlock.measure(wSpec, hSpec);
            nonArtPx += seekBlock.getMeasuredHeight();
        }
        if (bottomActions != null) {
            bottomActions.measure(wSpec, hSpec);
            nonArtPx += bottomActions.getMeasuredHeight();
        }

        int availableForArtPx = usableH - padTop - padBottom - nonArtPx - minGapsPx;
        int proportionalTarget = isCompactSquare
                ? (int) Math.min(usableW * 0.42f, usableH * 0.36f)
                : (int) Math.min(usableW * 0.72f, usableH * 0.44f);
        int minArtPx = isCompactSquare ? dp(72) : dp(120);
        int artPx = Math.max(minArtPx, Math.min(proportionalTarget, availableForArtPx));
        if (availableForArtPx > 0 && artPx > availableForArtPx) {
            artPx = Math.max(dp(56), availableForArtPx);
        }

        View heroArtContainer = mLayoutDefaultAuxio.findViewById(R.id.layout_hero_art_container);
        if (heroArtContainer != null) {
            android.view.ViewGroup.LayoutParams artLp = heroArtContainer.getLayoutParams();
            if (artLp != null && (artLp.width != artPx || artLp.height != artPx)) {
                artLp.width = artPx;
                artLp.height = artPx;
                heroArtContainer.setLayoutParams(artLp);
                changed = true;
            }
        }
        if (mImgPlayerArt instanceof RoundedArtworkView) {
            float density = getResources().getDisplayMetrics().density;
            float radiusDp = Math.max(10f, Math.min(20f, artPx / (density * 9.5f)));
            ((RoundedArtworkView) mImgPlayerArt).setCornerRadiusDp(radiusDp);
        }

        if (changed) {
            mLayoutDefaultAuxio.post(new Runnable() {
                @Override
                public void run() {
                    if (mLayoutDefaultAuxio != null) {
                        mLayoutDefaultAuxio.requestLayout();
                    }
                }
            });
        }
    }

    private void updateNowPlayingViews(Track track) {
        if (track == null || mTxtPlayerTitle == null) return;
        mTxtPlayerTitle.setText(track.getTitle());
        mTxtPlayerArtist.setText(track.getArtist());
        if (mTxtPlayerAlbumBadge != null) {
            String album = track.getAlbum();
            boolean showBadge = album != null && !album.trim().isEmpty() && !album.equalsIgnoreCase("Unknown Album");
            if (showBadge) {
                mTxtPlayerAlbumBadge.setText(album);
                mTxtPlayerAlbumBadge.setVisibility(View.VISIBLE);
            } else {
                mTxtPlayerAlbumBadge.setVisibility(View.GONE);
            }
            if (showBadge != mLastDefaultAlbumBadgeVisible && mLayoutDefaultAuxio != null
                    && mLayoutDefaultAuxio.getWidth() > 0 && mLayoutDefaultAuxio.getHeight() > 0) {
                mLastDefaultAlbumBadgeVisible = showBadge;
                mLastDefaultPlayerW = -1;
                mLastDefaultPlayerH = -1;
                applyResponsiveDefaultPlayerLayout(mLayoutDefaultAuxio.getWidth(), mLayoutDefaultAuxio.getHeight());
            }
        }
        if (mTxtPlayerFormatBadge != null) {
            mTxtPlayerFormatBadge.setText(track.getFormat().toUpperCase());
        }
        if (mTxtPlayerSpec != null) {
            String spec;
            if (track.isOpus()) {
                spec = "48.0kHz • 16-BIT";
            } else if (track.isFlac()) {
                spec = "44.1kHz • 24-BIT • Lossless";
            } else if (track.isWav()) {
                spec = "44.1kHz • 16-BIT • PCM";
            } else {
                spec = "44.1kHz • 320kbps";
            }
            mTxtPlayerSpec.setText(spec);
        }
        if (mTxtTotalTime != null) mTxtTotalTime.setText(TimeUtils.formatDuration(track.getDuration()));
        if (mSeekbarPlayback != null) mSeekbarPlayback.setMax((int) track.getDuration());
        if (mSeekbarLyrics != null) mSeekbarLyrics.setMax((int) track.getDuration());
    }

    private void updateRetroDeckViews(Track track) {
        if (track == null || mTxtRetroTitle == null) return;
        mTxtRetroTitle.setText(track.getTitle());
        mTxtRetroArtist.setText("ARTIST: " + track.getArtist() + (track.getAlbum() != null && !track.getAlbum().isEmpty() ? " • " + track.getAlbum() : ""));
        String spec;
        if (track.isOpus()) {
            spec = "OPUS • 48.0kHz • 16-BIT";
        } else if (track.isFlac()) {
            spec = "FLAC • 44.1kHz • 24-BIT";
        } else if (track.isWav()) {
            spec = "WAV • 44.1kHz • 16-BIT";
        } else {
            spec = track.getFormat() + " • 44.1kHz • 16-BIT";
        }
        if (mTxtRetroChipSpec != null) {
            mTxtRetroChipSpec.setText(spec);
        }
        if (mTxtRetroBadge != null) {
            mTxtRetroBadge.setText("[" + getAudioModeLabel() + "]");
        }
        long currentPos = (mService != null) ? mService.getCurrentPosition() : 0;
        long duration = track.getDuration();
        if (duration <= 0 && mService != null) {
            duration = mService.getDuration();
        }
        if (mSeekbarRetro != null) {
            mSeekbarRetro.setMax((int) duration);
            mSeekbarRetro.setProgress((int) currentPos);
        }
        if (mTxtRetroTime != null) {
            mTxtRetroTime.setText(TimeUtils.formatDuration(currentPos) + " / " + TimeUtils.formatDuration(duration));
        }
        if (mTxtRetroDigitalClock != null) {
            mTxtRetroDigitalClock.setText(TimeUtils.formatDuration(currentPos));
        }
        if (mService != null && mRetroQueueAdapter != null) {
            mRetroQueueAdapter.setTracks(mService.getPlaylist(), mService.getCurrentIndex());
        }
        if (mTxtRetroTabInfo != null && mService != null) {
            int total = mService.getPlaylist() != null ? mService.getPlaylist().size() : 0;
            int current = mService.getCurrentIndex() + 1;
            mTxtRetroTabInfo.setText("QUEUE: " + current + "/" + total);
        }
    }

    private void initLyricsViews() {
        mBtnLyricsBack = (ImageButton) findViewById(R.id.btn_lyrics_back);
        mBtnLyricsProviderPrevious = (ImageButton) findViewById(R.id.btn_lyrics_provider_previous);
        mBtnLyricsProviderNext = (ImageButton) findViewById(R.id.btn_lyrics_provider_next);
        mTxtLyricsProvider = (TextView) findViewById(R.id.txt_lyrics_provider);
        mTxtStaticLyrics = (TextView) findViewById(R.id.txt_lyrics_static);
        mTxtStaticLyricsNotice = (TextView) findViewById(R.id.txt_lyrics_static_notice);
        mScrollStaticLyrics = (android.widget.ScrollView) findViewById(R.id.scroll_static_lyrics);
        mTxtLyricsSongTitle = (TextView) findViewById(R.id.txt_lyrics_song_title);
        mListLyrics = (ListView) findViewById(R.id.list_lyrics);
        mTxtNoLyrics = (TextView) findViewById(R.id.txt_no_lyrics);
        mTxtLyricsTime = (TextView) findViewById(R.id.txt_lyrics_time);
        mSeekbarLyrics = (SeekBar) findViewById(R.id.seekbar_lyrics);
        mBtnLyricsPlayPause = (ImageButton) findViewById(R.id.btn_lyrics_play_pause);

        if (mLyricsAdapter == null) {
            mLyricsAdapter = new LyricsAdapter(this);
        }
        if (mListLyrics != null) {
            mListLyrics.setAdapter(mLyricsAdapter);
            mLyricsAdapter.attachListView(mListLyrics);
        }
        updateLyricsProviderSelector();
        View.OnClickListener providerCycleListener = new View.OnClickListener() {
            @Override public void onClick(View view) {
                mLyricsProviderIndex = (mLyricsProviderIndex + 1) % 3;
                updateLyricsProviderSelector();
                mLyricsLookupPath = null;
                if (mCurrentTrack != null) loadLyricsForTrack(mCurrentTrack);
            }
        };
        if (mBtnLyricsProviderPrevious != null) mBtnLyricsProviderPrevious.setOnClickListener(providerCycleListener);
        if (mBtnLyricsProviderNext != null) mBtnLyricsProviderNext.setOnClickListener(providerCycleListener);
        if (mTxtLyricsProvider != null) mTxtLyricsProvider.setOnClickListener(providerCycleListener);
        if (mListLyrics != null) {
            mListLyrics.post(new Runnable() {
                @Override public void run() {
                    if (mListLyrics == null) return;
                    int viewportHeight = mListLyrics.getHeight();
                    if (viewportHeight > 0) {
                        mListLyrics.setPadding(mListLyrics.getPaddingLeft(), viewportHeight / 2,
                                mListLyrics.getPaddingRight(), viewportHeight / 2);
                    }
                }
            });
            mListLyrics.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override
                public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                    LyricLine line = mLyricsAdapter.getLyric(position);
                    if (line != null) {
                        onLyricClick(line, position);
                    }
                }
            });
        }

        if (mBtnLyricsBack != null) {
            mBtnLyricsBack.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showPage(PAGE_NOW_PLAYING);
                }
            });
        }

        if (mBtnLyricsPlayPause != null) {
            mBtnLyricsPlayPause.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (mIsBound && mService != null) {
                        mService.togglePlayPause();
                    }
                }
            });
        }

        if (mSeekbarLyrics != null) {
            mSeekbarLyrics.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser && mTxtLyricsTime != null) {
                        mTxtLyricsTime.setText(TimeUtils.formatDuration(progress));
                    }
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {
                    mUserIsSeeking = true;
                }

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {
                    mUserIsSeeking = false;
                    if (mIsBound && mService != null) {
                        mService.seekTo(seekBar.getProgress());
                    }
                }
            });
        }
    }

    private void showPage(int pageIndex) {
        if (mViewFlipper != null) {
            int prev = mViewFlipper.getDisplayedChild();
            if (prev != pageIndex) {
                mViewFlipper.setDisplayedChild(pageIndex);
                View incoming = mViewFlipper.getCurrentView();
                if (pageIndex == PAGE_NOW_PLAYING || pageIndex == PAGE_LYRICS) {
                    UiMicroAnim.modalOpen(incoming);
                } else {
                    UiMicroAnim.tabSlide(incoming, pageIndex >= prev ? 1 : -1);
                }
            }
        }
        updateQuickActionColors(pageIndex == PAGE_LYRICS);
        if (pageIndex == PAGE_NOW_PLAYING) {
            updatePlayerModeStyle();
            syncWithService();
        }
    }

    @Override
    public void onDataLoaded(List<Track> tracks) {
        boolean scanningNow = (mRepository != null && mRepository.isScanning());
        updateScanIndicator();
        mTrackAdapter.setTracks(tracks);
        if (mTxtTrackCount != null) {
            mTxtTrackCount.setText(tracks.size() + " songs");
        }
        if (mLayoutEmpty != null) {
            mLayoutEmpty.setVisibility(tracks.isEmpty() ? View.VISIBLE : View.GONE);
        }
        if (mListTracks != null) {
            mListTracks.setVisibility(tracks.isEmpty() ? View.GONE : View.VISIBLE);
        }
        if (!scanningNow || tracks.size() <= 10 || (tracks.size() % 25) == 0) {
            if (mHomeSuggestedAdapter != null) {
                List<Track> master = mRepository.getMasterTracks();
                mHomeSuggestedAdapter.setTracks(Collections.<Track>emptyList(), false);
                if (mHomeCarouselAdapter != null) mHomeCarouselAdapter.setTracks(master, scanningNow);
                refreshCarouselFavorites(master);
                renderSuggestedCarousel(master);
            }
            updateHomeTabViews();
            updateFormatCounts();
        }
        if (ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin)) {
            boolean scanning = (mRepository != null && mRepository.isScanning());
            updateTaScanBanner();
            if (mTxtTaHeaderBadge != null && mFlipperTaMain != null && mFlipperTaMain.getDisplayedChild() <= 1) {
                mTxtTaHeaderBadge.setText(scanning ? ("..." + tracks.size()) : String.valueOf(tracks.size()));
            }
            if (mTxtTaLibCount != null) {
                mTxtTaLibCount.setText(scanning ? ("Scanning... " + tracks.size() + " tracks") : (tracks.size() + " tracks indexed"));
            }
            if (mTxtTaLibFolderPath != null && mRepository != null) {
                String folder = mRepository.getSavedFolder();
                if (folder != null && !folder.trim().isEmpty()) {
                    mTxtTaLibFolderPath.setText(folder);
                }
            }
            if (!scanning) {
                renderTaCardsCarousel();
            }
        }
        if (ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin)) {
            boolean scanning = (mRepository != null && mRepository.isScanning());
            if (scanning) {
                if (mZuneWallReady || mZuneWallPrewarming || !mZuneAlbumGroups.isEmpty()) {
                    invalidateZuneAlbumWallForScan();
                }
                updateZuneScanBanner();
                refreshZuneStorageViews();
            } else {
                List<Track> master = (mRepository != null) ? mRepository.getMasterTracks() : tracks;
                mCachedZuneAlbumCount = countUniqueZuneAlbums();
                if (mPlaybackStats != null) {
                    mCachedZuneFavCount = mPlaybackStats.orderedTracks(master, true, 0).size();
                }
                if (mTxtZunePlLikedCount != null) {
                    mTxtZunePlLikedCount.setText(mCachedZuneFavCount + (mCachedZuneFavCount == 1 ? " TRACK" : " TRACKS"));
                }
                refreshZuneStorageViews();
                prewarmZuneAlbumWallAsync();
                updateZuneScanBanner();
            }
        }
        if (mIsBound && mService != null && mService.getCurrentTrack() == null
                && (mRepository == null || !mRepository.isScanning())) {
            restoreLastPlayedTrackIfAvailable();
        }
    }

    private void updateScanIndicator() {
        if (mTxtSuggestedScanning == null) return;
        if (mRepository.isScanning()) {
            mTxtSuggestedScanning.setVisibility(View.VISIBLE);
            if (mScanningPulse == null) {
                mScanningPulse = new AlphaAnimation(0.4f, 1.0f);
                mScanningPulse.setDuration(700);
                mScanningPulse.setRepeatMode(Animation.REVERSE);
                mScanningPulse.setRepeatCount(Animation.INFINITE);
                mTxtSuggestedScanning.startAnimation(mScanningPulse);
            }
        } else {
            mTxtSuggestedScanning.clearAnimation();
            mTxtSuggestedScanning.setVisibility(View.GONE);
            mScanningPulse = null;
        }
    }

    public void onTrackClick(Track track, int position) {
        if (mIsBound && mService != null) {
            mService.setPlaylist(mRepository.getFilteredTracks(), position);
            showPage(PAGE_NOW_PLAYING);
        }
    }

    public void onLyricClick(LyricLine line, int position) {
        if (mIsBound && mService != null) {
            mService.seekTo(line.getTimestampMs());
        }
    }

    private void syncWithService() {
        if (mTxtTrackCount != null && mRepository != null) {
            mTxtTrackCount.setText(mRepository.getTrackCount() + " songs");
        }
        if (mIsBound && mService != null) {
            Track track = mService.getCurrentTrack();
            if (track != null) {
                onTrackChanged(track);
                long currentPos = mService.getCurrentPosition();
                long duration = mService.getDuration();
                if (duration <= 0) duration = track.getDuration();
                updateProgress(currentPos, duration);
                syncLyrics(currentPos);
            } else {
                if (mRepository == null || !mRepository.isScanning()) {
                    restoreLastPlayedTrackIfAvailable();
                }
                if (mService.getCurrentTrack() == null && mLayoutTaMiniPlayer != null) {
                    mLayoutTaMiniPlayer.setVisibility(View.GONE);
                }
            }
            updatePlaybackControls();
        }
    }

    private void restoreLastPlayedTrackIfAvailable() {
        if (mService == null || mService.getCurrentTrack() != null) return;
        String lastPath = PlaybackService.getLastPlayedTrackPath(this);
        if (lastPath == null || lastPath.trim().isEmpty()) return;

        List<Track> master = mRepository.getMasterTracks();
        if (master == null || master.isEmpty()) return;

        int index = mRepository.findTrackIndex(master, lastPath);
        if (index >= 0) {
            long lastPos = PlaybackService.getLastPlayedPosition(this);
            mService.setPlaylist(master, index, false, lastPos);
            Track track = master.get(index);
            onTrackChanged(track);
            long duration = track.getDuration();
            if (duration <= 0 && mService != null) {
                duration = mService.getDuration();
            }
            updateProgress(lastPos, duration);
            syncLyrics(lastPos);
        }
    }

    private void onTrackChanged(Track track) {
        String previousArtworkPath = mCurrentTrack == null ? null : mCurrentTrack.getPath();
        stopTrackScopedWork();
        mCurrentTrack = track;
        if (track == null) {
            stopTurntableAnimation();
            if (mTrackAdapter != null) {
                mTrackAdapter.setCurrentPlayingTrack(null);
            }
            if (mImgPlayerArt != null) {
                mImgPlayerArt.setImageResource(R.drawable.ic_cover_placeholder);
                mImgPlayerArt.setTag(null);
            }
            if (mImgMiniArt != null) {
                mImgMiniArt.setImageResource(R.drawable.ic_cover_placeholder);
                mImgMiniArt.setTag(null);
            }
            if (mImgTurntableArt != null) {
                mImgTurntableArt.setImageResource(R.drawable.ic_cover_placeholder);
            }
            if (mLayoutTaMiniPlayer != null) {
                mLayoutTaMiniPlayer.setVisibility(View.GONE);
            }
            if (mImgTaMiniArt != null) {
                mImgTaMiniArt.setImageResource(R.drawable.ic_cover_placeholder);
            }
            if (mTxtTaMiniTitle != null) {
                mTxtTaMiniTitle.setText("");
            }
            if (mTxtTaMiniArtist != null) {
                mTxtTaMiniArtist.setText("");
            }
            if (mProgressTaMini != null) {
                mProgressTaMini.setProgress(0);
            }
            if (mViewTaFrostedTurntable != null) {
                mViewTaFrostedTurntable.setArtworkBitmap(null);
                mViewTaFrostedTurntable.setTrackProgress(0f);
                mViewTaFrostedTurntable.setPlaying(false);
            }
            if (mTxtTaTitle != null) {
                mTxtTaTitle.setText("Not Playing");
            }
            if (mTxtTaArtist != null) {
                mTxtTaArtist.setText("");
            }
            if (mImgZuneArt != null) {
                mImgZuneArt.setImageResource(R.drawable.ic_cover_placeholder);
            }
            if (previousArtworkPath != null) AlbumArtHelper.getInstance(this).releaseTrackArtwork(previousArtworkPath);
            mCurrentLyrics = Collections.emptyList();
            return;
        }

        mTrackAdapter.setCurrentPlayingTrack(track);
        if (mHomeCarouselAdapter != null) mHomeCarouselAdapter.setCurrentTrack(track);
        if (mBtnQuickFav != null) mBtnQuickFav.setSelected(false);
        if (mImgQuickFav != null) mImgQuickFav.setImageResource(R.drawable.ic_fav);
        if (mBtnTurntableFav != null) {
            mBtnTurntableFav.setImageResource(R.drawable.ic_fav);
            mBtnTurntableFav.setColorFilter(getResources().getColor(R.color.turntable_text_secondary));
        }
        if (mBtnZuneFav != null) {
            mBtnZuneFav.setBackgroundResource(R.drawable.bg_zune_feature_btn);
            mBtnZuneFav.setTextColor(getResources().getColor(R.color.zune_text_secondary));
            mBtnZuneFav.setText("[FAV]");
        }
        refreshCurrentFavorite(track);

        if (!ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin)) {
            // Update Miniplayer
            if (mLayoutMiniPlayer != null) {
                mLayoutMiniPlayer.setVisibility(View.VISIBLE);
            }
            if (mTxtMiniTitle != null) {
                mTxtMiniTitle.setText(track.getTitle());
            }
            if (mTxtMiniArtist != null) {
                mTxtMiniArtist.setText(track.getArtist());
            }
            if (mTxtMiniSpec != null) {
                mTxtMiniSpec.setText("• " + track.getFormat() + " • " + getAudioModeLabel());
            }

            // Update Default Now Playing Views (SonicPlay Emerald)
            updateNowPlayingViews(track);

            // Update Retro Deck Views
            updateRetroDeckViews(track);
            updateTurntableAirViews(track);
        } else {
            updateZune3DViews(track);
        }
        updateAudioModeBadges();

        // Update Lyrics Header
        if (!ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin) && mTxtLyricsSongTitle != null) {
            mTxtLyricsSongTitle.setText(track.getTitle());
        }

        // Reset lyric line tracking
        mLastLyricLineIndex = -1;
        mLastRetroLyricLineIndex = -1;

        long currentPos = (mService != null) ? mService.getCurrentPosition() : 0;
        long duration = track.getDuration();
        if (duration <= 0 && mService != null) {
            duration = mService.getDuration();
        }
        updateProgress(currentPos, duration);
        syncLyrics(currentPos);

        // Load Album Artwork (ONLY for the 1 currently active track, loaded asynchronously)
        loadArtworkForCurrentTrack(track);

        // Load Synced Lyrics
        loadLyricsForTrack(track);

        if (!ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin)) {
            updateHomeTabViews();
        }
        updatePlaybackControls();
    }

    private void stopTrackScopedWork() {
        mHandler.removeCallbacks(mProgressRunnable);
        lyricHandler.removeCallbacksAndMessages(null);
        if (currentScrollAnimator != null) {
            currentScrollAnimator.cancel();
            currentScrollAnimator = null;
        }
        if (currentWaveAnimator != null) {
            currentWaveAnimator.cancel();
            currentWaveAnimator = null;
        }
        if (mLyricsAdapter != null) mLyricsAdapter.cancelVisibleAnimations();
        if (mLyricsTask != null) {
            mLyricsTask.cancel(true);
            mLyricsTask = null;
        }
        if (mArtworkTask != null) {
            mArtworkTask.cancel(true);
            mArtworkTask = null;
        }
        mLyricsLookupPath = null;
    }

    private String getAudioModeLabel() {
        return getString(R.string.audio_mode_direct);
    }

    private void updateAudioModeBadges() {
        boolean dspActive = false;
        String label = getString(R.string.audio_mode_direct);
        int color = Color.parseColor("#74D78A");
        if (mTxtPlayerAudioMode != null) {
            mTxtPlayerAudioMode.setText("[" + label + "]");
            mTxtPlayerAudioMode.setTextColor(dspActive ? Color.parseColor("#121212") : Color.parseColor("#74D78A"));
            mTxtPlayerAudioMode.setBackgroundResource(dspActive ? R.drawable.bg_pill_primary : R.drawable.bg_pill_secondary);
        }
        if (mTxtRetroBadge != null) {
            mTxtRetroBadge.setText("[" + label + "]");
            int badgeAccent = dspActive
                    ? ThemeUtils.getRetroSecondaryAccentColor(this)
                    : ThemeUtils.getRetroAccentColor(this);
            mTxtRetroBadge.setTextColor(badgeAccent);
        }
        if (mTxtMiniSpec != null && mCurrentTrack != null) {
            mTxtMiniSpec.setText("• " + mCurrentTrack.getFormat() + " • " + label);
            mTxtMiniSpec.setTextColor(color);
        }
    }

    private void loadZuneCachedArtwork(final Track track) {
        if (track == null || track.getPath() == null) return;
        final String trackPath = track.getPath();
        final String cachedPath = ZuneAlbumArtCache.resolveExistingCachedPath(this, track);

        if (cachedPath == null) {
            Bitmap ph = ZuneAlbumArtCache.createGeometricPlaceholder(track.getAlbum(), track.getArtist(), 360);
            if (ph != null && !ph.isRecycled()) {
                if (mImgZuneMainArt != null) mImgZuneMainArt.setImageBitmap(ph);
                if (mImgZuneCfCurrent != null) mImgZuneCfCurrent.setImageBitmap(ph);
                if (mImgZuneArt != null) mImgZuneArt.setImageBitmap(ph);
            }
            return;
        }

        Bitmap inMem = ZuneAlbumArtCache.getCachedSquareInMemory(cachedPath, 512);
        if (inMem != null && !inMem.isRecycled()) {
            if (mImgZuneMainArt != null) mImgZuneMainArt.setImageBitmap(inMem);
            if (mImgZuneCfCurrent != null) mImgZuneCfCurrent.setImageBitmap(inMem);
            if (mImgZuneArt != null) mImgZuneArt.setImageBitmap(inMem);
            return;
        }

        mZuneWallExecutor.execute(new Runnable() {
            @Override
            public void run() {
                if (mActivityDestroyed) return;
                final Bitmap decoded = ZuneAlbumArtCache.decodeCachedSquareArtwork(cachedPath, 512);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (mActivityDestroyed || mCurrentTrack == null || !trackPath.equals(mCurrentTrack.getPath())) {
                            return;
                        }
                        Bitmap target = (decoded != null && !decoded.isRecycled())
                                ? decoded
                                : ZuneAlbumArtCache.createGeometricPlaceholder(track.getAlbum(), track.getArtist(), 360);
                        if (target != null && !target.isRecycled()) {
                            if (mImgZuneMainArt != null) mImgZuneMainArt.setImageBitmap(target);
                            if (mImgZuneCfCurrent != null) mImgZuneCfCurrent.setImageBitmap(target);
                            if (mImgZuneArt != null) mImgZuneArt.setImageBitmap(target);
                        }
                    }
                });
            }
        });
    }

    private void loadArtworkForCurrentTrack(final Track track) {
        if (track == null) return;
        if (ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin)) {
            loadZuneCachedArtwork(track);
            return;
        }
        final AlbumArtHelper helper = AlbumArtHelper.getInstance(this);
        final String path = track.getPath();
        Object previousTag = (mImgPlayerArt != null) ? mImgPlayerArt.getTag() : null;
        final String previousPath = previousTag instanceof String ? (String) previousTag : null;
        boolean changedTrack = previousPath != null && !path.equals(previousPath);
        Bitmap hero = helper.getCachedArtwork(path);
        if (hero != null && hero.isRecycled()) hero = null;
        Bitmap thumbnail = helper.getCachedThumbnail(path);
        if (thumbnail != null && thumbnail.isRecycled()) thumbnail = null;
        boolean sameHeroTrack = (mImgPlayerArt != null) && path.equals(mImgPlayerArt.getTag());
        boolean sameMiniTrack = (mImgMiniArt != null) && path.equals(mImgMiniArt.getTag());

        if (mImgPlayerArt != null) mImgPlayerArt.setTag(path);
        if (mImgMiniArt != null) mImgMiniArt.setTag(path);

        if (hero != null) {
            if (mImgPlayerArt != null) {
                if (sameHeroTrack) setArtworkWithCrossfade(mImgPlayerArt, hero);
                else mImgPlayerArt.setImageBitmap(hero);
            }
            if (mImgTurntableArt != null) mImgTurntableArt.setImageBitmap(hero);
            if (mViewTaFrostedTurntable != null) mViewTaFrostedTurntable.setArtworkBitmap(hero);
        } else if (thumbnail != null) {
            if (mImgPlayerArt != null) mImgPlayerArt.setImageBitmap(thumbnail);
            if (mImgTurntableArt != null) mImgTurntableArt.setImageBitmap(thumbnail);
            if (mViewTaFrostedTurntable != null) mViewTaFrostedTurntable.setArtworkBitmap(thumbnail);
        } else if (!sameHeroTrack) {
            if (mImgPlayerArt != null) mImgPlayerArt.setImageResource(R.drawable.ic_cover_placeholder);
            if (mImgTurntableArt != null) mImgTurntableArt.setImageResource(R.drawable.ic_cover_placeholder);
            if (mViewTaFrostedTurntable != null) mViewTaFrostedTurntable.setArtworkBitmap(null);
        }
        if (thumbnail != null) {
            if (mImgMiniArt != null) {
                if (sameMiniTrack) setArtworkWithCrossfade(mImgMiniArt, thumbnail);
                else mImgMiniArt.setImageBitmap(thumbnail);
            }
            if (mImgTaMiniArt != null) mImgTaMiniArt.setImageBitmap(thumbnail);
        } else if (hero != null) {
            if (mImgMiniArt != null) mImgMiniArt.setImageBitmap(hero);
            if (mImgTaMiniArt != null) mImgTaMiniArt.setImageBitmap(hero);
        } else if (!sameMiniTrack) {
            if (mImgMiniArt != null) mImgMiniArt.setImageResource(R.drawable.ic_cover_placeholder);
            if (mImgTaMiniArt != null) mImgTaMiniArt.setImageResource(R.drawable.ic_cover_placeholder);
        }
        // Both views now point at the new track; the old hero is no longer in use.
        if (changedTrack) helper.releaseTrackArtwork(previousPath);
        if (hero != null && thumbnail != null) return;

        mArtworkTask = new AsyncTask<Track, Void, Bitmap[]>() {
            @Override
            protected Bitmap[] doInBackground(Track... params) {
                if (params == null || params.length == 0 || params[0] == null) return null;
                Bitmap[] results = new Bitmap[2];
                results[0] = helper.getTrackArtwork(params[0]);
                if (isCancelled()) return results;
                results[1] = helper.getTrackThumbnail(params[0]);
                return results;
            }

            @Override
            protected void onPostExecute(Bitmap[] bitmaps) {
                if (mArtworkTask == this) mArtworkTask = null;
                if (bitmaps != null && mCurrentTrack != null && path.equals(mCurrentTrack.getPath())) {
                    Bitmap loadedHero = (bitmaps[0] != null && !bitmaps[0].isRecycled()) ? bitmaps[0] : null;
                    Bitmap loadedThumb = (bitmaps[1] != null && !bitmaps[1].isRecycled()) ? bitmaps[1] : null;
                    if (loadedHero != null && mImgPlayerArt != null && path.equals(mImgPlayerArt.getTag())) {
                        setArtworkWithCrossfade(mImgPlayerArt, loadedHero);
                    }
                    if (loadedThumb != null && mImgMiniArt != null && path.equals(mImgMiniArt.getTag())) {
                        setArtworkWithCrossfade(mImgMiniArt, loadedThumb);
                    }
                    if (loadedHero != null) {
                        if (mImgTurntableArt != null) mImgTurntableArt.setImageBitmap(loadedHero);
                        if (mViewTaFrostedTurntable != null) mViewTaFrostedTurntable.setArtworkBitmap(loadedHero);
                    } else if (loadedThumb != null) {
                        if (mImgTurntableArt != null) mImgTurntableArt.setImageBitmap(loadedThumb);
                        if (mViewTaFrostedTurntable != null) mViewTaFrostedTurntable.setArtworkBitmap(loadedThumb);
                    }
                    if (loadedThumb != null && mImgTaMiniArt != null) {
                        mImgTaMiniArt.setImageBitmap(loadedThumb);
                    } else if (loadedHero != null && mImgTaMiniArt != null) {
                        mImgTaMiniArt.setImageBitmap(loadedHero);
                    }
                    if (!ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin) && mTrackAdapter != null) {
                        mTrackAdapter.notifyDataSetChanged();
                    }
                }
            }

            @Override
            protected void onCancelled(Bitmap[] bitmaps) {
                if (mCurrentTrack == null || !path.equals(mCurrentTrack.getPath())) {
                    helper.releaseTrackArtwork(path);
                }
            }
        };
        mArtworkTask.executeOnExecutor(AsyncTask.SERIAL_EXECUTOR, track);
    }

    private static boolean hasRecycledBitmapDrawable(Drawable d) {
        if (d == null) return false;
        if (d instanceof BitmapDrawable) {
            Bitmap b = ((BitmapDrawable) d).getBitmap();
            return b != null && b.isRecycled();
        }
        if (d instanceof android.graphics.drawable.LayerDrawable) {
            android.graphics.drawable.LayerDrawable layers = (android.graphics.drawable.LayerDrawable) d;
            for (int i = 0; i < layers.getNumberOfLayers(); i++) {
                if (hasRecycledBitmapDrawable(layers.getDrawable(i))) return true;
            }
        }
        return false;
    }

    private void setArtworkWithCrossfade(ImageView image, Bitmap bitmap) {
        if (image == null || bitmap == null || bitmap.isRecycled()) return;
        Drawable current = image.getDrawable();
        if (current instanceof TransitionDrawable) {
            TransitionDrawable previous = (TransitionDrawable) current;
            previous.jumpToCurrentState();
            if (previous.getNumberOfLayers() > 1) current = previous.getDrawable(1);
        }
        if (current == null || hasRecycledBitmapDrawable(current)) {
            current = new ColorDrawable(Color.TRANSPARENT);
        }
        Drawable next = new BitmapDrawable(getResources(), bitmap);
        TransitionDrawable transition = new TransitionDrawable(new Drawable[] { current, next });
        transition.setCrossFadeEnabled(true);
        image.setImageDrawable(transition);
        transition.startTransition(160);
    }

    private void loadLyricsForTrack(Track track) {
        if (track == null || track.getPath() == null) return;
        final String requestedTrackPath = track.getPath();
        final int requestedProvider = mLyricsProviderIndex;
        final String lookupKey = requestedTrackPath + "|" + requestedProvider;
        if (lookupKey.equals(mLyricsLookupPath)) return;
        mLyricsLookupPath = lookupKey;
        mCurrentLyrics = Collections.emptyList();
        mLastLyricLineIndex = -1;
        mLastRetroLyricLineIndex = -1;
        if (mTxtTaLyric != null) mTxtTaLyric.setText("♪ " + track.getTitle());
        applyLyrics(Collections.<LyricLine>emptyList());

        if (mLyricsTask != null) mLyricsTask.cancel(true);
        mLyricsTask = new AsyncTask<Track, Void, LyricsResolver.Resolution>() {
            @Override
            protected LyricsResolver.Resolution doInBackground(Track... tracks) {
                if (tracks == null || tracks.length == 0 || tracks[0] == null) {
                    return new LyricsResolver.Resolution(Collections.<LyricLine>emptyList(), null);
                }
                LyricsResolver.Provider provider = requestedProvider == 0
                        ? LyricsResolver.Provider.LRCLIB
                        : requestedProvider == 1 ? LyricsResolver.Provider.KUGOU : LyricsResolver.Provider.LOCAL;
                return LyricsResolver.resolveDetailed(getApplicationContext(), tracks[0], provider);
            }

            @Override
            protected void onPostExecute(LyricsResolver.Resolution result) {
                if (mLyricsTask == this) mLyricsTask = null;
                if (isFinishing() || mCurrentTrack == null || !lookupKey.equals(mLyricsLookupPath)
                        || !requestedTrackPath.equals(mCurrentTrack.getPath())) return;
                List<LyricLine> lyrics = result == null ? Collections.<LyricLine>emptyList() : result.getSyncedLines();
                mCurrentLyrics = lyrics;
                mLastLyricLineIndex = -1;
                mLastRetroLyricLineIndex = -1;
                applyLyrics(lyrics, result == null ? null : result.getPlainText());
                long position = mService != null ? mService.getCurrentPosition() : 0L;
                syncLyrics(position);
                // Ensure lyrics polling resumes if stopTrackScopedWork() cleared lyricHandler mid-transition
                if (mIsBound && mService != null && mService.isPlaying() && lyrics != null && !lyrics.isEmpty()) {
                    lyricHandler.removeCallbacks(mLyricsRunnable);
                    lyricHandler.post(mLyricsRunnable);
                }
            }
        };
        mLyricsTask.executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR, track);
    }

    private void updateLyricsProviderSelector() {
        if (mTxtLyricsProvider == null) return;
        if (mLyricsProviderIndex == 0) {
            mTxtLyricsProvider.setText("● LRCLIB");
            mTxtLyricsProvider.setTextColor(getResources().getColor(R.color.accent_emerald_bright));
        } else if (mLyricsProviderIndex == 1) {
            mTxtLyricsProvider.setText("● KuGou");
            mTxtLyricsProvider.setTextColor(getResources().getColor(R.color.text_secondary));
        } else {
            mTxtLyricsProvider.setText("● Local / Cache");
            mTxtLyricsProvider.setTextColor(getResources().getColor(R.color.text_secondary));
        }
    }

    private void applyLyrics(List<LyricLine> lyrics) {
        applyLyrics(lyrics, null);
    }

    private void applyLyrics(List<LyricLine> lyrics, String plainText) {
        boolean hasLyrics = lyrics != null && !lyrics.isEmpty();
        if (hasLyrics) {
            if (mLyricsAdapter != null) mLyricsAdapter.setLyrics(lyrics);
            if (mListLyrics != null) mListLyrics.setVisibility(View.VISIBLE);
            if (mTxtNoLyrics != null) mTxtNoLyrics.setVisibility(View.GONE);
            if (mRetroLyricsAdapter != null) {
                mRetroLyricsAdapter.setLyrics(lyrics);
            }
            if (mListRetroLyrics != null) {
                mListRetroLyrics.setVisibility(View.VISIBLE);
            }
            if (mTxtRetroNoLyrics != null) {
                mTxtRetroNoLyrics.setVisibility(View.GONE);
            }
            if (mScrollStaticLyrics != null) mScrollStaticLyrics.setVisibility(View.GONE);
            if (mTxtStaticLyricsNotice != null) mTxtStaticLyricsNotice.setVisibility(View.GONE);
        } else {
            if (mLyricsAdapter != null) mLyricsAdapter.setLyrics(null);
            if (mListLyrics != null) mListLyrics.setVisibility(View.GONE);
            boolean hasPlainLyrics = plainText != null && plainText.trim().length() > 0;
            if (mTxtNoLyrics != null) mTxtNoLyrics.setVisibility(hasPlainLyrics ? View.GONE : View.VISIBLE);
            if (mScrollStaticLyrics != null) mScrollStaticLyrics.setVisibility(hasPlainLyrics ? View.VISIBLE : View.GONE);
            if (mTxtStaticLyricsNotice != null) mTxtStaticLyricsNotice.setVisibility(hasPlainLyrics ? View.VISIBLE : View.GONE);
            if (hasPlainLyrics) {
                if (mTxtStaticLyrics != null) mTxtStaticLyrics.setText(plainText.trim());
                if (mScrollStaticLyrics != null) mScrollStaticLyrics.scrollTo(0, 0);
            }
            if (mRetroLyricsAdapter != null) {
                mRetroLyricsAdapter.setLyrics(null);
            }
            if (mListRetroLyrics != null) {
                mListRetroLyrics.setVisibility(View.GONE);
            }
            if (mTxtRetroNoLyrics != null) {
                mTxtRetroNoLyrics.setVisibility(View.VISIBLE);
            }
        }
        updateZuneInlineLyrics();
    }

    private void updatePlaybackControls() {
        if (!mIsBound || mService == null) return;

        boolean isPlaying = mService.isPlaying();
        if (mBtnPlayPause != null) {
            mBtnPlayPause.setImageResource(isPlaying ? R.drawable.ic_pause_dark : R.drawable.ic_play_dark);
            mBtnPlayPause.setColorFilter(getResources().getColor(R.color.bg_main), android.graphics.PorterDuff.Mode.SRC_IN);
        }
        if (mBtnMiniPlayPause != null) {
            mBtnMiniPlayPause.setImageResource(isPlaying ? R.drawable.ic_pause_white : R.drawable.ic_play_white);
        }
        if (mBtnLyricsPlayPause != null) {
            mBtnLyricsPlayPause.setImageResource(isPlaying ? R.drawable.ic_pause_white : R.drawable.ic_play_white);
        }

        // Shuffle state
        if (mBtnShuffle != null) {
            mBtnShuffle.setAlpha(mService.isShuffle() ? 1.0f : 0.35f);
        }

        // Repeat state
        PlaybackService.RepeatMode rm = mService.getRepeatMode();
        if (mBtnRepeat != null) {
            mBtnRepeat.setAlpha(rm != PlaybackService.RepeatMode.OFF ? 1.0f : 0.35f);
        }

        // Retro controls update
        if (mBtnRetroPlayPause != null) {
            mBtnRetroPlayPause.setImageResource(isPlaying ? R.drawable.ic_pause_white : R.drawable.ic_play_white);
            if (mTxtRetroPlayStatus != null) {
                mTxtRetroPlayStatus.setText(isPlaying ? "● PLAYING [CH 1/2]" : "❚❚ PAUSED [CH 1/2]");
            }
        }

        if (mBtnRetroShuf != null) {
            mBtnRetroShuf.setText(mService.isShuffle() ? "[SHUF]" : "SHUF");
        }

        if (mBtnRetroRep != null) {
            if (rm == PlaybackService.RepeatMode.OFF) {
                mBtnRetroRep.setText("[REP]");
            } else if (rm == PlaybackService.RepeatMode.ALL) {
                mBtnRetroRep.setText("[REP:ALL]");
            } else {
                mBtnRetroRep.setText("[REP:1]");
            }
        }
        applyRetroDeckAccent();

        // Turntable Air controls update
        if (mImgTurntablePlayIcon != null) {
            mImgTurntablePlayIcon.setImageResource(isPlaying ? R.drawable.ic_pause_white : R.drawable.ic_play_white);
        }
        if (mImgTaPlayIcon != null) {
            mImgTaPlayIcon.setImageResource(isPlaying ? R.drawable.ic_pause_white : R.drawable.ic_play_white);
        }
        if (mBtnTaMiniPlayPause != null) {
            mBtnTaMiniPlayPause.setImageResource(isPlaying ? R.drawable.ic_pause_dark : R.drawable.ic_play_dark);
        }
        if (mBtnTurntableShuf != null) {
            mBtnTurntableShuf.setAlpha(mService.isShuffle() ? 1.0f : 0.35f);
        }
        boolean taShuffle = mService.isShuffle();
        if (mBtnTaShuffle != null) {
            mBtnTaShuffle.setImageResource(R.drawable.ic_shuffle);
            mBtnTaShuffle.setColorFilter(taShuffle ? 0xFF059669 : 0xFF0F172A, android.graphics.PorterDuff.Mode.SRC_IN);
            mBtnTaShuffle.setAlpha(taShuffle ? 1.0f : 0.35f);
        }
        if (mBtnTaMode != null) {
            mBtnTaMode.setImageResource(R.drawable.ic_repeat);
            if (rm == PlaybackService.RepeatMode.ONE) {
                mBtnTaMode.setColorFilter(0xFF10B981, android.graphics.PorterDuff.Mode.SRC_IN);
                mBtnTaMode.setAlpha(1.0f);
            } else if (rm == PlaybackService.RepeatMode.ALL) {
                mBtnTaMode.setColorFilter(0xFF0F172A, android.graphics.PorterDuff.Mode.SRC_IN);
                mBtnTaMode.setAlpha(1.0f);
            } else {
                mBtnTaMode.setColorFilter(0xFF64748B, android.graphics.PorterDuff.Mode.SRC_IN);
                mBtnTaMode.setAlpha(0.35f);
            }
        }
        if (mBtnTaMktShuf != null) {
            mBtnTaMktShuf.setColorFilter(taShuffle ? 0xFF10B981 : 0xFF64748B, android.graphics.PorterDuff.Mode.SRC_IN);
            mBtnTaMktShuf.setAlpha(taShuffle ? 1.0f : 0.55f);
        }
        if (mTxtTaMktQueueStatus != null) {
            mTxtTaMktQueueStatus.setText("Queue • " + (taShuffle ? "Shuffled" : "Sequential"));
        }
        if (mViewTaMarketOscilloscope != null) {
            boolean active = (isPlaying && ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin));
            if (active) {
                mViewTaMarketOscilloscope.attachAudioSession(mService.getAudioSessionId());
            }
            mViewTaMarketOscilloscope.setPlaying(active);
        }
        if (isPlaying && ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin)) {
            startTurntableAnimation();
        } else {
            stopTurntableAnimation();
        }

        // Zune 3D controls update
        if (mImgZunePlayIcon != null) {
            mImgZunePlayIcon.setImageResource(isPlaying ? R.drawable.ic_pause_white : R.drawable.ic_play_white);
        }
        if (mImgZuneMainPlayIcon != null) {
            mImgZuneMainPlayIcon.setImageResource(isPlaying ? R.drawable.ic_pause_white : R.drawable.ic_play_white);
        }
        if (mBtnZuneShuf != null) {
            boolean isShuf = mService.isShuffle();
            mBtnZuneShuf.setBackgroundResource(isShuf ? R.drawable.bg_zune_feature_btn_active : R.drawable.bg_zune_feature_btn);
            mBtnZuneShuf.setTextColor(isShuf ? getResources().getColor(R.color.zune_cyan) : getResources().getColor(R.color.zune_text_secondary));
        }
        if (mBtnZuneMainShuf != null) {
            boolean isShuf = mService.isShuffle();
            mBtnZuneMainShuf.setBackgroundResource(isShuf ? R.drawable.bg_zune_feature_btn_active : R.drawable.bg_zune_btn_action);
            mBtnZuneMainShuf.setTextColor(isShuf ? getResources().getColor(R.color.zune_cyan) : getResources().getColor(R.color.zune_text_secondary));
        }
        if (mBtnZuneRep != null) {
            int cyan = getResources().getColor(R.color.zune_cyan);
            int dim = getResources().getColor(R.color.zune_text_secondary);
            if (rm == PlaybackService.RepeatMode.OFF) {
                mBtnZuneRep.setBackgroundResource(R.drawable.bg_zune_feature_btn);
                mBtnZuneRep.setText("[REP]");
                mBtnZuneRep.setTextColor(dim);
            } else if (rm == PlaybackService.RepeatMode.ALL) {
                mBtnZuneRep.setBackgroundResource(R.drawable.bg_zune_feature_btn_active);
                mBtnZuneRep.setText("[REP:ALL]");
                mBtnZuneRep.setTextColor(cyan);
            } else {
                mBtnZuneRep.setBackgroundResource(R.drawable.bg_zune_feature_btn_active);
                mBtnZuneRep.setText("[REP:1]");
                mBtnZuneRep.setTextColor(cyan);
            }
        }
        if (mBtnZuneMainRep != null) {
            int cyan = getResources().getColor(R.color.zune_cyan);
            int dim = getResources().getColor(R.color.zune_text_secondary);
            if (rm == PlaybackService.RepeatMode.OFF) {
                mBtnZuneMainRep.setBackgroundResource(R.drawable.bg_zune_btn_action);
                mBtnZuneMainRep.setText("[REP]");
                mBtnZuneMainRep.setTextColor(dim);
            } else if (rm == PlaybackService.RepeatMode.ALL) {
                mBtnZuneMainRep.setBackgroundResource(R.drawable.bg_zune_feature_btn_active);
                mBtnZuneMainRep.setText("[REP:ALL]");
                mBtnZuneMainRep.setTextColor(cyan);
            } else {
                mBtnZuneMainRep.setBackgroundResource(R.drawable.bg_zune_feature_btn_active);
                mBtnZuneMainRep.setText("[REP:1]");
                mBtnZuneMainRep.setTextColor(cyan);
            }
        }

        if (mRetroQueueAdapter != null) {
            mRetroQueueAdapter.setCurrentIndex(mService.getCurrentIndex());
        }
        if (mTxtRetroTabInfo != null) {
            int total = mService.getPlaylist() != null ? mService.getPlaylist().size() : 0;
            int current = mService.getCurrentIndex() + 1;
            mTxtRetroTabInfo.setText("QUEUE: " + current + "/" + total);
        }

        if (isPlaying) {
            mHandler.removeCallbacks(mProgressRunnable);
            lyricHandler.removeCallbacks(mLyricsRunnable);
            mHandler.post(mProgressRunnable);
            lyricHandler.post(mLyricsRunnable);
        } else {
            mHandler.removeCallbacks(mProgressRunnable);
            lyricHandler.removeCallbacks(mLyricsRunnable);
        }
    }

    private void updateProgress(long currentMs, long durationMs) {
        if (durationMs > 0) {
            if (mSeekbarPlayback != null && mSeekbarPlayback.getMax() != (int) durationMs) {
                mSeekbarPlayback.setMax((int) durationMs);
            }
            if (mSeekbarLyrics != null && mSeekbarLyrics.getMax() != (int) durationMs) {
                mSeekbarLyrics.setMax((int) durationMs);
            }
            if (mTxtTotalTime != null) {
                mTxtTotalTime.setText(TimeUtils.formatDuration(durationMs));
            }
            if (mSeekbarRetro != null && mSeekbarRetro.getMax() != (int) durationMs) {
                mSeekbarRetro.setMax((int) durationMs);
            }
            if (mSeekbarTurntable != null && mSeekbarTurntable.getMax() != (int) durationMs) {
                mSeekbarTurntable.setMax((int) durationMs);
            }
            if (mSeekbarZune != null && mSeekbarZune.getMax() != (int) durationMs) {
                mSeekbarZune.setMax((int) durationMs);
            }
            if (mSeekbarTa != null && mSeekbarTa.getMax() != (int) durationMs) {
                mSeekbarTa.setMax((int) durationMs);
            }
            if (mSeekbarZuneMain != null && mSeekbarZuneMain.getMax() != (int) durationMs) {
                mSeekbarZuneMain.setMax((int) durationMs);
            }
        }
        if (mTxtCurrentTime != null) {
            mTxtCurrentTime.setText(TimeUtils.formatDuration(currentMs));
        }
        if (mTxtLyricsTime != null) {
            mTxtLyricsTime.setText(TimeUtils.formatDuration(currentMs));
        }
        if (!mUserIsSeeking) {
            if (mSeekbarPlayback != null) {
                mSeekbarPlayback.setProgress((int) currentMs);
            }
            if (mSeekbarLyrics != null) {
                mSeekbarLyrics.setProgress((int) currentMs);
            }
            if (mSeekbarRetro != null) {
                mSeekbarRetro.setProgress((int) currentMs);
            }
            if (mSeekbarTurntable != null) {
                mSeekbarTurntable.setProgress((int) currentMs);
            }
            if (mSeekbarZune != null) {
                mSeekbarZune.setProgress((int) currentMs);
            }
            if (mSeekbarTa != null) {
                mSeekbarTa.setProgress((int) currentMs);
            }
            if (mProgressTaMini != null) {
                if (mProgressTaMini.getMax() != 1000) mProgressTaMini.setMax(1000);
                mProgressTaMini.setProgress(durationMs > 0 ? (int) ((currentMs * 1000L) / durationMs) : 0);
            }
            if (mSeekbarZuneMain != null) {
                mSeekbarZuneMain.setProgress((int) currentMs);
            }
        }

        if (mTxtRetroTime != null) {
            mTxtRetroTime.setText(TimeUtils.formatDuration(currentMs) + " / " + TimeUtils.formatDuration(durationMs));
        }
        if (mTxtRetroDigitalClock != null) {
            mTxtRetroDigitalClock.setText(TimeUtils.formatDuration(currentMs));
        }
        if (mTxtTurntableTime != null) {
            mTxtTurntableTime.setText(TimeUtils.formatDuration(currentMs) + " / " + TimeUtils.formatDuration(durationMs));
        }
        if (mTxtZuneTime != null) {
            mTxtZuneTime.setText(TimeUtils.formatDuration(currentMs) + " / " + TimeUtils.formatDuration(durationMs));
        }
        if (mTxtTaTime != null) {
            mTxtTaTime.setText(TimeUtils.formatDuration(currentMs));
        }
        if (mTxtTaTotalTime != null) {
            mTxtTaTotalTime.setText(TimeUtils.formatDuration(durationMs));
        }
        if (mViewTaFrostedTurntable != null && durationMs > 0) {
            mViewTaFrostedTurntable.setTrackProgress((float) currentMs / durationMs);
        }
        if (mViewTaMarketOscilloscope != null) {
            mViewTaMarketOscilloscope.setPlaybackPositionMs(currentMs);
        }
        if (mTxtZuneMainTime != null) {
            mTxtZuneMainTime.setText(TimeUtils.formatDuration(currentMs));
        }
        if (mTxtZuneMainTimeRem != null && durationMs >= currentMs) {
            mTxtZuneMainTimeRem.setText("-" + TimeUtils.formatDuration(durationMs - currentMs));
        }
    }

    private void syncLyrics(long currentMs) {
        if (mLyricsAdapter == null || mCurrentLyrics == null || mCurrentLyrics.isEmpty()) return;
        if (mLyricsAdapter != null) mLyricsAdapter.setPlaybackPosition(currentMs);

        int activeIndex = LrcParser.findLineIndex(mCurrentLyrics, currentMs);
        if (activeIndex < 0 && !mCurrentLyrics.isEmpty() && mLastLyricLineIndex < 0) {
            LyricLine first = mCurrentLyrics.get(0);
            if (first != null && mTxtTaLyric != null) {
                mTxtTaLyric.setText(first.getText());
            }
        }
        if (activeIndex >= 0 && activeIndex < mCurrentLyrics.size()) {
            LyricLine activeLine = mCurrentLyrics.get(activeIndex);
            if (activeLine != null) {
                if (mTxtTurntableLyric != null) mTxtTurntableLyric.setText(activeLine.getText());
                if (mTxtTaLyric != null) mTxtTaLyric.setText(activeLine.getText());
            }
        }
        if (activeIndex >= 0) {
            // ONLY trigger UI update and smoothScroll if the line index actually changed!
            if (activeIndex != mLastLyricLineIndex) {
                mLastLyricLineIndex = activeIndex;
                boolean changed = mLyricsAdapter.setActiveIndex(activeIndex);
                if (changed && mViewFlipper != null && mViewFlipper.getDisplayedChild() == PAGE_LYRICS && mListLyrics != null) {
                    int listViewHeight = mListLyrics.getHeight();
                    int rowHeight = (int) (44 * getResources().getDisplayMetrics().density + 0.5f);
                    int targetOffset = (listViewHeight > 0)
                            ? Math.max(0, listViewHeight / 2 - rowHeight / 2)
                            : (int) (80 * getResources().getDisplayMetrics().density + 0.5f);
                    mListLyrics.smoothScrollToPositionFromTop(activeIndex, targetOffset, 260);
                }
                if (mFlipperTaMain != null && mFlipperTaMain.getDisplayedChild() == 4
                        && mFlipperTaPlayerContent != null && mFlipperTaPlayerContent.getDisplayedChild() == 1
                        && mListTaLyrics != null) {
                    int listH = mListTaLyrics.getHeight();
                    int offset = (listH > 0) ? Math.max(0, listH / 2 - dp(22)) : dp(80);
                    mListTaLyrics.smoothScrollToPositionFromTop(activeIndex, offset, 260);
                }
                if (mIsFullTouchPortrait && mFlipperTaMain != null && mFlipperTaMain.getDisplayedChild() == 2
                        && mListTaMarketLyrics != null) {
                    int listH = mListTaMarketLyrics.getHeight();
                    int offset = (listH > 0) ? Math.max(0, listH / 2 - dp(22)) : dp(60);
                    mListTaMarketLyrics.smoothScrollToPositionFromTop(activeIndex, offset, 260);
                }
                if (mFlipperZuneMain != null && mFlipperZuneMain.getDisplayedChild() == 4 && mListZuneLyrics != null) {
                    mListZuneLyrics.smoothScrollToPositionFromTop(activeIndex, 120, 260);
                }
                if (ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin) && mZuneLyricsInlineActive) {
                    updateZuneInlineLyrics();
                }
            }

            // In Retro mode, update RetroLyricsAdapter ONLY when line changed
            if (mRetroLyricsAdapter != null) {
                if (activeIndex != mLastRetroLyricLineIndex) {
                    mLastRetroLyricLineIndex = activeIndex;
                    boolean retroChanged = mRetroLyricsAdapter.setActiveIndex(activeIndex);
                    if (retroChanged && mListRetroLyrics != null && mFlipperRetroContent != null && mFlipperRetroContent.getDisplayedChild() == 1) {
                        int listHeight = mListRetroLyrics.getHeight();
                        int targetOffset = (listHeight > 0) ? (listHeight / 2 - 20) : 50;
                        mListRetroLyrics.smoothScrollToPositionFromTop(activeIndex, targetOffset, 200);
                    }
                }
            }
        }
    }

    private void openSearch() {
        if (mLayoutSearchBar != null) {
            mLayoutSearchBar.setVisibility(View.VISIBLE);
        }
        if (mEditSearch != null) {
            mEditSearch.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(mEditSearch, InputMethodManager.SHOW_IMPLICIT);
            }
        }
    }

    private void closeSearch() {
        if (mEditSearch != null) {
            mEditSearch.setText("");
            mEditSearch.clearFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(mEditSearch.getWindowToken(), 0);
            }
        }
        if (mLayoutSearchBar != null) {
            mLayoutSearchBar.setVisibility(View.GONE);
        }
        mRepository.setSearchQuery("");
    }

    /**
     * Checks if an input element (e.g. search bar EditText) currently has focus.
     * Prevents hardware keyboard shortcuts from intercepting text input on BlackBerry Q10.
     */
    private boolean isInputActive() {
        View focus = getCurrentFocus();
        if (focus == null || !focus.isShown()) return false;
        if (focus instanceof EditText) return true;
        return focus.onCheckIsTextEditor();
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (!isInputActive()
                && mTrackpadDetector.onMotionEvent(event, SystemClock.uptimeMillis(), mTrackpadListener)) {
            return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }

    @Override
    public boolean dispatchTrackballEvent(MotionEvent event) {
        if (!isInputActive()
                && mTrackpadDetector.onMotionEvent(event, SystemClock.uptimeMillis(), mTrackpadListener)) {
            return true;
        }
        return super.dispatchTrackballEvent(event);
    }

    /**
     * Dispatches key events for BlackBerry Q10/Classic hardware keyboard & Q20 optical trackpad.
     * Ensures Space, Del, DPAD trackpad wheel/swipe/click, and rotary ring keys work deterministically.
     */
    private void clearTaInputFocus() {
        try {
            if (mEditSearch != null) mEditSearch.clearFocus();
            if (mEditTaSearch != null) mEditTaSearch.clearFocus();
            if (mEditTaMktAmount != null) mEditTaMktAmount.clearFocus();
            View cur = getCurrentFocus();
            if (cur instanceof EditText) {
                cur.clearFocus();
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int action = event.getAction();
        int keyCode = event.getKeyCode();
        long nowMs = SystemClock.uptimeMillis();

        // 0. First-Run Skin Selector Onboarding keyboard / Q20 trackpad handling
        if (mOnboardingOverlay != null && mOnboardingOverlay.getVisibility() == View.VISIBLE) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    int next = (mOnboardingSelectedIdx <= 0) ? 2 : (mOnboardingSelectedIdx - 1);
                    selectOnboardingSkin(next, true);
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    int next = (mOnboardingSelectedIdx < 0) ? 0 : ((mOnboardingSelectedIdx + 1) % 3);
                    selectOnboardingSkin(next, true);
                    return true;
                }
                if (QwertyRotaryDecoder.isRingKeyEvent(event)) {
                    int step = mRotaryDecoder.decodeMenuStep(event, nowMs);
                    if (step != 0) {
                        int base = (mOnboardingSelectedIdx < 0) ? 0 : mOnboardingSelectedIdx;
                        int next = (base + (step > 0 ? 1 : 2)) % 3;
                        selectOnboardingSkin(next, true);
                    }
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                        || QwertyRotaryDecoder.isEnterKey(event)
                        || QwertyRotaryDecoder.isSpaceKey(event)) {
                    confirmOnboardingSkin();
                    return true;
                }
            }
            return true;
        }

        // Activity-level 'M' shortcut for Turntable Air Market Mode (bypass stale/numeric EditText focus)
        if (keyCode == KeyEvent.KEYCODE_M && ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin)) {
            View focus = getCurrentFocus();
            boolean typingInTextSearch = (focus instanceof EditText) && focus.isShown()
                    && focus != mEditTaMktAmount;
            if (!typingInTextSearch) {
                if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    mRotaryDecoder.reset();
                    mTrackpadDetector.reset();
                    clearTaInputFocus();
                    showTaPage(2);
                }
                return true;
            }
        }

        if (isInputActive()) {
            return super.dispatchKeyEvent(event);
        }

        // 1. Zune 3D Global Physical QWERTY, Rotary Ring & Q20 Optical Trackpad Keymap
        if (ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin) && mFlipperZuneMain != null) {
            int curPage = mFlipperZuneMain.getDisplayedChild();

            if (curPage == 4) {
                if (keyCode == KeyEvent.KEYCODE_N) {
                    if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                        mRotaryDecoder.reset();
                        mTrackpadDetector.reset();
                        playZuneNextTrack(false);
                    }
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_B || keyCode == KeyEvent.KEYCODE_P) {
                    if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                        mRotaryDecoder.reset();
                        mTrackpadDetector.reset();
                        playZunePreviousTrack();
                    }
                    return true;
                }
            }

            if (QwertyRotaryDecoder.isRingKeyEvent(event)) {
                if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    int step = (curPage == 8)
                            ? mRotaryDecoder.decodeCoverFlowStep(event, nowMs)
                            : mRotaryDecoder.decodeMenuStep(event, nowMs);
                    if (step != 0) {
                        handleZuneRotaryStep(step);
                    }
                }
                return true;
            }

            if (QwertyRotaryDecoder.isBackOrDeleteKey(event)) {
                if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    mRotaryDecoder.reset();
                    mTrackpadDetector.reset();
                    handleZuneBack();
                }
                return true;
            }

            if (QwertyRotaryDecoder.isSpaceKey(event)) {
                if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    if (!mRotaryDecoder.isRecentlySpinning(nowMs)) {
                        mRotaryDecoder.reset();
                        mTrackpadDetector.reset();
                        handleZuneSelect();
                    }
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
                    handleZuneSelect();
                }
                return true;
            }

            // Swallow adjacent non-ring letters cleanly so stray brushes never trigger side effects or focus jumps
            if (QwertyRotaryDecoder.isNonRingLetterOrSpaceAreaNoise(keyCode)) {
                return true;
            }
            return super.dispatchKeyEvent(event);
        }

        // 2. Default EdiSound & Turntable Air Global Rotary Ring Scroll + Q20 Trackpad + Keymap
        if (TrackpadRotaryWheelDetector.isDpadKeyCode(keyCode)) {
            if (action == KeyEvent.ACTION_DOWN) {
                if (keyCode != KeyEvent.KEYCODE_DPAD_CENTER || event.getRepeatCount() == 0) {
                    mTrackpadDetector.onDpadKey(keyCode, nowMs, mTrackpadListener);
                }
            }
            return true;
        }

        if (QwertyRotaryDecoder.isRingKeyEvent(event)) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                int step = mRotaryDecoder.decodeMenuStep(event, nowMs);
                if (step != 0) {
                    handleNonZuneRotaryStep(step);
                }
            }
            return true;
        }

        if (QwertyRotaryDecoder.isSpaceKey(event)) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0
                    && !mRotaryDecoder.isRecentlySpinning(nowMs)
                    && mIsBound && mService != null) {
                mRotaryDecoder.reset();
                safeTogglePlayPause();
            }
            return true;
        }

        if (QwertyRotaryDecoder.isBackOrDeleteKey(event)) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                mRotaryDecoder.reset();
                if (ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin)) {
                    if (mFlipperTaMain != null) {
                        int cur = mFlipperTaMain.getDisplayedChild();
                        if (cur == 4) {
                            showTaPage(mTaPreviousPage >= 0 && mTaPreviousPage < 4 ? mTaPreviousPage : 0);
                        } else if (cur == 1 && mFlipperTaCards != null && mFlipperTaCards.getDisplayedChild() != 0) {
                            mFlipperTaCards.setDisplayedChild(0);
                        } else if (cur == 3 && mFlipperTaSettings != null && mFlipperTaSettings.getDisplayedChild() != 0) {
                            mFlipperTaSettings.setDisplayedChild(0);
                        } else if (cur != 0) {
                            showTaPage(0);
                        }
                    }
                } else {
                    if (mViewFlipper != null && mViewFlipper.getDisplayedChild() != PAGE_LIBRARY) {
                        showPage(PAGE_LIBRARY);
                    }
                }
            }
            return true;
        }

        if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            switch (keyCode) {
                case KeyEvent.KEYCODE_S:
                    if (ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin)) {
                        if (mIsBound && mService != null) {
                            mService.toggleShuffle();
                            updatePlaybackControls();
                            updateTaMarketDisplay();
                        }
                        return true;
                    } else {
                        startActivity(new Intent(MainActivity.this, SettingsActivity.class));
                        return true;
                    }
                case KeyEvent.KEYCODE_M:
                    if (ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin)) {
                        showTaPage(2);
                        return true;
                    }
                    break;
                case KeyEvent.KEYCODE_L:
                    if (ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin)) {
                        if (mFlipperTaMain != null) {
                            if (mFlipperTaMain.getDisplayedChild() != 4) showTaPage(4);
                            if (mFlipperTaPlayerContent != null) {
                                int child = (mFlipperTaPlayerContent.getDisplayedChild() == 0 ? 1 : 0);
                                mFlipperTaPlayerContent.setDisplayedChild(child);
                                if (mLayoutTaPlayerMeta != null) {
                                    mLayoutTaPlayerMeta.setVisibility(child == 1 ? View.GONE : View.VISIBLE);
                                }
                                if (mBtnTaToggleLyrics != null) {
                                    mBtnTaToggleLyrics.setText(child == 1 ? "◉" : "♪");
                                }
                            }
                            return true;
                        }
                    } else if (mViewFlipper != null) {
                        if (mViewFlipper.getDisplayedChild() == PAGE_LYRICS) showPage(PAGE_NOW_PLAYING);
                        else showPage(PAGE_LYRICS);
                        return true;
                    }
                    break;
                case KeyEvent.KEYCODE_P:
                    if (mIsBound && mService != null) {
                        mService.playPrevious();
                        return true;
                    }
                    break;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private void handleNonZuneRotaryStep(int step) {
        int dir = step > 0 ? 1 : -1;
        int deltaPx = dir * dp(38);
        if (ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin) && mFlipperTaMain != null) {
            int cur = mFlipperTaMain.getDisplayedChild();
            if (cur == 0 && mListTaTracks != null) {
                mListTaTracks.smoothScrollBy(deltaPx, 120);
            } else if (cur == 1) {
                if (mFlipperTaCards != null && mFlipperTaCards.getDisplayedChild() == 1 && mListTaCardDetailTracks != null) {
                    mListTaCardDetailTracks.smoothScrollBy(deltaPx, 120);
                } else if (mCarouselTaCards != null) {
                    mCarouselTaCards.smoothStep(dir);
                }
            } else if (cur == 4 && mFlipperTaPlayerContent != null && mFlipperTaPlayerContent.getDisplayedChild() == 1 && mListTaLyrics != null) {
                mListTaLyrics.smoothScrollBy(deltaPx, 120);
            }
            return;
        }
        if (mViewFlipper != null) {
            int page = mViewFlipper.getDisplayedChild();
            if (page == PAGE_LYRICS && mListLyrics != null) {
                mListLyrics.smoothScrollBy(deltaPx, 120);
            } else if (page == PAGE_LIBRARY) {
                if (mFlipperLibraryTabs != null && mFlipperLibraryTabs.getDisplayedChild() == 0 && mListHomeSuggested != null) {
                    mListHomeSuggested.smoothScrollBy(deltaPx, 120);
                } else if (mListTracks != null) {
                    mListTracks.smoothScrollBy(deltaPx, 120);
                }
            }
        }
    }

    private void handleNonZuneHorizontalStep(int dir) {
        boolean isRight = dir > 0;
        if (ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin) && mFlipperTaMain != null) {
            int cur = mFlipperTaMain.getDisplayedChild();
            if (cur == 1 && mCarouselTaCards != null
                    && (mFlipperTaCards == null || mFlipperTaCards.getDisplayedChild() == 0)) {
                mCarouselTaCards.smoothStep(isRight ? 1 : -1);
            } else if (cur == 4 && mIsBound && mService != null) {
                long dur = mService.getDuration();
                if (dur > 0L) {
                    long target = Math.max(0L, Math.min(dur, mService.getCurrentPosition() + (isRight ? 5000L : -5000L)));
                    mService.seekTo(target);
                    updateProgress(target, dur);
                }
            } else if (cur >= 0 && cur <= 3) {
                showTaPage((cur + (isRight ? 1 : 3)) % 4);
            }
            return;
        }
        if (mViewFlipper != null) {
            int page = mViewFlipper.getDisplayedChild();
            if (page == PAGE_NOW_PLAYING && mIsBound && mService != null) {
                long dur = mService.getDuration();
                if (dur > 0L) {
                    long target = Math.max(0L, Math.min(dur, mService.getCurrentPosition() + (isRight ? 5000L : -5000L)));
                    mService.seekTo(target);
                    updateProgress(target, dur);
                }
            } else {
                showPage((page + (isRight ? 1 : 2)) % 3);
            }
        }
    }

    private void handleNonZuneCenterClick() {
        if (ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin) && mFlipperTaMain != null) {
            int cur = mFlipperTaMain.getDisplayedChild();
            if (cur == 4 && mIsBound && mService != null) {
                safeTogglePlayPause();
                return;
            }
            if (cur == 1 && mCarouselTaCards != null
                    && (mFlipperTaCards == null || mFlipperTaCards.getDisplayedChild() == 0)) {
                onTaCarouselCardClicked(mTaSelectedCardIdx);
                return;
            }
        } else if (mViewFlipper != null && mViewFlipper.getDisplayedChild() == PAGE_NOW_PLAYING
                && mIsBound && mService != null) {
            safeTogglePlayPause();
            return;
        }
        View focus = getCurrentFocus();
        if (focus != null && focus.isClickable() && !(focus instanceof EditText)
                && focus.getId() != R.id.container_turntable_air
                && focus.getId() != R.id.container_default_edisound) {
            focus.performClick();
        } else if (mIsBound && mService != null) {
            safeTogglePlayPause();
        }
    }

    private void setupInitialSkinOnboarding() {
        ViewStub stub = (ViewStub) findViewById(R.id.stub_skin_onboarding);
        if (stub == null) return;
        mOnboardingOverlay = stub.inflate();
        if (mOnboardingOverlay == null) return;

        mOnboardingCarousel = (com.edisound.player.ui.widget.SkinCarouselOnboardingView)
                mOnboardingOverlay.findViewById(R.id.view_onboarding_carousel);
        mBtnOnboardingConfirm = (android.widget.Button)
                mOnboardingOverlay.findViewById(R.id.btn_onboarding_confirm);

        if (mOnboardingCarousel != null) {
            mOnboardingCarousel.setOnSelectionListener(
                    new com.edisound.player.ui.widget.SkinCarouselOnboardingView.OnSelectionListener() {
                        @Override
                        public void onSelectionChanged(int index, int accentColor, String title, String tagline) {
                            mOnboardingSelectedIdx = index;
                            updateOnboardingCta(index, accentColor, title);
                        }

                        @Override
                        public void onCardConfirmed(int index) {
                            mOnboardingSelectedIdx = index;
                            confirmOnboardingSkin();
                        }
                    });
        }
        if (mBtnOnboardingConfirm != null) {
            mBtnOnboardingConfirm.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { confirmOnboardingSkin(); }
            });
        }
        selectOnboardingSkin(0, false);
    }

    private void updateOnboardingCta(int idx, int accentColor, String title) {
        if (mBtnOnboardingConfirm == null) return;
        mBtnOnboardingConfirm.setText("Start with " + title);
        android.graphics.drawable.Drawable btnBg = mBtnOnboardingConfirm.getBackground();
        if (btnBg instanceof android.graphics.drawable.GradientDrawable) {
            ((android.graphics.drawable.GradientDrawable) btnBg.mutate()).setColor(accentColor);
        } else {
            mBtnOnboardingConfirm.setBackgroundColor(accentColor);
        }
        mBtnOnboardingConfirm.setTextColor(idx == 2 ? 0xFFFFFFFF : 0xFF0B0E11);
    }

    private void selectOnboardingSkin(int idx, boolean animate) {
        if (idx < 0 || idx > 2) return;
        mOnboardingSelectedIdx = idx;
        if (mOnboardingCarousel != null) {
            mOnboardingCarousel.selectIndex(idx, animate);
        }
        updateOnboardingCta(
                idx,
                com.edisound.player.ui.widget.SkinCarouselOnboardingView.ACCENTS[idx],
                com.edisound.player.ui.widget.SkinCarouselOnboardingView.TITLES[idx]);
    }

    private void confirmOnboardingSkin() {
        if (mOnboardingSelectedIdx < 0) mOnboardingSelectedIdx = 0;
        String chosenSkin = ThemeUtils.SKIN_DEFAULT;
        if (mOnboardingSelectedIdx == 1) chosenSkin = ThemeUtils.SKIN_TURNTABLE_AIR;
        else if (mOnboardingSelectedIdx == 2) chosenSkin = ThemeUtils.SKIN_ZUNE_3D;

        ThemeUtils.setSkinsUnlocked(this, true);
        ThemeUtils.setPlayerSkin(this, chosenSkin);
        ThemeUtils.setHasSelectedInitialSkin(this, true);
        mActivePlayerSkin = chosenSkin;
        applyPlayerSkin();

        if (mOnboardingCarousel != null) {
            mOnboardingCarousel.releaseResources();
        }

        if (mOnboardingOverlay != null) {
            mOnboardingOverlay.animate()
                    .alpha(0f)
                    .setDuration(180L)
                    .withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            if (mOnboardingOverlay != null) {
                                mOnboardingOverlay.setVisibility(View.GONE);
                            }
                            if (!mActivityDestroyed && !isFinishing()) {
                                checkInitialFolder();
                            }
                        }
                    })
                    .start();
        } else {
            checkInitialFolder();
        }
    }

    private void safeTogglePlayPause() {
        if (!mIsBound || mService == null) return;
        try {
            if (mService.isPlaying() && mViewTaMarketOscilloscope != null) {
                mViewTaMarketOscilloscope.freezeBeforePause();
            }
            mService.togglePlayPause();
        } catch (Throwable t) {
            App.recordCaughtCrash(this, "safeTogglePlayPause", t);
        }
    }

    public void showSleepTimerDialog() {
        try {
            SleepTimerDialogFragment dialog = new SleepTimerDialogFragment();
            dialog.show(getSupportFragmentManager(), "SleepTimerDialogFragment");
        } catch (Exception e) {
            android.util.Log.w("MainActivity", "Failed to show SleepTimerDialogFragment: " + e.getMessage());
        }
    }

    public PlaybackService getPlaybackService() {
        return mService;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (isInputActive()) {
            return super.onKeyDown(keyCode, event);
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void onBackPressed() {
        // If search bar is open, close search first
        if (mLayoutSearchBar != null && mLayoutSearchBar.getVisibility() == View.VISIBLE) {
            closeSearch();
            return;
        }

        if (ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin)) {
            if (mLayoutTaSearchBar != null && mLayoutTaSearchBar.getVisibility() == View.VISIBLE) {
                mLayoutTaSearchBar.setVisibility(View.GONE);
                if (mEditTaSearch != null) mEditTaSearch.setText("");
                return;
            }
            if (mFlipperTaMain != null) {
                int cur = mFlipperTaMain.getDisplayedChild();
                if (cur == 4) {
                    showTaPage(mTaPreviousPage >= 0 && mTaPreviousPage < 4 ? mTaPreviousPage : 0);
                    return;
                } else if (cur == 1 && mFlipperTaCards != null && mFlipperTaCards.getDisplayedChild() != 0) {
                    mFlipperTaCards.setDisplayedChild(0);
                    return;
                } else if (cur == 3 && mFlipperTaSettings != null && mFlipperTaSettings.getDisplayedChild() != 0) {
                    mFlipperTaSettings.setDisplayedChild(0);
                    return;
                } else if (cur != 0) {
                    showTaPage(0);
                    return;
                }
            }
            super.onBackPressed();
            return;
        }
        if (ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin)) {
            if (handleZuneBack()) {
                return;
            }
            super.onBackPressed();
            return;
        }

        if (mViewFlipper != null) {
            int currentChild = mViewFlipper.getDisplayedChild();
            if (currentChild == PAGE_LYRICS) {
                showPage(PAGE_NOW_PLAYING);
            } else if (currentChild == PAGE_NOW_PLAYING) {
                showPage(PAGE_LIBRARY);
            } else {
                if (mFlipperLibraryTabs != null && mFlipperLibraryTabs.getDisplayedChild() != 0) {
                    selectLibraryTab(0);
                    return;
                }
                moveTaskToBack(true);
            }
        } else {
            moveTaskToBack(true);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!mIsBound) {
            Intent serviceIntent = new Intent(this, PlaybackService.class);
            bindService(serviceIntent, mConnection, Context.BIND_AUTO_CREATE);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        // Check if theme has changed in Settings
        String currentTheme = ThemeUtils.getTheme(this);
        if (!currentTheme.equals(mActiveTheme)) {
            mActiveTheme = currentTheme;
            finish();
            startActivity(getIntent());
            return;
        }

        // Check if player mode has changed
        boolean isRetro = ThemeUtils.isRetroMode(this);
        if (isRetro != mIsCurrentlyRetro) {
            mIsCurrentlyRetro = isRetro;
            mActivePlayerMode = isRetro ? ThemeUtils.MODE_RETRO : ThemeUtils.MODE_DEFAULT;
            updatePlayerModeStyle();
        }

        boolean openSkins = ThemeUtils.consumePendingOpenSkinsMenu(this);
        String playerSkin = ThemeUtils.getPlayerSkin(this);
        if (!playerSkin.equals(mActivePlayerSkin)) {
            mActivePlayerSkin = playerSkin;
            applyPlayerSkin();
        }
        if (openSkins) {
            navigateToActiveSkinSkinsMenu();
        }

        applyRetroDeckAccent();
        if (ThemeUtils.SKIN_ZUNE_3D.equals(mActivePlayerSkin)) {
            if (mViewZuneKenBurns != null) mViewZuneKenBurns.resumeMotion();
            restartZuneWallpaperShuffleIfNeeded();
            updateZuneScanBanner();
        } else if (ThemeUtils.SKIN_TURNTABLE_AIR.equals(mActivePlayerSkin)) {
            updateTaScanBanner();
        }

        syncWithService();
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopPlaybackUiLoops();
        if (mViewZuneKenBurns != null) {
            mViewZuneKenBurns.pauseMotion();
        }
        if (mIsBound && mService != null) {
            mService.saveLastPlayedState();
        }
    }

    @Override
    protected void onStop() {
        stopPlaybackUiLoops();
        super.onStop();
    }

    private void stopPlaybackUiLoops() {
        stopTurntableAnimation();
        if (mViewTaMarketOscilloscope != null) {
            mViewTaMarketOscilloscope.setPlaying(false);
        }
        mHandler.removeCallbacksAndMessages(null);
        lyricHandler.removeCallbacksAndMessages(null);
        if (currentScrollAnimator != null) {
            currentScrollAnimator.cancel();
            currentScrollAnimator = null;
        }
        if (currentWaveAnimator != null) {
            currentWaveAnimator.cancel();
            currentWaveAnimator = null;
        }
        if (mLyricsAdapter != null) mLyricsAdapter.cancelVisibleAnimations();
        UiMicroAnim.cancelAll(
                mContainerDefaultEdisound, mContainerTurntableAir, mContainerZune3D,
                mTxtTaTitle, mTxtTaArtist, mImgTaMiniArt,
                mTxtZuneMainTitle, mTxtZuneMainArtist,
                mTxtTaMktPrice, mViewTaMarketOscilloscope);
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        AlbumArtMemoryCache.getInstance().trimMemory(level);
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
                || level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            AlbumArtHelper.getInstance(this).clearTransientCaches();
            MarketAssetsData.clearIconCache();
        }
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        AlbumArtMemoryCache.getInstance().evictAll();
        AlbumArtHelper.getInstance(this).clearTransientCaches();
        MarketAssetsData.clearIconCache();
    }

    @Override
    protected void onDestroy() {
        mActivityDestroyed = true;
        mHomeStatsHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
        stopPlaybackUiLoops();
        stopTrackScopedWork();
        if (mTurntableDiscAnimator != null) {
            mTurntableDiscAnimator.cancel();
            mTurntableDiscAnimator = null;
        }
        if (mViewTaFrostedTurntable != null) {
            mViewTaFrostedTurntable.releaseResources();
        }
        if (mViewTaMarketOscilloscope != null) {
            mViewTaMarketOscilloscope.releaseResources();
        }
        if (mCarouselTaCards != null) {
            mCarouselTaCards.releaseResources();
        }
        if (mViewZuneWallCoverflow != null) {
            mViewZuneWallCoverflow.releaseResources();
        }
        if (mViewZuneCoverflow3D != null) {
            mViewZuneCoverflow3D.releaseResources();
        }
        if (mViewZuneKenBurns != null) {
            mViewZuneKenBurns.releaseResources();
        }
        if (mViewZuneLyricWave != null) {
            mViewZuneLyricWave.releaseResources();
        }
        try {
            mZuneWallCoordinatorExecutor.shutdown();
        } catch (RuntimeException ignored) { }
        try {
            mZuneWallExecutor.shutdown();
        } catch (RuntimeException ignored) { }
        try {
            unregisterReceiver(mReceiver);
        } catch (Exception ignored) {}
        if (mIsBound) {
            unbindService(mConnection);
            mIsBound = false;
        }
        mRepository.removeObserver(this);
        if (mPlaybackStats != null) {
            final PlaybackStatsStore stats = mPlaybackStats;
            try {
                mHomeStatsExecutor.execute(new Runnable() { @Override public void run() { try { stats.close(); } catch (Exception ignored) { } } });
                mHomeStatsExecutor.shutdown();
            } catch (RuntimeException ignored) { }
        }
    }
}
