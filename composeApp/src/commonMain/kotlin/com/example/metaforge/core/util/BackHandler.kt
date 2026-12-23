package com.example.metaforge.core.util

import androidx.compose.runtime.Composable

/** Takes the system's back gesture for itself while [enabled], for places inside a screen. iOS has no such gesture. */
@Composable
expect fun BackHandler(enabled: Boolean = true, onBack: () -> Unit)
