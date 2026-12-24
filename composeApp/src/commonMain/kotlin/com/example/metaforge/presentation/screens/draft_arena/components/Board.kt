package com.example.metaforge.presentation.screens.draft_arena.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.core.util.ordinal
import com.example.metaforge.domain.model.DraftPlace
import com.example.metaforge.domain.model.DraftPlace.Ban
import com.example.metaforge.domain.model.DraftPlace.Pick
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.presentation.components.ChoicePlate
import com.example.metaforge.presentation.components.CutShape
import com.example.metaforge.presentation.components.EmptyCut
import com.example.metaforge.presentation.components.HeroCut
import com.example.metaforge.presentation.components.HeroPicture
import com.example.metaforge.presentation.components.Look
import com.example.metaforge.presentation.components.SLANT
import com.example.metaforge.presentation.components.SignIcon
import com.example.metaforge.presentation.components.Signs
import com.example.metaforge.presentation.components.pressScale
import com.example.metaforge.presentation.screens.draft_arena.DraftUiState
import com.example.metaforge.presentation.screens.draft_arena.Turn
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped

private val Gap = 5.dp
/** The words at the left of every line. */
private val Label = 58.dp

/** What can be done on the board. */
class BoardActions(
    val onPlace: (DraftPlace) -> Unit,
    val onTeam: (Boolean) -> Unit,
    val onBans: () -> Unit,
    val onRank: (String) -> Unit,
    val onOwnPlace: (Int) -> Unit
)

/**
 * Two rows that interlock along the cut: first the bans of both teams, then the own team above the enemy.
 * During the picks a line above them asks for the own place, and shows the bans once that is known.
 */
@Composable
fun Board(state: DraftUiState.Ready, on: BoardActions, modifier: Modifier = Modifier, isTight: Boolean = false) {
    BoxWithConstraints(modifier) {
        val wide = (maxWidth - Label - Gap * 5) / 5
        val high = (wide * if (isTight) 1.02f else 1.16f).coerceIn(50.dp, 84.dp)
        Column(verticalArrangement = Arrangement.spacedBy(if (isTight) 5.dp else 6.dp)) {
            if (state.showsBans) {
                var choosesRank by remember { mutableStateOf(false) }
                if (choosesRank) Row(Modifier.height(48.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    DraftPlan.Ranks.forEach { rank ->
                        ChoicePlate(rank == state.plan.rank, { on.onRank(rank); choosesRank = false }, Modifier.weight(1f).fillMaxHeight()) { ink ->
                            Text(rank, style = MFType.strong(15.sp.capped()), color = ink)
                        }
                    }
                }
                Bans(state, wide, high, on) { choosesRank = !choosesRank }
            } else {
                Row(Modifier.height(48.dp), horizontalArrangement = Arrangement.spacedBy(Gap)) { TopLine(state, on) }
                Teams(state, wide, high, on)
            }
        }
    }
}

// ── The line above the teams ─────────────────────────────────────────────────

@Composable
private fun RowScope.TopLine(state: DraftUiState.Ready, on: BoardActions) {
    val plan = state.plan
    val bans = state.board.bans
    val asksPlace = plan.isPlaceOpen && state.turn != Turn.OVER
    Row(
        Modifier.then(if (asksPlace) Modifier.width(Label) else Modifier.weight(1f)).fillMaxHeight().pressScale(pressedScale = 0.98f, onClick = on.onBans)
            .background(MFColors.Plate).clearAndSetSemantics {
                contentDescription = "Show the bans, ${bans.size} entered"
                role = Role.Button
                onClick { on.onBans(); true }
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.width(Label), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Bans", style = MFType.strong(14.5.sp.capped()), color = MFColors.Text, maxLines = 1)
            Text("${bans.size}", style = MFType.text(13.sp.capped()), color = MFColors.Dim, maxLines = 1)
        }
        if (!asksPlace) {
            if (bans.isEmpty()) Text("None entered", style = MFType.text(14.sp.capped()), color = MFColors.Dim, modifier = Modifier.padding(start = Gap))
            else Row(Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                bans.forEach { hero ->
                    HeroPicture(state.heroes[hero.id]?.portraitUrl ?: hero.imageUrl, hero.name, Modifier.weight(1f).fillMaxHeight(), focus = 0.2f, look = Look.BANNED)
                }
                // Few bans keep the size they have when all are in.
                if (bans.size < state.board.banPlaces) Spacer(Modifier.weight((state.board.banPlaces - bans.size).toFloat()))
            }
        }
    }
    // Each of the five stands above the place in the team that it means.
    if (asksPlace) (1..5).forEach { place ->
        val isSaid = place in plan.picks
        ChoicePlate(isSaid, { on.onOwnPlace(place) }, Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = "My place is ${ordinal(place)}" }) { ink ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (plan.partySize > 1) "We're" else "I'm", style = MFType.text(13.sp.capped()), color = ink, maxLines = 1)
                Text(ordinal(place), style = MFType.strong(15.sp.capped()), color = ink, maxLines = 1)
            }
        }
    }
}

// ── The two rows ─────────────────────────────────────────────────────────────

@Composable
private fun Bans(state: DraftUiState.Ready, wide: Dp, high: Dp, on: BoardActions, onRank: () -> Unit) {
    val board = state.board
    val places = maxOf(board.banPlaces, board.bans.size)
    val inRow = (places + 1) / 2
    val rise = wide * SLANT
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val each = (maxWidth - Label - Gap * inRow) / inRow
        Row(horizontalArrangement = Arrangement.spacedBy(Gap)) {
            RankPlate(state.plan.rank, onRank, Modifier.width(Label).height(high * 2 + Gap - rise))
            Column(verticalArrangement = Arrangement.spacedBy(Gap - rise)) {
                listOf(false, true).forEach { top ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Gap)) {
                        repeat(inRow) { i ->
                            val index = if (top) i + inRow else i
                            // The wider places of the lower ranks are cut as high as the narrow ones.
                            if (index < places) BanCell(Ban(index), state, on, top, rise / each, Modifier.width(each).height(high)) else Spacer(Modifier.width(each))
                        }
                    }
                }
            }
        }
    }
}

/** The rank says how many bans there are and whose matches the figures are from. */
@Composable
private fun RankPlate(rank: String, onClick: () -> Unit, modifier: Modifier) {
    Column(
        modifier.pressScale(onClick = onClick).background(MFColors.Plate)
            .clearAndSetSemantics { contentDescription = "Rank: $rank, change"; role = Role.Button; onClick { onClick(); true } },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
    ) {
        Text("Rank", style = MFType.text(13.sp.capped()), color = MFColors.Dim)
        Text(rank, style = MFType.strong(14.5.sp.capped()), color = MFColors.Text, maxLines = 1, softWrap = false)
        SignIcon(Signs.Down, MFColors.Dim, Modifier.size(18.dp))
    }
}

@Composable
private fun BanCell(place: Ban, state: DraftUiState.Ready, on: BoardActions, top: Boolean, slant: Float, modifier: Modifier) {
    val hero = state.board.heroAt(place)
    val isTarget = place == state.target
    val shape = CutShape(top, slant = slant)
    Box(
        modifier.clip(shape).pressScale(pressedScale = 1f) { on.onPlace(place) }
            .place("Ban ${place.index + 1}: ${hero?.name ?: if (isTarget) "next" else "empty"}", isTarget) { on.onPlace(place) }
    ) {
        if (hero != null) HeroCut(
            state.heroes[hero.id]?.portraitUrl ?: hero.imageUrl, hero.name, Modifier.fillMaxSize(), top = top, strip = 4.dp,
            focus = if (top) 0.22f else 0.08f, slant = slant, look = Look.BANNED, edge = MFColors.Edge
        ) else {
            val ground by animateColorAsState(if (isTarget) MFColors.Text else MFColors.Plate)
            EmptyCut(ground, Modifier.fillMaxSize(), top, slant) {
                if (isTarget) Text("Next", style = MFType.strong(14.5.sp.capped()), color = MFColors.Ink) else SignIcon(Signs.Ban, MFColors.Edge, Modifier.size(20.dp))
            }
        }
        if (hero != null && isTarget) Box(Modifier.fillMaxSize().border(4.dp, MFColors.Text, shape))
    }
}

@Composable
private fun Teams(state: DraftUiState.Ready, wide: Dp, high: Dp, on: BoardActions) {
    Column(verticalArrangement = Arrangement.spacedBy(Gap - wide * SLANT)) {
        listOf(true, false).forEach { isAlly ->
            Row(horizontalArrangement = Arrangement.spacedBy(Gap)) {
                TeamLabel(state, isAlly, on, Modifier.width(Label).height(high))
                repeat(5) { PickCell(Pick(isAlly, it), state, on, Modifier.width(wide).height(high)) }
            }
        }
    }
}

/** The name of a team. Touching it says that this team picks now. */
@Composable
private fun TeamLabel(state: DraftUiState.Ready, isAlly: Boolean, on: BoardActions, modifier: Modifier) {
    val isOnTurn = (state.target as? Pick)?.isAlly == isAlly
    val name = if (isAlly) "Your team" else "Enemy"
    val ground by animateColorAsState(when {
        !isOnTurn -> if (isAlly) MFColors.Plate else MFColors.RedPlate
        isAlly -> MFColors.OwnTurn
        else -> MFColors.EnemyTurn
    })
    val ink = if (isOnTurn) MFColors.OnSide else MFColors.Text
    val top = !isAlly
    Box(
        modifier.clip(CutShape(top)).pressScale(pressedScale = 1f) { on.onTeam(isAlly) }
            .place(if (isOnTurn) "$name picks now" else "$name, tap when it picks now", isOnTurn) { on.onTeam(isAlly) }
    ) {
        EmptyCut(ground, Modifier.fillMaxSize(), top) {
            Text(if (isAlly) "Your\nteam" else "Enemy", style = MFType.strong(14.sp.capped()).copy(lineHeight = 16.sp.capped()), color = ink, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun PickCell(place: Pick, state: DraftUiState.Ready, on: BoardActions, modifier: Modifier) {
    val board = state.board
    val hero = board.heroAt(place)
    val isTarget = place == state.target
    val isOwn = place.isAlly && !state.plan.isSquad && place.index in state.plan.ownSlots
    val isPassed = hero == null && place in board.passed
    val top = !place.isAlly
    val shape = CutShape(top)
    val what = hero?.name ?: when { isTarget -> "next"; isPassed -> "left out"; else -> "empty" }
    Box(
        modifier.clip(shape).pressScale(pressedScale = 1f) { on.onPlace(place) }
            .place("${if (place.isAlly) "Your team" else "Enemy"} ${place.index + 1}: $what${if (isOwn) ", you" else ""}", isTarget) { on.onPlace(place) }
    ) {
        if (hero != null) HeroCut(
            state.heroes[hero.id]?.portraitUrl ?: hero.imageUrl, hero.name, Modifier.fillMaxSize(), top = top, strip = 4.dp,
            focus = if (top) 0.22f else 0.08f, edge = if (place.isAlly) MFColors.Blue else MFColors.Red
        ) else {
            val ground by animateColorAsState(when {
                isTarget -> if (place.isAlly) MFColors.OwnTurn else MFColors.EnemyTurn
                place.isAlly -> MFColors.Plate
                else -> MFColors.RedPlate
            })
            EmptyCut(ground, Modifier.fillMaxSize(), top) { Words(place, isTarget, isOwn, isPassed) }
        }
        if (hero != null && isOwn) Box(
            Modifier.align(Alignment.TopStart).background(MFColors.OwnTurn).padding(horizontal = 5.dp, vertical = 1.dp)
        ) { Text("You", style = MFType.strong(12.sp.capped()), color = MFColors.OnSide) }
        if (isTarget) Box(Modifier.fillMaxSize().border(if (hero != null) 4.dp else 3.dp, MFColors.Text, shape))
    }
}

/** What an empty place says: the own one, the next one, or its number in the team. */
@Composable
private fun Words(place: Pick, isTarget: Boolean, isOwn: Boolean, isPassed: Boolean) {
    val ink = if (isTarget) MFColors.OnSide else if (isOwn) MFColors.Text else MFColors.Dim
    when {
        isOwn -> Text("You", style = MFType.head(20.sp.capped()), color = ink)
        isTarget -> Text("Next", style = MFType.strong(14.5.sp.capped()), color = ink)
        isPassed -> Text("?", style = MFType.head(24.sp.capped()), color = ink)
        else -> Text("${place.index + 1}", style = MFType.head(22.sp.capped()), color = ink)
    }
}

/** What a screen reader says about a place, and that it can be touched. */
private fun Modifier.place(what: String, isLit: Boolean, onTouch: () -> Unit) = clearAndSetSemantics {
    contentDescription = what
    role = Role.Button
    selected = isLit
    onClick { onTouch(); true }
}
