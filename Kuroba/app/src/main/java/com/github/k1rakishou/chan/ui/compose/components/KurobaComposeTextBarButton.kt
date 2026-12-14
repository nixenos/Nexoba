package com.github.k1rakishou.chan.ui.compose.components

import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.github.k1rakishou.chan.ui.compose.KurobaTextUnit
import com.github.k1rakishou.chan.ui.compose.ktu
import com.github.k1rakishou.chan.ui.compose.providers.LocalChanTheme
import com.github.k1rakishou.core_themes.KurobaContentAlpha

@Composable
fun KurobaComposeTextBarButton(
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  customTextColor: Color? = null,
  fontSize: KurobaTextUnit = 14.ktu,
  onClick: () -> Unit,
  text: String,
) {
  val chanTheme = LocalChanTheme.current
  val density = LocalDensity.current

  KurobaComposeButton(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier,
    buttonContent = {
      val textColor = customTextColor
        ?: chanTheme.accentColorCompose

      val modifiedTextColor = if (enabled) {
        textColor
      } else {
        textColor.copy(alpha = KurobaContentAlpha.disabled)
      }

      val formattedText = remember(key1 = text, key2 = fontSize) {
        val lineHeight = with(density) { (fontSize.value.toPx() + 3.sp.toPx()).toSp() }

        return@remember buildAnnotatedString {
          withStyle(ParagraphStyle(lineHeight = lineHeight)) {
            append(text)
          }
        }
      }

      KurobaComposeText(
        modifier = Modifier
          .wrapContentSize()
          .align(Alignment.CenterVertically),
        text = formattedText,
        color = modifiedTextColor,
        fontSize = fontSize,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
        overflow = TextOverflow.MiddleEllipsis
      )
    },
    elevation = null,
    buttonColors = chanTheme.barButtonColors()
  )
}

@Composable
fun KurobaComposeTextBarButton(
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  customTextColor: Color? = null,
  fontSize: KurobaTextUnit = 14.ktu,
  onClick: () -> Unit,
  text: AnnotatedString,
) {
  val chanTheme = LocalChanTheme.current

  KurobaComposeButton(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier,
    buttonContent = {
      val textColor = customTextColor
        ?: chanTheme.accentColorCompose

      val modifiedTextColor = if (enabled) {
        textColor
      } else {
        textColor.copy(alpha = KurobaContentAlpha.disabled)
      }

      KurobaComposeText(
        modifier = Modifier
          .wrapContentSize()
          .align(Alignment.CenterVertically),
        text = text,
        color = modifiedTextColor,
        fontSize = fontSize,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center
      )
    },
    elevation = null,
    buttonColors = chanTheme.barButtonColors()
  )
}
