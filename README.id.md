<p align="center">
  <img src="edisound_icon_1024.png" width="128" height="128" alt="Ikon EdiSound" />
</p>

<h1 align="center">EdiSound</h1>

<p align="center">
  <strong>Pemutar Musik Offline untuk BlackBerry 10 Android Runtime (Android 4.3 / API 18)</strong><br />
  <sub>Pure Java 7 · Decoder Opus Native · Multi-Skin UI · Tanpa AndroidX</sub>
</p>

<p align="center">
  <a href="README.md">English</a> · <a href="README.id.md"><strong>Bahasa Indonesia</strong></a>
</p>

---

## Ringkasan

**EdiSound** adalah pemutar musik offline yang ringan dan dirancang khusus untuk perangkat **BlackBerry 10** dengan **Android Runtime 4.3 (Jelly Bean / API 18)** — termasuk **layar persegi 1:1 (`720x720`)** dan **layar sentuh penuh portrait (`720x1280`)**.

Aplikasi ini menggabungkan beberapa pilihan skin modern dan mikro-animasi ringan dengan pengelolaan memori Dalvik yang ketat (tanpa AndroidX, Jetpack Compose, maupun dependensi berat), serta decoder **Opus** native langsung lewat JNI.

---

## Fitur Utama

### Multi-Skin (Onboarding Awal + Ganti Skin Kapan Saja)
Saat pertama kali dibuka, layar **Hero Carousel** memudahkan kamu memilih skin awal. Skin juga bisa diganti kapan saja lewat **Settings → Appearance → Skins** setelah pemindaian library pertama selesai:

1. **EdiSound Default Mode**
   - Tampilan gelap minimalis dengan badge audio `DIRECT`, cover album membulat, navigasi `Home` / `Playlists` / `Songs`, lirik tersinkronisasi, slider **Volume** media di Settings, dan skala vertikal dinamis untuk layar `1:1` maupun portrait.
   - Dilengkapi **Retro Deck Mode** bernuansa terminal klasik menggunakan palet warna **Campbell Powershell** (tema bawaan Windows Terminal).
2. **Turntable Air**
   - Nuansa studio putih terang dengan piringan hitam & tonearm beranimasi, lirik sinkron, hub playlist, serta visualizer audio **Market Mode** (`BASS`, `MID`, `FULL`, `WAVE`, `MAX`) bergaya grafik pasar.
3. **Zune 3D**
   - Antarmuka gelap futuristik ala Zune dengan **Album Wall** 3D Cover Flow, wallpaper foto kustom, lirik inline, dukungan optical trackpad / rotary wheel, serta **Virtual Rotary Wheel** layar sentuh khusus layar portrait (`aspectRatio > 1.25`).

### Audio Engine & Dukungan Format
- **Format yang didukung:** `OPUS`, `FLAC`, `MP3`, `M4A`, `OGG`, `WAV`.
- **Playback langsung (`DIRECT`):** Android 4.3 tidak memiliki decoder Opus bawaan, sehingga EdiSound menyertakan JNI native bridge (`libopus` / `libopusfile`) yang mengalirkan PCM 16-bit langsung ke `AudioTrack`.
- **Format standar:** Dijalankan melalui `MediaPlayerEngine` dengan `PARTIAL_WAKE_LOCK`, foreground service (`PlaybackService`), manajemen audio focus, auto-pause saat earphone dicabut (`ACTION_AUDIO_BECOMING_NOISY`), dan pembersihan bersih saat aplikasi ditutup dari recents (`onTaskRemoved` + `android:stopWithTask="true"`).
- **Visualizer FFT real-time di semua format:** Selain telemetri Opus native, `SidecarPcmAnalyzer` mendekode PCM secara senyap (`MediaExtractor`/`MediaCodec` serta reader WAV langsung) sinkron dengan posisi putar memakai pipeline **1024-pt Hann-windowed Radix-2 FFT** yang sama persis untuk **Market Mode**.

### Unified Library & Cache Artwork Tanpa Kompresi
- Satu scanner terpadu **`UnifiedLibraryScanner`** memindai dalam batch paralel **10 lagu per gelombang** dan mengekstrak cover album resolusi asli (atau `cover.jpg` / `folder.jpg`) ke `filesDir/album_art_cache/` **hanya sekali saat scan/ganti folder**.
- Tidak ada parsing file `.opus` atau kompresi ulang gambar saat aplikasi dibuka, pindah skin, atau menggulir Album Wall.
- `AlbumArtMemoryCache` (`LruCache` dibatasi 1/8 heap) dengan `inSampleSize` dan `RGB_565` untuk mencegah `OutOfMemoryError` pada batas memori BlackBerry 10.

### Lirik Tersinkronisasi & Utilitas
- Mendukung file `.lrc` lokal dengan pencarian biner cepat dan *click-to-seek*.
- Playlist kustom, favorit, statistik *Most Played* / *Recently Played*, shuffle, repeat, dan sleep timer.
- Crash logger internal yang menyimpan stack trace ke `last_crash.txt` dan menampilkan dialog error saat aplikasi dibuka kembali.

---

## Spesifikasi Teknis

| Parameter | Nilai |
|---|---|
| **Package** | `com.edisound.player` |
| **Versi Saat Ini** | `1.0.01` (`versionCode 2`) |
| **Min / Target SDK** | `minSdkVersion 18` / `targetSdkVersion 18` (Android 4.3 Jelly Bean) |
| **Compile SDK** | `compileSdkVersion 28` |
| **Bahasa / Bytecode** | Java 7 (`JavaVersion.VERSION_1_7`) |
| **Native ABI** | `armeabi-v7a` (`noCompress 'so'`, pustaka native Opus siap pakai) |
| **Support Libraries** | `appcompat-v7`, `support-v4` (tanpa AndroidX) |
| **Signing (Debug / BB10)** | V1 JAR signing aktif, V2 nonaktif |

---

## Arsitektur Audio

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

### Struktur Proyek

```
EdiSound/
├── LICENSE                              # Lisensi MIT
├── edisound_icon_1024.png               # Master icon aplikasi (1024x1024)
├── docs/images/                         # Gambar perbandingan README
├── build.gradle                         # Konfigurasi Gradle root
├── settings.gradle                      # Definisi modul (:app)
├── gradle.properties                    # android.useAndroidX=false
└── app/
    ├── build.gradle                     # API 18 / Java 7 / V1 signing / armeabi-v7a
    └── src/main/
        ├── AndroidManifest.xml          # Permission, komponen, @mipmap/ic_launcher
        ├── jni/                         # Decoder Opus C native (libopus / libopusfile)
        ├── java/com/edisound/player/
        │   ├── data/                    # UnifiedLibraryScanner, MusicRepository, DB, playlist
        │   ├── engine/                  # AudioEngine, MediaPlayerEngine, OpusAudioTrackEngine
        │   ├── lyrics/                  # LrcParser, LyricsResolver, LyricsAdapter
        │   ├── model/                   # Track, LyricLine
        │   ├── service/                 # PlaybackService, PlayQueueManager, MediaButtonReceiver
        │   ├── skins/
        │   │   ├── turntable/           # FrostedTurntableView, MarketOscilloscopeView, carousel
        │   │   └── zune/                # CoverFlow, decoder rotary wheel & trackpad
        │   ├── ui/                      # MainActivity, SettingsActivity, adapter, widget
        │   └── utils/                   # ThemeUtils, AlbumArtMemoryCache, CrashLogWriter
        └── res/
            ├── mipmap-*/ic_launcher.png # Icon launcher (mdpi–xxxhdpi)
            ├── drawable/                # XML shape, seekbar, ikon UI
            ├── drawable-nodpi/          # Aset gambar bebas density
            ├── color/                   # Color state list
            ├── layout/                  # Layout responsif 1:1 & portrait untuk semua skin
            └── values/                  # colors.xml, strings.xml, styles.xml
```

---

## Cara Build dari Source

### Kebutuhan
- **JDK 8** (target bytecode Java 7)
- **Android SDK** dengan platform API 28 dan Build Tools

### Build Debug APK (Windows PowerShell)
```powershell
$env:JAVA_HOME = "path\to\jdk8"
.\gradlew.bat clean assembleDebug --no-daemon --stacktrace
```

Hasil build APK tersedia di:
```
app/build/outputs/apk/debug/app-debug.apk
```

### Instalasi di BlackBerry 10
1. Aktifkan **Development Mode** di **Settings → Security and Privacy → Development Mode**.
2. Salin `app-debug.apk` ke perangkat (atau install via `adb install -r app-debug.apk` / Sachesi).
3. Buka APK dari File Manager di BlackBerry lalu ketuk **Install**.

---

## Known Issues

### Pencocokan Lirik LRCLIB Sangat Sensitif Terhadap Metadata File Musik
Saat mengambil lirik sinkron online dari **LRCLIB**, akurasi pencocokan sangat bergantung pada metadata file lagu (`title`, `artist`, dan durasi yang tepat). File musik yang diunduh dari website abal-abal sering memiliki tag yang rusak, kosong, atau berubah, sehingga LRCLIB bisa menampilkan lirik dari lagu yang salah.

**Sumber / tools yang direkomendasikan untuk mengunduh audio dengan metadata bersih:**
- **Windows:** [jely2002/youtube-dl-gui](https://github.com/jely2002/youtube-dl-gui) *(Open Video Downloader — GUI lintas platform berbasis `yt-dlp`, Tauri, Vue & TypeScript)*
- **Mobile (Android):** [deniscerri/ytdlnis](https://github.com/deniscerri/ytdlnis) *(YTDLnis — downloader audio/video lengkap untuk Android menggunakan `yt-dlp`)*

**Perbandingan (lagu yang sama di perangkat):**

| Download dari Web Abal-abal *(lirik salah)* | Sumber yang Direkomendasikan *(lirik akurat)* |
| :---: | :---: |
| <img src="docs/images/lrclib-mismatch.jpg" width="280" alt="Lirik LRCLIB salah dari web abal-abal" /> | <img src="docs/images/lrclib-matched.jpg" width="280" alt="Lirik LRCLIB akurat dari sumber yang direkomendasikan" /> |

---

## FAQ

### Kenapa tidak ada Equalizer?
Build pengembangan sebelumnya sempat mencoba lapisan Equalizer 5-band / DSP, yang kemudian dihapus untuk rilis `1.0.00`. Berbeda dengan Android modern (yang memiliki API `AudioEffect` / DSP sistem yang lebih lengkap dan routing audio bebas), **sandbox runtime Android 4.3 (API 18)** pada perangkat lawas sangat membatasi `android.media.audiofx.Equalizer` — sehingga perubahan suara menjadi minim, tidak konsisten, atau tidak berfungsi sama sekali di berbagai pemutar. Mempertahankan pemutaran dalam mode **`DIRECT`** murni memastikan output audio yang bersih, stabil, dan tidak terdistorsi di semua skin.

---

## Lisensi

Proyek ini dilisensikan di bawah **MIT License** — lihat file [LICENSE](LICENSE) untuk detailnya.
