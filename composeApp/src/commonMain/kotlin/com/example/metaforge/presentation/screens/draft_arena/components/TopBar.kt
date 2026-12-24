package com.example.metaforge.presentation.screens.draft_arena.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.domain.model.DraftPlace.Ban
import com.example.metaforge.presentation.components.FittingText
import com.example.metaforge.presentation.components.HeroPicture
import com.example.metaforge.presentation.components.Look
import com.example.metaforge.presentation.components.SideShape
import com.example.metaforge.presentation.components.SignIcon
import com.example.metaforge.presentation.components.Signs
import com.example.metaforge.presentation.components.pressScale
import com.example.metaforge.presentation.screens.draft_arena.DraftActions
import com.example.metaforge.presentation.screens.draft_arena.DraftUiState
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped

/** The bans of both teams in the corners, and between them what happens now. */
@Composable
fun TopBar(state: DraftUiState.Ready, on: DraftActions, isNarrow: Boolean) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val count = state.board.banCountPerSide
        val cell = if (isNarrow) minOf(48.dp, (maxWidth - 26.dp) / 10) else (maxWidth * 0.055f).coerceIn(35.dp, 62.dp)
        val high = cell.coerceAtLeast(48.dp)
        val first: @Composable (Boolean) -> Unit = { First(state, it, on) }
        if (isNarrow) Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                first(true)
                Phase(state, this@BoxWithConstraints.maxWidth - 96.dp, Modifier.weight(1f))
                first(false)
            }
            Row { Bans(state, true, count, cell, high, on); Spacer(Modifier.weight(1f)); Bans(state, false, count, cell, high, on) }
        } else Row(verticalAlignment = Alignment.CenterVertically) {
            Bans(state, true, count, cell, high, on)
            first(true)
            Phase(state, this@BoxWithConstraints.maxWidth - (cell * count + 16.dp + 48.dp) * 2, Modifier.weight(1f))
            first(false)
            Bans(state, false, count, cell, high, on)
        }
    }
}

@Composable
private fun Phase(state: DraftUiState.Ready, room: Dp, modifier: Modifier) {
    val isWide = room > 400.dp
    Column(modifier.semantics(mergeDescendants = true) { heading(); liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally) {
        FittingText(state.phase, MFType.head((if (isWide) 27.sp else 21.sp).capped()), room)
        if (state.whose.isNotEmpty()) FittingText(state.whose, MFType.strong((if (isWide) 17.sp else 14.5.sp).capped()), room, color = MFColors.GoldText)
    }
}

/** "1st" stands at the team that picks first. Until somebody has picked, a tap on the other one changes that. */
@Composable
private fun First(state: DraftUiState.Ready, isAlly: Boolean, on: DraftActions) {
    val isFirst = state.plan.isFirstPick == isAlly
    val isOpen = state.board.picked.isEmpty()
    val team = if (isAlly) "Your team" else "The enemy"
    Box(
        Modifier.size(48.dp).pressScale(enabled = isOpen && !isFirst) { on.sayFirst(isAlly) }.clearAndSetSemantics {
            contentDescription = if (isFirst) "$team picks first" else if (isOpen) "$team picks second, change" else "$team picks second"
            if (isOpen && !isFirst) { role = Role.Button; onClick { on.sayFirst(isAlly); true } }
        },
        contentAlignment = Alignment.Center
    ) {
        if (isFirst || isOpen) Box(
            Modifier.size(38.dp, 28.dp).then(if (isFirst) Modifier.background(if (isAlly) MFColors.OwnTurn else MFColors.EnemyTurn) else Modifier.border(1.5.dp, MFColors.Edge)),
            contentAlignment = Alignment.Center
        ) { Text(if (isFirst) "1st" else "2nd", style = MFType.strong(14.sp.capped()), color = if (isFirst) MFColors.OnSide else MFColors.Dim, maxLines = 1) }
    }
}

/** The own bans begin at the left end of the screen, the enemy's at the right one. */
@Composable
private fun Bans(state: DraftUiState.Ready, isAlly: Boolean, count: Int, cell: Dp, high: Dp, on: DraftActions) {
    Row(
        Modifier.clip(SideShape(isLeft = isAlly)).background(if (isAlly) MFColors.TeamTurn else MFColors.EnemyTurn)
            .padding(start = if (isAlly) 2.dp else 10.dp, end = if (isAlly) 10.dp else 2.dp)
    ) {
        val places = List(count) { Ban(isAlly, it) }
        (if (isAlly) places else places.reversed()).forEach { place -> BanCell(place, state, Modifier.size(cell, high), cell) { on.touch(place) } }
    }
}

@Composable
private fun BanCell(place: Ban, state: DraftUiState.Ready, modifier: Modifier, cell: Dp, onTouch: () -> Unit) {
    val hero = state.board.heroAt(place)
    val isTarget = place == state.target
    val preview = state.preview?.hero?.takeIf { isTarget }
    val picture = preview?.portraitUrl ?: hero?.let { state.heroes[it.id]?.portraitUrl ?: it.imageUrl }
    val name = preview?.name ?: hero?.name
    Box(
        modifier.pressScale(onClick = onTouch).clearAndSetSemantics {
            contentDescription = "${if (place.isAlly) "Your" else "Enemy"} ban ${place.index + 1}: ${name ?: if (isTarget) "next" else "empty"}${if (preview != null) ", not confirmed" else ""}"
            role = Role.Button
            selected = isTarget
            onClick { onTouch(); true }
        },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(cell - 5.dp).clip(CircleShape).background(MFColors.Shade), contentAlignment = Alignment.Center) {
            if (picture != null) HeroPicture(picture, name.orEmpty(), Modifier.fillMaxSize().alpha(if (preview != null) 0.7f else 1f), look = if (preview != null) Look.IN_PLAY else Look.BANNED)
            else Text("?", style = MFType.strong(17.sp.capped()), color = if (isTarget) MFColors.OnSide else MFColors.OnSide.copy(alpha = 0.5f))
            Box(Modifier.fillMaxSize().border(if (isTarget) 3.dp else 1.5.dp, if (isTarget) MFColors.Gold else MFColors.OnSide.copy(alpha = 0.35f), CircleShape))
        }
        if (hero != null && preview == null) Box(Modifier.align(Alignment.BottomEnd).padding(bottom = (cell.coerceAtLeast(48.dp) - cell) / 2).size(15.dp).background(MFColors.EnemyTurn, CircleShape), contentAlignment = Alignment.Center) {
            SignIcon(Signs.Ban, MFColors.OnSide, Modifier.size(12.dp))
        }
    }
}
