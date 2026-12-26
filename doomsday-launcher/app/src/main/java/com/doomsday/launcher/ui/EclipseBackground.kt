package com.doomsday.launcher.ui

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/** 0.01 rad/s in degrees: whole multiples stay seamless when the clock wraps. */
private const val DEG_STEP = 0.572958f

/** The three-layer stage behind the glass: void, core, and the live swarm. */
@Composable
fun EclipseBackground(
    time: FloatState,
    stage: Stage,
    swarm: Swarm,
    ripples: RippleField,
    useShader: Boolean,
    modifier: Modifier = Modifier
) {
    val tilt = stage.tilt
    Box(modifier.fillMaxSize()) {
        DeepVoid(time, tilt, useShader)

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = -tilt.x.floatValue * 12.dp.toPx()
                    translationY = tilt.y.floatValue * 12.dp.toPx()
                }
                .drawWithCache {
                    val center = Offset(size.width / 2f, size.height * 0.43f)
                    val radius = size.width * 0.33f
                    val area = Size(radius * 4.8f, radius * 4.8f)
                    val topLeft = Offset(center.x - area.width / 2f, center.y - area.height / 2f)
                    if (useShader && Build.VERSION.SDK_INT >= 33) {
                        val shader = RimShader().apply { setGeometry(center.x, center.y, radius) }
                        onDrawBehind {
                            shader.setFrame(time.floatValue, ripples.latestX, ripples.latestY, ripples.latestAge())
                            drawRect(shader.brush, topLeft, area)
                        }
                    } else {
                        val halo = Brush.radialGradient(
                            0.0f to Color.Transparent,
                            0.49f to Color.Transparent,
                            0.52f to Color(0xC000E676),
                            0.64f to Color(0x400A8F4D),
                            1.0f to Color.Transparent,
                            center = center,
                            radius = radius * 2f
                        )
                        onDrawBehind { drawCircle(halo, radius * 2f, center) }
                    }
                }
        )

        // Dark metal disc with a machined tick ring.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationX = tilt.y.floatValue * 11f
                    rotationY = tilt.x.floatValue * 11f
                    cameraDistance = 12f * density
                }
                .drawWithCache {
                    val center = Offset(size.width / 2f, size.height * 0.43f)
                    val radius = size.width * 0.33f
                    val disc = Brush.radialGradient(
                        listOf(Color(0xFF010202), Color(0xFF07100C), Color(0xFF1D2A25)),
                        center = center,
                        radius = radius
                    )
                    val sheen = Brush.linearGradient(
                        listOf(Color(0xA0D0D7D4), Color.Transparent, Color.Transparent, Color(0x6000E676)),
                        start = Offset(center.x - radius, center.y - radius),
                        end = Offset(center.x + radius, center.y + radius)
                    )
                    val ticks = Path()
                    for (i in 0 until 90) {
                        val a = i * 0.0698132f
                        val inner = radius * (if (i % 15 == 0) 0.80f else 0.88f)
                        ticks.moveTo(center.x + cos(a) * inner, center.y + sin(a) * inner)
                        ticks.lineTo(center.x + cos(a) * radius * 0.92f, center.y + sin(a) * radius * 0.92f)
                    }
                    val ring = Stroke(2.dp.toPx())
                    val hair = Stroke(1.dp.toPx())
                    onDrawBehind {
                        drawCircle(disc, radius, center)
                        drawPath(ticks, Doom.Titanium, alpha = 0.22f, style = hair)
                        drawCircle(Doom.Emerald, radius, center, alpha = 0.95f, style = ring)
                        drawCircle(sheen, radius - 5.dp.toPx(), center, style = ring)
                        drawCircle(sheen, radius * 0.72f, center, alpha = 0.5f, style = hair)
                    }
                }
        )

        ArcLayer(time, tilt, 1.15f, 14 * DEG_STEP, 74f, Doom.Emerald, 2.2f, 1.1f)
        ArcLayer(time, tilt, 1.27f, -8 * DEG_STEP, 128f, Doom.DeepEmerald, 3.4f, 0.7f)
        ArcLayer(time, tilt, 1.38f, 22 * DEG_STEP, 18f, Doom.Titanium, 1.6f, 1.9f)
        ArcLayer(time, tilt, 1.52f, -4 * DEG_STEP, 46f, Doom.Emerald, 1f, 0.5f)

        // Ignition: the outer ring sweeps a full circle.
        Canvas(Modifier.fillMaxSize()) {
            val p = stage.ignition.value
            if (p < 1f) {
                val radius = size.width * 0.33f * 1.2f
                val topLeft = Offset(size.width / 2f - radius, size.height * 0.43f - radius)
                val box = Size(radius * 2f, radius * 2f)
                val fade = 1f - p * p * p * p
                drawArc(Doom.Emerald, -90f, 360f * p, false, topLeft, box, alpha = 0.3f * fade, style = Stroke(16.dp.toPx(), cap = StrokeCap.Round))
                drawArc(Doom.Titanium, -90f, 360f * p, false, topLeft, box, alpha = fade, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            }
        }

        Canvas(Modifier.fillMaxSize()) {
            swarm.resize(size.width, size.height)
            time.floatValue // Redraw on every animation frame.
            drawIntoCanvas {
                // Every seventh mote is silver, the rest emerald.
                val native = it.nativeCanvas
                val silver = swarm.size / 7 / 4 * 4
                native.drawLines(swarm.lines, 0, silver, swarm.dim)
                native.drawLines(swarm.lines, silver, swarm.size - silver, swarm.bright)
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
    color: Color,
    width: Float,
    flareRate: Float
) {
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 0.43f)
                rotationZ = time.floatValue * degreesPerSecond
                alpha = 0.7f + 0.3f * sin(time.floatValue * flareRate)
                translationX = tilt.x.floatValue * (radiusScale - 1f) * 40.dp.toPx()
                translationY = -tilt.y.floatValue * (radiusScale - 1f) * 40.dp.toPx()
            }
            .drawWithCache {
                val center = Offset(size.width / 2f, size.height * 0.43f)
                val radius = size.width * 0.33f * radiusScale
                val topLeft = Offset(center.x - radius, center.y - radius)
                val box = Size(radius * 2f, radius * 2f)
                val thin = Stroke(width.dp.toPx(), cap = StrokeCap.Round)
                val soft = Stroke(width.dp.toPx() * 4f, cap = StrokeCap.Round)
                onDrawBehind {
                    repeat(2) { half ->
                        val start = half * 180f + radiusScale * 90f
                        drawArc(color, start, sweep, false, topLeft, box, alpha = 0.14f, style = soft)
                        drawArc(color, start, sweep, false, topLeft, box, alpha = 0.85f, style = thin)
                        val head = Math.toRadians((start + sweep).toDouble())
                        drawCircle(
                            color,
                            width.dp.toPx() * 1.8f,
                            Offset(center.x + (cos(head) * radius).toFloat(), center.y + (sin(head) * radius).toFloat())
                        )
                    }
                }
            }
    )
}
