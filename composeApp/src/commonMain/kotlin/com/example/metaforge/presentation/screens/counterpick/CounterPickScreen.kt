package com.example.metaforge.presentation.screens.counterpick

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.metaforge.presentation.components.ErrorMessage
import com.example.metaforge.presentation.components.LoadingIndicator
import com.example.metaforge.presentation.components.ScreenHead
import com.example.metaforge.presentation.components.pressScale
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import org.koin.compose.viewmodel.koinViewModel

/**
 * Counter Pick Screen: choose a hero, see who beats it.
 *
 * Nothing leads here yet; the hero pages answer the same question with "Loses to".
 */
@Composable
fun CounterPickScreen(
    onNavigateBack: () -> Unit,
    viewModel: CounterPickViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().background(MFColors.Ink).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        ScreenHead("Counter pick", onNavigateBack)
        when (val state = uiState) {
            CounterPickUiState.Loading -> LoadingIndicator()
            CounterPickUiState.Analyzing -> LoadingIndicator(message = "Looking for counters")
            is CounterPickUiState.Error -> ErrorMessage(state.message, Modifier.fillMaxSize(), onRetry = viewModel::reset)
            is CounterPickUiState.Idle -> Names(state.filteredHeroes.map { it.name to null }) { viewModel.analyzeCounter(state.filteredHeroes[it].id) }
            is CounterPickUiState.Success -> Names(state.counters.map { it.hero.name to it.reason }) { }
        }
    }
}

@Composable
private fun Names(heroes: List<Pair<String, String?>>, onClick: (Int) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        items(heroes.size) { i ->
            val (name, why) = heroes[i]
            Column(Modifier.fillMaxWidth().pressScale(pressedScale = 0.98f) { onClick(i) }.background(MFColors.Plate).heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(name, style = MFType.head(21.sp), color = MFColors.Text)
                if (why != null) Text(why, style = MFType.text(14.sp), color = MFColors.Dim)
            }
        }
    }
}
