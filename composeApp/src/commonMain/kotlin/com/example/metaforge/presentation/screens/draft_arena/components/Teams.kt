package com.example.metaforge.presentation.screens.draft_arena.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.domain.model.DraftPlace.Pick
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.Party
import com.example.metaforge.presentation.components.HeroPicture
import com.example.metaforge.presentation.components.LaneGlyph
import com.example.metaforge.presentation.components.SideShape
import com.example.metaforge.presentation.components.Spot
import com.example.metaforge.presentation.components.pressScale
import com.example.metaforge.presentation.components.tourSpot
import com.example.metaforge.presentation.screens.draft_arena.DraftActions
import com.example.metaforge.presentation.screens.draft_arena.DraftUiState
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped

/** The five cards of a team, from the first player to the last. */
@Composable
fun Team(state: DraftUiState.Ready, isAlly: Boolean, on: DraftActions, cardMax: Dp, modifier: Modifier) {
    Column((if (isAlly) modifier else modifier.tourSpot(Spot.ENEMY)).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(5) { Card(Pick(isAlly, it), state, on, Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = cardMax).fillMaxHeight()) }
    }
}

@Composable
private fun Card(place: Pick, state: DraftUiState.Ready, on: DraftActions, modifier: Modifier) {
    val isAlly = place.isAlly
    val board = state.board
    val hero = board.heroAt(place)
    val isTarget = place == state.target
    val preview = state.preview?.hero?.takeIf { isTarget }
    val isOwn = state.plan.isOwn(place)
    val shape = SideShape(isLeft = isAlly)
    val who = if (isAlly) "Player ${place.index + 1}" else "Enemy ${place.index + 1}"
    val name = preview?.name ?: hero?.name
    val ground = state.colors(isAlly).let { if (isTarget) it.due else if (place in state.lit) it.lit else it.idle }
    val ink = if (place in state.lit) MFColors.OnSide else MFColors.Text
    val picture = preview?.portraitUrl ?: hero?.let { state.heroes[it.id]?.portraitUrl ?: it.imageUrl }
    val what = when {
        preview != null -> "${preview.name}, not confirmed"
        hero != null -> hero.name
        isTarget -> "next"
        place in board.passed -> "left out"
        else -> "empty"
    }
    Box(if (isTarget) modifier.tourSpot(Spot.NEXT_PLACE) else modifier) {
        BoxWithConstraints(
            Modifier.fillMaxSize().clip(shape).background(Brush.horizontalGradient(if (isAlly) listOf(ground, ground.copy(alpha = 0.55f)) else listOf(ground.copy(alpha = 0.55f), ground)))
                .pressScale(pressedScale = 1f) { on.touch(place) }
                .clearAndSetSemantics {
                    contentDescription = "${if (isAlly) "Your team" else "Enemy"} ${place.index + 1}: $what${if (isOwn) ", yours" else ""}"
                    role = Role.Button
                    selected = isTarget
                    onClick { on.touch(place); true }
                }
        ) {
            if (picture != null) HeroPicture(picture, name.orEmpty(), Modifier.fillMaxSize().alpha(if (preview != null) 0.62f else 1f), focus = 0.2f)
            // The name lies on the lower edge, like in the game.
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, if (picture != null) MFColors.Shade else Color.Transparent)))
                    .padding(horizontal = 8.dp).padding(top = if (picture != null) 10.dp else 0.dp, bottom = 2.dp),
                contentAlignment = if (isAlly) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                Text(
                    name ?: if (place in board.passed) "$who ?" else who, style = MFType.strong((if (this@BoxWithConstraints.maxHeight > 90.dp) 17.sp else 14.sp).capped()),
                    color = if (isOwn) (if (place in state.lit || picture != null) MFColors.GoldOnSide else MFColors.GoldText) else if (picture != null) MFColors.OnSide else ink,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (isTarget) Box(Modifier.fillMaxSize().border(3.dp, MFColors.Text, shape))
        }
        if (isOwn) Own(state.plan, Modifier.align(Alignment.TopEnd).padding(top = 5.dp, end = 8.dp))
    }
}

/** Marks the cards of the player and their friends, with the lane when there is only one. */
@Composable
private fun Own(plan: DraftPlan, modifier: Modifier) {
    Row(
        modifier.background(MFColors.Gold).padding(horizontal = 6.dp, vertical = 2.dp).clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        plan.lanes.singleOrNull()?.takeIf { plan.party == Party.SOLO }?.let { LaneGlyph(it, MFColors.OnTier, size = 15.dp) }
        Text(if (plan.party == Party.SOLO) "You" else plan.party.label, style = MFType.strong(12.5.sp.capped()), color = MFColors.OnTier, maxLines = 1, softWrap = false)
    }
}
