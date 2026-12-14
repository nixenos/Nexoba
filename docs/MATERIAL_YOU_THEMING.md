# Material You Theming & Material 3 Overhaul

Nexoba delivers native Android 12+ Material You dynamic color alongside a complete Material 3 styling migration across XML and Jetpack Compose.

## Dynamic Color Pipeline (`MaterialYouThemeBuilder`)

| Android Version | Palette Extraction Strategy |
| --- | --- |
| **Android 12+ (API 31+)** | Native system Monet tonal palettes via `dynamicDarkColorScheme(context)` and `dynamicLightColorScheme(context)` (`R.color.system_accent1_*`, `system_neutral1_*`). |
| **Android 8.1 – 11 (API 27 – 30)** | Extracts dominant seed color from `WallpaperManager.getWallpaperColors(FLAG_SYSTEM)` and generates a full M3 tonal hierarchy via `buildThemeFromSeed(...)`. |
| **Android 6.0 – 8.0 (API 23 – 26)** | Deterministic M3 seed fallback palette (`#6750A4`). |

### 4chan Semantic Color Harmonization & WCAG AA Contrast
Imageboard reading relies heavily on unmistakable semantic colors (`>greentext`, poster names, `>>quote` links). `MaterialYouThemeBuilder`:
1. Harmonizes canonical semantic hues toward the active wallpaper's primary accent using `MaterialColors.harmonize`.
2. Runs an iterative HSL lightness enforcement pass (`ensureWcagAaContrast`) against the resolved surface background (`backColor`), guaranteeing a WCAG AA contrast ratio of **$\ge 4.5:1$** for `postInlineQuoteColor`, `postNameColor`, and `postQuoteColor` across all wallpaper seeds in both dark and light modes.

### Pure Black AMOLED & Follow System Mode
- **Follow System Dark/Light** (`ignoreDarkNightMode = false` by default) tracks Android's Day/Night configuration live across `StartActivity` and `MediaViewerActivity`.
- **Material You** (`useMaterialYou = true` by default on API 31+) automatically detects wallpaper palette changes on `onResume` / `onConfigurationChanged` via `ThemeEngine.refreshDynamicThemeIfChanged(context)`.
- **Pure Black AMOLED** (`materialYouPureBlack`) switches dark canvas `backColor` to `#000000` while preserving distinct tonal container steps (`backColorSecondary` < `surfaceContainer` < `surfaceContainerHigh`).
- **Legacy & Custom Themes**: Disabling Material You seamlessly returns to `Kuroneko`, `Shironeko`, or any imported Kuroba JSON v1.2 theme.

## Material 3 Styling Overhaul

- **Base XML Themes**: Migrated to `Theme.Material3.DayNight.NoActionBar` (`values/styles.xml`, `values-night/styles.xml`, `values-v31/styles.xml`, `values-night-v31/styles.xml`) with transparent edge-to-edge system bars via `WindowInsetsControllerCompat` and dynamic splash backgrounds (`system_neutral1_10` / `system_neutral1_900`).
- **Compose Material 3 Root**: `ProvideChanTheme` wraps Compose content in `androidx.compose.material3.MaterialTheme(colorScheme = chanTheme.toMaterial3ColorScheme(), shapes = NexobaShapes, typography = NexobaTypography)`.
- **Zero Material 2**: `androidx.compose.material:material` has been completely removed from `libs.versions.toml`, `:core-themes`, and `:app`.
- **Component Geometry**:
  - Squircle `16dp` FABs (`HidingFloatingActionButton`, `ColorizableFloatingActionButton`, `KurobaComposeFab`) colored with `primaryContainer` / `onPrimaryContainer`.
  - `12dp` outlined tonal catalog cards (`ColorizableCardView`, `KurobaComposeCard`) with `0dp` shadow elevation and `1dp` `outlineVariant` borders.
  - `8dp` rounded post thumbnails (`PostImageThumbnailView` `ViewOutlineProvider`).
  - `28dp` corner radius dialogs (`KurobaComposeDialogController`, `KurobaProgressDialogController`) and Reply bottom sheet (`ReplyLayoutBottomSheet`) with M3 drag handle pill.
  - `MaterialSwitch` (`ColorizableSwitchMaterial`), pill buttons with sentence-case labels (`KurobaComposeButton`, `KurobaComposeTextBarButton`), M3 rounded drawer (`16dp` end corners), and tonal navigation bar (`KurobaIconPanel`).
