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

Download the latest 64-bit APK (`prism-flow-1.2.apk`) from the [GitHub Releases](https://github.com/indyshares/PrismFlow/releases) page and install it on Android 7.0+ (`minSdk 24`, `arm64-v8a` / `x86_64`).

> **Why is the APK ~140 MB?**  
> `prism-flow-1.2.apk` bundles full native binaries for **FFmpeg**, **Python** (for `yt-dlp`), and **aria2c** across both 64-bit Android architectures (`arm64-v8a` ~53 MB + `x86_64` ~56 MB ≈ 109 MB native libraries), plus ~25 MB of Jetpack Compose / Media3 / Room bytecode and the embedded `yt-dlp` archive (~3 MB). On first launch, `MediaExtractorEngine` also checks and self-updates `yt-dlp` (`UpdateChannel._STABLE`) automatically when online.

---

## Key Features

- **Universal Link Support**: Extracts streams from YouTube, YouTube Shorts, YouTube Live, TikTok, Facebook Reels, Instagram Reels, X (Twitter), Twitch, Vimeo, SoundCloud, Reddit, and generic direct media URLs. Also supports Android Share Sheet (`ACTION_SEND`) and multi-link batch pasting.
- **Full Open-Source Codec & Container Matrix**:
  - **Video Codecs**: Auto, H.264 (AVC), H.265 (HEVC), VP9, AV1
  - **Audio Codecs**: Auto, AAC, Opus, MP3, FLAC (Lossless), Vorbis, WAV (PCM)
  - **Containers**: MP4, MKV, WebM, M4A, MP3, Opus, FLAC, Ogg Vorbis, WAV
  - **Stream Analyzer**: Inspects individual streams (resolution, FPS, bitrate, codec, and file size) before queuing, or auto-downloads and converts/remuxes locally with FFmpeg.
- **Memory-Adaptive 100-Item Queue (`RAM Guard`)**:
  - Persists up to 100 queued items in Room SQLite with minimal memory overhead.
  - Continuously monitors Android system RAM (`ActivityManager.MemoryInfo`) and JVM heap pressure, dynamically scaling active download threads (`0` to `3`) so the device stays responsive and never freezes.
  - Supports Pause, Resume, Prioritize-to-Top, Retry, Cancel, Pause All, Resume All, and background execution via a `dataSync` Foreground Service.
- **Built-in Library & Player**:
  - Exports completed media to `Downloads/PrismFlow` via `MediaStore` without broad storage permissions.
  - Plays downloaded video and audio directly in-app using **Jetpack Media3 ExoPlayer**, with sharing via `FileProvider`.

---

## Architecture & Open-Source Stack

| Component | Purpose | License |
| --- | --- | --- |
| **yt-dlp** (via `youtubedl-android` `0.18.1` + auto-update) | Multi-platform extractor & stream selector (auto-updates to latest stable `yt-dlp` on init) | Unlicense / GPL-3.0 |
| **FFmpeg** (via `youtubedl-android` `0.18.1`) | Local audio extraction, remuxing, and codec processing | LGPL / GPL |
| **aria2c** (via `youtubedl-android` `0.18.1`) | Multi-connection HTTP/HTTPS download acceleration | GPL-2.0 |
| **Jetpack Media3 (ExoPlayer `1.11.1`)** | In-app HLS, DASH, MP4, MKV, WebM, FLAC, Opus playback | Apache-2.0 |
| **AndroidX Room (`2.8.5`) & DataStore (`1.3.0`)** | Persistent 100-item download queue & user preferences | Apache-2.0 |
| **Coil (`2.7.0`)** | Asynchronous thumbnail loading | Apache-2.0 |
| **Jetpack Compose (`2026.11.01`) & Material 3** | Adaptive phone/tablet UI (`NavigationBar` / `NavigationRail`) | Apache-2.0 |

### Project Structure

```text
app/src/main/java/com/example/
├── FluxDlApplication.kt              # App initialization & engine warm-up
├── MainActivity.kt                   # Edge-to-edge entry & Share Intent handler
├── data/
│   ├── db/                           # Room Entity, DAO, and FluxDatabase
│   ├── model/                        # Platforms, codecs, formats, memory telemetry
│   └── settings/                     # DataStore engine & UI preferences
├── engine/
│   ├── DownloadForegroundService.kt  # Android 14+ dataSync foreground service
│   ├── DownloadQueueManager.kt       # 100-item persistent scheduler & worker pool
│   ├── MediaExtractorEngine.kt       # yt-dlp, FFmpeg, and aria2c command builder
│   ├── MediaStoreExporter.kt         # Scoped storage Downloads/PrismFlow exporter
│   └── MemoryMonitor.kt              # Real-time RAM & heap pressure monitor
└── ui/
    ├── FluxViewModel.kt              # Reactive state & queue actions
    ├── components/                   # Badges, RAM telemetry card, Media3 dialog
    ├── navigation/                   # Type-safe Navigation Compose adaptive shell
    ├── screens/                      # Capture, Queue, Library, and Engine screens
    └── theme/                        # Studio Dark/Light colors, shapes, typography
```

---

## Building the Project

Requires **JDK 21**, **Gradle 9.6.0** (via `gradlew.bat`), **AGP 9.5.3**, and **Android SDK Platform 37.2** (`compileSdk 37.2`, `targetSdk 36`, `minSdk 24`).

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
