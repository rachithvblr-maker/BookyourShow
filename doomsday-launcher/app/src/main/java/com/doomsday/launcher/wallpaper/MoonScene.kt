package com.doomsday.launcher.wallpaper

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import com.doomsday.launcher.ui.Egypt
import com.doomsday.launcher.ui.MoonArt
import com.doomsday.launcher.ui.TempleArt
import kotlin.math.sin
import kotlin.random.Random

private const val STARS = 180

/**
 * A lapis night over a temple gateway. It stays basalt dark at the top so clocks read clearly.
 * [centerpiece] is off behind the home screen, which has its own orrery in the middle.
 */
class MoonScene(private val centerpiece: Boolean = true) : Scene {
    private val art = MoonArt()
    private val temple = TempleArt()
    private val stars = FloatArray(STARS * 2)
    private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Egypt.SILVER
        strokeCap = Paint.Cap.ROUND
    }
    private val sky = Paint()
    private var w = 0f
    private var h = 0f
    private var density = 1f

    override fun build(width: Float, height: Float, density: Float) {
        w = width
        h = height
        this.density = density
        val random = Random(12)
        for (i in 0 until STARS) {
            stars[i * 2] = random.nextFloat() * width
            stars[i * 2 + 1] = height * (0.1f + 0.75f * random.nextFloat())
        }
        starPaint.strokeWidth = 1.6f * density
        sky.shader = LinearGradient(
            0f, 0f, 0f, height,
            intArrayOf(Egypt.BASALT, Egypt.BASALT, Egypt.LAPIS, Egypt.LAPIS_LIGHT, Egypt.BASALT),
            floatArrayOf(0f, 0.2f, 0.6f, 0.86f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun render(canvas: Canvas, t: Float, intro: Float, battery: Int) {
        canvas.drawRect(0f, 0f, w, h, sky)
        // Stars in three groups that twinkle out of step.
        for (group in 0 until 3) {
            starPaint.alpha = (100 + 80 * sin(t * (0.7f + group * 0.4f) + group * 2f)).toInt()
            canvas.drawPoints(stars, group * STARS / 3 * 2, STARS / 3 * 2, starPaint)
        }
        // Kept below the lock screen clock.
        val cx = w / 2f
        val cy = h * 0.55f
        if (centerpiece) {
            temple.lotusRing(canvas, cx, cy, w * 0.43f, 40, density, intro)
            art.disk(canvas, cx, cy, w * 0.42f, t, intro)
            temple.glyph(canvas, Egypt.WEDJAT, cx, cy, w * 0.36f, Egypt.ELECTRUM, 0.24f * intro)
            art.crescent(canvas, cx, cy, w * 0.14f, sin(t * 0.25f) * 8f - 12f, intro)
            temple.glyph(canvas, Egypt.SCARAB, cx, cy - w * 0.43f, w * 0.1f, Egypt.FAIENCE, intro)
            art.embers(canvas, cx, cy, w * 0.56f, t, intro)
        }
        temple.pylons(canvas, w, h * 0.9f, h * 0.15f, intro)
        temple.stone(canvas, w, h)
        art.embers(canvas, cx, h * 0.92f, w * 0.7f, -t * 0.6f, 0.7f * intro)
    }
}
