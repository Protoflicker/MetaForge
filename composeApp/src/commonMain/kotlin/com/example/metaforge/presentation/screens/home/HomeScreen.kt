package com.example.metaforge.presentation.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.metaforge.core.util.asPercent
import com.example.metaforge.core.util.bottomBar
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.model.HeroTier
import com.example.metaforge.domain.model.StatsScope
import com.example.metaforge.domain.usecase.listed
import com.example.metaforge.presentation.components.Blade
import com.example.metaforge.presentation.components.CommonButton
import com.example.metaforge.presentation.components.Credit
import com.example.metaforge.presentation.components.ErrorMessage
import com.example.metaforge.presentation.components.HeroCut
import com.example.metaforge.presentation.components.LandOfDawnBanner
import com.example.metaforge.presentation.components.LoadingIndicator
import com.example.metaforge.presentation.components.MainButton
import com.example.metaforge.presentation.components.MetaforgeLogo
import com.example.metaforge.presentation.components.PartHead
import com.example.metaforge.presentation.components.isOnItsSide
import com.example.metaforge.presentation.components.pressScale
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped
import org.koin.compose.viewmodel.koinViewModel

/** "Mythic, last 7 days" */
val StatsScope.words: String get() = "${rank.label}, last ${period.label}"

/** "Mythic, solo, Gold" */
private val DraftPlan.words: String
    get() = listOfNotNull(
        rank,
        when (partySize) { 1 -> "solo"; 2 -> "duo"; 3 -> "trio"; else -> "squad" },
        lanes.map { it.shortName }.listed().ifEmpty { null }
    ).joinToString(", ")

/** The way into a draft first, then what is strong right now. */
@Composable
fun HomeScreen(
    onNewDraft: () -> Unit,
    onOpenDraft: () -> Unit,
    onNavigateToHeroList: (HeroTier?) -> Unit,
    onNavigateToHeroInfo: (Int) -> Unit,
    viewModel: HomeViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val ready = uiState.figures as? Figures.Ready

    val start: @Composable () -> Unit = {
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
            Row(Modifier.height(54.dp), verticalAlignment = Alignment.CenterVertically) {
                MetaforgeLogo(size = 42.dp)
                Text("MetaForge", style = MFType.name(34.sp.capped()), color = MFColors.Text, modifier = Modifier.padding(start = 10.dp).semantics { heading() })
            }
            Text("Tells you whom to ban and pick in Mobile Legends.", style = MFType.text(15.sp), color = MFColors.Text)
            Spacer(Modifier.height(12.dp))
            val draft = uiState.draft
            if (draft?.isRunning == true) {
                MainButton(
                    "Back to your draft", onOpenDraft,
                    note = if (draft.picked > 0) "${draft.picked} of 10 picks" else if (draft.banned == 1) "1 ban so far" else "${draft.banned} bans so far"
                )
                Spacer(Modifier.height(5.dp))
                CommonButton("New draft", onNewDraft, Modifier.fillMaxWidth())
            } else {
                MainButton("Start a draft", onNewDraft, note = draft?.plan?.words)
                if (draft?.isComplete == true) {
                    Spacer(Modifier.height(5.dp))
                    CommonButton("See your last draft", onOpenDraft, Modifier.fillMaxWidth())
                }
            }
        }
    }
    val map: @Composable () -> Unit = {
        Column {
            PartHead("Strongest in each lane", Modifier.padding(horizontal = 16.dp), note = ready?.scope?.words)
            Spacer(Modifier.height(9.dp))
            when (val figures = uiState.figures) {
                Figures.Loading -> LoadingIndicator(Modifier.fillMaxWidth().height(304.dp), "Getting the heroes")
                is Figures.Error -> ErrorMessage(figures.message, Modifier.fillMaxWidth().height(304.dp), onRetry = viewModel::retry)
                is Figures.Ready -> LandOfDawnBanner(figures.bestByLane, onHero = { onNavigateToHeroInfo(it.id) })
            }
        }
    }
    val more: @Composable () -> Unit = {
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
            Box(Modifier.heightIn(min = 32.dp).pressScale(pressedScale = 1f, label = "Open the hero list") { onNavigateToHeroList(null) }) { PartHead("All heroes by strength") }
            Spacer(Modifier.height(9.dp))
            BoxWithConstraints {
                // On a narrow phone lying down the letters would touch the ends of their zones.
                val high = minOf(58.dp, maxWidth * 0.17f)
                Blade(high, letters = 31.sp * (high / 58.dp), onTier = { onNavigateToHeroList(it) })
            }
            Spacer(Modifier.height(6.dp))
            Text("SS are the strongest right now, D the weakest. Tap a letter to see its heroes.", style = MFType.text(14.sp), color = MFColors.Dim)

            if (ready != null) {
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                    Extreme("banned most", "of matches", ready.mostBanned, ready.mostBanned?.banRate, onNavigateToHeroInfo, Modifier.weight(1f))
                    Extreme("wins most", "of its matches", ready.mostWins, ready.mostWins?.winRate, onNavigateToHeroInfo, Modifier.weight(1f))
                    Extreme("picked most", "of all picks", ready.mostPicked, ready.mostPicked?.pickRate, onNavigateToHeroInfo, Modifier.weight(1f))
                }
                Spacer(Modifier.height(26.dp))
                Credit(updatedAt = ready.updatedAt)
            }
            Spacer(Modifier.height(24.dp + bottomBar()))
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(MFColors.Ink).statusBarsPadding()) {
        if (isOnItsSide) Row {
            // The map beside everything else, or it would push the rest off the screen.
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(6.dp)); start(); Spacer(Modifier.height(24.dp)); more()
            }
            Column(Modifier.width(maxOf(this@BoxWithConstraints.maxWidth * 0.48f, 330.dp)).verticalScroll(rememberScrollState()).padding(top = 12.dp)) { map() }
        } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(6.dp))
            start()
            Spacer(Modifier.height(24.dp))
            map()
            Spacer(Modifier.height(22.dp))
            more()
        }
    }
}

@Composable
private fun Extreme(what: String, unit: String, hero: HeroMetaEntry?, value: Float?, onHero: (Int) -> Unit, modifier: Modifier = Modifier) {
    if (hero == null || value == null) { Spacer(modifier); return }
    Column(modifier.pressScale(label = "Open ${hero.name}") { onHero(hero.id) }.semantics(mergeDescendants = true) { }) {
        Text(what, style = MFType.strong(14.5.sp.capped()), color = MFColors.Text, maxLines = 1)
        Spacer(Modifier.height(5.dp))
        HeroCut(hero.portraitUrl, hero.name, Modifier.fillMaxWidth().aspectRatio(0.93f), tier = hero.tier)
        Spacer(Modifier.height(6.dp))
        Text(hero.name, style = MFType.head(20.sp.capped()), color = MFColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${value.asPercent()} $unit", style = MFType.text(13.5.sp.capped()), color = MFColors.Dim)
    }
}
