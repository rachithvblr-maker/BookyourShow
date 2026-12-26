package com.doomsday.launcher.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.view.Display
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Renders one frame of the core at full resolution and sets it on the lock screen only. */
@Suppress("DEPRECATION")
suspend fun applyLockScreen(context: Context): Boolean {
    val app = context.applicationContext
    val display = app.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        ?: return false
    val size = Point().also { display.getRealSize(it) }
    val density = app.resources.displayMetrics.density
    return withContext(Dispatchers.Default) {
        runCatching {
            val bitmap = Bitmap.createBitmap(size.x, size.y, Bitmap.Config.ARGB_8888)
            val renderer = CoreRenderer()
            renderer.build(size.x.toFloat(), size.y.toFloat(), density)
            renderer.render(Canvas(bitmap), 0.6f, 1f, 100)
            val result = WallpaperManager.getInstance(app)
                .setBitmap(bitmap, null, true, WallpaperManager.FLAG_LOCK)
            bitmap.recycle()
            result != 0
        }.getOrDefault(false)
    }
}
