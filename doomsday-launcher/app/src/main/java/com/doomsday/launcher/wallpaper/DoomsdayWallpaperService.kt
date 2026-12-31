package com.doomsday.launcher.wallpaper

import com.doomsday.launcher.ui.ThemeState
import android.app.KeyguardManager
import android.app.WallpaperManager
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
import com.doomsday.launcher.incursion.IncursionClock
import kotlin.math.min

private const val INTRO_SECONDS = 0.9f

fun batteryPercent(context: Context): Int {
    val status = context.applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        ?: return 100
    val level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
    return if (level >= 0 && scale > 0) level * 100 / scale else 100
}

/** Draws whichever wallpaper is picked, for the home and lock screens. */
class DoomsdayWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = CoreEngine()

    private inner class CoreEngine : Engine(), Choreographer.FrameCallback {
        private var scene: Scene? = null
        private var sceneId = ""
        private var width = 0
        private var height = 0
        private var frames = 0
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
            width = newWidth
            height = newHeight
            sceneId = ""
            ready = true
            pickScene()
            battery = batteryPercent(this@DoomsdayWallpaperService)
            applyMode()
            draw()
        }

        /** The lock screen can have its own wallpaper, so check whether the phone is locked. */
        private fun pickScene() {
            if (!ready || width <= 0 || height <= 0) return
            // "Launcher" means the realm's own live scene.
            val home = homeChoice(this@DoomsdayWallpaperService).let {
                if (it == WALL_LAUNCHER && ThemeState.moon) Wallpaper.MOON.id else it
            }
            val lock = lockChoice(this@DoomsdayWallpaperService)
            // Newer Android can say which screen this copy of the wallpaper is for.
            val flags = if (Build.VERSION.SDK_INT >= 34) wallpaperFlags else 0
            val locked = when (flags) {
                WallpaperManager.FLAG_LOCK -> true
                WallpaperManager.FLAG_SYSTEM -> false
                else -> !isPreview && getSystemService(KeyguardManager::class.java).isKeyguardLocked
            }
            val id = Wallpaper.of(if (locked) lock else home).id
            if (id == sceneId) return
            sceneId = id
            scene = Wallpaper.of(id).create().also {
                it.build(width.toFloat(), height.toFloat(), resources.displayMetrics.density)
            }
            shownAt = seconds
        }

        override fun onWallpaperFlagsChanged(which: Int) {
            super.onWallpaperFlagsChanged(which)
            pickScene()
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
            if (isVisible) ThemeState.enforce(this@DoomsdayWallpaperService)
            val choreographer = Choreographer.getInstance()
            choreographer.removeFrameCallback(this)
            if (isVisible) {
                applyMode()
                battery = batteryPercent(this@DoomsdayWallpaperService)
                IncursionClock.load(this@DoomsdayWallpaperService)
                pickScene()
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
            // Switch soon after the phone is unlocked.
            if (++frames % 20 == 0) pickScene()
            draw()
        }

        private fun draw() {
            if (!ready) return
            val holder = surfaceHolder
            val canvas = lock(holder) ?: return
            try {
                val intro = if (animate) ((seconds - shownAt) / INTRO_SECONDS).coerceIn(0f, 1f) else 1f
                scene?.render(canvas, seconds, intro, battery)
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
