package com.yantrapulse.camera

import android.annotation.SuppressLint
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.atomic.AtomicBoolean
import java.util.regex.Pattern
import kotlin.math.max

data class VisionTelemetry(
    val detectedModelText: String? = null,
    val detectedRatedRpm: Float? = null,
    val detectedWattage: Int? = null,
    val ledBlinkCount: Int = 0,
    val ledBlinkHz: Float = 0f,
    val ledActiveNow: Boolean = false
)

/**
 * CameraX ImageAnalysis pipeline running:
 * 1) ML Kit On-Device Nameplate OCR (extracts model name, rated RPM, wattage)
 * 2) Center-ROI Error LED Blink Counter (detects 0.5-8 Hz fault LED pulses)
 */
class CameraDiagnosticsAnalyzer(
    private val onTelemetryUpdated: (VisionTelemetry) -> Unit
) : ImageAnalysis.Analyzer {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val ocrBusy = AtomicBoolean(false)
    private var lastOcrTimeMs = 0L

    private var currentTelemetry = VisionTelemetry()

    // Error LED pulse tracker over rolling 4-second window
    private val lumaHistory = ArrayDeque<Pair<Long, Float>>(140)
    private var lastPeakState = false
    private val blinkTimestamps = ArrayDeque<Long>(32)

    private val rpmPattern = Pattern.compile("""(\d{3,4})\s*(?:RPM|rpm|r/min)""")
    private val wattPattern = Pattern.compile("""(\d{2,4})\s*(?:W|w|Watts)\b""")

    @Volatile
    var forceOcrNextFrame: Boolean = false

    @SuppressLint("UnsafeOptInUsageError")
    override fun analyze(imageProxy: ImageProxy) {
        val nowMs = System.currentTimeMillis()
        updateLedBlinkDetector(imageProxy, nowMs)

        // Only run ML Kit OCR when user explicitly taps the Nameplate/QR Scan button
        val shouldRunOcr = forceOcrNextFrame
        if (shouldRunOcr && !ocrBusy.get()) {
            val mediaImage = imageProxy.image
            if (mediaImage != null) {
                forceOcrNextFrame = false
                ocrBusy.set(true)
                lastOcrTimeMs = nowMs
                val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                recognizer.process(input)
                    .addOnSuccessListener { visionText ->
                        val raw = visionText.text
                        if (raw.isNotBlank()) {
                            parseNameplate(raw)
                        }
                    }
                    .addOnCompleteListener {
                        ocrBusy.set(false)
                        imageProxy.close()
                    }
                return
            }
        }
        imageProxy.close()
    }

    private fun parseNameplate(rawText: String) {
        val cleanedLines = rawText.lines().map { it.trim() }.filter { it.length >= 4 }
        val rpmMatcher = rpmPattern.matcher(rawText)
        val parsedRpm = if (rpmMatcher.find()) rpmMatcher.group(1)?.toFloatOrNull() else null

        val wattMatcher = wattPattern.matcher(rawText)
        val parsedWatt = if (wattMatcher.find()) wattMatcher.group(1)?.toIntOrNull() else null

        // Prefer alphanumeric model/serial strings (e.g. "BLDC-1400", "CG-400W")
        val modelCandidate = cleanedLines.firstOrNull { line ->
            line.any { it.isLetter() } && line.any { it.isDigit() }
        }

        currentTelemetry = currentTelemetry.copy(
            detectedModelText = modelCandidate ?: currentTelemetry.detectedModelText,
            detectedRatedRpm = parsedRpm ?: currentTelemetry.detectedRatedRpm,
            detectedWattage = parsedWatt ?: currentTelemetry.detectedWattage
        )
        onTelemetryUpdated(currentTelemetry)
    }

    private fun updateLedBlinkDetector(imageProxy: ImageProxy, nowMs: Long) {
        val yPlane = imageProxy.planes.firstOrNull() ?: return
        val buf = yPlane.buffer
        val w = imageProxy.width
        val h = imageProxy.height
        val rowStride = yPlane.rowStride

        // Sample 16x16 ROI in the center AR reticle
        val cx = w / 2
        val cy = h / 2
        var maxLuma = 0f
        var sumLuma = 0f
        var count = 0
        for (y in (cy - 8).coerceAtLeast(0) until (cy + 8).coerceAtMost(h)) {
            for (x in (cx - 8).coerceAtLeast(0) until (cx + 8).coerceAtMost(w)) {
                val idx = y * rowStride + x
                if (idx < buf.limit()) {
                    val luma = (buf.get(idx).toInt() and 0xFF).toFloat()
                    if (luma > maxLuma) maxLuma = luma
                    sumLuma += luma
                    count++
                }
            }
        }
        if (count == 0) return
        val avgLuma = sumLuma / count
        // LED highlight spike relative to surrounding reticle
        val contrast = maxLuma - avgLuma
        lumaHistory.addLast(nowMs to maxLuma)
        while (lumaHistory.isNotEmpty() && nowMs - lumaHistory.first().first > 4000L) {
            lumaHistory.removeFirst()
        }

        val minH = lumaHistory.minOfOrNull { it.second } ?: maxLuma
        val maxH = lumaHistory.maxOfOrNull { it.second } ?: maxLuma
        val swing = maxH - minH
        val isLit = (swing > 35f && maxLuma > minH + 0.65f * swing) || contrast > 45f

        if (isLit && !lastPeakState) {
            blinkTimestamps.addLast(nowMs)
        }
        lastPeakState = isLit

        while (blinkTimestamps.isNotEmpty() && nowMs - blinkTimestamps.first() > 4000L) {
            blinkTimestamps.removeFirst()
        }
        val blinkCount = blinkTimestamps.size
        val blinkHz = if (blinkCount >= 2) {
            val spanSec = max(0.5f, (blinkTimestamps.last() - blinkTimestamps.first()) / 1000f)
            (blinkCount - 1) / spanSec
        } else 0f

        if (blinkCount != currentTelemetry.ledBlinkCount || isLit != currentTelemetry.ledActiveNow) {
            currentTelemetry = currentTelemetry.copy(
                ledBlinkCount = blinkCount,
                ledBlinkHz = blinkHz,
                ledActiveNow = isLit
            )
            onTelemetryUpdated(currentTelemetry)
        }
    }

    fun release() {
        runCatching { recognizer.close() }
    }
}
