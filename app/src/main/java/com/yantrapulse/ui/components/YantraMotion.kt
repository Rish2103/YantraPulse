package com.yantrapulse.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.LocalLaundryService
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yantrapulse.dsp.MachineCategory
import com.yantrapulse.ui.theme.CyanTrace
import com.yantrapulse.ui.theme.EmeraldHealthy
import com.yantrapulse.ui.theme.IndigoAccent
import com.yantrapulse.ui.theme.MetallicBorderBrush
import com.yantrapulse.ui.theme.MetallicCardGradient
import com.yantrapulse.ui.theme.VioletMl

/**
 * Returns a crisp Android haptic callback for button taps and state confirmations.
 */
@Composable
fun rememberHapticAction(): (strong: Boolean) -> Unit {
    val view = LocalView.current
    val composeHaptic = LocalHapticFeedback.current
    return remember(view, composeHaptic) {
        { strong ->
            val code = if (strong) {
                HapticFeedbackConstants.LONG_PRESS
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
            val performed = runCatching { view.performHapticFeedback(code) }.getOrDefault(false)
            if (!performed) {
                composeHaptic.performHapticFeedback(
                    if (strong) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
                )
            }
        }
    }
}

/**
 * CRED-style spring-bounce press modifier with integrated haptic feedback.
 * Safe inside LazyColumn and scrollable containers.
 */
fun Modifier.tactileClick(
    enabled: Boolean = true,
    strongHaptic: Boolean = false,
    pressedScale: Float = 0.96f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "tactileScale"
    )
    val haptic = rememberHapticAction()

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled
        ) {
            haptic(strongHaptic)
            onClick()
        }
}

/**
 * Dark metallic container with hairline top-lit border, inspired by CRED neo-dark cards.
 */
@Composable
fun MetallicCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    backgroundBrush: Brush = MetallicCardGradient,
    borderBrush: Brush = MetallicBorderBrush,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(backgroundBrush, shape)
            .border(1.dp, borderBrush, shape),
        content = content
    )
}

/**
 * Subtle breathing status dot used in headers and active cards.
 */
@Composable
fun BreathingPulseDot(
    color: Color = EmeraldHealthy,
    size: Dp = 8.dp
) {
    val transition = rememberInfiniteTransition(label = "pulseDot")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotAlpha"
    )
    val ringScale by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotScale"
    )
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size * 2)) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = ringScale
                    scaleY = ringScale
                }
                .background(color.copy(alpha = 0.28f * alpha), CircleShape)
        )
        Box(
            modifier = Modifier
                .size(size)
                .background(color.copy(alpha = alpha), CircleShape)
        )
    }
}

fun categoryIcon(category: MachineCategory): ImageVector = when (category) {
    MachineCategory.FAN -> Icons.Default.Air
    MachineCategory.WATER_PUMP -> Icons.Default.WaterDrop
    MachineCategory.AIR_CONDITIONER -> Icons.Default.AcUnit
    MachineCategory.WASHING_MACHINE -> Icons.Default.LocalLaundryService
    MachineCategory.REFRIGERATOR -> Icons.Default.Kitchen
    MachineCategory.TWO_WHEELER -> Icons.Default.TwoWheeler
}

fun categoryAccent(category: MachineCategory): Color = when (category) {
    MachineCategory.FAN -> CyanTrace
    MachineCategory.WATER_PUMP -> Color(0xFF38BDF8)
    MachineCategory.AIR_CONDITIONER -> IndigoAccent
    MachineCategory.WASHING_MACHINE -> VioletMl
    MachineCategory.REFRIGERATOR -> EmeraldHealthy
    MachineCategory.TWO_WHEELER -> Color(0xFFF59E0B)
}

/**
 * Vector-crisp YantraPulse "Y" emblem matching the brand logo:
 * dark metallic squircle, bold white geometric Y, pulsing emerald dot, and dual cyan bars.
 */
@Composable
fun YantraLogoMark(modifier: Modifier = Modifier.size(44.dp)) {
    val transition = rememberInfiniteTransition(label = "logoDot")
    val dotAlpha by transition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logoDotAlpha"
    )
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF1A2130), Color(0xFF10141E))
                )
            )
            .border(1.dp, MetallicBorderBrush, shape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(7.dp)) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f

            // Emerald dot above the Y fork
            drawCircle(
                color = EmeraldHealthy.copy(alpha = dotAlpha),
                radius = w * 0.075f,
                center = Offset(cx, h * 0.16f)
            )

            // Bold white Y
            val yPath = Path().apply {
                moveTo(w * 0.22f, h * 0.27f)
                lineTo(cx, h * 0.56f)
                lineTo(w * 0.78f, h * 0.27f)
                moveTo(cx, h * 0.56f)
                lineTo(cx, h * 0.88f)
            }
            drawPath(
                path = yPath,
                color = Color.White,
                style = Stroke(
                    width = w * 0.135f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Dual cyan acoustic bars flanking the stem
            drawLine(
                color = CyanTrace,
                start = Offset(w * 0.24f, h * 0.66f),
                end = Offset(w * 0.24f, h * 0.86f),
                strokeWidth = w * 0.105f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = CyanTrace,
                start = Offset(w * 0.76f, h * 0.66f),
                end = Offset(w * 0.76f, h * 0.86f),
                strokeWidth = w * 0.105f,
                cap = StrokeCap.Round
            )
        }
    }
}
