package com.example.metaforge.presentation.screens.hero_select.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.presentation.components.HeroCut
import com.example.metaforge.presentation.components.Look
import com.example.metaforge.presentation.components.pressScale
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped

/** One hero of a grid: the cut portrait with the name below it. */
@Composable
fun HeroCard(
    hero: HeroMetaEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Banned or already picked. */
    isOut: Boolean = false,
    /** Width of the portrait over its height. */
    ratio: Float = 0.9f,
    /** A second line below the name, for example the gain in win rate. */
    note: String? = null,
    onLongClick: (() -> Unit)? = null
) {
    Column(
        modifier
            .pressScale(enabled = !isOut, onLongClick = onLongClick, onClick = onClick)
            .semantics(mergeDescendants = true) { if (isOut) contentDescription = "${hero.name}, not available" }
    ) {
        HeroCut(
            hero.portraitUrl, hero.name, Modifier.fillMaxWidth().aspectRatio(ratio),
            tier = hero.tier.takeIf { hero.isRated }, strip = 4.dp, look = if (isOut) Look.GONE else Look.IN_PLAY
        )
        Spacer(Modifier.height(3.dp))
        Text(
            hero.name, style = MFType.narrow(13.5.sp.capped(1.3f)), color = if (isOut) MFColors.Dim else MFColors.Text,
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis
        )
        if (note != null) Text(note, style = MFType.strong(14.sp.capped(1.3f)), color = MFColors.Text, maxLines = 1)
    }
}
