package com.doomsday.launcher.core.gestures

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.atan2

enum class GestureAction(val label: String) {
    NONE("Nothing"),
    DRAWER("App drawer"),
    SEARCH("Spotlight search"),
    NOTIFICATIONS("Notification peek"),
    QUICK_APP("Quick app"),
    CODEX("Codex panel"),
    NOTES("Notes and rituals"),
    FLASHLIGHT("Flashlight"),
    SWITCH_REALM("Switch realm"),
    SETTINGS("Settings");

    companion object {
        fun of(name: String) = entries.firstOrNull { it.name == name } ?: NONE
    }
}

/** Watches for two fingers pinching or turning, and keeps those touches from anything below. */
fun Modifier.twoFingerGestures(onPinch: () -> Unit, onRotate: () -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var startSpan = 0f
        var startAngle = 0f
        var done = false
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val pressed = event.changes.filter { it.pressed }
            if (pressed.size >= 2) {
                val line = pressed[1].position - pressed[0].position
                val span = line.getDistance()
                val angle = Math.toDegrees(atan2(line.y, line.x).toDouble()).toFloat()
                if (startSpan == 0f) {
                    startSpan = span
                    startAngle = angle
                }
                if (!done) {
                    val turn = (angle - startAngle + 540f) % 360f - 180f
                    if (abs(turn) > 35f) {
                        done = true
                        onRotate()
                    } else if (abs(span - startSpan) > 90.dp.toPx()) {
                        done = true
                        onPinch()
                    }
                }
                event.changes.forEach { it.consume() }
            }
        } while (event.changes.any { it.pressed })
    }
}
