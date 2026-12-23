package com.example.metaforge.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.example.metaforge.domain.model.HeroTier
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped

/**
 * The tier scale as a blade: steel that was heated at one end, so the hardest part is straw
 * yellow and the softest is still grey. The tiers are zones of it.
 */
object BladeScale {
    /**
     * Width of the zones. SS really is 5 % of all heroes and could not hold its own letters, so
     * the zones are drawn a little more even than they are.
     */
    val widths = mapOf(
        HeroTier.SS to 0.10f, HeroTier.S to 0.125f, HeroTier.A to 0.19f, HeroTier.B to 0.225f, HeroTier.C to 0.215f, HeroTier.D to 0.145f
    )
    /** Where the tiers really end among all heroes, best first. */
    private val shares = mapOf(
        HeroTier.SS to 0.05f, HeroTier.S to 0.10f, HeroTier.A to 0.20f, HeroTier.B to 0.25f, HeroTier.C to 0.25f, HeroTier.D to 0.15f
    )

    /** Left edge of a zone, 0..1. */
    fun start(tier: HeroTier): Float = HeroTier.entries.takeWhile { it != tier }.sumOf { widths.getValue(it).toDouble() }.toFloat()

    /** Where the hero in this [place] (0-based) of [total] sits on the blade, 0..1. */
    fun position(place: Int, total: Int): Float {
        if (total <= 0) return 0f
        val share = (place + 0.5f) / total
        var from = 0f
        for (tier in HeroTier.entries) {
            val part = shares.getValue(tier)
            if (share <= from + part || tier == HeroTier.D) return start(tier) + widths.getValue(tier) * ((share - from) / part).coerceIn(0f, 1f)
            from += part
        }
        return 1f
    }

    /** The temper colours, each at the middle of its zone. */
    fun stops(): Array<Pair<Float, Color>> =
        HeroTier.entries.map { (start(it) + widths.getValue(it) / 2) to MFColors.tier(it) }.toTypedArray()
}

/**
 * @param letters size of the tier letters, null for a blade without them
 * @param marker a place on the blade, 0..1
 * @param onTier makes every zone a button
 */
@Composable
fun Blade(
    height: Dp,
    modifier: Modifier = Modifier,
    letters: TextUnit? = null,
    marker: Float? = null,
    onTier: ((HeroTier) -> Unit)? = null
) {
    BoxWithConstraints(modifier.fillMaxWidth().padding(vertical = if (marker != null) 6.dp else 0.dp).height(height)) {
        val width = maxWidth
        val stops = BladeScale.stops()
        val gap = MFColors.Ink
        Box(Modifier.fillMaxSize().clip(TipShape()).drawBehind { steel(stops, gap) })
        // Below the letters, or it would hide the one it falls on.
        if (marker != null) Box(
            Modifier.offset(x = width * marker - 2.dp, y = (-6).dp).width(4.dp).height(height + 12.dp).background(MFColors.Text)
        )
        if (letters != null || onTier != null) Row(Modifier.fillMaxSize().clip(TipShape())) {
            HeroTier.entries.forEach { tier ->
                val zone = Modifier.weight(BladeScale.widths.getValue(tier)).fillMaxHeight()
                Box(
                    if (onTier == null) zone else zone
                        .pressScale(pressedScale = 1f, role = Role.Button, label = "Show tier ${tier.label}") { onTier(tier) }
                        .semantics(mergeDescendants = true) { contentDescription = "Tier ${tier.label}" },
                    contentAlignment = Alignment.Center
                ) {
                    if (letters != null) Text(
                        tier.label, color = MFColors.OnTier, maxLines = 1, softWrap = false,
                        style = MFType.head((if (tier == HeroTier.SS) letters * 0.84f else letters).capped()),
                        // The cut end takes some of the last zone away.
                        modifier = if (tier == HeroTier.D) Modifier.offset(x = -TipShape.tip(height) * 0.3f) else Modifier
                    )
                }
            }
        }
    }
}

/** The temper colour at a place on the blade, 0..1. */
private fun colorAt(place: Float, stops: Array<Pair<Float, Color>>): Color {
    if (place <= stops.first().first) return stops.first().second
    for (i in 1 until stops.size) {
        val (to, color) = stops[i]
        if (place <= to) { val (from, before) = stops[i - 1]; return lerp(before, color, (place - from) / (to - from)) }
    }
    return stops.last().second
}

/**
 * A piece of the same blade standing upright at the left of a list: the part between [from] and
 * [to], as high as whatever draws it.
 *
 * @param isFirst starts a tier, so a gap sets it off from the one above
 * @param isLast ends the blade, so its point is cut
 */
fun DrawScope.steelAlong(width: Float, from: Float, to: Float, isFirst: Boolean, isLast: Boolean) {
    val stops = BladeScale.stops()
    val rise = if (isLast) TipShape.tip(width) else 0f
    val blade = Path().apply { moveTo(0f, 0f); lineTo(width, 0f); lineTo(width, size.height - rise); lineTo(0f, size.height); close() }
    clipPath(blade) {
        val area = Size(width, size.height)
        drawRect(Brush.verticalGradient(0f to colorAt(from, stops), 1f to colorAt(to, stops)), size = area)
        var x = 0f
        while (x < width) {
            drawLine(Color.White.copy(alpha = 0.07f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
            x += 3.dp.toPx()
        }
        drawRect(Brush.horizontalGradient(*Bevel, startX = 0f, endX = width), size = area)
    }
    if (isFirst) drawRect(MFColors.Ink, Offset(0f, -1.dp.toPx()), Size(width, 2.dp.toPx()))
}

/** Light on the back of the blade, shade on its flat, and the ground edge. */
private val Bevel = arrayOf(
    0f to Color.White.copy(alpha = 0.38f), 0.14f to Color.White.copy(alpha = 0.12f), 0.58f to Color.Black.copy(alpha = 0.10f),
    0.78f to Color.Black.copy(alpha = 0.02f), 0.79f to Color.White.copy(alpha = 0.42f), 1f to Color.White.copy(alpha = 0.18f)
)

/** Heat tint, brushed grain and a ground edge along the bottom. */
private fun DrawScope.steel(stops: Array<Pair<Float, Color>>, gap: Color) {
    drawRect(Brush.horizontalGradient(*stops))
    val step = 3.dp.toPx()
    val fall = size.width * 0.021f
    var y = -fall
    while (y < size.height) {
        drawLine(Color.White.copy(alpha = 0.07f), Offset(0f, y), Offset(size.width, y + fall), strokeWidth = 1.dp.toPx())
        y += step
    }
    drawRect(Brush.verticalGradient(*Bevel))
    HeroTier.entries.drop(1).forEach { tier ->
        val x = BladeScale.start(tier) * size.width
        drawRect(gap, Offset(x - 1.dp.toPx(), 0f), Size(2.dp.toPx(), size.height))
    }
}
