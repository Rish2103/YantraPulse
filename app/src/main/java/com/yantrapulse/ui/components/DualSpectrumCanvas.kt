package com.yantrapulse.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yantrapulse.dsp.SpectralFrame
import com.yantrapulse.ui.theme.AmberWarn
import com.yantrapulse.ui.theme.BorderSubtle
import com.yantrapulse.ui.theme.CrimsonAlert
import com.yantrapulse.ui.theme.CyanTrace
import com.yantrapulse.ui.theme.EmeraldHealthy
import com.yantrapulse.ui.theme.PanelSurface
import com.yantrapulse.ui.theme.TextSecondary

/**
 * 60fps Dual-Channel Oscilloscope Canvas:
 * - Upper Panel: IMU Micro-Vibration Waveform + 0-200 Hz FFT Spectrum with 1x/2x/3x markers & RPM
 * - Lower Panel: Acoustic 48kHz Waveform + 20Hz-16kHz FFT Spectrum + 50Hz Grid marker
 */
@Composable
fun DualSpectrumCanvas(
    frame: SpectralFrame?,
    modifier: Modifier = Modifier,
    expanded: Boolean = false
) {
    val scale = if (expanded) 1.55f else 1f
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PanelSurface, RoundedCornerShape(16.dp))
            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Channel 1: IMU Vibration
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "IMU VIBRATION (0–200 Hz)",
                color = EmeraldHealthy,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            val rpmText = if (frame != null && frame.harmonics.estimatedRpm > 0f) {
                "${frame.harmonics.estimatedRpm.toInt()} RPM  •  RMS ${"%.2f".format(frame.imuMetrics.rms)}"
            } else {
                "Waiting for signal..."
            }
            Text(text = rpmText, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }

        // IMU Waveform strip
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height((34 * scale).dp)
        ) {
            val midY = size.height / 2f
            drawLine(BorderSubtle, Offset(0f, midY), Offset(size.width, midY), strokeWidth = 1f)
            val wave = frame?.imuWaveform ?: return@Canvas
            if (wave.isEmpty()) return@Canvas
            val maxAbs = wave.maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(0.15f) ?: 0.2f
            val path = Path()
            for (i in wave.indices) {
                val x = (i.toFloat() / (wave.size - 1)) * size.width
                val y = midY - (wave[i] / maxAbs) * (size.height * 0.44f)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, EmeraldHealthy, style = Stroke(width = 2.2f, cap = StrokeCap.Round))
        }

        // IMU FFT Spectrum with 1x / 2x / 3x markers
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height((92 * scale).dp)
        ) {
            val gridColor = BorderSubtle.copy(alpha = 0.6f)
            for (g in 1..3) {
                val gy = size.height * g / 4f
                drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), 1f)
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
                Brush.verticalGradient(listOf(EmeraldHealthy.copy(alpha = 0.35f), Color.Transparent))
            )
            drawPath(path, EmeraldHealthy, style = Stroke(width = 2.6f, cap = StrokeCap.Round))

            // Draw 1x / 2x / 3x Harmonic vertical guides
            val f0 = frame.harmonics.fundamentalHz
            if (f0 in 8f..120f) {
                listOf(1 to AmberWarn, 2 to CrimsonAlert, 3 to Color(0xFFFB7185)).forEach { (mult, col) ->
                    val fx = f0 * mult
                    if (fx <= maxHz) {
                        val hx = (fx / maxHz) * size.width
                        drawLine(col.copy(alpha = 0.85f), Offset(hx, 0f), Offset(hx, size.height), strokeWidth = 2f)
                        drawCircle(col, radius = 4.5f, center = Offset(hx, 8f))
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = frame?.let {
                    "1x=${"%.1f".format(it.harmonics.fundamentalHz)}Hz  •  Kurtosis=${"%.2f".format(it.imuMetrics.kurtosis)}  •  Coherence=${"%.2f".format(it.coherenceScore)}"
                } ?: "1x / 2x / 3x Harmonic Tracking",
                color = TextSecondary,
                fontSize = 10.sp
            )
            if (frame?.electricalHumDetected == true) {
                Text("50Hz GRID", color = AmberWarn, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Channel 2: Acoustic 48kHz
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "ACOUSTIC SPECTRUM (20 Hz–16 kHz)",
                color = CyanTrace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            val audMeta = frame?.let {
                "Centroid ${it.spectralCentroidHz.toInt()} Hz  •  Room ${"%.0f".format(it.ambientNoiseDb)} dB"
            } ?: "48 kHz PCM"
            Text(text = audMeta, color = TextSecondary, fontSize = 10.sp)
        }

        // Acoustic Waveform
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height((30 * scale).dp)
        ) {
            val midY = size.height / 2f
            drawLine(BorderSubtle, Offset(0f, midY), Offset(size.width, midY), 1f)
            val wave = frame?.audioWaveform ?: return@Canvas
            if (wave.isEmpty()) return@Canvas
            val maxAbs = wave.maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(0.08f) ?: 0.1f
            val path = Path()
            for (i in wave.indices) {
                val x = (i.toFloat() / (wave.size - 1)) * size.width
                val y = midY - (wave[i] / maxAbs) * (size.height * 0.44f)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, CyanTrace, style = Stroke(width = 2f, cap = StrokeCap.Round))
        }

        // Acoustic FFT Bars
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height((78 * scale).dp)
        ) {
            val spec = frame?.audioSpectrumDb ?: return@Canvas
            val barCount = 56
            val maxBin = minOf(spec.size - 1, (16000f / frame.audioBinHz.coerceAtLeast(1f)).toInt())
            val barWidth = (size.width / barCount) * 0.68f
            val step = size.width / barCount

            for (b in 0 until barCount) {
                val idx = ((b.toFloat() / barCount) * maxBin).toInt().coerceIn(0, spec.lastIndex)
                val norm = ((spec[idx] + 85f) / 85f).coerceIn(0.03f, 1f)
                val barH = norm * size.height
                val x = b * step
                drawRect(
                    color = if (norm > 0.72f) AmberWarn else CyanTrace.copy(alpha = 0.88f),
                    topLeft = Offset(x, size.height - barH),
                    size = androidx.compose.ui.geometry.Size(barWidth, barH)
                )
            }
        }
    }
}

/**
 * Overlaid Spectrum Comparison Card (Green Healthy Baseline vs Red Current Fault Scan).
 */
@Composable
fun OverlaidSpectrumCanvas(
    currentSpectrumDb: List<Float>,
    baselineSpectrumDb: List<Float>?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PanelSurface, RoundedCornerShape(14.dp))
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Vibration FFT Overlay (0–200 Hz)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (baselineSpectrumDb != null) {
                    Text("● Healthy", color = EmeraldHealthy, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Text("● Current", color = CrimsonAlert, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(108.dp)
        ) {
            for (g in 1..3) {
                val y = size.height * g / 4f
                drawLine(BorderSubtle.copy(alpha = 0.6f), Offset(0f, y), Offset(size.width, y), 1f)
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
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                )
            }
            drawPath(
                buildSpectrumPath(currentSpectrumDb),
                CrimsonAlert,
                style = Stroke(width = 3.4f, cap = StrokeCap.Round)
            )
        }
    }
}
