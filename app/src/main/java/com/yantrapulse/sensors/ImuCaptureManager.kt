package com.yantrapulse.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import com.yantrapulse.dsp.ImuSample
import kotlin.math.sqrt

/**
 * Captures high-rate IMU telemetry (Accelerometer + Gyroscope) on a dedicated HandlerThread
 * using SENSOR_DELAY_FASTEST (with HIGH_SAMPLING_RATE_SENSORS permission on Android 12+).
 */
class ImuCaptureManager(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyroSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private var handlerThread: HandlerThread? = null
    private val ringBuffer = ImuRingBuffer(capacity = 2400)

    @Volatile
    private var lastGx = 0f
    @Volatile
    private var lastGy = 0f
    @Volatile
    private var lastGz = 0f

    @Volatile
    var isSampling: Boolean = false
        private set

    fun hasAccelerometer(): Boolean = accelSensor != null

    fun start() {
        if (isSampling) return
        ringBuffer.clear()
        val thread = HandlerThread("YantraImuThread").apply { start() }
        handlerThread = thread
        val handler = Handler(thread.looper)

        accelSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_FASTEST, handler)
        }
        gyroSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_FASTEST, handler)
        }
        isSampling = true
    }

    fun stop() {
        if (!isSampling) return
        sensorManager.unregisterListener(this)
        handlerThread?.quitSafely()
        handlerThread = null
        isSampling = false
    }

    fun snapshotLatest(maxCount: Int = 1400): List<ImuSample> = ringBuffer.snapshotLatest(maxCount)

    fun clear() {
        ringBuffer.clear()
        lastGx = 0f
        lastGy = 0f
        lastGz = 0f
    }

    fun estimateLiveRmsQuick(): Float {
        val recent = ringBuffer.snapshotLatest(120)
        if (recent.size < 10) return 0f
        var mx = 0f; var my = 0f; var mz = 0f
        for (s in recent) { mx += s.ax; my += s.ay; mz += s.az }
        mx /= recent.size; my /= recent.size; mz /= recent.size
        var sumSq = 0f
        for (s in recent) {
            val dx = s.ax - mx; val dy = s.ay - my; val dz = s.az - mz
            sumSq += dx * dx + dy * dy + dz * dz
        }
        return sqrt(sumSq / recent.size)
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                lastGx = event.values[0]
                lastGy = event.values[1]
                lastGz = event.values[2]
            }
            Sensor.TYPE_ACCELEROMETER -> {
                ringBuffer.add(
                    ImuSample(
                        timestampNs = event.timestamp,
                        ax = event.values[0],
                        ay = event.values[1],
                        az = event.values[2],
                        gx = lastGx,
                        gy = lastGy,
                        gz = lastGz
                    )
                )
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
