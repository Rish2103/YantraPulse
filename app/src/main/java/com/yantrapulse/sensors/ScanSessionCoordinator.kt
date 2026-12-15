package com.yantrapulse.sensors

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.yantrapulse.data.YantraRepository
import com.yantrapulse.dsp.BaselineProfile
import com.yantrapulse.dsp.CoherenceGate
import com.yantrapulse.dsp.DspEngine
import com.yantrapulse.dsp.HarmonicProfile
import com.yantrapulse.dsp.MachineCategory
import com.yantrapulse.dsp.PhysicsFaultScorer
import com.yantrapulse.dsp.ScanDiagnosis
import com.yantrapulse.dsp.SpectralFrame
import com.yantrapulse.dsp.TimeDomainMetrics
import com.yantrapulse.ml.AnomalyClassifier
import com.yantrapulse.ml.MelMfccExtractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

enum class ScanPhase {
    IDLE,
    AMBIENT_CALIBRATING,
    WAITING_FOR_CONTACT,
    SCANNING,
    HAND_SLIP_PAUSE,
    ANALYZING,
    COMPLETE
}

enum class ScanMode(val durationSec: Int, val label: String) {
    DIAGNOSE(8, "Diagnose (8s)"),
    SAVE_BASELINE(10, "Save 10s Healthy Baseline")
}

data class LiveScanState(
    val phase: ScanPhase = ScanPhase.IDLE,
    val mode: ScanMode = ScanMode.DIAGNOSE,
    val progress: Float = 0f,
    val statusBanner: String = "Ready to scan",
    val activeAudioSource: String = "UNPROCESSED",
    val samplePreset: DemoSamplePreset = DemoSamplePreset.LIVE_HARDWARE,
    val latestFrame: SpectralFrame? = null,
    val validFramesCollected: Int = 0,
    val completedDiagnosis: ScanDiagnosis? = null,
    val completedBaseline: BaselineProfile? = null,
    val errorMessage: String? = null
)

class ScanSessionCoordinator(
    private val context: Context,
    private val repository: YantraRepository,
    private val classifier: AnomalyClassifier
) {
    private val imuCapture = ImuCaptureManager(context)
    private val audioCapture = AudioCaptureManager(context)
    private val replaySource = RecordedSampleReplaySource(DemoSamplePreset.HEALTHY_DESK_FAN)
    private val coherenceGate = CoherenceGate(audioSpectrumSize = 2049)

    private val _state = MutableStateFlow(LiveScanState())
    val state: StateFlow<LiveScanState> = _state.asStateFlow()

    private var scanJob: Job? = null
    private val audioReadBuf = FloatArray(48000)

    fun startSession(
        scope: CoroutineScope,
        applianceId: Long,
        category: MachineCategory,
        mode: ScanMode,
        preset: DemoSamplePreset,
        ratedRpm: Float?
    ) {
        stopSession()
        coherenceGate.resetAmbient()
        replaySource.setPreset(preset)

        val isReplay = preset != DemoSamplePreset.LIVE_HARDWARE
        if (!isReplay) {
            imuCapture.start()
            audioCapture.start()
        }

        _state.value = LiveScanState(
            phase = ScanPhase.AMBIENT_CALIBRATING,
            mode = mode,
            progress = 0f,
            statusBanner = "Measuring room ambient noise floor (1.5s)...",
            activeAudioSource = if (isReplay) preset.shortTag else audioCapture.activeAudioSourceName,
            samplePreset = preset
        )

        scanJob = scope.launch(Dispatchers.Default) {
            val ambientDurationMs = 1500L
            val targetScanMs = mode.durationSec * 1000L
            val sessionStartMs = System.currentTimeMillis()
            var scanElapsedMs = 0L
            var lastTickMs = sessionStartMs

            val validFrames = mutableListOf<SpectralFrame>()
            var lastAudio48kForMl = FloatArray(48000)

            while (isActive) {
                delay(50L)
                val now = System.currentTimeMillis()
                val dt = now - lastTickMs
                lastTickMs = now

                val isAmbient = (now - sessionStartMs) < ambientDurationMs
                val (imuSamples, audio48k) = if (isReplay) {
                    replaySource.generateWindow(isAmbientPhase = isAmbient, imuCount = 1100, audioCount = 48000)
                } else {
                    val imuSnap = imuCapture.snapshotLatest(1200)
                    val readCount = audioCapture.readLatest(48000, audioReadBuf)
                    val audioSlice = if (readCount > 4096) audioReadBuf.copyOfRange(0, readCount) else FloatArray(48000)
                    imuSnap to audioSlice
                }

                val frame = processWindow(
                    imuSamples = imuSamples,
                    audio48k = audio48k,
                    category = category,
                    isAmbientPhase = isAmbient
                )

                if (isAmbient) {
                    val p = ((now - sessionStartMs).toFloat() / ambientDurationMs).coerceIn(0f, 1f)
                    _state.value = _state.value.copy(
                        phase = ScanPhase.AMBIENT_CALIBRATING,
                        progress = p * 0.15f,
                        statusBanner = "Calibrating room noise (${"%.0f".format(frame.ambientNoiseDb)} dB)...",
                        latestFrame = frame
                    )
                    continue
                }

                if (frame.handSlipDetected) {
                    _state.value = _state.value.copy(
                        phase = ScanPhase.HAND_SLIP_PAUSE,
                        statusBanner = "Hand slip detected — hold phone steady against housing",
                        latestFrame = frame
                    )
                    continue
                }

                // Contact check: on live hardware, require gentle housing vibration OR accept after 2.5s wait
                val waitTimedOut = (now - sessionStartMs) > (ambientDurationMs + 2500L)
                if (!isReplay && !frame.isCoupled && !waitTimedOut && validFrames.isEmpty()) {
                    _state.value = _state.value.copy(
                        phase = ScanPhase.WAITING_FOR_CONTACT,
                        statusBanner = category.placementHintEn,
                        latestFrame = frame
                    )
                    continue
                }

                scanElapsedMs += dt
                validFrames.add(frame)
                lastAudio48kForMl = audio48k
                val scanProgress = (scanElapsedMs.toFloat() / targetScanMs).coerceIn(0f, 1f)

                _state.value = _state.value.copy(
                    phase = ScanPhase.SCANNING,
                    progress = 0.15f + 0.80f * scanProgress,
                    statusBanner = "Coupled @ ${frame.imuSampleRateHz.toInt()} Hz | Room Floor: ${"%.0f".format(frame.ambientNoiseDb)} dB",
                    latestFrame = frame,
                    validFramesCollected = validFrames.size
                )

                if (scanElapsedMs >= targetScanMs) break
            }

            // Capture complete — stop sensors cleanly BEFORE haptic pulse (Haptic-Mute Guard!)
            if (!isReplay) {
                imuCapture.stop()
                audioCapture.stop()
            }
            triggerPostScanHaptic()

            _state.value = _state.value.copy(
                phase = ScanPhase.ANALYZING,
                progress = 0.96f,
                statusBanner = "Running LiteRT & Physics Fusion..."
            )

            val aggregated = aggregateFrames(validFrames)
            if (mode == ScanMode.SAVE_BASELINE) {
                val baseline = BaselineProfile(
                    applianceId = applianceId,
                    category = category,
                    capturedAtMs = System.currentTimeMillis(),
                    imuRms = aggregated.imuMetrics.rms,
                    imuPeakToPeak = aggregated.imuMetrics.peakToPeak,
                    imuKurtosis = aggregated.imuMetrics.kurtosis,
                    gyroWobbleRms = aggregated.gyroWobbleRms,
                    fundamentalHz = aggregated.harmonics.fundamentalHz,
                    h1Energy = aggregated.harmonics.h1Energy,
                    h2Energy = aggregated.harmonics.h2Energy,
                    h3Energy = aggregated.harmonics.h3Energy,
                    spectralCentroidHz = aggregated.spectralCentroidHz,
                    imuSpectrumDbDownsampled = DspEngine.downsampleSpectrum(aggregated.imuSpectrumDb, 64),
                    audioSpectrumDbDownsampled = DspEngine.downsampleSpectrum(aggregated.audioSpectrumDb, 64)
                )
                repository.saveBaseline(baseline)
                _state.value = _state.value.copy(
                    phase = ScanPhase.COMPLETE,
                    progress = 1f,
                    statusBanner = "Healthy Baseline Saved!",
                    completedBaseline = baseline
                )
            } else {
                val mlPred = classifier.predict(lastAudio48kForMl, aggregated)
                val savedBaseline = repository.loadBaseline(applianceId)
                val diagnosis = PhysicsFaultScorer.score(
                    category = category,
                    frame = aggregated,
                    baseline = savedBaseline,
                    liteRtAnomalyScore = mlPred.anomalyScore,
                    liteRtClassProbs = mlPred.classProbs,
                    ratedRpm = ratedRpm
                )
                _state.value = _state.value.copy(
                    phase = ScanPhase.COMPLETE,
                    progress = 1f,
                    statusBanner = "Diagnosis Complete",
                    completedDiagnosis = diagnosis
                )
            }
        }
    }

    fun stopSession() {
        scanJob?.cancel()
        scanJob = null
        imuCapture.stop()
        audioCapture.stop()
        _state.value = _state.value.copy(phase = ScanPhase.IDLE, progress = 0f)
    }

    private fun processWindow(
        imuSamples: List<com.yantrapulse.dsp.ImuSample>,
        audio48k: FloatArray,
        category: MachineCategory,
        isAmbientPhase: Boolean
    ): SpectralFrame {
        val resampled = DspEngine.resampleImuUniform(imuSamples, targetSize = 1024)
        val imuMetrics = DspEngine.computeTimeMetrics(resampled.dominantSignal)
        val imuWindowed = DspEngine.applyHannWindow(resampled.dominantSignal)
        val imuAmp = DspEngine.realFftAmplitude(imuWindowed)
        val imuDb = DspEngine.amplitudeToDb(imuAmp)
        val imuBinHz = resampled.sampleRateHz / 1024f

        val audTail = if (audio48k.size >= 4096) {
            audio48k.copyOfRange(audio48k.size - 4096, audio48k.size)
        } else {
            FloatArray(4096).also { audio48k.copyInto(it, 4096 - audio48k.size) }
        }
        val audDcFree = DspEngine.removeDcOffset(audTail)
        val audMetrics = DspEngine.computeTimeMetrics(audDcFree)
        val audAmpRaw = DspEngine.realFftAmplitude(DspEngine.applyHannWindow(audDcFree))
        val audBinHz = AudioCaptureManager.SAMPLE_RATE / 4096f

        if (isAmbientPhase) {
            coherenceGate.updateAmbientNoise(audAmpRaw)
        }
        val audAmpClean = coherenceGate.subtractRoomNoise(audAmpRaw)
        val audDb = DspEngine.amplitudeToDb(audAmpClean)

        // Precision low-band audio FFT (48kHz / 4 = 12kHz -> 4096 FFT = 2.93 Hz/bin)
        val audio12kSrc = if (audio48k.size >= 16384) {
            audio48k.copyOfRange(audio48k.size - 16384, audio48k.size)
        } else {
            FloatArray(16384).also { audio48k.copyInto(it, 16384 - audio48k.size) }
        }
        val audio12k = DspEngine.decimateBy4(DspEngine.removeDcOffset(audio12kSrc))
        val audLowAmp = DspEngine.realFftAmplitude(DspEngine.applyHannWindow(audio12k))
        val audLowBinHz = 12000f / 4096f

        val coherence = CoherenceGate.computeImuAudioCoherence(
            imuAmp = imuAmp,
            imuBinHz = imuBinHz,
            audioAmp = audLowAmp,
            audioBinHz = audLowBinHz,
            minHz = category.minRpmHz,
            maxHz = category.maxRpmHz
        )

        val coherentSpectrum = CoherenceGate.buildCoherentImuSpectrum(
            imuAmp = imuAmp,
            imuBinHz = imuBinHz,
            audioLowAmp = audLowAmp,
            audioLowBinHz = audLowBinHz
        )

        val harmonics = DspEngine.trackHarmonics(
            spectrum = coherentSpectrum,
            binHz = imuBinHz,
            minHz = category.minRpmHz,
            maxHz = category.maxRpmHz
        )

        val humOnly = CoherenceGate.isMainsElectricalHumOnly(
            imuAmp = imuAmp,
            imuBinHz = imuBinHz,
            kurtosis = imuMetrics.kurtosis,
            fundamentalHz = harmonics.fundamentalHz
        )

        val mfccSummary = MelMfccExtractor.extractFrom48k(audio48k).mfccMean
        val centroid = DspEngine.computeSpectralCentroidHz(audAmpClean, audBinHz)
        val hfRatio = DspEngine.computeHighFreqAcousticRatio(audAmpClean, audBinHz)

        val imuWaveDown = FloatArray(128) { i ->
            resampled.dominantSignal[(i * resampled.dominantSignal.size / 128).coerceIn(0, resampled.dominantSignal.lastIndex)]
        }
        val audWaveDown = FloatArray(128) { i ->
            audDcFree[(i * audDcFree.size / 128).coerceIn(0, audDcFree.lastIndex)]
        }

        return SpectralFrame(
            imuSampleRateHz = resampled.sampleRateHz,
            imuWaveform = imuWaveDown,
            audioWaveform = audWaveDown,
            imuSpectrumDb = imuDb,
            imuBinHz = imuBinHz,
            audioSpectrumDb = audDb,
            audioBinHz = audBinHz,
            imuMetrics = imuMetrics,
            audioMetrics = audMetrics,
            gyroWobbleRms = resampled.gyroWobbleRms,
            spectralCentroidHz = centroid,
            highFreqAcousticRatio = hfRatio,
            harmonics = harmonics,
            coherenceScore = coherence,
            ambientNoiseDb = coherenceGate.getAmbientNoiseDb(),
            isCoupled = imuMetrics.rms > 0.035f || resampled.gyroWobbleRms > 0.006f,
            handSlipDetected = resampled.handSlipDetected,
            electricalHumDetected = humOnly,
            mfccSummary = mfccSummary
        )
    }

    private fun aggregateFrames(frames: List<SpectralFrame>): SpectralFrame {
        if (frames.isEmpty()) {
            return SpectralFrame(
                imuSampleRateHz = 200f,
                imuWaveform = FloatArray(128),
                audioWaveform = FloatArray(128),
                imuSpectrumDb = FloatArray(513) { -80f },
                imuBinHz = 200f / 1024f,
                audioSpectrumDb = FloatArray(2049) { -80f },
                audioBinHz = 48000f / 4096f,
                imuMetrics = TimeDomainMetrics(0f, 0f, 0f, 3f),
                audioMetrics = TimeDomainMetrics(0f, 0f, 0f, 3f),
                gyroWobbleRms = 0f,
                spectralCentroidHz = 0f,
                highFreqAcousticRatio = 0f,
                harmonics = HarmonicProfile(0f, 0f, 0f, 0f, 0f, 0f, 0f),
                coherenceScore = 0f,
                ambientNoiseDb = -60f,
                isCoupled = false,
                handSlipDetected = false,
                electricalHumDetected = false,
                mfccSummary = FloatArray(13)
            )
        }
        // Use second half of frames once buffers are saturated + steady-state
        val steady = if (frames.size > 6) frames.subList(frames.size / 3, frames.size) else frames
        val n = steady.size.toFloat()
        val last = steady.last()

        val avgImuSpec = FloatArray(last.imuSpectrumDb.size)
        val avgAudSpec = FloatArray(last.audioSpectrumDb.size)
        for (f in steady) {
            for (i in avgImuSpec.indices) avgImuSpec[i] += f.imuSpectrumDb[min(i, f.imuSpectrumDb.lastIndex)]
            for (i in avgAudSpec.indices) avgAudSpec[i] += f.audioSpectrumDb[min(i, f.audioSpectrumDb.lastIndex)]
        }
        for (i in avgImuSpec.indices) avgImuSpec[i] /= n
        for (i in avgAudSpec.indices) avgAudSpec[i] /= n

        return last.copy(
            imuSpectrumDb = avgImuSpec,
            audioSpectrumDb = avgAudSpec,
            imuMetrics = TimeDomainMetrics(
                rms = steady.map { it.imuMetrics.rms }.average().toFloat(),
                peakToPeak = steady.map { it.imuMetrics.peakToPeak }.average().toFloat(),
                crestFactor = steady.map { it.imuMetrics.crestFactor }.average().toFloat(),
                kurtosis = steady.map { it.imuMetrics.kurtosis }.average().toFloat()
            ),
            gyroWobbleRms = steady.map { it.gyroWobbleRms }.average().toFloat(),
            spectralCentroidHz = steady.map { it.spectralCentroidHz }.average().toFloat(),
            highFreqAcousticRatio = steady.map { it.highFreqAcousticRatio }.average().toFloat(),
            coherenceScore = steady.map { it.coherenceScore }.average().toFloat(),
            harmonics = HarmonicProfile(
                fundamentalHz = steady.map { it.harmonics.fundamentalHz }.sorted()[steady.size / 2],
                estimatedRpm = steady.map { it.harmonics.estimatedRpm }.sorted()[steady.size / 2],
                subHarmonicEnergy = steady.map { it.harmonics.subHarmonicEnergy }.average().toFloat(),
                h1Energy = steady.map { it.harmonics.h1Energy }.average().toFloat(),
                h2Energy = steady.map { it.harmonics.h2Energy }.average().toFloat(),
                h3Energy = steady.map { it.harmonics.h3Energy }.average().toFloat(),
                totalHarmonicDistortion = steady.map { it.harmonics.totalHarmonicDistortion }.average().toFloat()
            )
        )
    }

    private fun triggerPostScanHaptic() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator.vibrate(VibrationEffect.createOneShot(35L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }
}
