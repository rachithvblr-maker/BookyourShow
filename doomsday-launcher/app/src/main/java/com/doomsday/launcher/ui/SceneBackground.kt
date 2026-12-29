package com.doomsday.launcher.ui

import com.doomsday.launcher.wallpaper.Scene
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import com.doomsday.launcher.wallpaper.Wallpaper
import com.doomsday.launcher.wallpaper.batteryPercent

/** A chosen wallpaper drawn behind the home screen, dimmed so icons stay readable. */
@Composable
fun SceneBackground(id: String, time: FloatState, make: () -> Scene = { Wallpaper.of(id).create() }) {
    val context = LocalContext.current
    val scene = remember(id) { make() }
    val built = remember(id) { IntArray(2) }
    val battery = remember(id) { batteryPercent(context) }
    Canvas(Modifier.fillMaxSize()) {
        val t = time.floatValue
        val w = size.width.toInt()
        val h = size.height.toInt()
        if (w <= 0 || h <= 0) return@Canvas
        if (built[0] != w || built[1] != h) {
            scene.build(size.width, size.height, density)
            built[0] = w
            built[1] = h
        }
        drawIntoCanvas { scene.render(it.nativeCanvas, t, 1f, battery) }
        drawRect(Color.Black.copy(alpha = 0.28f))
    }
}
