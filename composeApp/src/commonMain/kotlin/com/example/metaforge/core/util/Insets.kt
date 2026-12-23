package com.example.metaforge.core.util

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp

/** Height of the system's navigation bar, for the end of lists that scroll below it. */
@Composable
fun bottomBar(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
