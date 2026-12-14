package com.github.k1rakishou.chan.ui.theme.widget

import android.content.Context
import android.content.res.ColorStateList
import android.util.AttributeSet
import com.github.k1rakishou.chan.utils.AppModuleAndroidUtils
import com.github.k1rakishou.core_themes.IColorizableWidget
import com.github.k1rakishou.core_themes.ThemeEngine
import com.google.android.material.materialswitch.MaterialSwitch
import javax.inject.Inject

class ColorizableSwitchMaterial @JvmOverloads constructor(
  context: Context,
  attrs: AttributeSet? = null,
  defStyleAttr: Int = com.google.android.material.R.attr.materialSwitchStyle
) : MaterialSwitch(context, attrs, defStyleAttr),
  IColorizableWidget {

  @Inject
  lateinit var themeEngine: ThemeEngine

  init {
    if (!isInEditMode) {
      AppModuleAndroidUtils.extractActivityComponent(context)
        .inject(this)
    }
  }

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()

    applyColors()
  }

  override fun applyColors() {
    if (isInEditMode) {
      return
    }

    val theme = themeEngine.chanTheme
    val onAccent = if (ThemeEngine.isDarkColor(theme.accentColor)) {
      android.graphics.Color.WHITE
    } else {
      android.graphics.Color.BLACK
    }

    thumbTintList = ColorStateList(
      arrayOf(
        intArrayOf(android.R.attr.state_enabled, android.R.attr.state_checked),
        intArrayOf(android.R.attr.state_enabled, -android.R.attr.state_checked),
        intArrayOf(-android.R.attr.state_enabled, android.R.attr.state_checked),
        intArrayOf(-android.R.attr.state_enabled, -android.R.attr.state_checked),
      ),
      intArrayOf(
        onAccent,
        theme.textColorHint,
        theme.getControlDisabledColor(onAccent),
        theme.getControlDisabledColor(theme.textColorHint),
      )
    )

    trackTintList = ColorStateList(
      arrayOf(
        intArrayOf(android.R.attr.state_enabled, android.R.attr.state_checked),
        intArrayOf(android.R.attr.state_enabled, -android.R.attr.state_checked),
        intArrayOf(-android.R.attr.state_enabled, android.R.attr.state_checked),
        intArrayOf(-android.R.attr.state_enabled, -android.R.attr.state_checked),
      ),
      intArrayOf(
        theme.accentColor,
        theme.surfaceContainerHighestColor,
        theme.getControlDisabledColor(theme.accentColor),
        theme.getControlDisabledColor(theme.surfaceContainerHighestColor),
      )
    )

    trackDecorationTintList = ColorStateList(
      arrayOf(
        intArrayOf(android.R.attr.state_checked),
        intArrayOf(-android.R.attr.state_checked),
      ),
      intArrayOf(
        theme.accentColor,
        theme.textColorHint,
      )
    )
  }

}
