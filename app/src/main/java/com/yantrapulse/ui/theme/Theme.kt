package com.yantrapulse.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Stripe-Inspired Design System Tokens (1:1 with YantraPulse/DESIGN.md)
val StripeBlurple = Color(0xFF635BFF)        // Primary CTAs, active states, focus indicators ONLY
val StripeBlurplePressed = Color(0xFF4B45C6) // Pressed state for primary CTAs
val StripeBlurpleSoft = Color(0xFFF5F4FF)    // Subdued Blurple tint for active selections
val StripeBlurpleBorder = Color(0xFFC7C4FF)  // Hairline border for active Blurple-tinted selections
val StripeOnPrimary = Color(0xFFFFFFFF)      // Crisp white text on Blurple

val StripeCanvas = Color(0xFFF6F9FC)         // Cool Alabaster Canvas — main app background
val StripeSurface = Color(0xFFFFFFFF)        // Pure Surface — cards, sheets, dialogs, inputs
val StripeSurfaceSubdued = Color(0xFFF1F5F9) // Subdued Slate — segmented tracks, secondary pills
val StripeSurfaceHover = Color(0xFFE2E8F0)   // Subtle pressed/hover surface step

val StripeInk = Color(0xFF0A2540)            // Deep Slate Ink — headings, primary metrics, titles
val StripeInkSecondary = Color(0xFF425466)   // Muted Slate — body copy, descriptions
val StripeInkMuted = Color(0xFF697386)       // Quiet Slate — metadata, timestamps, axis labels
val StripeOnMedia = Color(0xFFFFFFFF)        // High-contrast text over camera preview

val StripeHairline = Color(0xFFE3E8EE)       // 1dp card borders, dividers, chart gridlines
val StripeHairlineStrong = Color(0xFFCBD5E1) // Secondary button strokes, focused input borders

// Semantic Status & Telemetry Colors (calibrated for AA+ contrast on #FFFFFF / #F6F9FC)
val EmeraldHealthy = Color(0xFF0E6245)       // Healthy status ink & positive badges
val EmeraldTrace = Color(0xFF00D4B6)         // Live IMU vibration waveform & FFT trace
val EmeraldSoft = Color(0xFFECFDF5)          // Healthy status pill fill

val AmberWarn = Color(0xFFB45309)            // Caution status ink
val AmberSignal = Color(0xFFF59E0B)          // Warning indicator & peak highlight
val AmberSoft = Color(0xFFFFFBEB)            // Caution pill fill

val CrimsonAlert = Color(0xFFDF1B41)         // Stripe Crimson — fault alerts, stop button, fault trace
val CrimsonSoft = Color(0xFFFEF2F2)          // Critical fault pill fill

val TelemetryBlue = Color(0xFF0284C7)        // Acoustic 48kHz waveform & FFT bars

// Semantic Aliases for clean component usage
val BorderSubtle = StripeHairline
val PanelSurface = StripeSurface
val TextPrimary = StripeInk
val TextSecondary = StripeInkSecondary

// Stripe Typography Scale (weights 400-600, tight display tracking, tabular numerals)
val StripeDisplayStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontSize = 28.sp,
    fontWeight = FontWeight(600),
    lineHeight = 34.sp,
    letterSpacing = (-0.5).sp,
    color = StripeInk
)

val StripeHeadingStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontSize = 22.sp,
    fontWeight = FontWeight(600),
    lineHeight = 28.sp,
    letterSpacing = (-0.3).sp,
    color = StripeInk
)

val StripeSectionTitleStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontSize = 16.sp,
    fontWeight = FontWeight(600),
    lineHeight = 22.sp,
    letterSpacing = (-0.15).sp,
    color = StripeInk
)

val StripeCardTitleStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontSize = 15.sp,
    fontWeight = FontWeight(500),
    lineHeight = 20.sp,
    letterSpacing = 0.sp,
    color = StripeInk
)

val StripeBodyStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontSize = 14.sp,
    fontWeight = FontWeight(400),
    lineHeight = 20.sp,
    letterSpacing = 0.sp,
    color = StripeInkSecondary
)

val StripeBodyTabularStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontSize = 13.sp,
    fontWeight = FontWeight(500),
    lineHeight = 18.sp,
    letterSpacing = 0.sp,
    fontFeatureSettings = "tnum",
    color = StripeInk
)

val StripeButtonStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontSize = 14.sp,
    fontWeight = FontWeight(500),
    lineHeight = 20.sp,
    letterSpacing = 0.sp
)

val StripeLabelStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontSize = 12.sp,
    fontWeight = FontWeight(500),
    lineHeight = 16.sp,
    letterSpacing = 0.1.sp,
    color = StripeInkMuted
)

val StripeMicroTabularStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontSize = 11.sp,
    fontWeight = FontWeight(400),
    lineHeight = 15.sp,
    letterSpacing = 0.1.sp,
    fontFeatureSettings = "tnum",
    color = StripeInkMuted
)

private val StripeTypography = Typography(
    displaySmall = StripeDisplayStyle,
    headlineMedium = StripeHeadingStyle,
    titleMedium = StripeCardTitleStyle,
    titleSmall = StripeSectionTitleStyle,
    bodyLarge = StripeBodyStyle,
    bodyMedium = StripeBodyStyle,
    labelLarge = StripeButtonStyle,
    labelMedium = StripeLabelStyle,
    labelSmall = StripeMicroTabularStyle
)

private val StripeShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

private val StripeColorScheme = lightColorScheme(
    primary = StripeBlurple,
    onPrimary = StripeOnPrimary,
    primaryContainer = StripeBlurpleSoft,
    onPrimaryContainer = StripeInk,
    secondary = StripeSurfaceSubdued,
    onSecondary = StripeInk,
    secondaryContainer = StripeSurfaceSubdued,
    onSecondaryContainer = StripeInk,
    tertiary = TelemetryBlue,
    onTertiary = StripeOnPrimary,
    background = StripeCanvas,
    onBackground = StripeInk,
    surface = StripeSurface,
    onSurface = StripeInk,
    surfaceVariant = StripeSurfaceSubdued,
    onSurfaceVariant = StripeInkSecondary,
    error = CrimsonAlert,
    onError = StripeOnPrimary,
    outline = StripeHairline
)

@Composable
fun YantraPulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StripeColorScheme,
        typography = StripeTypography,
        shapes = StripeShapes,
        content = content
    )
}
