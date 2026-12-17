package com.yantrapulse.dsp

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Dual-Mode Anomaly & Fault Fusion Engine:
 * Combines Mode A (Saved Room Baseline Drift) + Physics Rules + Mode B (LiteRT probabilities)
 * into a deterministic 0-100 Health Score, FaultClass, UrgencyLevel, and evidence list.
 */
object PhysicsFaultScorer {

    fun score(
        category: MachineCategory,
        frame: SpectralFrame,
        baseline: BaselineProfile?,
        liteRtAnomalyScore: Float,
        liteRtClassProbs: Map<FaultClass, Float>,
        ratedRpm: Float? = null
    ): ScanDiagnosis {
        val evidenceBullets = mutableListOf<String>()
        val h1 = max(frame.harmonics.h1Energy, 1e-5f)
        val h2 = frame.harmonics.h2Energy
        val h3 = frame.harmonics.h3Energy
        val h05 = frame.harmonics.subHarmonicEnergy
        val kurtosis = frame.imuMetrics.kurtosis
        val crest = frame.imuMetrics.crestFactor
        val rms = frame.imuMetrics.rms
        val gyro = frame.gyroWobbleRms

        val profile = category.physicsProfile

        // 1. Physics Fault Scores [0..1] calibrated per MachineCategory
        val unbalanceScore = computeUnbalancePhysics(rms, gyro, h1, h2, h3, frame.coherenceScore, profile)
        val loosenessScore = computeLoosenessPhysics(rms, h05, h1, h2, h3, gyro, profile)
        val bearingScore = computeBearingPhysics(kurtosis, crest, frame.highFreqAcousticRatio, profile)
        val frictionScore = computeFrictionPhysics(
            frame.highFreqAcousticRatio,
            frame.spectralCentroidHz,
            frame.audioMetrics.rms,
            profile
        )

        var physicsRisk = maxOf(unbalanceScore, loosenessScore, bearingScore, frictionScore)

        // Check electrical 50/100 Hz grid hum discriminator
        if (frame.electricalHumDetected && physicsRisk < 0.55f) {
            physicsRisk *= 0.35f
            evidenceBullets += "Narrowband ${"%.1f".format(frame.harmonics.fundamentalHz)} Hz grid hum detected (low kurtosis ${"%.2f".format(kurtosis)})"
        }

        // 2. Mode A Baseline Drift (if baseline exists)
        var deltaH1Db: Float? = null
        var deltaRmsDb: Float? = null
        var deltaKurtosis: Float? = null
        var baselineDriftRisk = 0f

        if (baseline != null) {
            val dH1 = (20f * log10(h1 / max(baseline.h1Energy, 1e-5f))).coerceIn(-20f, 40f)
            val dRms = (20f * log10(max(rms, 1e-5f) / max(baseline.imuRms, 1e-5f))).coerceIn(-20f, 40f)
            val dKurt = kurtosis - baseline.imuKurtosis
            deltaH1Db = dH1
            deltaRmsDb = dRms
            deltaKurtosis = dKurt

            val spectralCosDist = cosineDistance(
                DspEngine.downsampleSpectrum(frame.imuSpectrumDb, baseline.imuSpectrumDbDownsampled.size),
                baseline.imuSpectrumDbDownsampled
            )
            val h1Risk = (max(0f, dH1) / 18f).coerceIn(0f, 1f)
            val rmsRisk = (max(0f, dRms) / 16f).coerceIn(0f, 1f)
            val kurtRisk = (max(0f, dKurt) / 2.5f).coerceIn(0f, 1f)
            baselineDriftRisk = (0.45f * h1Risk + 0.30f * rmsRisk + 0.15f * kurtRisk + 0.10f * spectralCosDist)
                .coerceIn(0f, 1f)

            if (dH1 >= 4f) {
                evidenceBullets += "Mode A Drift: 1x RPM harmonic jumped +${"%.1f".format(dH1)} dB vs saved healthy baseline"
            }
            if (dKurt >= 0.8f) {
                evidenceBullets += "Mode A Drift: Impact kurtosis rose ${"%.2f".format(baseline.imuKurtosis)} -> ${"%.2f".format(kurtosis)}"
            }
        }

        // 3. Rated RPM vs Measured RPM check (via Nameplate OCR)
        var rpmDriftPct: Float? = null
        if (ratedRpm != null && ratedRpm > 300f && frame.harmonics.estimatedRpm > 200f) {
            val drift = ((ratedRpm - frame.harmonics.estimatedRpm) / ratedRpm) * 100f
            rpmDriftPct = drift
            if (drift > 12f) {
                physicsRisk = max(physicsRisk, 0.58f)
                evidenceBullets += "Speed Drag: Measured ${frame.harmonics.estimatedRpm.toInt()} RPM vs Rated ${ratedRpm.toInt()} RPM (-${"%.0f".format(drift)}%)"
            }
        }

        // 4. Unified Risk & Health Score
        // Gate zero-shot ML anomaly by physical vibration energy so out-of-distribution room/refrigerant audio
        // cannot trigger false faults when contact IMU physics are calm.
        val rawMlRisk = liteRtAnomalyScore.coerceIn(0f, 1f)
        val effectiveMlRisk = when {
            physicsRisk < 0.28f && baselineDriftRisk < 0.20f -> rawMlRisk * 0.15f
            physicsRisk < 0.40f && baselineDriftRisk < 0.25f -> rawMlRisk * 0.35f
            else -> rawMlRisk
        }
        val combinedRisk = if (baseline != null) {
            0.45f * baselineDriftRisk + 0.35f * physicsRisk + 0.20f * effectiveMlRisk
        } else {
            0.75f * physicsRisk + 0.25f * effectiveMlRisk
        }.coerceIn(0f, 1f)

        val healthScore = ((1f - combinedRisk) * 100f).toInt().coerceIn(0, 100)

        // 5. Fuse Fault Class Probabilities
        val rawProbs = mutableMapOf(
            FaultClass.ROTOR_UNBALANCE to (0.65f * unbalanceScore + 0.35f * (liteRtClassProbs[FaultClass.ROTOR_UNBALANCE] ?: 0f)),
            FaultClass.MECHANICAL_LOOSENESS to (0.65f * loosenessScore + 0.35f * (liteRtClassProbs[FaultClass.MECHANICAL_LOOSENESS] ?: 0f)),
            FaultClass.BEARING_WEAR to (0.65f * bearingScore + 0.35f * (liteRtClassProbs[FaultClass.BEARING_WEAR] ?: 0f)),
            FaultClass.FRICTION_CAVITATION to (0.65f * frictionScore + 0.35f * (liteRtClassProbs[FaultClass.FRICTION_CAVITATION] ?: 0f))
        )

        val topFaultEntry = rawProbs.maxByOrNull { it.value }
        val primaryFault = when {
            frame.electricalHumDetected && healthScore >= 75 -> FaultClass.ELECTRICAL_HUM_ONLY
            healthScore >= 78 -> FaultClass.HEALTHY
            topFaultEntry != null -> topFaultEntry.key
            else -> FaultClass.ROTOR_UNBALANCE
        }

        val normalizedProbs = normalizeProbs(rawProbs, healthScore, primaryFault)
        val confidence = (normalizedProbs[primaryFault] ?: 0.85f).coerceIn(0.55f, 0.99f)

        val urgency = when {
            healthScore >= 80 -> UrgencyLevel.SAFE
            healthScore >= 60 -> UrgencyLevel.MONITOR
            healthScore >= 35 -> UrgencyLevel.SERVICE_SOON
            else -> UrgencyLevel.STOP_IMMEDIATELY
        }

        if (evidenceBullets.isEmpty()) {
            evidenceBullets += when (primaryFault) {
                FaultClass.HEALTHY -> "Harmonics & kurtosis (${"%.2f".format(kurtosis)}) within healthy ${category.displayName} envelope"
                FaultClass.ROTOR_UNBALANCE -> "Dominant 1x harmonic (${"%.1f".format(frame.harmonics.fundamentalHz)} Hz) with IMU-Mic coherence ${"%.2f".format(frame.coherenceScore)}"
                FaultClass.MECHANICAL_LOOSENESS -> "Elevated 2x/3x & sub-harmonic energy (THD ${"%.2f".format(frame.harmonics.totalHarmonicDistortion)})"
                FaultClass.BEARING_WEAR -> "Impulsive kurtosis ${"%.2f".format(kurtosis)} & crest ${"%.2f".format(crest)} indicate bearing wear"
                FaultClass.FRICTION_CAVITATION -> "Elevated 3–12 kHz broadband acoustic friction ratio (${"%.2f".format(frame.highFreqAcousticRatio)})"
                FaultClass.ELECTRICAL_HUM_ONLY -> "Steady 50/100 Hz electromagnetic tone; mechanical bearings normal"
            }
        }
        evidenceBullets += "IMU ${frame.imuSampleRateHz.toInt()} Hz | Ambient Floor ${"%.0f".format(frame.ambientNoiseDb)} dB | Coherence ${"%.2f".format(frame.coherenceScore)}"

        return ScanDiagnosis(
            healthScore = healthScore,
            primaryFault = primaryFault,
            confidence = confidence,
            urgency = urgency,
            faultProbabilities = normalizedProbs,
            evidence = PhysicsEvidence(
                imuSampleRateHz = frame.imuSampleRateHz,
                ambientNoiseDb = frame.ambientNoiseDb,
                measuredRpm = frame.harmonics.estimatedRpm,
                ratedRpm = ratedRpm,
                rpmDriftPct = rpmDriftPct,
                deltaH1Db = deltaH1Db,
                deltaRmsDb = deltaRmsDb,
                deltaKurtosis = deltaKurtosis,
                kurtosis = kurtosis,
                crestFactor = crest,
                spectralCentroidHz = frame.spectralCentroidHz,
                coherenceScore = frame.coherenceScore,
                liteRtAnomalyScore = liteRtAnomalyScore,
                electricalHumOnly = frame.electricalHumDetected,
                usedBaseline = baseline != null,
                evidenceBullets = evidenceBullets
            ),
            currentImuSpectrumDb = DspEngine.downsampleSpectrum(frame.imuSpectrumDb, 64),
            baselineImuSpectrumDb = baseline?.imuSpectrumDbDownsampled,
            currentAudioSpectrumDb = DspEngine.downsampleSpectrum(frame.audioSpectrumDb, 64)
        )
    }

    private fun computeUnbalancePhysics(
        rms: Float,
        gyro: Float,
        h1: Float,
        h2: Float,
        h3: Float,
        coherence: Float,
        profile: MachinePhysicsProfile
    ): Float {
        // Gate 1x harmonic ratio by actual vibration magnitude above machine's normal floor
        val energyGate = ((rms - profile.rmsFloor * 0.7f) / 0.24f).coerceIn(0f, 1f)
        val h1Dominance = ((h1 / max(h2 + h3, 1e-5f)).coerceIn(0f, 5f) / 3f) * energyGate
        val energyTerm = ((rms - profile.rmsFloor * 0.5f) / profile.rmsFaultScale).coerceIn(0f, 1f)
        val gyroTerm = ((gyro - profile.gyroNormalMax) / 0.16f).coerceIn(0f, 1f)
        val cohWeight = 0.55f + 0.45f * coherence
        return ((0.45f * energyTerm + 0.30f * gyroTerm + 0.25f * min(1f, h1Dominance)) * cohWeight)
            .coerceIn(0f, 1f)
    }

    private fun computeLoosenessPhysics(
        rms: Float,
        h05: Float,
        h1: Float,
        h2: Float,
        h3: Float,
        gyro: Float,
        profile: MachinePhysicsProfile
    ): Float {
        val energyGate = ((rms - profile.rmsFloor * 0.7f) / 0.24f).coerceIn(0f, 1f)
        val harmonicRatio = (((h2 + h3 + h05) / max(h1, 1e-5f)).coerceIn(0f, 2.5f) / 1.8f) * energyGate
        val gyroTerm = ((gyro - profile.gyroNormalMax) / 0.18f).coerceIn(0f, 1f)
        return (0.65f * min(1f, harmonicRatio) + 0.35f * gyroTerm).coerceIn(0f, 1f)
    }

    private fun computeBearingPhysics(
        kurtosis: Float,
        crest: Float,
        hfRatio: Float,
        profile: MachinePhysicsProfile
    ): Float {
        val kurtTerm = ((kurtosis - profile.kurtosisNormalMax) / 3.0f).coerceIn(0f, 1f)
        val crestTerm = ((crest - profile.crestNormalMax) / 3.0f).coerceIn(0f, 1f)
        val impactGate = max(kurtTerm, crestTerm)
        val hfTerm = (max(0f, hfRatio - profile.hfRatioNormalMax * 0.5f) / 0.85f).coerceIn(0f, 1f) * impactGate
        return (0.45f * kurtTerm + 0.35f * crestTerm + 0.20f * hfTerm).coerceIn(0f, 1f)
    }

    private fun computeFrictionPhysics(
        hfRatio: Float,
        centroidHz: Float,
        audioRms: Float,
        profile: MachinePhysicsProfile
    ): Float {
        // Gate high-frequency hiss metrics by acoustic loudness & machine-specific normal hiss envelope
        val loudnessGate = ((audioRms - 0.055f) / 0.09f).coerceIn(0f, 1f)
        val hfTerm = ((hfRatio - profile.hfRatioNormalMax) / 0.85f).coerceIn(0f, 1f) * loudnessGate
        val centTerm = ((centroidHz - profile.centroidNormalHz) / 3200f).coerceIn(0f, 1f) * loudnessGate
        val loudnessTerm = ((audioRms - 0.05f) / 0.24f).coerceIn(0f, 1f)
        return (0.45f * hfTerm + 0.35f * centTerm + 0.20f * loudnessTerm).coerceIn(0f, 1f)
    }

    private fun normalizeProbs(
        faultScores: Map<FaultClass, Float>,
        healthScore: Int,
        primary: FaultClass
    ): Map<FaultClass, Float> {
        val out = mutableMapOf<FaultClass, Float>()
        if (primary == FaultClass.HEALTHY || primary == FaultClass.ELECTRICAL_HUM_ONLY) {
            val healthyProb = (healthScore / 100f).coerceIn(0.65f, 0.98f)
            out[primary] = healthyProb
            val rem = 1f - healthyProb
            val totalFault = max(faultScores.values.sum(), 1e-5f)
            faultScores.forEach { (k, v) -> out[k] = rem * (v / totalFault) }
        } else {
            val healthyProb = (healthScore / 150f).coerceIn(0.02f, 0.30f)
            out[FaultClass.HEALTHY] = healthyProb
            val rem = 1f - healthyProb
            val totalFault = max(faultScores.values.sum(), 1e-5f)
            faultScores.forEach { (k, v) -> out[k] = rem * (v / totalFault) }
        }
        return out
    }

    private fun cosineDistance(a: List<Float>, b: List<Float>): Float {
        val n = min(a.size, b.size)
        if (n == 0) return 0f
        var dot = 0.0
        var na = 0.0
        var nb = 0.0
        for (i in 0 until n) {
            // Shift dB to positive offset above -90dB
            val va = max(0f, a[i] + 90f).toDouble()
            val vb = max(0f, b[i] + 90f).toDouble()
            dot += va * vb
            na += va * va
            nb += vb * vb
        }
        val denom = sqrt(na * nb)
        if (denom < 1e-9) return 0f
        return (1.0 - (dot / denom)).toFloat().coerceIn(0f, 1f)
    }
}
