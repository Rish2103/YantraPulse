# YantraPulse — Physics-Guided Smartphone Acoustic & Micro-Vibration Stethoscope

**iQOO Builders Cup – India Edition (Round 2) | Track: Smart Living**  
**100% Standard Android APIs • Zero External Hardware • Offline-Capable Core + Hybrid OpenRouter AI**

![YantraPulse Architecture](docs/YantraPulse_Architecture_Diagram.png)

## Quick Links
- **[Round 2 Architecture & Implementation Plan](docs/ROUND2_ARCHITECTURE_AND_IMPLEMENTATION.md)**
- **[Prototype Pitch Deck (PDF)](docs/YantraPulse_Prototype_Pitch_Deck.pdf)**
- **[90-Second Demo Walkthrough](docs/Prototype_Demo_Script.md)**

## Why YantraPulse?
Over **150M+ Indian households and MSMEs** rely on rotating machines (fans, water pumps, ACs, washing machines, refrigerators, two-wheelers) without early fault visibility—turning minor ₹200 bearing/balance issues into ₹5,000–₹15,000 motor burnouts and repair overcharging.

Pressing any standard Android phone against a machine's stationary housing for **8–10 seconds** fuses:
1. **`SensorManager` (`HIGH_SAMPLING_RATE_SENSORS`):** 200–400 Hz Accelerometer + Gyroscope with adaptive uniform timestamp resampling, **6 Hz high-pass filtering on both accelerometer and gyroscope** (eliminating hand-holding tremor), valid-slice time metrics (no zero-padding kurtosis bias), and **post-shake buffer flush + median aggregation**.
2. **`AudioRecord` (`UNPROCESSED` 48 kHz PCM):** 1.5s pre-contact ambient room noise calibration + spectral subtraction + **IMU-Mic Cross-Sensor Physics Coherence Gate** + **50/100 Hz Mains Hum Discriminator**.
3. **Machine-Specific Physics Envelopes (`MachinePhysicsProfile`):** Calibrated operating envelopes for **Fan, Water Pump, AC Unit, Washing Machine, Refrigerator, and Two-Wheeler** (accurately handling normal compressor valve pulses and refrigerant hiss).
4. **Dual-Mode Edge AI:** Mode A (`10s Healthy Reference` in Room SQLite v2) + Mode B (`yantrapulse_fault_v1.tflite` LiteRT Dual-Branch Conv2D + Physics MLP over 64-band Log-Mel + 13 MFCCs, trained with compressor/hiss augmentation and label smoothing).
5. **Instant Verdict + Hybrid OpenRouter AI:** Displays the deterministic `0–100` Health Score and score-adaptive plain-English/Hindi report in **<5 ms**, then streams in cloud AI calibration & explanations via **OpenRouter** (`z-ai/glm-5.3-flash` default, `deepseek/deepseek-v4.1-flash` fallback, plus selectable `xiaomi/mimo-v2.6-pro` and `anthropic/claude-opus-5.5` in Settings).
6. **CRED-Inspired Neo-Dark UI & Tactile Haptics:** Metallic gradient cards, dynamic category aurora, animated radial score rings, pulsing scan sonar, spring-press button physics with Android haptic feedback, bilingual TTS readout, and 1-page PDF / PNG Share Card export.

## Repository Structure
- `app/` — Jetpack Compose UI (`MachineDockScreen`, `LiveScanScreen`, `VerdictReportScreen`, `HistoryDriftScreen`, `YantraMotion` haptics/animations), Sensors (`ImuCaptureManager`, `AudioCaptureManager`, `ScanSessionCoordinator`), CameraX OCR/LED, Room DB v2, `HybridReasoningEngine` + `OfflineDiagnosticEngine`, TTS, PDF/PNG Export
- `core-dsp/` — Adaptive IMU Resampler, Radix-2 FFT, Kurtosis, Crest Factor, Spectral Centroid, HPS RPM, Coherence Gate, `MachinePhysicsProfile`, `PhysicsFaultScorer`
- `core-ml/` — 64-band Log-Mel + 13 MFCC Extractor & Google LiteRT `AnomalyClassifier`
- `ml-training/` — NumPy + TFL3 FlatBuffer training & verification scripts (`train_mimii_litert.py`, `verify_tflite.py`)
- `docs/` — Architecture diagrams, pitch deck, demo script, and Round 2 implementation documentation

## Build & Verify
```powershell
.\gradlew.bat test assembleDebug
```
All **12/12 JVM unit tests** (`DspEngineTest`: 8/8, `MelMfccExtractorTest`: 1/1, `OfflineDiagnosticEngineTest`: 3/3) pass and `assembleDebug` builds the installable APK (`app/build/outputs/apk/debug/app-debug.apk`).

### Optional Cloud AI Configuration
Add your OpenRouter or Gemini key to `local.properties` (git-ignored) or enter it directly in the app's **Settings** dialog:
```properties
LLM_PROVIDER=openrouter
LLM_API_KEY=sk-or-v1-...
```
