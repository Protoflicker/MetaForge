package com.example.metaforge.presentation.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import com.example.metaforge.core.util.formatLastFetched
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFType

/** Where the figures come from. The service asks for this line on every screen that shows them. */
@Composable
fun Credit(modifier: Modifier = Modifier, updatedAt: Long? = null) {
    val updated = if (updatedAt != null) "Updated ${formatLastFetched(updatedAt)}. " else ""
    Text("${updated}Data from Rone Arena API, game data ©\u00A0Moonton.", style = MFType.text(13.sp), color = MFColors.Dim, modifier = modifier)
}
