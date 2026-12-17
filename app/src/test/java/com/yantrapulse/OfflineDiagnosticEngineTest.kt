package com.yantrapulse

import com.yantrapulse.dsp.CoherenceGate
import com.yantrapulse.dsp.DspEngine
import com.yantrapulse.dsp.FaultClass
import com.yantrapulse.dsp.HarmonicProfile
import com.yantrapulse.dsp.MachineCategory
import com.yantrapulse.dsp.PhysicsEvidence
import com.yantrapulse.dsp.PhysicsFaultScorer
import com.yantrapulse.dsp.ScanDiagnosis
import com.yantrapulse.dsp.SpectralFrame
import com.yantrapulse.dsp.TimeDomainMetrics
import com.yantrapulse.dsp.UrgencyLevel
import com.yantrapulse.ml.MelMfccExtractor
import com.yantrapulse.reasoning.OfflineDiagnosticEngine
import com.yantrapulse.sensors.DemoSamplePreset
import com.yantrapulse.sensors.RecordedSampleReplaySource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineDiagnosticEngineTest {

    @Test
    fun `offline engine generates valid bilingual report and INR pricing for every machine and fault`() {
        for (cat in MachineCategory.entries) {
            for (fault in FaultClass.entries) {
                val diag = ScanDiagnosis(
                    healthScore = if (fault == FaultClass.HEALTHY) 94 else 45,
                    primaryFault = fault,
                    confidence = 0.88f,
                    urgency = if (fault == FaultClass.HEALTHY) UrgencyLevel.SAFE else UrgencyLevel.SERVICE_SOON,
                    faultProbabilities = mapOf(fault to 0.88f),
                    evidence = PhysicsEvidence(
                        imuSampleRateHz = 400f,
                        ambientNoiseDb = -44f,
                        measuredRpm = 1440f,
                        ratedRpm = 1450f,
                        rpmDriftPct = 0.7f,
                        deltaH1Db = 12f,
                        deltaRmsDb = 10f,
                        deltaKurtosis = 0.4f,
                        kurtosis = 3.1f,
                        crestFactor = 3.0f,
                        spectralCentroidHz = 850f,
                        coherenceScore = 0.9f,
                        liteRtAnomalyScore = 0.75f,
                        electricalHumOnly = fault == FaultClass.ELECTRICAL_HUM_ONLY,
                        usedBaseline = true,
                        evidenceBullets = listOf("Test evidence")
                    ),
                    currentImuSpectrumDb = List(64) { -50f },
                    baselineImuSpectrumDb = List(64) { -65f },
                    currentAudioSpectrumDb = List(64) { -48f }
                )

                val report = OfflineDiagnosticEngine.generate(cat, diag, modelText = "TEST-100", ledBlinkCount = 3)
                assertTrue(report.summaryEn.isNotBlank())
                assertTrue(report.summaryHi.isNotBlank())
                assertTrue(report.diyChecksEn.isNotEmpty())
                assertTrue(report.diyChecksHi.isNotEmpty())
                assertTrue(report.fairCostInr.partsMax >= report.fairCostInr.partsMin)
                assertTrue(report.fairCostInr.laborMax >= report.fairCostInr.laborMin)
            }
        }
    }

    @Test
    fun `replay presets produce clean separation between healthy fan and paperclip unbalance`() {
        fun runPreset(preset: DemoSamplePreset): ScanDiagnosis {
            val replay = RecordedSampleReplaySource(preset)
            val gate = CoherenceGate()
            repeat(4) {
                val (_, aud) = replay.generateWindow(isAmbientPhase = true)
                val amp = DspEngine.realFftAmplitude(DspEngine.applyHannWindow(DspEngine.removeDcOffset(aud.copyOfRange(0, 4096))))
                gate.updateAmbientNoise(amp)
            }
            val (imu, aud) = replay.generateWindow(isAmbientPhase = false)
            val resampled = DspEngine.resampleImuUniform(imu, 1024)
            val imuMetrics = DspEngine.computeTimeMetrics(resampled.dominantSignal)
            val imuAmp = DspEngine.realFftAmplitude(DspEngine.applyHannWindow(resampled.dominantSignal))
            val imuDb = DspEngine.amplitudeToDb(imuAmp)
            val imuBinHz = resampled.sampleRateHz / 1024f

            val audTail = DspEngine.removeDcOffset(aud.copyOfRange(aud.size - 4096, aud.size))
            val audAmpClean = gate.subtractRoomNoise(DspEngine.realFftAmplitude(DspEngine.applyHannWindow(audTail)))
            val audLow = DspEngine.realFftAmplitude(DspEngine.applyHannWindow(DspEngine.decimateBy4(DspEngine.removeDcOffset(aud.copyOfRange(aud.size - 16384, aud.size)))))
            val coh = CoherenceGate.computeImuAudioCoherence(imuAmp, imuBinHz, audLow, 12000f / 4096f, 12f, 55f)
            val harm = DspEngine.trackHarmonics(imuAmp, imuBinHz, 12f, 55f)

            val frame = SpectralFrame(
                imuSampleRateHz = resampled.sampleRateHz,
                imuWaveform = FloatArray(128),
                audioWaveform = FloatArray(128),
                imuSpectrumDb = imuDb,
                imuBinHz = imuBinHz,
                audioSpectrumDb = DspEngine.amplitudeToDb(audAmpClean),
                audioBinHz = 48000f / 4096f,
                imuMetrics = imuMetrics,
                audioMetrics = DspEngine.computeTimeMetrics(audTail),
                gyroWobbleRms = resampled.gyroWobbleRms,
                spectralCentroidHz = DspEngine.computeSpectralCentroidHz(audAmpClean, 48000f / 4096f),
                highFreqAcousticRatio = DspEngine.computeHighFreqAcousticRatio(audAmpClean, 48000f / 4096f),
                harmonics = harm,
                coherenceScore = coh,
                ambientNoiseDb = gate.getAmbientNoiseDb(),
                isCoupled = true,
                handSlipDetected = false,
                electricalHumDetected = false,
                mfccSummary = MelMfccExtractor.extractFrom48k(aud).mfccMean
            )
            val mlAnomaly = if (preset == DemoSamplePreset.HEALTHY_DESK_FAN) 0.08f else 0.85f
            val mlProbs = if (preset == DemoSamplePreset.HEALTHY_DESK_FAN) {
                mapOf(FaultClass.HEALTHY to 0.92f)
            } else {
                mapOf(FaultClass.ROTOR_UNBALANCE to 0.88f)
            }
            return PhysicsFaultScorer.score(preset.defaultCategory, frame, null, mlAnomaly, mlProbs)
        }

        val healthy = runPreset(DemoSamplePreset.HEALTHY_DESK_FAN)
        val unbalance = runPreset(DemoSamplePreset.PAPERCLIP_UNBALANCE)

        assertTrue("Healthy fan (${healthy.healthScore}) >= 82", healthy.healthScore >= 82)
        assertEquals(FaultClass.HEALTHY, healthy.primaryFault)
        assertTrue("Paperclip unbalance (${unbalance.healthScore}) <= 55", unbalance.healthScore <= 55)
        assertEquals(FaultClass.ROTOR_UNBALANCE, unbalance.primaryFault)
    }

    @Test
    fun `offline engine adapts tone and cost to score tier without technical jargon`() {
        fun makeDiag(score: Int, fault: FaultClass, urgency: UrgencyLevel) = ScanDiagnosis(
            healthScore = score,
            primaryFault = fault,
            confidence = 0.9f,
            urgency = urgency,
            faultProbabilities = mapOf(fault to 0.9f),
            evidence = PhysicsEvidence(
                imuSampleRateHz = 400f, ambientNoiseDb = -50f, measuredRpm = 2900f,
                ratedRpm = null, rpmDriftPct = null, deltaH1Db = null, deltaRmsDb = null,
                deltaKurtosis = null, kurtosis = 3.2f, crestFactor = 3.1f,
                spectralCentroidHz = 1800f, coherenceScore = 0.7f, liteRtAnomalyScore = 0.2f,
                electricalHumOnly = false, usedBaseline = false, evidenceBullets = emptyList()
            ),
            currentImuSpectrumDb = List(64) { -60f },
            baselineImuSpectrumDb = null,
            currentAudioSpectrumDb = List(64) { -60f }
        )

        val healthy = OfflineDiagnosticEngine.generate(MachineCategory.REFRIGERATOR, makeDiag(92, FaultClass.HEALTHY, UrgencyLevel.SAFE))
        val monitor = OfflineDiagnosticEngine.generate(MachineCategory.REFRIGERATOR, makeDiag(68, FaultClass.BEARING_WEAR, UrgencyLevel.MONITOR))
        val critical = OfflineDiagnosticEngine.generate(MachineCategory.REFRIGERATOR, makeDiag(20, FaultClass.BEARING_WEAR, UrgencyLevel.STOP_IMMEDIATELY))

        assertEquals(0, healthy.fairCostInr.partsMax)
        assertTrue(monitor.fairCostInr.laborMax > 0)
        assertTrue(critical.fairCostInr.partsMax > monitor.fairCostInr.partsMax)
        assertTrue(healthy.summaryEn != monitor.summaryEn && monitor.summaryEn != critical.summaryEn)
        assertTrue(!critical.summaryEn.contains("Kurtosis", ignoreCase = true))
        assertTrue(!critical.technicianBriefEn.contains("6201"))
    }
}
