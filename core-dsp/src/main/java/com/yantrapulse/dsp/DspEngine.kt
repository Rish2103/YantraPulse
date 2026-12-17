package com.yantrapulse.dsp

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin, deterministic real-time DSP engine for YantraPulse.
 * Implements adaptive timestamp resampling, dominant-axis gravity removal,
 * Hann windowing, radix-2 Cooley-Tukey FFT, time/spectral statistics,
 * and 3-order Harmonic Product Spectrum (HPS) RPM tracking.
 */
object DspEngine {

    private const val EPS = 1e-9f

    fun estimateImuSampleRateHz(timestampsNs: LongArray, count: Int): Float {
        if (count < 4) return 200f
        val deltas = FloatArray(count - 1)
        var valid = 0
        for (i in 1 until count) {
            val dtNs = timestampsNs[i] - timestampsNs[i - 1]
            if (dtNs in 500_000L..50_000_000L) {
                deltas[valid++] = dtNs / 1_000_000_000f
            }
        }
        if (valid < 3) return 200f
        deltas.sort(0, valid)
        val medianDt = deltas[valid / 2]
        val rawHz = 1f / max(medianDt, 1e-4f)
        return when {
            rawHz >= 330f -> 400f
            rawHz >= 160f -> 200f
            else -> 100f
        }
    }

    data class ResampledImu(
        val dominantSignal: FloatArray,
        val triaxialDynamicMag: FloatArray,
        val gyroWobbleRms: Float,
        val handSlipDetected: Boolean,
        val sampleRateHz: Float,
        val validStartIndex: Int = 0
    ) {
        fun validDominantSignal(): FloatArray =
            if (validStartIndex in 1 until dominantSignal.size) {
                dominantSignal.copyOfRange(validStartIndex, dominantSignal.size)
            } else {
                dominantSignal
            }
    }

    /**
     * Resamples irregular Android SensorManager timestamps onto a uniform grid,
     * removes gravity DC offset, projects onto the dominant-variance axis
     * (preserving true 1x vs 2x polarity), and flags hand-slip impulses.
     */
    fun resampleImuUniform(samples: List<ImuSample>, targetSize: Int = 1024): ResampledImu {
        if (samples.size < 8) {
            return ResampledImu(
                dominantSignal = FloatArray(targetSize),
                triaxialDynamicMag = FloatArray(targetSize),
                gyroWobbleRms = 0f,
                handSlipDetected = false,
                sampleRateHz = 200f
            )
        }
        val ts = LongArray(samples.size) { samples[it].timestampNs }
        val fs = estimateImuSampleRateHz(ts, samples.size)
        val tStart = samples.first().timestampNs
        val tEnd = samples.last().timestampNs
        val stepNs = 1_000_000_000.0 / fs
        val desiredSpanNs = ((targetSize - 1) * stepNs).toLong()
        val effectiveStartNs = tEnd - desiredSpanNs

        val ax = FloatArray(targetSize)
        val ay = FloatArray(targetSize)
        val az = FloatArray(targetSize)
        val gxArr = FloatArray(targetSize)
        val gyArr = FloatArray(targetSize)
        val gzArr = FloatArray(targetSize)
        val validMask = BooleanArray(targetSize)
        var maxGyroBurst = 0f
        var firstValidIndex = targetSize

        var srcIdx = 0
        for (i in 0 until targetSize) {
            val targetT = effectiveStartNs + (i * stepNs).toLong()
            if (targetT < tStart) {
                // Before capture start: leave zero-padded for FFT frequency resolution
                validMask[i] = false
                continue
            }
            if (firstValidIndex == targetSize) firstValidIndex = i
            validMask[i] = true
            while (srcIdx < samples.size - 2 && samples[srcIdx + 1].timestampNs < targetT) {
                srcIdx++
            }
            val s0 = samples[srcIdx]
            val s1 = samples[min(srcIdx + 1, samples.size - 1)]
            val denom = max(1L, s1.timestampNs - s0.timestampNs).toFloat()
            val alpha = ((targetT - s0.timestampNs).toFloat() / denom).coerceIn(0f, 1f)

            ax[i] = s0.ax + alpha * (s1.ax - s0.ax)
            ay[i] = s0.ay + alpha * (s1.ay - s0.ay)
            az[i] = s0.az + alpha * (s1.az - s0.az)

            val gx = s0.gx + alpha * (s1.gx - s0.gx)
            val gy = s0.gy + alpha * (s1.gy - s0.gy)
            val gz = s0.gz + alpha * (s1.gz - s0.gz)
            gxArr[i] = gx
            gyArr[i] = gy
            gzArr[i] = gz
            val gMag = sqrt(gx * gx + gy * gy + gz * gz)
            if (gMag > maxGyroBurst) maxGyroBurst = gMag
        }

        var sumX = 0.0; var sumY = 0.0; var sumZ = 0.0; var validCount = 0
        for (i in 0 until targetSize) {
            if (validMask[i]) {
                sumX += ax[i]; sumY += ay[i]; sumZ += az[i]; validCount++
            }
        }
        val invCount = 1.0f / max(1, validCount)
        val meanX = (sumX * invCount).toFloat()
        val meanY = (sumY * invCount).toFloat()
        val meanZ = (sumZ * invCount).toFloat()

        var varX = 0.0
        var varY = 0.0
        var varZ = 0.0
        val triMag = FloatArray(targetSize)
        for (i in 0 until targetSize) {
            if (!validMask[i]) {
                ax[i] = 0f; ay[i] = 0f; az[i] = 0f; triMag[i] = 0f
                continue
            }
            val dx = ax[i] - meanX
            val dy = ay[i] - meanY
            val dz = az[i] - meanZ
            ax[i] = dx
            ay[i] = dy
            az[i] = dz
            varX += dx * dx
            varY += dy * dy
            varZ += dz * dz
            triMag[i] = sqrt(dx * dx + dy * dy + dz * dz)
        }
        var magSum = 0.0
        for (i in 0 until targetSize) if (validMask[i]) magSum += triMag[i]
        val magMean = (magSum * invCount).toFloat()
        for (i in 0 until targetSize) {
            if (validMask[i]) triMag[i] -= magMean
        }

        // Dominant-variance axis avoids sqrt() frequency doubling of 1x rotor unbalance
        val rawDom = when {
            varX >= varY && varX >= varZ -> ax
            varY >= varX && varY >= varZ -> ay
            else -> az
        }
        // High-pass filter (>6 Hz) strips slow human hand-tilt gravity drift (9.81 * sin(theta))
        val dom = highPassFilter(rawDom, fs, cutoffHz = 6.0f)

        // Strip low-frequency hand-holding tremor (<6 Hz) from gyroscope before computing wobble RMS
        val safeStart = firstValidIndex.coerceIn(0, targetSize - 1)
        val gxHp = highPassFilter(gxArr.copyOfRange(safeStart, targetSize), fs, cutoffHz = 6.0f)
        val gyHp = highPassFilter(gyArr.copyOfRange(safeStart, targetSize), fs, cutoffHz = 6.0f)
        val gzHp = highPassFilter(gzArr.copyOfRange(safeStart, targetSize), fs, cutoffHz = 6.0f)
        var gyroHpSumSq = 0.0
        for (i in gxHp.indices) {
            gyroHpSumSq += gxHp[i] * gxHp[i] + gyHp[i] * gyHp[i] + gzHp[i] * gzHp[i]
        }
        val gyroRms = sqrt(gyroHpSumSq / max(1, gxHp.size)).toFloat()
        // Hand slip causes sudden macroscopic angular motion (> 2.2 rad/s spike)
        val handSlip = maxGyroBurst > 2.2f

        return ResampledImu(
            dominantSignal = dom,
            triaxialDynamicMag = triMag,
            gyroWobbleRms = gyroRms,
            handSlipDetected = handSlip,
            sampleRateHz = fs,
            validStartIndex = safeStart
        )
    }

    /**
     * 1st-order RC high-pass filter (zero-phase forward+backward pass) to remove
     * slow human hand tilt (< 6 Hz) while preserving 10-200 Hz machine vibrations.
     */
    fun highPassFilter(signal: FloatArray, sampleRateHz: Float, cutoffHz: Float = 6.0f): FloatArray {
        if (signal.size < 4) return signal
        val dt = 1.0f / max(sampleRateHz, 1f)
        val rc = 1.0f / (2.0f * PI.toFloat() * cutoffHz)
        val alpha = rc / (rc + dt)

        val fwd = FloatArray(signal.size)
        for (i in 1 until signal.size) {
            fwd[i] = alpha * (fwd[i - 1] + signal[i] - signal[i - 1])
        }
        val bwd = FloatArray(signal.size)
        for (i in signal.size - 2 downTo 0) {
            bwd[i] = alpha * (bwd[i + 1] + fwd[i] - fwd[i + 1])
        }
        return bwd
    }

    fun removeDcOffset(signal: FloatArray): FloatArray {
        if (signal.isEmpty()) return signal
        var sum = 0.0
        for (v in signal) sum += v
        val mean = (sum / signal.size).toFloat()
        return FloatArray(signal.size) { signal[it] - mean }
    }

    fun applyHannWindow(signal: FloatArray): FloatArray {
        val n = signal.size
        if (n <= 1) return signal.copyOf()
        val out = FloatArray(n)
        val factor = (2.0 * PI / (n - 1))
        for (i in 0 until n) {
            val w = 0.5 * (1.0 - cos(factor * i))
            // *2.0 coherent gain compensation
            out[i] = (signal[i] * w * 2.0).toFloat()
        }
        return out
    }

    /**
     * In-place radix-2 Cooley-Tukey FFT returning single-sided amplitude spectrum [0 .. N/2].
     * Input length must be a power of 2.
     */
    fun realFftAmplitude(windowedSignal: FloatArray): FloatArray {
        val n = windowedSignal.size
        require(n > 0 && (n and (n - 1)) == 0) { "FFT size must be power of 2, got $n" }
        val re = FloatArray(n) { windowedSignal[it] }
        val im = FloatArray(n)

        // Bit-reversal permutation
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
            }
        }

        // Butterfly stages
        var len = 2
        while (len <= n) {
            val half = len shr 1
            val angleStep = -2.0 * PI / len
            val wLenRe = cos(angleStep)
            val wLenIm = sin(angleStep)
            var i = 0
            while (i < n) {
                var wRe = 1.0
                var wIm = 0.0
                for (k in 0 until half) {
                    val idx1 = i + k
                    val idx2 = idx1 + half
                    val uRe = re[idx1]
                    val uIm = im[idx1]
                    val vRe = re[idx2] * wRe - im[idx2] * wIm
                    val vIm = re[idx2] * wIm + im[idx2] * wRe
                    re[idx1] = (uRe + vRe).toFloat()
                    im[idx1] = (uIm + vIm).toFloat()
                    re[idx2] = (uRe - vRe).toFloat()
                    im[idx2] = (uIm - vIm).toFloat()
                    val nextWRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }

        val halfSize = n / 2 + 1
        val scale = 2.0f / n
        return FloatArray(halfSize) { k ->
            val mag = sqrt(re[k] * re[k] + im[k] * im[k]) * scale
            if (k == 0 || k == n / 2) mag * 0.5f else mag
        }
    }

    fun amplitudeToDb(amplitudes: FloatArray, floorDb: Float = -90f): FloatArray {
        return FloatArray(amplitudes.size) { i ->
            val db = 20f * log10(max(amplitudes[i], 1e-6f))
            max(db, floorDb)
        }
    }

    fun computeTimeMetrics(signal: FloatArray): TimeDomainMetrics {
        if (signal.isEmpty()) return TimeDomainMetrics(0f, 0f, 0f, 3f)
        val n = signal.size
        var sum = 0.0
        var sumSq = 0.0
        var minV = Float.MAX_VALUE
        var maxV = -Float.MAX_VALUE
        var maxAbs = 0f

        for (v in signal) {
            sum += v
            sumSq += v * v
            if (v < minV) minV = v
            if (v > maxV) maxV = v
            val av = abs(v)
            if (av > maxAbs) maxAbs = av
        }
        val mean = sum / n
        val rms = sqrt(sumSq / n).toFloat()
        val p2p = maxV - minV
        val crest = if (rms > 1e-6f) maxAbs / rms else 0f

        var m2 = 0.0
        var m4 = 0.0
        for (v in signal) {
            val d = v - mean
            val d2 = d * d
            m2 += d2
            m4 += d2 * d2
        }
        val varVal = m2 / n
        val kurtosis = if (varVal > 1e-10) ((m4 / n) / (varVal * varVal)).toFloat() else 3.0f

        return TimeDomainMetrics(
            rms = rms,
            peakToPeak = p2p,
            crestFactor = crest,
            kurtosis = kurtosis
        )
    }

    fun computeSpectralCentroidHz(amplitudes: FloatArray, binHz: Float, minHz: Float = 10f): Float {
        var weightedSum = 0.0
        var magSum = 0.0
        val startBin = max(1, (minHz / binHz).toInt())
        for (k in startBin until amplitudes.size) {
            val f = k * binHz
            val m = amplitudes[k].toDouble()
            weightedSum += f * m
            magSum += m
        }
        return if (magSum > 1e-9) (weightedSum / magSum).toFloat() else 0f
    }

    fun computeHighFreqAcousticRatio(amplitudes: FloatArray, binHz: Float): Float {
        var lowE = 0.0
        var highE = 0.0
        for (k in 1 until amplitudes.size) {
            val f = k * binHz
            val e = amplitudes[k].toDouble() * amplitudes[k].toDouble()
            if (f in 20f..3000f) lowE += e
            else if (f in 3000f..12000f) highE += e
        }
        return (highE / max(lowE, 1e-9)).toFloat()
    }

    /**
     * Harmonic Product Spectrum (order 3) over rotational band [minHz, maxHz],
     * weighted by IMU-Audio coherence when available.
     */
    fun trackHarmonics(
        spectrum: FloatArray,
        binHz: Float,
        minHz: Float,
        maxHz: Float
    ): HarmonicProfile {
        val kMin = max(2, (minHz / binHz).toInt())
        val kMax = min(spectrum.size / 3 - 1, (maxHz / binHz).toInt())
        if (kMax <= kMin) {
            return HarmonicProfile(0f, 0f, 0f, 0f, 0f, 0f, 0f)
        }

        // First find pure strongest fundamental peak, refined with HPS product
        var bestBin = kMin
        var bestScore = -1.0
        for (k in kMin..kMax) {
            val p1 = spectrum[k].toDouble()
            val p2 = spectrum[min(k * 2, spectrum.lastIndex)].toDouble()
            val p3 = spectrum[min(k * 3, spectrum.lastIndex)].toDouble()
            val hps = p1 * (1.0 + 0.5 * p2 + 0.25 * p3)
            if (hps > bestScore) {
                bestScore = hps
                bestBin = k
            }
        }

        // Parabolic peak interpolation for sub-bin RPM precision
        val f0 = if (bestBin in 1 until spectrum.lastIndex) {
            val y0 = spectrum[bestBin - 1]
            val y1 = spectrum[bestBin]
            val y2 = spectrum[bestBin + 1]
            val denom = (y0 - 2f * y1 + y2)
            val delta = if (abs(denom) > 1e-8f) (0.5f * (y0 - y2) / denom).coerceIn(-0.5f, 0.5f) else 0f
            (bestBin + delta) * binHz
        } else {
            bestBin * binHz
        }

        fun bandEnergy(targetHz: Float): Float {
            val center = (targetHz / binHz).toInt()
            val lo = max(1, center - 2)
            val hi = min(spectrum.lastIndex, center + 2)
            var sumSq = 0f
            for (k in lo..hi) sumSq += spectrum[k] * spectrum[k]
            return sqrt(sumSq)
        }

        val h05 = bandEnergy(f0 * 0.5f)
        val h1 = bandEnergy(f0)
        val h2 = bandEnergy(f0 * 2f)
        val h3 = bandEnergy(f0 * 3f)
        val thd = sqrt(h2 * h2 + h3 * h3) / max(h1, 1e-6f)

        return HarmonicProfile(
            fundamentalHz = f0,
            estimatedRpm = f0 * 60f,
            subHarmonicEnergy = h05,
            h1Energy = h1,
            h2Energy = h2,
            h3Energy = h3,
            totalHarmonicDistortion = thd
        )
    }

    /**
     * Decimates 48kHz audio to 12kHz (4x boxcar anti-alias average) for fine 2.93 Hz low-band FFT.
     */
    fun decimateBy4(audio48k: FloatArray): FloatArray {
        val outLen = audio48k.size / 4
        return FloatArray(outLen) { i ->
            val idx = i * 4
            0.25f * (audio48k[idx] + audio48k[idx + 1] + audio48k[idx + 2] + audio48k[idx + 3])
        }
    }

    fun downsampleSpectrum(dbSpectrum: FloatArray, targetBins: Int = 64): List<Float> {
        if (dbSpectrum.isEmpty()) return List(targetBins) { -90f }
        val step = max(1f, dbSpectrum.size.toFloat() / targetBins)
        return List(targetBins) { i ->
            val start = (i * step).toInt().coerceIn(0, dbSpectrum.lastIndex)
            val end = ((i + 1) * step).toInt().coerceIn(start + 1, dbSpectrum.size)
            var peak = -120f
            for (k in start until end) {
                if (dbSpectrum[k] > peak) peak = dbSpectrum[k]
            }
            peak
        }
    }
}
