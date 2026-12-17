package com.yantrapulse.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val ObsidianBg = Color(0xFF07080C)
val PanelSurface = Color(0xFF10131C)
val PanelSurfaceElevated = Color(0xFF171B26)
val BorderSubtle = Color(0xFF232838)

val CyanTrace = Color(0xFF00E5FF)
val IndigoAccent = Color(0xFF6366F1)
val EmeraldHealthy = Color(0xFF00E676)
val MintGlow = Color(0xFF10B981)
val AmberWarn = Color(0xFFFFB300)
val GoldChampagne = Color(0xFFFDE68A)
val CrimsonAlert = Color(0xFFFF3D57)
val VioletMl = Color(0xFFA78BFA)

val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)

val MetallicCardGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF181C28), Color(0xFF0F121A))
)

val HeroAuroraGradient = Brush.linearGradient(
    colors = listOf(
        Color(0xFF132238),
        Color(0xFF16182C),
        Color(0xFF0E1118)
    )
)

val PrimaryActionGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFF00E5FF), Color(0xFF38BDF8), Color(0xFF6366F1))
)

val MetallicBorderBrush = Brush.linearGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.22f),
        Color.White.copy(alpha = 0.06f),
        Color.White.copy(alpha = 0.02f)
    )
)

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
