package com.yantrapulse.sensors

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Process
import kotlin.concurrent.thread
import kotlin.math.max

/**
 * Captures 48 kHz mono PCM using UNPROCESSED source where supported (falling back
 * to VOICE_RECOGNITION -> MIC) to avoid Android voice AGC squashing motor harmonics.
 */
class AudioCaptureManager(private val context: Context) {

    companion object {
        const val SAMPLE_RATE = 48000
    }

    private val ringBuffer = FloatRingBuffer(capacity = SAMPLE_RATE * 3)
    private var audioRecord: AudioRecord? = null
    private var workerThread: Thread? = null

    @Volatile
    var isRecording: Boolean = false
        private set

    @Volatile
    var activeAudioSourceName: String = "UNPROCESSED"
        private set

    @SuppressLint("MissingPermission")
    fun start() {
        if (isRecording) return
        ringBuffer.clear()

        val sourceOrder = buildList {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val supportsUnprocessed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                am.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"
            } else false
            if (supportsUnprocessed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                add(MediaRecorder.AudioSource.UNPROCESSED to "UNPROCESSED")
            }
            add(MediaRecorder.AudioSource.VOICE_RECOGNITION to "VOICE_RECOGNITION")
            add(MediaRecorder.AudioSource.MIC to "MIC")
        }

        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufBytes = max(minBuf, 4096 * 2)

        var created: AudioRecord? = null
        for ((src, name) in sourceOrder) {
            val candidate = runCatching {
                AudioRecord(
                    src,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufBytes
                )
            }.getOrNull()
            if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                created = candidate
                activeAudioSourceName = name
                break
            } else {
                candidate?.release()
            }
        }

        val recorder = created ?: return
        audioRecord = recorder
        recorder.startRecording()
        isRecording = true

        workerThread = thread(name = "YantraAudioThread", start = true) {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val shortBuf = ShortArray(2048)
            val floatBuf = FloatArray(2048)
            while (isRecording) {
                val read = recorder.read(shortBuf, 0, shortBuf.size)
                if (read > 0) {
                    for (i in 0 until read) {
                        floatBuf[i] = shortBuf[i] / 32768f
                    }
                    ringBuffer.write(floatBuf, read)
                }
            }
        }
    }

    fun stop() {
        isRecording = false
        workerThread?.join(300)
        workerThread = null
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null
    }

    fun readLatest(count: Int, out: FloatArray): Int = ringBuffer.readLatest(count, out)
}
