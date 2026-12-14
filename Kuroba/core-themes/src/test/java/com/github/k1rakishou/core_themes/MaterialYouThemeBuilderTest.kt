package com.github.k1rakishou.core_themes

import androidx.core.graphics.ColorUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MaterialYouThemeBuilderTest {

  @Test
  fun `buildThemeFromSeed dark and light satisfy WCAG AA contrast for 4chan semantic colors`() {
    val seeds = intArrayOf(
      0xFF5C6BC0.toInt(), // Indigo
      0xFFE91E63.toInt(), // Pink
      0xFF009688.toInt(), // Teal
      0xFFFFEB3B.toInt(), // Bright yellow edge case
      0xFF795548.toInt()  // Brown
    )

    for (seed in seeds) {
      for (isDark in listOf(true, false)) {
        val theme = MaterialYouThemeBuilder.buildThemeFromSeed(
          seedColor = seed,
          isDark = isDark,
          pureBlackAmoled = false
        )

        assertTrue(theme.isMaterialYou)
        assertEquals(!isDark, theme.isLightTheme)
        assertEquals(isDark, theme.lightStatusBar)

        val bg = ColorUtils.setAlphaComponent(theme.backColor, 255)
        val greentextContrast = ColorUtils.calculateContrast(theme.postInlineQuoteColor, bg)
        val nameContrast = ColorUtils.calculateContrast(theme.postNameColor, bg)
        val quoteContrast = ColorUtils.calculateContrast(theme.postQuoteColor, bg)

        assertTrue(
          "Greentext contrast ($greentextContrast) below 4.5 for seed=${Integer.toHexString(seed)} isDark=$isDark",
          greentextContrast >= 4.5
        )
        assertTrue(
          "PostName contrast ($nameContrast) below 4.5 for seed=${Integer.toHexString(seed)} isDark=$isDark",
          nameContrast >= 4.5
        )
        assertTrue(
          "PostQuote contrast ($quoteContrast) below 4.5 for seed=${Integer.toHexString(seed)} isDark=$isDark",
          quoteContrast >= 4.5
        )
      }
    }
  }

  @Test
  fun `pure black AMOLED dark theme uses true black canvas and distinct tonal containers`() {
    val theme = MaterialYouThemeBuilder.buildThemeFromSeed(
      seedColor = 0xFF5C6BC0.toInt(),
      isDark = true,
      pureBlackAmoled = true
    )

    assertEquals(0xFF000000.toInt(), theme.backColor)
    assertFalse(theme.backColor == theme.backColorSecondary)
    assertFalse(theme.backColorSecondary == theme.surfaceContainerColor)
    assertFalse(theme.surfaceContainerColor == theme.surfaceContainerHighColor)

    val m3Scheme = theme.toMaterial3ColorScheme()
    assertEquals(theme.backColorCompose, m3Scheme.surface)
    assertEquals(theme.accentColorCompose, m3Scheme.primary)
    assertEquals(theme.primaryContainerCompose, m3Scheme.primaryContainer)
    assertEquals(theme.secondaryContainerCompose, m3Scheme.secondaryContainer)
  }
}
