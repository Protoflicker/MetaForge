package com.example.metaforge

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.compose.rememberNavController
import com.example.metaforge.core.connectivity.ConnectivityObserver
import com.example.metaforge.core.util.formatLastFetched
import com.example.metaforge.data.local.HeroSnapshotSource
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.data.local.datastore.ThemePreferences
import com.example.metaforge.data.repository.HeroSync
import com.example.metaforge.presentation.components.Grown
import com.example.metaforge.presentation.components.LocalOnline
import com.example.metaforge.presentation.components.Signs
import com.example.metaforge.presentation.components.Tool
import com.example.metaforge.presentation.navigation.AppNavHost
import com.example.metaforge.presentation.theme.MetaForgeTheme
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFThemeState
import com.example.metaforge.ui.theme.MFType
import kotlinx.coroutines.CancellationException
import org.koin.compose.KoinContext
import org.koin.compose.koinInject

@Composable
fun App() {
    KoinContext {
        AppContent()
    }
}

@Composable
private fun AppContent() {
    val themePrefs: ThemePreferences       = koinInject()
    val connectivity: ConnectivityObserver = koinInject()
    val sync: HeroSync                     = koinInject()

    // Nothing is drawn until the chosen theme is known, so a light app never flashes dark first.
    var themeKnown by remember { mutableStateOf(false) }
    LaunchedEffect(themePrefs) {
        themePrefs.isDarkTheme().collect { MFThemeState.isDark = it; themeKnown = true }
    }

    val isConnected by connectivity.isConnected.collectAsStateWithLifecycle()
    var isDismissed by rememberSaveable { mutableStateOf(false) }
    // The strip comes back whenever the connection drops again.
    LaunchedEffect(isConnected) { if (isConnected) isDismissed = false }

    // Syncs on launch, on coming back to the app and when the connection returns, but only when the
    // stored figures are older than 15 minutes, so that opening the app often doesn't hammer the public API.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(isConnected) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // The stored figures stay when this fails.
            try { sync.ifStale() } catch (e: CancellationException) { throw e } catch (_: Exception) { }
        }
    }

    if (!themeKnown) return
    MetaForgeTheme(isDark = MFThemeState.isDark) {
        val isOffline = !isConnected && !isDismissed
        Box(Modifier.fillMaxSize().background(MFColors.Ink)) {
            Column {
                if (isOffline) OfflineStrip(onDismiss = { isDismissed = true })
                // The strip already keeps clear of the status bar. On its side the phone has its camera and buttons left and right.
                Box(
                    Modifier.weight(1f).then(if (isOffline) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                ) {
                    CompositionLocalProvider(LocalOnline provides isConnected) {
                        val navController = rememberNavController()
                        // Made for a window of about this size; a larger one shows everything larger.
                        BoxWithConstraints { Grown(1280.dp, 720.dp) { AppNavHost(navController) } }
                    }
                }
            }
            // Lists scroll below the system's three buttons. The bar of the gestures needs no ground.
            Spacer(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().windowInsetsBottomHeight(WindowInsets.tappableElement)
                    .background(MFColors.Ink.copy(alpha = 0.88f))
            )
        }
    }
}

@Composable
private fun OfflineStrip(onDismiss: () -> Unit) {
    val prefs: DraftPreferences = koinInject()
    val snapshot: HeroSnapshotSource = koinInject()
    val from by produceState<Long?>(null) { prefs.getLastFetchedAt().collect { value = it ?: snapshot.load().at } }
    Row(
        Modifier.fillMaxWidth().background(MFColors.Plate).statusBarsPadding().padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "You're offline. The draft works all the same, with figures from ${formatLastFetched(from)}.",
            style = MFType.text(14.sp), color = MFColors.Text, modifier = Modifier.weight(1f).padding(vertical = 8.dp)
        )
        Tool(Signs.Close, "Hide this message", onDismiss, color = MFColors.Dim)
    }
}
