package com.example.metaforge.presentation.screens.draft_arena.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.domain.usecase.Better
import com.example.metaforge.presentation.components.FittingText
import com.example.metaforge.presentation.components.Signs
import com.example.metaforge.presentation.components.WordTool
import com.example.metaforge.presentation.screens.draft_arena.DraftUiState
import com.example.metaforge.presentation.screens.draft_arena.Turn
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped

/** Whose turn it is and what to do now. The band has the colour of the team, and the words say the same. */
@Composable
fun DraftHead(state: DraftUiState.Ready, isSearching: Boolean, isFlat: Boolean, isTight: Boolean, onHome: () -> Unit, onSetup: () -> Unit) {
    val band by animateColorAsState(when (state.turn) {
        Turn.OWN, Turn.MAYBE_OWN -> MFColors.OwnTurn
        Turn.TEAM -> MFColors.TeamTurn
        Turn.ENEMY -> MFColors.EnemyTurn
        Turn.BANS -> MFColors.Plate
        Turn.OVER -> when (state.result?.better) {
            Better.YOURS -> MFColors.OwnTurn
            Better.THEIRS -> MFColors.EnemyTurn
            else -> MFColors.Plate
        }
    })
    val isPlain = state.turn == Turn.BANS || (state.turn == Turn.OVER && state.result?.better.let { it == null || it == Better.EVEN })
    val ink = if (isPlain) MFColors.Text else MFColors.OnSide
    Row(
        Modifier.fillMaxWidth().background(band).statusBarsPadding().heightIn(min = 52.dp).padding(horizontal = 4.dp, vertical = if (isTight || isFlat) 2.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WordTool(Signs.Back, "Home", onHome, color = ink)
        BoxWithConstraints(Modifier.weight(1f).padding(horizontal = 6.dp)) {
            val room = maxWidth
            val title: @Composable (Modifier) -> Unit = {
                FittingText(state.title, MFType.head((if (isTight) 23.sp else 26.sp).capped()), if (isFlat) room * 0.42f else room, it.semantics { heading(); liveRegion = LiveRegionMode.Polite }, ink)
            }
            val hint: @Composable (Modifier) -> Unit = {
                Text(if (isSearching) "Type a few letters, then tap the hero." else state.hint, style = MFType.text(14.5.sp.capped(1.3f)).copy(lineHeight = 18.sp.capped(1.3f)), color = ink, minLines = if (isFlat) 1 else 2, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = it)
            }
            if (isFlat) Row(verticalAlignment = Alignment.CenterVertically) { title(Modifier.width(room * 0.42f)); hint(Modifier.weight(1f).padding(start = 8.dp)) }
            else Column { title(Modifier); Spacer(Modifier.height(2.dp)); hint(Modifier) }
        }
        WordTool(Signs.Settings, "Setup", onSetup, color = ink)
    }
}
