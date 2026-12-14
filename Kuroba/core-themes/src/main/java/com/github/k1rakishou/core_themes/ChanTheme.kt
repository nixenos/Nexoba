package com.github.k1rakishou.core_themes

import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.graphics.Typeface
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CheckboxColors
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.github.k1rakishou.core_themes.ThemeEngine.Companion.manipulateColor

object KurobaContentAlpha {
  const val high: Float = 1.0f
  const val medium: Float = 0.74f
  const val disabled: Float = 0.38f
}

@SuppressLint("ResourceType")
open class ChanTheme(
  // Don't forget to update ThemeParser's gson when this class changes !!!
  val name: String,
  val isLightTheme: Boolean,
  val lightStatusBar: Boolean,
  val lightNavBar: Boolean,
  val accentColor: Int,
  val primaryColor: Int,
  val backColor: Int,
  val backColorSecondary: Int,
  val errorColor: Int,
  val textColorPrimary: Int,
  val textColorSecondary: Int,
  val textColorHint: Int,
  val postHighlightedColor: Int,
  val postSavedReplyColor: Int,
  val postSubjectColor: Int,
  val postDetailsColor: Int,
  val postNameColor: Int,
  val postInlineQuoteColor: Int,
  val postQuoteColor: Int,
  val postHighlightQuoteColor: Int,
  val postLinkColor: Int,
  val postSpoilerColor: Int,
  val postSpoilerRevealTextColor: Int,
  val postUnseenLabelColor: Int,
  val dividerColor: Int,
  val bookmarkCounterNotWatchingColor: Int,
  val bookmarkCounterHasRepliesColor: Int,
  val bookmarkCounterNormalColor: Int,
  val scrollbarTrackColor: Int = ChanTheme.DefaultScrollbarTrackColor,
  val scrollbarThumbColorNormal: Int = ChanTheme.DefaultScrollbarThumbColorNormal,
  val scrollbarThumbColorDragged: Int = accentColor,
  // Material 3 / Material You extended tonal roles (computed defaults keep legacy themes & JSON v1.2 intact)
  val isMaterialYou: Boolean = false,
  val surfaceContainerColor: Int = if (isLightTheme) {
    manipulateColor(backColorSecondary, 0.96f)
  } else {
    manipulateColor(backColorSecondary, 1.15f)
  },
  val surfaceContainerHighColor: Int = if (isLightTheme) {
    manipulateColor(backColorSecondary, 0.92f)
  } else {
    manipulateColor(backColorSecondary, 1.30f)
  },
  val surfaceContainerHighestColor: Int = if (isLightTheme) {
    manipulateColor(backColorSecondary, 0.88f)
  } else {
    manipulateColor(backColorSecondary, 1.45f)
  },
  val primaryContainerColor: Int = if (isLightTheme) {
    ThemeEngine.updateAlphaForColor(accentColor, 0.18f)
  } else {
    ThemeEngine.updateAlphaForColor(accentColor, 0.28f)
  },
  val onPrimaryContainerColor: Int = textColorPrimary,
  val secondaryContainerColor: Int = if (isLightTheme) {
    ThemeEngine.updateAlphaForColor(accentColor, 0.14f)
  } else {
    ThemeEngine.updateAlphaForColor(accentColor, 0.22f)
  },
  val onSecondaryContainerColor: Int = textColorPrimary,
  val tertiaryColor: Int = postSavedReplyColor,
  val tertiaryContainerColor: Int = ThemeEngine.updateAlphaForColor(postSavedReplyColor, 0.22f),
  val outlineVariantColor: Int = dividerColor,
) {

  open fun copyTheme(
    name: String = this.name,
    isLightTheme: Boolean = this.isLightTheme,
    lightStatusBar: Boolean = this.lightStatusBar,
    lightNavBar: Boolean = this.lightNavBar,
    accentColor: Int = this.accentColor,
    primaryColor: Int = this.primaryColor,
    backColor: Int = this.backColor,
    backColorSecondary: Int = this.backColorSecondary,
    errorColor: Int = this.errorColor,
    textColorPrimary: Int = this.textColorPrimary,
    textColorSecondary: Int = this.textColorSecondary,
    textColorHint: Int = this.textColorHint,
    postHighlightedColor: Int = this.postHighlightedColor,
    postSavedReplyColor: Int = this.postSavedReplyColor,
    postSubjectColor: Int = this.postSubjectColor,
    postDetailsColor: Int = this.postDetailsColor,
    postNameColor: Int = this.postNameColor,
    postInlineQuoteColor: Int = this.postInlineQuoteColor,
    postQuoteColor: Int = this.postQuoteColor,
    postHighlightQuoteColor: Int = this.postHighlightQuoteColor,
    postLinkColor: Int = this.postLinkColor,
    postSpoilerColor: Int = this.postSpoilerColor,
    postSpoilerRevealTextColor: Int = this.postSpoilerRevealTextColor,
    postUnseenLabelColor: Int = this.postUnseenLabelColor,
    dividerColor: Int = this.dividerColor,
    bookmarkCounterNotWatchingColor: Int = this.bookmarkCounterNotWatchingColor,
    bookmarkCounterHasRepliesColor: Int = this.bookmarkCounterHasRepliesColor,
    bookmarkCounterNormalColor: Int = this.bookmarkCounterNormalColor,
    scrollbarTrackColor: Int = this.scrollbarTrackColor,
    scrollbarThumbColorNormal: Int = this.scrollbarThumbColorNormal,
    scrollbarThumbColorDragged: Int = this.scrollbarThumbColorDragged,
    isMaterialYou: Boolean = this.isMaterialYou,
    surfaceContainerColor: Int = this.surfaceContainerColor,
    surfaceContainerHighColor: Int = this.surfaceContainerHighColor,
    surfaceContainerHighestColor: Int = this.surfaceContainerHighestColor,
    primaryContainerColor: Int = this.primaryContainerColor,
    onPrimaryContainerColor: Int = this.onPrimaryContainerColor,
    secondaryContainerColor: Int = this.secondaryContainerColor,
    onSecondaryContainerColor: Int = this.onSecondaryContainerColor,
    tertiaryColor: Int = this.tertiaryColor,
    tertiaryContainerColor: Int = this.tertiaryContainerColor,
    outlineVariantColor: Int = this.outlineVariantColor,
  ): ChanTheme {
    return ChanTheme(
      name = name,
      isLightTheme = isLightTheme,
      lightStatusBar = lightStatusBar,
      lightNavBar = lightNavBar,
      accentColor = accentColor,
      primaryColor = primaryColor,
      backColor = backColor,
      backColorSecondary = backColorSecondary,
      errorColor = errorColor,
      textColorPrimary = textColorPrimary,
      textColorSecondary = textColorSecondary,
      textColorHint = textColorHint,
      postHighlightedColor = postHighlightedColor,
      postSavedReplyColor = postSavedReplyColor,
      postSubjectColor = postSubjectColor,
      postDetailsColor = postDetailsColor,
      postNameColor = postNameColor,
      postInlineQuoteColor = postInlineQuoteColor,
      postQuoteColor = postQuoteColor,
      postHighlightQuoteColor = postHighlightQuoteColor,
      postLinkColor = postLinkColor,
      postSpoilerColor = postSpoilerColor,
      postSpoilerRevealTextColor = postSpoilerRevealTextColor,
      postUnseenLabelColor = postUnseenLabelColor,
      dividerColor = dividerColor,
      bookmarkCounterNotWatchingColor = bookmarkCounterNotWatchingColor,
      bookmarkCounterHasRepliesColor = bookmarkCounterHasRepliesColor,
      bookmarkCounterNormalColor = bookmarkCounterNormalColor,
      scrollbarTrackColor = scrollbarTrackColor,
      scrollbarThumbColorNormal = scrollbarThumbColorNormal,
      scrollbarThumbColorDragged = scrollbarThumbColorDragged,
      isMaterialYou = isMaterialYou,
      surfaceContainerColor = surfaceContainerColor,
      surfaceContainerHighColor = surfaceContainerHighColor,
      surfaceContainerHighestColor = surfaceContainerHighestColor,
      primaryContainerColor = primaryContainerColor,
      onPrimaryContainerColor = onPrimaryContainerColor,
      secondaryContainerColor = secondaryContainerColor,
      onSecondaryContainerColor = onSecondaryContainerColor,
      tertiaryColor = tertiaryColor,
      tertiaryContainerColor = tertiaryContainerColor,
      outlineVariantColor = outlineVariantColor
    )
  }

  val isDarkTheme: Boolean
    get() = !isLightTheme

  val isBackColorDark: Boolean
    get() = ThemeEngine.isDarkColor(backColor)
  val isBackColorLight: Boolean
    get() = !isBackColorDark

  val accentColorCompose by lazy(LazyThreadSafetyMode.NONE) { Color(accentColor) }
  val primaryColorCompose by lazy(LazyThreadSafetyMode.NONE) { Color(primaryColor) }
  val backColorCompose by lazy(LazyThreadSafetyMode.NONE) { Color(backColor) }
  val backColorSecondaryCompose by lazy(LazyThreadSafetyMode.NONE) { Color(backColorSecondary) }
  val textColorPrimaryCompose by lazy(LazyThreadSafetyMode.NONE) { Color(textColorPrimary) }
  val textColorSecondaryCompose by lazy(LazyThreadSafetyMode.NONE) { Color(textColorSecondary) }
  val textColorHintCompose by lazy(LazyThreadSafetyMode.NONE) { Color(textColorHint) }
  val errorColorCompose by lazy(LazyThreadSafetyMode.NONE) { Color(errorColor) }
  val dividerColorCompose by lazy(LazyThreadSafetyMode.NONE) { Color(dividerColor) }
  val postSubjectColorCompose by lazy(LazyThreadSafetyMode.NONE) { Color(postSubjectColor) }
  val postHighlightedColorCompose by lazy(LazyThreadSafetyMode.NONE) { Color(postHighlightedColor) }
  val bookmarkCounterNotWatchingColorCompose by lazy(LazyThreadSafetyMode.NONE) { Color(bookmarkCounterNotWatchingColor) }
  val bookmarkCounterHasRepliesColorCompose by lazy(LazyThreadSafetyMode.NONE) { Color(bookmarkCounterHasRepliesColor) }
  val bookmarkCounterNormalColorCompose by lazy(LazyThreadSafetyMode.NONE) { Color(bookmarkCounterNormalColor) }
  val postLinkColorCompose by lazy(LazyThreadSafetyMode.NONE) { Color(postLinkColor) }
  val postInlineQuoteColorCompose by lazy(LazyThreadSafetyMode.NONE) { Color(postInlineQuoteColor) }
  val postQuoteColorCompose by lazy(LazyThreadSafetyMode.NONE) { Color(postQuoteColor) }
  val scrollbarTrackColorCompose by lazy(LazyThreadSafetyMode.NONE) { Color(scrollbarTrackColor) }
  val scrollbarThumbColorNormalCompose by lazy(LazyThreadSafetyMode.NONE) { Color(scrollbarThumbColorNormal) }
  val scrollbarThumbColorDraggedCompose by lazy(LazyThreadSafetyMode.NONE) { Color(scrollbarThumbColorDragged) }

  // Material 3 tonal surface & container Compose accessors
  val surfaceContainerCompose by lazy(LazyThreadSafetyMode.NONE) { Color(surfaceContainerColor) }
  val surfaceContainerHighCompose by lazy(LazyThreadSafetyMode.NONE) { Color(surfaceContainerHighColor) }
  val surfaceContainerHighestCompose by lazy(LazyThreadSafetyMode.NONE) { Color(surfaceContainerHighestColor) }
  val primaryContainerCompose by lazy(LazyThreadSafetyMode.NONE) { Color(primaryContainerColor) }
  val onPrimaryContainerCompose by lazy(LazyThreadSafetyMode.NONE) { Color(onPrimaryContainerColor) }
  val secondaryContainerCompose by lazy(LazyThreadSafetyMode.NONE) { Color(secondaryContainerColor) }
  val onSecondaryContainerCompose by lazy(LazyThreadSafetyMode.NONE) { Color(onSecondaryContainerColor) }
  val tertiaryCompose by lazy(LazyThreadSafetyMode.NONE) { Color(tertiaryColor) }
  val tertiaryContainerCompose by lazy(LazyThreadSafetyMode.NONE) { Color(tertiaryContainerColor) }
  val outlineVariantCompose by lazy(LazyThreadSafetyMode.NONE) { Color(outlineVariantColor) }

  fun toMaterial3ColorScheme(): ColorScheme {
    val onAccent = ThemeEngine.resolveTextColor(accentColorCompose)
    val onError = ThemeEngine.resolveTextColor(errorColorCompose)
    return if (isLightTheme) {
      lightColorScheme(
        primary = accentColorCompose,
        onPrimary = onAccent,
        primaryContainer = primaryContainerCompose,
        onPrimaryContainer = onPrimaryContainerCompose,
        secondary = accentColorCompose,
        onSecondary = onAccent,
        secondaryContainer = secondaryContainerCompose,
        onSecondaryContainer = onSecondaryContainerCompose,
        tertiary = tertiaryCompose,
        onTertiary = ThemeEngine.resolveTextColor(tertiaryCompose),
        tertiaryContainer = tertiaryContainerCompose,
        onTertiaryContainer = textColorPrimaryCompose,
        background = backColorCompose,
        onBackground = textColorPrimaryCompose,
        surface = backColorCompose,
        onSurface = textColorPrimaryCompose,
        surfaceVariant = surfaceContainerHighestCompose,
        onSurfaceVariant = textColorSecondaryCompose,
        surfaceContainerLowest = backColorCompose,
        surfaceContainerLow = backColorSecondaryCompose,
        surfaceContainer = surfaceContainerCompose,
        surfaceContainerHigh = surfaceContainerHighCompose,
        surfaceContainerHighest = surfaceContainerHighestCompose,
        outline = textColorHintCompose,
        outlineVariant = outlineVariantCompose,
        error = errorColorCompose,
        onError = onError,
        inverseSurface = Color(0xFF313033),
        inverseOnSurface = Color(0xFFF4EFF4),
        inversePrimary = accentColorCompose
      )
    } else {
      darkColorScheme(
        primary = accentColorCompose,
        onPrimary = onAccent,
        primaryContainer = primaryContainerCompose,
        onPrimaryContainer = onPrimaryContainerCompose,
        secondary = accentColorCompose,
        onSecondary = onAccent,
        secondaryContainer = secondaryContainerCompose,
        onSecondaryContainer = onSecondaryContainerCompose,
        tertiary = tertiaryCompose,
        onTertiary = ThemeEngine.resolveTextColor(tertiaryCompose),
        tertiaryContainer = tertiaryContainerCompose,
        onTertiaryContainer = textColorPrimaryCompose,
        background = backColorCompose,
        onBackground = textColorPrimaryCompose,
        surface = backColorCompose,
        onSurface = textColorPrimaryCompose,
        surfaceVariant = surfaceContainerHighestCompose,
        onSurfaceVariant = textColorSecondaryCompose,
        surfaceContainerLowest = backColorCompose,
        surfaceContainerLow = backColorSecondaryCompose,
        surfaceContainer = surfaceContainerCompose,
        surfaceContainerHigh = surfaceContainerHighCompose,
        surfaceContainerHighest = surfaceContainerHighestCompose,
        outline = textColorHintCompose,
        outlineVariant = outlineVariantCompose,
        error = errorColorCompose,
        onError = onError,
        inverseSurface = Color(0xFFE6E1E5),
        inverseOnSurface = Color(0xFF313033),
        inversePrimary = accentColorCompose
      )
    }
  }

  val selectedOnBackColor: Color
    get() {
      return if (ThemeEngine.isDarkColor(backColor)) {
        Color(0xff909090)
      } else {
        Color(0xff855a5a)
      }
    }

  val toolbarBackgroundComposeColor: Color
    get() = primaryColorCompose

  val onToolbarBackgroundComposeColor: Color
    get() {
      return if (ThemeEngine.isDarkColor(toolbarBackgroundComposeColor)) {
        Color.White
      } else {
        Color.Black
      }
    }

  val colorError = Color.Red
  val colorWarning = Color(0xFFFFA500L)
  val colorInfo = Color.White

  open val mainFont: Typeface = ROBOTO_MEDIUM

  val defaultColors by lazy { loadDefaultColors() }
  val defaultBoldTypeface by lazy { Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }

  private fun loadDefaultColors(): DefaultColors {
    val controlNormalColor = if (isLightTheme) {
      CONTROL_LIGHT_COLOR
    } else {
      CONTROL_DARK_COLOR
    }

    val disabledControlAlpha = (255f * .4f).toInt()

    return DefaultColors(
      disabledControlAlpha = disabledControlAlpha,
      controlNormalColor = controlNormalColor,
      controlNormalColorCompose = Color(controlNormalColor)
    )
  }

  fun getDisabledTextColor(color: Int): Int {
    return if (isLightTheme) {
      manipulateColor(color, 1.3f)
    } else {
      manipulateColor(color, .7f)
    }
  }

  fun getControlDisabledColor(color: Int): Int {
    return ColorStateList.valueOf(color)
      .withAlpha(defaultColors.disabledControlAlpha)
      .defaultColor
  }

  fun getColorByColorId(chanThemeColorId: ChanThemeColorId): Int {
    return when (chanThemeColorId) {
      ChanThemeColorId.PostSubjectColor -> postSubjectColor
      ChanThemeColorId.PostNameColor -> postNameColor
      ChanThemeColorId.AccentColor -> accentColor
      ChanThemeColorId.PostInlineQuoteColor -> postInlineQuoteColor
      ChanThemeColorId.PostQuoteColor -> postQuoteColor
      ChanThemeColorId.BackColorSecondary -> backColorSecondary
      ChanThemeColorId.PostLinkColor -> postLinkColor
      ChanThemeColorId.TextColorPrimary -> textColorPrimary
    }
  }

  @Composable
  fun textFieldColors(): TextFieldColors {
    val iconColor = textColorSecondaryCompose

    return OutlinedTextFieldDefaults.colors(
      focusedTextColor = textColorPrimaryCompose,
      unfocusedTextColor = textColorPrimaryCompose,
      disabledTextColor = textColorPrimaryCompose.copy(alpha = KurobaContentAlpha.disabled),
      errorTextColor = textColorPrimaryCompose,
      focusedContainerColor = Color.Transparent,
      unfocusedContainerColor = Color.Transparent,
      disabledContainerColor = Color.Transparent,
      errorContainerColor = Color.Transparent,
      cursorColor = accentColorCompose,
      errorCursorColor = errorColorCompose,
      focusedBorderColor = accentColorCompose,
      unfocusedBorderColor = defaultColors.controlNormalColorCompose.copy(alpha = KurobaContentAlpha.medium),
      disabledBorderColor = defaultColors.controlNormalColorCompose.copy(alpha = KurobaContentAlpha.disabled),
      errorBorderColor = errorColorCompose,
      focusedLabelColor = accentColorCompose,
      unfocusedLabelColor = textColorSecondaryCompose,
      disabledLabelColor = textColorSecondaryCompose.copy(alpha = KurobaContentAlpha.disabled),
      errorLabelColor = errorColorCompose,
      focusedLeadingIconColor = iconColor,
      unfocusedLeadingIconColor = iconColor,
      disabledLeadingIconColor = iconColor.copy(alpha = KurobaContentAlpha.disabled),
      errorLeadingIconColor = errorColorCompose,
      focusedTrailingIconColor = iconColor,
      unfocusedTrailingIconColor = iconColor,
      disabledTrailingIconColor = iconColor.copy(alpha = KurobaContentAlpha.disabled),
      errorTrailingIconColor = errorColorCompose,
      focusedPlaceholderColor = textColorHintCompose,
      unfocusedPlaceholderColor = textColorHintCompose,
      disabledPlaceholderColor = textColorHintCompose.copy(alpha = KurobaContentAlpha.disabled),
      errorPlaceholderColor = textColorHintCompose
    )
  }

  @Composable
  fun checkBoxColors(): CheckboxColors = m3CheckBoxColors()

  @Composable
  fun buttonColors(): ButtonColors = m3ButtonColors()

  @Composable
  fun barButtonColors(): ButtonColors = m3TextButtonColors()

  @Composable
  fun sliderColors(): SliderColors = m3SliderColors()

  @Composable
  fun switchColors(): SwitchColors = m3SwitchColors()

  @Composable
  fun m3ButtonColors(): ButtonColors {
    val onAccent = ThemeEngine.resolveTextColor(accentColorCompose)
    return ButtonDefaults.buttonColors(
      containerColor = accentColorCompose,
      contentColor = onAccent,
      disabledContainerColor = accentColorCompose.copy(alpha = KurobaContentAlpha.disabled),
      disabledContentColor = onAccent.copy(alpha = KurobaContentAlpha.disabled)
    )
  }

  @Composable
  fun m3TonalButtonColors(): ButtonColors {
    return ButtonDefaults.filledTonalButtonColors(
      containerColor = secondaryContainerCompose,
      contentColor = onSecondaryContainerCompose,
      disabledContainerColor = secondaryContainerCompose.copy(alpha = KurobaContentAlpha.disabled),
      disabledContentColor = onSecondaryContainerCompose.copy(alpha = KurobaContentAlpha.disabled)
    )
  }

  @Composable
  fun m3TextButtonColors(): ButtonColors {
    return ButtonDefaults.textButtonColors(
      containerColor = Color.Transparent,
      contentColor = accentColorCompose,
      disabledContainerColor = Color.Transparent,
      disabledContentColor = accentColorCompose.copy(alpha = KurobaContentAlpha.disabled)
    )
  }

  @Composable
  fun m3CheckBoxColors(): CheckboxColors {
    return CheckboxDefaults.colors(
      checkedColor = accentColorCompose,
      uncheckedColor = textColorSecondaryCompose,
      checkmarkColor = ThemeEngine.resolveTextColor(accentColorCompose),
      disabledCheckedColor = accentColorCompose.copy(alpha = KurobaContentAlpha.disabled),
      disabledUncheckedColor = textColorSecondaryCompose.copy(alpha = KurobaContentAlpha.disabled),
      disabledIndeterminateColor = accentColorCompose.copy(alpha = KurobaContentAlpha.disabled)
    )
  }

  @Composable
  fun m3SwitchColors(): SwitchColors {
    return SwitchDefaults.colors(
      checkedThumbColor = ThemeEngine.resolveTextColor(accentColorCompose),
      checkedTrackColor = accentColorCompose,
      uncheckedThumbColor = textColorHintCompose,
      uncheckedTrackColor = surfaceContainerHighestCompose,
      uncheckedBorderColor = textColorHintCompose,
      disabledCheckedThumbColor = ThemeEngine.resolveTextColor(accentColorCompose).copy(alpha = KurobaContentAlpha.disabled),
      disabledCheckedTrackColor = accentColorCompose.copy(alpha = KurobaContentAlpha.disabled),
      disabledUncheckedThumbColor = textColorHintCompose.copy(alpha = KurobaContentAlpha.disabled),
      disabledUncheckedTrackColor = surfaceContainerHighestCompose.copy(alpha = KurobaContentAlpha.disabled)
    )
  }

  @Composable
  fun m3SliderColors(): SliderColors {
    val activeTickColor = ThemeEngine.resolveTextColor(accentColorCompose).copy(alpha = 0.54f)
    return SliderDefaults.colors(
      thumbColor = accentColorCompose,
      activeTrackColor = accentColorCompose,
      inactiveTrackColor = secondaryContainerCompose,
      activeTickColor = activeTickColor,
      inactiveTickColor = accentColorCompose.copy(alpha = 0.54f),
      disabledThumbColor = accentColorCompose.copy(alpha = KurobaContentAlpha.disabled),
      disabledActiveTrackColor = accentColorCompose.copy(alpha = KurobaContentAlpha.disabled),
      disabledInactiveTrackColor = secondaryContainerCompose.copy(alpha = KurobaContentAlpha.disabled)
    )
  }

  fun calculateTextColor(
    text: String
  ): Color {
    // Stolen from the 4chan extension
    val hash: Int = text.hashCode()

    val r = hash shr 24 and 0xff
    val g = hash shr 16 and 0xff
    val b = hash shr 8 and 0xff
    val textColor = (0xff shl 24) + (r shl 16) + (g shl 8) + b

    val textColorHSL = ThemeEngine.colorToHsl(textColor)

    // Make the posterId text color darker if it's too light and the current theme's back color is
    // also light and vice versa
    if (isBackColorDark && textColorHSL.lightness < 0.5) {
      textColorHSL.lightness = .7f
    } else if (isBackColorLight && textColorHSL.lightness > 0.5) {
      textColorHSL.lightness = .3f
    }

    return Color(ThemeEngine.hslToColor(textColorHSL))
  }

  fun overrideForSearchInputOnToolbar(newAccentColor: Color, newTextColorPrimary: Color): ChanTheme {
    return copyTheme(
      accentColor = newAccentColor.toArgb(),
      textColorPrimary = newTextColorPrimary.toArgb()
    )
  }

  data class DefaultColors(
    val disabledControlAlpha: Int,
    val controlNormalColor: Int,
    val controlNormalColorCompose: Color,
  ) {

    val disabledControlAlphaFloat: Float
      get() = disabledControlAlpha.toFloat() / MAX_ALPHA_FLOAT

  }

  companion object {
    private val ROBOTO_MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val ROBOTO_CONDENSED = Typeface.create("sans-serif-condensed", Typeface.NORMAL)

    private const val CONTROL_LIGHT_COLOR = 0xFFAAAAAAL.toInt()
    private const val CONTROL_DARK_COLOR = 0xFFCCCCCCL.toInt()

    private const val MAX_ALPHA_FLOAT = 255f

    @Deprecated("Automatic backColorSecondary calculation is deprecated! Use an actual color instead.")
    fun backColorSecondaryDeprecated(backColor: Int): Int {
      return manipulateColor(backColor, .7f)
    }

    val DefaultScrollbarTrackColor = android.graphics.Color.parseColor("#ffbababa")
    val DefaultScrollbarThumbColorNormal = android.graphics.Color.parseColor("#ff262626")
  }
}