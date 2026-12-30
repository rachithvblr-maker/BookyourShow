package com.doomsday.launcher.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import com.doomsday.launcher.core.Extras
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.abs

/** A little under 1/60 s, so vsync jitter does not halve the rate again. */
private const val AMBIENT_FRAME_NANOS = 15_500_000L

/**
 * Seconds of ambient animation. Read it only inside draw or graphicsLayer lambdas,
 * so a new frame redraws or re-transforms without recomposing.
 */
@Composable
fun rememberAmbientClock(running: Boolean, onFrame: (Float) -> Unit = {}): FloatState {
    val step by rememberUpdatedState(onFrame)
    val time = remember { mutableFloatStateOf(0f) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(running, owner) {
        if (!running) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = 0L
            while (true) {
                withFrameNanos { now ->
                    if (last == 0L) {
                        last = now
                    } else if (now - last >= AMBIENT_FRAME_NANOS) {
                        val elapsed = (now - last) / 1_000_000_000f
                        step(elapsed.coerceAtMost(0.033f))
                        // Wraps after 200π seconds, where every sine term lines up again.
                        time.floatValue = (time.floatValue + elapsed * Extras.ringSpeed) % 628.3185f
                        last = now
                    }
                }
            }
        }
    }
    return time
}

@Stable
class Tilt {
    val x = mutableFloatStateOf(0f)
    val y = mutableFloatStateOf(0f)
}

/** Low-pass filtered gravity, normalised to -1..1. Unregistered while paused. */
@Composable
fun rememberTilt(enabled: Boolean): Tilt {
    val tilt = remember { Tilt() }
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    DisposableEffect(enabled, owner) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = manager.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val targetX = (event.values[0] / 9.81f).coerceIn(-1f, 1f)
                // Phones are normally held tilted back, so centre the vertical axis there.
                val targetY = (event.values[1] / 9.81f - 0.6f).coerceIn(-1f, 1f)
                val moveX = (targetX * Extras.parallax - tilt.x.floatValue) * 0.08f
                val moveY = (targetY * Extras.parallax - tilt.y.floatValue) * 0.08f
                // Ignore sensor noise so a still phone does not keep redrawing.
                if (abs(moveX) > 0.0015f) tilt.x.floatValue += moveX
                if (abs(moveY) > 0.0015f) tilt.y.floatValue += moveY
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        fun register() {
            if (enabled && sensor != null) {
                manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) register()
            if (event == Lifecycle.Event.ON_PAUSE) manager.unregisterListener(listener)
        }
        owner.lifecycle.addObserver(observer)
        if (!enabled) {
            tilt.x.floatValue = 0f
            tilt.y.floatValue = 0f
        }
        onDispose {
            owner.lifecycle.removeObserver(observer)
            manager.unregisterListener(listener)
        }
    }
    return tilt
}
