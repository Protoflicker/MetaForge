package com.example.metaforge.presentation.components

import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke as Line
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.core.util.BackHandler
import com.example.metaforge.core.util.OnStroke
import com.example.metaforge.core.util.Stroke
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped
import kotlin.math.roundToInt

/** The things a tour points at. */
enum class Spot { NEW_DRAFT, LANES, HEROES, MATCH, OWN_PICK, NEXT_PLACE, FIRST_HERO, CONFIRM, ENEMY, SETUP }

class TourStop(val spot: Spot, val title: String, val text: String)

/** One part for each screen that has something to explain. It comes when the screen opens for the first time. */
enum class TourPart(val stops: List<TourStop>) {
    HOME(listOf(
        TourStop(Spot.NEW_DRAFT, "Start here", "Press this when the draft in your game begins. MetaForge tells you whom to ban and pick."),
        TourStop(Spot.LANES, "Strong right now", "The best hero of every lane. Tap one to see its best and its worst match-ups."),
        TourStop(Spot.HEROES, "Every hero", "The whole list, sorted by strength.")
    )),
    SETUP(listOf(
        TourStop(Spot.MATCH, "Same as in your game", "Set your rank, how many of you play together and which team picks first."),
        TourStop(Spot.OWN_PICK, "Which one is you", "Count from the top of your team in the game. Suggestions are made for this place.")
    )),
    DRAFT(listOf(
        TourStop(Spot.NEXT_PLACE, "Follow your game", "The bright place is the one to fill next, first the bans and then the picks."),
        TourStop(Spot.FIRST_HERO, "Tap a hero", "The stars are the best ones for this place. You can also search by name."),
        TourStop(Spot.CONFIRM, "Lock it in", "This puts the hero in its place. If you missed a ban or a pick, go on with the button beside it."),
        TourStop(Spot.ENEMY, "Enter the enemy too", "Every hero they take changes what is suggested to you."),
        TourStop(Spot.SETUP, "Something wrong?", "Rank, side, your pick and your lane can be changed here at any time.")
    ))
}

/** Where the things lie at the moment. */
class TourSpots { internal val places = mutableStateMapOf<Spot, Rect>() }

val LocalTourSpots = staticCompositionLocalOf<TourSpots?> { null }

/** Lets a tour point at this. */
fun Modifier.tourSpot(spot: Spot): Modifier = composed {
    val spots = LocalTourSpots.current ?: return@composed this
    DisposableEffect(spots, spot) { onDispose { spots.places.remove(spot) } }
    onGloballyPositioned { spots.places[spot] = it.boundsInRoot() }
}

/**
 * Everything goes dark but the thing in question, with a few words beside it. A tap goes on.
 *
 * @param onSeen the last stop was read
 * @param onSkip nobody wants to see any of it, on no screen
 */
@Composable
fun Tour(part: TourPart, spots: TourSpots, onSeen: () -> Unit, onSkip: () -> Unit) {
    // Some of the things are not on every screen size. What is there at the beginning counts.
    val stops = remember(part) { part.stops.filter { spots.places[it.spot].let { place -> place != null && place.width > 0 && place.height > 0 } } }
    var at by rememberSaveable(part) { mutableIntStateOf(0) }
    val stop = stops.getOrNull(at)
    if (stop == null) { LaunchedEffect(part) { onSeen() }; return }
    fun next() { if (at < stops.lastIndex) at++ else onSeen() }

    BackHandler { onSkip() }
    OnStroke { stroke ->
        when (stroke) {
            Stroke.Enter -> next()
            is Stroke.Move -> if (stroke.x > 0) next() else if (at > 0) at--
            else -> Unit
        }
        true
    }
    var own by remember { mutableStateOf(Rect.Zero) }
    val place = spots.places[stop.spot] ?: return
    val target = Rect(place.topLeft - own.topLeft, place.size)
    val hole by animateRectAsState(target, tween(220))
    val veil = MFColors.Shade
    val edge = MFColors.Gold
    Layout(
        content = { Words(stop, at, stops.size, ::next, onSkip) },
        modifier = Modifier.fillMaxSize().onGloballyPositioned { own = it.boundsInRoot() }
            .pointerInput(at) { detectTapGestures { next() } }
            .drawBehind {
                val room = 5.dp.toPx()
                val left = (hole.left - room).coerceAtLeast(0f); val top = (hole.top - room).coerceAtLeast(0f)
                val right = (hole.right + room).coerceAtMost(size.width); val bottom = (hole.bottom + room).coerceAtMost(size.height)
                clipRect(left, top, right, bottom, ClipOp.Difference) { drawRect(veil) }
                drawRect(edge, Offset(left, top), Size(right - left, bottom - top), style = Line(2.5.dp.toPx()))
            }
    ) { measurables, constraints ->
        val margin = 16.dp.roundToPx()
        val gap = 14.dp.roundToPx()
        val wide = minOf(360.dp.roundToPx(), constraints.maxWidth - 2 * margin)
        val words = measurables.single().measure(Constraints(maxWidth = wide, maxHeight = constraints.maxHeight))
        val (w, h) = constraints.maxWidth to constraints.maxHeight
        fun within(x: Float, size: Int, room: Int) = x.roundToInt().coerceIn(margin, (room - size - margin).coerceAtLeast(margin))
        val middleX = within(target.center.x - words.width / 2, words.width, w)
        val middleY = within(target.center.y - words.height / 2, words.height, h)
        // Below if there is room, else above, else beside it. Over the lower end of it as a last resort.
        val (x, y) = when {
            target.bottom + gap + words.height + margin <= h -> middleX to (target.bottom + gap).roundToInt()
            target.top - gap - words.height - margin >= 0 -> middleX to (target.top - gap).roundToInt() - words.height
            target.left - gap - words.width - margin >= 0 -> (target.left - gap).roundToInt() - words.width to middleY
            target.right + gap + words.width + margin <= w -> (target.right + gap).roundToInt() to middleY
            else -> middleX to h - words.height - margin
        }
        layout(w, h) { words.place(x, y) }
    }
}

@Composable
private fun Words(stop: TourStop, at: Int, count: Int, onNext: () -> Unit, onSkip: () -> Unit) {
    Column(Modifier.background(MFColors.Plate).border(1.5.dp, MFColors.Edge).padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
        Column(Modifier.padding(end = 8.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
            Text(stop.title, style = MFType.head(23.sp.capped()), color = MFColors.Text, modifier = Modifier.semantics { heading() })
            Text(stop.text, style = MFType.text(15.5.sp.capped(1.4f)), color = MFColors.Text, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${at + 1} of $count", style = MFType.text(14.sp.capped()), color = MFColors.Dim, modifier = Modifier.weight(1f))
            if (at < count - 1) Choice("Skip the tour", MFColors.Plate, MFColors.Dim, onSkip)
            Choice(if (at < count - 1) "Next" else "Got it", MFColors.Gold, MFColors.OnTier, onNext)
        }
    }
}

@Composable
private fun Choice(word: String, ground: Color, ink: Color, onClick: () -> Unit) {
    Box(Modifier.height(48.dp).pressScale(onClick = onClick).background(ground).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
        Text(word, style = MFType.strong(15.sp.capped()), color = ink, maxLines = 1, softWrap = false)
    }
}
