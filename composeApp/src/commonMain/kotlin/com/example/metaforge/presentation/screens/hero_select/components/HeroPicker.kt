package com.example.metaforge.presentation.screens.hero_select.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.metaforge.core.util.BackHandler
import com.example.metaforge.core.util.bottomBar
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.presentation.components.ChoicePlate
import com.example.metaforge.presentation.components.ErrorMessage
import com.example.metaforge.presentation.components.LaneGlyph
import com.example.metaforge.presentation.components.LanesOnMap
import com.example.metaforge.presentation.components.LoadingIndicator
import com.example.metaforge.presentation.components.Signs
import com.example.metaforge.presentation.components.Tool
import com.example.metaforge.presentation.screens.hero_select.HeroSelectUiState
import com.example.metaforge.presentation.screens.hero_select.HeroSelectViewModel
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped

/**
 * All heroes with a search field and the five lanes.
 *
 * @param isAlly the team the next hero is for
 * @param isBan it is a ban and not a pick
 * @param onSearching a search began or ended, so that the screen can make room for what it finds
 */
@Composable
fun HeroPicker(
    viewModel: HeroSelectViewModel,
    isAlly: Boolean,
    isBan: Boolean,
    onChoose: (HeroMetaEntry) -> Unit,
    onDetails: (Int) -> Unit,
    onSearching: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    when (val state = uiState) {
        HeroSelectUiState.Loading -> LoadingIndicator(modifier)
        is HeroSelectUiState.Error -> ErrorMessage(state.message, modifier)
        is HeroSelectUiState.Ready -> Column(modifier) {
            val focus = LocalFocusManager.current
            // A search ends with a hero, the cross or the back gesture. It doesn't end with the focus: a list
            // that moved while it is being tapped would lose the tap.
            var isSearching by remember { mutableStateOf(state.searchQuery.isNotEmpty()) }
            // The field keeps its own text. Letters that went to the view model and back would arrive late
            // and get mixed up when somebody types fast.
            var typed by remember { mutableStateOf(state.searchQuery) }
            fun search(text: String) {
                typed = text
                viewModel.onSearchQueryChange(text)
            }
            LaunchedEffect(isSearching) { onSearching(isSearching) }
            DisposableEffect(Unit) { onDispose { onSearching(false) } }
            fun endSearch() {
                isSearching = false
                search("")
                focus.clearFocus()
            }
            BackHandler(isSearching) { endSearch() }

            Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                SearchField(
                    typed, ::search, ::endSearch,
                    onFocus = { isSearching = true }, isOpen = isSearching,
                    modifier = Modifier.weight(1f)
                )
                if (!isSearching) LanesOnMap.forEach { lane -> LaneButton(lane, lane == state.selectedLane) { viewModel.filterByLane(lane) } }
            }

            val grid = rememberLazyGridState()
            LaunchedEffect(state.selectedLane, state.searchQuery) { grid.scrollToItem(0) }
            if (state.filteredHeroes.isEmpty()) Text(
                "No hero is called \u201c${state.searchQuery}\u201d.", style = MFType.text(15.sp), color = MFColors.Dim, modifier = Modifier.padding(top = 16.dp)
            )
            LazyVerticalGrid(
                GridCells.Adaptive(60.dp), Modifier.fillMaxSize(), grid,
                contentPadding = PaddingValues(top = 10.dp, bottom = 20.dp + bottomBar()),
                horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items(state.filteredHeroes, key = { it.id }) { hero ->
                    HeroCard(
                        hero,
                        onClick = { onChoose(hero); endSearch() },
                        isOut = state.isOut(hero.id, isAlly, isBan), ratio = 1f, onLongClick = { onDetails(hero.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onChange: (String) -> Unit,
    onClose: () -> Unit,
    onFocus: () -> Unit,
    isOpen: Boolean,
    modifier: Modifier = Modifier
) {
    val words = MFType.text(16.sp.capped(1.3f)).copy(color = MFColors.Text)
    BasicTextField(
        value = query,
        onValueChange = onChange,
        singleLine = true,
        textStyle = words,
        cursorBrush = SolidColor(MFColors.Blue),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, autoCorrectEnabled = false, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { defaultKeyboardAction(ImeAction.Done) }),
        modifier = modifier.fillMaxHeight().onFocusChanged { if (it.isFocused) onFocus() }.semantics { contentDescription = "Find a hero" },
        decorationBox = { field ->
            Row(
                Modifier.fillMaxSize().border(2.dp, if (isOpen) MFColors.Text else MFColors.Edge).padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Find a hero", style = words, color = MFColors.Dim, maxLines = 1, softWrap = false)
                    field()
                }
                if (isOpen) Tool(Signs.Close, "Stop searching", onClose)
            }
        }
    )
}

@Composable
private fun LaneButton(lane: HeroLane, isChosen: Boolean, onClick: () -> Unit) {
    ChoicePlate(isChosen, onClick, Modifier.width(42.dp).fillMaxHeight().semantics { contentDescription = lane.displayName }) { ink ->
        LaneGlyph(lane, ink, size = 23.dp)
    }
}
