package com.doomsday.launcher.wallpaper

import android.content.Context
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
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.Display
import android.view.Surface
import android.view.SurfaceHolder
import kotlin.math.PI
import kotlin.math.cos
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

/** Sci-fi orbital containment core on AMOLED black. */
class DoomsdayWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = CoreEngine()

    private inner class CoreEngine : Engine(), Choreographer.FrameCallback {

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

        private var visible = false
        private var animate = true
        private var minFrameNanos = 0L
        private var lastFrameNanos = 0L
        private var seconds = 0f
        private var hardware = true

        private fun dot(tint: Int, opacity: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint
            alpha = opacity
            strokeCap = Paint.Cap.ROUND
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, newWidth: Int, newHeight: Int) {
            super.onSurfaceChanged(holder, format, newWidth, newHeight)
            build(newWidth.toFloat(), newHeight.toFloat())
            applyMode()
            draw()
        }

        /** Geometry and shaders depend only on the surface size, so they are built here. */
        private fun build(newWidth: Float, newHeight: Float) {
            width = newWidth
            height = newHeight
            density = resources.displayMetrics.density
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

        /** Follows the launcher's performance setting. */
        private fun applyMode() {
            val mode = getSharedPreferences("doomsday", Context.MODE_PRIVATE).getString("mode", null)
            animate = mode != "BATTERY_SAVER"
            // Slightly under 1/60 s, so vsync jitter does not drop every other frame.
            minFrameNanos = if (mode == "BALANCED") 15_500_000L else 0L
            val surface = surfaceHolder.surface
            if (Build.VERSION.SDK_INT >= 30 && surface.isValid) {
                val display = getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
                val rate = if (mode == null || mode == "ULTRA_120HZ") {
                    display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 60f
                } else {
                    60f
                }
                runCatching { surface.setFrameRate(rate, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT) }
            }
        }

        override fun onVisibilityChanged(isVisible: Boolean) {
            visible = isVisible
            val choreographer = Choreographer.getInstance()
            choreographer.removeFrameCallback(this)
            if (isVisible) {
                applyMode()
                lastFrameNanos = 0L
                draw()
                if (animate) choreographer.postFrameCallback(this)
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            Choreographer.getInstance().removeFrameCallback(this)
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            visible = false
            Choreographer.getInstance().removeFrameCallback(this)
            super.onDestroy()
        }

        override fun doFrame(frameTimeNanos: Long) {
            if (!visible) return
            Choreographer.getInstance().postFrameCallback(this)
            if (lastFrameNanos == 0L) {
                lastFrameNanos = frameTimeNanos
                return
            }
            val elapsed = frameTimeNanos - lastFrameNanos
            if (elapsed < minFrameNanos) return
            lastFrameNanos = frameTimeNanos
            // Time only advances while visible, so nothing jumps after a pause.
            seconds += min(elapsed / 1_000_000_000f, 0.05f)
            draw()
        }

        private fun draw() {
            if (width == 0f) return
            val holder = surfaceHolder
            val canvas = lock(holder) ?: return
            try {
                render(canvas, seconds)
            } finally {
                runCatching { holder.unlockCanvasAndPost(canvas) }
            }
        }

        private fun lock(holder: SurfaceHolder): Canvas? {
            if (hardware) {
                try {
                    return holder.lockHardwareCanvas()
                } catch (_: IllegalStateException) {
                    // Retry below and stay on the software path for this engine.
                    hardware = false
                    SystemClock.sleep(1L)
                }
            }
            return runCatching { holder.lockCanvas() }.getOrNull()
        }

        private fun render(canvas: Canvas, t: Float) {
            canvas.drawColor(VOID)
            drawGrid(canvas, t)
            drawScanLine(canvas, t)
            drawPulse(canvas, t)
            drawOuterRing(canvas, t)
            drawMidRing(canvas, t)
            drawHexRing(canvas, t)
            drawNodes(canvas, t)
            // Far half of the filament, then the sphere, then the near half.
            drawFilament(canvas, t, near = false)
            drawSingularity(canvas, t)
            drawFilament(canvas, t, near = true)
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
}
