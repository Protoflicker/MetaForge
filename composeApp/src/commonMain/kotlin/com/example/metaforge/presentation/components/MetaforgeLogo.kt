package com.example.metaforge.presentation.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The app's icon. Drawn from the lines of `docs/icon/metaforge.svg`, so it is sharp at every size. */
@Composable
fun MetaforgeLogo(modifier: Modifier = Modifier, size: Dp = 48.dp) {
    Image(Icon, contentDescription = "MetaForge logo", modifier = modifier.size(size))
}

/** The middle 72 of the 108 units, which is what a launcher shows. */
private val Icon: ImageVector by lazy {
    fun ImageVector.Builder.cut(color: Long, line: String) = addPath(addPathNodes(line), fill = SolidColor(Color(color)))
    ImageVector.Builder("MetaForge", 72.dp, 72.dp, viewportWidth = 72f, viewportHeight = 72f).group(translationX = -18f, translationY = -18f) {
        // Ground
        cut(0xFF123B5D, "M18 18 H90 V90 H18 Z")
        cut(0xFF081F35, "M18 63.72 L90 44.28 V90 H18 Z")
        // Helmet
        cut(0xFFEAF4FC, "M54 25.5 L54 49.75 L32.5 55.55 L35.5 34.5 Z")
        cut(0xFFBFD6E8, "M54 25.5 L72.5 34.5 L75.5 43.95 L54 49.75 Z")
        cut(0xFF2F95F2, "M32.5 64.05 L51.4 58.95 L51.4 82.5 L38 72 Z")
        cut(0xFF1767B8, "M56.6 57.55 L75.5 52.45 L70 72 L56.6 82.5 Z")
        // Visor
        cut(0xFFF08A3C, "M32.5 55.55 L75.5 43.95 L75.5 52.45 L32.5 64.05 Z")
    }.build()
}
