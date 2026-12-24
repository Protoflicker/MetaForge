package com.example.metaforge.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped

/** The one thing a screen is for: a blue bar, its right end cut like a blade. */
@Composable
fun MainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** A line below: how far along something is, or what is still missing. */
    note: String? = null
) {
    val ink = if (enabled) MFColors.OnSide else MFColors.Dim
    Column(
        modifier
            .fillMaxWidth()
            .pressScale(enabled = enabled, pressedScale = 0.98f, onClick = onClick)
            .background(if (enabled) MFColors.Blue else MFColors.Plate, TipShape())
            .heightIn(min = 66.dp)
            .padding(start = 22.dp, end = 52.dp, top = 6.dp, bottom = 7.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(text, style = MFType.head((if (note == null) 28.sp else 25.sp).capped(1.2f)), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (note != null) Text(note, style = MFType.text(14.sp.capped(1.3f)), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Everything else one can do: a flat plate. */
@Composable
fun CommonButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    backgroundColor: Color = MFColors.Plate,
    textColor: Color = MFColors.Text
) {
    Box(
        modifier
            .pressScale(enabled = enabled, onClick = onClick)
            .background(backgroundColor)
            .heightIn(min = 48.dp)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MFType.strong(15.sp), color = if (enabled) textColor else MFColors.Dim, maxLines = 1)
    }
}
