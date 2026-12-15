package com.yantrapulse.sensors

import com.yantrapulse.dsp.ImuSample
import kotlin.math.min

/**
 * Fixed-capacity pre-allocated ring buffer for real-time 48kHz PCM samples.
 * Avoids GC allocations inside AudioRecord read loop.
 */
class FloatRingBuffer(val capacity: Int) {
    private val data = FloatArray(capacity)
    private var writePos = 0
    private var totalWritten = 0L
    private val lock = Any()

    fun write(src: FloatArray, count: Int) {
        synchronized(lock) {
            for (i in 0 until count) {
                data[writePos] = src[i]
                writePos = (writePos + 1) % capacity
            }
            totalWritten += count
        }
    }

    fun readLatest(count: Int, out: FloatArray): Int {
        synchronized(lock) {
            val avail = min(count.toLong(), min(capacity.toLong(), totalWritten)).toInt()
            if (avail <= 0) return 0
            var idx = (writePos - avail + capacity) % capacity
            for (i in 0 until avail) {
                out[i] = data[idx]
                idx = (idx + 1) % capacity
            }
            return avail
        }
    }

    fun clear() {
        synchronized(lock) {
            data.fill(0f)
            writePos = 0
            totalWritten = 0L
        }
    }
}

/**
 * Fixed-capacity ring buffer for irregular timestamped IMU samples.
 */
class ImuRingBuffer(private val capacity: Int = 2048) {
    private val buffer = ArrayList<ImuSample>(capacity)
    private val lock = Any()

    fun add(sample: ImuSample) {
        synchronized(lock) {
            if (buffer.size >= capacity) {
                buffer.removeAt(0)
            }
            buffer.add(sample)
        }
    }

    fun snapshotLatest(maxCount: Int = 1400): List<ImuSample> {
        synchronized(lock) {
            if (buffer.isEmpty()) return emptyList()
            val start = (buffer.size - maxCount).coerceAtLeast(0)
            return ArrayList(buffer.subList(start, buffer.size))
        }
    }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
        }
    }
}
