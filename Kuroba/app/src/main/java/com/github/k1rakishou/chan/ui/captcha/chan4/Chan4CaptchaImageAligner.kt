package com.github.k1rakishou.chan.ui.captcha.chan4

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure-Kotlin port of Chance's `_alignImage` (`lib/widgets/captcha_4chan.dart`) for aligning
 * 4chan's legacy sliding-background text captcha foreground & background images.
 *
 * The pixel-array entrypoint [alignBackgroundSlidePixels] is completely platform-independent
 * so it can be unit tested deterministically on the JVM without Android framework mocks.
 */
class Chan4CaptchaImageAligner {

  private data class EdgeCheck(
    val x: Int,
    val bgPixelOffset: Int,
    val fgRankIdx: Int
  )

  private data class DupeMatch(
    val mismatch: Long,
    val sweep: Int
  )

  fun alignBackgroundSlide(
    foreground: Bitmap,
    background: Bitmap,
    backgroundWidthOverride: Int? = null
  ): Int {
    val fgWidth = foreground.width
    val fgHeight = foreground.height
    val bgWidth = background.width
    val bgHeight = background.height

    val fgPixels = IntArray(fgWidth * fgHeight)
    foreground.getPixels(fgPixels, 0, fgWidth, 0, 0, fgWidth, fgHeight)

    val bgPixels = IntArray(bgWidth * bgHeight)
    background.getPixels(bgPixels, 0, bgWidth, 0, 0, bgWidth, bgHeight)

    return alignBackgroundSlidePixels(
      fgPixels = fgPixels,
      fgWidth = fgWidth,
      fgHeight = fgHeight,
      bgPixels = bgPixels,
      bgWidth = bgWidth,
      bgHeight = bgHeight,
      backgroundWidthOverride = backgroundWidthOverride
    )
  }

  /**
   * Computes the optimal horizontal slide offset (in pixels) that aligns [background] beneath
   * [foreground]. Pixel arrays are standard Android ARGB_8888 (`0xAARRGGBB`).
   */
  fun alignBackgroundSlidePixels(
    fgPixels: IntArray,
    fgWidth: Int,
    fgHeight: Int,
    bgPixels: IntArray,
    bgWidth: Int,
    bgHeight: Int,
    backgroundWidthOverride: Int? = null
  ): Int {
    if (fgWidth <= 5 || fgHeight <= 5 || bgWidth <= 0 || bgHeight <= 0) {
      return 0
    }

    val maxSlide = (backgroundWidthOverride ?: bgWidth) - fgWidth
    if (maxSlide <= 0) {
      return 0
    }

    val toCheck = ArrayList<EdgeCheck>()
    val y0fg = floor(fgHeight * 0.2).toInt().coerceAtLeast(2)
    val y1fg = ceil(fgHeight * 0.8).toInt().coerceAtMost(fgHeight - 3)
    if (y1fg <= y0fg) {
      return 0
    }

    val fgSortedColumn = IntArray(y1fg - y0fg)
    val fgClearColumns = ArrayList<Int>()

    for (x in 2 until (fgWidth - 3)) {
      for (y in y0fg until y1fg) {
        val argb = fgPixels[x + (y * fgWidth)]
        fgSortedColumn[y - y0fg] = red(argb)
      }
      fgSortedColumn.sort()

      var isClearColumn = true
      for (y in y0fg until y1fg) {
        val thisPos = x + (y * fgWidth)
        val thisArgb = fgPixels[thisPos]
        val thisRed = red(thisArgb)
        val thisA = alpha(thisArgb)
        if (thisA != 0) {
          isClearColumn = false
        }

        val rightA1 = alpha(fgPixels[thisPos + 1])
        val rightA2 = alpha(fgPixels[thisPos + 2])
        val rightA3 = alpha(fgPixels[thisPos + 3])

        val downPos1 = thisPos + fgWidth
        val downA1 = alpha(fgPixels[downPos1])
        val downA2 = alpha(fgPixels[thisPos + (2 * fgWidth)])
        val downA3 = alpha(fgPixels[thisPos + (3 * fgWidth)])

        val leftA1 = alpha(fgPixels[thisPos - 1])
        val leftA2 = alpha(fgPixels[thisPos - 2])

        val upA1 = alpha(fgPixels[thisPos - fgWidth])
        val upA2 = alpha(fgPixels[thisPos - (2 * fgWidth)])

        if (thisA > rightA1 && thisA == leftA1 && thisA == leftA2 && rightA1 == rightA2 && rightA1 == rightA3) {
          val thisFgIdx = binarySearchCountBefore(fgSortedColumn, thisRed)
          toCheck.add(EdgeCheck(x = x + 1, bgPixelOffset = (x + 1) + (y * bgWidth), fgRankIdx = thisFgIdx))
        } else if (thisA < rightA1 && thisA == leftA1 && thisA == leftA2 && rightA1 == rightA2 && rightA1 == rightA3) {
          val rightRed = red(fgPixels[thisPos + 1])
          val rightFgIdx = binarySearchCountBefore(fgSortedColumn, rightRed)
          toCheck.add(EdgeCheck(x = x, bgPixelOffset = x + (y * bgWidth), fgRankIdx = rightFgIdx))
        }

        if (thisA > downA1 && thisA == upA1 && thisA == upA2 && downA1 == downA2 && downA1 == downA3) {
          val thisFgIdx = binarySearchCountBefore(fgSortedColumn, thisRed)
          toCheck.add(EdgeCheck(x = x, bgPixelOffset = x + ((y + 1) * bgWidth), fgRankIdx = thisFgIdx))
        } else if (thisA < downA1 && thisA == upA1 && thisA == upA2 && downA1 == downA2 && downA1 == downA3) {
          val downRed = red(fgPixels[downPos1])
          val downFgIdx = binarySearchCountBefore(fgSortedColumn, downRed)
          toCheck.add(EdgeCheck(x = x, bgPixelOffset = x + (y * bgWidth), fgRankIdx = downFgIdx))
        }
      }

      if (isClearColumn) {
        fgClearColumns.add(x)
      }
    }

    val y0bg = floor(bgHeight * 0.2).toInt()
    val y1bg = ceil(bgHeight * 0.8).toInt()
    val bgBandHeight = (y1bg - y0bg).coerceAtLeast(1)
    val bgSortedColumns = Array(bgWidth) { IntArray(bgBandHeight) }

    for (x in 0 until bgWidth) {
      val col = bgSortedColumns[x]
      for (y in y0bg until y1bg) {
        col[y - y0bg] = red(bgPixels[x + (y * bgWidth)])
      }
      col.sort()
    }

    val bestDupes = Array(bgWidth) { DupeMatch(mismatch = Long.MAX_VALUE, sweep = -1) }
    for (x0 in 0 until (bgWidth - 5)) {
      sweepLoop@ for (sweep in DUPE_SWEEPS) {
        val x1 = x0 + sweep
        if (x1 >= bgWidth) {
          continue
        }

        var mismatch = 0L
        val bestMismatch = bestDupes[x0].mismatch
        for (y in 0 until bgHeight) {
          val r0 = red(bgPixels[x0 + (y * bgWidth)])
          val r1 = red(bgPixels[x1 + (y * bgWidth)])
          mismatch += abs(r1 - r0)
          if (mismatch >= bestMismatch) {
            continue@sweepLoop
          }
        }

        bestDupes[x0] = DupeMatch(mismatch = mismatch, sweep = sweep)
        if (mismatch == 0L) {
          break
        }
      }
    }

    val dupeThreshold = 5L * bgHeight
    val dupeCols = BooleanArray(bgWidth) { x ->
      bestDupes[x].mismatch < dupeThreshold && x > 0 && bestDupes[x - 1].sweep == bestDupes[x].sweep
    }
    val emptyCols = BooleanArray(bgWidth) { x ->
      val col = bgSortedColumns[x]
      val mMin = col.first()
      val mMax = col.last()
      mMin > 103 || (mMax - mMin) < 10
    }

    val bgSize = bgWidth * bgHeight
    val halfBgHeight = bgBandHeight / 2
    val mismatches = LongArray(maxSlide)
    val dupePenalty = bgHeight.toLong() * 250L
    val emptyPenalty = (0.75 * dupePenalty).roundToInt().toLong()

    for (xSlide in 0 until maxSlide) {
      var mismatch = 0L

      for (i in 0 until fgClearColumns.size) {
        val x = fgClearColumns[i] + xSlide
        if (x >= bgWidth) {
          continue
        }
        if (dupeCols[x]) {
          mismatch += dupePenalty
        }
        if (emptyCols[x]) {
          mismatch += emptyPenalty
        }
      }

      for (i in 0 until toCheck.size) {
        val check = toCheck[i]
        val pos = check.bgPixelOffset + xSlide
        if (pos < 0 || pos >= bgSize) {
          continue
        }
        val bgColIdx = check.x + xSlide
        if (bgColIdx < 0 || bgColIdx >= bgWidth) {
          continue
        }

        val thisRed = red(bgPixels[pos])
        val bgIdx = binarySearchCountBefore(bgSortedColumns[bgColIdx], thisRed)
        val diff = bgIdx - check.fgRankIdx
        if (diff != 0) {
          mismatch += abs(diff).toLong() * abs(bgIdx - halfBgHeight).toLong()
        }
      }

      mismatches[xSlide] = mismatch
    }

    if (maxSlide == 1) {
      return 0
    }

    var bestSlide = 0
    var lowestMismatch = Double.POSITIVE_INFINITY
    for (x in 0 until maxSlide) {
      val smoothed = when (x) {
        0 -> (mismatches[0] + mismatches[0] + mismatches[1]) / 3.0
        maxSlide - 1 -> (mismatches[maxSlide - 2] + mismatches[maxSlide - 1] + mismatches[maxSlide - 1]) / 3.0
        else -> (mismatches[x - 1] + mismatches[x] + mismatches[x] + mismatches[x + 1]) / 4.0
      }

      if (smoothed < lowestMismatch) {
        lowestMismatch = smoothed
        bestSlide = x
      }
    }

    return bestSlide
  }

  /**
   * Composites [foreground] and optional [background] at [slide] into a single PNG matching
   * Chance's `_Captcha4ChanCustomPainter` so `/solve` receives the exact image expected.
   */
  fun compositeCaptchaPng(
    foreground: Bitmap,
    background: Bitmap?,
    slide: Int
  ): ByteArray {
    val composite = compositeCaptchaBitmap(foreground, background, slide)
    try {
      val stream = ByteArrayOutputStream()
      composite.compress(Bitmap.CompressFormat.PNG, 100, stream)
      return stream.toByteArray()
    } finally {
      composite.recycle()
    }
  }

  fun compositeCaptchaBitmap(
    foreground: Bitmap,
    background: Bitmap?,
    slide: Int
  ): Bitmap {
    val width = if (background != null) min(background.width, foreground.width) else foreground.width
    val height = foreground.height
    val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    if (background != null) {
      val fgSlide = background.width < foreground.width
      if (fgSlide) {
        canvas.drawBitmap(background, 0f, 0f, paint)
        val srcRect = Rect(slide, 0, (slide + width).coerceAtMost(foreground.width), height)
        val dstRect = Rect(0, 0, srcRect.width(), height)
        canvas.drawBitmap(foreground, srcRect, dstRect, paint)
      } else {
        val srcRect = Rect(slide, 0, (slide + width).coerceAtMost(background.width), background.height)
        val dstRect = Rect(0, 0, srcRect.width(), height)
        canvas.drawBitmap(background, srcRect, dstRect, paint)
        canvas.drawBitmap(foreground, 0f, 0f, paint)
      }
    } else {
      canvas.drawBitmap(foreground, 0f, 0f, paint)
    }

    return output
  }

  /**
   * Returns the count of elements in sorted [array] that are <= [value], matching Chance's
   * `binarySearchCountBefore((r) => r > value)`.
   */
  internal fun binarySearchCountBefore(array: IntArray, value: Int): Int {
    var low = 0
    var high = array.size
    while (low < high) {
      val mid = (low + high) ushr 1
      if (array[mid] <= value) {
        low = mid + 1
      } else {
        high = mid
      }
    }
    return low
  }

  private inline fun alpha(argb: Int): Int = (argb ushr 24) and 0xFF
  private inline fun red(argb: Int): Int = (argb ushr 16) and 0xFF

  companion object {
    private val DUPE_SWEEPS = intArrayOf(5, 6, 7, 8, 9, 11, 13)
  }
}
