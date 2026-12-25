package com.example.metaforge.presentation.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.metaforge.core.util.AppInfo
import com.example.metaforge.core.util.BackHandler
import com.example.metaforge.core.util.formatLastFetchedTime
import com.example.metaforge.presentation.components.CommonButton
import com.example.metaforge.presentation.components.Heat
import com.example.metaforge.presentation.components.PartHead
import com.example.metaforge.presentation.components.ScreenHead
import com.example.metaforge.presentation.components.Segments
import com.example.metaforge.presentation.components.SignIcon
import com.example.metaforge.presentation.components.Signs
import com.example.metaforge.presentation.components.pressScale
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import metaforge.composeapp.generated.resources.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SettingsScreen(onShowTour: () -> Unit, viewModel: SettingsViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showsLicences by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState() // Up here, so that the page is where it was after the licences.

    Column(Modifier.fillMaxSize().background(MFColors.Ink).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (showsLicences) {
            BackHandler { showsLicences = false }
            ScreenHead("Licences", { showsLicences = false })
            Licences()
            return@Column
        }
        ScreenHead("Settings", onBack = null)
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxSize().verticalScroll(scroll).navigationBarsPadding()
                .padding(horizontal = 16.dp).padding(top = 10.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp)
        ) {
            Part("Look") {
                Segments(listOf("Dark", "Light"), if (state.isDark) 0 else 1, { viewModel.setDark(it == 0) })
            }
            Part("Tour") {
                Words("A few words about the most important buttons, right where they are.")
                CommonButton("Show the tour again", { viewModel.showTour(onShowTour) }, Modifier.fillMaxWidth())
            }
            Part("Figures") {
                Words("Updated ${formatLastFetchedTime(state.updatedAt)}. They are kept here, so MetaForge works without a connection too.")
                CommonButton(if (state.isUpdating) "Updating" else "Update now", viewModel::updateNow, Modifier.fillMaxWidth(), enabled = !state.isUpdating)
                if (state.isUpdating) Heat(Modifier.fillMaxWidth().height(4.dp))
                state.message?.let { Words(it) }
            }
            Part("Where they come from") {
                val links = LocalUriHandler.current
                fun open(address: String) = { try { links.openUri(address) } catch (_: Exception) { /* No browser: nothing to open it with. */ } }
                Leads("Data from Rone Arena API", "Rates, match-ups and trends. Game data ©\u00A0Moonton.", open("https://arena.rone.dev"))
                Leads("MLBB-API by p3hndrx", "Classes, counters and synergies", open("https://github.com/p3hndrx/MLBB-API"))
                Leads("Licences", "Hero list and typefaces") { showsLicences = true }
            }
            Words("MetaForge ${AppInfo.versionName}. A fan project, not connected to Moonton.")
        }
    }
}

@Composable
private fun Part(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        PartHead(title)
        content()
    }
}

@Composable
private fun Words(text: String) = Text(text, style = MFType.text(15.sp), color = MFColors.Dim)

/** A line that opens something. */
@Composable
private fun Leads(title: String, about: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressScale(pressedScale = 0.98f, onClick = onClick).background(MFColors.Plate).heightIn(min = 62.dp).padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MFType.strong(16.sp), color = MFColors.Text)
            Text(about, style = MFType.text(14.sp), color = MFColors.Dim)
        }
        SignIcon(Signs.Forward, MFColors.Dim, Modifier.size(20.dp))
    }
}

@OptIn(ExperimentalResourceApi::class)
@Composable
private fun Licences() {
    val text by produceState("") { value = Res.readBytes("files/licences.txt").decodeToString() }
    Text(
        text, style = MFType.text(14.sp), color = MFColors.Dim,
        modifier = Modifier.widthIn(max = 640.dp).fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)
    )
}
