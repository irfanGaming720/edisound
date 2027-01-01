package com.edisound.skin.zune3d.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import com.edisound.skin.zune3d.adapter.AudioEngineAdapter;
import com.edisound.skin.zune3d.adapter.EqualizerAdapter;
import com.edisound.skin.zune3d.adapter.LibraryStorageAdapter;
import com.edisound.skin.zune3d.adapter.LyricsProvider;
import com.edisound.skin.zune3d.adapter.PlatformUiAdapter;
import com.edisound.skin.zune3d.input.ZuneInputController;
import com.edisound.skin.zune3d.input.ZuneInputListener;
import com.edisound.skin.zune3d.lyrics.LyricWaveEngine;
import com.edisound.skin.zune3d.model.PlaybackState;
import com.edisound.skin.zune3d.physics.CoverFlowPhysicsEngine;

/**
 * Native Android View host for Zune 3D Skin UI.
 *
 * Enforces:
 * 1. 720x720 1:1 Aspect ratio measurement.
 * 2. 60fps render delegation to ZuneCanvasRenderer without onDraw garbage collection.
 * 3. Physical QWERTY & Rotary dial KeyEvent translation to ZuneInputController.
 * 4. Strict Input Lock in Now Playing mode:
 *    When on Now Playing, rotary ring and arrows are ignored; only Space (Play/Pause),
 *    Backspace/Escape (Exit), and touch on scrubber/controls are processed.
 * 5. MotionEvent gesture processing:
 *    - Drag distance < 6.0px: Click/Tap
 *    - Drag distance >= 6.0px: Drag/Scroll
 * 6. Modal hierarchy integration with BackspaceLifoStack (70% QRIS Zoom Lightbox).
 *
 * Compatible with pure Java 7 and Android API 18+ (Android 4.3 / BlackBerry 10 runtime).
 */
public class Zune3DView extends View implements ZuneInputListener {

    private final ZuneTheme theme;
    private final ZuneCanvasRenderer renderer;
    private ZuneInputController inputController;
    private CoverFlowPhysicsEngine coverFlowEngine;

    private AudioEngineAdapter audioEngine;
    private EqualizerAdapter equalizer;
    private LibraryStorageAdapter libraryStorage;
    private PlatformUiAdapter platformUi;

    // Gesture tracking state
    private float touchDownX = 0.0f;
    private float touchDownY = 0.0f;
    private long touchDownTime = 0L;
    private float dragStartScrollPos = 0.0f;
    private boolean hasMovedPastThreshold = false;
    private boolean isScrubbing = false;

    // Frame animation timing
    private long lastFrameTimeNs = 0L;
    private final Runnable animationTick = new Runnable() {
        @Override
        public void run() {
            long now = System.nanoTime();
            if (lastFrameTimeNs > 0L) {
                float dt = (now - lastFrameTimeNs) / 1000000000.0f;
                if (coverFlowEngine != null && renderer.getCurrentScreen() == ZuneScreenMode.COVERFLOW) {
                    boolean animating = coverFlowEngine.updatePhysics(dt);
                    if (animating) {
                        invalidate();
                        post(animationTick);
                        lastFrameTimeNs = now;
                        return;
                    }
                }
            }
            lastFrameTimeNs = 0L;
        }
    };

    public Zune3DView(Context context) {
        this(context, null);
    }

    public Zune3DView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public Zune3DView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);

        setFocusable(true);
        setFocusableInTouchMode(true);

        this.theme = new ZuneTheme(context);
        this.renderer = new ZuneCanvasRenderer(context, theme);
        this.coverFlowEngine = new CoverFlowPhysicsEngine(10);
        this.renderer.setCoverFlowEngine(coverFlowEngine);

        this.inputController = new ZuneInputController(this);
        this.renderer.setInputController(inputController);
    }

    public ZuneCanvasRenderer getRenderer() {
        return renderer;
    }

    public ZuneInputController getInputController() {
        return inputController;
    }

    public CoverFlowPhysicsEngine getCoverFlowEngine() {
        return coverFlowEngine;
    }

    public void setAudioEngine(AudioEngineAdapter audioEngine) {
        this.audioEngine = audioEngine;
        this.renderer.setAudioEngine(audioEngine);
    }

    public void setEqualizer(EqualizerAdapter equalizer) {
        this.equalizer = equalizer;
        this.renderer.setEqualizer(equalizer);
    }

    public void setLibraryStorage(LibraryStorageAdapter libraryStorage) {
        this.libraryStorage = libraryStorage;
        this.renderer.setLibraryStorage(libraryStorage);
    }

    public void setLyricsProvider(LyricsProvider lyricsProvider) {
        this.renderer.setLyricsProvider(lyricsProvider);
    }

    public void setPlatformUi(PlatformUiAdapter platformUi) {
        this.platformUi = platformUi;
        this.renderer.setPlatformUi(platformUi);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int heightMode = MeasureSpec.getMode(heightMeasureSpec);
        int heightSize = MeasureSpec.getSize(heightMeasureSpec);

        int chosenSize = ZuneCanvasRenderer.VIEWPORT_SIZE; // 720
        if (widthMode == MeasureSpec.EXACTLY && heightMode == MeasureSpec.EXACTLY) {
            chosenSize = Math.min(widthSize, heightSize);
        } else if (widthMode == MeasureSpec.EXACTLY) {
            chosenSize = widthSize;
        } else if (heightMode == MeasureSpec.EXACTLY) {
            chosenSize = heightSize;
        }

        setMeasuredDimension(chosenSize, chosenSize);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        renderer.render(canvas, getWidth(), getHeight());
    }

    private void requestContinuousAnimation() {
        if (lastFrameTimeNs == 0L) {
            lastFrameTimeNs = System.nanoTime();
            post(animationTick);
        }
    }

    // =========================================================================
    // PHYSICAL QWERTY KEYBOARD EVENT DISPATCHING
    // =========================================================================

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        String keyStr = mapKeyCodeToString(keyCode, event);
        if (keyStr != null) {
            long nowMs = event.getEventTime();
            boolean handled = inputController.handleKeyDown(keyStr, nowMs);
            if (handled) {
                invalidate();
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        String keyStr = mapKeyCodeToString(keyCode, event);
        if (keyStr != null) {
            long nowMs = event.getEventTime();
            boolean handled = inputController.handleKeyUp(keyStr, nowMs);
            if (handled) {
                invalidate();
                return true;
            }
        }
        return super.onKeyUp(keyCode, event);
    }

    private String mapKeyCodeToString(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_Y: return "y";
            case KeyEvent.KEYCODE_U: return "u";
            case KeyEvent.KEYCODE_J: return "j";
            case KeyEvent.KEYCODE_N: return "n";
            case KeyEvent.KEYCODE_B: return "b";
            case KeyEvent.KEYCODE_V: return "v";
            case KeyEvent.KEYCODE_C: return "c";
            case KeyEvent.KEYCODE_F: return "f";
            case KeyEvent.KEYCODE_R: return "r";
            case KeyEvent.KEYCODE_T: return "t";

            case KeyEvent.KEYCODE_SPACE: return " ";
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_DPAD_CENTER: return "enter";

            case KeyEvent.KEYCODE_DEL:
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_ESCAPE: return "backspace";

            case KeyEvent.KEYCODE_DPAD_LEFT: return "arrowleft";
            case KeyEvent.KEYCODE_DPAD_RIGHT: return "arrowright";
            case KeyEvent.KEYCODE_DPAD_UP: return "arrowup";
            case KeyEvent.KEYCODE_DPAD_DOWN: return "arrowdown";

            case KeyEvent.KEYCODE_M: return "m";
            default:
                if (event != null && event.getUnicodeChar() != 0) {
                    return String.valueOf((char) event.getUnicodeChar());
                }
                return null;
        }
    }

    // =========================================================================
    // TOUCH GESTURE & MOTION EVENT DISPATCHING (<6px TAP vs >=6px DRAG)
    // =========================================================================

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX();
        float y = event.getY();
        int action = event.getActionMasked();

        // 1. If QRIS Modal Lightbox is open, any tap outside or inside closes it
        if (renderer.isQrisModalOpen()) {
            if (action == MotionEvent.ACTION_UP) {
                renderer.setQrisModalOpen(false);
                invalidate();
            }
            return true;
        }

        switch (action) {
            case MotionEvent.ACTION_DOWN:
                touchDownX = x;
                touchDownY = y;
                touchDownTime = event.getEventTime();
                hasMovedPastThreshold = false;
                isScrubbing = false;

                if (renderer.getCurrentScreen() == ZuneScreenMode.COVERFLOW) {
                    dragStartScrollPos = coverFlowEngine.getCurrentPos();
                    coverFlowEngine.setDragging(true);
                } else if (renderer.getCurrentScreen() == ZuneScreenMode.NOW_PLAYING) {
                    // Check if touching scrubber bar (y around height - 150)
                    float barY = getHeight() - 150.0f;
                    if (y >= barY - 20.0f && y <= barY + 26.0f && x >= 36.0f && x <= 684.0f) {
                        isScrubbing = true;
                        handleScrubberSeek(x);
                    }
                }
                return true;

            case MotionEvent.ACTION_MOVE:
                float dx = x - touchDownX;
                float dy = y - touchDownY;

                if (!hasMovedPastThreshold) {
                    if (Math.hypot(dx, dy) >= CoverFlowPhysicsEngine.CLICK_THRESHOLD_PX) {
                        hasMovedPastThreshold = true;
                    }
                }

                if (hasMovedPastThreshold) {
                    if (renderer.getCurrentScreen() == ZuneScreenMode.COVERFLOW) {
                        coverFlowEngine.onDrag(dx, dragStartScrollPos);
                        invalidate();
                    } else if (renderer.getCurrentScreen() == ZuneScreenMode.NOW_PLAYING && isScrubbing) {
                        handleScrubberSeek(x);
                    }
                }
                return true;

            case MotionEvent.ACTION_UP:
                if (renderer.getCurrentScreen() == ZuneScreenMode.COVERFLOW) {
                    coverFlowEngine.setDragging(false);
                    requestContinuousAnimation();
                }

                if (!hasMovedPastThreshold) {
                    // TRUE TAP / CLICK GESTURE (< 6px movement)
                    handleTapGesture(touchDownX, touchDownY);
                }

                isScrubbing = false;
                invalidate();
                return true;

            case MotionEvent.ACTION_CANCEL:
                if (renderer.getCurrentScreen() == ZuneScreenMode.COVERFLOW) {
                    coverFlowEngine.setDragging(false);
                    requestContinuousAnimation();
                }
                isScrubbing = false;
                return true;
        }

        return super.onTouchEvent(event);
    }

    private void handleScrubberSeek(float touchX) {
        if (audioEngine == null) return;
        PlaybackState state = audioEngine.getPlaybackState();
        if (state == null) return;

        float ratio = LyricWaveEngine.calculateScrubRatio(touchX, 36.0f, 648.0f);
        long targetMs = (long) (ratio * state.getDurationMs());
        audioEngine.seekTo(targetMs);
        invalidate();
    }

    private void handleTapGesture(float tapX, float tapY) {
        ZuneScreenMode screen = renderer.getCurrentScreen();

        if (screen == ZuneScreenMode.PANORAMA) {
            handlePanoramaTap(tapX, tapY);
        } else if (screen == ZuneScreenMode.COVERFLOW) {
            handleCoverFlowTap(tapX, tapY);
        } else if (screen == ZuneScreenMode.NOW_PLAYING) {
            handleNowPlayingTap(tapX, tapY);
        } else if (screen == ZuneScreenMode.SETTINGS_SUPPORT) {
            handleSupportTap(tapX, tapY);
        } else {
            // General sub-views: top left ◀ BACK button
            if (tapX <= 120.0f && tapY <= 80.0f) {
                onBack();
            }
        }
    }

    private void handlePanoramaTap(float tapX, float tapY) {
        // Section selection from item row
        float startY = 210.0f;
        float rowHeight = 60.0f;

        if (tapY >= startY && tapY <= startY + 7 * rowHeight) {
            int clickedRow = (int) ((tapY - startY) / rowHeight);
            int activeSec = inputController.getActiveSectionIndex();
            inputController.setSelectedItemIndex(activeSec, clickedRow);

            // Execute selection
            onSelect();
        }
    }

    private void handleCoverFlowTap(float tapX, float tapY) {
        float cx = getWidth() / 2.0f;
        float cy = getHeight() / 2.0f - 30.0f;

        // If tapped in center area (within 130px of center)
        if (Math.abs(tapX - cx) <= 130.0f && Math.abs(tapY - cy) <= 130.0f) {
            // Center album tapped -> Open Now Playing!
            renderer.setCurrentScreen(ZuneScreenMode.NOW_PLAYING);
            invalidate();
        } else if (tapX < cx - 130.0f) {
            // Left flank tapped -> animate previous album to center
            coverFlowEngine.setTargetPos(coverFlowEngine.getTargetPos() - 1);
            requestContinuousAnimation();
        } else if (tapX > cx + 130.0f) {
            // Right flank tapped -> animate next album to center
            coverFlowEngine.setTargetPos(coverFlowEngine.getTargetPos() + 1);
            requestContinuousAnimation();
        }
    }

    private void handleNowPlayingTap(float tapX, float tapY) {
        float height = getHeight();

        // 1. Back button (top left)
        if (tapX <= 120.0f && tapY <= 80.0f) {
            onBack();
            return;
        }

        // 2. Lyrics button (center row y around 385..420)
        float btnY = 95.0f + 260.0f + 105.0f;
        if (tapY >= btnY && tapY <= btnY + 36.0f) {
            if (tapX >= getWidth() / 2.0f - 50.0f && tapX <= getWidth() / 2.0f + 50.0f) {
                renderer.setCurrentScreen(ZuneScreenMode.LYRICS);
                invalidate();
                return;
            }
        }

        // 3. Transport buttons: [⏮] [Play/Pause] [⏭]
        float ctrlY = height - 60.0f;
        if (tapY >= ctrlY - 32.0f && tapY <= ctrlY + 32.0f) {
            if (Math.abs(tapX - getWidth() / 2.0f) <= 32.0f) {
                // Play / Pause
                if (audioEngine != null) audioEngine.togglePlayPause();
                invalidate();
            } else if (tapX >= getWidth() / 2.0f - 140.0f && tapX <= getWidth() / 2.0f - 80.0f) {
                // Prev
                if (audioEngine != null) audioEngine.prevTrack();
                invalidate();
            } else if (tapX >= getWidth() / 2.0f + 80.0f && tapX <= getWidth() / 2.0f + 140.0f) {
                // Next
                if (audioEngine != null) audioEngine.nextTrack();
                invalidate();
            }
        }
    }

    private void handleSupportTap(float tapX, float tapY) {
        // 1. Back button
        if (tapX <= 120.0f && tapY <= 80.0f) {
            onBack();
            return;
        }

        // 2. QRIS Thumbnail Card (x=50..250, y=265..465)
        if (tapX >= 50.0f && tapX <= 250.0f && tapY >= 265.0f && tapY <= 465.0f) {
            renderer.setSelectedSupportIndex(0);
            renderer.setQrisModalOpen(true);
            invalidate();
            return;
        }

        // 3. SociaBuzz Button (x=280..680, y=410..455)
        if (tapX >= 280.0f && tapX <= getWidth() - 40.0f && tapY >= 410.0f && tapY <= 455.0f) {
            renderer.setSelectedSupportIndex(1);
            if (platformUi != null) {
                platformUi.openExternalUrl("https://sociabuzz.com/irfanae");
            }
            return;
        }

        // 4. Bottom Back Button (y around getHeight() - 80)
        if (tapY >= getHeight() - 80.0f && tapY <= getHeight() - 30.0f) {
            onBack();
        }
    }

    // =========================================================================
    // ZUNE INPUT LISTENER CALLBACKS
    // =========================================================================

    @Override
    public void onStepForward(int steps) {
        if (renderer.getCurrentScreen() == ZuneScreenMode.COVERFLOW) {
            coverFlowEngine.setTargetPos(coverFlowEngine.getTargetPos() + steps);
            requestContinuousAnimation();
        }
        invalidate();
    }

    @Override
    public void onStepBackward(int steps) {
        if (renderer.getCurrentScreen() == ZuneScreenMode.COVERFLOW) {
            coverFlowEngine.setTargetPos(coverFlowEngine.getTargetPos() - steps);
            requestContinuousAnimation();
        }
        invalidate();
    }

    @Override
    public void onSelect() {
        if (renderer.isQrisModalOpen()) {
            renderer.setQrisModalOpen(false);
            invalidate();
            return;
        }

        ZuneScreenMode screen = renderer.getCurrentScreen();
        if (screen == ZuneScreenMode.PANORAMA) {
            int sec = inputController.getActiveSectionIndex();
            int item = inputController.getSelectedItemIndex(sec);

            if (sec == ZuneInputController.SECTION_MUSIC) {
                if (item == 0) {
                    renderer.setCurrentScreen(ZuneScreenMode.COVERFLOW);
                } else if (item == 3) {
                    renderer.setCurrentScreen(ZuneScreenMode.NOW_PLAYING);
                }
            } else if (sec == ZuneInputController.SECTION_SETTINGS) {
                switch (item) {
                    case 0: renderer.setCurrentScreen(ZuneScreenMode.SETTINGS_SKINS); break;
                    case 1: renderer.setCurrentScreen(ZuneScreenMode.SETTINGS_EQUALIZER); break;
                    case 2: renderer.setCurrentScreen(ZuneScreenMode.SETTINGS_STORAGE); break;
                    case 3: renderer.setCurrentScreen(ZuneScreenMode.SETTINGS_BRIGHTNESS); break;
                    case 4: renderer.setCurrentScreen(ZuneScreenMode.SETTINGS_KEYBOARD); break;
                    case 5: renderer.setCurrentScreen(ZuneScreenMode.SETTINGS_ABOUT); break;
                    case 6: renderer.setCurrentScreen(ZuneScreenMode.SETTINGS_SUPPORT); break;
                }
            } else if (sec == ZuneInputController.SECTION_NOW_PLAYING) {
                renderer.setCurrentScreen(ZuneScreenMode.NOW_PLAYING);
            }
        } else if (screen == ZuneScreenMode.COVERFLOW) {
            renderer.setCurrentScreen(ZuneScreenMode.NOW_PLAYING);
        } else if (screen == ZuneScreenMode.SETTINGS_SUPPORT) {
            if (renderer.getSelectedSupportIndex() == 0) {
                renderer.setQrisModalOpen(true);
            } else if (renderer.getSelectedSupportIndex() == 1) {
                if (platformUi != null) {
                    platformUi.openExternalUrl("https://sociabuzz.com/irfanae");
                }
            } else {
                onBack();
            }
        }
        invalidate();
    }

    @Override
    public void onBack() {
        if (renderer.isQrisModalOpen()) {
            renderer.setQrisModalOpen(false);
            invalidate();
            return;
        }

        ZuneScreenMode screen = renderer.getCurrentScreen();
        if (screen != ZuneScreenMode.PANORAMA) {
            renderer.setCurrentScreen(ZuneScreenMode.PANORAMA);
            invalidate();
        }
    }

    @Override
    public void onPlayPause() {
        if (audioEngine != null) {
            audioEngine.togglePlayPause();
            invalidate();
        }
    }

    @Override
    public void onNextTrack() {
        if (audioEngine != null) {
            audioEngine.nextTrack();
            invalidate();
        }
    }

    @Override
    public void onPrevTrack() {
        if (audioEngine != null) {
            audioEngine.prevTrack();
            invalidate();
        }
    }

    @Override
    public void onMenuToggle() {
        if (renderer.getCurrentScreen() != ZuneScreenMode.PANORAMA) {
            renderer.setCurrentScreen(ZuneScreenMode.PANORAMA);
            invalidate();
        }
    }

    @Override
    public void onSectionChanged(int newSectionIndex, int oldSectionIndex) {
        invalidate();
    }

    @Override
    public void onItemSelected(int sectionIndex, int itemIndex) {
        invalidate();
    }
}
