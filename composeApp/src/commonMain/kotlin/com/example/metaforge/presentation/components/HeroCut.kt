package com.example.metaforge.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.example.metaforge.domain.model.HeroTier
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType

/** How a portrait looks: in colour, grey because it is banned, or withdrawn because it can't be had any more. */
enum class Look(internal val filter: ColorFilter?, internal val veil: Float) {
    IN_PLAY(null, 0f), BANNED(grey(0.74f), 0f), GONE(grey(0.9f), 0.64f)
}

private fun grey(light: Float) = ColorFilter.colorMatrix(ColorMatrix().apply {
    setToSaturation(0f)
    for (row in 0..2) for (column in 0..2) this[row, column] *= light
})

/**
 * A hero, cut from a plate: the portrait with one slanted edge and a strip of the tier colour
 * along the cut. [tier] = null leaves the strip out. The size comes from [modifier].
 *
 * @param top cut the upper edge instead of the lower one, so that two rows interlock
 * @param focus how far down the picture the crop looks, 0 = its top
 * @param edge another colour for the strip, for places where it says something else than the tier
 */
@Composable
fun HeroCut(
    picture: String,
    name: String,
    modifier: Modifier = Modifier,
    tier: HeroTier? = null,
    top: Boolean = false,
    strip: Dp = 5.dp,
    focus: Float = 0.08f,
    slant: Float = SLANT,
    look: Look = Look.IN_PLAY,
    edge: Color? = tier?.let(MFColors::tier)
) {
    Box(modifier) {
        if (edge != null) Box(Modifier.fillMaxSize().background(if (look == Look.GONE) MFColors.Plate else edge, CutShape(top, slant = slant)))
        val shape = CutShape(top, if (edge != null) strip else 0.dp, slant)
        HeroPicture(picture, name, Modifier.fillMaxSize().clip(shape), focus, look)
    }
}

/** The portrait alone. While it loads, or without a connection, the hero's initial stands in for it. */
@Composable
fun HeroPicture(picture: String, name: String, modifier: Modifier = Modifier, focus: Float = 0.08f, look: Look = Look.IN_PLAY) {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val letters = MFType.name(16.sp).copy(color = MFColors.Edge)
    val veil = MFColors.Ink.copy(alpha = look.veil)
    Box(modifier.background(MFColors.Plate).drawWithCache {
        val initial = measurer.measure(name.take(1), letters.copy(fontSize = (minOf(size.width, size.height) * 0.62f).toSp()))
        val place = Offset((size.width - initial.size.width) / 2, (size.height - size.width * SLANT / 2 - initial.size.height) / 2)
        onDrawWithContent {
            drawText(initial, topLeft = place)
            drawContent()
            if (look.veil > 0f) drawRect(veil)
        }
    }) {
        if (picture.isNotBlank()) NetPicture(picture, Modifier.fillMaxSize(), BiasAlignment(0f, focus * 2 - 1), look.filter)
    }
}

/** Whether there is a connection, for the pictures below. */
val LocalOnline = compositionLocalOf { true }

/** A picture from the net, cropped to fill its place. If it can't load, it tries again when the connection returns. */
@Composable
fun NetPicture(url: String, modifier: Modifier = Modifier, alignment: Alignment = Alignment.TopCenter, colorFilter: ColorFilter? = null) {
    val context = LocalPlatformContext.current
    val isOnline = LocalOnline.current
    var attempt by remember(url) { mutableIntStateOf(0) }
    var hasFailed by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url, isOnline) {
        if (isOnline && hasFailed) { hasFailed = false; attempt++ }
    }
    key(attempt) {
        AsyncImage(
            model = remember(url, context) { ImageRequest.Builder(context).data(url).crossfade(140).build() },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = alignment,
            colorFilter = colorFilter,
            onError = { hasFailed = true },
            modifier = modifier
        )
    }
}

/** An empty slot in the shape of a portrait. */
@Composable
fun EmptyCut(color: Color, modifier: Modifier = Modifier, top: Boolean = false, slant: Float = SLANT, content: @Composable () -> Unit = {}) {
    Box(modifier.background(color, CutShape(top, slant = slant))) {
        // The middle of what is left of the tile.
        Box(
            Modifier.fillMaxSize().graphicsLayer { translationY = size.width * slant * (if (top) 0.3f else -0.3f) },
            contentAlignment = Alignment.Center
        ) { content() }
    }
}
