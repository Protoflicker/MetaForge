package com.example.metaforge.presentation.screens.draft_arena.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.presentation.components.CommonButton
import com.example.metaforge.presentation.components.PartHead
import com.example.metaforge.presentation.screens.draft_arena.DraftUiState
import com.example.metaforge.presentation.screens.draft_setup.Lanes
import com.example.metaforge.presentation.screens.draft_setup.PickOrder
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType

/** Another lane or pick position in the middle of a draft, and the way to begin it again. */
@Composable
fun PlanPanel(
    state: DraftUiState.Ready,
    onLanes: (Set<HeroLane>) -> Unit,
    onPicks: (Set<Int>) -> Unit,
    onStartOver: () -> Unit
) {
    val several = state.partySize > 1
    /** Playing alone, the new choice replaces the old one. */
    fun <T> toggled(from: Set<T>, value: T): Set<T> = if (value in from) from - value else if (several) from + value else setOf(value)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).widthIn(max = 520.dp).navigationBarsPadding().padding(horizontal = 16.dp).padding(top = 10.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        if (state.isSquad) Text("All five picks are yours, so the suggestions cover every place and lane.", style = MFType.text(15.sp), color = MFColors.Dim)
        else {
            PartHead(if (several) "Your lanes" else "Your lane", note = if (several) "${state.currentLanes.size} of ${state.partySize}" else null)
            Lanes(state.currentLanes, !several || state.currentLanes.size < state.partySize) { onLanes(toggled(state.currentLanes, it)) }
            Spacer(Modifier.height(11.dp))
            PartHead(if (several) "Your picks" else "Your pick", note = if (several) "${state.currentPickPositions.size} of ${state.partySize}" else null)
            PickOrder(state.draftState.isUserFirstPick, state.currentPickPositions, !several || state.currentPickPositions.size < state.partySize) {
                onPicks(toggled(state.currentPickPositions, it))
            }
        }
        Spacer(Modifier.height(20.dp))
        var isSure by remember { mutableStateOf(false) }
        if (!isSure) CommonButton("Start over", { isSure = true }, Modifier.fillMaxWidth())
        else {
            PartHead("Clear all picks and bans?")
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                CommonButton("Clear them", onStartOver, Modifier.weight(1f), backgroundColor = MFColors.Red, textColor = MFColors.OnSide)
                CommonButton("Keep them", { isSure = false }, Modifier.weight(1f))
            }
        }
    }
}
