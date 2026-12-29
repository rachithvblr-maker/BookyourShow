package com.doomsday.launcher.ui

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.PI
import kotlin.math.sin

/** The Khonshu orrery the apps circle around. It leans with the phone and flares on launch. */
@Composable
fun MoonOrrery(time: FloatState, stage: Stage) {
    Box(
        Modifier
            .graphicsLayer {
                val breach = stage.pulse.value
                val flare = if (breach > 0f && breach < 1f) 0.16f * sin(breach * PI.toFloat()) else 0f
                scaleX = 1f + flare
                scaleY = 1f + flare
                rotationX = -stage.tilt.y.floatValue * 14f
                rotationY = stage.tilt.x.floatValue * 14f
                cameraDistance = 14f * density
            }
            .drawWithCache {
                val art = MoonArt()
                val temple = TempleArt()
                val unit = 1.dp.toPx()
                val radius = size.minDimension / 2f * 0.9f
                onDrawBehind {
                    val t = time.floatValue
                    val x = center.x
                    val y = center.y
                    drawIntoCanvas {
                        val canvas = it.nativeCanvas
                        art.disk(canvas, x, y, radius, t)
                        temple.lotusRing(canvas, x, y, radius * 1.02f, 36, unit)
                        // The eye watches from behind the moon; the scarab marks the top.
                        temple.glyph(canvas, Egypt.WEDJAT, x, y + radius * 0.02f, radius * 0.9f, Egypt.ELECTRUM, 0.2f)
                        art.crescent(canvas, x, y, radius * 0.34f, sin(t * 0.4f) * 9f - 12f)
                        art.embers(canvas, x, y, radius, t)
                        temple.glyph(canvas, Egypt.SCARAB, x, y - radius * 1.02f, radius * 0.24f, Egypt.FAIENCE)
                    }
                }
            }
    )
}
