package com.yantrapulse.ml

import com.yantrapulse.dsp.DspEngine
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Extracts 64x64 Log-Mel Spectrogram + 13 MFCCs from 48 kHz mono audio,
 * mathematically parity-matched to ml-training/train_mimii_litert.py.
 */
object MelMfccExtractor {

    const val TARGET_SAMPLE_RATE = 16000
    const val FFT_SIZE = 512
    const val HOP_SIZE = 250
    const val NUM_FRAMES = 64
    const val NUM_MELS = 64
    const val NUM_MFCC = 13
    private const val F_MIN = 50f
    private const val F_MAX = 8000f

    private val melFilterbank: Array<FloatArray> by lazy { buildMelFilterbank() }
    private val dctMatrix: Array<FloatArray> by lazy { buildDctMatrix() }

    data class MelAndMfcc(
        val logMelFlat: FloatArray, // [64 * 64] row-major [frame, mel]
        val mfccMean: FloatArray    // [13] mean MFCC across frames
    )

    fun downsample48kTo16k(audio48k: FloatArray): FloatArray {
        val outLen = audio48k.size / 3
        return FloatArray(outLen) { i ->
            val idx = i * 3
            (audio48k[idx] + audio48k[idx + 1] + audio48k[idx + 2]) / 3f
        }
    }

    fun extractFrom16k(audio16k: FloatArray): MelAndMfcc {
        val requiredSamples = (NUM_FRAMES - 1) * HOP_SIZE + FFT_SIZE
        val padded = if (audio16k.size >= requiredSamples) {
            audio16k.copyOfRange(audio16k.size - requiredSamples, audio16k.size)
        } else {
            FloatArray(requiredSamples).also { buf ->
                val offset = requiredSamples - audio16k.size
                audio16k.copyInto(buf, destinationOffset = offset)
            }
        }

        val logMel = FloatArray(NUM_FRAMES * NUM_MELS)
        val mfccSum = FloatArray(NUM_MFCC)
        val frameBuf = FloatArray(FFT_SIZE)
        val frameLogMel = FloatArray(NUM_MELS)

        for (t in 0 until NUM_FRAMES) {
            val start = t * HOP_SIZE
            for (i in 0 until FFT_SIZE) {
                frameBuf[i] = padded[start + i]
            }
            val windowed = DspEngine.applyHannWindow(frameBuf)
            val amp = DspEngine.realFftAmplitude(windowed) // size 257

            for (m in 0 until NUM_MELS) {
                val filter = melFilterbank[m]
                var energy = 0.0
                for (k in amp.indices) {
                    val power = amp[k] * amp[k]
                    energy += power * filter[k]
                }
                val lm = ln(max(energy, 1e-6)).toFloat()
                frameLogMel[m] = lm
                logMel[t * NUM_MELS + m] = lm
            }

            // Orthogonal DCT-II for 13 MFCCs
            for (c in 0 until NUM_MFCC) {
                var acc = 0.0
                val row = dctMatrix[c]
                for (m in 0 until NUM_MELS) {
                    acc += frameLogMel[m] * row[m]
                }
                mfccSum[c] += acc.toFloat()
            }
        }

        // Standardize Log-Mel per clip for robust gain invariance across devices
        var mean = 0.0
        for (v in logMel) mean += v
        mean /= logMel.size
        var varSum = 0.0
        for (v in logMel) {
            val d = v - mean
            varSum += d * d
        }
        val std = max(sqrt(varSum / logMel.size), 1e-4)
        for (i in logMel.indices) {
            logMel[i] = ((logMel[i] - mean) / std).toFloat().coerceIn(-5f, 5f)
        }

        val mfccMean = FloatArray(NUM_MFCC) { mfccSum[it] / NUM_FRAMES }
        return MelAndMfcc(logMelFlat = logMel, mfccMean = mfccMean)
    }

    fun extractFrom48k(audio48k: FloatArray): MelAndMfcc =
        extractFrom16k(downsample48kTo16k(audio48k))

    private fun hzToMel(hz: Float): Float = (2595.0 * log10(1.0 + hz / 700.0)).toFloat()
    private fun melToHz(mel: Float): Float = (700.0 * (10.0.pow(mel / 2595.0) - 1.0)).toFloat()

    private fun buildMelFilterbank(): Array<FloatArray> {
        val numBins = FFT_SIZE / 2 + 1
        val melMin = hzToMel(F_MIN)
        val melMax = hzToMel(F_MAX)
        val melPoints = FloatArray(NUM_MELS + 2) { i ->
            melMin + (melMax - melMin) * i / (NUM_MELS + 1)
        }
        val binPoints = IntArray(NUM_MELS + 2) { i ->
            val hz = melToHz(melPoints[i])
            ((FFT_SIZE + 1) * hz / TARGET_SAMPLE_RATE).toInt().coerceIn(0, numBins - 1)
        }

        return Array(NUM_MELS) { m ->
            val weights = FloatArray(numBins)
            val left = binPoints[m]
            val center = max(left + 1, binPoints[m + 1])
            val right = max(center + 1, binPoints[m + 2])

            for (k in left until center) {
                weights[k] = (k - left).toFloat() / max(1, center - left)
            }
            for (k in center until right) {
                weights[k] = (right - k).toFloat() / max(1, right - center)
            }
            weights
        }
    }

    private fun buildDctMatrix(): Array<FloatArray> {
        val scale0 = sqrt(1.0 / NUM_MELS)
        val scaleK = sqrt(2.0 / NUM_MELS)
        return Array(NUM_MFCC) { c ->
            val s = if (c == 0) scale0 else scaleK
            FloatArray(NUM_MELS) { m ->
                (s * cos(PI * c * (m + 0.5) / NUM_MELS)).toFloat()
            }
        }
    }
}
