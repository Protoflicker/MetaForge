package com.example.metaforge.presentation.screens.draft_setup

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.metaforge.core.util.OnStroke
import com.example.metaforge.core.util.Stroke
import com.example.metaforge.domain.model.DraftPlace.Pick
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.Party
import com.example.metaforge.presentation.components.ChoicePlate
import com.example.metaforge.presentation.components.Grown
import com.example.metaforge.presentation.components.LaneGlyph
import com.example.metaforge.presentation.components.MainButton
import com.example.metaforge.presentation.components.PartHead
import com.example.metaforge.presentation.components.ScreenHead
import com.example.metaforge.presentation.components.Segments
import com.example.metaforge.presentation.components.Spot
import com.example.metaforge.presentation.components.TipShape
import com.example.metaforge.presentation.components.isOnItsSide
import com.example.metaforge.presentation.components.tourSpot
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped
import org.koin.compose.viewmodel.koinViewModel

/** The page before a draft: rank, party, side, own places and lanes. */
@Composable
fun DraftSetupScreen(onNavigateBack: () -> Unit, onStarted: () -> Unit, viewModel: DraftSetupViewModel = koinViewModel()) {
    val plan by viewModel.plan.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(MFColors.Ink).windowInsetsPadding(WindowInsets.safeDrawing)) {
        plan?.let {
            SetupPage(
                "New draft", it, viewModel::change, onNavigateBack,
                button = "Start the draft", onButton = { viewModel.start(onStarted) }, isAble = it.isReady, note = it.missing
            )
        }
    }
}

/** What keeps the draft from starting, null when nothing does. */
private val DraftPlan.missing: String?
    get() = (party.size - seats.size).let { open ->
        when {
            open <= 0 -> null
            party == Party.SOLO -> "Choose your pick first"
            open == party.size -> "Choose your $open picks first"
            else -> if (open == 1) "Choose 1 more pick" else "Choose $open more picks"
        }
    }

/** All the questions on one page. The draft shows the same page again when something has to be corrected. */
@Composable
fun SetupPage(
    title: String, plan: DraftPlan, onChange: ((DraftPlan) -> DraftPlan) -> Unit, onBack: () -> Unit,
    button: String, onButton: () -> Unit, isAble: Boolean = true, note: String? = null
) {
    OnStroke { stroke -> if (stroke == Stroke.Enter && isAble) onButton(); true }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isWide = isOnItsSide
        val gap = if (isWide && maxHeight < 440.dp) 11.dp else 20.dp
        Grown(if (isWide) 940.dp else maxWidth, 470.dp) {
            val match: @Composable () -> Unit = {
                Column(Modifier.tourSpot(Spot.MATCH), verticalArrangement = Arrangement.spacedBy(gap)) {
                    Part("Rank", "${plan.banCount} bans per team") {
                        Segments(DraftPlan.Ranks, DraftPlan.Ranks.indexOf(plan.rank), { i -> onChange { it.withRank(DraftPlan.Ranks[i]) } })
                    }
                    Part("Playing as") {
                        Segments(Party.entries.map { it.label }, plan.party.ordinal, { i -> onChange { it.withParty(Party.entries[i]) } })
                    }
                    Part("Your team") { Sides(plan.isFirstPick) { isFirst -> onChange { it.copy(isFirstPick = isFirst) } } }
                }
            }
            val own: @Composable () -> Unit = {
                val isAlone = plan.party == Party.SOLO
                val isSquad = plan.party == Party.SQUAD
                Part(if (isAlone) "Your pick" else "Your picks", if (isAlone) "counted from the top" else if (isSquad) "all five" else "${plan.seats.size} of ${plan.party.size}") {
                    Box(Modifier.tourSpot(Spot.OWN_PICK)) { Picks(plan) { seat -> onChange { it.withSeat(seat) } } }
                }
                Part(
                    if (isAlone) "Your lane" else "Your lanes",
                    if (isSquad) "all five" else if (isAlone || plan.lanes.isEmpty()) null else "${plan.lanes.size} of ${plan.party.size}"
                ) { Lanes(plan) { lane -> onChange { it.withLane(lane) } } }
            }
            val start: @Composable (Modifier) -> Unit = { modifier ->
                // As high without the note as with it, or it would move under the finger.
                MainButton(button, onButton, modifier.heightIn(min = 70.dp), enabled = isAble, note = note)
            }
            if (isWide) Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 12.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.widthIn(max = 1000.dp)) { ScreenHead(title, onBack) }
                Row(Modifier.widthIn(max = 1000.dp).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    Box(Modifier.weight(1f)) { match() }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(gap)) { own(); start(Modifier.padding(top = 6.dp)) }
                }
            } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                ScreenHead(title, onBack)
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).widthIn(max = 520.dp).padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(gap)
                ) { match(); own() }
                start(Modifier.widthIn(max = 520.dp).padding(horizontal = 16.dp).padding(top = 6.dp, bottom = 14.dp))
            }
        }
    }
}

@Composable
private fun Part(title: String, note: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        PartHead(title, note = note)
        content()
    }
}

/** Blue and red as two plates that lie against each other. The draft keeps the colour. */
@Composable
private fun Sides(isFirst: Boolean, onChoose: (Boolean) -> Unit) {
    val high = 62.dp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val tip = TipShape.tip(high)
        // Both plates are as wide as half the row, plus half of the slant they share.
        val wide = (maxWidth - 3.dp + tip) / 2
        Box(Modifier.fillMaxWidth().height(high).selectableGroup()) {
            Side("Blue", "picks first", isFirst, MFColors.OwnTurn, Modifier.width(wide).clip(TipShape()), 16.dp) { onChoose(true) }
            Side("Red", "picks second", !isFirst, MFColors.EnemyTurn, Modifier.width(wide).align(Alignment.TopEnd).clip(TipShape(left = true)), tip + 12.dp) { onChoose(false) }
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
        Text(name, style = MFType.head(23.sp.capped()), color = if (chosen) MFColors.OnSide else MFColors.Text)
        Text(order, style = MFType.text(14.sp.capped()), color = if (chosen) MFColors.OnSide else MFColors.Dim)
    }
}

private fun nth(number: Int) = "$number" + when (number) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }

/** The five players of the own team, and when each of them has the turn. */
@Composable
private fun Picks(plan: DraftPlan, onSeat: (Int) -> Unit) {
    val order = DraftState(isUserFirstPick = plan.isFirstPick)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(5) { seat ->
            val turn = nth(order.turnOf(Pick(true, seat)))
            ChoicePlate(
                seat in plan.seats, { onSeat(seat) },
                Modifier.weight(1f).height(70.dp).semantics { contentDescription = "Player ${seat + 1}, picks $turn of 10" },
                enabled = plan.party != Party.SQUAD, role = if (plan.party == Party.SOLO) Role.RadioButton else Role.Checkbox
            ) { ink ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${seat + 1}", style = MFType.head(29.sp.capped()), color = ink)
                    Text("$turn of 10", style = MFType.narrow(13.sp.capped()), color = ink, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun Lanes(plan: DraftPlan, onLane: (HeroLane?) -> Unit) {
    val isSquad = plan.party == Party.SQUAD
    val role = if (plan.party == Party.SOLO) Role.RadioButton else Role.Checkbox
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        if (!isSquad) ChoicePlate(plan.lanes.isEmpty(), { onLane(null) }, Modifier.weight(0.8f).height(64.dp)) { ink ->
            Text("Any", style = MFType.strong(14.sp.capped()), color = ink, maxLines = 1)
        }
        HeroLane.InDraft.forEach { lane ->
            ChoicePlate(isSquad || lane in plan.lanes, { onLane(lane) }, Modifier.weight(1f).height(64.dp), enabled = !isSquad, role = role) { ink ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LaneGlyph(lane, ink, size = 23.dp)
                    Text(lane.shortName, style = MFType.strong(13.5.sp.capped()), color = ink, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
