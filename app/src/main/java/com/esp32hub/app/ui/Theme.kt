package com.esp32hub.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object HubColors {
    val Background = Color(0xFF070B14)
    val Surface = Color(0xFF0E1525)
    val Card = Color(0xFF131D33)
    val CardElevated = Color(0xFF192642)
    val CardBorder = Color(0xFF233250)

    val SpectrumCyan = Color(0xFF00CFFF)
    val SpectrumLime = Color(0xFF94FF00)
    val SpectrumGold = Color(0xFFFFD600)
    val SpectrumRed = Color(0xFFFF2E2E)
    val VersionTeal = Color(0xFF0FD0E0)

    val AccentCyan = Color(0xFF00CFFF)
    val AccentBlue = Color(0xFF0284C7)
    val Emerald = Color(0xFF10B981)
    val Rose = Color(0xFFF43F5E)
    val Amber = Color(0xFFFFD600)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextMuted = Color(0xFF94A3B8)

    val SpectrumGradient = listOf(
        SpectrumCyan,
        SpectrumLime,
        SpectrumGold,
        SpectrumRed
    )

    val SpectrumBrush: Brush = Brush.horizontalGradient(SpectrumGradient)
}

private val DarkColors = darkColorScheme(
    primary = HubColors.AccentCyan,
    onPrimary = Color(0xFF042F40),
    secondary = HubColors.Emerald,
    background = HubColors.Background,
    onBackground = HubColors.TextPrimary,
    surface = HubColors.Surface,
    onSurface = HubColors.TextPrimary,
    surfaceVariant = HubColors.Card,
    onSurfaceVariant = HubColors.TextMuted,
    error = HubColors.Rose
)

@Composable
fun Esp32HubTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
