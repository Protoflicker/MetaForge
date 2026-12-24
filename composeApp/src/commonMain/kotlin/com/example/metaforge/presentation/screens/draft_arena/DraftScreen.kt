package com.example.metaforge.presentation.screens.draft_arena

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.metaforge.core.util.BackHandler
import com.example.metaforge.core.util.LocalHasKeys
import com.example.metaforge.core.util.OnStroke
import com.example.metaforge.core.util.Sideways
import com.example.metaforge.core.util.Stroke
import com.example.metaforge.domain.model.DraftPlace
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.presentation.components.ErrorMessage
import com.example.metaforge.presentation.components.HeroSearch
import com.example.metaforge.presentation.components.LoadingIndicator
import com.example.metaforge.presentation.components.ScreenHead
import com.example.metaforge.presentation.components.rememberHeroSearch
import com.example.metaforge.presentation.screens.draft_arena.components.Bar
import com.example.metaforge.presentation.screens.draft_arena.components.HeroGrid
import com.example.metaforge.presentation.screens.draft_arena.components.LanePanel
import com.example.metaforge.presentation.screens.draft_arena.components.RankPanel
import com.example.metaforge.presentation.screens.draft_arena.components.ResultPanel
import com.example.metaforge.presentation.screens.draft_arena.components.Tabs
import com.example.metaforge.presentation.screens.draft_arena.components.Team
import com.example.metaforge.presentation.screens.draft_arena.components.TopBar
import com.example.metaforge.ui.theme.MFColors
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun DraftScreen(
    onNavigateBack: () -> Unit,
    onNavigateToHeroInfo: (Int) -> Unit,
    viewModel: DraftViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    Sideways(true)
    Box(Modifier.fillMaxSize().background(MFColors.Ink).windowInsetsPadding(WindowInsets.safeDrawing)) {
        when (val state = uiState) {
            DraftUiState.Loading -> Column {
                ScreenHead("Draft", onNavigateBack)
                LoadingIndicator(message = "Getting the heroes")
            }
            is DraftUiState.Error -> Column {
                ScreenHead("Draft", onNavigateBack)
                ErrorMessage(state.message, Modifier.fillMaxSize(), onRetry = viewModel::retry)
            }
            is DraftUiState.Ready -> DraftTable(state, viewModel, onNavigateBack, onNavigateToHeroInfo)
        }
    }
}

/** What the player can do on the draft screen. */
interface DraftActions {
    fun touch(place: DraftPlace)
    fun letGo()
    fun sayFirst(isAlly: Boolean)
    fun saySeat(seat: Int?)
    fun sayLane(lane: HeroLane?)
    fun sayRank(rank: String)
    fun show(tab: HeroTab)
    fun search(query: String)
    fun point(hero: HeroMetaEntry)
    fun tap(hero: HeroMetaEntry)
    fun confirm()
    fun undo()
    fun goOn()
    fun startNew()
}

/** The small choices that open over the heroes. */
enum class Asks { LANE, RANK }

/**
 * The arrangement of the game's own draft: the bans along the top, the own team at the left, the enemy at the right,
 * the heroes between them and one large button below.
 */
@Composable
fun DraftTable(state: DraftUiState.Ready, on: DraftActions, onBack: () -> Unit, onAbout: (Int) -> Unit) {
    val search = rememberHeroSearch(on::search)
    var asks by rememberSaveable { mutableStateOf<Asks?>(null) }
    var columns by remember { mutableIntStateOf(1) }
    LaunchedEffect(state.target) { search.close(); asks = null }
    LaunchedEffect(search.isOpen) { if (search.isOpen) asks = null }
    BackHandler(state.canLetGo) { on.letGo() }
    BackHandler(asks != null) { asks = null }

    fun tap(hero: HeroMetaEntry) {
        on.tap(hero)
        search.close()
    }
    Keys(state, search, on, columns)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isNarrow = maxWidth < 600.dp
        // A phone's keyboard leaves room for the field and the heroes it finds, and for nothing else.
        val isTyping = search.isOpen && !LocalHasKeys.current
        val side = if (isNarrow) maxWidth * 0.23f else (maxWidth * 0.19f).coerceIn(118.dp, 340.dp)
        val gap = if (maxWidth < 1000.dp) 6.dp else 12.dp
        // On a high window the cards stay cards and don't become towers.
        val cardMax = min(side * 0.78f, 190.dp)
        val tabs: @Composable () -> Unit = {
            if (!state.isOver) Tabs(state, search, on::show, onEnter = { state.listed.firstOrNull { it.id !in state.taken }?.let(::tap) })
        }
        Column(Modifier.fillMaxSize()) {
            if (!isTyping) TopBar(state, on, isNarrow)
            // Seven tabs don't fit between the teams there.
            if (isNarrow) tabs()
            Row(Modifier.weight(1f).padding(top = if (isTyping) 0.dp else 4.dp)) {
                if (!isTyping) Team(state, true, on, { asks = Asks.LANE }, cardMax, Modifier.width(side))
                Column(Modifier.weight(1f).padding(horizontal = gap)) {
                    if (state.isOver) ResultPanel(state.result, onAbout, Modifier.weight(1f).align(Alignment.CenterHorizontally).widthIn(max = 720.dp))
                    else {
                        if (!isNarrow) tabs()
                        Box(Modifier.weight(1f)) {
                            HeroGrid(state, ::tap, { columns = it }, Modifier.fillMaxSize())
                            if (asks != null) Box(
                                Modifier.fillMaxSize().background(MFColors.Ink.copy(alpha = 0.72f)).semantics { contentDescription = "Close" }
                                    .pointerInput(Unit) { detectTapGestures { asks = null } }
                            )
                            when (asks) {
                                Asks.LANE -> LanePanel(state.plan.lane, { on.sayLane(it); asks = null }, { on.saySeat(null); asks = null }, Modifier.align(Alignment.TopStart))
                                Asks.RANK -> RankPanel(state.plan.rank, { on.sayRank(it); asks = null }, Modifier.align(Alignment.BottomEnd))
                                null -> Unit
                            }
                        }
                    }
                }
                if (!isTyping) Team(state, false, on, {}, cardMax, Modifier.width(side))
            }
            if (!isTyping) Bar(state, on, onBack, onAbout, { asks = if (asks == Asks.RANK) null else Asks.RANK }, isNarrow)
        }
    }
}

/** On a computer: letters search, arrows walk through the heroes, Enter takes one and then confirms it. */
@Composable
private fun Keys(state: DraftUiState.Ready, search: HeroSearch, on: DraftActions, columns: Int) {
    fun walk(x: Int, y: Int): Boolean {
        val heroes = state.listed
        if (heroes.isEmpty() || state.isOver) return false
        val step = x + y * columns
        var at = heroes.indexOfFirst { it.id == state.preview?.hero?.id }
        if (at < 0) at = if (step > 0) -step else heroes.size - 1 - step
        // Taken heroes are stepped over.
        do at += step while (at in heroes.indices && heroes[at].id in state.taken)
        heroes.getOrNull(at)?.let(on::point)
        return true
    }
    OnStroke { stroke ->
        when (stroke) {
            is Stroke.Letter -> if (state.isOver || (stroke.letter == ' ' && !search.isOpen)) false else {
                search.add(stroke.letter)
                true
            }
            Stroke.Erase -> search.isOpen.also { if (it) search.erase() }
            is Stroke.Move -> walk(stroke.x, stroke.y)
            Stroke.Enter -> when {
                state.isOver -> false
                search.isOpen && search.text.isNotBlank() && state.listed.none { it.id == state.preview?.hero?.id } -> {
                    state.listed.firstOrNull { it.id !in state.taken }?.let { on.point(it); search.close() }
                    true
                }
                else -> { search.close(); on.confirm(); true }
            }
            Stroke.Undo -> { on.undo(); true }
        }
    }
}
