# Media Preview & Prefetch Engine

Nexoba ports Chance's media caching, preloading, and press-and-hold image peeking pipeline while fixing KurobaEx's video cache-miss bug.

## Architecture

### 1. Reactive `AttachmentCacheRegistry`
- Tracks full-resolution attachment availability (`CacheFileType.PostMediaFull`) in a reactive `StateFlow` keyed by media URL.
- `PostImageThumbnailView` subscribes to `AttachmentCacheRegistry` for its bound `ChanPostImage`. The moment a full attachment finishes downloading (via MediaViewer, PrefetchLoader, or manual thread preload), visible thumbnails automatically upgrade to crisp full-resolution sources without requiring a manual reload.
- Removes KurobaEx's legacy mutual exclusion between `highResCells` and `prefetchMedia` inside `PrefetchLoader`.

### 2. Video Disk-Cache Playback Fix (ExoPlayer & MPV)
- **Root Cause Fixed**: Previously, `ExoPlayerVideoMediaView` and `MpvVideoMediaView` streamed remote URLs directly even when the file was already cached in `CacheHandler(CacheFileType.PostMediaFull)`.
- **Fix**: Both players now query `cacheHandler.getCacheFileOrNull(CacheFileType.PostMediaFull, url)` first and pass a local `file://` URI to `ExoPlayerWrapper` / `MPVView` when present, enabling instant zero-network playback of preloaded WebMs/MP4s.

### 3. Thread Attachment Preloading (`ThreadAttachmentPrefetchManager`)
- **Automatic & Manual Modes**:
  - Automatic prefetching respects network type (Wi-Fi / metered guards).
  - Manual thread preloading is exposed in the `ViewThreadController` overflow menu as **"Preload N (X MB)"** (switching to **"Cancel preload"** with live progress while active).
- **Wi-Fi Drop Guard**: Monitors connectivity during batch preloading; if Wi-Fi drops to cellular while Wi-Fi-only preloading is active, the batch cancels cleanly and notifies the user via toast.
- **MediaViewer $\pm 1$ Adjacent Preloading**: Opening any item in `MediaViewerController` proactively downloads the previous and next attachments into `CacheFileType.PostMediaFull` for lag-free swiping.
- **Album LIFO Preloading**: `AlbumPreloadScheduler` prioritizes the most recently scrolled-into-view items (LIFO stack) to avoid wasted downloads during fast scrolling.

### 4. Press-and-Hold Image Peeking (`MediaPeekOverlayController`)
- Attached directly to `PostImageThumbnailView` for both touch long-press and hardware mouse/stylus hover (`ACTION_HOVER_ENTER` / `ACTION_HOVER_EXIT`).
- **Modes (`ImagePeekingMode`)**:
  - **Standard / Obscured (Default)**: Press-and-hold opens a floating preview with smooth scale/blur transitions (`PeekGestureMath`) and a 30-second soft-cleanup cache.
  - **Clear**: Full-brightness overlay without background dim/blur.
  - **Off**: Disables peeking and restores KurobaEx's classic thumbnail long-press context menu (image actions remain accessible anytime via the post menu → *Image options*).

## Settings

Configured under **Settings → Media → Preview & Preloading** (`MediaSettingsScreenBuilder`):
- **Image peeking mode** (`imagePeekingMode`: `Standard`, `Clear`, `Off`)
- **Full-quality thumbnails mode** (`fullQualityThumbnailsMode`: `CachedOnly`, `Always`, `Never`)
- **Auto-preload thread media on Wi-Fi** (`autoPreloadThreadMediaOnWifi`)
- **MediaViewer adjacent preload** (`mediaViewerPreloadAdjacent`)

## Verification

Unit tests:
- `PeekGestureMathTest`
- `AttachmentCacheRegistryTest`
