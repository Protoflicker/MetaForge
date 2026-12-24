package com.example.metaforge.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped

/** Title of a screen with the way back in front of it. The four parts of the app have none, they are in the navigation. */
@Composable
fun ScreenHead(title: String, onBack: (() -> Unit)?, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) Tool(Signs.Back, "Back", onBack)
        BoxWithConstraints(Modifier.weight(1f).padding(start = if (onBack != null) 2.dp else 12.dp)) {
            FittingText(title, MFType.head(30.sp.capped()), maxWidth, Modifier.semantics { heading() })
        }
        actions()
    }
}

/** A heading inside a screen, with room for a word on its right. */
@Composable
fun PartHead(title: String, modifier: Modifier = Modifier, note: String? = null, noteColor: Color = MFColors.Dim) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Text(title, style = MFType.head(23.sp.capped(1.25f)), color = MFColors.Text, modifier = Modifier.weight(1f).semantics { heading() })
        if (note != null) Text(note, style = MFType.text(14.sp.capped(1.25f)), color = noteColor, modifier = Modifier.padding(start = 12.dp))
    }
}

/** A sign one can touch; 48 dp, however small the drawing is. */
@Composable
fun Tool(sign: Sign, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color = MFColors.Text) {
    Box(modifier.size(48.dp).pressScale(enabled = enabled, onClick = onClick).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        SignIcon(sign, if (enabled) color else MFColors.Edge)
    }
}

/** A sign with its word below, for what has to be found in a hurry. */
@Composable
fun WordTool(sign: Sign, word: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color = MFColors.Text, label: String = word) {
    val ink = if (enabled) color else color.copy(alpha = 0.38f)
    Column(
        modifier.sizeIn(minWidth = 56.dp, minHeight = 48.dp).pressScale(enabled = enabled, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                if (enabled) onClick { onClick(); true } else disabled()
            },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
    ) {
        SignIcon(sign, ink, Modifier.size(22.dp))
        Text(word, style = MFType.strong(12.5.sp.capped()), color = ink, maxLines = 1, softWrap = false)
    }
}

/** A drawing on a 24 × 24 grid: strokes and filled parts, all with square ends like the logo. */
class Sign(val lines: List<List<Pair<Float, Float>>> = emptyList(), val solids: List<List<Pair<Float, Float>>> = emptyList(), val weight: Float = 2.5f)

@Composable
fun SignIcon(sign: Sign, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) { sign(sign, color) }
}

private fun DrawScope.sign(sign: Sign, color: Color) {
    val u = size.width / 24f
    fun path(points: List<Pair<Float, Float>>, close: Boolean) = Path().apply {
        points.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * u, y * u) else lineTo(x * u, y * u) }
        if (close) close()
    }
    sign.lines.forEach { drawPath(path(it, false), color, style = Stroke(sign.weight * u)) }
    sign.solids.forEach { drawPath(path(it, true), color) }
}

object Signs {
    val Home = Sign(listOf(listOf(2.5f to 11.5f, 12f to 3.5f, 21.5f to 11.5f), listOf(5.5f to 10f, 5.5f to 20f, 18.5f to 20f, 18.5f to 10f)))
    /** Two plates that lie against each other, like the teams on the board. */
    val Draft = Sign(solids = listOf(
        listOf(3.5f to 3f, 20.5f to 3f, 20.5f to 8.2f, 3.5f to 12.8f), listOf(3.5f to 15.8f, 20.5f to 11.2f, 20.5f to 21f, 3.5f to 21f)
    ))
    /** Four of the cut portraits. */
    val Heroes = Sign(solids = listOf(3f, 13f).flatMap { x -> listOf(3f, 13f).map { y ->
        listOf(x to y, x + 8f to y, x + 8f to y + 6f, x to y + 8f)
    } })
    val Back = Sign(listOf(listOf(21f to 12f, 4f to 12f), listOf(11f to 4f, 3f to 12f, 11f to 20f)))
    val Forward = Sign(listOf(listOf(8.5f to 4.5f, 16f to 12f, 8.5f to 19.5f)))
    val Settings = Sign(listOf(
        listOf(3f to 7f, 13f to 7f), listOf(19f to 7f, 21f to 7f), listOf(3f to 17f, 5f to 17f), listOf(11f to 17f, 21f to 17f),
        listOf(16f to 3.5f, 16f to 10.5f), listOf(8f to 13.5f, 8f to 20.5f)
    ))
    val Undo = Sign(listOf(listOf(4f to 9f, 15.5f to 9f, 20f to 13.5f, 20f to 14.5f, 15.5f to 19f, 7f to 19f), listOf(9f to 3.5f, 3.5f to 9f, 9f to 14.5f)))
    val Close = Sign(listOf(listOf(5f to 5f, 19f to 19f), listOf(19f to 5f, 5f to 19f)))
    val Search = Sign(listOf(listOf(10f to 3f, 17f to 10f, 10f to 17f, 3f to 10f, 10f to 3f, 11f to 4f), listOf(13.5f to 13.5f, 21f to 21f)))
    val Star = Sign(solids = listOf(listOf(
        12f to 2f, 14.8f to 8.9f, 22f to 9.4f, 16.5f to 14.1f, 18.2f to 21.2f, 12f to 17.3f, 5.8f to 21.2f, 7.5f to 14.1f, 2f to 9.4f, 9.2f to 8.9f
    )))
    val Down = Sign(listOf(listOf(5f to 8.5f, 12f to 15.5f, 19f to 8.5f)))
    val Up = Sign(listOf(listOf(5f to 15.5f, 12f to 8.5f, 19f to 15.5f)))
    val Ban = Sign(listOf(listOf(12f to 2.8f, 21.2f to 12f, 12f to 21.2f, 2.8f to 12f, 12f to 2.8f, 13f to 3.8f), listOf(7.4f to 16.6f, 16.6f to 7.4f)))
}
