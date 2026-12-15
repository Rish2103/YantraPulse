# YantraPulse — Attachable Prototype & 90-Second Demo Guide

## Files Ready to Upload / Link on Submission Portal
1. **Installable Prototype APK:** `submission_pack/YantraPulse-v1.0-prototype.apk`
2. **Pitch & Architecture Deck (PDF):** `submission_pack/YantraPulse_Prototype_Pitch_Deck.pdf`
3. **High-DPI Architecture Diagram:** `submission_pack/YantraPulse_Architecture_Diagram.png`
4. **Polished Round 1 Submission Copy:** `submission_pack/Round1_Submission_Copy.md`
5. **Full Android Source Repository:** `YantraPulse/`

## 90-Second Prototype Demo Walkthrough (Phone or Emulator)
1. **0:00–0:15 (Machine Dock):** Open YantraPulse. Highlight the 6 rotating machine categories, saved Mode A appliances, and the **Signal Input Source** strip (`LIVE` for real phones, or `HEALTHY FAN` / `PAPERCLIP 1x` / `BEARING WEAR` / `LOOSE MOUNT` for instant waveform replay).
2. **0:15–0:35 (Mode A Healthy Baseline):** Select `Demo USB Desk Fan`, tap **Record 10s Baseline**, and run scan (`HEALTHY FAN` or live clean fan). Show live 60fps Vibration FFT (`1x` ~24 Hz / `1,440 RPM`) + Acoustic Spectrum + Room Noise calibration.
3. **0:35–1:05 (Paperclip Unbalance Fault Detection):** Switch to `PAPERCLIP 1x` (or clip a small paperclip to one blade on a physical fan) and tap **Quick Scan**. Watch the `1x` harmonic peak surge `+14+ dB` and trigger **`Mechanical Rotor Unbalance`**.
4. **1:05–1:30 (Mechanic-Proof Bilingual Report & Export):** On the Verdict screen, show:
   - The **Green (Healthy) vs. Red (Fault)** overlaid FFT comparison,
   - **EN / हिंदी** toggle + **🔊 Speak** voice readout,
   - **Fair Indian Repair Estimate (₹)** & anti-overcharge technician brief,
   - **Export PDF** / **Share Card** generating a 1-page Diagnostic Certificate offline.
