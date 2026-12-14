# Nexoba

**Nexoba** is a modernized Android imageboard client forked from [Kuroba-Experimental](https://github.com/K1rakishou/Kuroba-Experimental) and enhanced with features adapted from [Chance](https://github.com/moffatman/chance), built around **Material You (Material 3)**, **live foldable / multi-window adaptation**, **advanced 4chan captcha solving**, and **smart media preview & prefetching**.

## Key Highlights

- **Material You Dynamic Color & Material 3 Overhaul**
  - Native Android 12+ (`API 31+`) dynamic wallpaper palettes via `dynamicDarkColorScheme` / `dynamicLightColorScheme`, with automatic Android 8.1–11 `WallpaperManager` extraction and API 23–26 fallback.
  - Harmonized 4chan semantic colors (`>greentext`, poster names, quote links) guaranteed to meet WCAG AA contrast ($\ge 4.5:1$).
  - Pure Black AMOLED dark mode option, automatic Follow System Dark/Light switching, and full preservation of `Kuroneko`, `Shironeko`, and custom JSON v1.2 themes.
  - 100% migrated from Compose Material 2 to Jetpack Compose Material 3 (`1.4.0`) and `Theme.Material3.DayNight.NoActionBar`.

- **Adaptive Foldable & Multi-Window Layout Engine**
  - Live `WindowLayoutMetricsManager` powered by `androidx.window` (`WindowMetricsCalculator` + `WindowInfoTracker`).
  - Seamless in-place `Split` $\leftrightarrow$ `Slide` switching when folding/unfolding devices like Pixel Fold or resizing multi-window panes — **without Activity recreation or losing the open catalog/thread**.
  - Hinge-aware `SplitNavigationControllerLayout` that snaps the pane divider to vertical separating `FoldingFeature` hinges.
  - Narrow-screen safety collapse (`< 520dp`) even when manual `Split` mode is selected.

- **4chan Captcha Resolver (Ported from Chance)**
  - Supports both modern `/solve2` task challenges (image selection & letter tasks) and legacy `/solve` text + slider captchas.
  - Pure-Kotlin image alignment (`Chan4CaptchaImageAligner`) for automated slider positioning.
  - Opt-in cloud ML solver (`https://captcha.chance.surf` default, customizable endpoint) with headless confident auto-solve, pre-filled interactive fallback, reusable challenge cache, `mpcd` hCaptcha WebView escalation, spam-filter delay tracking, and opt-in contribution (`/json.php`).

- **Media Preview & Prefetch Engine (Ported from Chance)**
  - Reactive `AttachmentCacheRegistry` with automatic HQ thumbnail upgrades as full media hits disk.
  - Video disk-cache playback fix for both ExoPlayer and MPV (`CacheFileType.PostMediaFull` checked before network streaming).
  - Thread-level manual & automatic attachment preloading (`ThreadAttachmentPrefetchManager`) with Wi-Fi drop guards and cancelable progress.
  - `MediaViewer` $\pm 1$ adjacent preloading and press-and-hold **Image Peeking** (`MediaPeekOverlayController`) with blur/scale gestures and hardware mouse/stylus hover preview.

- **Kuroba-Experimental Foundation & Backup Compatibility**
  - Package ID `ovh.nixenos.nexoba` (`.beta` / `.dev` for non-release builds) allows side-by-side installation with KurobaEx.
  - Preserves Room database filenames and backup formats so KurobaEx backups import directly into Nexoba.

## Documentation

| Document | Description |
| --- | --- |
| [Architecture](docs/ARCHITECTURE.md) | Module layout, DI graph, threading, JNI/Room compatibility locks |
| [Captcha Resolver](docs/CAPTCHA_RESOLVER.md) | 4chan solver architecture, cloud endpoints, slider aligner, hCaptcha & privacy |
| [Preview & Prefetch](docs/PREVIEW_AND_PREFETCH.md) | Cache registry, video cache fix, thread preloading, Image Peeking gestures |
| [Material You Theming](docs/MATERIAL_YOU_THEMING.md) | Dynamic Color pipeline, WCAG contrast harmonization, Material 3 styling |
| [Foldable & Adaptive Layout](docs/FOLDABLE_AND_ADAPTIVE_LAYOUT.md) | Breakpoint matrix, live Split↔Slide switching, hinge alignment |
| [Migration from KurobaEx](docs/MIGRATION_FROM_KUROBAEX.md) | Side-by-side install, importing backups, default behavior differences |
| [Build & Release](docs/BUILD_AND_RELEASE.md) | Prerequisites, Gradle commands, build types, signing, CI/CD |

## Quick Start (Build)

```bash
cd Kuroba
./gradlew :app:assembleDebug -PbuildType=2
```

Produces `Kuroba/app/build/outputs/apk/debug/Nexoba-dev.apk`. See [docs/BUILD_AND_RELEASE.md](docs/BUILD_AND_RELEASE.md) for full instructions, release signing, and test commands.

## License & Attributions

Nexoba is licensed under the **GNU General Public License v3.0 (GPLv3)** — see [COPYING.txt](COPYING.txt) and third-party notices in [Kuroba/app/src/main/assets/html/license.html](Kuroba/app/src/main/assets/html/license.html).

- Forked from [Kuroba-Experimental](https://github.com/K1rakishou/Kuroba-Experimental) (GPLv3).
- 4chan captcha resolution and media preview/prefetch designs adapted from [Chance](https://github.com/moffatman/chance) (GPLv3).
