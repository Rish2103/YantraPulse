package com.yantrapulse.ml

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class MelMfccExtractorTest {

    @Test
    fun `extractFrom16k matches python reference mel and mfcc parity vector`() {
        val sr = 16000
        val audio16k = FloatArray(sr) { i ->
            val t = i.toDouble() / sr
            (0.3 * sin(2.0 * PI * 440.0 * t) + 0.15 * sin(2.0 * PI * 1200.0 * t)).toFloat()
        }

        val result = MelMfccExtractor.extractFrom16k(audio16k)
        assertEquals(64 * 64, result.logMelFlat.size)
        assertEquals(13, result.mfccMean.size)

        val refStream = javaClass.classLoader!!.getResourceAsStream("mel_parity_reference.json")
        if (refStream != null) {
            val json = refStream.bufferedReader().readText()
            // Parse mel_first_16 and mfcc_mean cleanly without extra test deps
            val melArr = parseJsonFloatArray(json, "mel_first_16")
            val mfccArr = parseJsonFloatArray(json, "mfcc_mean")

            assertEquals(16, melArr.size)
            for (i in 0 until 16) {
                assertTrue(
                    "Mel bin $i mismatch: kotlin=${result.logMelFlat[i]} vs python=${melArr[i]}",
                    abs(result.logMelFlat[i] - melArr[i]) < 1e-2f
                )
            }
            assertEquals(13, mfccArr.size)
            for (i in 0 until 13) {
                assertTrue(
                    "MFCC[$i] mismatch: kotlin=${result.mfccMean[i]} vs python=${mfccArr[i]}",
                    abs(result.mfccMean[i] - mfccArr[i]) < 5e-2f
                )
            }
        }
    }

    private fun parseJsonFloatArray(json: String, key: String): List<Float> {
        val afterKey = json.substringAfter("\"$key\"")
        val block = afterKey.substringAfter("[").substringBefore("]")
        return block.split(",")
            .mapNotNull { it.trim().toFloatOrNull() }
    }
}
