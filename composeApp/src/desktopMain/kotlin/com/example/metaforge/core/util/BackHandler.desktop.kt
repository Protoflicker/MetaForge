package com.example.metaforge.core.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember

/** Who wants to know about Esc. The last one that joined and is enabled gets it, like the back gesture on a phone. */
object Backs {
    internal class Taker(var isEnabled: Boolean, var onBack: () -> Unit)

    internal val takers = mutableListOf<Taker>()

    /** False when there is nowhere to go back to. */
    fun press(): Boolean = takers.lastOrNull { it.isEnabled }?.let { it.onBack(); true } ?: false
}

@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
    val taker = remember { Backs.Taker(enabled, onBack) }
    SideEffect { taker.isEnabled = enabled; taker.onBack = onBack }
    DisposableEffect(Unit) {
        Backs.takers += taker
        onDispose { Backs.takers -= taker }
    }
}
