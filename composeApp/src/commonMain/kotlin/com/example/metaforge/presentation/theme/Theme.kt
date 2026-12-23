package com.example.metaforge.presentation.theme

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.sp
import com.example.metaforge.ui.theme.LocalMFFonts
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.MFThemeState
import com.example.metaforge.ui.theme.MFType
import com.example.metaforge.ui.theme.rememberMFFonts

@Composable
fun MetaForgeTheme(
    isDark: Boolean = MFThemeState.isDark,
    content: @Composable () -> Unit
) {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        background = MFColors.Ink,
        surface = MFColors.Ink,
        surfaceVariant = MFColors.Plate,
        surfaceContainer = MFColors.Plate,
        surfaceContainerHigh = MFColors.Plate,
        primary = MFColors.Blue,
        secondary = MFColors.Dim,
        error = MFColors.Red,
        onBackground = MFColors.Text,
        onSurface = MFColors.Text,
        onSurfaceVariant = MFColors.Dim,
        onPrimary = MFColors.OnSide,
        onSecondary = MFColors.Ink,
        outline = MFColors.Edge,
        primaryContainer = MFColors.Plate,
        onPrimaryContainer = MFColors.Text
    )
    CompositionLocalProvider(LocalMFFonts provides rememberMFFonts()) {
        val type = Typography(
            titleLarge = MFType.head(27.sp), titleMedium = MFType.head(22.sp), titleSmall = MFType.strong(16.sp),
            bodyLarge = MFType.text(16.sp), bodyMedium = MFType.text(15.sp), bodySmall = MFType.text(13.5.sp),
            labelLarge = MFType.strong(15.sp), labelMedium = MFType.strong(14.sp), labelSmall = MFType.text(13.sp)
        )
        MaterialTheme(colorScheme = scheme, typography = type) {
            CompositionLocalProvider(LocalTextStyle provides MFType.text().copy(color = MFColors.Text), content = content)
        }
    }
}
