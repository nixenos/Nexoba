package com.github.k1rakishou.chan.ui.compose.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.github.k1rakishou.chan.ui.compose.providers.LocalChanTheme

@Composable
fun KurobaComposeButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  interactionSource: MutableInteractionSource? = null,
  elevation: ButtonElevation? = ButtonDefaults.buttonElevation(),
  shape: Shape = RoundedCornerShape(20.dp),
  border: BorderStroke? = null,
  buttonColors: ButtonColors? = null,
  contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
  buttonContent: @Composable RowScope.() -> Unit
) {
  val chanTheme = LocalChanTheme.current

  @Suppress("NAME_SHADOWING")
  val interactionSource = interactionSource ?: remember { MutableInteractionSource() }
  val colors = buttonColors ?: chanTheme.buttonColors()
  val containerColor = if (enabled) colors.containerColor else colors.disabledContainerColor
  val contentColor = if (enabled) colors.contentColor else colors.disabledContentColor

  Surface(
    onClick = onClick,
    modifier = modifier.semantics { role = Role.Button },
    enabled = enabled,
    shape = shape,
    color = containerColor,
    contentColor = contentColor,
    border = border,
    shadowElevation = if (elevation != null && enabled) 1.dp else 0.dp,
    interactionSource = interactionSource
  ) {
    CompositionLocalProvider(LocalContentColor provides contentColor) {
      ProvideTextStyle(
        value = MaterialTheme.typography.labelLarge
      ) {
        Row(
          Modifier
            .defaultMinSize(
              minWidth = KurobaComposeDefaults.Button.MinWidth,
              minHeight = KurobaComposeDefaults.Button.MinHeight
            )
            .padding(contentPadding),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
          content = buttonContent
        )
      }
    }
  }
}
