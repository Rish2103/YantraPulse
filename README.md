# YantraPulse — Physics-Guided Smartphone Acoustic & Micro-Vibration Stethoscope

**iQOO Builders Cup – India Edition | Track: Smart Living**  
**100% Standard Android APIs • Zero External Hardware • Offline-Capable Core**

![YantraPulse Architecture](docs/YantraPulse_Architecture_Diagram.png)

## Quick Links
- **[Prototype Pitch Deck (PDF)](docs/YantraPulse_Prototype_Pitch_Deck.pdf)**
- **[90-Second Demo Walkthrough](docs/Prototype_Demo_Script.md)**
- **Installable APK:** See **Releases** (or `submission_pack/YantraPulse-v1.0-prototype.apk`)

## Why YantraPulse?
Over **150M+ Indian households and MSMEs** rely on rotating machines (fans, water pumps, ACs, washing machines, refrigerators, two-wheelers) without early fault visibility—turning minor ₹200 bearing/balance issues into ₹5,000–₹15,000 motor burnouts and repair overcharging.

Pressing any standard Android phone against a machine's stationary housing for **8–10 seconds** fuses:
1. **`SensorManager` (`HIGH_SAMPLING_RATE_SENSORS`):** 200–400 Hz Accelerometer + Gyroscope with adaptive uniform timestamp resampling, 6 Hz high-pass hand-tilt filtering, dominant-axis projection, and hand-slip pause.
2. **`AudioRecord` (`UNPROCESSED` 48 kHz PCM):** 1.5s pre-contact ambient room noise calibration + spectral subtraction + **IMU-Mic Cross-Sensor Physics Coherence Gate** + **50/100 Hz Mains Hum Discriminator**.
3. **`CameraX` + Torch + ML Kit OCR:** AR placement reticle, nameplate OCR (comparing Rated vs. Measured RPM), and error-LED blink counting.
4. **Dual-Mode Edge AI:** Mode A (`10s Healthy Baseline` in Room SQLite) + Mode B (`yantrapulse_fault_v1.tflite` LiteRT Dual-Branch Conv2D + Physics MLP over 64-band Log-Mel + 13 MFCCs).
5. **Mechanic-Proof Bilingual Report:** 0–100 Health Score, Green-vs-Red overlaid FFT diff, English + Hindi voice readout (`TextToSpeech`), fair Indian repair estimate (₹), and 1-page vector PDF / PNG Share Card.

## Repository Structure
- `app/` — Jetpack Compose 60fps Oscilloscope UI, Sensors, CameraX, Room DB, Hybrid Reasoning, TTS, PDF/PNG Export
- `core-dsp/` — Adaptive IMU Resampler, Radix-2 FFT, Kurtosis, Crest Factor, Spectral Centroid, HPS RPM, Coherence Gate, `PhysicsFaultScorer`
- `core-ml/` — 64-band Log-Mel + 13 MFCC Extractor & Google LiteRT `AnomalyClassifier`
- `ml-training/` — NumPy + TFL3 FlatBuffer training & verification scripts (`train_mimii_litert.py`, `verify_tflite.py`)

## Build & Verify
```powershell
.\gradlew.bat :core-dsp:test :core-ml:testDebugUnitTest :app:testDebugUnitTest assembleDebug
```
All **9/9 JVM unit tests** (`DspEngineTest`: 6/6, `MelMfccExtractorTest`: 1/1, `OfflineDiagnosticEngineTest`: 2/2) pass and `assembleDebug` builds the installable APK cleanly.
