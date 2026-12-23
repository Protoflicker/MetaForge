package com.example.metaforge.presentation.screens.draft_arena.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.presentation.components.CutShape
import com.example.metaforge.presentation.components.EmptyCut
import com.example.metaforge.presentation.components.HeroCut
import com.example.metaforge.presentation.components.HeroPicture
import com.example.metaforge.presentation.components.Look
import com.example.metaforge.presentation.components.SLANT
import com.example.metaforge.presentation.components.SignIcon
import com.example.metaforge.presentation.components.Signs
import com.example.metaforge.presentation.components.TipShape
import com.example.metaforge.presentation.components.pressScale
import com.example.metaforge.presentation.screens.draft_arena.DraftSlot
import com.example.metaforge.presentation.screens.draft_arena.DraftUiState
import com.example.metaforge.presentation.screens.draft_arena.heroAt
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped

private val Gap = 5.dp

/**
 * Two rows that interlock along the cut: the own team above, the enemy below. While the teams
 * ban, the rows are the bans; after that they are the picks, with the bans as strips along the edges.
 */
@Composable
fun Board(state: DraftUiState.Ready, onTouch: (DraftSlot) -> Unit, onGoToPicks: () -> Unit, modifier: Modifier = Modifier) {
    val draft = state.draftState
    BoxWithConstraints(modifier) {
        val full = maxWidth
        if (!draft.isBanPhaseComplete) {
            val wide = (full - Gap * (draft.banCountPerSide - 1)) / draft.banCountPerSide
            Column {
                Rows(wide, high = (full - Gap * 4) / 5 * 1.4f) { isAlly, i, cell ->
                    if (i < draft.banCountPerSide) Cell(DraftSlot(isBan = true, isAlly = isAlly, index = i), state, onTouch, cell)
                }
                Spacer(Modifier.height(8.dp))
                GoToPicks(onGoToPicks)
            }
        } else {
            val wide = (full - Gap * 4) / 5
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Bans(state, isAlly = true, onTouch)
                Rows(wide, high = wide * 1.5f) { isAlly, i, cell -> Cell(DraftSlot(isBan = false, isAlly = isAlly, index = i), state, onTouch, cell) }
                Bans(state, isAlly = false, onTouch)
            }
        }
    }
}

@Composable
private fun Rows(wide: Dp, high: Dp, cell: @Composable (isAlly: Boolean, index: Int, Modifier) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Gap - wide * SLANT)) {
        listOf(true, false).forEach { isAlly ->
            Row(horizontalArrangement = Arrangement.spacedBy(Gap)) {
                repeat(5) { cell(isAlly, it, Modifier.width(wide).height(high)) }
            }
        }
    }
}

@Composable
private fun Cell(slot: DraftSlot, state: DraftUiState.Ready, onTouch: (DraftSlot) -> Unit, modifier: Modifier) {
    val draft = state.draftState
    val hero = draft.heroAt(slot)
    val isTarget = slot == state.target
    val isOpen = hero == null && if (slot.isBan) draft.canBan(slot.index, slot.isAlly) else (slot.isAlly to slot.index) in draft.openPickSlots()
    val isOwn = !slot.isBan && slot.isAlly && slot.index in state.ownSlots
    val top = !slot.isAlly
    val shape = CutShape(top)
    val number = if (slot.isBan) slot.index + 1 else draft.pickOrder(slot.index, slot.isAlly)
    Box(
        modifier.clip(shape)
            .pressScale(enabled = hero != null || isOpen, pressedScale = 1f) { onTouch(slot) }
            .clearAndSetSemantics {
                val team = if (slot.isAlly) "Your team" else "Enemy"
                val what = if (slot.isBan) "ban" else "pick"
                contentDescription = "$team, $what $number, ${hero?.name ?: if (isTarget) "next" else if (isOpen) "open" else "later"}${if (isOwn) ", yours" else ""}"
                role = Role.Button
                selected = slot == state.selected || (hero == null && isTarget)
                if (hero != null || isOpen) onClick { onTouch(slot); true } else disabled()
            }
    ) {
        if (hero != null) {
            val known = state.heroes[hero.id]
            HeroCut(
                known?.portraitUrl ?: hero.imageUrl, hero.name, Modifier.fillMaxSize(), tier = known?.tier?.takeIf { known.isRated }, top = top,
                focus = if (top) 0.22f else 0.08f, look = if (slot.isBan) Look.BANNED else Look.IN_PLAY
            )
        } else {
            val ground by animateColorAsState(when {
                isTarget -> if (slot.isAlly) MFColors.Blue else MFColors.Red
                slot.isAlly -> MFColors.Plate
                else -> MFColors.RedPlate
            })
            EmptyCut(ground, Modifier.fillMaxSize(), top) { Words(slot, isTarget, isOpen, isOwn, state.isSquad, number) }
        }
        if (hero != null && slot == state.selected) Box(Modifier.fillMaxSize().border(4.dp, MFColors.Text, shape))
    }
}

/** What an empty place says: whose turn it is, or its number in the order of all ten picks. */
@Composable
private fun Words(slot: DraftSlot, isTarget: Boolean, isOpen: Boolean, isOwn: Boolean, isSquad: Boolean, number: Int) {
    val ink = if (isTarget) MFColors.OnSide else if (isOpen || isOwn) MFColors.Text else MFColors.Dim
    when {
        slot.isBan -> if (isTarget) Text("Ban", style = MFType.strong(15.sp.capped()), color = ink) else SignIcon(Signs.Ban, MFColors.Edge)
        isOpen -> Text(
            if (isOwn && !isSquad) "Your\npick" else "Pick", style = MFType.strong(15.sp.capped()), color = ink, textAlign = TextAlign.Center
        )
        else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$number", style = MFType.head(24.sp.capped()), color = ink)
            if (isOwn && !isSquad) Text("you", style = MFType.strong(14.sp.capped()), color = MFColors.Blue)
        }
    }
}

/** The bans of one team as a strip. */
@Composable
private fun Bans(state: DraftUiState.Ready, isAlly: Boolean, onTouch: (DraftSlot) -> Unit) {
    val draft = state.draftState
    Row(horizontalArrangement = Arrangement.spacedBy(Gap)) {
        repeat(draft.banCountPerSide) { i ->
            val slot = DraftSlot(isBan = true, isAlly = isAlly, index = i)
            val hero = draft.heroAt(slot)
            Box(
                Modifier.weight(1f).height(30.dp).background(MFColors.Plate).pressScale(pressedScale = 1f) { onTouch(slot) }
                    .clearAndSetSemantics {
                        contentDescription = "${if (isAlly) "Your team" else "Enemy"}, ban ${i + 1}, ${hero?.name ?: "none"}"
                        role = Role.Button
                        onClick { onTouch(slot); true }
                    }
            ) {
                if (hero != null) HeroPicture(state.heroes[hero.id]?.portraitUrl ?: hero.imageUrl, hero.name, Modifier.fillMaxSize(), focus = 0.2f, look = Look.BANNED)
                if (hero != null && slot == state.selected) Box(Modifier.fillMaxSize().border(3.dp, MFColors.Text))
            }
        }
    }
}

/** Players let bans run out. */
@Composable
private fun GoToPicks(onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().pressScale(pressedScale = 0.98f, onClick = onClick).background(MFColors.Plate, TipShape()).heightIn(min = 48.dp).padding(start = 16.dp, end = 40.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text("Go to the picks", style = MFType.strong(15.sp), color = MFColors.Text)
    }
}
