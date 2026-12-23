package com.example.metaforge.presentation.screens.draft_arena

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.metaforge.core.util.BackHandler
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.RankTier
import com.example.metaforge.presentation.components.ErrorMessage
import com.example.metaforge.presentation.components.LoadingIndicator
import com.example.metaforge.presentation.components.ScreenHead
import com.example.metaforge.presentation.components.Segments
import com.example.metaforge.presentation.components.Signs
import com.example.metaforge.presentation.components.Tool
import com.example.metaforge.presentation.components.isOnItsSide
import com.example.metaforge.presentation.components.pressScale
import com.example.metaforge.presentation.screens.draft_arena.components.Board
import com.example.metaforge.presentation.screens.draft_arena.components.PlanPanel
import com.example.metaforge.presentation.screens.draft_arena.components.Suggestions
import com.example.metaforge.presentation.screens.draft_arena.components.Verdicts
import com.example.metaforge.presentation.screens.hero_select.HeroSelectViewModel
import com.example.metaforge.presentation.screens.hero_select.components.HeroPicker
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped
import org.koin.compose.viewmodel.koinViewModel

/** The whole draft on one screen: the board on top, below it who could come next. */
@Composable
fun DraftScreen(
    rank: String,
    party: Int,
    picksArg: String,
    isFirst: Boolean,
    lanesArg: String,
    banCount: Int,
    onNavigateBack: () -> Unit,
    onNavigateToHeroInfo: (Int) -> Unit,
    viewModel: DraftViewModel = koinViewModel(),
    picker: HeroSelectViewModel = koinViewModel()
) {
    // Decode set args once. "none" sentinel = empty (Squad).
    val initialPicks = remember(picksArg) { picksArg.split("-").mapNotNull { it.toIntOrNull() }.toSet() }
    val initialLanes = remember(lanesArg) { lanesArg.split("-").mapNotNull { name -> HeroLane.entries.firstOrNull { it.name == name } }.toSet() }

    LaunchedEffect(picksArg, isFirst, lanesArg, banCount, party) {
        viewModel.setupDraft(party, initialPicks, isFirst, initialLanes, banCount, RankTier.fromLabel(rank))
        picker.load(RankTier.fromLabel(rank))
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showsPlan by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(MFColors.Ink).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        when (val state = uiState) {
            DraftUiState.Loading -> {
                ScreenHead("Draft", onNavigateBack)
                LoadingIndicator()
            }
            is DraftUiState.Error -> {
                ScreenHead("Draft", onNavigateBack)
                ErrorMessage(state.message, Modifier.fillMaxSize(), onRetry = viewModel::retry)
            }
            is DraftUiState.Ready -> if (showsPlan) {
                BackHandler { showsPlan = false }
                ScreenHead("Lanes and picks", { showsPlan = false })
                PlanPanel(
                    state, viewModel::updateLanes, viewModel::updatePickPositions,
                    onStartOver = { viewModel.resetDraft(); showsPlan = false }
                )
            } else {
                ScreenHead(state.turnMessage, onNavigateBack) {
                    Tool(Signs.Undo, "Undo", viewModel::undo, enabled = state.canUndo)
                    Tool(Signs.More, "Lanes, picks and start over", { showsPlan = true })
                }
                Arena(state, viewModel, picker, onNavigateToHeroInfo)
            }
        }
    }
}

@Composable
private fun Arena(state: DraftUiState.Ready, viewModel: DraftViewModel, picker: HeroSelectViewModel, onNavigateToHeroInfo: (Int) -> Unit) {
    var isSearching by remember { mutableStateOf(false) }
    val board: @Composable (Modifier) -> Unit = { Board(state, viewModel::touch, { viewModel.closeBans() }, it) }
    val list: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier) {
            if (state.selected != null) SelectionBar(state, viewModel, onNavigateToHeroInfo)
            else if (state.target != null && !isSearching) Segments(
                listOf("Suggested", "All heroes"), if (state.showsAllHeroes) 1 else 0, { viewModel.showAllHeroes(it == 1) },
                enabled = { it == 1 || state.hasSuggestions }
            )
            val target = state.target
            when {
                target == null -> Verdicts(state, onNavigateToHeroInfo, viewModel::resetDraft)
                state.showsAllHeroes -> HeroPicker(
                    picker, target.isAlly, target.isBan, viewModel::choose, onNavigateToHeroInfo, { isSearching = it },
                    Modifier.fillMaxSize().padding(top = if (isSearching && state.selected == null) 0.dp else 8.dp)
                )
                else -> Suggestions(state, viewModel::applyBanSuggestion, viewModel::applyPickSuggestion, onNavigateToHeroInfo)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
        val boardWidth = (maxWidth * 0.46f).coerceAtMost(460.dp)
        if (isOnItsSide) Row(
            Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            board(Modifier.width(boardWidth).verticalScroll(rememberScrollState()).padding(bottom = 16.dp))
            list(Modifier.weight(1f))
        } else Column(Modifier.widthIn(max = 620.dp).fillMaxHeight().padding(horizontal = 16.dp).align(Alignment.TopCenter)) {
            // What the search finds needs the room more than the board does.
            AnimatedVisibility(!isSearching, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                board(Modifier.fillMaxWidth().padding(bottom = 12.dp))
            }
            list(Modifier.weight(1f))
        }
    }
}

/** What can be done with the hero that was tapped on the board. */
@Composable
private fun SelectionBar(state: DraftUiState.Ready, viewModel: DraftViewModel, onNavigateToHeroInfo: (Int) -> Unit) {
    val hero = state.selected?.let(state.draftState::heroAt) ?: return
    Row(Modifier.fillMaxWidth().height(48.dp).background(MFColors.Text), verticalAlignment = Alignment.CenterVertically) {
        Text(
            hero.name, style = MFType.head(21.sp.capped()), color = MFColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 14.dp, end = 8.dp)
        )
        Act("Remove", viewModel::removeSelected)
        if (hero.id in state.heroes) Act("Details") { onNavigateToHeroInfo(hero.id) }
        Tool(Signs.Close, "Deselect", viewModel::clearSelection, color = MFColors.Ink)
    }
}

@Composable
private fun Act(text: String, onClick: () -> Unit) {
    Box(Modifier.fillMaxHeight().pressScale(onClick = onClick).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MFType.strong(15.sp.capped()), color = MFColors.Ink, maxLines = 1)
    }
}
