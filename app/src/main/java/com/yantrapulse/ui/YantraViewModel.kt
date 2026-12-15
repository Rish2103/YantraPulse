package com.yantrapulse.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yantrapulse.BuildConfig
import com.yantrapulse.YantraPulseApp
import com.yantrapulse.camera.VisionTelemetry
import com.yantrapulse.data.ApplianceEntity
import com.yantrapulse.data.ScanRecordEntity
import com.yantrapulse.dsp.MachineCategory
import com.yantrapulse.dsp.ScanDiagnosis
import com.yantrapulse.reasoning.DiagnosticReport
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

    private val _customApiKey = MutableStateFlow(BuildConfig.LLM_API_KEY)
    val customApiKey: StateFlow<String> = _customApiKey.asStateFlow()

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
        _customApiKey.value = key.trim()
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

            val report = reasoning.generateReport(
                category = cat,
                diagnosis = diagnosis,
                modelText = modelLabel,
                ledBlinkCount = vision.ledBlinkCount,
                customApiKey = _customApiKey.value
            )

            repository.saveScan(
                applianceId = appEntity.id,
                applianceName = appEntity.name,
                category = cat,
                diagnosis = diagnosis,
                imuRms = imuRms,
                summaryEn = report.summaryEn,
                summaryHi = report.summaryHi
            )

            _activeVerdict.value = VerdictBundle(
                applianceName = appEntity.name,
                category = cat,
                diagnosis = diagnosis,
                report = report
            )
        }
    }

    fun openSavedScan(scanId: Long, onLoaded: () -> Unit) {
        viewModelScope.launch {
            val loaded = repository.loadScanDiagnosis(scanId) ?: return@launch
            val (rec, diag) = loaded
            val cat = runCatching { MachineCategory.valueOf(rec.categoryName) }
                .getOrDefault(MachineCategory.FAN)
            val report = OfflineDiagnosticEngine.generate(cat, diag)
            _activeVerdict.value = VerdictBundle(
                applianceName = rec.applianceName,
                category = cat,
                diagnosis = diag,
                report = report.copy(summaryEn = rec.summaryEn, summaryHi = rec.summaryHi)
            )
            onLoaded()
        }
    }
}
