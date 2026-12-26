package com.doomsday.launcher.wallpaper

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.SurfaceHolder
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private const val EMBERS = 70

/** Slow visuals need no more than about 30 frames a second. */
private const val FRAME_MILLIS = 32L

/** Obsidian void with a breathing aura, drifting embers and faint arcs. */
class DoomsdayWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = DoomEngine()

    private inner class DoomEngine : Engine(), Choreographer.FrameCallback {
        private val random = Random(1226)
        private val startX = FloatArray(EMBERS) { random.nextFloat() }
        private val startY = FloatArray(EMBERS) { random.nextFloat() }
        private val rise = FloatArray(EMBERS) { 0.008f + random.nextFloat() * 0.022f }
        private val points = FloatArray(EMBERS * 2)
        private val arcBox = RectF()
        private val swoosh = Path()

        private val aura = Paint(Paint.ANTI_ALIAS_FLAG)
        private val ember = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(110, 0, 230, 118)
            strokeCap = Paint.Cap.ROUND
        }
        private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }

        private var width = 0f
        private var height = 0f
        private var visible = false
        private var still = false
        private var lastDraw = 0L
        private val born = SystemClock.uptimeMillis()

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, newWidth: Int, newHeight: Int) {
            super.onSurfaceChanged(holder, format, newWidth, newHeight)
            width = newWidth.toFloat()
            height = newHeight.toFloat()
            aura.shader = RadialGradient(
                width / 2f, height * 0.46f, width * 0.85f,
                intArrayOf(Color.argb(90, 10, 143, 77), Color.argb(34, 0, 230, 118), Color.TRANSPARENT),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            ember.strokeWidth = width * 0.005f
            swoosh.reset()
            swoosh.moveTo(-width * 0.1f, height * 0.80f)
            swoosh.quadTo(width * 0.45f, height * 0.66f, width * 1.1f, height * 0.74f)
            draw()
        }

        override fun onVisibilityChanged(isVisible: Boolean) {
            visible = isVisible
            Choreographer.getInstance().removeFrameCallback(this)
            if (isVisible) {
                val mode = getSharedPreferences("doomsday", Context.MODE_PRIVATE).getString("mode", null)
                still = mode == "BATTERY_SAVER"
                draw()
                if (!still) Choreographer.getInstance().postFrameCallback(this)
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            Choreographer.getInstance().removeFrameCallback(this)
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            Choreographer.getInstance().removeFrameCallback(this)
            super.onDestroy()
        }

        override fun doFrame(frameTimeNanos: Long) {
            if (!visible) return
            if (SystemClock.uptimeMillis() - lastDraw >= FRAME_MILLIS) draw()
            Choreographer.getInstance().postFrameCallback(this)
        }

        private fun draw() {
            if (width == 0f) return
            lastDraw = SystemClock.uptimeMillis()
            val holder = surfaceHolder
            val canvas = runCatching { holder.lockHardwareCanvas() }.getOrNull() ?: return
            try {
                render(canvas, (lastDraw - born) / 1000f)
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }

        private fun render(canvas: Canvas, time: Float) {
            canvas.drawColor(Color.rgb(4, 6, 5))
            val breath = sin(time * (2f * PI.toFloat() / 9f))
            aura.alpha = (200 + 55 * breath).toInt()
            canvas.drawRect(0f, 0f, width, height, aura)

            val cx = width / 2f
            val cy = height * 0.46f
            for (i in 0 until 3) {
                val radius = width * (0.34f + i * 0.13f)
                arcBox.set(cx - radius, cy - radius, cx + radius, cy + radius)
                val turn = time * (if (i % 2 == 0) 2.4f else -1.6f) + i * 110f
                arc.strokeWidth = width * 0.0028f
                arc.color = Color.argb(70 - i * 16, 0, 230, 118)
                canvas.drawArc(arcBox, turn, 62f, false, arc)
                canvas.drawArc(arcBox, turn + 180f, 38f, false, arc)
            }
            arc.color = Color.argb(30, 208, 215, 212)
            canvas.drawPath(swoosh, arc)

            for (i in 0 until EMBERS) {
                var y = (startY[i] - time * rise[i]) % 1f
                if (y < 0f) y += 1f
                points[i * 2] = (startX[i] + 0.02f * sin(time * 0.4f + i)) * width
                points[i * 2 + 1] = y * height
            }
            canvas.drawPoints(points, ember)
        }
    }
}
