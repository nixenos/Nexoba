package com.github.k1rakishou.chan.features.preview

import com.github.k1rakishou.v2.parameters.ImagePeekingMode
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin gesture math for press-and-hold media peeking (ported directly from Chance's
 * `lib/widgets/hover_popup.dart` `_ScalerBlurrer` and drag-to-unblur/scale logic).
 */
object PeekGestureMath {

  data class PeekTransform(
    val blurRadiusDp: Float,
    val scale: Float
  )

  fun initialTransform(mode: ImagePeekingMode): PeekTransform {
    return PeekTransform(
      blurRadiusDp = if (isUnsafe(mode)) 0f else INITIAL_BLUR_DP,
      scale = minimumScale(mode)
    )
  }

  fun minimumScale(mode: ImagePeekingMode): Float = when (mode) {
    ImagePeekingMode.Standard -> 0.1f
    ImagePeekingMode.Unsafe -> 0.4f
    ImagePeekingMode.UltraUnsafe -> 1.0f
    ImagePeekingMode.Disabled -> 1.0f
  }

  fun isUnsafe(mode: ImagePeekingMode): Boolean = when (mode) {
    ImagePeekingMode.Unsafe,
    ImagePeekingMode.UltraUnsafe -> true
    ImagePeekingMode.Standard,
    ImagePeekingMode.Disabled -> false
  }

  fun computeMoveTransform(
    mode: ImagePeekingMode,
    touchStartX: Float,
    touchStartY: Float,
    currentX: Float,
    currentY: Float,
    windowWidthPx: Float,
    windowHeightPx: Float,
    maxShortestSidePx: Float
  ): PeekTransform {
    if (mode == ImagePeekingMode.Disabled) {
      return PeekTransform(blurRadiusDp = 0f, scale = 1f)
    }

    val shortestSide = min(windowWidthPx, windowHeightPx)
      .coerceAtMost(maxShortestSidePx)
      .coerceAtLeast(1f)
    val minScale = minimumScale(mode)
    val unsafe = isUnsafe(mode)

    val dx = currentX - touchStartX
    val dy = currentY - touchStartY
    val dist = hypot(dx, dy)

    val blur = if (unsafe) {
      0f
    } else {
      val downDenom = min(shortestSide, (windowHeightPx - touchStartY).coerceAtLeast(1f)).coerceAtLeast(1f)
      val upDenom = min(shortestSide, touchStartY.coerceAtLeast(1f)).coerceAtLeast(1f)
      val downRatio = dy / downDenom
      val upRatio = (-dy) / upDenom
      val verticalProgress = abs(max(downRatio, upRatio)).coerceIn(0f, 1f)
      (20f - 25f * verticalProgress).coerceAtLeast(0f)
    }

    val scaleAxis = if (unsafe) dist else dx
    val scaleDelta = (1.1f * abs(scaleAxis / shortestSide)).coerceIn(0f, 1f - minScale)
    val scale = (minScale + scaleDelta).coerceIn(minScale, 1f)

    return PeekTransform(
      blurRadiusDp = blur,
      scale = scale
    )
  }

  const val INITIAL_BLUR_DP = 50f
}
