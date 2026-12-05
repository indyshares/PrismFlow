# PrismFlow

**PrismFlow** is an open-source Android video and audio downloader engineered with Jetpack Compose, Material 3, `yt-dlp`, `FFmpeg`, `aria2c`, `Jetpack Media3`, and `Room`. It supports multi-platform link extraction, full codec selection, and a memory-guarded download queue holding up to 100 items.

*Developed by IndyShares*

---

### ☕ Support INDY SHARES

If INDY SHARES has been useful to you, consider supporting its development with a cup of coffee. Every little contribution means a lot and helps keep new ideas, improvements, and future builds coming.

โปรเจกต์นี้จะเติบโตต่อไปได้ด้วยกำลังใจจากทุกคน ❤️

หาก INDY SHARES เป็นประโยชน์กับคุณ สามารถร่วมสนับสนุนและส่งกำลังใจเล็ก ๆ น้อย ๆ ผ่านการเลี้ยงกาแฟให้ผมได้ครับ ทุกการสนับสนุนมีความหมาย และเป็นอีกหนึ่งแรงผลักดันให้ผมได้พัฒนาโปรเจกต์นี้ต่อไป ☕✨

[Buy me a coffee](https://indyshares.gumroad.com/coffee)

---

## Installation

Download the latest 64-bit APK (`prism-flow-1.4.apk`) from the [GitHub Releases](https://github.com/indyshares/PrismFlow/releases) page and install it on Android 7.0+ (`minSdk 24`, `arm64-v8a` / `x86_64`).

> **Why is the APK ~140+ MB?**  
> `prism-flow-1.4.apk` bundles full native binaries for **FFmpeg**, **Python** (for `yt-dlp`), and **aria2c** across both 64-bit Android architectures (`arm64-v8a` ~53 MB + `x86_64` ~56 MB ≈ 109 MB native libraries), plus Jetpack Compose / Media3 / Room / JTransforms bytecode and the embedded `yt-dlp` archive (~3 MB). On first launch, `MediaExtractorEngine` also checks and self-updates `yt-dlp` (`UpdateChannel._STABLE`) automatically when online.

---

## Key Features

- **Universal Link Capture & 100% Free Multi-Platform Open Search**: Extracts streams from YouTube, YouTube Shorts, YouTube Live, TikTok, Facebook Reels, Instagram Reels, X (Twitter), Twitch, Vimeo, SoundCloud, Reddit, and generic direct media URLs. Built-in zero-key **Open Search** (`OpenSourceSearchEngine`) queries YouTube (InnerTube), YT Music, SoundCloud, Bilibili, PeerTube (SepiaSearch), Internet Archive, and DuckDuckGo directly, plus Android Share Sheet (`ACTION_SEND`) and multi-link batch pasting.
- **Full Open-Source Codec & Container Matrix**:
  - **Video Codecs**: Auto, H.264 (AVC), H.265 (HEVC), VP9, AV1
  - **Audio Codecs**: Auto, AAC, Opus, MP3, FLAC (Lossless), Vorbis, WAV (PCM)
  - **Containers**: MP4, MKV, WebM, M4A, MP3, Opus, FLAC, Ogg Vorbis, WAV
  - **Stream Analyzer**: Inspects individual streams (resolution, FPS, bitrate, codec, and file size) before queuing, or auto-downloads and converts/remuxes locally with FFmpeg.
- **Background Media3 Player, System Notification Panel & Same-Folder Queue**:
  - Plays downloaded video and audio in the background via `PrismPlaybackService` (`MediaSessionService`) with Android notification & lockscreen controls, audio focus handling, headphone-disconnect pause, and a floating `MiniNowPlayingBar`.
  - Automatically queues playable tracks in the same library folder (`FolderPlaybackQueue`) so playback continues seamlessly from item to item, with persistent 5-band hardware Equalizer & Bass Boost.
- **PrismCut Studio, Batch Cutter & Pro Audio Lab**:
  - **PrismCut Studio**: Multi-track video/audio timeline editing, text overlays, and hardware-assisted H.264 compilation.
  - **Prism Batch Cutter**: Frame-accurate FFmpeg multi-range slicing supporting mixed Video (`MP4`) and Audio-Only (`MP3`/`M4A`/`WAV`) per-slice output, folder export, and dual naming modes (**Per-Slice** or **Enter-Separated Batch Name List**).
  - **Audio Lab & PrismDeck DJ**: Bounded-memory `JTransforms 3.2` STFT + HPSS + Wiener vocal/music stem separation, interactive Vocal ↔ Music Balance Mixer, and a Dual-Deck DJ Mixer.
- **Memory-Adaptive 100-Item Queue (`RAM Guard`) & Unified Folder Library**:
  - Persists up to 100 queued items in Room SQLite with real-time Android RAM (`ActivityManager.MemoryInfo`) & JVM heap throttling (`0` to `3` workers) and a `dataSync` Foreground Service.
  - Exports completed media to `Downloads/PrismFlow` via `MediaStore` with folder organization (`LibraryFolderEntity`) and sharing via `FileProvider`.

---

## Architecture & Open-Source Stack

| Component | Purpose | License |
| --- | --- | --- |
| **yt-dlp** (via `youtubedl-android` `0.18.1` + auto-update) | Multi-platform extractor & stream selector (auto-updates to latest stable `yt-dlp` on init) | Unlicense / GPL-3.0 |
| **FFmpeg** (via `youtubedl-android` `0.18.1`) | Local audio extraction, remuxing, studio compilation, and batch slicing | LGPL / GPL |
| **aria2c** (via `youtubedl-android` `0.18.1`) | Multi-connection HTTP/HTTPS download acceleration | GPL-2.0 |
| **Jetpack Media3 (`1.11.1` ExoPlayer + Session)** | In-app & background HLS, DASH, MP4, MKV, WebM, FLAC, Opus playback + system notification controls | Apache-2.0 |
| **JTransforms (`3.2`)** | Bounded-memory STFT, HPSS, and Wiener vocal/accompaniment DSP processing | MPL-2.0 |
| **AndroidX Room (`2.8.5`) & DataStore (`1.3.0`)** | Persistent 100-item download queue, library folders & user preferences | Apache-2.0 |
| **Coil (`2.7.0`)** | Asynchronous thumbnail loading | Apache-2.0 |
| **Jetpack Compose (`2025.12.01` BOM) & Material 3** | Adaptive phone/tablet UI (`NavigationBar` / `NavigationRail`) | Apache-2.0 |

### Project Structure

```text
app/src/main/java/com/example/
├── FluxDlApplication.kt              # App initialization & engine warm-up
├── MainActivity.kt                   # Edge-to-edge entry, Share Intent & player deep-link
├── data/
│   ├── db/                           # Room Entity, Folder Entity, DAO, and FluxDatabase
│   ├── model/                        # Platforms, codecs, formats, studio, queue & RAM telemetry
│   └── settings/                     # DataStore engine, playback & UI preferences
├── engine/
│   ├── CookieBridge.kt               # WebView-to-extractor URL & cookie bridge
│   ├── DjMixerEngine.kt              # Dual-deck real-time AudioTrack DJ mixer
│   ├── DownloadForegroundService.kt  # Android 14+ dataSync foreground service
│   ├── DownloadQueueManager.kt       # 100-item persistent scheduler & worker pool
│   ├── FolderPlaybackQueue.kt        # Same-folder Media3 playlist & metadata builder
│   ├── HardwareRenderOptimizer.kt    # Hardware codec & render profile tuning
│   ├── MediaEditorEngine.kt          # PrismCut Studio & Batch Cutter FFmpeg orchestrator
│   ├── MediaExtractorEngine.kt       # yt-dlp, FFmpeg, and aria2c command builder
│   ├── MediaStoreExporter.kt         # Scoped storage Downloads/PrismFlow exporter
│   ├── MemoryMonitor.kt              # Real-time RAM & heap pressure monitor
│   ├── OpenSourceAudioProcessor.kt   # Zero-OOM streaming STFT/HPSS/Wiener vocal & stem DSP
│   ├── OpenSourceSearchEngine.kt     # Multi-platform zero-key open search engine
│   └── PrismPlaybackService.kt       # Media3 MediaSessionService & notification/EQ host
└── ui/
    ├── FluxViewModel.kt              # Reactive state, MediaController & studio actions
    ├── components/                   # Badges, RAM card, Media3 dialogs, MiniNowPlayingBar, mixers
    ├── navigation/                   # Type-safe Navigation Compose adaptive shell
    ├── screens/                      # Capture, Queue, Library, Studio, Batch Cutter, DJ Mix, Engine
    └── theme/                        # Studio Dark/Light colors, shapes, typography
```

---

## Building the Project

Requires **JDK 21**, **Gradle 9.3.1**, **AGP 9.1.0**, **Kotlin 2.4.21**, and **Android SDK Platform 36.1** (`compileSdk 36.1`, `targetSdk 36`, `minSdk 24`).

Helper build scripts are included in the repository root:

### Linux / macOS
```bash
./build.sh debug    # Build Debug APK -> app/build/outputs/apk/debug/
./build.sh release  # Build Release APK -> app/build/outputs/apk/release/
./build.sh bundle   # Build Release AAB -> app/build/outputs/bundle/release/
./build.sh test     # Run Unit & Robolectric tests
./build.sh verify   # Run tests + build Debug APK
./build.sh clean    # Clean build outputs
```

### Windows
```bat
build.bat debug
build.bat release
build.bat bundle
build.bat test
build.bat verify
build.bat clean
```

### Direct Gradle Commands
```bash
gradle :app:assembleDebug
gradle :app:testDebugUnitTest
```

---

## License & Usage Terms

Copyright (c) 2026 IndyShares. All rights reserved where applicable.

1. **Non-Commercial Use Restriction**: The PrismFlow project brand, original UI/UX implementation, and orchestration code authored by **IndyShares** are licensed strictly for **personal, educational, and non-commercial use only**. Commercial redistribution, paid distribution, monetization, or proprietary re-branding without prior written permission from **IndyShares** is prohibited.
2. **GNU General Public License v3.0 (GPL-3.0) & Copyleft Compliance**: This application links against and bundles GPL-3.0 / GPL-2.0 / LGPL components (including `youtubedl-android`, `FFmpeg`, and `aria2c`). To maintain compliance with upstream copyleft obligations, source code modifications and redistributed builds remain subject to the terms of the GNU General Public License v3.0 (<https://www.gnu.org/licenses/gpl-3.0.txt>), while noting the author's explicit non-commercial policy statement for original project assets. See [LICENSE](LICENSE) for full details.
