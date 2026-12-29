package com.doomsday.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp

/** Still temple architecture behind the home screen: stone, side columns and the solar barque. */
@Composable
fun MoonTemple() {
    val art = remember { TempleArt() }
    Canvas(Modifier.fillMaxSize()) {
        val unit = 1.dp.toPx()
        drawIntoCanvas {
            val canvas = it.nativeCanvas
            art.stone(canvas, size.width, size.height)
            art.columns(canvas, size.width, size.height * 0.27f, size.height * 0.83f, unit)
            // Cradles the ring of apps, below the front pod.
            art.barque(canvas, size.width / 2f, size.height * 0.665f, size.width * 0.42f, unit, 0.85f)
        }
    }
}
