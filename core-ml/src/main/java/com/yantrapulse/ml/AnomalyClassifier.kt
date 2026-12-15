package com.yantrapulse.ml

import android.content.Context
import com.yantrapulse.dsp.FaultClass
import com.yantrapulse.dsp.SpectralFrame
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.max

/**
 * Thread-safe LiteRT (TFLite) Dual-Branch Fault Classifier.
 * Input 0: [1, 64, 64, 1] Log-Mel Spectrogram
 * Input 1: [1, 14] Physics + MFCC summary feature vector
 * Output 0: [1, 5] Softmax probabilities over
 *   [HEALTHY, ROTOR_UNBALANCE, MECHANICAL_LOOSENESS, BEARING_WEAR, FRICTION_CAVITATION]
 */
class AnomalyClassifier(
    context: Context,
    modelAssetName: String = DEFAULT_MODEL_ASSET
) : AutoCloseable {

    data class Prediction(
        val anomalyScore: Float,
        val classProbs: Map<FaultClass, Float>,
        val inferenceMs: Float,
        val usedLiteRtModel: Boolean
    )

    private var interpreter: Interpreter? = null
    private val lock = Any()

    init {
        interpreter = runCatching {
            val buffer = loadModelFile(context, modelAssetName)
            val options = Interpreter.Options().apply {
                setNumThreads(4)
            }
            Interpreter(buffer, options)
        }.getOrNull()
    }

    fun isModelLoaded(): Boolean = interpreter != null

    fun predict(audio48k: FloatArray, frame: SpectralFrame): Prediction {
        val t0 = System.nanoTime()
        val melAndMfcc = MelMfccExtractor.extractFrom48k(audio48k)
        val physicsVec = buildPhysicsVector(frame, melAndMfcc.mfccMean)

        val activeInterpreter = interpreter
        if (activeInterpreter != null) {
            val probs = runCatching {
                synchronized(lock) {
                    val melBuf = ByteBuffer.allocateDirect(4 * 64 * 64)
                        .order(ByteOrder.nativeOrder())
                    for (v in melAndMfcc.logMelFlat) melBuf.putFloat(v)
                    melBuf.rewind()

                    val physBuf = ByteBuffer.allocateDirect(4 * 14)
                        .order(ByteOrder.nativeOrder())
                    for (v in physicsVec) physBuf.putFloat(v)
                    physBuf.rewind()

                    val outArray = Array(1) { FloatArray(5) }
                    activeInterpreter.runForMultipleInputsOutputs(
                        arrayOf(melBuf, physBuf),
                        mapOf(0 to outArray)
                    )
                    outArray[0]
                }
            }.getOrNull()

            if (probs != null && probs.size == 5) {
                val map = mapOf(
                    FaultClass.HEALTHY to probs[0],
                    FaultClass.ROTOR_UNBALANCE to probs[1],
                    FaultClass.MECHANICAL_LOOSENESS to probs[2],
                    FaultClass.BEARING_WEAR to probs[3],
                    FaultClass.FRICTION_CAVITATION to probs[4]
                )
                val anomaly = (1f - probs[0]).coerceIn(0f, 1f)
                val ms = (System.nanoTime() - t0) / 1_000_000f
                return Prediction(anomaly, map, ms, usedLiteRtModel = true)
            }
        }

        // Fallback deterministic distribution if model asset isn't bundled
        val ms = (System.nanoTime() - t0) / 1_000_000f
        return Prediction(
            anomalyScore = 0.25f,
            classProbs = mapOf(
                FaultClass.HEALTHY to 0.75f,
                FaultClass.ROTOR_UNBALANCE to 0.10f,
                FaultClass.MECHANICAL_LOOSENESS to 0.05f,
                FaultClass.BEARING_WEAR to 0.05f,
                FaultClass.FRICTION_CAVITATION to 0.05f
            ),
            inferenceMs = ms,
            usedLiteRtModel = false
        )
    }

    private fun buildPhysicsVector(frame: SpectralFrame, mfcc: FloatArray): FloatArray {
        val h1 = max(frame.harmonics.h1Energy, 1e-5f)
        return floatArrayOf(
            (frame.imuMetrics.rms / 1.0f).coerceIn(0f, 3f),
            (frame.imuMetrics.peakToPeak / 3.0f).coerceIn(0f, 3f),
            (frame.imuMetrics.crestFactor / 6.0f).coerceIn(0f, 2f),
            ((frame.imuMetrics.kurtosis - 3.0f) / 4.0f).coerceIn(-0.5f, 3f),
            (frame.gyroWobbleRms / 0.25f).coerceIn(0f, 3f),
            (frame.harmonics.h1Energy / 1.0f).coerceIn(0f, 3f),
            (frame.harmonics.h2Energy / h1).coerceIn(0f, 3f),
            (frame.harmonics.h3Energy / h1).coerceIn(0f, 3f),
            frame.highFreqAcousticRatio.coerceIn(0f, 3f),
            (frame.spectralCentroidHz / 4000f).coerceIn(0f, 2f),
            frame.coherenceScore.coerceIn(0f, 1f),
            (mfcc.getOrElse(0) { 0f } / 20f).coerceIn(-3f, 3f),
            (mfcc.getOrElse(1) { 0f } / 10f).coerceIn(-3f, 3f),
            (mfcc.getOrElse(2) { 0f } / 10f).coerceIn(-3f, 3f)
        )
    }

    private fun loadModelFile(context: Context, assetName: String): MappedByteBuffer {
        val afd = context.assets.openFd(assetName)
        FileInputStream(afd.fileDescriptor).use { fis ->
            val channel = fis.channel
            return channel.map(FileChannel.MapMode.READ_ONLY, afd.startOffset, afd.length)
        }
    }

    override fun close() {
        synchronized(lock) {
            interpreter?.close()
            interpreter = null
        }
    }

    companion object {
        const val DEFAULT_MODEL_ASSET = "yantrapulse_fault_v1.tflite"
    }
}
