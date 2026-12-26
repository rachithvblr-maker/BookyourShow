package com.doomsday.launcher.wallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private const val VOID = 0xFF010202.toInt()
private const val EMERALD = 0xFF00FF88.toInt()
private const val CYAN = 0xFF00E5FF.toInt()
private const val TITANIUM = 0xFF4A5E58.toInt()
private const val SILVER = 0xFFD0D7D4.toInt()

private const val NODES = 54
private const val PER_GROUP = NODES / 3
private const val TICKS = 72
private const val GRID_ROWS = 9
private const val GRID_COLUMNS = 13
private const val PULSE_PERIOD = 3.5f
private const val PULSE_LIFE = 1.6f
private const val SCAN_PERIOD = 5f
private const val TWO_PI = (2.0 * PI).toFloat()

private const val CRIMSON = 0xFFFF2D55.toInt()

/** Draws the containment core. Shared by the live wallpaper and the lock screen image. */
class CoreRenderer {
    // Node pool. Every value is chosen once.
    private val random = Random(1226)
    private val nodeOrbit = FloatArray(NODES) { 1.25f + random.nextFloat() * 2.1f }
    private val nodeAngle = FloatArray(NODES) { random.nextFloat() * TWO_PI }
    private val nodeSpeed = FloatArray(NODES) {
        (0.04f + random.nextFloat() * 0.16f) * (if (it % 5 == 0) -1f else 1f)
    }
    private val nodeSquash = FloatArray(NODES) { 0.55f + random.nextFloat() * 0.45f }
    private val emeraldPoints = FloatArray(PER_GROUP * 2)
    private val cyanPoints = FloatArray(PER_GROUP * 2)
    private val silverPoints = FloatArray(PER_GROUP * 2)

    private val tickLines = FloatArray(TICKS * 4)
    private val gridLines = FloatArray(GRID_COLUMNS * 4)

    private val hexPath = Path()
    private val coreBox = RectF()
    private val midBox = RectF()
    private val filamentBox = RectF()

    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val horizon = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val dashed = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = TITANIUM
    }
    private val corona = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = EMERALD }
    private val scanPaint = Paint()
    private val emeraldDot = dot(EMERALD, 215)
    private val cyanDot = dot(CYAN, 200).apply { strokeCap = Paint.Cap.SQUARE }
    private val silverDot = dot(SILVER, 150)

    private var width = 0f
    private var height = 0f
    private var centerX = 0f
    private var centerY = 0f
    private var core = 0f
    private var gridTop = 0f
    private var scanBand = 0f
    private var density = 1f

    private val rays = Path()
    private val shard = Path()
    private val bolt = Path()
    private val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun dot(tint: Int, opacity: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = tint
        alpha = opacity
        strokeCap = Paint.Cap.ROUND
    }

    private val batteryBox = RectF()

    /** Geometry and shaders depend only on the surface size, so they are built here. */
    fun build(newWidth: Float, newHeight: Float, screenDensity: Float) {
        width = newWidth
        height = newHeight
        density = screenDensity
        centerX = width / 2f
        // Below the middle, leaving the lock screen clock clear.
        centerY = height * 0.60f
        core = min(width * 0.13f, height * 0.065f)
        gridTop = height * 0.75f
        scanBand = 56f * density

        coreBox.set(centerX - core, centerY - core, centerX + core, centerY + core)
        val mid = core * 1.85f
        midBox.set(centerX - mid, centerY - mid, centerX + mid, centerY + mid)
        filamentBox.set(
            centerX - core * 2.15f, centerY - core * 0.62f,
            centerX + core * 2.15f, centerY + core * 0.62f
        )

        horizon.shader = SweepGradient(
            centerX, centerY,
            intArrayOf(EMERALD, CYAN, EMERALD, CYAN, EMERALD),
            null
        )
        corona.shader = RadialGradient(
            centerX, centerY, core * 1.7f,
            intArrayOf(Color.TRANSPARENT, Color.argb(120, 0, 255, 136), Color.argb(30, 0, 229, 255), Color.TRANSPARENT),
            floatArrayOf(0.56f, 0.6f, 0.74f, 1f),
            Shader.TileMode.CLAMP
        )
        gridPaint.shader = LinearGradient(
            0f, gridTop, 0f, height,
            Color.TRANSPARENT, Color.argb(95, 0, 229, 255),
            Shader.TileMode.CLAMP
        )
        gridPaint.strokeWidth = density * 0.8f
        rowPaint.strokeWidth = density * 0.8f
        scanPaint.shader = LinearGradient(
            0f, 0f, 0f, scanBand,
            intArrayOf(Color.TRANSPARENT, Color.argb(20, 0, 229, 255), Color.argb(55, 0, 255, 136), Color.TRANSPARENT),
            floatArrayOf(0f, 0.7f, 0.94f, 1f),
            Shader.TileMode.CLAMP
        )

        dashed.strokeWidth = 7f * density
        val dash = core * 2.35f * TWO_PI / 48f
        dashed.pathEffect = DashPathEffect(floatArrayOf(dash * 0.68f, dash * 0.32f), 0f)

        emeraldDot.strokeWidth = 2.6f * density
        cyanDot.strokeWidth = 2.2f * density
        silverDot.strokeWidth = 1.8f * density

        for (i in 0 until TICKS) {
            val angle = i * TWO_PI / TICKS
            val inner = core * 2.47f
            val outer = core * (if (i % 6 == 0) 2.66f else 2.55f)
            tickLines[i * 4] = centerX + cos(angle) * inner
            tickLines[i * 4 + 1] = centerY + sin(angle) * inner
            tickLines[i * 4 + 2] = centerX + cos(angle) * outer
            tickLines[i * 4 + 3] = centerY + sin(angle) * outer
        }

        for (i in 0 until GRID_COLUMNS) {
            val spread = (i - GRID_COLUMNS / 2) / (GRID_COLUMNS / 2f)
            gridLines[i * 4] = centerX + spread * width * 0.16f
            gridLines[i * 4 + 1] = gridTop
            gridLines[i * 4 + 2] = centerX + spread * width * 1.25f
            gridLines[i * 4 + 3] = height
        }

        // Incursion light shafts around the core.
        rays.reset()
        val reach = core * 6f
        for (i in 0 until 8) {
            val angle = i * TWO_PI / 8f + 0.3f
            val half = if (i % 2 == 0) 0.07f else 0.03f
            rays.moveTo(centerX, centerY)
            rays.lineTo(centerX + cos(angle - half) * reach, centerY + sin(angle - half) * reach)
            rays.lineTo(centerX + cos(angle + half) * reach, centerY + sin(angle + half) * reach)
            rays.close()
        }
        rayPaint.shader = RadialGradient(
            centerX, centerY, reach,
            intArrayOf(Color.argb(46, 0, 255, 136), Color.argb(14, 0, 229, 255), Color.TRANSPARENT),
            floatArrayOf(0.15f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )

        // One titanium fragment, drawn at the origin and placed per frame.
        shard.reset()
        shard.moveTo(-6f * density, 0f)
        shard.lineTo(-1f * density, -3f * density)
        shard.lineTo(7f * density, -1f * density)
        shard.lineTo(2f * density, 3f * density)
        shard.close()

        // Broken hexagon: each side is two strokes with a gap between them.
        hexPath.reset()
        val radius = core * 1.45f
        for (side in 0 until 6) {
            val from = side * TWO_PI / 6f
            val to = (side + 1) * TWO_PI / 6f
            val x0 = centerX + cos(from) * radius
            val y0 = centerY + sin(from) * radius
            val dx = centerX + cos(to) * radius - x0
            val dy = centerY + sin(to) * radius - y0
            hexPath.moveTo(x0 + dx * 0.08f, y0 + dy * 0.08f)
            hexPath.lineTo(x0 + dx * 0.55f, y0 + dy * 0.55f)
            hexPath.moveTo(x0 + dx * 0.70f, y0 + dy * 0.70f)
            hexPath.lineTo(x0 + dx * 0.90f, y0 + dy * 0.90f)
        }
    }


    /** [intro] runs from 0 to 1 as the screen wakes; [battery] is a percentage. */
    fun render(canvas: Canvas, t: Float, intro: Float, battery: Int) {
        canvas.drawColor(VOID)
        drawGrid(canvas, t)
        drawScanLine(canvas, t)

        canvas.save()
        val away = 1f - intro
        val zoom = 1f + away * away * away * 0.9f
        canvas.scale(zoom, zoom, centerX, centerY)
        canvas.rotate(-70f * away * away, centerX, centerY)
        drawRays(canvas, t)
        drawPulse(canvas, t)
        drawOuterRing(canvas, t)
        drawMidRing(canvas, t)
        drawHexRing(canvas, t)
        drawShards(canvas, t)
        drawNodes(canvas, t)
        // Far half of the filament, then the sphere, then the near half.
        drawFilament(canvas, t, near = false)
        drawBolts(canvas, t)
        drawSingularity(canvas, t)
        drawBattery(canvas, battery)
        drawFilament(canvas, t, near = true)
        canvas.restore()
    }

    private fun drawRays(canvas: Canvas, t: Float) {
        canvas.save()
        canvas.rotate((t * 3f) % 360f, centerX, centerY)
        rayPaint.alpha = (200f + 55f * sin(t * 0.8f)).toInt()
        canvas.drawPath(rays, rayPaint)
        canvas.restore()
    }

    private fun drawShards(canvas: Canvas, t: Float) {
        fill.color = TITANIUM
        fill.alpha = 255
        for (i in 0 until 7) {
            val angle = i * TWO_PI / 7f + t * (0.11f + i % 3 * 0.03f)
            val radius = core * (2.9f + (i % 3) * 0.28f)
            canvas.save()
            canvas.translate(centerX + cos(angle) * radius, centerY + sin(angle) * radius * 0.82f)
            canvas.rotate((t * (30f + i * 7f)) % 360f)
            canvas.drawPath(shard, fill)
            canvas.restore()
        }
    }

    /** Cheap repeatable noise, so lightning needs no allocations. */
    private fun noise(seed: Int): Float {
        val value = sin(seed * 12.9898f) * 43758.547f
        return value - floor(value)
    }

    private fun drawBolts(canvas: Canvas, t: Float) {
        val cycle = t % 1.7f
        if (cycle > 0.22f) return
        val strike = (t / 1.7f).toInt()
        val flicker = (cycle * 30f).toInt()
        for (b in 0 until 2) {
            val angle = noise(strike * 7 + b * 31) * TWO_PI
            bolt.reset()
            bolt.moveTo(centerX + cos(angle) * core, centerY + sin(angle) * core)
            for (step in 1..6) {
                val jitter = (noise(strike * 13 + b * 5 + step * 3 + flicker) - 0.5f) * 0.32f
                val radius = core * (1f + step * 0.22f)
                bolt.lineTo(centerX + cos(angle + jitter) * radius, centerY + sin(angle + jitter) * radius)
            }
            stroke.strokeCap = Paint.Cap.ROUND
            stroke.color = EMERALD
            stroke.strokeWidth = 5f * density
            stroke.alpha = 60
            canvas.drawPath(bolt, stroke)
            stroke.color = Color.WHITE
            stroke.strokeWidth = 1.1f * density
            stroke.alpha = 230
            canvas.drawPath(bolt, stroke)
        }
    }

    private fun drawBattery(canvas: Canvas, battery: Int) {
        val radius = core * 1.19f
        batteryBox.set(centerX - radius, centerY - radius, centerX + radius, centerY + radius)
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.strokeWidth = 2.5f * density
        stroke.color = TITANIUM
        stroke.alpha = 120
        canvas.drawArc(batteryBox, 130f, 280f, false, stroke)
        stroke.color = if (battery < 20) CRIMSON else EMERALD
        canvas.drawArc(batteryBox, 130f, 280f * battery / 100f, false, stroke)
    }

    private fun drawGrid(canvas: Canvas, t: Float) {
        canvas.drawLines(gridLines, gridPaint)
        val depth = height - gridTop
        val drift = (t * 0.35f) % 1f
        for (i in 0 until GRID_ROWS) {
            val near = (i + drift) / GRID_ROWS
            val y = gridTop + depth * near * near
            rowPaint.alpha = (near * 90f).toInt()
            canvas.drawLine(0f, y, width, y, rowPaint)
        }
    }

    private fun drawScanLine(canvas: Canvas, t: Float) {
        val progress = (t % SCAN_PERIOD) / SCAN_PERIOD
        val top = -scanBand + (height + scanBand) * progress
        canvas.save()
        canvas.translate(0f, top)
        canvas.drawRect(0f, 0f, width, scanBand, scanPaint)
        canvas.restore()
    }

    private fun drawPulse(canvas: Canvas, t: Float) {
        val age = t % PULSE_PERIOD
        if (age > PULSE_LIFE) return
        val p = age / PULSE_LIFE
        val eased = 1f - (1f - p) * (1f - p)
        stroke.color = CYAN
        stroke.strokeCap = Paint.Cap.BUTT
        stroke.strokeWidth = (1.6f - p) * density
        stroke.alpha = ((1f - p) * 120f).toInt()
        canvas.drawCircle(centerX, centerY, core * (1.05f + 2.4f * eased), stroke)
    }

    private fun drawOuterRing(canvas: Canvas, t: Float) {
        canvas.save()
        canvas.rotate((-t * 4f) % 360f, centerX, centerY)
        canvas.drawCircle(centerX, centerY, core * 2.35f, dashed)
        stroke.color = SILVER
        stroke.alpha = 110
        stroke.strokeCap = Paint.Cap.BUTT
        stroke.strokeWidth = density
        canvas.drawLines(tickLines, stroke)
        canvas.restore()
    }

    private fun drawMidRing(canvas: Canvas, t: Float) {
        canvas.save()
        canvas.rotate((t * 16f) % 360f, centerX, centerY)
        val radius = core * 1.85f
        stroke.strokeCap = Paint.Cap.ROUND
        for (i in 0 until 4) {
            val start = i * 90f
            stroke.color = EMERALD
            stroke.strokeWidth = 8f * density
            stroke.alpha = 28
            canvas.drawArc(midBox, start, 62f, false, stroke)
            stroke.strokeWidth = 2.2f * density
            stroke.alpha = 225
            canvas.drawArc(midBox, start, 62f, false, stroke)

            // Glowing tip on the leading (clockwise) end.
            val head = (start + 62f) * (TWO_PI / 360f)
            val x = centerX + cos(head) * radius
            val y = centerY + sin(head) * radius
            fill.color = CYAN
            fill.alpha = 45
            canvas.drawCircle(x, y, 7f * density, fill)
            fill.alpha = 255
            canvas.drawCircle(x, y, 2.4f * density, fill)
        }
        canvas.restore()
    }

    private fun drawHexRing(canvas: Canvas, t: Float) {
        canvas.save()
        canvas.rotate((-t * 27f) % 360f, centerX, centerY)
        stroke.color = CYAN
        stroke.alpha = 170
        stroke.strokeCap = Paint.Cap.BUTT
        stroke.strokeWidth = 1.2f * density
        canvas.drawPath(hexPath, stroke)
        canvas.restore()
    }

    private fun drawNodes(canvas: Canvas, t: Float) {
        for (i in 0 until NODES) {
            val angle = nodeAngle[i] + t * nodeSpeed[i]
            val radius = core * (nodeOrbit[i] + 0.08f * sin(t * 0.7f + i))
            val x = centerX + cos(angle) * radius
            val y = centerY + sin(angle) * radius * nodeSquash[i]
            val group = when (i % 3) {
                0 -> emeraldPoints
                1 -> cyanPoints
                else -> silverPoints
            }
            val at = (i / 3) * 2
            group[at] = x
            group[at + 1] = y
        }
        canvas.drawPoints(emeraldPoints, emeraldDot)
        canvas.drawPoints(cyanPoints, cyanDot)
        canvas.drawPoints(silverPoints, silverDot)
    }

    private fun drawFilament(canvas: Canvas, t: Float, near: Boolean) {
        val tilt = -24f + 6f * sin(t * 0.25f)
        canvas.save()
        canvas.rotate(tilt, centerX, centerY)
        // In screen angles, 0..180 is the lower, nearer half of the ellipse.
        val start = if (near) 0f else 180f
        stroke.strokeCap = Paint.Cap.BUTT
        stroke.color = EMERALD
        stroke.strokeWidth = 6f * density
        stroke.alpha = if (near) 40 else 16
        canvas.drawArc(filamentBox, start, 180f, false, stroke)
        stroke.strokeWidth = 1.4f * density
        stroke.alpha = if (near) 240 else 90
        canvas.drawArc(filamentBox, start, 180f, false, stroke)

        // A charge running along the filament, drawn with whichever half it is on.
        val angle = (t * 1.4f) % TWO_PI
        if ((angle < PI.toFloat()) == near) {
            val x = centerX + cos(angle) * filamentBox.width() / 2f
            val y = centerY + sin(angle) * filamentBox.height() / 2f
            fill.color = EMERALD
            fill.alpha = 55
            canvas.drawCircle(x, y, 8f * density, fill)
            fill.color = Color.WHITE
            canvas.drawCircle(x, y, 2.2f * density, fill)
        }
        canvas.restore()
    }

    private fun drawSingularity(canvas: Canvas, t: Float) {
        val breath = sin(t * 1.4f)
        corona.alpha = (215f + 40f * breath).toInt()
        canvas.drawCircle(centerX, centerY, core * 1.7f, corona)

        fill.color = Color.BLACK
        canvas.drawCircle(centerX, centerY, core, fill)

        canvas.save()
        canvas.rotate((t * 22f) % 360f, centerX, centerY)
        horizon.strokeWidth = 5f * density
        horizon.alpha = 55
        canvas.drawCircle(centerX, centerY, core, horizon)
        horizon.strokeWidth = 1.5f * density
        horizon.alpha = 255
        canvas.drawCircle(centerX, centerY, core, horizon)
        // Hot crescent where matter falls in.
        horizon.strokeWidth = 3.2f * density
        canvas.drawArc(coreBox, 200f, 70f + 20f * breath, false, horizon)
        canvas.restore()
    }
}
