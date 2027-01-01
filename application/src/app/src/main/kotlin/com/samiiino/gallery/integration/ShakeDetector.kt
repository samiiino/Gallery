package com.samiiino.gallery.integration

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock

/** Calls [onShake] after two hard jolts close together, so a single bump does nothing. */
internal class ShakeDetector(context: Context, private val onShake: () -> Unit) : SensorEventListener {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private var last = 0L
    private var listening = false

    fun start() {
        val accelerometer = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        if (!listening) listening = sensors?.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI) == true
    }

    fun stop() {
        if (listening) sensors?.unregisterListener(this)
        listening = false
        last = 0
    }

    override fun onSensorChanged(event: SensorEvent) {
        val (x, y, z) = event.values
        val force = (x * x + y * y + z * z) / (SensorManager.GRAVITY_EARTH * SensorManager.GRAVITY_EARTH)
        if (force < THRESHOLD) return
        val now = SystemClock.elapsedRealtime()
        val since = now - last
        if (since < 120) return
        if (since < 700) {
            stop()
            onShake()
        } else last = now
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private companion object {
        /** About 2.5 times gravity, squared. */
        const val THRESHOLD = 6.25f
    }
}
