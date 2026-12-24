package com.example.metaforge.core.util

import androidx.compose.runtime.Composable

/**
 * Turns the phone's screen on its side and gives it the whole glass while [isOn], as the game does,
 * and gives it back afterwards. A window on a computer stays as it is, and so does iOS.
 */
@Composable
expect fun Sideways(isOn: Boolean)
