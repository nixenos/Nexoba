package com.github.k1rakishou.chan.features.preview

import com.github.k1rakishou.v2.parameters.ImagePeekingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PeekGestureMathTest {

  @Test
  fun `initial transforms match Chance peeking modes`() {
    val standard = PeekGestureMath.initialTransform(ImagePeekingMode.Standard)
    assertEquals(50f, standard.blurRadiusDp, 0.001f)
    assertEquals(0.1f, standard.scale, 0.001f)

    val unsafe = PeekGestureMath.initialTransform(ImagePeekingMode.Unsafe)
    assertEquals(0f, unsafe.blurRadiusDp, 0.001f)
    assertEquals(0.4f, unsafe.scale, 0.001f)

    val ultra = PeekGestureMath.initialTransform(ImagePeekingMode.UltraUnsafe)
    assertEquals(0f, ultra.blurRadiusDp, 0.001f)
    assertEquals(1.0f, ultra.scale, 0.001f)
  }

  @Test
  fun `standard mode unblurs on vertical drag and scales on horizontal drag`() {
    val unblurred = PeekGestureMath.computeMoveTransform(
      mode = ImagePeekingMode.Standard,
      touchStartX = 500f,
      touchStartY = 500f,
      currentX = 500f,
      currentY = 900f,
      windowWidthPx = 1080f,
      windowHeightPx = 1920f,
      maxShortestSidePx = 400f
    )
    assertEquals(0f, unblurred.blurRadiusDp, 0.001f)
    assertEquals(0.1f, unblurred.scale, 0.001f)

    val zoomed = PeekGestureMath.computeMoveTransform(
      mode = ImagePeekingMode.Standard,
      touchStartX = 200f,
      touchStartY = 500f,
      currentX = 600f,
      currentY = 500f,
      windowWidthPx = 1080f,
      windowHeightPx = 1920f,
      maxShortestSidePx = 400f
    )
    assertEquals(1.0f, zoomed.scale, 0.001f)
    assertTrue(zoomed.blurRadiusDp > 0f)
  }

  @Test
  fun `unsafe mode scales on radial drag with zero blur`() {
    val moved = PeekGestureMath.computeMoveTransform(
      mode = ImagePeekingMode.Unsafe,
      touchStartX = 500f,
      touchStartY = 500f,
      currentX = 500f,
      currentY = 700f,
      windowWidthPx = 1080f,
      windowHeightPx = 1920f,
      maxShortestSidePx = 400f
    )
    assertEquals(0f, moved.blurRadiusDp, 0.001f)
    assertTrue("Expected scale > 0.4, got ${moved.scale}", moved.scale > 0.9f)
  }
}
