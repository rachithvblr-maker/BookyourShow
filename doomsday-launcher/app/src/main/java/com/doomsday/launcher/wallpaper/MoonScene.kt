package com.doomsday.launcher.wallpaper

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import com.doomsday.launcher.ui.MoonArt
import kotlin.math.sin
import kotlin.random.Random

private const val STARS = 180

/** Khonshu's night: a silver crescent over turning golden astrolabe rings and desert sand. */
/** [centerpiece] is off behind the home screen, which has its own orrery in the middle. */
class MoonScene(private val centerpiece: Boolean = true) : Scene {
    private val art = MoonArt()
    private val stars = FloatArray(STARS * 2)
    private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFEFE6D5.toInt()
        strokeCap = Paint.Cap.ROUND
    }
    private val sky = Paint()
    private var w = 0f
    private var h = 0f

    override fun build(width: Float, height: Float, density: Float) {
        w = width
        h = height
        val random = Random(12)
        for (i in 0 until STARS) {
            stars[i * 2] = random.nextFloat() * width
            stars[i * 2 + 1] = random.nextFloat() * height
        }
        starPaint.strokeWidth = 1.6f * density
        sky.shader = LinearGradient(
            0f, 0f, 0f, height,
            intArrayOf(0xFF030305.toInt(), 0xFF07080E.toInt(), 0xFF030305.toInt(), 0xFF1A1305.toInt()),
            floatArrayOf(0f, 0.5f, 0.8f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun render(canvas: Canvas, t: Float, intro: Float, battery: Int) {
        canvas.drawRect(0f, 0f, w, h, sky)
        // Stars in three groups that twinkle out of step.
        for (group in 0 until 3) {
            starPaint.alpha = (110 + 80 * sin(t * (0.7f + group * 0.4f) + group * 2f)).toInt()
            canvas.drawPoints(stars, group * STARS / 3 * 2, STARS / 3 * 2, starPaint)
        }
        // Kept below the lock screen clock.
        val cx = w / 2f
        val cy = h * 0.55f
        if (centerpiece) {
            art.disk(canvas, cx, cy, w * 0.43f, t, intro)
            art.crescent(canvas, cx, cy, w * 0.15f, sin(t * 0.25f) * 8f - 12f, intro)
            art.embers(canvas, cx, cy, w * 0.56f, t, intro)
        }
        art.embers(canvas, cx, h * 0.96f, w * 0.7f, -t * 0.6f, 0.6f * intro)
    }
}
