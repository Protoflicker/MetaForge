package com.example.metaforge.presentation.screens.draft_arena.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.core.util.BackHandler
import com.example.metaforge.core.util.ordinal
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.presentation.components.ChoicePlate
import com.example.metaforge.presentation.components.CommonButton
import com.example.metaforge.presentation.components.LaneGlyph
import com.example.metaforge.presentation.components.MainButton
import com.example.metaforge.presentation.components.PartHead
import com.example.metaforge.presentation.components.ScreenHead
import com.example.metaforge.presentation.components.Segments
import com.example.metaforge.presentation.components.isOnItsSide
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped

private val Parties = listOf(1 to "Solo", 2 to "Duo", 3 to "Trio", DraftPlan.SQUAD to "Squad")

/** Everything a draft goes by besides the heroes. It can be changed at any time, and the board stays as it is. */
@Composable
fun SetupPanel(plan: DraftPlan, isBoardEmpty: Boolean, onChange: ((DraftPlan) -> DraftPlan) -> Unit, onStartOver: () -> Unit, onClose: () -> Unit) {
    BackHandler { onClose() }
    val several = plan.partySize > 1
    val match: @Composable () -> Unit = {
        Part("Your rank", "${plan.banCount * 2} bans in all") {
            Segments(DraftPlan.Ranks, DraftPlan.Ranks.indexOf(plan.rank), { i -> onChange { it.withRank(DraftPlan.Ranks[i]) } })
        }
        Part("Who picks first?") {
            Segments(listOf("Your team", "Enemy"), if (plan.isFirstPick) 0 else 1, { i -> onChange { it.copy(isFirstPick = i == 0) } })
        }
        Part("Playing", if (plan.isSquad) "all five picks are yours" else null) {
            Segments(Parties.map { it.second }, Parties.indexOfFirst { it.first == plan.partySize }, { i -> onChange { it.withParty(Parties[i].first) } })
        }
    }
    val own: @Composable () -> Unit = {
        if (!plan.isSquad) {
            Part(if (several) "Your places in the team" else "Your place in the team", if (several) "${plan.picks.size} of ${plan.partySize}" else null) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    (1..5).forEach { place ->
                        ChoicePlate(place in plan.picks, { onChange { it.withPlace(place) } }, Modifier.weight(1f).heightIn(min = 52.dp), role = Role.Checkbox) { ink ->
                            Text(ordinal(place), style = MFType.strong(16.sp.capped()), color = ink)
                        }
                    }
                }
            }
            Part(if (several) "Your lanes" else "Your lane", if (several) "${plan.lanes.size} of ${plan.partySize}" else null) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    HeroLane.OnMap.forEach { lane ->
                        ChoicePlate(lane in plan.lanes, { onChange { it.withLane(lane) } }, Modifier.weight(1f).heightIn(min = 64.dp), role = Role.Checkbox) { ink ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                LaneGlyph(lane, ink, size = 24.dp)
                                Text(lane.shortName, style = MFType.strong(14.sp.capped()), color = ink, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            CommonButton("Empty the board", onStartOver, Modifier.fillMaxWidth(), enabled = !isBoardEmpty)
            Text("“Undo” brings the heroes back.", style = MFType.text(14.sp), color = MFColors.Dim)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(MFColors.Ink).statusBarsPadding()) {
        val isWide = isOnItsSide
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            ScreenHead("Setup", onClose)
            val page = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 16.dp)
            if (isWide) Row(page, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) { match() }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) { own() }
            } else Column(page.widthIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) { match(); own() }
            MainButton("Back to the draft", onClose, Modifier.widthIn(max = 520.dp).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 12.dp))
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
