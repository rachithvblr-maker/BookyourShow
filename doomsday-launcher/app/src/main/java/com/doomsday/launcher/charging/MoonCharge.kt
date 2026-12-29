package com.doomsday.launcher.charging

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.doomsday.launcher.ui.MoonArt
import kotlin.math.sin

/** Golden sand and silver moonlight rising into a sun-disk cradled by a crescent. */
class MoonCharge {
    private val art = MoonArt()
    private val disk = Path()
    private val sand = Path()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val beam = Paint()
    private val gold = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFFD4AF37.toInt()
    }
    private var w = 0f
    private var h = 0f
    private var cx = 0f
    private var cy = 0f
    private var r = 0f
    private var density = 1f

    fun build(width: Float, height: Float, density: Float) {
        w = width
        h = height
        this.density = density
        cx = width / 2f
        cy = height * 0.42f
        r = minOf(width * 0.25f, height * 0.15f)
        disk.reset()
        disk.addCircle(cx, cy, r, Path.Direction.CW)
        gold.shader = LinearGradient(
            0f, cy - r, 0f, cy + r, 0xFFF6DE8E.toInt(), 0xFF8A6A14.toInt(), Shader.TileMode.CLAMP
        )
        beam.shader = LinearGradient(0f, h, 0f, cy + r, 0x00CBE4F9, 0x70CBE4F9, Shader.TileMode.CLAMP)
        line.strokeWidth = 2f * density
    }

    fun draw(canvas: Canvas, t: Float, level: Int) {
        val intro = (t / 0.9f).coerceAtMost(1f)
        canvas.drawColor(0xFF050607.toInt())
        art.disk(canvas, cx, cy, r * 1.75f, t, intro, 0.8f)
        canvas.drawRect(cx - r * 0.45f, cy + r, cx + r * 0.45f, h, beam)

        // Grains climbing the beam of moonlight.
        for (i in 0 until 90) {
            val rise = (t * (0.18f + (i % 7) * 0.035f) + i * 0.0137f) % 1f
            val y = h - (h - cy - r * 0.6f) * rise
            val spread = r * (1.1f - rise * 0.85f)
            val x = cx + sin(i * 12.9f + t * 1.4f) * spread
            fill.color = if (i % 4 == 0) 0xFFCBE4F9.toInt() else 0xFFD4AF37.toInt()
            fill.alpha = (230 * sin(rise * 3.14f)).toInt().coerceIn(0, 255)
            canvas.drawCircle(x, y, (1f + i % 3 * 0.7f) * density, fill)
        }

        // Sand fills the disk to the battery level.
        canvas.save()
        canvas.clipPath(disk)
        canvas.drawColor(0xFF0F1014.toInt())
        val surface = cy + r - 2f * r * (level / 100f) * intro
        sand.reset()
        sand.moveTo(cx - r, cy + r)
        for (i in 0..24) {
            val x = cx - r + i * r / 12f
            sand.lineTo(x, surface + (sin(i * 0.55f + t * 1.8f) * 4f + sin(i * 0.3f - t) * 3f) * density)
        }
        sand.lineTo(cx + r, cy + r)
        sand.close()
        canvas.drawPath(sand, gold)
        canvas.restore()

        canvas.drawCircle(cx, cy, r, line)
        art.crescent(canvas, cx, cy + r * 0.5f, r * 1.3f, -68f, 0.85f * intro)
        art.embers(canvas, cx, cy, r * 2f, t)
    }
}
