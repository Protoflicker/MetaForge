package com.example.metaforge.presentation.screens.draft_arena.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.usecase.DraftResult
import com.example.metaforge.domain.usecase.listed
import com.example.metaforge.presentation.components.HeroCut
import com.example.metaforge.presentation.components.PartHead
import com.example.metaforge.presentation.components.pressScale
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped

/** Why one of the drafts looks better, whom to watch, and how each of the own heroes stands. */
@Composable
fun ResultPanel(result: DraftResult?, onHero: (Int) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(modifier, contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (result == null) {
            item { Text("There is nothing to compare: one of the teams has no hero.", style = MFType.text(16.sp), color = MFColors.Text) }
            return@LazyColumn
        }
        items(result.reasons) { Text(it, style = MFType.text(16.sp.capped(1.4f)).copy(lineHeight = 21.sp.capped(1.4f)), color = MFColors.Text, modifier = Modifier.padding(bottom = 3.dp)) }
        result.threat?.let { (hero, against) ->
            item(key = "threat") {
                HeroLine(hero, "Watch out for ${hero.name}", { onHero(hero.id) }, isThreat = true) {
                    Text("Strong against your ${against.map { it.name }.listed()}.", style = MFType.text(14.5.sp.capped(1.3f)), color = MFColors.Text)
                }
            }
        }
        item(key = "own") { PartHead("Your heroes", Modifier.padding(top = 12.dp, bottom = 4.dp)) }
        items(result.own, key = { it.hero.id }) { verdict ->
            HeroLine(verdict.hero, verdict.hero.name, { onHero(verdict.hero.id) }) {
                val style = MFType.text(14.5.sp.capped(1.3f))
                if (verdict.beats.isEmpty() && verdict.losesTo.isEmpty()) Text("Nothing special against these heroes.", style = style, color = MFColors.Dim)
                if (verdict.beats.isNotEmpty()) Text("Strong against ${verdict.beats.map { it.name }.listed()}", style = style, color = MFColors.Text)
                if (verdict.losesTo.isNotEmpty()) Text("Weak against ${verdict.losesTo.map { it.name }.listed()}", style = style, color = MFColors.RedText)
            }
        }
    }
}

@Composable
private fun HeroLine(hero: HeroMetaEntry, title: String, onClick: () -> Unit, isThreat: Boolean = false, about: @Composable ColumnScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressScale(pressedScale = 0.98f, label = "Open ${hero.name}", onClick = onClick)
            .background(if (isThreat) MFColors.RedPlate else MFColors.Plate).height(IntrinsicSize.Min).heightIn(min = 68.dp).semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The words decide how high the line is, not the picture.
        Box(Modifier.width(62.dp).fillMaxHeight()) {
            HeroCut(hero.portraitUrl, hero.name, Modifier.matchParentSize(), edge = if (isThreat) MFColors.Red else MFColors.tier(hero.tier))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MFType.head(21.sp.capped(1.3f)), color = MFColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            about()
        }
    }
}
