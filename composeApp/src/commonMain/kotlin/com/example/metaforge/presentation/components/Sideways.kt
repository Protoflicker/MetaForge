package com.example.metaforge.presentation.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * On a large window a page grows with it instead of leaving most of it empty. [wide] and [high] are what
 * the page needs at its usual size.
 */
@Composable
fun BoxWithConstraintsScope.Grown(wide: Dp, high: Dp, content: @Composable BoxWithConstraintsScope.() -> Unit) {
    val by = minOf(maxWidth / wide, maxHeight / high).coerceIn(1f, 2f)
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density * by, density.fontScale)) {
        BoxWithConstraints(Modifier.fillMaxSize()) { content() }
    }
}

/** The phone lies on its side, as it does while the game runs: wide enough for two columns, too low for one. */
val BoxWithConstraintsScope.isOnItsSide: Boolean get() = maxWidth > maxHeight && maxWidth >= 560.dp
