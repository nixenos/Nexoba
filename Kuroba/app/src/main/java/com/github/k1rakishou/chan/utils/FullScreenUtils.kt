package com.github.k1rakishou.chan.utils

import android.graphics.Color
import android.os.Build
import android.view.Window
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.github.k1rakishou.core_themes.ChanTheme

object FullScreenUtils {

  fun Window.setupEdgeToEdge() {
    WindowCompat.setDecorFitsSystemWindows(this, false)

    @Suppress("DEPRECATION")
    run {
      statusBarColor = Color.TRANSPARENT
      navigationBarColor = Color.TRANSPARENT
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      isNavigationBarContrastEnforced = false
      isStatusBarContrastEnforced = false
    }

    val controller = WindowCompat.getInsetsController(this, decorView)
    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
  }

  fun Window.setupStatusAndNavBarColors(theme: ChanTheme) {
    val controller = WindowCompat.getInsetsController(this, decorView)
    // Note: ChanTheme.lightStatusBar == true means light (white) icons on a dark bar, which is
    // the logical inverse of WindowInsetsControllerCompat.isAppearanceLightStatusBars.
    controller.isAppearanceLightStatusBars = !theme.lightStatusBar
    controller.isAppearanceLightNavigationBars = !theme.lightNavBar
  }
}
