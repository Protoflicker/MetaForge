package com.example.metaforge.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.metaforge.domain.model.HeroLane

/** The lanes in the order they lie on the map, top to bottom. */
val LanesOnMap = listOf(HeroLane.EXP_LANE, HeroLane.JUNGLE, HeroLane.MID_LANE, HeroLane.ROAM, HeroLane.GOLD_LANE)

/** Short names for narrow places. */
val HeroLane.shortName: String
    get() = when (this) {
        HeroLane.EXP_LANE -> "EXP"
        HeroLane.JUNGLE -> "Jungle"
        HeroLane.MID_LANE -> "Mid"
        HeroLane.ROAM -> "Roam"
        HeroLane.GOLD_LANE -> "Gold"
    }

/** A small map with one lane lit; two camps stand for the jungle, a mover for the roamer. */
@Composable
fun LaneGlyph(lane: HeroLane, color: Color, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    Canvas(modifier.size(size)) {
        val u = this.size.width / 24f
        fun line(on: Boolean, vararg points: Pair<Float, Float>) {
            val path = Path().apply { points.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * u, y * u) else lineTo(x * u, y * u) } }
            drawPath(path, color.copy(alpha = if (on) 1f else 0.34f), style = Stroke((if (on) 3.4f else 1.6f) * u))
        }
        val exp = lane == HeroLane.EXP_LANE
        val mid = lane == HeroLane.MID_LANE
        val gold = lane == HeroLane.GOLD_LANE
        if (!exp) line(false, 3f to 21f, 3f to 3f, 21f to 3f)
        if (!mid) line(false, 3f to 21f, 21f to 3f)
        if (!gold) line(false, 3f to 21f, 21f to 21f, 21f to 3f)
        when (lane) {
            HeroLane.EXP_LANE -> line(true, 3f to 21f, 3f to 3f, 21f to 3f)
            HeroLane.MID_LANE -> line(true, 3f to 21f, 21f to 3f)
            HeroLane.GOLD_LANE -> line(true, 3f to 21f, 21f to 21f, 21f to 3f)
            HeroLane.JUNGLE -> listOf(7.5f to 6.5f, 12.5f to 13f).forEach { (x, y) -> drawRect(color, Offset(x * u, y * u), Size(4.5f * u, 4.5f * u)) }
            HeroLane.ROAM -> drawPath(Path().apply { moveTo(12f * u, 6.6f * u); lineTo(17.4f * u, 12f * u); lineTo(12f * u, 17.4f * u); lineTo(6.6f * u, 12f * u); close() }, color)
        }
    }
}
