package com.example.metaforge.presentation.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.example.metaforge.ui.theme.MFColors

/** One line that gets smaller, down to two thirds, before it is cut off. */
@Composable
fun FittingText(text: String, style: TextStyle, room: Dp, modifier: Modifier = Modifier, color: Color = MFColors.Text) {
    val measurer = rememberTextMeasurer()
    val pixels = with(LocalDensity.current) { room.toPx() }
    val size = remember(text, style, pixels) {
        val wide = measurer.measure(text, style, softWrap = false, maxLines = 1).size.width
        if (wide <= pixels) style.fontSize else style.fontSize * (pixels / wide * 0.98f).coerceAtLeast(0.66f)
    }
    Text(text, style = style.copy(fontSize = size), color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
}
