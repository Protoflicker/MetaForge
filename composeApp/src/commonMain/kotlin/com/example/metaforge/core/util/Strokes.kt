package com.example.metaforge.core.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

/** What somebody does on the keys of a computer. */
sealed interface Stroke {
    data class Letter(val letter: Char) : Stroke
    /** One step with an arrow key. */
    data class Move(val x: Int, val y: Int) : Stroke
    data object Enter : Stroke
    data object Erase : Stroke
    data object Undo : Stroke
}

/** Hands strokes to the screen that is open. Only the Windows app sends any. */
object Strokes {
    internal class Taker(var take: (Stroke) -> Boolean)

    internal val takers = mutableListOf<Taker>()

    /** False when nobody could do anything with it. */
    fun send(stroke: Stroke): Boolean = takers.asReversed().toList().any { it.take(stroke) }
}

/** Listens to the keyboard as long as it is on screen. [take] says whether the stroke meant something. */
@Composable
fun OnStroke(take: (Stroke) -> Boolean) {
    val taker = remember { Strokes.Taker(take) }
    SideEffect { taker.take = take }
    DisposableEffect(Unit) {
        Strokes.takers += taker
        onDispose { Strokes.takers -= taker }
    }
}

/** True on a computer: letters come as [Stroke]s, and no keyboard has to slide in over the screen. */
expect val hasKeys: Boolean

/** The same for the screens, so that a test can look at both. */
val LocalHasKeys = staticCompositionLocalOf { hasKeys }
