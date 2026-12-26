package com.doomsday.launcher.ui

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val PARTICLES = 48

/** 0.01 rad/s in degrees: whole multiples stay seamless when the clock wraps. */
private const val DEG_STEP = 0.572958f

/** Radius, start angle, angular speed and size for each mote, allocated once. */
private fun particlePool(): FloatArray {
    val random = Random(2026)
    return FloatArray(PARTICLES * 4) { i ->
        when (i % 4) {
            0 -> 1.12f + random.nextFloat() * 0.75f
            1 -> random.nextFloat() * (2f * PI.toFloat())
            // Whole multiples of 0.01 rad/s stay continuous when the clock wraps.
            2 -> (random.nextInt(2, 9)) * 0.01f
            else -> 0.6f + random.nextFloat() * 1.4f
        }
    }
}

private fun DrawScope.eclipseCenter() = Offset(size.width / 2f, size.height * 0.43f)

@Composable
fun EclipseBackground(
    time: FloatState,
    tilt: Tilt,
    useShader: Boolean,
    modifier: Modifier = Modifier
) {
    val particles = remember { particlePool() }
    Box(modifier.fillMaxSize()) {
        // Rim light and halo.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = -tilt.x.floatValue * 10.dp.toPx()
                    translationY = tilt.y.floatValue * 10.dp.toPx()
                }
                .drawWithCache {
                    val center = Offset(size.width / 2f, size.height * 0.43f)
                    val radius = size.width * 0.33f
                    val area = Size(radius * 4.8f, radius * 4.8f)
                    val topLeft = Offset(center.x - area.width / 2f, center.y - area.height / 2f)
                    if (useShader && Build.VERSION.SDK_INT >= 33) {
                        val shader = RimShader().apply { setGeometry(center.x, center.y, radius) }
                        onDrawBehind {
                            shader.setTime(time.floatValue)
                            drawRect(shader.brush, topLeft, area)
                        }
                    } else {
                        val halo = Brush.radialGradient(
                            0.0f to Color.Transparent,
                            0.49f to Color.Transparent,
                            0.52f to Color(0x8000E676),
                            0.62f to Color(0x300A8F4D),
                            1.0f to Color.Transparent,
                            center = center,
                            radius = radius * 2f
                        )
                        onDrawBehind { drawCircle(halo, radius * 2f, center) }
                    }
                }
        )

        // The dark metal disc and its coronal ring: recorded once, then only transformed.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationX = tilt.y.floatValue * 7f
                    rotationY = tilt.x.floatValue * 7f
                    cameraDistance = 14f * density
                }
                .drawWithCache {
                    val center = Offset(size.width / 2f, size.height * 0.43f)
                    val radius = size.width * 0.33f
                    val disc = Brush.radialGradient(
                        listOf(Color(0xFF020303), Color(0xFF080B0A), Color(0xFF1B2320)),
                        center = center,
                        radius = radius
                    )
                    val sheen = Brush.linearGradient(
                        listOf(Color(0x70D0D7D4), Color.Transparent, Color.Transparent, Color(0x3000E676)),
                        start = Offset(center.x - radius, center.y - radius),
                        end = Offset(center.x + radius, center.y + radius)
                    )
                    val ring = Stroke(2.dp.toPx())
                    val rim = Stroke(5.dp.toPx())
                    onDrawBehind {
                        drawCircle(disc, radius, center)
                        drawCircle(Doom.Emerald, radius, center, alpha = 0.18f, style = rim)
                        drawCircle(Doom.Emerald, radius, center, alpha = 0.85f, style = ring)
                        drawCircle(sheen, radius - 6.dp.toPx(), center, style = ring)
                    }
                }
        )

        // Incursion arcs, each on its own layer so rotation never re-records them.
        ArcLayer(time, tilt, radiusScale = 1.17f, degreesPerSecond = 6 * DEG_STEP, sweep = 74f, color = Doom.Emerald)
        ArcLayer(time, tilt, radiusScale = 1.31f, degreesPerSecond = -3 * DEG_STEP, sweep = 128f, color = Doom.DeepEmerald)
        ArcLayer(time, tilt, radiusScale = 1.48f, degreesPerSecond = 3 * DEG_STEP, sweep = 42f, color = Doom.Titanium)

        Canvas(Modifier.fillMaxSize()) {
            val t = time.floatValue
            val center = eclipseCenter()
            val radius = size.width * 0.33f
            val dot = 1.dp.toPx()
            var i = 0
            while (i < particles.size) {
                val distance = radius * particles[i]
                val angle = particles[i + 1] + t * particles[i + 2]
                drawCircle(
                    color = Doom.Emerald,
                    radius = dot * particles[i + 3],
                    center = Offset(center.x + cos(angle) * distance, center.y + sin(angle) * distance),
                    alpha = 0.12f + 0.25f * (particles[i + 3] / 2f)
                )
                i += 4
            }
        }
    }
}

@Composable
private fun ArcLayer(
    time: FloatState,
    tilt: Tilt,
    radiusScale: Float,
    degreesPerSecond: Float,
    sweep: Float,
    color: Color
) {
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 0.43f)
                rotationZ = time.floatValue * degreesPerSecond
                translationX = tilt.x.floatValue * (radiusScale - 1f) * 30.dp.toPx()
                translationY = -tilt.y.floatValue * (radiusScale - 1f) * 30.dp.toPx()
            }
            .drawWithCache {
                val center = Offset(size.width / 2f, size.height * 0.43f)
                val radius = size.width * 0.33f * radiusScale
                val topLeft = Offset(center.x - radius, center.y - radius)
                val box = Size(radius * 2f, radius * 2f)
                val thin = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round)
                val soft = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
                onDrawBehind {
                    repeat(2) { half ->
                        val start = half * 180f + radiusScale * 90f
                        drawArc(color, start, sweep, false, topLeft, box, alpha = 0.10f, style = soft)
                        drawArc(color, start, sweep, false, topLeft, box, alpha = 0.55f, style = thin)
                    }
                }
            }
    )
}
