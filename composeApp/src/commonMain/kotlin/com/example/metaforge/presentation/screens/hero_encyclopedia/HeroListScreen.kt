package com.example.metaforge.presentation.screens.hero_encyclopedia

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.metaforge.core.util.asPercent
import com.example.metaforge.core.util.bottomBar
import com.example.metaforge.core.util.OnStroke
import com.example.metaforge.core.util.Stroke
import com.example.metaforge.core.util.meantBy
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.model.HeroTier
import com.example.metaforge.domain.model.RankTier
import com.example.metaforge.domain.model.StatsScope
import com.example.metaforge.domain.model.TimePeriod
import com.example.metaforge.presentation.components.BladeScale
import com.example.metaforge.presentation.components.ErrorMessage
import com.example.metaforge.presentation.components.Heat
import com.example.metaforge.presentation.components.HeroCard
import com.example.metaforge.presentation.components.HeroCut
import com.example.metaforge.presentation.components.LaneChips
import com.example.metaforge.presentation.components.LoadingIndicator
import com.example.metaforge.presentation.components.ScreenHead
import com.example.metaforge.presentation.components.SearchField
import com.example.metaforge.presentation.components.Segments
import com.example.metaforge.presentation.components.SignIcon
import com.example.metaforge.presentation.components.Signs
import com.example.metaforge.presentation.components.isOnItsSide
import com.example.metaforge.presentation.components.pressScale
import com.example.metaforge.presentation.components.rememberHeroSearch
import com.example.metaforge.presentation.components.steelAlong
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped
import org.koin.compose.viewmodel.koinViewModel

private val Rail = 40.dp

/**
 * Every hero, either from the strongest to the weakest along the blade or ranked by one figure.
 *
 * @param startTier the tier the list opens at, null for its top
 */
@Composable
fun HeroListScreen(
    onNavigateToHeroInfo: (Int) -> Unit,
    startTier: HeroTier? = null,
    viewModel: TierListViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val search = rememberHeroSearch(viewModel::search)

    fun meant() = (uiState as? TierListUiState.Ready)?.let { it.found.meantBy(it.query) }
    // On a computer you can type without tapping the field.
    OnStroke { stroke ->
        when (stroke) {
            is Stroke.Letter -> (uiState is TierListUiState.Ready && (search.isOpen || stroke.letter != ' ')).also { if (it) search.add(stroke.letter) }
            Stroke.Erase -> search.isOpen.also { if (it) search.erase() }
            Stroke.Enter -> meant()?.let { onNavigateToHeroInfo(it.id); true } ?: false
            else -> false
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(MFColors.Ink).statusBarsPadding()) {
        // Asked before the keyboard takes its part: the field must not move while somebody types.
        val isWide = isOnItsSide
        val ready = uiState as? TierListUiState.Ready
        val field: @Composable (Modifier) -> Unit = { modifier ->
            SearchField(search, modifier, onEnter = { meant()?.let { onNavigateToHeroInfo(it.id) } })
        }
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.ime), horizontalAlignment = Alignment.CenterHorizontally) {
            ScreenHead("Heroes", onBack = null) {
                if (ready != null && isWide) field(Modifier.width(240.dp).padding(end = 6.dp))
                if (ready != null && !search.isOpen) ScopeButton(ready.scope, isOpen) { isOpen = !isOpen }
            }
            when (val state = uiState) {
                TierListUiState.Loading -> LoadingIndicator(message = "Getting the heroes")
                is TierListUiState.Error -> ErrorMessage(state.message, Modifier.fillMaxSize(), onRetry = viewModel::retry)
                is TierListUiState.Ready -> Column(Modifier.widthIn(max = 1180.dp).fillMaxWidth().weight(1f)) {
                    if (!search.isOpen) {
                        AnimatedVisibility(isOpen, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                            ScopePanel(state, viewModel::showScope, viewModel::sortBy)
                        }
                        LaneChips(setOfNotNull(state.selectedLane), viewModel::filterByLane, Modifier.padding(horizontal = 16.dp))
                        Text(
                            state.notice ?: state.sort.words, style = MFType.text(14.sp.capped(1.3f)), color = if (state.notice != null) MFColors.RedText else MFColors.Dim,
                            modifier = Modifier.padding(horizontal = 16.dp).padding(top = 7.dp)
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        when {
                            search.isOpen -> Found(state, onNavigateToHeroInfo)
                            state.sort == HeroSort.TIER -> Tiers(state.filteredHeroes, startTier, onNavigateToHeroInfo)
                            else -> Ranking(state.filteredHeroes, state.sort, onNavigateToHeroInfo)
                        }
                        if (state.isUpdating) Heat(Modifier.fillMaxWidth().height(4.dp))
                    }
                    if (!isWide) field(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp))
                }
            }
        }
    }
}

/** What the search finds; everybody, from A to Z, until there is a letter. */
@Composable
private fun Found(state: TierListUiState.Ready, onHero: (Int) -> Unit) {
    val heroes = if (state.query.isBlank()) remember(state.heroes) { state.heroes.sortedBy { it.name } } else state.found
    if (heroes.isEmpty()) Text("No hero has a name like “${state.query.trim()}”.", style = MFType.text(16.sp), color = MFColors.Text, modifier = Modifier.padding(16.dp))
    val grid = rememberLazyGridState()
    LaunchedEffect(state.query) { grid.scrollToItem(0) }
    LazyVerticalGrid(
        GridCells.Adaptive(60.dp), Modifier.fillMaxSize(), grid, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(heroes, key = { it.id }) { hero -> HeroCard(hero, { onHero(hero.id) }, ratio = 1f) }
    }
}

// ─── WHOSE FIGURES ───────────────────────────────────────────────────────────

/** "Mythic, 7 days" beside the title; opens the choices. */
@Composable
private fun ScopeButton(scope: StatsScope, isOpen: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.padding(end = 12.dp).pressScale(label = if (isOpen) "Hide the choices" else "Choose rank, days and order", onClick = onClick)
            .background(MFColors.Plate).heightIn(min = 48.dp).padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("${scope.rank.shortName}, ${scope.period.label}", style = MFType.strong(15.sp.capped()), color = MFColors.Text, maxLines = 1)
        SignIcon(if (isOpen) Signs.Up else Signs.Down, MFColors.Text, Modifier.size(20.dp))
    }
}

/** "Mythical Honor" is called Honor wherever there is little room. */
val RankTier.shortName: String get() = label.removePrefix("Mythical ")

@Composable
private fun ScopePanel(state: TierListUiState.Ready, onScope: (StatsScope) -> Unit, onSort: (HeroSort) -> Unit) {
    val ranks = RankTier.entries
    val periods = TimePeriod.entries
    // What was tapped shows at once, the figures follow when they are there.
    var wanted by remember(state.scope, state.notice) { mutableStateOf(state.scope) }
    fun want(scope: StatsScope) { wanted = scope; onScope(scope) }
    @Composable fun Choice(title: String, segments: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MFType.text(14.sp), color = MFColors.Dim)
        segments()
    }
    Column(Modifier.padding(horizontal = 16.dp).padding(top = 2.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Choice("Order by") { Segments(HeroSort.entries.map { it.label }, state.sort.ordinal, { onSort(HeroSort.entries[it]) }) }
        Choice("Matches in this rank") { Segments(ranks.map { it.shortName }, ranks.indexOf(wanted.rank), { want(wanted.copy(rank = ranks[it])) }) }
        Choice("Played in the last") { Segments(periods.map { it.label }, periods.indexOf(wanted.period), { want(wanted.copy(period = periods[it])) }) }
    }
}

// ─── TIER BY TIER ────────────────────────────────────────────────────────────

/** One line of the list and the piece of the blade that runs past it, as places 0..1 on the whole blade. */
private class Line(val key: String, val tier: HeroTier?, val from: Float, val to: Float, val heroes: List<HeroMetaEntry>? = null)

/** The first line of a tier counts as this many rows when the colours are spread over it. */
private const val HEAD_SHARE = 0.4f

private fun lines(heroes: List<HeroMetaEntry>, columns: Int): List<Line> = buildList {
    val byTier = heroes.filter { it.isRated }.groupBy { it.tier }
    HeroTier.entries.forEach { tier ->
        val rows = byTier[tier]?.chunked(columns) ?: return@forEach
        val start = BladeScale.start(tier)
        val part = BladeScale.widths.getValue(tier) / (rows.size + HEAD_SHARE)
        add(Line("${tier.name}:head", tier, start, start + part * HEAD_SHARE))
        rows.forEachIndexed { i, row ->
            add(Line("${tier.name}:$i", tier, start + part * (HEAD_SHARE + i), start + part * (HEAD_SHARE + i + 1), row))
        }
    }
    val unrated = heroes.filter { !it.isRated }.chunked(columns)
    if (unrated.isNotEmpty()) add(Line("none:head", null, 1f, 1f))
    unrated.forEachIndexed { i, row -> add(Line("none:$i", null, 1f, 1f, row)) }
}

@Composable
private fun Tiers(heroes: List<HeroMetaEntry>, startTier: HeroTier?, onHero: (Int) -> Unit) {
    if (heroes.isEmpty()) return Nobody()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = ((maxWidth - 32.dp - Rail) / 86.dp).toInt().coerceAtLeast(4)
        val lines = remember(heroes, columns) { lines(heroes, columns) }
        val first = remember(lines) { lines.first().tier }
        val last = remember(lines) { lines.lastOrNull { it.tier != null } }
        val list = rememberLazyListState()
        // Opens at the tier that was tapped on the home screen, once.
        var isPlaced by rememberSaveable { mutableStateOf(startTier == null) }
        LaunchedEffect(lines) {
            if (!isPlaced) lines.indexOfFirst { it.tier == startTier }.takeIf { it >= 0 }?.let { list.scrollToItem(it) }
            isPlaced = true
        }
        LazyColumn(state = list, contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp + bottomBar()), modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            items(lines, key = { it.key }, contentType = { it.heroes != null }) { line ->
                val steel = if (line.tier == null) Modifier else Modifier.drawBehind {
                    steelAlong(Rail.toPx(), line.from, line.to, isFirst = line.heroes == null && line.tier != first, isLast = line === last)
                }
                if (line.heroes == null) TierHead(line.tier, steel.fillMaxWidth())
                else Row(steel.fillMaxWidth().padding(start = Rail + 10.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    line.heroes.forEach { hero -> HeroCard(hero, { onHero(hero.id) }, Modifier.weight(1f)) }
                    repeat(columns - line.heroes.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        TierLetters(list, Modifier.padding(start = 16.dp).width(Rail).fillMaxHeight())
    }
}

@Composable
private fun TierHead(tier: HeroTier?, modifier: Modifier) {
    Text(
        tier?.description ?: "New heroes without figures", style = MFType.text(14.sp), color = MFColors.Dim,
        modifier = modifier.padding(start = if (tier == null) 0.dp else Rail + 10.dp, bottom = 9.dp)
            .semantics { heading(); contentDescription = if (tier == null) "New heroes without figures" else "Tier ${tier.label}: ${tier.description}" }
    )
}

/** The tier letters on the blade. Each stays in sight as long as its tier does. */
@Composable
private fun TierLetters(list: LazyListState, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    val style = MFType.head(29.sp.capped()).copy(color = MFColors.OnTier)
    val letters = remember(measurer, style) { HeroTier.entries.associateWith { measurer.measure(it.label, if (it == HeroTier.SS) style.copy(fontSize = style.fontSize * 0.86f) else style) } }
    Canvas(modifier.clipToBounds()) {
        val seen = list.layoutInfo
        HeroTier.entries.forEach { tier ->
            val lines = seen.visibleItemsInfo.filter { (it.key as? String)?.substringBefore(':') == tier.name }
            if (lines.isEmpty()) return@forEach
            val letter = letters.getValue(tier)
            val from = (lines.first().offset - seen.viewportStartOffset).toFloat()
            val to = (lines.last().let { it.offset + it.size } - seen.viewportStartOffset).toFloat()
            val gap = 8.dp.toPx()
            val y = maxOf(from, 0f).plus(gap).coerceAtMost(to - letter.size.height - gap)
            drawText(letter, topLeft = Offset((size.width - letter.size.width) / 2, y))
        }
    }
}

// ─── RANKED BY A FIGURE ──────────────────────────────────────────────────────

@Composable
private fun Ranking(heroes: List<HeroMetaEntry>, sort: HeroSort, onHero: (Int) -> Unit) {
    if (heroes.isEmpty()) return Nobody()
    fun value(hero: HeroMetaEntry) = when (sort) {
        HeroSort.BAN_RATE -> hero.banRate
        HeroSort.PICK_RATE -> hero.pickRate
        else -> hero.winRate
    } ?: 0f
    val list = rememberLazyListState()
    LaunchedEffect(sort) { list.scrollToItem(0) }
    LazyColumn(state = list, contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp + bottomBar()), modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        itemsIndexed(heroes, key = { _, hero -> hero.id }) { place, hero ->
            Row(
                Modifier.fillMaxWidth().pressScale(pressedScale = 0.98f) { onHero(hero.id) }.padding(bottom = 3.dp)
                    .background(MFColors.Plate).semantics(mergeDescendants = true) { },
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeroCut(hero.portraitUrl, hero.name, Modifier.size(56.dp, 60.dp), tier = hero.tier, strip = 4.dp)
                Text("${place + 1}", style = MFType.text(14.sp.capped()), color = MFColors.Dim, textAlign = TextAlign.End, maxLines = 1, modifier = Modifier.width(34.dp))
                Text(
                    hero.name, style = MFType.head(21.sp.capped(1.3f)), color = MFColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                )
                Text(value(hero).asPercent(), style = MFType.strong(18.sp.capped(1.3f)), color = MFColors.Text, maxLines = 1, modifier = Modifier.padding(end = 14.dp))
            }
        }
    }
}

@Composable
private fun Nobody() {
    Text("No hero in this lane has figures for this rank yet.", style = MFType.text(15.sp), color = MFColors.Dim, modifier = Modifier.padding(16.dp))
}
