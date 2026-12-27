package com.doomsday.launcher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Layer 0: nebula clouds and light rays. Painted once into an offscreen buffer, so a
 * frame only has to move that one texture.
 */
@Composable
fun DeepVoid(tilt: Tilt) {
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = 1.12f
                scaleY = 1.12f
                translationX = -tilt.x.floatValue * 22.dp.toPx()
                translationY = tilt.y.floatValue * 22.dp.toPx()
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithCache {
                val clouds = listOf(0.2f to 0.22f, 0.85f to 0.6f, 0.3f to 0.85f).map { (fx, fy) ->
                    val center = Offset(size.width * fx, size.height * fy)
                    center to Brush.radialGradient(
                        listOf(Color(0x3800A862), Color.Transparent),
                        center = center,
                        radius = size.width * 0.75f
                    )
                }
                val center = Offset(size.width / 2f, size.height * CORE_HEIGHT)
                val reach = size.height * 0.75f
                val rays = Path()
                for (i in 0 until 9) {
                    val a = i * 0.698f + 0.2f
                    val half = if (i % 3 == 0) 0.05f else 0.022f
                    rays.moveTo(center.x, center.y)
                    rays.lineTo(center.x + cos(a - half) * reach, center.y + sin(a - half) * reach)
                    rays.lineTo(center.x + cos(a + half) * reach, center.y + sin(a + half) * reach)
                    rays.close()
                }
                val light = Brush.radialGradient(
                    0.1f to Color(0x3000E676),
                    1f to Color.Transparent,
                    center = center,
                    radius = reach
                )
                onDrawBehind {
                    clouds.forEach { (at, brush) -> drawCircle(brush, size.width * 0.75f, at) }
                    drawPath(rays, light)
                }
            }
    )
}
