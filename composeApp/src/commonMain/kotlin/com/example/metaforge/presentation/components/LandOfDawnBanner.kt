package com.example.metaforge.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped

/**
 * The Land of Dawn as it looks from the blue base: EXP lane on top, mid lane straight across, gold
 * lane at the bottom, the river between the two halves. The strongest hero of each lane stands on it.
 */
@Composable
fun LandOfDawnBanner(
    best: Map<HeroLane, HeroMetaEntry>,
    onHero: (HeroMetaEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier.fillMaxWidth().height(304.dp)) {
        val wide = maxWidth
        Canvas(Modifier.fillMaxSize().clipToBounds()) { land(wide.toPx() / 1.dp.toPx()) }
        // Drawn for a width of 412; what lies on the lanes keeps its size.
        fun across(x: Float) = wide * (x / 412f)
        Spot(best[HeroLane.EXP_LANE], "EXP lane", across(66f), 8.dp, wide, onHero)
        Spot(best[HeroLane.JUNGLE], "Jungle", across(226f), 62.dp, wide, onHero)
        Spot(best[HeroLane.MID_LANE], "Mid lane", across(66f), 118.dp, wide, onHero)
        Spot(best[HeroLane.ROAM], "Roam", across(226f), 172.dp, wide, onHero)
        Spot(best[HeroLane.GOLD_LANE], "Gold lane", across(66f), 228.dp, wide, onHero)
    }
}

@Composable
private fun Spot(hero: HeroMetaEntry?, lane: String, x: Dp, y: Dp, wide: Dp, onHero: (HeroMetaEntry) -> Unit) {
    if (hero == null) return
    val portrait = 60.dp
    Row(
        Modifier.offset(x, y).pressScale(label = "Open ${hero.name}") { onHero(hero) },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        HeroCut(hero.portraitUrl, hero.name, Modifier.size(portrait, 66.dp), tier = hero.tier, focus = 0.06f)
        val room = wide - x - portrait - 9.dp - 6.dp
        Column(Modifier.width(room)) {
            FittingText(hero.name, MFType.head(21.sp.capped()), room)
            Text(lane, style = MFType.text(13.5.sp.capped()), color = MFColors.Dim, maxLines = 1)
        }
    }
}

/** @param w width in dp; the height is fixed at 304 */
private fun DrawScope.land(w: Float) = scale(1.dp.toPx(), pivot = Offset.Zero) {
    val h = 304f
    val lanes = Path().apply {
        moveTo(40f, h / 2); lineTo(112f, 43f); lineTo(w - 112f, 43f); lineTo(w - 40f, h / 2)
        moveTo(40f, h / 2); lineTo(w - 40f, h / 2)
        moveTo(40f, h / 2); lineTo(112f, h - 43f); lineTo(w - 112f, h - 43f); lineTo(w - 40f, h / 2)
    }
    val river = Path().apply {
        moveTo(w / 2 + 13, -20f); lineTo(w / 2 - 10, 72f); lineTo(w / 2 + 16, 118f); lineTo(w / 2 - 14, h - 108); lineTo(w / 2 + 14, h - 64); lineTo(w / 2 - 12, h + 20)
    }
    drawRect(MFColors.Plate, size = androidx.compose.ui.geometry.Size(w, h))
    drawPath(lanes, MFColors.Cut, style = Stroke(30f, join = StrokeJoin.Miter))
    drawPath(river, MFColors.River, style = Stroke(13f, join = StrokeJoin.Miter))
    fun base(x: Float) = Path().apply { moveTo(x, h / 2 - 30); lineTo(x + 30, h / 2); lineTo(x, h / 2 + 30); lineTo(x - 30, h / 2); close() }
    drawPath(base(34f), MFColors.Blue)
    drawPath(base(w - 34f), MFColors.Red)
}
