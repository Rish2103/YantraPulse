package com.yantrapulse.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yantrapulse.dsp.SpectralFrame
import com.yantrapulse.ui.theme.AmberSignal
import com.yantrapulse.ui.theme.AmberSoft
import com.yantrapulse.ui.theme.AmberWarn
import com.yantrapulse.ui.theme.CrimsonAlert
import com.yantrapulse.ui.theme.EmeraldHealthy
import com.yantrapulse.ui.theme.EmeraldTrace
import com.yantrapulse.ui.theme.StripeHairline
import com.yantrapulse.ui.theme.StripeInk
import com.yantrapulse.ui.theme.StripeInkMuted
import com.yantrapulse.ui.theme.StripeInkSecondary
import com.yantrapulse.ui.theme.StripeSurface
import com.yantrapulse.ui.theme.TelemetryBlue

/**
 * 60fps Dual-Channel Oscilloscope Canvas (Stripe-styled):
 * - Crisp 1dp #E3E8EE hairline container on #FFFFFF surface
 * - Upper Panel: IMU Micro-Vibration Waveform + 0-200 Hz FFT Spectrum with 1x/2x/3x markers & RPM
 * - Lower Panel: Acoustic 48kHz Waveform + 20Hz-16kHz FFT Spectrum
 */
@Composable
fun DualSpectrumCanvas(
    frame: SpectralFrame?,
    modifier: Modifier = Modifier,
    expanded: Boolean = false
) {
    val scale = if (expanded) 1.55f else 1f
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(StripeSurface, shape)
            .border(1.dp, StripeHairline, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Channel 1: IMU Vibration
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(EmeraldTrace)
                )
                Text(
                    text = "IMU vibration (0–200 Hz)",
                    color = StripeInk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight(600)
                )
            }
            val rpmText = if (frame != null && frame.harmonics.estimatedRpm > 0f) {
                "${frame.harmonics.estimatedRpm.toInt()} RPM  ·  RMS ${"%.2f".format(frame.imuMetrics.rms)}"
            } else {
                "Waiting for signal"
            }
            Text(
                text = rpmText,
                color = StripeInkSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight(500),
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }

        // IMU Waveform strip
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height((32 * scale).dp)
        ) {
            val midY = size.height / 2f
            drawLine(StripeHairline, Offset(0f, midY), Offset(size.width, midY), strokeWidth = 1f)
            val wave = frame?.imuWaveform ?: return@Canvas
            if (wave.isEmpty()) return@Canvas
            val maxAbs = wave.maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(0.15f) ?: 0.2f
            val path = Path()
            for (i in wave.indices) {
                val x = (i.toFloat() / (wave.size - 1)) * size.width
                val y = midY - (wave[i] / maxAbs) * (size.height * 0.44f)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, EmeraldHealthy, style = Stroke(width = 2f, cap = StrokeCap.Round))
        }

        // IMU FFT Spectrum with 1x / 2x / 3x markers
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height((92 * scale).dp)
        ) {
            for (g in 1..3) {
                val gy = size.height * g / 4f
                drawLine(StripeHairline, Offset(0f, gy), Offset(size.width, gy), 1f)
            }
            val spec = frame?.imuSpectrumDb ?: return@Canvas
            val binHz = frame.imuBinHz.coerceAtLeast(0.1f)
            val maxHz = 200f
            val maxBin = ((maxHz / binHz).toInt()).coerceIn(8, spec.lastIndex)

            val path = Path()
            val fillPath = Path()
            fillPath.moveTo(0f, size.height)
            for (k in 0..maxBin) {
                val x = (k.toFloat() / maxBin) * size.width
                val norm = ((spec[k] + 85f) / 85f).coerceIn(0f, 1f)
                val y = size.height - norm * (size.height * 0.92f)
                if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            fillPath.lineTo(size.width, size.height)
            fillPath.close()

            drawPath(
                fillPath,
                Brush.verticalGradient(listOf(EmeraldTrace.copy(alpha = 0.14f), Color.Transparent))
            )
            drawPath(path, EmeraldHealthy, style = Stroke(width = 2.2f, cap = StrokeCap.Round))

            // Draw 1x / 2x / 3x Harmonic vertical guides
            val f0 = frame.harmonics.fundamentalHz
            if (f0 in 8f..120f) {
                listOf(1 to AmberSignal, 2 to CrimsonAlert, 3 to Color(0xFF9F1239)).forEach { (mult, col) ->
                    val fx = f0 * mult
                    if (fx <= maxHz) {
                        val hx = (fx / maxHz) * size.width
                        drawLine(col.copy(alpha = 0.8f), Offset(hx, 0f), Offset(hx, size.height), strokeWidth = 1.5f)
                        drawCircle(col, radius = 3.5f, center = Offset(hx, 6f))
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = frame?.let {
                    "1x=${"%.1f".format(it.harmonics.fundamentalHz)} Hz  ·  Kurtosis=${"%.2f".format(it.imuMetrics.kurtosis)}  ·  Coherence=${"%.2f".format(it.coherenceScore)}"
                } ?: "1x / 2x / 3x harmonic tracking",
                color = StripeInkMuted,
                fontSize = 11.sp,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            if (frame?.electricalHumDetected == true) {
                StripeStatusPill(
                    text = "50 Hz grid",
                    textColor = AmberWarn,
                    backgroundColor = AmberSoft
                )
            }
        }

        HorizontalDivider(thickness = 1.dp, color = StripeHairline)

        // Channel 2: Acoustic 48kHz
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(TelemetryBlue)
                )
                Text(
                    text = "Acoustic spectrum (20 Hz–16 kHz)",
                    color = StripeInk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight(600)
                )
            }
            val audMeta = frame?.let {
                "Centroid ${it.spectralCentroidHz.toInt()} Hz  ·  Room ${"%.0f".format(it.ambientNoiseDb)} dB"
            } ?: "48 kHz PCM"
            Text(
                text = audMeta,
                color = StripeInkMuted,
                fontSize = 11.sp,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }

        // Acoustic Waveform
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height((28 * scale).dp)
        ) {
            val midY = size.height / 2f
            drawLine(StripeHairline, Offset(0f, midY), Offset(size.width, midY), 1f)
            val wave = frame?.audioWaveform ?: return@Canvas
            if (wave.isEmpty()) return@Canvas
            val maxAbs = wave.maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(0.08f) ?: 0.1f
            val path = Path()
            for (i in wave.indices) {
                val x = (i.toFloat() / (wave.size - 1)) * size.width
                val y = midY - (wave[i] / maxAbs) * (size.height * 0.44f)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, TelemetryBlue, style = Stroke(width = 1.8f, cap = StrokeCap.Round))
        }

        // Acoustic FFT Bars
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height((76 * scale).dp)
        ) {
            val spec = frame?.audioSpectrumDb ?: return@Canvas
            val barCount = 56
            val maxBin = minOf(spec.size - 1, (16000f / frame.audioBinHz.coerceAtLeast(1f)).toInt())
            val barWidth = (size.width / barCount) * 0.65f
            val step = size.width / barCount

            for (b in 0 until barCount) {
                val idx = ((b.toFloat() / barCount) * maxBin).toInt().coerceIn(0, spec.lastIndex)
                val norm = ((spec[idx] + 85f) / 85f).coerceIn(0.03f, 1f)
                val barH = norm * size.height
                val x = b * step
                drawRect(
                    color = if (norm > 0.72f) AmberSignal else TelemetryBlue.copy(alpha = 0.85f),
                    topLeft = Offset(x, size.height - barH),
                    size = Size(barWidth, barH)
                )
            }
        }
    }
}

/**
 * Overlaid Spectrum Comparison Card (Healthy Baseline vs Current Fault Scan).
 */
@Composable
fun OverlaidSpectrumCanvas(
    currentSpectrumDb: List<Float>,
    baselineSpectrumDb: List<Float>?,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(StripeSurface, shape)
            .border(1.dp, StripeHairline, shape)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Vibration FFT overlay (0–200 Hz)",
                color = StripeInk,
                fontSize = 13.sp,
                fontWeight = FontWeight(600)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (baselineSpectrumDb != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(EmeraldHealthy))
                        Text("Healthy", color = EmeraldHealthy, fontSize = 11.sp, fontWeight = FontWeight(500))
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(CrimsonAlert))
                    Text("Current", color = CrimsonAlert, fontSize = 11.sp, fontWeight = FontWeight(500))
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(108.dp)
        ) {
            for (g in 1..3) {
                val y = size.height * g / 4f
                drawLine(StripeHairline, Offset(0f, y), Offset(size.width, y), 1f)
            }
            fun buildSpectrumPath(bins: List<Float>): Path {
                val p = Path()
                if (bins.isEmpty()) return p
                for (i in bins.indices) {
                    val x = (i.toFloat() / (bins.size - 1).coerceAtLeast(1)) * size.width
                    val norm = ((bins[i] + 85f) / 85f).coerceIn(0f, 1f)
                    val y = size.height - norm * (size.height * 0.9f)
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                return p
            }

            if (baselineSpectrumDb != null) {
                drawPath(
                    buildSpectrumPath(baselineSpectrumDb),
                    EmeraldHealthy,
                    style = Stroke(width = 2.4f, cap = StrokeCap.Round)
                )
            }
            drawPath(
                buildSpectrumPath(currentSpectrumDb),
                CrimsonAlert,
                style = Stroke(width = 2.6f, cap = StrokeCap.Round)
            )
        }
    }
}
