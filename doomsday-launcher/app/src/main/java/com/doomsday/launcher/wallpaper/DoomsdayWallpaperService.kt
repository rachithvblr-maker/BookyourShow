package com.doomsday.launcher.wallpaper

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.Display
import android.view.Surface
import android.view.SurfaceHolder
import kotlin.math.min

private const val INTRO_SECONDS = 0.9f

fun batteryPercent(context: Context): Int {
    val status = context.applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        ?: return 100
    val level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
    return if (level >= 0 && scale > 0) level * 100 / scale else 100
}

/** Sci-fi orbital containment core on AMOLED black. */
class DoomsdayWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = CoreEngine()

    private inner class CoreEngine : Engine(), Choreographer.FrameCallback {
        private val renderer = CoreRenderer()
        private var ready = false
        private var battery = 100
        private var shownAt = 0f

        private var visible = false
        private var animate = true
        private var minFrameNanos = 0L
        private var lastFrameNanos = 0L
        private var seconds = 0f
        private var hardware = true

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, newWidth: Int, newHeight: Int) {
            super.onSurfaceChanged(holder, format, newWidth, newHeight)
            renderer.build(newWidth.toFloat(), newHeight.toFloat(), resources.displayMetrics.density)
            ready = true
            battery = batteryPercent(this@DoomsdayWallpaperService)
            applyMode()
            draw()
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
                battery = batteryPercent(this@DoomsdayWallpaperService)
                // Replay the assembly each time the screen wakes.
                shownAt = seconds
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
            if (!ready) return
            val holder = surfaceHolder
            val canvas = lock(holder) ?: return
            try {
                val intro = if (animate) ((seconds - shownAt) / INTRO_SECONDS).coerceIn(0f, 1f) else 1f
                renderer.render(canvas, seconds, intro, battery)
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
                }
            }
            return runCatching { holder.lockCanvas() }.getOrNull()
        }
    }
}
