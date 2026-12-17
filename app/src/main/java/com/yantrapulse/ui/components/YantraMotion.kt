package com.yantrapulse.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.LocalLaundryService
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yantrapulse.dsp.MachineCategory
import com.yantrapulse.ui.theme.AmberWarn
import com.yantrapulse.ui.theme.EmeraldHealthy
import com.yantrapulse.ui.theme.EmeraldTrace
import com.yantrapulse.ui.theme.StripeBlurple
import com.yantrapulse.ui.theme.StripeBlurplePressed
import com.yantrapulse.ui.theme.StripeHairline
import com.yantrapulse.ui.theme.StripeHairlineStrong
import com.yantrapulse.ui.theme.StripeInk
import com.yantrapulse.ui.theme.StripeOnPrimary
import com.yantrapulse.ui.theme.StripeSurface
import com.yantrapulse.ui.theme.TelemetryBlue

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
 * Instant pointer-down tactile feedback with critically damped spring settle
 * (DampingRatioNoBouncy) and integrated haptic confirmation.
 */
fun Modifier.tactileClick(
    enabled: Boolean = true,
    strongHaptic: Boolean = false,
    pressedScale: Float = 0.98f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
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
 * Stripe-styled architectural surface card: pure white (#FFFFFF) with crisp 1dp #E3E8EE hairline.
 */
@Composable
fun StripeCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    backgroundColor: Color = StripeSurface,
    borderColor: Color = StripeHairline,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor, shape)
            .border(1.dp, borderColor, shape),
        content = content
    )
}

/**
 * Stripe primary CTA pill (#635BFF) with instant press state and spring tactile settle.
 */
@Composable
fun StripePrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = StripeBlurple,
    pressedColor: Color = StripeBlurplePressed,
    contentColor: Color = StripeOnPrimary,
    height: Dp = 44.dp,
    cornerRadius: Dp = 50.dp,
    strongHaptic: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.98f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "primaryBtnScale"
    )
    val bg by animateColorAsState(
        targetValue = when {
            !enabled -> containerColor.copy(alpha = 0.45f)
            isPressed -> pressedColor
            else -> containerColor
        },
        animationSpec = tween(120),
        label = "primaryBtnBg"
    )
    val haptic = rememberHapticAction()
    val shape = RoundedCornerShape(cornerRadius)

    Row(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bg, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled
            ) {
                haptic(strongHaptic)
                onClick()
            }
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * Stripe secondary outlined button (#FFFFFF surface with 1dp #CBD5E1 stroke).
 */
@Composable
fun StripeSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 44.dp,
    cornerRadius: Dp = 50.dp,
    content: @Composable RowScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Row(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(StripeSurface, shape)
            .border(1.dp, StripeHairlineStrong, shape)
            .tactileClick(enabled = enabled) { onClick() }
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * Quiet semantic status pill with subtle tinted background and crisp label.
 */
@Composable
fun StripeStatusPill(
    text: String,
    textColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        color = textColor,
        fontSize = 11.sp,
        fontWeight = FontWeight(500),
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(backgroundColor)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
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
    MachineCategory.FAN -> StripeBlurple
    MachineCategory.WATER_PUMP -> TelemetryBlue
    MachineCategory.AIR_CONDITIONER -> StripeBlurple
    MachineCategory.WASHING_MACHINE -> StripeInk
    MachineCategory.REFRIGERATOR -> EmeraldHealthy
    MachineCategory.TWO_WHEELER -> AmberWarn
}

/**
 * Vector-crisp YantraPulse "Y" emblem styled in Stripe's palette:
 * crisp white squircle with 1dp #E3E8EE hairline, Deep Slate Y, Blurple acoustic bars,
 * and Emerald telemetry dot.
 */
@Composable
fun YantraLogoMark(modifier: Modifier = Modifier.size(36.dp)) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(StripeSurface, shape)
            .border(1.dp, StripeHairline, shape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(7.dp)) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f

            // Emerald telemetry dot above the Y fork
            drawCircle(
                color = EmeraldTrace,
                radius = w * 0.08f,
                center = Offset(cx, h * 0.16f)
            )

            // Deep Slate Ink geometric Y
            val yPath = Path().apply {
                moveTo(w * 0.22f, h * 0.27f)
                lineTo(cx, h * 0.56f)
                lineTo(w * 0.78f, h * 0.27f)
                moveTo(cx, h * 0.56f)
                lineTo(cx, h * 0.88f)
            }
            drawPath(
                path = yPath,
                color = StripeInk,
                style = Stroke(
                    width = w * 0.135f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Dual Stripe Blurple acoustic bars flanking the stem
            drawLine(
                color = StripeBlurple,
                start = Offset(w * 0.24f, h * 0.66f),
                end = Offset(w * 0.24f, h * 0.86f),
                strokeWidth = w * 0.105f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = StripeBlurple,
                start = Offset(w * 0.76f, h * 0.66f),
                end = Offset(w * 0.76f, h * 0.86f),
                strokeWidth = w * 0.105f,
                cap = StrokeCap.Round
            )
        }
    }
}
