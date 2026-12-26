package com.doomsday.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest

private const val SLOTS = 16
private const val LIFE_NANOS = 900_000_000L

/** Fixed-size ripple pool: spawning overwrites the oldest slot. */
@Stable
class RippleField {
    private val xs = FloatArray(SLOTS)
    private val ys = FloatArray(SLOTS)
    private val born = LongArray(SLOTS)
    private var next = 0
    private var generation by mutableIntStateOf(0)
    private var now by mutableLongStateOf(0L)

    fun spawn(x: Float, y: Float) {
        xs[next] = x
        ys[next] = y
        born[next] = System.nanoTime()
        next = (next + 1) % SLOTS
        generation++
    }

    suspend fun run() {
        snapshotFlow { generation }.collectLatest {
            val newest = born[(next + SLOTS - 1) % SLOTS]
            while (newest != 0L && System.nanoTime() - newest < LIFE_NANOS) {
                withFrameNanos { now = System.nanoTime() }
            }
            now = System.nanoTime()
        }
    }

    fun forEachAlive(block: (x: Float, y: Float, progress: Float) -> Unit) {
        val current = now
        for (i in 0 until SLOTS) {
            if (born[i] == 0L) continue
            val age = current - born[i]
            if (age in 0 until LIFE_NANOS) block(xs[i], ys[i], age.toFloat() / LIFE_NANOS)
        }
    }
}

@Composable
fun rememberRippleField(): RippleField {
    val field = remember { RippleField() }
    LaunchedEffect(field) { field.run() }
    return field
}

/** Watches touches on empty space without consuming them. */
fun Modifier.rippleTouches(field: RippleField): Modifier = pointerInput(field) {
    val spacing = 44.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = true)
        field.spawn(down.position.x, down.position.y)
        var last = down.position
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            if ((change.position - last).getDistance() > spacing) {
                last = change.position
                field.spawn(last.x, last.y)
            }
        }
    }
}

@Composable
fun RippleCanvas(field: RippleField) {
    Canvas(Modifier.fillMaxSize()) {
        val reach = 90.dp.toPx()
        field.forEachAlive { x, y, p ->
            val eased = 1f - (1f - p) * (1f - p)
            val fade = (1f - p) * (1f - p)
            val center = Offset(x, y)
            drawCircle(Doom.Emerald, 8.dp.toPx() + reach * eased, center, alpha = 0.55f * fade, style = Stroke(1.5.dp.toPx()))
            drawCircle(Doom.DeepEmerald, 4.dp.toPx() + reach * eased * 0.65f, center, alpha = 0.18f * fade)
        }
    }
}
