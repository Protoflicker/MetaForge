package com.example.metaforge.presentation.screens.draft_setup

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.presentation.components.ChoicePlate
import com.example.metaforge.presentation.components.CutShape
import com.example.metaforge.presentation.components.EmptyCut
import com.example.metaforge.presentation.components.LaneGlyph
import com.example.metaforge.presentation.components.LanesOnMap
import com.example.metaforge.presentation.components.MainButton
import com.example.metaforge.presentation.components.PartHead
import com.example.metaforge.presentation.components.SLANT
import com.example.metaforge.presentation.components.ScreenHead
import com.example.metaforge.presentation.components.Segments
import com.example.metaforge.presentation.components.TipShape
import com.example.metaforge.presentation.components.isOnItsSide
import com.example.metaforge.presentation.components.shortName
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped
import org.koin.compose.viewmodel.koinViewModel

private val Ranks = listOf("Epic", "Legend", "Mythic")
private val Parties = listOf(1 to "Solo", 2 to "Duo", 3 to "Trio", 5 to "Squad")

/** Everything a draft depends on, on one page: rank, side, party, own picks and lanes. */
@Composable
fun DraftSetupScreen(
    onNavigateBack: () -> Unit,
    onStartDraft: (
        rank: String,
        partySize: Int,
        pickPositions: List<Int>,
        isFirstPick: Boolean,
        preferredLanes: List<HeroLane>,
        banCount: Int
    ) -> Unit,
    viewModel: DraftSetupViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val start: @Composable (Modifier) -> Unit = { modifier ->
        MainButton(
            "Start the draft",
            onClick = {
                onStartDraft(
                    uiState.rank,
                    uiState.partySize,
                    uiState.pickPositions.toList().sorted(),
                    uiState.isFirstPick,
                    uiState.preferredLanes.toList(),
                    uiState.banCountPerSide
                )
            },
            enabled = uiState.canStart,
            note = uiState.missing,
            // As high without the note as with it, or the page would move under the finger.
            modifier = modifier.heightIn(min = 72.dp)
        )
    }
    val match: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Part("Rank", "${uiState.banCountPerSide} bans per team") {
                Segments(Ranks, Ranks.indexOf(uiState.rank), { viewModel.setRank(Ranks[it]) })
            }
            Part("Your team") { Sides(uiState.isFirstPick, viewModel::setFirstPick) }
            Part("Playing with") {
                Segments(Parties.map { it.second }, Parties.indexOfFirst { it.first == uiState.partySize }, { viewModel.setPartySize(Parties[it].first) })
            }
        }
    }
    val own: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier) {
            AnimatedVisibility(!uiState.isSquad, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    val several = uiState.partySize > 1
                    Part(
                        if (several) "Which picks are yours?" else "Which pick is yours?",
                        if (several) "${uiState.pickPositions.size} of ${uiState.partySize}" else null
                    ) {
                        PickOrder(uiState.isFirstPick, uiState.pickPositions, uiState.canAddPick, viewModel::togglePickPosition)
                    }
                    Part(
                        if (several) "Your lanes" else "Your lane",
                        if (several) "${uiState.preferredLanes.size} of ${uiState.partySize}" else null
                    ) {
                        Lanes(uiState.preferredLanes, uiState.canAddLane, viewModel::togglePreferredLane)
                    }
                }
            }
            AnimatedVisibility(uiState.isSquad, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Text("All five picks are yours. Suggestions cover every slot and keep the lanes apart.", style = MFType.text(15.sp), color = MFColors.Dim)
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(MFColors.Ink).statusBarsPadding()) {
        if (isOnItsSide) Column {
            // Two columns and the button beside the title, so that nothing has to scroll.
            ScreenHead("New draft", onNavigateBack) { start(Modifier.width(320.dp).padding(top = 8.dp, end = 12.dp)) }
            Row(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 16.dp).navigationBarsPadding(),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                match(Modifier.weight(1f))
                own(Modifier.weight(1f))
            }
        } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            ScreenHead("New draft", onNavigateBack)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).widthIn(max = 520.dp).padding(horizontal = 16.dp).padding(top = 10.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                match(Modifier)
                own(Modifier)
            }
            start(Modifier.widthIn(max = 520.dp).navigationBarsPadding().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 16.dp))
        }
    }
}

@Composable
private fun Part(title: String, note: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        PartHead(title, note = note)
        content()
    }
}

/** Blue and red as two plates that lie against each other. */
@Composable
private fun Sides(isFirst: Boolean, onChoose: (Boolean) -> Unit) {
    val high = 66.dp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val tip = TipShape.tip(high)
        // Both plates are as wide as half the row, plus half of the slant they share.
        val wide = (maxWidth - 3.dp + tip) / 2
        Box(Modifier.fillMaxWidth().height(high).selectableGroup()) {
            Side("Blue", "picks first", isFirst, MFColors.Blue, Modifier.width(wide).clip(TipShape()), 16.dp) { onChoose(true) }
            Side("Red", "picks second", !isFirst, MFColors.Red, Modifier.width(wide).align(Alignment.TopEnd).clip(TipShape(left = true)), tip + 12.dp) { onChoose(false) }
        }
    }
}

@Composable
private fun Side(name: String, order: String, chosen: Boolean, color: Color, modifier: Modifier, start: Dp, onClick: () -> Unit) {
    val ground by animateColorAsState(if (chosen) color else MFColors.Plate)
    Column(
        modifier.fillMaxHeight().background(ground).selectable(selected = chosen, role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) { }.padding(start = start),
        verticalArrangement = Arrangement.Center
    ) {
        Text(name, style = MFType.head(22.sp.capped()), color = if (chosen) MFColors.OnSide else MFColors.Text)
        Text(order, style = MFType.text(14.sp.capped()), color = if (chosen) MFColors.OnSide else MFColors.Dim)
    }
}

/** The five picks of the own team with their real place in the order, the enemy's locked in below them. */
@Composable
internal fun PickOrder(isFirst: Boolean, picks: Set<Int>, canAdd: Boolean, onToggle: (Int) -> Unit) {
    val order = DraftState(isUserFirstPick = isFirst)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 5.dp
        val wide = (maxWidth - gap * 4) / 5
        Column(verticalArrangement = Arrangement.spacedBy(gap - wide * SLANT)) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                (1..5).forEach { slot ->
                    val chosen = slot in picks
                    val able = chosen || canAdd
                    val ground by animateColorAsState(if (chosen) MFColors.Blue else MFColors.Plate)
                    val number = order.pickOrder(slot - 1, isAlly = true)
                    EmptyCut(
                        ground,
                        Modifier.width(wide).height(94.dp).clip(CutShape())
                            .toggleable(value = chosen, enabled = able, role = Role.Checkbox) { onToggle(slot) }
                            .semantics(mergeDescendants = true) { contentDescription = "Pick $number" }
                    ) {
                        Text("$number", style = MFType.head(35.sp.capped()), color = if (chosen) MFColors.OnSide else if (able) MFColors.Text else MFColors.Dim)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.clearAndSetSemantics { }) {
                (0..4).forEach { slot ->
                    EmptyCut(MFColors.RedPlate, Modifier.width(wide).height(60.dp), top = true) {
                        Text("${order.pickOrder(slot, isAlly = false)}", style = MFType.head(21.sp.capped()), color = MFColors.Text.copy(alpha = 0.7f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun Lanes(lanes: Set<HeroLane>, canAdd: Boolean, onToggle: (HeroLane) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        LanesOnMap.forEach { lane ->
            val chosen = lane in lanes
            ChoicePlate(chosen, { onToggle(lane) }, Modifier.weight(1f).heightIn(min = 74.dp), enabled = chosen || canAdd, role = Role.Checkbox) { ink ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    LaneGlyph(lane, ink, size = 27.dp)
                    Text(lane.shortName, style = MFType.strong(14.sp.capped()), color = ink, maxLines = 1)
                }
            }
        }
    }
}
