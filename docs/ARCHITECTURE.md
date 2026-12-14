# Nexoba Architecture

Nexoba is a multi-module Android project rooted at [`Kuroba/`](../Kuroba) targeting **compileSdk 36**, **targetSdk 35**, **minSdk 23**, and **JVM 21 / Kotlin 2.3**.

## Module Structure

```
Kuroba/
├── app/             # Main Android application (UI, controllers, Compose, DI, features)
├── core-common/     # Low-level Android/Kotlin utilities, display metrics, extensions
├── core-logger/     # Structured logging & Room log database
├── core-model/      # Domain models, Room entities/DAOs, repositories, caches
├── core-parser/     # HTML/comment parsing & site-specific parsers
├── core-settings/   # KurobaSettings, setting keys, parameters, Room settings DB
├── core-spannable/  # Styled text & post comment spannable builders
└── core-themes/     # ChanTheme, ThemeEngine, MaterialYouThemeBuilder, JSON parser
```

## Key Architectural Subsystems

### 1. Application Identity & Compatibility Locks
- **Application ID**: `ovh.nixenos.nexoba` (Release), `ovh.nixenos.nexoba.beta` (Beta), `ovh.nixenos.nexoba.dev` (Dev).
- **Internal Packages Preserved**: Internal Kotlin/Java packages remain `com.github.k1rakishou.*`.
  - **Why**: Prebuilt native `libmpv` `.so` libraries resolve JNI symbols against `com.github.k1rakishou.chan.core.mpv.MPVLib` and `MPVView`.
  - **Room DB Filenames Preserved**: `Kuroba.db`, `Kuroba_settings.db`, and `Kuroba_logs.db` remain unchanged so exported Kuroba-Experimental backups import cleanly into Nexoba without schema migration friction.

### 2. Dependency Injection (Dagger 2 + KSP)
- `ApplicationComponent` exposes application-scoped singletons (`ManagerModule`, `RepositoryModule`, `UseCaseModule`, `NetModule`, `HelperModule`, `SiteModule`).
- `ActivityComponent` scopes per-activity dependencies (`StartActivity`, `MediaViewerActivity`, XML views).
- `ControllerComponent` scopes controller-level dependencies.
- `ApplicationDependencies` provides clean access to application singletons from Jetpack Compose via `appDependencies()`.

### 3. Navigation & Adaptive Controller Tree
- Single-activity architecture (`StartActivity` hosting `MainController`).
- Root navigation dynamically switches between:
  - **`SplitNavigationController`** (2-pane catalog + thread side-by-side, hinge-aware on foldables)
  - **`StyledToolbarNavigationController` + `ThreadSlideController`** (1-pane swipeable catalog/thread)
- `WindowLayoutMetricsManager` observes live window bounds and Jetpack WindowManager `FoldingFeature` updates, driving live layout reconciliation without Activity recreation.

### 4. Theming & Compose Material 3
- `ThemeEngine` owns the active `ChanTheme` and notifies both XML `IColorizableWidget` views and Jetpack Compose (`ProvideChanTheme`).
- `ProvideChanTheme` wraps Compose trees in `androidx.compose.material3.MaterialTheme` backed by `chanTheme.toMaterial3ColorScheme()`, `NexobaShapes`, and `NexobaTypography`, while preserving `LocalChanTheme` for custom imageboard semantic roles.
- Legacy Compose Material 2 (`androidx.compose.material`) has been completely removed.

### 5. Media Caching, Preview & Prefetching
- `CacheHandler` manages disk-backed file caches (`CacheFileType.PostMediaFull`, `CacheFileType.PostMediaThumbnail`).
- `AttachmentCacheRegistry` provides reactive `StateFlow` notifications when full attachments enter or leave disk cache.
- `ThreadAttachmentPrefetchManager` coordinates automatic and manual thread media preloading with network-change guards.
- `MediaPeekOverlayController` manages press-and-hold and hardware-hover image/video previews in a lightweight window overlay.

### 6. Captcha Resolution Pipeline
- `Chan4CaptchaOrchestrator` coordinates challenge loading (`LoadChan4CaptchaUseCase`), local slider alignment (`Chan4CaptchaImageAligner`), opt-in cloud ML solving (`Chan4CloudCaptchaSolver`), challenge reuse (`Chan4CaptchaReuseCache`), spam-filter delay tracking (`Chan4SpamFilterDelayTracker`), and `mpcd` hCaptcha WebView escalation (`Chan4HCaptchaWebViewTask`).
