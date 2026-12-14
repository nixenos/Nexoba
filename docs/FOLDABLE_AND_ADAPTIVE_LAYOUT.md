# Foldable & Adaptive Multi-Window Layout Engine

Legacy Kuroba-Experimental froze `isTablet` once at `Application.onCreate()` and initialized `SplitNavigationController` vs. `ThreadSlideController` only once in `StartActivity.createUi()`. On foldables like **Google Pixel Fold** or in Android split-screen multi-window, folding or unfolding trapped the app in the wrong layout until force-restarted.

Nexoba replaces that static assumption with a live, window-driven adaptive engine.

## Live Metrics (`WindowLayoutMetricsManager`)

- Uses Jetpack WindowManager `WindowMetricsCalculator.computeCurrentWindowMetrics(activity)` and `WindowInfoTracker.windowLayoutInfo(activity)` to maintain a live `StateFlow<WindowMetricsSnapshot>`.
- `AndroidUtils.getDisplaySize(context)` and `getRealDisplaySize(context)` use `windowManager.currentWindowMetrics.bounds` on Android 11+ (API 30+), eliminating stale physical display reads in multi-window mode.
- `AppModuleAndroidUtils.isTablet` and `isNarrowScreen` delegate dynamically to `WindowLayoutMetricsManager`.

## Adaptive Breakpoint Matrix

| Scenario | Typical Window (dp) | `isTabletSize` (`w >= 600 && h >= 480`) | `isNarrowScreen` (`w < 520`) | `LayoutMode.Auto` | `LayoutMode.Split` |
| --- | --- | --- | --- | --- | --- |
| Phone Portrait | `411 × 914` | `false` | `true` | `Slide` | `Slide` (safety collapse) |
| Phone Landscape | `914 × 411` | `false` (`h < 480`) | `false` | `Slide` | `Split` (allowed) |
| Pixel Fold Cover | `360 × 697` | `false` | `true` | `Slide` | `Slide` (safety collapse) |
| Pixel Fold Unfolded | `841 × 701` | `true` | `false` | `Split` | `Split` |
| Foldable Multi-Window Half | `420 × 701` | `false` | `true` | `Slide` | `Slide` (safety collapse) |
| Tablet Portrait / Landscape | `800 × 1280` / `1280 × 800` | `true` | `false` | `Split` | `Split` |

Explicit `LayoutMode.Slide` and `LayoutMode.Phone` selections are always respected regardless of window size.

## In-Place Live Switching (`StartActivity.reconcileLayoutModeIfNeeded`)

Triggered automatically on:
- `onConfigurationChanged` (fold/unfold, rotation, multi-window resize)
- `WindowInfoTracker` `FoldingFeature` emissions
- Live changes to **Settings → Appearance → Layout mode** (no app restart required)

When the resolved `LayoutMode` changes:
1. Captures the active `catalogDescriptor` and `threadDescriptor` before swapping containers.
2. Replaces `MainController`'s root controller in-place (`MainController.replaceRootChildController`) with either `SplitNavigationController` or `StyledToolbarNavigationController` + `ThreadSlideController`.
3. Updates `StartActivityStartupHandlerHelper` and `DialogFactory` controller references.
4. Restores the catalog and active thread immediately:
   - **Unfolding (`Slide` → `Split`)**: Catalog populates the left pane; open thread populates the right pane.
   - **Folding shut (`Split` → `Slide`)**: Active thread stays focused so reading continues uninterrupted; swiping right or pressing Back returns cleanly to the catalog.
5. `StartActivity.onSaveInstanceState` persists `ChanState` even when only a catalog is open (`thread` is nullable).

## Hinge-Aware Split Panes

`SplitNavigationControllerLayout` inspects `windowLayoutMetricsManager.foldingFeatureNow()` during `onMeasure`:
- When a vertical separating `FoldingFeature` is present (`Orientation.VERTICAL && isSeparating`), the divider snaps directly to the physical hinge bounds (converted into view-local coordinates) so neither pane is obscured across the fold crease.
- On non-hinged tablets or flat screens, layout falls back cleanly to the `35%` / `300dp` minimum left-pane split.

## Compose Integration

- `ProvideWindowClassSize` exposes both `LocalWindowSizeClass` and `LocalFoldingFeature` backed by `WindowLayoutMetricsManager.metricsFlow`.
- Dialogs and adaptive grids (e.g. `SelectBoardForSearchController`) react to `LocalWindowSizeClass` instead of cached `AppModuleAndroidUtils.isTablet` values.

## Verification

Unit tests in `WindowLayoutMetricsManagerTest` assert every row of the breakpoint matrix above.
