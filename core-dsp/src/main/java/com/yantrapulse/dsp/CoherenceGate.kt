package com.yantrapulse.dsp

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Auditorium & environmental noise immunity:
 * 1) Learns rolling pre-contact Room Noise Spectrum N_room(f)
 * 2) Applies floor-clamped spectral subtraction to acoustic frames
 * 3) Computes IMU-Mic Cross-Sensor Coherence in [10 Hz .. f_nyquist_imu]
 * 4) Discriminates narrowband 50Hz / 100Hz India grid electrical hum
 */
class CoherenceGate(private val audioSpectrumSize: Int = 2049) {

    private var ambientNoiseMag = FloatArray(audioSpectrumSize)
    private var ambientFrames = 0

    fun resetAmbient() {
        ambientNoiseMag.fill(0f)
        ambientFrames = 0
    }

    fun updateAmbientNoise(audioAmplitude: FloatArray) {
        if (audioAmplitude.size != ambientNoiseMag.size) {
            ambientNoiseMag = FloatArray(audioAmplitude.size)
            ambientFrames = 0
        }
        ambientFrames++
        val alpha = if (ambientFrames == 1) 1.0f else 0.15f
        for (i in audioAmplitude.indices) {
            ambientNoiseMag[i] = ambientNoiseMag[i] * (1f - alpha) + audioAmplitude[i] * alpha
        }
    }

    fun hasAmbientProfile(): Boolean = ambientFrames > 0

    fun getAmbientNoiseDb(): Float {
        if (ambientFrames == 0) return -60f
        var sumSq = 0.0
        for (v in ambientNoiseMag) sumSq += v * v
        val rms = sqrt(sumSq / max(1, ambientNoiseMag.size)).toFloat()
        return (20f * log10(max(rms, 1e-5f))).coerceIn(-85f, 0f)
    }

    fun subtractRoomNoise(audioAmplitude: FloatArray, overSubtraction: Float = 1.2f): FloatArray {
        if (ambientFrames == 0 || ambientNoiseMag.size != audioAmplitude.size) return audioAmplitude
        return FloatArray(audioAmplitude.size) { i ->
            val cleaned = audioAmplitude[i] - overSubtraction * ambientNoiseMag[i]
            max(cleaned, 0.05f * audioAmplitude[i])
        }
    }

    companion object {
        /**
         * Computes cross-sensor spectral coherence in the shared rotational band [minHz, maxHz].
         * External crowd chatter / PA speakers spike audio without contact IMU energy -> low coherence.
         */
        fun computeImuAudioCoherence(
            imuAmp: FloatArray,
            imuBinHz: Float,
            audioAmp: FloatArray,
            audioBinHz: Float,
            minHz: Float = 10f,
            maxHz: Float = 120f
        ): Float {
            val kMin = max(1, (minHz / imuBinHz).toInt())
            val kMax = min(imuAmp.lastIndex, (maxHz / imuBinHz).toInt())
            if (kMax <= kMin) return 0f

            var imuMax = 1e-6f
            var audMax = 1e-6f
            for (k in kMin..kMax) {
                if (imuAmp[k] > imuMax) imuMax = imuAmp[k]
                val aBin = (k * imuBinHz / audioBinHz).toInt().coerceIn(0, audioAmp.lastIndex)
                if (audioAmp[aBin] > audMax) audMax = audioAmp[aBin]
            }

            // If vibration is negligible, mechanical-acoustic coherence is near zero
            if (imuMax < 0.015f) return 0.1f

            var dot = 0.0
            var normImu = 0.0
            var normAud = 0.0
            for (k in kMin..kMax) {
                val f = k * imuBinHz
                val aFloat = f / audioBinHz
                val a0 = aFloat.toInt().coerceIn(0, audioAmp.lastIndex)
                val a1 = min(a0 + 1, audioAmp.lastIndex)
                val frac = aFloat - a0
                val aVal = (audioAmp[a0] + frac * (audioAmp[a1] - audioAmp[a0])) / audMax
                val iVal = imuAmp[k] / imuMax
                dot += iVal * aVal
                normImu += iVal * iVal
                normAud += aVal * aVal
            }
            val denom = sqrt(normImu * normAud)
            return if (denom > 1e-9) (dot / denom).toFloat().coerceIn(0f, 1f) else 0f
        }

        /**
         * Creates a fused coherent spectrum for fundamental RPM tracking on low frequencies.
         */
        fun buildCoherentImuSpectrum(
            imuAmp: FloatArray,
            imuBinHz: Float,
            audioLowAmp: FloatArray,
            audioLowBinHz: Float,
            maxHz: Float = 180f
        ): FloatArray {
            val out = imuAmp.copyOf()
            val kMax = min(out.lastIndex, (maxHz / imuBinHz).toInt())
            var audPeak = 1e-6f
            for (v in audioLowAmp) if (v > audPeak) audPeak = v

            for (k in 1..kMax) {
                val aIdx = (k * imuBinHz / audioLowBinHz).toInt().coerceIn(0, audioLowAmp.lastIndex)
                val audNorm = audioLowAmp[aIdx] / audPeak
                // Boost peaks corroborated by near-field acoustics, preserve pure IMU otherwise
                out[k] = imuAmp[k] * (0.75f + 0.50f * audNorm)
            }
            return out
        }

        /**
         * Detects harmless 50Hz or 100Hz India grid electromagnetic hum:
         * narrow peak within +/- 1.5 Hz of 50Hz/100Hz AND low impulsive kurtosis (< 3.45).
         */
        fun isMainsElectricalHumOnly(
            imuAmp: FloatArray,
            imuBinHz: Float,
            kurtosis: Float,
            fundamentalHz: Float
        ): Boolean {
            if (kurtosis > 3.45f) return false
            val near50 = abs(fundamentalHz - 50f) <= 1.6f
            val near100 = abs(fundamentalHz - 100f) <= 1.8f
            if (!near50 && !near100) return false

            val center = (fundamentalHz / imuBinHz).toInt().coerceIn(2, imuAmp.lastIndex - 2)
            val peak = imuAmp[center]
            val shoulderAvg = 0.5f * (imuAmp[max(1, center - 4)] + imuAmp[min(imuAmp.lastIndex, center + 4)])
            // Narrowband electromagnetic tone has very sharp Q-factor (> 4x shoulder)
            return peak > shoulderAvg * 4.0f
        }
    }
}
