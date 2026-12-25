package com.example.metaforge.presentation.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.metaforge.presentation.components.Sign
import com.example.metaforge.presentation.components.Signs
import com.example.metaforge.presentation.components.Spot
import com.example.metaforge.presentation.components.WordTool
import com.example.metaforge.presentation.components.tourSpot
import com.example.metaforge.ui.theme.MFColors

/** The four parts of the app. */
enum class AppPart(val word: String, val sign: Sign) {
    HOME("Home", Signs.Home), DRAFT("Draft", Signs.Draft), HEROES("Heroes", Signs.Heroes), SETTINGS("Settings", Signs.Settings)
}

/** Below every screen except the draft, which has its own bar there. */
@Composable
fun NavigationBar(current: AppPart?, onGo: (AppPart) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().background(MFColors.Plate).navigationBarsPadding().height(58.dp)) {
        AppPart.entries.forEach { part ->
            Box(Modifier.weight(1f).fillMaxHeight().spotOf(part)) {
                Part(part, part == current, onGo, Modifier.fillMaxWidth().fillMaxHeight())
                if (part == current) Box(Modifier.fillMaxWidth().height(3.dp).background(MFColors.Blue))
            }
        }
    }
}

/** The same at the left edge when the phone lies on its side. */
@Composable
fun NavigationRail(current: AppPart?, onGo: (AppPart) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxHeight().width(72.dp).background(MFColors.Plate).statusBarsPadding().navigationBarsPadding(),
        verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppPart.entries.forEach { part ->
            Box(Modifier.fillMaxWidth().height(60.dp).spotOf(part)) {
                Part(part, part == current, onGo, Modifier.fillMaxWidth().fillMaxHeight())
                if (part == current) Box(Modifier.width(3.dp).fillMaxHeight().background(MFColors.Blue))
            }
        }
    }
}

/** The tour shows where the hero list is. */
private fun Modifier.spotOf(part: AppPart) = if (part == AppPart.HEROES) tourSpot(Spot.HEROES) else this

@Composable
private fun Part(part: AppPart, isCurrent: Boolean, onGo: (AppPart) -> Unit, modifier: Modifier) =
    WordTool(part.sign, part.word, { onGo(part) }, modifier, color = if (isCurrent) MFColors.Text else MFColors.Dim, label = if (isCurrent) "${part.word}, open now" else part.word)
