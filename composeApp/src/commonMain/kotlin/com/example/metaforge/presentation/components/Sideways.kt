package com.example.metaforge.presentation.components

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.ui.unit.dp

/** The phone lies on its side, as it does while the game runs: wide enough for two columns, too low for one. */
val BoxWithConstraintsScope.isOnItsSide: Boolean get() = maxWidth > maxHeight && maxWidth >= 560.dp
