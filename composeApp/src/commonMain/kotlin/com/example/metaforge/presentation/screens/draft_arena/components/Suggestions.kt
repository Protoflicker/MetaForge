package com.example.metaforge.presentation.screens.draft_arena.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.core.util.asPercent
import com.example.metaforge.core.util.bottomBar
import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.presentation.components.CommonButton
import com.example.metaforge.presentation.components.HeroCut
import com.example.metaforge.presentation.components.HeroPicture
import com.example.metaforge.presentation.components.PartHead
import com.example.metaforge.presentation.components.pressScale
import com.example.metaforge.presentation.screens.draft_arena.DraftUiState
import com.example.metaforge.presentation.screens.draft_arena.HeroSuggestion
import com.example.metaforge.presentation.screens.draft_arena.PickSuggestionGroup
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped

/** Who to ban or pick next, best first, with the reason in pictures. */
@Composable
fun Suggestions(
    state: DraftUiState.Ready,
    onBan: (HeroSuggestion) -> Unit,
    onPick: (PickSuggestionGroup, HeroSuggestion) -> Unit,
    onDetails: (Int) -> Unit
) {
    // The place that is lit on the board comes first.
    val groups = state.pickSuggestionGroups.filter { it.targetSlotIndex != null }.sortedByDescending { it.targetSlotIndex == state.target?.index }
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp + bottomBar()),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        items(state.banSuggestions, key = { "ban ${it.hero.id}" }) { suggestion ->
            HeroRow(suggestion.hero, suggestion.hero.banRate, "banned", { onBan(suggestion) }, { onDetails(suggestion.hero.id) }) {
                Text(suggestion.hero.winRate?.let { "wins ${it.asPercent()}" } ?: "", style = MFType.text(14.sp.capped(1.3f)), color = MFColors.Dim, maxLines = 1)
            }
        }
        groups.forEach { group ->
            val place = group.targetSlotIndex ?: return@forEach
            if (groups.size > 1) item(key = "head $place ${group.lane}") {
                PartHead(
                    group.lane?.displayName ?: "Pick ${state.draftState.pickOrder(place, isAlly = true)}", Modifier.padding(top = 8.dp, bottom = 3.dp),
                    note = if (group.lane != null) "pick ${state.draftState.pickOrder(place, isAlly = true)}" else null
                )
            }
            items(group.suggestions, key = { "pick $place ${group.lane} ${it.hero.id}" }) { suggestion ->
                HeroRow(suggestion.hero, suggestion.hero.winRate, "wins", { onPick(group, suggestion) }, { onDetails(suggestion.hero.id) }) {
                    if (suggestion.beats.isEmpty() && suggestion.worksWith.isEmpty() && suggestion.losesTo.isEmpty())
                        Text(suggestion.hero.heroClass, style = MFType.text(14.sp.capped(1.3f)), color = MFColors.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Among("beats", suggestion.beats)
                        Among("with", suggestion.worksWith)
                        Among("loses to", suggestion.losesTo, MFColors.RedText)
                    }
                }
            }
        }
    }
}

/** The own five against the enemy's five, once every pick is made. */
@Composable
fun Verdicts(state: DraftUiState.Ready, onDetails: (Int) -> Unit, onStartOver: () -> Unit) {
    val wins = state.verdicts.sumOf { it.beats.size }
    val losses = state.verdicts.sumOf { it.losesTo.size }
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp + bottomBar()),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        item(key = "head") {
            PartHead(
                when {
                    wins == 0 && losses == 0 -> "No clear match-ups"
                    wins == losses -> "Even, $wins good match-ups each"
                    else -> "$wins good ${if (wins == 1) "match-up" else "match-ups"}, $losses bad"
                },
                Modifier.padding(bottom = 5.dp)
            )
        }
        items(state.verdicts, key = { it.hero.id }) { verdict ->
            HeroRow(verdict.hero, verdict.hero.winRate, "wins", { onDetails(verdict.hero.id) }) {
                if (verdict.beats.isEmpty() && verdict.losesTo.isEmpty()) Text("no clear match-up", style = MFType.text(14.sp.capped(1.3f)), color = MFColors.Dim, maxLines = 1)
                else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Among("beats", verdict.beats)
                    Among("loses to", verdict.losesTo, MFColors.RedText)
                }
            }
        }
        item(key = "again") { CommonButton("Start over", onStartOver, Modifier.fillMaxWidth().padding(top = 8.dp)) }
    }
}

@Composable
private fun HeroRow(
    hero: HeroMetaEntry, value: Float?, unit: String,
    onClick: () -> Unit, onLongClick: (() -> Unit)? = null,
    why: @Composable () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().pressScale(pressedScale = 0.98f, onLongClick = onLongClick, onClick = onClick).background(MFColors.Plate)
            .heightIn(min = 76.dp).semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically
    ) {
        HeroCut(hero.portraitUrl, hero.name, Modifier.size(62.dp, 76.dp), tier = hero.tier.takeIf { hero.isRated })
        Column(Modifier.weight(1f).padding(start = 13.dp, end = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(hero.name, style = MFType.head(23.sp.capped(1.3f)), color = MFColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            why()
        }
        if (value != null) Column(Modifier.padding(end = 13.dp), horizontalAlignment = Alignment.End) {
            Text(value.asPercent(), style = MFType.strong(18.sp.capped(1.3f)), color = MFColors.Text, maxLines = 1)
            Text(unit, style = MFType.text(13.5.sp.capped(1.3f)), color = MFColors.Dim, maxLines = 1)
        }
    }
}

/** A word and the heroes on the board it is about. */
@Composable
private fun Among(word: String, heroes: List<Hero>, color: Color = MFColors.Text) {
    if (heroes.isEmpty()) return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(word, style = MFType.text(14.sp.capped()), color = color, maxLines = 1, softWrap = false, modifier = Modifier.padding(end = 2.dp))
        heroes.take(3).forEach { hero ->
            HeroPicture(hero.imageUrl, hero.name, Modifier.size(26.dp).semantics { contentDescription = hero.name }, focus = 0.12f)
        }
    }
}
