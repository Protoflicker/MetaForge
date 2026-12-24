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
import com.example.metaforge.presentation.components.HeroPicture
import com.example.metaforge.presentation.components.LaneGlyph
import com.example.metaforge.presentation.components.SideShape
import com.example.metaforge.presentation.components.pressScale
import com.example.metaforge.presentation.screens.draft_arena.DraftActions
import com.example.metaforge.presentation.screens.draft_arena.DraftUiState
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped

/** The five cards of a team, from the first player to the last. */
@Composable
fun Team(state: DraftUiState.Ready, isAlly: Boolean, on: DraftActions, onLane: () -> Unit, cardMax: Dp, modifier: Modifier) {
    Column(modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(5) { Card(Pick(isAlly, it), state, on, onLane, Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = cardMax).fillMaxHeight()) }
    }
}

@Composable
private fun Card(place: Pick, state: DraftUiState.Ready, on: DraftActions, onLane: () -> Unit, modifier: Modifier) {
    val isAlly = place.isAlly
    val board = state.board
    val hero = board.heroAt(place)
    val isTarget = place == state.target
    val preview = state.preview?.hero?.takeIf { isTarget }
    val isOwn = isAlly && place.index == state.plan.seat
    val shape = SideShape(isLeft = isAlly)
    val who = if (isOwn) "You" else if (isAlly) "Player ${place.index + 1}" else "Enemy ${place.index + 1}"
    val name = preview?.name ?: hero?.name
    val ground = when {
        isTarget -> if (isAlly) MFColors.Blue else MFColors.Red
        place in state.lit -> if (isAlly) MFColors.TeamTurn else MFColors.EnemyTurn
        else -> if (isAlly) MFColors.Plate else MFColors.RedPlate
    }
    val ink = if (place in state.lit) MFColors.OnSide else MFColors.Text
    val picture = preview?.portraitUrl ?: hero?.let { state.heroes[it.id]?.portraitUrl ?: it.imageUrl }
    val what = when {
        preview != null -> "${preview.name}, not confirmed"
        hero != null -> hero.name
        isTarget -> "next"
        place in board.passed -> "left out"
        else -> "empty"
    }
    Box(modifier) {
        BoxWithConstraints(
            Modifier.fillMaxSize().clip(shape).background(Brush.horizontalGradient(if (isAlly) listOf(ground, ground.copy(alpha = 0.55f)) else listOf(ground.copy(alpha = 0.55f), ground)))
                .pressScale(pressedScale = 1f) { on.touch(place) }
                .clearAndSetSemantics {
                    contentDescription = "${if (isAlly) "Your team" else "Enemy"} ${place.index + 1}: $what${if (isOwn) ", you" else ""}"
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
        // The own card has the sign of the lane; as long as nobody said which one it is, each of them asks.
        if (isOwn) Tile(Modifier.align(Alignment.TopEnd).padding(end = 6.dp), "Your lane: ${state.plan.lane?.displayName ?: "any"}, change", onLane) {
            val lane = state.plan.lane
            if (lane != null) LaneGlyph(lane, MFColors.GoldOnSide, size = 20.dp) else Text("Lane", style = MFType.strong(12.sp.capped()), color = MFColors.GoldOnSide, maxLines = 1)
        } else if (isAlly && state.plan.seat == null && !state.isOver) Tile(Modifier.align(Alignment.TopEnd).padding(end = 6.dp), "Player ${place.index + 1} is me", { on.saySeat(place.index) }) {
            Text("You?", style = MFType.strong(12.sp.capped()), color = MFColors.OnSide, maxLines = 1)
        }
    }
}

/** A small plate on a card. One can hit it on a square of 48 dp. */
@Composable
private fun Tile(modifier: Modifier, label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(modifier.size(48.dp).pressScale(onClick = onClick).clearAndSetSemantics {
        contentDescription = label
        role = Role.Button
        onClick { onClick(); true }
    }, contentAlignment = Alignment.TopCenter) {
        Box(Modifier.padding(top = 4.dp).size(38.dp, 26.dp).background(MFColors.Shade), contentAlignment = Alignment.Center) { content() }
    }
}
