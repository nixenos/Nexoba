package com.github.k1rakishou.chan.ui.compose.providers

import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Dp

@Composable
fun ProvideLocalMinimumInteractiveComponentEnforcement(content: @Composable () -> Unit) {
  CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
    content()
  }
}
