package com.github.k1rakishou.chan.ui.captcha.chan4

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Chan4CaptchaImageAlignerTest {

  private val aligner = Chan4CaptchaImageAligner()

  @Test
  fun `binarySearchCountBefore matches upper bound count`() {
    val sorted = intArrayOf(10, 20, 20, 40, 80, 120)
    assertEquals(0, aligner.binarySearchCountBefore(sorted, 5))
    assertEquals(1, aligner.binarySearchCountBefore(sorted, 10))
    assertEquals(3, aligner.binarySearchCountBefore(sorted, 20))
    assertEquals(6, aligner.binarySearchCountBefore(sorted, 255))
  }

  @Test
  fun `alignBackgroundSlidePixels recovers synthetic known offset`() {
    val fgWidth = 40
    val fgHeight = 40
    val bgWidth = 70
    val bgHeight = 40
    val trueSlide = 17

    // Create a textured background with distinct luminance variation per column
    val bgPixels = IntArray(bgWidth * bgHeight) { idx ->
      val x = idx % bgWidth
      val y = idx / bgWidth
      val r = ((x * 7 + y * 5) % 180) + 20
      (0xFF shl 24) or (r shl 16) or (r shl 8) or r
    }

    // Create foreground copying background pixels at `trueSlide` for opaque regions,
    // with transparent cutouts that create clean opaque<->transparent step edges.
    val fgPixels = IntArray(fgWidth * fgHeight) { idx ->
      val x = idx % fgWidth
      val y = idx / fgWidth
      val isCutout = (x in 12..18 && y in 12..28) || (x in 24..30 && y in 14..26)
      if (isCutout) {
        0x00000000
      } else {
        bgPixels[(x + trueSlide) + y * bgWidth]
      }
    }

    val detectedSlide = aligner.alignBackgroundSlidePixels(
      fgPixels = fgPixels,
      fgWidth = fgWidth,
      fgHeight = fgHeight,
      bgPixels = bgPixels,
      bgWidth = bgWidth,
      bgHeight = bgHeight
    )

    assertTrue(
      "Expected detected slide near $trueSlide (±2), got $detectedSlide",
      kotlin.math.abs(detectedSlide - trueSlide) <= 2
    )
  }

  @Test
  fun `alignBackgroundSlidePixels returns 0 when background is not wider than foreground`() {
    val pixels = IntArray(20 * 20) { 0xFF808080.toInt() }
    assertEquals(
      0,
      aligner.alignBackgroundSlidePixels(pixels, 20, 20, pixels, 20, 20)
    )
  }
}
