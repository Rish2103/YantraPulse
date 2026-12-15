package com.yantrapulse.sensors

import com.yantrapulse.dsp.ImuSample
import com.yantrapulse.dsp.MachineCategory
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Physics-calibrated Recorded Sample Replay profiles for Prototype & Emulator testing
 * when physical machine coupling isn't available yet.
 * Generates mathematically authentic IMU (400 Hz) + Audio (48 kHz) streams fed
 * straight through the real DSP, Coherence Gate, Mode A Baseline, and LiteRT pipeline.
 */
enum class DemoSamplePreset(
    val label: String,
    val shortTag: String,
    val defaultCategory: MachineCategory
) {
    LIVE_HARDWARE("Live Phone Sensors", "LIVE", MachineCategory.FAN),
    HEALTHY_DESK_FAN("Replay: Healthy Desk Fan (1440 RPM)", "HEALTHY FAN", MachineCategory.FAN),
    PAPERCLIP_UNBALANCE("Replay: Fan + Paperclip Unbalance", "PAPERCLIP 1x", MachineCategory.FAN),
    BEARING_WEAR_PUMP("Replay: Water Pump Bearing Wear", "BEARING WEAR", MachineCategory.WATER_PUMP),
    LOOSE_AC_BRACKET("Replay: AC Loose Mount / Rattle", "LOOSE MOUNT", MachineCategory.AIR_CONDITIONER)
}

class RecordedSampleReplaySource(private var preset: DemoSamplePreset) {

    private var tSec = 0.0
    private val rng = Random(2026)

    fun setPreset(newPreset: DemoSamplePreset) {
        preset = newPreset
    }

    fun generateWindow(
        isAmbientPhase: Boolean,
        imuCount: Int = 1100,
        audioCount: Int = 48000
    ): Pair<List<ImuSample>, FloatArray> {
        val imuList = ArrayList<ImuSample>(imuCount)
        val audio = FloatArray(audioCount)

        // Room chatter ambient spectrum (always present, even in ambient phase!)
        val ambientAudioAmp = 0.025
        val f0 = when (preset) {
            DemoSamplePreset.HEALTHY_DESK_FAN -> 24.0   // 1440 RPM
            DemoSamplePreset.PAPERCLIP_UNBALANCE -> 23.4 // 1404 RPM (slight drag)
            DemoSamplePreset.BEARING_WEAR_PUMP -> 48.0   // 2880 RPM
            DemoSamplePreset.LOOSE_AC_BRACKET -> 29.0    // 1740 RPM
            DemoSamplePreset.LIVE_HARDWARE -> 24.0
        }

        // Synthesize 1s of 48kHz audio
        for (i in 0 until audioCount) {
            val t = tSec + i.toDouble() / 48000.0
            var sample = ambientAudioAmp * sin(2.0 * PI * 240.0 * t) +
                ambientAudioAmp * 0.6 * sin(2.0 * PI * 510.0 * t) +
                (rng.nextDouble() - 0.5) * 0.015

            if (!isAmbientPhase) {
                when (preset) {
                    DemoSamplePreset.HEALTHY_DESK_FAN -> {
                        sample += 0.045 * sin(2.0 * PI * f0 * t) +
                            0.03 * sin(2.0 * PI * (f0 * 3.0) * t)
                    }
                    DemoSamplePreset.PAPERCLIP_UNBALANCE -> {
                        // Strong 1x aerodynamic + chassis thump
                        sample += 0.24 * sin(2.0 * PI * f0 * t) +
                            0.06 * sin(2.0 * PI * (2.0 * f0) * t) +
                            0.03 * sin(2.0 * PI * (f0 * 3.0) * t)
                    }
                    DemoSamplePreset.BEARING_WEAR_PUMP -> {
                        sample += 0.07 * sin(2.0 * PI * f0 * t)
                        val phaseMod = (i % 600)
                        if (phaseMod < 140) {
                            val env = exp(-phaseMod / 26.0)
                            sample += 0.34 * env * sin(2.0 * PI * 3900.0 * t)
                        }
                    }
                    DemoSamplePreset.LOOSE_AC_BRACKET -> {
                        sample += 0.09 * sin(2.0 * PI * f0 * t) +
                            0.14 * sin(2.0 * PI * (0.5 * f0) * t) +
                            0.20 * sin(2.0 * PI * (2.0 * f0) * t) +
                            0.15 * sin(2.0 * PI * (3.0 * f0) * t)
                    }
                    DemoSamplePreset.LIVE_HARDWARE -> Unit
                }
            }
            audio[i] = sample.toFloat().coerceIn(-0.98f, 0.98f)
        }

        // Synthesize 400Hz jittered IMU stream matching the exact same physics
        var ns = (tSec * 1_000_000_000.0).toLong()
        for (i in 0 until imuCount) {
            val t = ns / 1_000_000_000.0
            var ay = (rng.nextDouble() - 0.5) * 0.015
            var gx = 0.004
            if (!isAmbientPhase) {
                when (preset) {
                    DemoSamplePreset.HEALTHY_DESK_FAN -> {
                        ay += 0.08 * sin(2.0 * PI * f0 * t) + 0.012 * sin(2.0 * PI * (2.0 * f0) * t)
                        gx = 0.012 * sin(2.0 * PI * f0 * t)
                    }
                    DemoSamplePreset.PAPERCLIP_UNBALANCE -> {
                        ay += 0.68 * sin(2.0 * PI * f0 * t) + 0.07 * sin(2.0 * PI * (2.0 * f0) * t)
                        gx = 0.14 * sin(2.0 * PI * f0 * t)
                    }
                    DemoSamplePreset.BEARING_WEAR_PUMP -> {
                        ay += 0.18 * sin(2.0 * PI * f0 * t)
                        if (i % 35 == 0) ay += 1.45
                        if (i % 35 == 1) ay -= 0.75
                        gx = 0.05 * sin(2.0 * PI * f0 * t)
                    }
                    DemoSamplePreset.LOOSE_AC_BRACKET -> {
                        ay += 0.22 * sin(2.0 * PI * f0 * t) +
                            0.26 * sin(2.0 * PI * (0.5 * f0) * t) +
                            0.36 * sin(2.0 * PI * (2.0 * f0) * t) +
                            0.24 * sin(2.0 * PI * (3.0 * f0) * t)
                        gx = 0.16 * sin(2.0 * PI * (2.0 * f0) * t)
                    }
                    DemoSamplePreset.LIVE_HARDWARE -> Unit
                }
            }
            imuList.add(
                ImuSample(
                    timestampNs = ns,
                    ax = (0.04 * ay).toFloat(),
                    ay = ay.toFloat(),
                    az = 9.81f + (0.02 * ay).toFloat(),
                    gx = gx.toFloat(),
                    gy = (0.3 * gx).toFloat(),
                    gz = (0.2 * gx).toFloat()
                )
            )
            ns += 2_500_000L + rng.nextLong(-250_000L, 250_000L)
        }

        tSec += 0.04
        return imuList to audio
    }
}
