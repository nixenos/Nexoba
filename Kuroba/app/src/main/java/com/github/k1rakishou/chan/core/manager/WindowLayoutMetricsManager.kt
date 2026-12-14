package com.github.k1rakishou.chan.core.manager

import android.app.Activity
import android.content.Context
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowMetricsCalculator
import com.github.k1rakishou.v2.parameters.LayoutMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class WindowLayoutMetricsManager(
  appContext: Context
) {
  data class WindowMetricsSnapshot(
    val widthPx: Int,
    val heightPx: Int,
    val widthDp: Float,
    val heightDp: Float,
    val isTabletSize: Boolean,
    val isNarrowScreen: Boolean,
    val foldingFeature: FoldingFeature? = null
  )

  private val _metricsFlow = MutableStateFlow(
    computeSnapshot(
      widthPx = appContext.resources.displayMetrics.widthPixels,
      heightPx = appContext.resources.displayMetrics.heightPixels,
      density = appContext.resources.displayMetrics.density,
      foldingFeature = null
    )
  )

  val metricsFlow: StateFlow<WindowMetricsSnapshot>
    get() = _metricsFlow.asStateFlow()

  fun updateFromActivity(activity: Activity): WindowMetricsSnapshot {
    val metrics = WindowMetricsCalculator.getOrCreate().computeCurrentWindowMetrics(activity)
    val bounds = metrics.bounds
    val density = activity.resources.displayMetrics.density
    val updated = computeSnapshot(
      widthPx = bounds.width(),
      heightPx = bounds.height(),
      density = density,
      foldingFeature = _metricsFlow.value.foldingFeature
    )
    _metricsFlow.value = updated
    return updated
  }

  fun updateFoldingFeature(foldingFeature: FoldingFeature?): WindowMetricsSnapshot {
    val current = _metricsFlow.value
    if (current.foldingFeature == foldingFeature) {
      return current
    }
    val updated = current.copy(foldingFeature = foldingFeature)
    _metricsFlow.value = updated
    return updated
  }

  fun isTabletNow(): Boolean = _metricsFlow.value.isTabletSize

  fun isNarrowScreenNow(): Boolean = _metricsFlow.value.isNarrowScreen

  fun foldingFeatureNow(): FoldingFeature? = _metricsFlow.value.foldingFeature

  companion object {
    const val TABLET_MIN_WIDTH_DP = 600f
    const val TABLET_MIN_HEIGHT_DP = 480f
    const val MANUAL_SPLIT_MIN_WIDTH_DP = 520f

    fun computeSnapshot(
      widthPx: Int,
      heightPx: Int,
      density: Float,
      foldingFeature: FoldingFeature? = null
    ): WindowMetricsSnapshot {
      val safeDensity = density.coerceAtLeast(0.5f)
      val widthDp = widthPx / safeDensity
      val heightDp = heightPx / safeDensity

      // Material 3 adaptive breakpoint: requires >= 600dp width AND >= 480dp height so
      // landscape phones (e.g. 915x412dp) stay in Slide mode while unfolded foldables and
      // tablets (e.g. Pixel Fold 840x700dp, 1024x768dp) enter Split mode.
      val isTabletSize = widthDp >= TABLET_MIN_WIDTH_DP && heightDp >= TABLET_MIN_HEIGHT_DP
      val isNarrowScreen = widthDp < MANUAL_SPLIT_MIN_WIDTH_DP

      return WindowMetricsSnapshot(
        widthPx = widthPx,
        heightPx = heightPx,
        widthDp = widthDp,
        heightDp = heightDp,
        isTabletSize = isTabletSize,
        isNarrowScreen = isNarrowScreen,
        foldingFeature = foldingFeature
      )
    }

    fun resolveEffectiveLayoutMode(
      userSetting: LayoutMode,
      snapshot: WindowMetricsSnapshot
    ): LayoutMode {
      return when (userSetting) {
        LayoutMode.Auto -> {
          if (snapshot.isTabletSize) LayoutMode.Split else LayoutMode.Slide
        }
        LayoutMode.Split -> {
          if (snapshot.isNarrowScreen) LayoutMode.Slide else LayoutMode.Split
        }
        LayoutMode.Slide -> LayoutMode.Slide
        LayoutMode.Phone -> LayoutMode.Phone
      }
    }
  }
}
