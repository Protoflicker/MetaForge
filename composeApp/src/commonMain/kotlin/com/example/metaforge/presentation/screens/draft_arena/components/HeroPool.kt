package com.example.metaforge.presentation.screens.draft_arena.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.usecase.Suggestion
import com.example.metaforge.domain.usecase.listed
import com.example.metaforge.presentation.components.CommonButton
import com.example.metaforge.presentation.components.HeroCard
import com.example.metaforge.presentation.components.HeroCut
import com.example.metaforge.presentation.components.TipShape
import com.example.metaforge.presentation.components.pressScale
import com.example.metaforge.presentation.screens.draft_arena.DraftUiState
import com.example.metaforge.presentation.screens.draft_arena.Turn
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped

/**
 * Every hero one can tap now. On the own turn the three best come first and fill the screen. While others are at it
 * the heroes that come up most stand above the alphabet, and taken ones stay grey in their place.
 */
@Composable
fun HeroPool(
    state: DraftUiState.Ready,
    isSearching: Boolean,
    onChoose: (hero: HeroMetaEntry, isSuggestion: Boolean) -> Unit,
    onAbout: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** The screen is low, so everything gets a little flatter. */
    isTight: Boolean = false
) {
    val grid = rememberLazyGridState()
    LaunchedEffect(state.moment, state.lanes, state.query, isSearching) { grid.scrollToItem(0) }
    LazyVerticalGrid(
        GridCells.Adaptive(60.dp), modifier, grid, contentPadding = PaddingValues(top = if (isTight) 5.dp else 8.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(if (isTight) 5.dp else 7.dp)
    ) {
        val rank = state.plan.rank
        if (isSearching && state.query.isNotBlank()) {
            if (state.listed.isEmpty()) wide("nobody") { Text("No hero has a name like “${state.query.trim()}”.", style = MFType.text(16.sp), color = MFColors.Text) }
            heroes("found", state.listed, state, onChoose)
            return@LazyVerticalGrid
        }
        if (!isSearching) {
            state.changing?.let { hero ->
                if (hero.id in state.heroes) wide("about") { CommonButton("About ${hero.name}", { onAbout(hero.id) }, Modifier.fillMaxWidth()) }
            }
            state.needs?.let { wide("needs") { Text(it, style = MFType.strong(14.5.sp.capped(1.3f)), color = MFColors.Text) } }
            if (state.turn == Turn.OWN) itemsIndexed(state.suggestions, key = { _, it -> "best ${it.hero.id}" }, span = { _, _ -> GridItemSpan(maxLineSpan) }) { i, it ->
                BestRow(it, isFirst = i == 0, isTight) { onChoose(it.hero, true) }
            } else if (state.suggestions.isNotEmpty()) {
                wide("best head") { Head(if (state.turn == Turn.BANS) "Good bans for your team" else "Good picks for you") }
                wide("best") {
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        state.suggestions.forEach { BestCard(it, isTight, Modifier.weight(1f).fillMaxHeight()) { onChoose(it.hero, true) } }
                    }
                }
            }
        }
        if (state.often.isNotEmpty()) {
            wide("often head") { Head(if (state.turn == Turn.BANS) "Often banned in $rank" else "Often picked in $rank") }
            heroes("often", state.often, state, onChoose)
        }
        wide("all head") { Head(if (state.lanes.isEmpty()) "All heroes, A to Z" else "${HeroLane.OnMap.filter { it in state.lanes }.map { it.shortName }.listed()}, A to Z") }
        heroes("all", state.listed, state, onChoose)
    }
}

private fun LazyGridScope.wide(key: String, content: @Composable () -> Unit) = item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }

private fun LazyGridScope.heroes(part: String, heroes: List<HeroMetaEntry>, state: DraftUiState.Ready, onChoose: (HeroMetaEntry, Boolean) -> Unit) =
    items(heroes, key = { "$part ${it.id}" }, contentType = { "hero" }) { hero ->
        HeroCard(hero, { onChoose(hero, false) }, isOut = hero.id in state.taken, ratio = 1f)
    }

@Composable
private fun Head(text: String) {
    Text(text, style = MFType.head(19.sp.capped(1.3f)), color = MFColors.Text, modifier = Modifier.padding(top = 3.dp).semantics { heading() })
}

/** One of the three on the own turn. The best one is the main button of the screen. */
@Composable
private fun BestRow(suggestion: Suggestion, isFirst: Boolean, isTight: Boolean, onClick: () -> Unit) {
    val hero = suggestion.hero
    val high = if (isFirst) (if (isTight) 76.dp else 96.dp) else if (isTight) 64.dp else 74.dp
    val ink = if (isFirst) MFColors.OnSide else MFColors.Text
    Row(
        Modifier.fillMaxWidth().pressScale(pressedScale = 0.98f, onClick = onClick)
            .then(if (isFirst) Modifier.background(MFColors.OwnTurn, TipShape()) else Modifier.background(MFColors.Plate))
            .height(IntrinsicSize.Min).heightIn(min = high).semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The words decide how high the row is, not the picture.
        Box(Modifier.width(if (isFirst) 90.dp else 70.dp).fillMaxHeight()) {
            HeroCut(hero.portraitUrl, hero.name, Modifier.matchParentSize(), tier = hero.tier.takeIf { hero.isRated })
        }
        Column(Modifier.weight(1f).padding(start = 13.dp, end = if (isFirst) 44.dp else 10.dp).padding(vertical = 3.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(hero.name, style = MFType.head((if (isFirst) 28.sp else 22.sp).capped(1.3f)), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(suggestion.reason, style = MFType.text((if (isFirst) 15.5.sp else 14.5.sp).capped(1.3f)).copy(lineHeight = 18.sp.capped(1.3f)), color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            suggestion.warning?.let {
                Text(it, style = MFType.text(14.5.sp.capped(1.3f)).copy(lineHeight = 18.sp.capped(1.3f)), color = if (isFirst) ink else MFColors.RedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** One of the three while the grid below has to stay in sight. */
@Composable
private fun BestCard(suggestion: Suggestion, isTight: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val hero = suggestion.hero
    Column(modifier.pressScale(pressedScale = 0.98f, onClick = onClick).background(MFColors.Plate).semantics(mergeDescendants = true) { }) {
        HeroCut(hero.portraitUrl, hero.name, Modifier.fillMaxWidth().height(if (isTight) 56.dp else 74.dp), tier = hero.tier.takeIf { hero.isRated }, focus = 0.14f, slant = 0.16f)
        Column(Modifier.padding(start = 8.dp, end = 5.dp, top = 5.dp, bottom = 7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(hero.name, style = MFType.head(18.sp.capped(1.3f)), color = MFColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(suggestion.reason, style = MFType.narrow(13.5.sp.capped(1.3f)), color = MFColors.Text, maxLines = 3, overflow = TextOverflow.Ellipsis)
            suggestion.warning?.let { Text(it, style = MFType.narrow(13.5.sp.capped(1.3f)), color = MFColors.RedText, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
    }
}
