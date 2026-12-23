package com.example.metaforge.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType

/** A cold blade with heat running through it. */
@Composable
fun LoadingIndicator(
    modifier: Modifier = Modifier.fillMaxSize(),
    message: String? = null
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Heat(Modifier.width(148.dp).height(14.dp))
        if (message != null) {
            Spacer(Modifier.height(14.dp))
            Text(message, style = MFType.text(14.sp), color = MFColors.Dim)
        }
    }
}

@Composable
fun Heat(modifier: Modifier = Modifier) {
    val run by rememberInfiniteTransition().animateFloat(-0.35f, 1.35f, infiniteRepeatable(tween(1100, easing = LinearEasing)))
    val straw = MFColors.TierSS
    val violet = MFColors.TierA
    Box(
        modifier.semantics { contentDescription = "Loading" }.clip(TipShape()).background(MFColors.Plate).drawBehind {
            val x = size.width * run
            val reach = size.width * 0.35f
            drawRect(Brush.horizontalGradient(
                0f to Color.Transparent, 0.35f to violet.copy(alpha = 0.7f), 0.5f to straw, 0.65f to violet.copy(alpha = 0.7f), 1f to Color.Transparent,
                startX = x - reach, endX = x + reach
            ))
        }
    )
}
