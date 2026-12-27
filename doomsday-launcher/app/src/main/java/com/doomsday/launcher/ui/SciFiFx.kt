package com.doomsday.launcher.ui

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

private const val STARS = 96
private const val ROWS = 9
private const val COLUMNS = 13
private const val TWO_PI = (2.0 * PI).toFloat()

/** One whole cycle per wrap of the ambient clock, so nothing jumps when it restarts. */
private const val CYCLE = 1f / 628.3185f

private fun fraction(value: Float): Float = value - floor(value)

private fun noise(seed: Int): Float = fraction(sin(seed * 12.9898f) * 43758.547f)

/**
 * Warp streaks, a perspective floor, the hologram beam, a scan sweep and lightning.
 * Streaks stretch while the ring spins and during arrival.
 */
@Composable
fun SciFiFx(time: FloatState, stage: Stage, orbit: OrbitState) {
    Box(
        Modifier
            .fillMaxSize()
            .drawWithCache {
                val width = size.width
                val height = size.height
                val cx = width / 2f
                val cy = height * CORE_HEIGHT
                val core = width * CORE
                val dp = density
                val floorTop = height * 0.70f
                val beamTop = cy + core * 0.85f
                val beamBottom = height * 0.86f

                val random = Random(27)
                val angle = FloatArray(STARS) { random.nextFloat() * TWO_PI }
                val phase = FloatArray(STARS) { random.nextFloat() }
                val rate = FloatArray(STARS) { (40 + random.nextInt(90)) * CYCLE }
                val cosine = FloatArray(STARS) { cos(angle[it]) }
                val sine = FloatArray(STARS) { sin(angle[it]) }
                val near = FloatArray(STARS / 2 * 4)
                val far = FloatArray(STARS / 2 * 4)

                val columns = FloatArray(COLUMNS * 4)
                for (i in 0 until COLUMNS) {
                    val spread = (i - COLUMNS / 2) / (COLUMNS / 2f)
                    columns[i * 4] = cx + spread * width * 0.18f
                    columns[i * 4 + 1] = floorTop
                    columns[i * 4 + 2] = cx + spread * width * 1.3f
                    columns[i * 4 + 3] = height
                }

                fun line(argb: Int, stroke: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = argb
                    strokeWidth = stroke
                    strokeCap = Paint.Cap.ROUND
                }
                val farStar = line(0x8000E5FF.toInt(), 1.1f * dp)
                val nearStar = line(0xD0D0FFF0.toInt(), 1.7f * dp)
                val floorPaint = line(0, 1f * dp).apply {
                    shader = LinearGradient(0f, floorTop, 0f, height, 0, 0x8000E5FF.toInt(), Shader.TileMode.CLAMP)
                }
                val rowPaint = line(0xFF00E676.toInt(), 1f * dp)
                val boltGlow = line(0x6000E676, 6f * dp)
                val boltCore = line(0xFFEFFFF8.toInt(), 1.3f * dp)

                val beam = Path().apply {
                    moveTo(cx - core * 0.45f, beamTop)
                    lineTo(cx + core * 0.45f, beamTop)
                    lineTo(cx + width * 0.40f, beamBottom)
                    lineTo(cx - width * 0.40f, beamBottom)
                    close()
                }
                val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(0f, beamTop, 0f, beamBottom, 0x5000E676, 0, Shader.TileMode.CLAMP)
                }
                val beamLine = line(0xFF00E676.toInt(), 1f * dp)

                val band = 70f * dp
                val scan = Paint().apply {
                    shader = LinearGradient(0f, 0f, 0f, band, 0, 0x2600E5FF, Shader.TileMode.CLAMP)
                }
                val bolt = Path()

                onDrawBehind {
                    val t = time.floatValue
                    val boost = 1f + (1f - stage.ignition.value) * 9f +
                        abs(orbit.position.velocity).coerceAtMost(12f) * 0.55f +
                        (if (stage.pulse.value in 0.01f..0.99f) 6f else 0f)

                    // Warp streaks fly outwards from behind the core.
                    for (i in 0 until STARS) {
                        val p = fraction(phase[i] + t * rate[i])
                        val head = core * 1.05f + p * p * height * 0.62f
                        val tail = head - (2f * dp + p * p * 16f * dp) * boost
                        val target = if (i % 2 == 0) near else far
                        val at = (i / 2) * 4
                        target[at] = cx + cosine[i] * head
                        target[at + 1] = cy + sine[i] * head
                        target[at + 2] = cx + cosine[i] * tail.coerceAtLeast(core)
                        target[at + 3] = cy + sine[i] * tail.coerceAtLeast(core)
                    }

                    drawIntoCanvas { composeCanvas ->
                        val canvas = composeCanvas.nativeCanvas
                        canvas.drawLines(far, farStar)
                        canvas.drawLines(near, nearStar)

                        // Floor grid sliding towards the viewer.
                        canvas.drawLines(columns, floorPaint)
                        val drift = fraction(t * 220f * CYCLE)
                        for (i in 0 until ROWS) {
                            val depth = (i + drift) / ROWS
                            val y = floorTop + (height - floorTop) * depth * depth
                            rowPaint.alpha = (depth * 110f).toInt()
                            canvas.drawLine(0f, y, width, y, rowPaint)
                        }

                        // Hologram beam with lines climbing towards the core.
                        beamPaint.alpha = (200 + 55 * sin(t * 7f) * sin(t * 2.3f)).toInt()
                        canvas.drawPath(beam, beamPaint)
                        for (i in 0 until 7) {
                            val rise = fraction(t * 150f * CYCLE + i / 7f)
                            val y = beamBottom + (beamTop - beamBottom) * rise
                            val half = width * 0.40f + (core * 0.45f - width * 0.40f) * rise
                            beamLine.alpha = ((1f - rise) * 100f).toInt()
                            canvas.drawLine(cx - half, y, cx + half, y, beamLine)
                        }

                        // Slow scan sweep.
                        val sweep = fraction(t * 126f * CYCLE)
                        canvas.save()
                        canvas.translate(0f, -band + (height + band) * sweep)
                        canvas.drawRect(0f, 0f, width, band, scan)
                        canvas.restore()

                        // Lightning leaps off the core, and in a burst when an app opens.
                        val breach = stage.pulse.value
                        val bursting = breach > 0.01f && breach < 0.8f
                        if (bursting || t % 1.9f < 0.2f) {
                            val seed = if (bursting) (breach * 14f).toInt() + 500 else (t / 1.9f).toInt()
                            val bolts = if (bursting) 7 else 2
                            for (b in 0 until bolts) {
                                val direction = noise(seed * 7 + b * 31) * TWO_PI
                                bolt.reset()
                                bolt.moveTo(cx + cos(direction) * core, cy + sin(direction) * core)
                                for (step in 1..6) {
                                    val jitter = (noise(seed * 13 + b * 5 + step * 3 + (t * 30f).toInt()) - 0.5f) * 0.36f
                                    val radius = core * (1f + step * 0.17f)
                                    bolt.lineTo(cx + cos(direction + jitter) * radius, cy + sin(direction + jitter) * radius)
                                }
                                canvas.drawPath(bolt, boltGlow)
                                canvas.drawPath(bolt, boltCore)
                            }
                        }
                    }
                }
            }
    )
}
