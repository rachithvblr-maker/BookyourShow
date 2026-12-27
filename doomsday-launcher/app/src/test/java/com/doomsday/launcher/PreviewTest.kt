package com.doomsday.launcher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.doomsday.launcher.charging.ChargeArt
import com.doomsday.launcher.charging.ChargeStyle
import com.doomsday.launcher.wallpaper.IncursionScene
import com.doomsday.launcher.wallpaper.Wallpaper
import com.doomsday.launcher.wallpaper.Worlds
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private const val W = 360
private const val H = 740
private const val COLUMNS = 5

/** Draws every wallpaper and charging style into contact sheets. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class PreviewTest {
    private fun sheet(name: String, labels: List<String>, draw: (Int, Canvas) -> Unit) {
        val rows = (labels.size + COLUMNS - 1) / COLUMNS
        val out = Bitmap.createBitmap(W * COLUMNS, (H + 40) * rows, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.DKGRAY)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            textAlign = Paint.Align.CENTER
        }
        labels.forEachIndexed { i, label ->
            val tile = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
            draw(i, Canvas(tile))
            val x = (i % COLUMNS) * W.toFloat()
            val y = (i / COLUMNS) * (H + 40f)
            canvas.drawBitmap(tile, x, y, null)
            canvas.drawText(label, x + W / 2f, y + H + 29f, text)
        }
        val folder = File("build/previews").apply { mkdirs() }
        File(folder, "$name.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun wallpapers() {
        val all = Wallpaper.entries
        sheet("wallpapers", all.map { it.label }) { i, canvas ->
            val scene = all[i].create()
            scene.build(W.toFloat(), H.toFloat(), 1f)
            scene.render(canvas, 4.82f, 1f, 68)
        }
    }

    @Test
    fun collision() {
        val moments = listOf(3000f, 2996f, 2992f, 90f, 4f, -0.3f, -0.55f, -1.6f, -3f, -60f)
        sheet("collision", moments.map { "T ${-it}s" }) { i, canvas ->
            val scene = IncursionScene(Worlds.entries[0]) { moments[i] }
            scene.build(W.toFloat(), H.toFloat(), 1f)
            scene.render(canvas, 4.82f, 1f, 68)
        }
    }

    @Test
    fun charging() {
        val all = ChargeStyle.entries.filter { it != ChargeStyle.REACTOR }
        sheet("charging", all.map { it.label }) { i, canvas ->
            val art = ChargeArt(all[i])
            art.build(W.toFloat(), H.toFloat(), 1f)
            art.draw(canvas, 3.3f, 68)
        }
    }
}
