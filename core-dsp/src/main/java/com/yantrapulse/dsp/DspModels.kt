package com.yantrapulse.dsp

import kotlinx.serialization.Serializable

@Serializable
enum class MachineCategory(
    val displayName: String,
    val hindiName: String,
    val minRpmHz: Float,
    val maxRpmHz: Float,
    val placementHintEn: String,
    val placementHintHi: String
) {
    FAN(
        displayName = "Fan",
        hindiName = "पंखा (Fan)",
        minRpmHz = 12f,
        maxRpmHz = 55f,
        placementHintEn = "Press phone edge firmly against motor collar or base stand",
        placementHintHi = "फ़ोन के किनारे को पंखे के बेस स्टैंड या मोटर कॉलर पर मजबूती से लगाएं"
    ),
    WATER_PUMP(
        displayName = "Water Pump",
        hindiName = "पानी की मोटर",
        minRpmHz = 20f,
        maxRpmHz = 60f,
        placementHintEn = "Hold flat against dry outer pump casing near bearing housing",
        placementHintHi = "मोटर के सूखे बाहरी हिस्से (बेयरिंग हाउसिंग के पास) पर फ़ोन सटाकर रखें"
    ),
    AIR_CONDITIONER(
        displayName = "AC Unit",
        hindiName = "एसी (AC)",
        minRpmHz = 15f,
        maxRpmHz = 90f,
        placementHintEn = "Press gently on lower side frame or outdoor compressor panel",
        placementHintHi = "एसी के साइड फ्रेम या आउटडोर कंप्रेसर पैनल पर हल्के से दबाकर रखें"
    ),
    WASHING_MACHINE(
        displayName = "Washing Machine",
        hindiName = "वॉशिंग मशीन",
        minRpmHz = 10f,
        maxRpmHz = 45f,
        placementHintEn = "Hold firmly on upper side metal panel during spin cycle",
        placementHintHi = "स्पिन साइकिल के दौरान मशीन के ऊपरी साइड पैनल पर फ़ोन रखें"
    ),
    REFRIGERATOR(
        displayName = "Refrigerator",
        hindiName = "फ्रिज (Fridge)",
        minRpmHz = 20f,
        maxRpmHz = 75f,
        placementHintEn = "Press gently against rear lower side panel near compressor",
        placementHintHi = "फ्रिज के निचले हिस्से में कंप्रेसर के पास साइड पैनल पर लगाएं"
    ),
    TWO_WHEELER(
        displayName = "Two-Wheeler",
        hindiName = "टू-व्हीलर",
        minRpmHz = 18f,
        maxRpmHz = 110f,
        placementHintEn = "Touch firmly on fuel tank mount or handlebar clamp at steady idle",
        placementHintHi = "बाइक/स्कूटर के फ्यूल टैंक या हैंडलबार माउंट पर आइडल RPM पर सटाकर रखें"
    )
}

@Serializable
enum class FaultClass(val titleEn: String, val titleHi: String) {
    HEALTHY("Healthy Operation", "मशीन पूरी तरह स्वस्थ है"),
    ROTOR_UNBALANCE("Mechanical Rotor Unbalance", "रोटर असंतुलन (Unbalance)"),
    MECHANICAL_LOOSENESS("Structural Looseness / Misalignment", "ढीलापन या मिसअलाइनमेंट"),
    BEARING_WEAR("Early Bearing Wear / Spalling", "बेयरिंग घिसाव (Bearing Wear)"),
    FRICTION_CAVITATION("Acoustic Friction / Cavitation", "घर्षण या कैविटेशन"),
    ELECTRICAL_HUM_ONLY("50/100Hz Mains Electrical Hum", "सामान्य इलेक्ट्रिकल (50/100Hz) हम")
}

@Serializable
enum class UrgencyLevel(val labelEn: String, val labelHi: String) {
    SAFE("SAFE", "सुरक्षित (Safe)"),
    MONITOR("MONITOR", "निगरानी रखें (Monitor)"),
    SERVICE_SOON("SERVICE SOON", "जल्द सर्विस कराएं"),
    STOP_IMMEDIATELY("STOP IMMEDIATELY", "तुरंत बंद करें")
}

data class ImuSample(
    val timestampNs: Long,
    val ax: Float,
    val ay: Float,
    val az: Float,
    val gx: Float = 0f,
    val gy: Float = 0f,
    val gz: Float = 0f
)

data class TimeDomainMetrics(
    val rms: Float,
    val peakToPeak: Float,
    val crestFactor: Float,
    val kurtosis: Float
)

data class HarmonicProfile(
    val fundamentalHz: Float,
    val estimatedRpm: Float,
    val subHarmonicEnergy: Float,
    val h1Energy: Float,
    val h2Energy: Float,
    val h3Energy: Float,
    val totalHarmonicDistortion: Float
)

data class SpectralFrame(
    val imuSampleRateHz: Float,
    val imuWaveform: FloatArray,
    val audioWaveform: FloatArray,
    val imuSpectrumDb: FloatArray,
    val imuBinHz: Float,
    val audioSpectrumDb: FloatArray,
    val audioBinHz: Float,
    val imuMetrics: TimeDomainMetrics,
    val audioMetrics: TimeDomainMetrics,
    val gyroWobbleRms: Float,
    val spectralCentroidHz: Float,
    val highFreqAcousticRatio: Float,
    val harmonics: HarmonicProfile,
    val coherenceScore: Float,
    val ambientNoiseDb: Float,
    val isCoupled: Boolean,
    val handSlipDetected: Boolean,
    val electricalHumDetected: Boolean,
    val mfccSummary: FloatArray
)

@Serializable
data class BaselineProfile(
    val applianceId: Long,
    val category: MachineCategory,
    val capturedAtMs: Long,
    val imuRms: Float,
    val imuPeakToPeak: Float,
    val imuKurtosis: Float,
    val gyroWobbleRms: Float,
    val fundamentalHz: Float,
    val h1Energy: Float,
    val h2Energy: Float,
    val h3Energy: Float,
    val spectralCentroidHz: Float,
    val imuSpectrumDbDownsampled: List<Float>,
    val audioSpectrumDbDownsampled: List<Float>
)

@Serializable
data class PhysicsEvidence(
    val imuSampleRateHz: Float,
    val ambientNoiseDb: Float,
    val measuredRpm: Float,
    val ratedRpm: Float?,
    val rpmDriftPct: Float?,
    val deltaH1Db: Float?,
    val deltaRmsDb: Float?,
    val deltaKurtosis: Float?,
    val kurtosis: Float,
    val crestFactor: Float,
    val spectralCentroidHz: Float,
    val coherenceScore: Float,
    val liteRtAnomalyScore: Float,
    val electricalHumOnly: Boolean,
    val usedBaseline: Boolean,
    val evidenceBullets: List<String>
)

@Serializable
data class ScanDiagnosis(
    val healthScore: Int,
    val primaryFault: FaultClass,
    val confidence: Float,
    val urgency: UrgencyLevel,
    val faultProbabilities: Map<FaultClass, Float>,
    val evidence: PhysicsEvidence,
    val currentImuSpectrumDb: List<Float>,
    val baselineImuSpectrumDb: List<Float>?,
    val currentAudioSpectrumDb: List<Float>
)
