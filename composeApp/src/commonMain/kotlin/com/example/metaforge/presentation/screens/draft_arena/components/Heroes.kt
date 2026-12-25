package com.example.metaforge.presentation.screens.draft_arena.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.presentation.components.HeroPicture
import com.example.metaforge.presentation.components.HeroSearch
import com.example.metaforge.presentation.components.LaneGlyph
import com.example.metaforge.presentation.components.Look
import com.example.metaforge.presentation.components.SearchField
import com.example.metaforge.presentation.components.SignIcon
import com.example.metaforge.presentation.components.Signs
import com.example.metaforge.presentation.components.Spot
import com.example.metaforge.presentation.components.Tool
import com.example.metaforge.presentation.components.pressScale
import com.example.metaforge.presentation.components.tourSpot
import com.example.metaforge.presentation.screens.draft_arena.DraftUiState
import com.example.metaforge.presentation.screens.draft_arena.HeroTab
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped
import kotlin.math.roundToInt

/** The search and the lanes above the heroes. While somebody searches, the field has the whole line. */
@Composable
fun Tabs(state: DraftUiState.Ready, search: HeroSearch, onTab: (HeroTab) -> Unit, onEnter: () -> Unit) {
    if (search.isOpen) {
        SearchField(search, Modifier.fillMaxWidth(), takesFocus = true, onEnter = onEnter)
        return
    }
    BoxWithConstraints(Modifier.fillMaxWidth().height(48.dp)) {
        val tabs = HeroTab.entries
        val each = (maxWidth - 48.dp) / tabs.size
        val scrolls = each < 42.dp
        Row(if (scrolls) Modifier.horizontalScroll(rememberScrollState()) else Modifier, verticalAlignment = Alignment.CenterVertically) {
            Tool(Signs.Search, "Find a hero", { search.open() })
            tabs.forEach { tab ->
                val isOpen = tab == state.tab
                Column(
                    Modifier.width(if (scrolls) 54.dp else each).fillMaxHeight().pressScale(role = Role.Tab) { onTab(tab) }.semantics(mergeDescendants = true) { selected = isOpen },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val ink = if (isOpen) MFColors.Text else MFColors.Dim
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        if (each >= 78.dp) {
                            tab.lane?.let { LaneGlyph(it, ink, Modifier.padding(end = 6.dp), size = 18.dp) }
                            if (tab == HeroTab.BEST) SignIcon(Signs.Star, MFColors.GoldText, Modifier.padding(end = 5.dp).size(17.dp))
                        }
                        Text(state.label(tab), style = MFType.strong((if (each >= 78.dp) 16.sp else 14.sp).capped(1.1f)), color = ink, maxLines = 1, softWrap = false)
                    }
                    Box(Modifier.fillMaxWidth().padding(horizontal = 3.dp).height(3.dp).background(if (isOpen) MFColors.GoldText else MFColors.Plate))
                }
            }
        }
    }
}

/** Round portraits with their names, seven in a row where there is room for them, like in the game. */
@Composable
fun HeroGrid(state: DraftUiState.Ready, onHero: (HeroMetaEntry) -> Unit, onColumns: (Int) -> Unit, modifier: Modifier) {
    val grid = rememberLazyGridState()
    val preview = state.preview?.hero?.id
    // Otherwise the grid would hold on to the hero it had at its top, wherever that one is now.
    LaunchedEffect(state.target, state.tab, state.query, state.plan.lanes, state.plan.rank) { grid.requestScrollToItem(0) }
    BoxWithConstraints(modifier) {
        val columns = (maxWidth / (maxWidth / 7).coerceIn(52.dp, 104.dp)).roundToInt().coerceAtLeast(3)
        SideEffect { onColumns(columns) }
        // Arrow keys can lead out of sight.
        LaunchedEffect(preview) {
            val at = state.listed.indexOfFirst { it.id == preview }
            val seen = grid.layoutInfo.visibleItemsInfo
            val ends = grid.layoutInfo.viewportEndOffset
            if (at >= 0 && seen.isNotEmpty() && seen.none { it.index == at && it.offset.y >= 0 && it.offset.y + it.size.height <= ends }) {
                grid.animateScrollToItem((at / columns) * columns, if (at < seen.first().index + columns) 0 else -(ends - seen.first().size.height).coerceAtLeast(0))
            }
        }
        if (state.listed.isEmpty() && state.query.isNotBlank())
            Text("No hero has a name like “${state.query.trim()}”.", style = MFType.text(16.sp), color = MFColors.Text, modifier = Modifier.padding(12.dp))
        val face = (maxWidth / columns - 10.dp).coerceAtMost(88.dp)
        LazyVerticalGrid(GridCells.Fixed(columns), Modifier.fillMaxSize(), grid, contentPadding = PaddingValues(top = 6.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            items(state.listed, key = { it.id }, contentType = { "hero" }) { hero ->
                Face(hero, face, if (hero == state.listed.first()) Modifier.tourSpot(Spot.FIRST_HERO) else Modifier, isChosen = hero.id == preview, isOut = hero.id in state.taken, isStarred = hero.id in state.starred) { onHero(hero) }
            }
        }
    }
}

@Composable
private fun Face(hero: HeroMetaEntry, size: Dp, modifier: Modifier, isChosen: Boolean, isOut: Boolean, isStarred: Boolean, onClick: () -> Unit) {
    Column(
        modifier.pressScale(enabled = !isOut, onClick = onClick).clearAndSetSemantics {
            contentDescription = hero.name + (if (isOut) ", taken" else "") + if (isStarred) ", recommended" else ""
            role = Role.Button
            selected = isChosen
            if (isOut) disabled() else onClick { onClick(); true }
        },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(size)) {
            HeroPicture(hero.portraitUrl, hero.name, Modifier.fillMaxSize().clip(CircleShape), look = if (isOut) Look.GONE else Look.IN_PLAY)
            Box(Modifier.fillMaxSize().border(if (isChosen) 4.dp else 1.5.dp, if (isChosen) MFColors.Gold else MFColors.Edge, CircleShape))
            if (isStarred && !isOut) Box(Modifier.size(20.dp).background(MFColors.Shade, CircleShape), contentAlignment = Alignment.Center) { SignIcon(Signs.Star, MFColors.Gold, Modifier.size(15.dp)) }
        }
        Text(
            hero.name, style = MFType.narrow((if (size > 70.dp) 15.5.sp else 13.sp).capped(1.15f)), color = if (isOut) MFColors.Dim.copy(alpha = 0.6f) else MFColors.Text,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp)
        )
    }
}
