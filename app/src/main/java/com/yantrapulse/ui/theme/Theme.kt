package com.yantrapulse.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ObsidianBg = Color(0xFF0B0F14)
val PanelSurface = Color(0xFF121923)
val PanelSurfaceElevated = Color(0xFF1A2332)
val BorderSubtle = Color(0xFF263244)

val CyanTrace = Color(0xFF00E5FF)
val EmeraldHealthy = Color(0xFF00E676)
val AmberWarn = Color(0xFFFFB300)
val CrimsonAlert = Color(0xFFFF3D57)
val VioletMl = Color(0xFFA78BFA)

val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)

private val YantraColorScheme = darkColorScheme(
    primary = CyanTrace,
    onPrimary = ObsidianBg,
    secondary = EmeraldHealthy,
    onSecondary = ObsidianBg,
    tertiary = AmberWarn,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = PanelSurface,
    onSurface = TextPrimary,
    surfaceVariant = PanelSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    error = CrimsonAlert,
    outline = BorderSubtle
)

@Composable
fun YantraPulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = YantraColorScheme,
        content = content
    )
}
