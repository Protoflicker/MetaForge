package com.example.metaforge.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType

/** One plate of a row of choices. What is chosen turns light, so that no colour gets a second meaning. */
@Composable
fun ChoicePlate(
    chosen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: Role = Role.RadioButton,
    content: @Composable (Color) -> Unit
) {
    val ground by animateColorAsState(if (chosen) MFColors.Text else MFColors.Plate)
    val ink by animateColorAsState(if (chosen) MFColors.Ink else if (enabled) MFColors.Text else MFColors.Dim)
    Box(
        modifier.background(ground).selectable(selected = chosen, enabled = enabled, role = role, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content(ink) }
}

/** A row of choices of which one holds. */
@Composable
fun Segments(
    options: List<String>,
    chosen: Int,
    onChoose: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
    enabled: (Int) -> Boolean = { true }
) {
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        options.forEachIndexed { i, option ->
            ChoicePlate(i == chosen, { onChoose(i) }, Modifier.weight(1f).heightIn(min = height), enabled(i)) { ink ->
                Text(option, style = MFType.strong(15.sp), color = ink, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp))
            }
        }
    }
}
