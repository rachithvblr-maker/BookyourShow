package com.doomsday.launcher.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.sqrt

/** Calls [onShake] after two hard jolts close together. Listens only while on screen. */
@Composable
fun ShakeToShuffle(enabled: Boolean, onShake: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val shaken by rememberUpdatedState(onShake)
    DisposableEffect(enabled, owner) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            private var first = 0L
            private var quiet = 0L

            override fun onSensorChanged(event: SensorEvent) {
                val (x, y, z) = event.values
                if (sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH < 2.3f) return
                val now = SystemClock.uptimeMillis()
                if (now < quiet) return
                if (now - first > 600) first = now
                else if (now - first > 90) {
                    quiet = now + 1_500
                    first = 0L
                    shaken()
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && enabled && sensor != null) {
                manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            }
            if (event == Lifecycle.Event.ON_PAUSE) manager.unregisterListener(listener)
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            manager.unregisterListener(listener)
        }
    }
}
