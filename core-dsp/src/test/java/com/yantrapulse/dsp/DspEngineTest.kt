package com.yantrapulse.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class DspEngineTest {

    @Test
    fun `resampleImuUniform handles variable 400Hz timestamps and detects 25Hz fundamental RPM`() {
        val rng = Random(42)
        val samples = mutableListOf<ImuSample>()
        var tNs = 0L
        val freqHz = 25.0 // 1500 RPM
        // 1200 jittered samples (~2.5ms +/- 0.6ms jitter -> ~400 Hz)
        for (i in 0 until 1200) {
            val tSec = tNs / 1_000_000_000.0
            // Dominant vibration along Y axis + constant 9.81 gravity on Z
            val ay = (0.45 * sin(2.0 * PI * freqHz * tSec) + 0.08 * sin(2.0 * PI * 50.0 * tSec)).toFloat()
            val ax = 0.03f * sin(2.0 * PI * freqHz * tSec).toFloat()
            val az = 9.81f + 0.01f * rng.nextFloat()
            samples += ImuSample(tNs, ax, ay, az, gx = 0.02f, gy = 0.01f, gz = 0.01f)
            val dtNs = (2_500_000L + rng.nextLong(-500_000L, 500_000L))
            tNs += dtNs
        }

        val resampled = DspEngine.resampleImuUniform(samples, targetSize = 1024)
        assertEquals(400f, resampled.sampleRateHz, 1f)
        assertFalse(resampled.handSlipDetected)

        val windowed = DspEngine.applyHannWindow(resampled.dominantSignal)
        val spectrum = DspEngine.realFftAmplitude(windowed)
        val binHz = resampled.sampleRateHz / 1024f
        val harmonics = DspEngine.trackHarmonics(spectrum, binHz, 10f, 120f)

        assertEquals(25.0f, harmonics.fundamentalHz, 1.0f)
        assertEquals(1500f, harmonics.estimatedRpm, 60f)
        assertTrue("Expected H1 > H2 for pure 1x unbalance", harmonics.h1Energy > harmonics.h2Energy * 2f)
    }

    @Test
    fun `kurtosis and crest factor spike cleanly on bearing impact impulses`() {
        val rng = Random(7)
        val n = 1024
        val healthy = FloatArray(n) { (0.1f * sin(2.0 * PI * 25.0 * it / 400.0) + 0.03f * (rng.nextFloat() - 0.5f)).toFloat() }
        val bearingFault = healthy.copyOf()
        // Periodic micro-spall impacts every 80 samples
        for (i in 20 until n step 80) {
            bearingFault[i] += 1.4f
            if (i + 1 < n) bearingFault[i + 1] -= 0.7f
        }

        val healthyMetrics = DspEngine.computeTimeMetrics(healthy)
        val faultMetrics = DspEngine.computeTimeMetrics(bearingFault)

        assertTrue("Healthy kurtosis (${healthyMetrics.kurtosis}) should be < 3.5", healthyMetrics.kurtosis < 3.5f)
        assertTrue("Bearing fault kurtosis (${faultMetrics.kurtosis}) should be > 4.5", faultMetrics.kurtosis > 4.5f)
        assertTrue("Bearing fault crest (${faultMetrics.crestFactor}) > healthy (${healthyMetrics.crestFactor})",
            faultMetrics.crestFactor > healthyMetrics.crestFactor + 1.5f)
    }

    @Test
    fun `coherence gate rejects audio-only speech spike when IMU is calm`() {
        val imuBinHz = 400f / 1024f
        val audBinHz = 48000f / 4096f
        val imuAmp = FloatArray(513) { 0.002f }
        val audAmp = FloatArray(2049) { 0.002f }
        // Loud 80Hz external noise in Mic only
        val aud80Bin = (80f / audBinHz).toInt()
        audAmp[aud80Bin] = 0.8f

        val coh = CoherenceGate.computeImuAudioCoherence(imuAmp, imuBinHz, audAmp, audBinHz)
        assertTrue("External audio-only noise should yield very low coherence ($coh)", coh < 0.25f)
    }

    @Test
    fun `50Hz narrowband mains electrical hum is separated from mechanical unbalance`() {
        val binHz = 400f / 1024f
        val imuAmp = FloatArray(513) { 0.005f }
        val bin50 = (50f / binHz).toInt()
        imuAmp[bin50] = 0.12f

        val isHum = CoherenceGate.isMainsElectricalHumOnly(
            imuAmp = imuAmp,
            imuBinHz = binHz,
            kurtosis = 2.95f,
            fundamentalHz = 50.0f
        )
        assertTrue("Narrowband 50Hz low-kurtosis tone should be classified as electrical hum", isHum)
    }

    @Test
    fun `mode A baseline drift flags paperclip 1x unbalance deterministically`() {
        val binHzImu = 400f / 1024f
        val binHzAud = 48000f / 4096f
        val imuSpecHealthy = FloatArray(513) { -70f }
        val audSpecHealthy = FloatArray(2049) { -70f }

        val baseline = BaselineProfile(
            applianceId = 1L,
            category = MachineCategory.FAN,
            capturedAtMs = 0L,
            imuRms = 0.08f,
            imuPeakToPeak = 0.25f,
            imuKurtosis = 2.9f,
            gyroWobbleRms = 0.015f,
            fundamentalHz = 24f,
            h1Energy = 0.05f,
            h2Energy = 0.01f,
            h3Energy = 0.005f,
            spectralCentroidHz = 650f,
            imuSpectrumDbDownsampled = DspEngine.downsampleSpectrum(imuSpecHealthy, 64),
            audioSpectrumDbDownsampled = DspEngine.downsampleSpectrum(audSpecHealthy, 64)
        )

        val healthyFrame = SpectralFrame(
            imuSampleRateHz = 400f,
            imuWaveform = FloatArray(128),
            audioWaveform = FloatArray(128),
            imuSpectrumDb = imuSpecHealthy,
            imuBinHz = binHzImu,
            audioSpectrumDb = audSpecHealthy,
            audioBinHz = binHzAud,
            imuMetrics = TimeDomainMetrics(0.085f, 0.26f, 2.8f, 2.95f),
            audioMetrics = TimeDomainMetrics(0.04f, 0.12f, 3.0f, 3.0f),
            gyroWobbleRms = 0.016f,
            spectralCentroidHz = 670f,
            highFreqAcousticRatio = 0.08f,
            harmonics = HarmonicProfile(24f, 1440f, 0.003f, 0.052f, 0.011f, 0.005f, 0.23f),
            coherenceScore = 0.85f,
            ambientNoiseDb = -46f,
            isCoupled = true,
            handSlipDetected = false,
            electricalHumDetected = false,
            mfccSummary = FloatArray(13)
        )

        val healthyDiag = PhysicsFaultScorer.score(
            category = MachineCategory.FAN,
            frame = healthyFrame,
            baseline = baseline,
            liteRtAnomalyScore = 0.08f,
            liteRtClassProbs = mapOf(FaultClass.HEALTHY to 0.92f)
        )
        assertTrue("Healthy fan score (${healthyDiag.healthScore}) should be >= 85", healthyDiag.healthScore >= 85)
        assertEquals(FaultClass.HEALTHY, healthyDiag.primaryFault)

        // Simulate paperclip clipped to one fan blade: 1x harmonic + RMS surge + gyro wobble
        val faultFrame = healthyFrame.copy(
            imuMetrics = TimeDomainMetrics(0.62f, 1.95f, 3.1f, 3.2f),
            gyroWobbleRms = 0.13f,
            harmonics = HarmonicProfile(23.5f, 1410f, 0.01f, 0.55f, 0.06f, 0.02f, 0.11f),
            coherenceScore = 0.92f
        )

        val faultDiag = PhysicsFaultScorer.score(
            category = MachineCategory.FAN,
            frame = faultFrame,
            baseline = baseline,
            liteRtAnomalyScore = 0.84f,
            liteRtClassProbs = mapOf(FaultClass.ROTOR_UNBALANCE to 0.88f)
        )
        assertTrue("Faulted fan score (${faultDiag.healthScore}) should be <= 55", faultDiag.healthScore <= 55)
        assertEquals(FaultClass.ROTOR_UNBALANCE, faultDiag.primaryFault)
        assertTrue("1x dB drift should exceed +12 dB", (faultDiag.evidence.deltaH1Db ?: 0f) >= 12f)
    }

    @Test
    fun `short 1s IMU capture preserves exact 25Hz frequency without stretching artifact`() {
        val samples = mutableListOf<ImuSample>()
        var tNs = 0L
        for (i in 0 until 400) { // Only 1.0s at 400Hz (< 2.56s FFT window)
            val tSec = tNs / 1_000_000_000.0
            val ay = (0.40 * sin(2.0 * PI * 25.0 * tSec)).toFloat()
            samples += ImuSample(tNs, 0f, ay, 9.81f)
            tNs += 2_500_000L
        }
        val resampled = DspEngine.resampleImuUniform(samples, targetSize = 1024)
        val spectrum = DspEngine.realFftAmplitude(DspEngine.applyHannWindow(resampled.dominantSignal))
        val harmonics = DspEngine.trackHarmonics(spectrum, resampled.sampleRateHz / 1024f, 10f, 120f)
        assertEquals(25.0f, harmonics.fundamentalHz, 1.0f)

        val validMetrics = DspEngine.computeTimeMetrics(resampled.validDominantSignal())
        assertTrue("Valid-slice kurtosis (${validMetrics.kurtosis}) should not be inflated by zero-padding", validMetrics.kurtosis < 2.5f)
    }

    @Test
    fun `working refrigerator with hand-held gyro tremor and refrigerant hiss scores healthy`() {
        val samples = mutableListOf<ImuSample>()
        var tNs = 0L
        for (i in 0 until 1100) {
            val tSec = tNs / 1_000_000_000.0
            // Normal 50Hz compressor vibration + 2.5Hz hand-holding gyro tremor
            val ay = (0.14 * sin(2.0 * PI * 50.0 * tSec)).toFloat()
            val gx = (0.16 * sin(2.0 * PI * 2.5 * tSec)).toFloat()
            samples += ImuSample(tNs, 0.01f, ay, 9.81f, gx = gx, gy = 0.04f, gz = 0.02f)
            tNs += 2_500_000L
        }
        val resampled = DspEngine.resampleImuUniform(samples, targetSize = 1024)
        assertTrue("6Hz HPF should strip hand-holding gyro tremor (${resampled.gyroWobbleRms})", resampled.gyroWobbleRms < 0.03f)

        val metrics = DspEngine.computeTimeMetrics(resampled.validDominantSignal())
        val frame = SpectralFrame(
            imuSampleRateHz = resampled.sampleRateHz,
            imuWaveform = FloatArray(128),
            audioWaveform = FloatArray(128),
            imuSpectrumDb = FloatArray(513) { -70f },
            imuBinHz = resampled.sampleRateHz / 1024f,
            audioSpectrumDb = FloatArray(2049) { -70f },
            audioBinHz = 48000f / 4096f,
            imuMetrics = metrics,
            audioMetrics = TimeDomainMetrics(0.06f, 0.2f, 3.2f, 3.3f),
            gyroWobbleRms = resampled.gyroWobbleRms,
            spectralCentroidHz = 2400f,
            highFreqAcousticRatio = 0.95f,
            harmonics = HarmonicProfile(50f, 3000f, 0.01f, 0.12f, 0.02f, 0.01f, 0.18f),
            coherenceScore = 0.72f,
            ambientNoiseDb = -52f,
            isCoupled = true,
            handSlipDetected = false,
            electricalHumDetected = false,
            mfccSummary = FloatArray(13)
        )

        val diag = PhysicsFaultScorer.score(
            category = MachineCategory.REFRIGERATOR,
            frame = frame,
            baseline = null,
            liteRtAnomalyScore = 0.45f,
            liteRtClassProbs = mapOf(FaultClass.HEALTHY to 0.55f)
        )
        assertTrue("Working fridge score (${diag.healthScore}) should be >= 82", diag.healthScore >= 82)
        assertEquals(UrgencyLevel.SAFE, diag.urgency)
    }
}
