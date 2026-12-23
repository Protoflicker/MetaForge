package com.example.metaforge.presentation.screens.synergy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.metaforge.presentation.components.ErrorMessage
import com.example.metaforge.presentation.components.LoadingIndicator
import com.example.metaforge.presentation.components.PartHead
import com.example.metaforge.presentation.components.ScreenHead
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SynergyScreen(
    onNavigateBack: () -> Unit,
    viewModel: SynergyViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().background(MFColors.Ink).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        ScreenHead("Team synergy", onNavigateBack)
        when (val state = uiState) {
            SynergyUiState.Loading -> LoadingIndicator()
            is SynergyUiState.Analyzing -> LoadingIndicator(message = "Looking at the team")
            is SynergyUiState.Success -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                PartHead("How the team wins")
                Text(state.result.winCondition, style = MFType.text(15.sp), color = MFColors.Text)
            }
            is SynergyUiState.Error -> ErrorMessage(state.message, Modifier.fillMaxSize(), onRetry = viewModel::retry)
        }
    }
}
