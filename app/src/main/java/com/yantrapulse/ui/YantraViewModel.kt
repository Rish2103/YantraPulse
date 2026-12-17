package com.yantrapulse.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yantrapulse.BuildConfig
import com.yantrapulse.YantraPulseApp
import com.yantrapulse.camera.VisionTelemetry
import com.yantrapulse.data.ApplianceEntity
import com.yantrapulse.data.ScanRecordEntity
import com.yantrapulse.dsp.FaultClass
import com.yantrapulse.dsp.MachineCategory
import com.yantrapulse.dsp.ScanDiagnosis
import com.yantrapulse.dsp.UrgencyLevel
import com.yantrapulse.reasoning.DiagnosticReport
import com.yantrapulse.reasoning.HybridReasoningEngine
import com.yantrapulse.reasoning.OfflineDiagnosticEngine
import com.yantrapulse.sensors.DemoSamplePreset
import com.yantrapulse.sensors.LiveScanState
import com.yantrapulse.sensors.ScanMode
import com.yantrapulse.sensors.ScanPhase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VerdictBundle(
    val applianceName: String,
    val category: MachineCategory,
    val diagnosis: ScanDiagnosis,
    val report: DiagnosticReport
)

class YantraViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as YantraPulseApp).container
    private val repository = container.repository
    private val coordinator = container.sessionCoordinator
    private val reasoning = container.reasoningEngine
    val ttsSpeaker = container.ttsSpeaker

    val appliances: StateFlow<List<ApplianceEntity>> = repository.observeAppliances()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentScans: StateFlow<List<ScanRecordEntity>> = repository.observeRecentScans()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val liveScanState: StateFlow<LiveScanState> = coordinator.state

    private val _selectedCategory = MutableStateFlow(MachineCategory.FAN)
    val selectedCategory: StateFlow<MachineCategory> = _selectedCategory.asStateFlow()

    private val _selectedAppliance = MutableStateFlow<ApplianceEntity?>(null)
    val selectedAppliance: StateFlow<ApplianceEntity?> = _selectedAppliance.asStateFlow()

    private val _scanMode = MutableStateFlow(ScanMode.DIAGNOSE)
    val scanMode: StateFlow<ScanMode> = _scanMode.asStateFlow()

    private val _samplePreset = MutableStateFlow(DemoSamplePreset.LIVE_HARDWARE)
    val samplePreset: StateFlow<DemoSamplePreset> = _samplePreset.asStateFlow()

    private val _visionTelemetry = MutableStateFlow(VisionTelemetry())
    val visionTelemetry: StateFlow<VisionTelemetry> = _visionTelemetry.asStateFlow()

    private val _activeVerdict = MutableStateFlow<VerdictBundle?>(null)
    val activeVerdict: StateFlow<VerdictBundle?> = _activeVerdict.asStateFlow()

    private val prefs = app.getSharedPreferences("yantra_prefs", Context.MODE_PRIVATE)

    private val _customApiKey = MutableStateFlow(
        prefs.getString("api_key", BuildConfig.LLM_API_KEY) ?: BuildConfig.LLM_API_KEY
    )
    val customApiKey: StateFlow<String> = _customApiKey.asStateFlow()

    private val _selectedModel = MutableStateFlow(
        prefs.getString("openrouter_model", HybridReasoningEngine.DEFAULT_OPENROUTER_MODEL)
            ?: HybridReasoningEngine.DEFAULT_OPENROUTER_MODEL
    )
    val selectedModel: StateFlow<String> = _selectedModel.asStateFlow()

    private val _demoModeEnabled = MutableStateFlow(prefs.getBoolean("demo_mode", false))
    val demoModeEnabled: StateFlow<Boolean> = _demoModeEnabled.asStateFlow()

    private val _aiTestStatus = MutableStateFlow<String?>(null)
    val aiTestStatus: StateFlow<String?> = _aiTestStatus.asStateFlow()

    val isOnlineAndConfigured: Boolean
        get() = reasoning.isOnline() && (_customApiKey.value.isNotBlank() || BuildConfig.LLM_API_KEY.isNotBlank())

    val isLiteRtLoaded: Boolean
        get() = container.classifier.isModelLoaded()

    init {
        viewModelScope.launch {
            repository.ensureDefaultAppliances()
        }
        viewModelScope.launch {
            coordinator.state.collect { st ->
                if (st.phase == ScanPhase.COMPLETE && st.completedDiagnosis != null) {
                    finalizeDiagnosis(st.completedDiagnosis, st.latestFrame?.imuMetrics?.rms ?: 0f)
                }
            }
        }
    }

    fun selectCategory(cat: MachineCategory) {
        _selectedCategory.value = cat
        _selectedAppliance.value = null
    }

    fun selectAppliance(appEntity: ApplianceEntity) {
        _selectedAppliance.value = appEntity
        runCatching { MachineCategory.valueOf(appEntity.categoryName) }
            .getOrNull()?.let { _selectedCategory.value = it }
    }

    fun setScanMode(mode: ScanMode) {
        _scanMode.value = mode
    }

    fun setSamplePreset(preset: DemoSamplePreset) {
        _samplePreset.value = preset
        if (preset != DemoSamplePreset.LIVE_HARDWARE) {
            _selectedCategory.value = preset.defaultCategory
        }
    }

    fun setCustomApiKey(key: String) {
        val clean = key.trim()
        _customApiKey.value = clean
        prefs.edit().putString("api_key", clean).apply()
    }

    fun setSelectedModel(model: String) {
        _selectedModel.value = model
        prefs.edit().putString("openrouter_model", model).apply()
    }

    fun setDemoModeEnabled(enabled: Boolean) {
        _demoModeEnabled.value = enabled
        prefs.edit().putBoolean("demo_mode", enabled).apply()
        if (!enabled) {
            _samplePreset.value = DemoSamplePreset.LIVE_HARDWARE
        }
    }

    fun testAiConnection() {
        viewModelScope.launch {
            _aiTestStatus.value = "Testing ${_selectedModel.value.substringAfterLast("/")}..."
            val res = reasoning.testConnection(_customApiKey.value, _selectedModel.value)
            _aiTestStatus.value = res.fold(
                onSuccess = { ms -> "Connected in ${ms}ms" },
                onFailure = { err -> "Failed: ${err.message ?: "Network error"}" }
            )
        }
    }

    fun clearAiTestStatus() {
        _aiTestStatus.value = null
    }

    fun addCustomAppliance(name: String, category: MachineCategory, ratedRpm: Float?) {
        val clean = name.trim().ifEmpty { "My ${category.displayName}" }
        viewModelScope.launch {
            val created = repository.createOrGetAppliance(clean, category, ratedRpm)
            _selectedAppliance.value = created
            _selectedCategory.value = category
        }
    }

    fun updateVisionTelemetry(telemetry: VisionTelemetry) {
        _visionTelemetry.value = telemetry
        val appId = _selectedAppliance.value?.id
        if (appId != null && (telemetry.detectedRatedRpm != null || telemetry.detectedModelText != null)) {
            viewModelScope.launch {
                repository.updateNameplate(appId, telemetry.detectedRatedRpm, telemetry.detectedModelText)
            }
        }
    }

    fun startScan() {
        viewModelScope.launch {
            _activeVerdict.value = null
            val cat = _selectedCategory.value
            val currentApp = _selectedAppliance.value
                ?: appliances.value.firstOrNull { it.categoryName == cat.name }
                ?: repository.createOrGetAppliance("My ${cat.displayName}", cat)
            _selectedAppliance.value = currentApp

            val ratedRpm = _visionTelemetry.value.detectedRatedRpm ?: currentApp.ratedRpm
            coordinator.startSession(
                scope = viewModelScope,
                applianceId = currentApp.id,
                category = cat,
                mode = _scanMode.value,
                preset = _samplePreset.value,
                ratedRpm = ratedRpm
            )
        }
    }

    fun stopScan() {
        coordinator.stopSession()
    }

    fun clearActiveVerdict() {
        _activeVerdict.value = null
    }

    private fun finalizeDiagnosis(diagnosis: ScanDiagnosis, imuRms: Float) {
        viewModelScope.launch {
            val cat = _selectedCategory.value
            val appEntity = _selectedAppliance.value
                ?: repository.createOrGetAppliance("My ${cat.displayName}", cat)
            val vision = _visionTelemetry.value
            val modelLabel = vision.detectedModelText ?: appEntity.modelInfo

            // 1. Show deterministic Verdict IMMEDIATELY (<5ms) so user never waits 10s
            val instantReport = OfflineDiagnosticEngine.generate(
                category = cat,
                diagnosis = diagnosis,
                modelText = modelLabel,
                ledBlinkCount = vision.ledBlinkCount
            )
            val canEnhanceOnline = reasoning.isOnline() &&
                (_customApiKey.value.isNotBlank() || BuildConfig.LLM_API_KEY.isNotBlank())

            _activeVerdict.value = VerdictBundle(
                applianceName = appEntity.name,
                category = cat,
                diagnosis = diagnosis,
                report = if (canEnhanceOnline) {
                    instantReport.copy(generatedBy = "Instant Edge • Enhancing with AI...")
                } else {
                    instantReport
                }
            )

            // 2. Enhance with OpenRouter AI in background and update Verdict + DB seamlessly
            val hybrid = reasoning.generateReportWithCalibration(
                category = cat,
                diagnosis = diagnosis,
                modelText = modelLabel,
                ledBlinkCount = vision.ledBlinkCount,
                customApiKey = _customApiKey.value,
                openRouterModel = _selectedModel.value
            )

            val calibratedDiagnosis = applyBoundedAiCalibration(diagnosis, hybrid)

            repository.saveScan(
                applianceId = appEntity.id,
                applianceName = appEntity.name,
                category = cat,
                diagnosis = calibratedDiagnosis,
                imuRms = imuRms,
                summaryEn = hybrid.report.summaryEn,
                summaryHi = hybrid.report.summaryHi,
                report = hybrid.report
            )

            // Only update if user is still viewing this verdict
            if (_activeVerdict.value != null) {
                _activeVerdict.value = VerdictBundle(
                    applianceName = appEntity.name,
                    category = cat,
                    diagnosis = calibratedDiagnosis,
                    report = hybrid.report
                )
            }
        }
    }

    private fun applyBoundedAiCalibration(
        base: ScanDiagnosis,
        hybrid: HybridReasoningEngine.HybridResult
    ): ScanDiagnosis {
        val aiScore = hybrid.refinedHealthScore ?: return base
        // Bounded safety clamp: AI can refine +/- 25 pts (or up to 90 if confirming healthy/hum-only)
        val isHealthyConfirm = hybrid.refinedFault == FaultClass.HEALTHY ||
            hybrid.refinedFault == FaultClass.ELECTRICAL_HUM_ONLY
        val boundedScore = if (isHealthyConfirm && base.healthScore >= 60) {
            aiScore.coerceIn(base.healthScore, 92)
        } else {
            aiScore.coerceIn((base.healthScore - 25).coerceAtLeast(0), (base.healthScore + 25).coerceAtMost(100))
        }
        val finalFault = hybrid.refinedFault ?: base.primaryFault
        val finalUrgency = when {
            boundedScore >= 80 -> UrgencyLevel.SAFE
            boundedScore >= 60 -> UrgencyLevel.MONITOR
            boundedScore >= 35 -> UrgencyLevel.SERVICE_SOON
            else -> UrgencyLevel.STOP_IMMEDIATELY
        }
        return base.copy(
            healthScore = boundedScore,
            primaryFault = finalFault,
            urgency = finalUrgency
        )
    }

    fun openSavedScan(scanId: Long, onLoaded: () -> Unit) {
        viewModelScope.launch {
            val loaded = repository.loadScanDiagnosis(scanId) ?: return@launch
            val (rec, diag, savedReport) = loaded
            val cat = runCatching { MachineCategory.valueOf(rec.categoryName) }
                .getOrDefault(MachineCategory.FAN)
            val report = savedReport ?: OfflineDiagnosticEngine.generate(cat, diag)
                .copy(summaryEn = rec.summaryEn, summaryHi = rec.summaryHi)
            _activeVerdict.value = VerdictBundle(
                applianceName = rec.applianceName,
                category = cat,
                diagnosis = diag,
                report = report
            )
            onLoaded()
        }
    }
}
