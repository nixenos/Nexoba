package com.github.k1rakishou.chan.ui.compose.providers

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import com.github.k1rakishou.chan.utils.appDependencies
import com.github.k1rakishou.core_themes.ChanTheme
import com.github.k1rakishou.core_themes.ThemeEngine

val LocalChanTheme = staticCompositionLocalOf<ChanTheme> { error("Theme not provided") }

val NexobaShapes = Shapes(
  extraSmall = RoundedCornerShape(4.dp),
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(12.dp),
  large = RoundedCornerShape(16.dp),
  extraLarge = RoundedCornerShape(28.dp)
)

val NexobaTypography = Typography()

@Composable
fun ProvideChanTheme(
  content: @Composable () -> Unit
) {
  val themeEngine = appDependencies().themeEngine

  var chanTheme by remember { mutableStateOf(themeEngine.chanTheme) }

  DisposableEffect(themeEngine.chanTheme) {
    val themeUpdateObserver = object : ThemeEngine.ThemeChangesListener {
      override fun onThemeChanged() {
        chanTheme = themeEngine.chanTheme.copyTheme()
      }
    }

    themeEngine.addListener(themeUpdateObserver)
    onDispose { themeEngine.removeListener(themeUpdateObserver) }
  }

  CompositionLocalProvider(LocalChanTheme provides chanTheme) {
    val colorScheme = remember(key1 = chanTheme) {
      chanTheme.toMaterial3ColorScheme()
    }

    val textSelectionColors = remember(key1 = chanTheme.accentColorCompose) {
      TextSelectionColors(
        handleColor = chanTheme.accentColorCompose,
        backgroundColor = chanTheme.accentColorCompose.copy(alpha = 0.4f)
      )
    }

    MaterialTheme(
      colorScheme = colorScheme,
      shapes = NexobaShapes,
      typography = NexobaTypography
    ) {
      CompositionLocalProvider(LocalTextSelectionColors provides textSelectionColors) {
        content()
      }
    }
  }
}

@Composable
fun OverrideChanTheme(chanTheme: ChanTheme, content: @Composable () -> Unit) {
  val colorScheme = remember(key1 = chanTheme) {
    chanTheme.toMaterial3ColorScheme()
  }

  CompositionLocalProvider(LocalChanTheme provides chanTheme) {
    MaterialTheme(
      colorScheme = colorScheme,
      shapes = NexobaShapes,
      typography = NexobaTypography
    ) {
      content()
    }
  }
}
