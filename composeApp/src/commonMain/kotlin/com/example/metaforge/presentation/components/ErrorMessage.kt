package com.example.metaforge.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType

/** What went wrong in one sentence, and the way to try again. */
@Composable
fun ErrorMessage(
    message: String,
    modifier: Modifier = Modifier.fillMaxSize(),
    onRetry: (() -> Unit)? = null
) {
    Column(
        modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
    ) {
        Text(message, style = MFType.text(16.sp), color = MFColors.Text, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 340.dp))
        if (onRetry != null) CommonButton("Try again", onRetry)
    }
}
