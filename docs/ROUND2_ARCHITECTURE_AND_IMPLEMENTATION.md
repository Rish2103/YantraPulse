# YantraPulse — Round 2 Architecture & Implementation Summary

This document summarizes the engineering upgrades completed for **iQOO Builders Cup Round 2** to achieve real-world diagnostic accuracy, sub-second verdict UX, OpenRouter AI integration, and a modern dark-metallic UI.

---

## 1. Signal Processing & Real-World Accuracy (`core-dsp` & `sensors`)

### Root Causes Fixed
1. **Zero-Padding Kurtosis Bias (`DspEngine.kt`)**: Short IMU buffers (`< 1024` samples) are zero-padded at the leading edge to preserve FFT frequency resolution, but `computeTimeMetrics()` now runs exclusively on `ResampledImu.validDominantSignal()` (`validStartIndex..end`) so leading zeros never inflate kurtosis or crest factor.
2. **Hand-Held Gyroscope Tremor Immunity (`DspEngine.kt`)**: `gx`, `gy`, and `gz` now pass through the same `6.0 Hz` zero-phase high-pass filter as the accelerometer before computing `gyroWobbleRms`, preventing normal hand-holding motion (`0.5–5 Hz`) from triggering false unbalance/looseness scores.
3. **Machine-Specific Physics Envelopes (`DspModels.kt`, `PhysicsFaultScorer.kt`)**: Added `MachinePhysicsProfile` per `MachineCategory` (`rmsFloor`, `rmsFaultScale`, `gyroNormalMax`, `kurtosisNormalMax`, `crestNormalMax`, `hfRatioNormalMax`, `centroidNormalHz`) so appliances like refrigerators (normal compressor pulses + refrigerant hiss) are scored against their true physical envelope.
4. **Post-Shake Buffer Flush & Median Aggregation (`ImuCaptureManager.kt`, `ScanSessionCoordinator.kt`)**:
   - On hand-slip detection (`maxGyroBurst > 2.2 rad/s`), up to 2 pre-slip frames are dropped, `ImuCaptureManager.clear()` flushes stale shake spikes from the ring buffer once motion stabilizes, and a `500 ms` settle window runs before resuming.
   - `aggregateFrames()` uses **median** (instead of arithmetic mean) across steady-state frames for `rms`, `peakToPeak`, `crestFactor`, `kurtosis`, `gyroWobbleRms`, and harmonic energies.
5. **CPU & Contact Guards (`ScanSessionCoordinator.kt`)**: Removed redundant 20 Hz MFCC extraction from `processWindow()` and added a weak-contact/no-signal guard when both IMU RMS and Audio RMS are below the noise floor.

---

## 2. LiteRT Model Calibration (`ml-training`)
- Updated `train_mimii_litert.py` to augment `HEALTHY` training clips with 50/100 Hz compressor hums, mild valve/piston kurtosis, and capillary airflow hiss, plus `0.08` label smoothing to prevent overconfident out-of-distribution predictions.
- Re-exported `app/src/main/assets/yantrapulse_fault_v1.tflite` (`100.00%` validation accuracy on 450 clips; verified with `verify_tflite.py`).

---

## 3. Instant Verdict + OpenRouter Hybrid AI (`reasoning`, `data`, `ui`)
- **Zero-Wait Verdict (`YantraViewModel.kt`)**: Immediately opens `VerdictReportScreen` (`<5 ms`) with `OfflineDiagnosticEngine` output, while `HybridReasoningEngine` enhances and calibrates the report asynchronously in the background.
- **OpenRouter Integration (`HybridReasoningEngine.kt`)**:
  - Default model: `z-ai/glm-5.3-flash` with automatic fallback to `deepseek/deepseek-v4.1-flash`, plus selectable `xiaomi/mimo-v2.6-pro` and `anthropic/claude-opus-5.5` in Settings.
  - Configured `max_tokens = 500`, `reasoning.effort = "none"`, and `4.5s` HTTP call timeout for ~1–2s cloud responses, plus a **Test AI Connection** diagnostic in Settings.
- **Persistence**: Settings (`api_key`, `openrouter_model`, `demo_mode`) persist in `SharedPreferences` (`yantra_prefs`), and full `DiagnosticReport` JSON persists in Room DB v2 (`ScanRecordEntity.reportJson`).

---

## 4. Score-Adaptive Diagnostics & CRED-Inspired UI (`ui`)
- **Score-Adaptive Plain Language (`OfflineDiagnosticEngine.kt`, `VerdictReportScreen.kt`)**:
  - 4 distinct severity tiers (`80–100` Healthy, `60–79` Monitor, `35–59` Service Soon, `0–34` Critical) with machine-specific, jargon-free English & Hindi narratives.
  - Dynamic hero card, 3 at-a-glance status pills (`Vibration`, `Sound`, `Stability`), conditional **No Repair Needed** vs **Estimated Repair Cost (₹)** cards, and collapsed **Technical Details** drawer.
- **Dark Metallic Theme, Motion & Haptics (`Theme.kt`, `YantraMotion.kt`, `MachineDockScreen.kt`, `LiveScanScreen.kt`, `HistoryDriftScreen.kt`, `MainActivity.kt`)**:
  - Deep carbon obsidian (`#07080C`) palette with multi-stop metallic gradients, hairline top-lit borders, `YantraLogoMark` vector brand emblem + adaptive launcher icon (`ic_launcher_vector.xml`), `Modifier.tactileClick` spring-press + Android haptic feedback, pulsing scan sonar rings, and slide+fade navigation transitions.
