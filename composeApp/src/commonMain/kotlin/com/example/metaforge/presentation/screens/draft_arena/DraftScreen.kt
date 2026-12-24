package com.example.metaforge.presentation.screens.draft_arena

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.metaforge.core.util.BackHandler
import com.example.metaforge.core.util.meantBy
import com.example.metaforge.domain.model.DraftPlace
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.presentation.components.ErrorMessage
import com.example.metaforge.presentation.components.HeroSearch
import com.example.metaforge.presentation.components.LaneChips
import com.example.metaforge.presentation.components.LoadingIndicator
import com.example.metaforge.presentation.components.MainButton
import com.example.metaforge.presentation.components.ScreenHead
import com.example.metaforge.presentation.components.SearchField
import com.example.metaforge.presentation.components.Signs
import com.example.metaforge.presentation.components.WordTool
import com.example.metaforge.presentation.components.isOnItsSide
import com.example.metaforge.presentation.components.pressScale
import com.example.metaforge.presentation.components.rememberHeroSearch
import com.example.metaforge.presentation.screens.draft_arena.components.Board
import com.example.metaforge.presentation.screens.draft_arena.components.BoardActions
import com.example.metaforge.presentation.screens.draft_arena.components.DraftHead
import com.example.metaforge.presentation.screens.draft_arena.components.HeroPool
import com.example.metaforge.presentation.screens.draft_arena.components.ResultPanel
import com.example.metaforge.presentation.screens.draft_arena.components.SetupPanel
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun DraftScreen(
    onNavigateBack: () -> Unit,
    onNavigateToHeroInfo: (Int) -> Unit,
    viewModel: DraftViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showsSetup by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(MFColors.Ink)) {
        when (val state = uiState) {
            DraftUiState.Loading -> Column(Modifier.statusBarsPadding()) {
                ScreenHead("Draft", onNavigateBack)
                LoadingIndicator(message = "Getting the heroes")
            }
            is DraftUiState.Error -> Column(Modifier.statusBarsPadding()) {
                ScreenHead("Draft", onNavigateBack)
                ErrorMessage(state.message, Modifier.fillMaxSize(), onRetry = viewModel::retry)
            }
            is DraftUiState.Ready ->
                if (showsSetup) SetupPanel(
                    state.plan, state.board.isEmpty, viewModel::changePlan,
                    onStartOver = { viewModel.startOver(); showsSetup = false }, onClose = { showsSetup = false }
                ) else DraftTable(state, viewModel, onNavigateBack, { showsSetup = true }, onNavigateToHeroInfo)
        }
    }
}

/** What the player can do on the draft screen. */
interface DraftActions {
    fun touch(place: DraftPlace)
    fun touchTeam(isAlly: Boolean)
    fun letGo()
    fun openBans()
    fun sayPlace(place: Int)
    fun search(query: String)
    fun chooseLane(lane: HeroLane?)
    fun choose(hero: HeroMetaEntry, suggestion: Boolean)
    fun undo()
    fun goOn()
    fun changePlan(change: (DraftPlan) -> DraftPlan)
}

/** Header, board, lanes, heroes and the bar for the thumb. Every part keeps its place through the whole draft. */
@Composable
fun DraftTable(state: DraftUiState.Ready, on: DraftActions, onHome: () -> Unit, onSetup: () -> Unit, onNavigateToHeroInfo: (Int) -> Unit) {
    val search = rememberHeroSearch(on::search)
    // Two picks or ten bans in a row are typed one after the other; with the next turn the search is over.
    LaunchedEffect(state.moment) { search.close() }
    BackHandler(state.canLetGo) { on.letGo() }

    fun choose(hero: HeroMetaEntry, isSuggestion: Boolean) {
        on.choose(hero, isSuggestion)
        search.next()
    }
    val actions = remember(on) {
        BoardActions(on::touch, on::touchTeam, on::openBans, { rank -> on.changePlan { it.withRank(rank) } }, on::sayPlace)
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Asked before the keyboard takes its part: the layout must not change while somebody types.
        val isWide = isOnItsSide
        val bars = WindowInsets.systemBars.asPaddingValues()
        val isLow = maxHeight - bars.calculateTopPadding() - bars.calculateBottomPadding() < 660.dp
        val isOver = state.turn == Turn.OVER
        val board: @Composable (Modifier) -> Unit = { Board(state, actions, it, isTight = isLow && !isWide) }
        val heroes: @Composable (Modifier) -> Unit = {
            if (isOver) ResultPanel(state.result, onNavigateToHeroInfo, it) else HeroPool(state, search.isOpen, ::choose, onNavigateToHeroInfo, it, isLow)
        }
        val lanes: @Composable (Modifier) -> Unit = { if (!isOver) LaneChips(state.lanes, on::chooseLane, it) }
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)), horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // A phone on its side has no room for the header beside the keyboard.
            if (isWide && search.isOpen) Spacer(Modifier.statusBarsPadding()) else DraftHead(state, search.isOpen, isFlat = isWide, isLow, onHome, onSetup)
            // What the search finds needs the room more than the board does. The bar stays where it is, or its field would lose the keyboard.
            if (isWide) Row(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val left = (this@BoxWithConstraints.maxWidth * 0.5f).coerceIn(300.dp, 460.dp)
                Column(Modifier.width(left)) {
                    if (search.isOpen) Spacer(Modifier.weight(1f)) else board(Modifier.weight(1f).verticalScroll(rememberScrollState()))
                    ThumbBar(state, search, on, isLow)
                }
                Column(Modifier.weight(1f)) {
                    if (!search.isOpen) lanes(Modifier)
                    heroes(Modifier.weight(1f))
                }
            } else Column(Modifier.weight(1f).widthIn(max = 620.dp).padding(horizontal = 16.dp)) {
                if (!search.isOpen) {
                    board(Modifier.padding(top = if (isLow) 5.dp else 8.dp))
                    lanes(Modifier.padding(top = if (isLow) 5.dp else 8.dp))
                }
                heroes(Modifier.weight(1f))
                ThumbBar(state, search, on, isLow)
            }
        }
    }
}

/** Undo, search and the way on, always in the same place. */
@Composable
private fun ThumbBar(state: DraftUiState.Ready, search: HeroSearch, on: DraftActions, isTight: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = if (isTight) 3.dp else 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        WordTool(Signs.Undo, "Undo", on::undo, Modifier.background(MFColors.Plate).size(56.dp, 52.dp), enabled = state.canUndo)
        if (state.turn == Turn.OVER) {
            MainButton(state.way.label, on::goOn, Modifier.weight(1f))
            return@Row
        }
        SearchField(search, Modifier.weight(1f), onEnter = {
            state.listed.takeIf { state.query.isNotBlank() }?.meantBy(state.query)?.takeIf { it.id !in state.taken }?.let { on.choose(it, false); search.next() }
        })
        if (!search.isOpen) Box(
            Modifier.background(if (state.way == Way.CLEAR) MFColors.EnemyTurn else MFColors.Plate).height(52.dp).widthIn(min = 72.dp)
                .pressScale(onClick = on::goOn).padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) { Text(state.way.label, style = MFType.strong(15.sp.capped()), color = if (state.way == Way.CLEAR) MFColors.OnSide else MFColors.Text, maxLines = 1, softWrap = false) }
    }
}
