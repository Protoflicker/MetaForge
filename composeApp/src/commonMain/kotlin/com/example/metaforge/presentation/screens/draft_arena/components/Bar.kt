package com.example.metaforge.presentation.screens.draft_arena.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.domain.model.DraftPlace.Ban
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.presentation.components.ChoicePlate
import com.example.metaforge.presentation.components.FittingText
import com.example.metaforge.presentation.components.LaneGlyph
import com.example.metaforge.presentation.components.Signs
import com.example.metaforge.presentation.components.Tool
import com.example.metaforge.presentation.components.pressScale
import com.example.metaforge.presentation.screens.draft_arena.DraftActions
import com.example.metaforge.presentation.screens.draft_arena.DraftUiState
import com.example.metaforge.presentation.screens.draft_arena.Way
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped

/** Back and undo at the left, the hero in question, the large button in the middle, the rank at the right. */
@Composable
fun Bar(state: DraftUiState.Ready, on: DraftActions, onBack: () -> Unit, onAbout: (Int) -> Unit, onRank: () -> Unit, isNarrow: Boolean) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        val isWide = maxWidth >= 1000.dp
        val gap = Arrangement.spacedBy(if (isWide) 10.dp else 5.dp)
        val tools: @Composable () -> Unit = {
            Tool(Signs.Back, "Home", onBack)
            Tool(Signs.Undo, "Undo", on::undo, enabled = state.canUndo)
        }
        val rest: @Composable () -> Unit = {
            Box(Modifier.width(if (isNarrow) 72.dp else 78.dp)) { state.way?.let { Small(it.label, it == Way.CLEAR, on::goOn) } }
        }
        if (isNarrow) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (state.preview != null) About(state, onAbout, Modifier.fillMaxWidth().padding(horizontal = 6.dp))
            Row(horizontalArrangement = gap, verticalAlignment = Alignment.CenterVertically) {
                tools(); Main(state, on, Modifier.weight(1f)); if (state.way != null) rest(); Rank(state, onRank, Modifier.width(72.dp))
            }
        } else {
            // The large button stands in the middle of the screen, whatever is beside it.
            val main = (maxWidth * 0.2f).coerceIn(132.dp, 280.dp)
            Row(horizontalArrangement = gap, verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = gap, verticalAlignment = Alignment.CenterVertically) { tools(); About(state, onAbout, Modifier.weight(1f)) }
                Main(state, on, Modifier.width(main))
                Row(Modifier.weight(1f), horizontalArrangement = gap, verticalAlignment = Alignment.CenterVertically) { rest(); Spacer(Modifier.weight(1f)); Rank(state, onRank, Modifier.width(if (isWide) 130.dp else 84.dp)) }
            }
        }
    }
}

/** Red for a ban, gold for everything else, as in the game. */
@Composable
private fun Main(state: DraftUiState.Ready, on: DraftActions, modifier: Modifier) {
    val isBan = state.target is Ban
    val isReady = state.isOver || state.preview != null
    val word = if (state.isOver) "New draft" else if (isBan) "Ban" else "Confirm"
    val onClick = if (state.isOver) on::startNew else on::confirm
    BoxWithConstraints(
        modifier.height(50.dp).pressScale(enabled = isReady, pressedScale = 0.97f, onClick = onClick)
            .background(if (!isReady) MFColors.Plate else if (isBan) MFColors.EnemyTurn else MFColors.Gold)
            .then(if (isReady) Modifier else Modifier.border(1.5.dp, MFColors.Edge)),
        contentAlignment = Alignment.Center
    ) { FittingText(word, MFType.head(26.sp.capped(1.15f)), maxWidth - 12.dp, color = if (!isReady) MFColors.Dim else if (isBan) MFColors.OnSide else MFColors.OnTier) }
}

@Composable
private fun Small(word: String, isRed: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(50.dp).pressScale(onClick = onClick).background(MFColors.Plate).semantics(mergeDescendants = true) { },
        contentAlignment = Alignment.Center
    ) { Text(word, style = MFType.strong(14.5.sp.capped(1.1f)), color = if (isRed) MFColors.RedText else MFColors.Text, maxLines = 1, softWrap = false) }
}

/** The one thing worth knowing about the hero before it is confirmed. A tap opens its page. */
@Composable
private fun About(state: DraftUiState.Ready, onAbout: (Int) -> Unit, modifier: Modifier) {
    val (hero, reason, warning) = state.preview ?: return Spacer(modifier)
    Column(
        modifier.heightIn(min = 50.dp).pressScale(pressedScale = 0.98f, label = "Open ${hero.name}") { onAbout(hero.id) }.background(MFColors.Plate)
            .semantics(mergeDescendants = true) { }.padding(horizontal = 10.dp, vertical = 3.dp),
        verticalArrangement = Arrangement.Center
    ) {
        val style = MFType.narrow(14.sp.capped(1.1f))
        Text(reason, style = style, color = MFColors.Text, maxLines = if (warning == null) 2 else 1, overflow = TextOverflow.Ellipsis)
        if (warning != null) Text(warning, style = style, color = MFColors.RedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Rank(state: DraftUiState.Ready, onClick: () -> Unit, modifier: Modifier) {
    Column(
        modifier.height(50.dp).pressScale(onClick = onClick).clearAndSetSemantics {
            contentDescription = "Rank: ${state.plan.rank}, change"
            role = Role.Button
            onClick { onClick(); true }
        },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Text(state.plan.rank, style = MFType.strong(15.sp.capped(1.1f)), color = MFColors.GoldText, maxLines = 1)
        Text("${state.board.banCountPerSide * 2} bans", style = MFType.text(13.sp.capped(1.1f)), color = MFColors.Dim, maxLines = 1)
    }
}

/** Opens above the rank in the corner. */
@Composable
fun RankPanel(rank: String, onRank: (String) -> Unit, modifier: Modifier) {
    Column(modifier.width(190.dp).background(MFColors.Ink).border(2.dp, MFColors.Edge).padding(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        DraftPlan.Ranks.forEach { one ->
            ChoicePlate(one == rank, { onRank(one) }, Modifier.fillMaxWidth().height(48.dp)) { ink ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(one, style = MFType.strong(16.sp.capped()), color = ink, modifier = Modifier.weight(1f))
                    Text("${DraftPlan.bansIn(one) * 2} bans", style = MFType.text(14.sp.capped()), color = ink)
                }
            }
        }
    }
}

/** Opens beside the own card. */
@Composable
fun LanePanel(lane: HeroLane?, onLane: (HeroLane?) -> Unit, onNotMe: () -> Unit, modifier: Modifier) {
    Column(modifier.widthIn(max = 420.dp).background(MFColors.Ink).border(2.dp, MFColors.Edge).padding(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(listOf(HeroLane.EXP_LANE, HeroLane.GOLD_LANE, HeroLane.MID_LANE), listOf(HeroLane.ROAM, HeroLane.JUNGLE, null)).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                line.forEach { one ->
                    ChoicePlate(one == lane, { onLane(one) }, Modifier.weight(1f).height(54.dp)) { ink ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (one != null) LaneGlyph(one, ink, size = 19.dp)
                            Text(one?.shortName ?: "Any lane", style = MFType.strong(14.5.sp.capped()), color = ink, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
        Small("This card is not me", false, onNotMe)
    }
}
