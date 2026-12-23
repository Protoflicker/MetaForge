package com.example.metaforge.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.core.util.asPercent
import com.example.metaforge.core.util.digitsFor
import com.example.metaforge.core.util.roundSteps
import com.example.metaforge.core.util.shortDate
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped
import kotlin.math.roundToInt

/**
 * One rate as a line, a point a day. A tap or a sideways drag picks a day, the same day again lets go of it.
 *
 * @param days ISO dates, oldest first, at least two
 * @param rates one fraction for each of [days]
 * @param what what the line shows, for those who can't see it
 */
@Composable
fun RateCurve(days: List<String>, rates: List<Float>, what: String, chosen: Int?, onChoose: (Int?) -> Unit, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val small = MFType.text(13.sp.capped()).copy(color = MFColors.Dim)
    val strong = MFType.strong(16.sp.capped()).copy(color = MFColors.Text)
    val steps = remember(rates) { roundSteps(rates.min(), rates.max()) }
    val marks = remember(steps, small) { steps.map { measurer.measure(it.asPercent(digitsFor(steps)), small) } }
    val from = remember(days, small) { measurer.measure(shortDate(days.first()), small) }
    val to = remember(days, small) { measurer.measure(shortDate(days.last()), small) }
    val now = remember(rates, strong) { measurer.measure(rates.last().asPercent(), strong) }
    val line = MFColors.Text
    val hair = MFColors.Plate
    val ground = MFColors.Ink
    val pick = MFColors.Dim

    // The plot begins right of the numbers and ends where the last dot still has room.
    val edge = with(LocalDensity.current) { 7.dp.toPx() }
    val start = marks.maxOf { it.size.width } + with(LocalDensity.current) { 10.dp.toPx() }
    val choose by rememberUpdatedState(onChoose)
    val current by rememberUpdatedState(chosen)
    fun dayAt(x: Float, width: Int) = ((x - start) / (width - start - edge) * (days.size - 1)).roundToInt().coerceIn(0, days.size - 1)

    Canvas(
        modifier
            .semantics { contentDescription = describe(days, rates, what) }
            .pointerInput(days, start) { detectTapGestures { at -> dayAt(at.x, size.width).let { choose(if (it == current) null else it) } } }
            .pointerInput(days, start) {
                detectHorizontalDragGestures(onDragStart = { choose(dayAt(it.x, size.width)) }) { change, _ ->
                    change.consume()
                    choose(dayAt(change.position.x, size.width))
                }
            }
    ) {
        val top = marks.last().size.height / 2f + 2.dp.toPx()
        val bottom = size.height - from.size.height - 10.dp.toPx()
        fun x(day: Int) = start + (size.width - start - edge) * day / (days.size - 1)
        fun y(rate: Float) = bottom - (rate - steps.first()) / (steps.last() - steps.first()) * (bottom - top)
        fun dot(day: Int) = Offset(x(day), y(rates[day])).let { at ->
            drawCircle(ground, 6.5.dp.toPx(), at)
            drawCircle(line, 4.5.dp.toPx(), at)
        }

        steps.forEachIndexed { i, step ->
            drawLine(hair, Offset(start, y(step)), Offset(size.width, y(step)), 1.dp.toPx())
            drawText(marks[i], topLeft = Offset(start - 10.dp.toPx() - marks[i].size.width, y(step) - marks[i].size.height / 2f))
        }
        val curve = Path().apply { rates.forEachIndexed { day, rate -> if (day == 0) moveTo(x(0), y(rate)) else lineTo(x(day), y(rate)) } }
        val wash = Path().apply { addPath(curve); lineTo(x(days.size - 1), bottom); lineTo(x(0), bottom); close() }
        drawPath(wash, line.copy(alpha = 0.09f))
        if (chosen != null) drawLine(pick, Offset(x(chosen), top), Offset(x(chosen), bottom), 1.dp.toPx())
        drawPath(curve, line, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

        // The latest value stands on the side of its dot the line doesn't come from.
        dot(days.size - 1)
        val left = size.width - now.size.width
        val before = rates.indices.filter { x(it) >= left - 6.dp.toPx() }.dropLast(1).ifEmpty { listOf(rates.size - 1) }
        val comesFromAbove = before.map { rates[it] }.average() > rates.last()
        val above = y(rates.maxOf(before)) - now.size.height - 7.dp.toPx()
        val below = y(rates.minOf(before)) + 7.dp.toPx()
        val fitsBelow = below + now.size.height <= bottom
        drawText(now, topLeft = Offset(left, if ((comesFromAbove && fitsBelow) || above < 0f) below else above))
        if (chosen != null) dot(chosen)

        drawText(from, topLeft = Offset(start, size.height - from.size.height))
        drawText(to, topLeft = Offset(size.width - to.size.width, size.height - to.size.height))
    }
}

private fun List<Float>.maxOf(days: List<Int>) = maxOf(last(), days.maxOf { this[it] })
private fun List<Float>.minOf(days: List<Int>) = minOf(last(), days.minOf { this[it] })

private fun describe(days: List<String>, rates: List<Float>, what: String): String {
    fun at(day: Int) = "${rates[day].asPercent()} on ${shortDate(days[day])}"
    return "$what. ${at(0)}, ${at(rates.size - 1)}. Lowest ${at(rates.indexOf(rates.min()))}, highest ${at(rates.indexOf(rates.max()))}."
}
