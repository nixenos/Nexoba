package com.github.k1rakishou.core_themes

import android.app.WallpaperManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import androidx.annotation.ColorInt
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.google.android.material.color.MaterialColors
import kotlin.math.max
import kotlin.math.min
import androidx.compose.ui.graphics.Color as ComposeColor

/**
 * Generates Material You (Material 3) [ChanTheme] instances from Android's system dynamic palette:
 * - Android 12+ (API 31+): native system tonal palette via [dynamicDarkColorScheme] / [dynamicLightColorScheme]
 * - Android 8.1–11 (API 27–30): seed extraction from [WallpaperManager.getWallpaperColors]
 * - Android 6.0–8.0 (API 23–26) or explicit seed override: tonal palette generated from seed color
 *
 * Harmonizes 4chan-specific semantic colors (`>greentext`, poster names, quotes) toward the
 * user's dynamic primary hue while guaranteeing WCAG AA (>= 4.5:1) contrast on the active surface.
 */
object MaterialYouThemeBuilder {

  private const val SEED_GREENTEXT_LIGHT = 0xFF6B8E23.toInt()
  private const val SEED_GREENTEXT_DARK = 0xFF8CC84B.toInt()
  private const val SEED_POST_NAME_LIGHT = 0xFF117743.toInt()
  private const val SEED_POST_NAME_DARK = 0xFF56C285.toInt()
  private const val SEED_QUOTE_LIGHT = 0xFFC62828.toInt()
  private const val SEED_QUOTE_DARK = 0xFFEF6C6C.toInt()
  private const val DEFAULT_SEED_COLOR = 0xFF5C6BC0.toInt()
  private const val MIN_AA_CONTRAST = 4.5

  fun buildDynamicTheme(
    context: Context,
    isDark: Boolean,
    pureBlackAmoled: Boolean = false,
    @ColorInt customSeedColor: Int? = null
  ): ChanTheme {
    val scheme: ColorScheme = when {
      customSeedColor == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      else -> {
        val seed = customSeedColor
          ?: extractWallpaperSeedColor(context)
          ?: DEFAULT_SEED_COLOR
        buildSeedColorScheme(seedColor = seed, isDark = isDark)
      }
    }

    return buildThemeFromColorScheme(
      scheme = scheme,
      isDark = isDark,
      pureBlackAmoled = pureBlackAmoled
    )
  }

  fun buildThemeFromSeed(
    @ColorInt seedColor: Int,
    isDark: Boolean,
    pureBlackAmoled: Boolean = false
  ): ChanTheme {
    val scheme = buildSeedColorScheme(seedColor = seedColor, isDark = isDark)
    return buildThemeFromColorScheme(
      scheme = scheme,
      isDark = isDark,
      pureBlackAmoled = pureBlackAmoled
    )
  }

  fun buildThemeFromColorScheme(
    scheme: ColorScheme,
    isDark: Boolean,
    pureBlackAmoled: Boolean
  ): ChanTheme {
    val primary = scheme.primary.toArgb()
    val secondary = scheme.secondary.toArgb()
    val tertiary = scheme.tertiary.toArgb()
    val primaryContainer = scheme.primaryContainer.toArgb()
    val onPrimaryContainer = scheme.onPrimaryContainer.toArgb()
    val secondaryContainer = scheme.secondaryContainer.toArgb()
    val onSecondaryContainer = scheme.onSecondaryContainer.toArgb()
    val tertiaryContainer = scheme.tertiaryContainer.toArgb()
    val error = scheme.error.toArgb()
    val onSurface = scheme.onSurface.toArgb()
    val onSurfaceVariant = scheme.onSurfaceVariant.toArgb()
    val outline = scheme.outline.toArgb()
    val outlineVariant = scheme.outlineVariant.toArgb()

    val surface: Int
    val surfaceContainerLow: Int
    val surfaceContainer: Int
    val surfaceContainerHigh: Int
    val surfaceContainerHighest: Int

    if (isDark && pureBlackAmoled) {
      surface = 0xFF000000.toInt()
      surfaceContainerLow = 0xFF0D0D10.toInt()
      surfaceContainer = 0xFF141418.toInt()
      surfaceContainerHigh = 0xFF1C1C22.toInt()
      surfaceContainerHighest = 0xFF24242B.toInt()
    } else {
      surface = scheme.surface.toArgb()
      surfaceContainerLow = scheme.surfaceContainerLow.toArgb()
      surfaceContainer = scheme.surfaceContainer.toArgb()
      surfaceContainerHigh = scheme.surfaceContainerHigh.toArgb()
      surfaceContainerHighest = scheme.surfaceContainerHighest.toArgb()
    }

    val rawGreentext = harmonizeSafe(
      colorToHarmonize = if (isDark) SEED_GREENTEXT_DARK else SEED_GREENTEXT_LIGHT,
      primary = primary
    )
    val greentext = ensureContrast(rawGreentext, surface, isDark, MIN_AA_CONTRAST)

    val rawPostName = harmonizeSafe(
      colorToHarmonize = if (isDark) SEED_POST_NAME_DARK else SEED_POST_NAME_LIGHT,
      primary = primary
    )
    val postName = ensureContrast(rawPostName, surface, isDark, MIN_AA_CONTRAST)

    val rawQuote = harmonizeSafe(
      colorToHarmonize = if (isDark) SEED_QUOTE_DARK else SEED_QUOTE_LIGHT,
      primary = primary
    )
    val postQuote = ensureContrast(rawQuote, surface, isDark, MIN_AA_CONTRAST)
    val postSubject = ensureContrast(primary, surface, isDark, MIN_AA_CONTRAST)
    val postLink = ensureContrast(secondary, surface, isDark, MIN_AA_CONTRAST)
    val postHighlightQuote = ensureContrast(tertiary, surface, isDark, MIN_AA_CONTRAST)

    val highlightedPost = ColorUtils.setAlphaComponent(
      secondaryContainer,
      if (isDark) 115 else 130
    )

    val themeName = when {
      isDark && pureBlackAmoled -> "Material You (AMOLED)"
      isDark -> "Material You (Dark)"
      else -> "Material You (Light)"
    }

    return ChanTheme(
      name = themeName,
      isLightTheme = !isDark,
      lightStatusBar = isDark,
      lightNavBar = isDark,
      accentColor = primary,
      primaryColor = surfaceContainer,
      backColor = surface,
      backColorSecondary = surfaceContainerLow,
      errorColor = error,
      textColorPrimary = onSurface,
      textColorSecondary = onSurfaceVariant,
      textColorHint = outline,
      postHighlightedColor = highlightedPost,
      postSavedReplyColor = tertiary,
      postSubjectColor = postSubject,
      postDetailsColor = onSurfaceVariant,
      postNameColor = postName,
      postInlineQuoteColor = greentext,
      postQuoteColor = postQuote,
      postHighlightQuoteColor = postHighlightQuote,
      postLinkColor = postLink,
      postSpoilerColor = surfaceContainerHighest,
      postSpoilerRevealTextColor = onSurface,
      postUnseenLabelColor = tertiary,
      dividerColor = outlineVariant,
      bookmarkCounterNotWatchingColor = outline,
      bookmarkCounterHasRepliesColor = error,
      bookmarkCounterNormalColor = primary,
      scrollbarTrackColor = surfaceContainerHighest,
      scrollbarThumbColorNormal = outline,
      scrollbarThumbColorDragged = primary,
      isMaterialYou = true,
      surfaceContainerColor = surfaceContainer,
      surfaceContainerHighColor = surfaceContainerHigh,
      surfaceContainerHighestColor = surfaceContainerHighest,
      primaryContainerColor = primaryContainer,
      onPrimaryContainerColor = onPrimaryContainer,
      secondaryContainerColor = secondaryContainer,
      onSecondaryContainerColor = onSecondaryContainer,
      tertiaryColor = tertiary,
      tertiaryContainerColor = tertiaryContainer,
      outlineVariantColor = outlineVariant
    )
  }

  /**
   * Computes a lightweight fingerprint of the current system Material You palette + night mode so
   * [ThemeEngine] can detect live wallpaper updates without redundant repaints.
   */
  fun computeSystemPaletteFingerprint(context: Context): Int {
    val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
    var hash = 31 * uiMode

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      hash = 31 * hash + ContextCompat.getColor(context, android.R.color.system_accent1_500)
      hash = 31 * hash + ContextCompat.getColor(context, android.R.color.system_accent2_500)
      hash = 31 * hash + ContextCompat.getColor(context, android.R.color.system_neutral1_500)
    } else {
      val seed = extractWallpaperSeedColor(context) ?: DEFAULT_SEED_COLOR
      hash = 31 * hash + seed
    }

    return hash
  }

  private fun extractWallpaperSeedColor(context: Context): Int? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) {
      return null
    }

    return try {
      WallpaperManager.getInstance(context)
        .getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        ?.primaryColor
        ?.toArgb()
    } catch (_: Throwable) {
      null
    }
  }

  internal fun buildSeedColorScheme(@ColorInt seedColor: Int, isDark: Boolean): ColorScheme {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seedColor, hsl)
    val hue = hsl[0]
    val sat = hsl[1].coerceIn(0.28f, 0.78f)
    val tertiaryHue = (hue + 60f) % 360f

    fun tone(h: Float, s: Float, l: Float): ComposeColor {
      return ComposeColor(ColorUtils.HSLToColor(floatArrayOf(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))))
    }

    return if (isDark) {
      darkColorScheme(
        primary = tone(hue, sat * 0.85f, 0.78f),
        onPrimary = tone(hue, sat, 0.16f),
        primaryContainer = tone(hue, sat * 0.75f, 0.28f),
        onPrimaryContainer = tone(hue, sat * 0.85f, 0.90f),
        secondary = tone(hue, sat * 0.35f, 0.76f),
        onSecondary = tone(hue, sat * 0.4f, 0.18f),
        secondaryContainer = tone(hue, sat * 0.35f, 0.28f),
        onSecondaryContainer = tone(hue, sat * 0.45f, 0.90f),
        tertiary = tone(tertiaryHue, sat * 0.55f, 0.78f),
        onTertiary = tone(tertiaryHue, sat * 0.6f, 0.18f),
        tertiaryContainer = tone(tertiaryHue, sat * 0.45f, 0.28f),
        onTertiaryContainer = tone(tertiaryHue, sat * 0.6f, 0.92f),
        background = tone(hue, 0.10f, 0.08f),
        onBackground = tone(hue, 0.08f, 0.90f),
        surface = tone(hue, 0.10f, 0.08f),
        onSurface = tone(hue, 0.08f, 0.90f),
        surfaceVariant = tone(hue, 0.12f, 0.26f),
        onSurfaceVariant = tone(hue, 0.10f, 0.76f),
        surfaceContainerLowest = tone(hue, 0.10f, 0.05f),
        surfaceContainerLow = tone(hue, 0.10f, 0.11f),
        surfaceContainer = tone(hue, 0.11f, 0.13f),
        surfaceContainerHigh = tone(hue, 0.12f, 0.17f),
        surfaceContainerHighest = tone(hue, 0.13f, 0.22f),
        outline = tone(hue, 0.10f, 0.56f),
        outlineVariant = tone(hue, 0.12f, 0.28f),
        error = ComposeColor(0xFFFFB4AB),
        onError = ComposeColor(0xFF690005),
        errorContainer = ComposeColor(0xFF93000A),
        onErrorContainer = ComposeColor(0xFFFFDAD6)
      )
    } else {
      lightColorScheme(
        primary = tone(hue, sat, 0.38f),
        onPrimary = ComposeColor.White,
        primaryContainer = tone(hue, sat * 0.85f, 0.88f),
        onPrimaryContainer = tone(hue, sat, 0.14f),
        secondary = tone(hue, sat * 0.35f, 0.40f),
        onSecondary = ComposeColor.White,
        secondaryContainer = tone(hue, sat * 0.45f, 0.88f),
        onSecondaryContainer = tone(hue, sat * 0.45f, 0.16f),
        tertiary = tone(tertiaryHue, sat * 0.55f, 0.38f),
        onTertiary = ComposeColor.White,
        tertiaryContainer = tone(tertiaryHue, sat * 0.55f, 0.90f),
        onTertiaryContainer = tone(tertiaryHue, sat * 0.6f, 0.16f),
        background = tone(hue, 0.14f, 0.98f),
        onBackground = tone(hue, 0.12f, 0.11f),
        surface = tone(hue, 0.14f, 0.98f),
        onSurface = tone(hue, 0.12f, 0.11f),
        surfaceVariant = tone(hue, 0.16f, 0.90f),
        onSurfaceVariant = tone(hue, 0.12f, 0.32f),
        surfaceContainerLowest = ComposeColor.White,
        surfaceContainerLow = tone(hue, 0.16f, 0.95f),
        surfaceContainer = tone(hue, 0.18f, 0.93f),
        surfaceContainerHigh = tone(hue, 0.20f, 0.90f),
        surfaceContainerHighest = tone(hue, 0.22f, 0.87f),
        outline = tone(hue, 0.12f, 0.48f),
        outlineVariant = tone(hue, 0.14f, 0.78f),
        error = ComposeColor(0xFFBA1A1A),
        onError = ComposeColor.White,
        errorContainer = ComposeColor(0xFFFFDAD6),
        onErrorContainer = ComposeColor(0xFF410002)
      )
    }
  }

  private fun harmonizeSafe(@ColorInt colorToHarmonize: Int, @ColorInt primary: Int): Int {
    return try {
      MaterialColors.harmonize(colorToHarmonize, primary)
    } catch (_: Throwable) {
      colorToHarmonize
    }
  }

  /**
   * Adjusts HSL lightness of [foreground] until WCAG contrast against [background] reaches
   * [minContrast] (default 4.5:1 AA).
   */
  internal fun ensureContrast(
    @ColorInt foreground: Int,
    @ColorInt background: Int,
    isDarkBg: Boolean,
    minContrast: Double = MIN_AA_CONTRAST
  ): Int {
    val opaqueBg = ColorUtils.setAlphaComponent(background, 255)
    var candidate = ColorUtils.setAlphaComponent(foreground, 255)
    if (ColorUtils.calculateContrast(candidate, opaqueBg) >= minContrast) {
      return candidate
    }

    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(candidate, hsl)
    repeat(16) {
      hsl[2] = if (isDarkBg) {
        min(0.96f, hsl[2] + 0.05f)
      } else {
        max(0.08f, hsl[2] - 0.05f)
      }
      candidate = ColorUtils.HSLToColor(hsl)
      if (ColorUtils.calculateContrast(candidate, opaqueBg) >= minContrast) {
        return candidate
      }
    }

    return candidate
  }
}
