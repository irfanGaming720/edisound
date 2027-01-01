<p align="center">
  <img src="edisound_icon_1024.png" width="128" height="128" alt="EdiSound Icon" />
</p>

<h1 align="center">EdiSound</h1>

<p align="center">
  <strong>Offline Music Player crafted for BlackBerry 10 Android Runtime (Android 4.3 / API 18)</strong><br />
  <sub>Pure Java 7 · Native Opus Decoding · Multi-Skin UI · Zero AndroidX</sub>
</p>

<p align="center">
  <a href="README.md"><strong>English</strong></a> · <a href="README.id.md">Bahasa Indonesia</a>
</p>

---

## Overview

**EdiSound** is a lightweight, offline-first local music player built specifically for **BlackBerry 10** devices running the **Android 4.3 (Jelly Bean / API 18)** runtime—including **1:1 square displays (`720x720`)** and **full-touch portrait displays (`720x1280`)**.

It pairs modern multi-skin interfaces and smooth hardware-friendly micro-animations with strict Dalvik heap discipline (zero AndroidX, zero Jetpack Compose, zero runtime bloat) and direct native **Opus** decoding via JNI.

---

## Features

### Multi-Skin Interface (Selectable Onboarding + Live Switcher)
On first launch, a clean **Hero Carousel** lets you pick your default skin right away, and you can switch skins anytime from **Settings → Appearance → Skins** after completing your first library scan:

1. **EdiSound Default Mode**
   - Clean, dark minimalist interface with `DIRECT` audio badges, rounded album art, `Home` / `Playlists` / `Songs` navigation, synced lyrics, in-Settings media **Volume** slider, and dynamic vertical scaling for both `1:1` and portrait screens.
   - Includes **Retro Deck Mode**, a classic terminal/DAP display using the exact **Campbell Powershell** color scheme (Windows Terminal built-in palette).
2. **Turntable Air**
   - Bright studio-white analog deck with an animated spinning vinyl platter and tonearm, synchronized lyrics, dedicated playlists hub, and a **Market Mode** live audio visualizer (`BASS`, `MID`, `FULL`, `WAVE`, `MAX`) inspired by financial ticker charts.
3. **Zune 3D**
   - Futuristic dark Zune-inspired interface with a 3D Cover Flow **Album Wall**, customizable photo wallpaper mode, inline lyrics, optical trackpad / rotary wheel navigation, and a touch-friendly **Virtual Rotary Wheel** on full-touch portrait (`aspectRatio > 1.25`) screens.

### Audio Engine & Format Support
- **Supported formats:** `OPUS`, `FLAC`, `MP3`, `M4A`, `OGG`, `WAV`.
- **Direct playback (`DIRECT`):** Android 4.3 lacks a built-in Opus decoder, so EdiSound ships a dedicated JNI native bridge (`libopus` / `libopusfile`) streaming raw 16-bit PCM directly into `AudioTrack`.
- **Standard formats:** Handled by `MediaPlayerEngine` with `PARTIAL_WAKE_LOCK`, background foreground service (`PlaybackService`), audio focus handling, unplug-to-pause (`ACTION_AUDIO_BECOMING_NOISY`), and clean teardown when closed from recents (`onTaskRemoved` + `android:stopWithTask="true"`).
- **Real-time FFT visualizer across all formats:** In addition to native Opus telemetry, `SidecarPcmAnalyzer` decodes PCM frames silently (`MediaExtractor`/`MediaCodec` and direct WAV reader) synced to playback position using the exact same 1024-pt Hann-windowed Radix-2 FFT pipeline for **Market Mode**.

### Unified Library & Uncompressed Artwork Pipeline
- One shared **10-track parallel batch scanner** (`UnifiedLibraryScanner`) indexes audio metadata and extracts full-resolution embedded cover art (or `cover.jpg` / `folder.jpg`) into `filesDir/album_art_cache/` **once during folder scan/sync**.
- Zero `.opus` artwork parsing or lossy re-compression at startup, skin switching, or album wall scrolling.
- Centralized `AlbumArtMemoryCache` (`LruCache` capped at 1/8th heap) with `inSampleSize` downsampling and `RGB_565` decoding to prevent `OutOfMemoryError` on BlackBerry 10's strict Dalvik heap.

### Synced Lyrics & Playback Tools
- Parses local `.lrc` files with binary search syncing and click-to-seek.
- Multi-playlist support, favorites, most-played / recently-played tracking, shuffle, repeat, and sleep timer.
- Global in-app crash logger writing stack traces to `last_crash.txt` with a recovery dialog on next launch.

---

## Technical Specifications

| Parameter | Value |
|---|---|
| **Package** | `com.edisound.player` |
| **Current Version** | `1.0.01` (`versionCode 2`) |
| **Min / Target SDK** | `minSdkVersion 18` / `targetSdkVersion 18` (Android 4.3 Jelly Bean) |
| **Compile SDK** | `compileSdkVersion 28` |
| **Language / Bytecode** | Java 7 (`JavaVersion.VERSION_1_7`) |
| **Native ABI** | `armeabi-v7a` (`noCompress 'so'`, prebuilt native Opus libraries) |
| **Support Libraries** | `appcompat-v7`, `support-v4` (no AndroidX) |
| **Signing (Debug / BB10)** | V1 JAR signing enabled, V2 disabled |

---

## Architecture Overview

```
                     ┌──────────────────────┐
                     │   PlaybackService    │
                     └──────────┬───────────┘
                                │
                          [AudioEngine]
                                │
              ┌─────────────────┴─────────────────┐
              ▼                                   ▼
┌───────────────────────────┐       ┌──────────────────────────┐
│    MediaPlayerEngine      │       │  OpusAudioTrackEngine    │
│ (MP3, FLAC, M4A, OGG, WAV)│       │     (Format .opus)       │
└───────────────────────────┘       └────────────┬─────────────┘
                                                 │ JNI Bridge
                                    ┌────────────▼─────────────┐
                                    │   opus_bridge.c          │
                                    │  (libopus / libopusfile) │
                                    └────────────┬─────────────┘
                                                 │ 16-bit PCM
                                    ┌────────────▼─────────────┐
                                    │ android.media.AudioTrack │
                                    └──────────────────────────┘
```

### Project Structure

```
EdiSound/
├── LICENSE                              # MIT License
├── edisound_icon_1024.png               # Master app icon (1024x1024)
├── docs/images/                         # README comparison screenshots
├── build.gradle                         # Root Gradle configuration
├── settings.gradle                      # Module definition (:app)
├── gradle.properties                    # android.useAndroidX=false
└── app/
    ├── build.gradle                     # API 18 / Java 7 / V1 signing / armeabi-v7a
    └── src/main/
        ├── AndroidManifest.xml          # Permissions, components, @mipmap/ic_launcher
        ├── jni/                         # Native C Opus decoder (libopus / libopusfile)
        ├── java/com/edisound/player/
        │   ├── data/                    # UnifiedLibraryScanner, MusicRepository, DB, playlists
        │   ├── engine/                  # AudioEngine, MediaPlayerEngine, OpusAudioTrackEngine
        │   ├── lyrics/                  # LrcParser, LyricsResolver, LyricsAdapter
        │   ├── model/                   # Track, LyricLine
        │   ├── service/                 # PlaybackService, PlayQueueManager, MediaButtonReceiver
        │   ├── skins/
        │   │   ├── turntable/           # FrostedTurntableView, MarketOscilloscopeView, carousel
        │   │   └── zune/                # CoverFlow, rotary wheel & trackpad decoders
        │   ├── ui/                      # MainActivity, SettingsActivity, adapters, widgets
        │   └── utils/                   # ThemeUtils, AlbumArtMemoryCache, CrashLogWriter
        └── res/
            ├── mipmap-*/ic_launcher.png # Launcher icons (mdpi–xxxhdpi)
            ├── drawable/                # XML shapes, seekbars, icons
            ├── drawable-nodpi/          # Density-independent image assets
            ├── color/                   # Color state lists
            ├── layout/                  # Responsive 1:1 & portrait skin layouts
            └── values/                  # colors.xml, strings.xml, styles.xml
```

---

## Building from Source

### Prerequisites
- **JDK 8** (targeting Java 7 bytecode)
- **Android SDK** with API 28 platform and Build Tools

### Build Debug APK (Windows PowerShell)
```powershell
$env:JAVA_HOME = "path\to\jdk8"
.\gradlew.bat clean assembleDebug --no-daemon --stacktrace
```

Output APK will be generated at:
```
app/build/outputs/apk/debug/app-debug.apk
```

### Installing on BlackBerry 10
1. Enable **Development Mode** in **Settings → Security and Privacy → Development Mode**.
2. Transfer `app-debug.apk` to your device (or install via `adb install -r app-debug.apk` / Sachesi).
3. Open the APK from File Manager on your BlackBerry and tap **Install**.

---

## Known Issues

### LRCLIB Lyrics Matching Is Sensitive to Audio File Metadata
When fetching online synced lyrics from **LRCLIB**, matching accuracy depends heavily on clean track metadata (`title`, `artist`, and exact duration). Audio files downloaded from random/sketchy websites often contain stripped, altered, or mismatched tags, which can cause LRCLIB to return the wrong song's lyrics.

**Recommended tools for downloading cleanly tagged audio:**
- **Windows:** [jely2002/youtube-dl-gui](https://github.com/jely2002/youtube-dl-gui) *(Open Video Downloader — cross-platform GUI powered by `yt-dlp`, Tauri, Vue & TypeScript)*
- **Mobile (Android):** [deniscerri/ytdlnis](https://github.com/deniscerri/ytdlnis) *(YTDLnis — full-featured audio/video downloader using `yt-dlp`)*

**Comparison (same song on device):**

| Unreliable Web Download *(wrong lyrics)* | Recommended Tool *(accurate synced lyrics)* |
| :---: | :---: |
| <img src="docs/images/lrclib-mismatch.jpg" width="280" alt="LRCLIB mismatch from unreliable web source" /> | <img src="docs/images/lrclib-matched.jpg" width="280" alt="LRCLIB accurate synced lyrics from recommended source" /> |

---

## FAQ

### Why is there no Equalizer?
Earlier development builds experimented with a 5-band Equalizer / DSP layer, which was removed for the `1.0.00` release. Unlike modern Android releases (with richer `AudioEffect` / system DSP APIs and unrestricted audio routing), the **Android 4.3 (API 18) runtime sandbox** on legacy devices severely restricts `android.media.audiofx.Equalizer`—causing negligible, inconsistent, or non-functional audio changes across players. Keeping playback in pure `DIRECT` mode ensures clean, stable, unaltered audio output across all skins.

---

## License

This project is licensed under the **MIT License** — see the [LICENSE](LICENSE) file for details.
