package com.example.metaforge.core.util

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The app's own navigation lies below the screen and already keeps clear of the system's bar. */
val LocalNavigationBelow = compositionLocalOf { false }

/** Height of the system's navigation bar, for the end of lists that scroll below it. */
@Composable
fun bottomBar(): Dp = if (LocalNavigationBelow.current) 0.dp else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
