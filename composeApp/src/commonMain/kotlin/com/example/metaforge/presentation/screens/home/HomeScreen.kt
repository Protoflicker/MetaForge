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
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.model.HeroTier
import com.example.metaforge.domain.model.StatsScope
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
import com.example.metaforge.presentation.components.Signs
import com.example.metaforge.presentation.components.Tool
import com.example.metaforge.presentation.components.isOnItsSide
import com.example.metaforge.presentation.components.pressScale
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.capped
import org.koin.compose.viewmodel.koinViewModel

/** "Mythic, last 7 days" */
val StatsScope.words: String get() = "${rank.label}, last ${period.label}"

@Composable
fun HomeScreen(
    onNavigateToDraftSetup: () -> Unit,
    onNavigateToHeroList: (HeroTier?) -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToHeroInfo: (Int) -> Unit,
    onResumeDraft: (RunningDraft) -> Unit,
    viewModel: HomeViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val ready = uiState as? HomeUiState.Ready

    val map: @Composable () -> Unit = {
        when (val state = uiState) {
            HomeUiState.Loading -> LoadingIndicator(Modifier.fillMaxWidth().height(304.dp))
            is HomeUiState.Error -> ErrorMessage(state.message, Modifier.fillMaxWidth().height(304.dp), onRetry = viewModel::retry)
            is HomeUiState.Ready -> LandOfDawnBanner(state.bestByLane, onHero = { onNavigateToHeroInfo(it.id) })
        }
    }
    val parts: @Composable () -> Unit = {
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
            // ── Draft ─────────────────────────────────────────────────────────
            val running = ready?.draft
            if (running != null) {
                MainButton(
                    if (running.isComplete) "Your last draft" else "Back to your draft", { onResumeDraft(running) },
                    note = if (running.isComplete) null else "${running.picked} of 10 picks"
                )
                Spacer(Modifier.height(5.dp))
                CommonButton("New draft", onNavigateToDraftSetup, Modifier.fillMaxWidth())
            } else MainButton("Start a draft", onNavigateToDraftSetup)

            // ── Tier list ─────────────────────────────────────────────────────
            Spacer(Modifier.height(24.dp))
            Box(Modifier.pressScale(pressedScale = 1f, label = "Open the tier list") { onNavigateToHeroList(null) }) {
                PartHead("Tier list", note = ready?.scope?.words)
            }
            Spacer(Modifier.height(9.dp))
            BoxWithConstraints {
                // On a narrow phone lying down the letters would touch the ends of their zones.
                val high = minOf(58.dp, maxWidth * 0.17f)
                Blade(high, letters = 31.sp * (high / 58.dp), onTier = { onNavigateToHeroList(it) })
            }

            // ── Extremes ──────────────────────────────────────────────────────
            if (ready != null) {
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                    Extreme("banned most", ready.mostBanned, ready.mostBanned?.banRate, onNavigateToHeroInfo, Modifier.weight(1f))
                    Extreme("wins most", ready.mostWins, ready.mostWins?.winRate, onNavigateToHeroInfo, Modifier.weight(1f))
                    Extreme("picked most", ready.mostPicked, ready.mostPicked?.pickRate, onNavigateToHeroInfo, Modifier.weight(1f))
                }
                Spacer(Modifier.height(26.dp))
                Credit(updatedAt = ready.updatedAt)
            }
            Spacer(Modifier.height(24.dp).navigationBarsPadding())
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(MFColors.Ink)) {
        if (isOnItsSide) {
            // The map beside everything else, or it would push the draft button off the screen.
            val mapWidth = maxOf(maxWidth * 0.5f, 340.dp)
            Column(Modifier.statusBarsPadding()) {
                NameRow(onNavigateToSettings)
                Row(Modifier.weight(1f)) {
                    Column(Modifier.width(mapWidth).verticalScroll(rememberScrollState())) { map() }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { parts() }
                }
            }
        } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            NameRow(onNavigateToSettings)
            map()
            Spacer(Modifier.height(16.dp))
            parts()
        }
    }
}

@Composable
private fun NameRow(onNavigateToSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(60.dp).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        MetaforgeLogo(size = 42.dp)
        Text(
            "MetaForge", style = MFType.name(34.sp.capped()), color = MFColors.Text,
            modifier = Modifier.weight(1f).padding(start = 9.dp).semantics { heading() }
        )
        Tool(Signs.Settings, "Settings", onNavigateToSettings)
    }
}

@Composable
private fun Extreme(what: String, hero: HeroMetaEntry?, value: Float?, onHero: (Int) -> Unit, modifier: Modifier = Modifier) {
    if (hero == null || value == null) { Spacer(modifier); return }
    Column(modifier.pressScale(label = "Open ${hero.name}") { onHero(hero.id) }.semantics(mergeDescendants = true) { }) {
        HeroCut(hero.portraitUrl, hero.name, Modifier.fillMaxWidth().aspectRatio(0.93f), tier = hero.tier)
        Spacer(Modifier.height(8.dp))
        Text(value.asPercent(), style = MFType.head(28.sp.capped()), color = MFColors.Text, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(hero.name, style = MFType.strong(15.sp), color = MFColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(what, style = MFType.text(13.5.sp), color = MFColors.Dim)
    }
}
