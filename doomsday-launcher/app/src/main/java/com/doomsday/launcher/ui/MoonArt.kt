package com.doomsday.launcher.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val EMBERS = 56

/**
 * The golden sky-disk, silver crescent and drifting sand shared by the home core, live wallpaper,
 * charging show and intro. Everything is allocated once.
 */
class MoonArt(
    private val gold: Int = Egypt.ELECTRUM,
    private val silver: Int = Egypt.SILVER,
    private val accent: Int = Egypt.TURQUOISE
) {
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private val random = Random(31)
    private val angle = FloatArray(EMBERS) { random.nextFloat() * 6.283f }
    private val reach = FloatArray(EMBERS) { 0.35f + random.nextFloat() * 0.85f }
    private val rate = FloatArray(EMBERS) { 0.05f + random.nextFloat() * 0.22f }
    private val stars = FloatArray(16) { if (it % 2 == 0) random.nextFloat() * 6.283f else 0.56f + random.nextFloat() * 0.2f }

    /** A crescent of radius 1. */
    private val moon = Path().apply {
        addCircle(0f, 0f, 1f, Path.Direction.CW)
        val bite = Path().apply { addCircle(0.46f, -0.24f, 0.88f, Path.Direction.CW) }
        op(bite, Path.Op.DIFFERENCE)
    }

    fun crescent(canvas: Canvas, x: Float, y: Float, radius: Float, turn: Float = 0f, alpha: Float = 1f) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(turn)
        canvas.scale(radius, radius)
        // Soft halo built from wider, fainter outlines.
        line.color = silver
        for (i in 3 downTo 1) {
            line.strokeWidth = 0.07f * i
            line.alpha = (alpha * 36f / i).toInt()
            canvas.drawPath(moon, line)
        }
        fill.color = silver
        fill.alpha = (alpha * 255f).toInt()
        canvas.drawPath(moon, fill)
        canvas.restore()
    }

    /** Sky-disk rings and constellation; [ignite] sweeps them into being from 0 to 1. */
    fun disk(canvas: Canvas, x: Float, y: Float, radius: Float, t: Float, ignite: Float = 1f, alpha: Float = 1f) {
        fun ring(scale: Float, width: Float, color: Int, strength: Float) {
            box.set(x - radius * scale, y - radius * scale, x + radius * scale, y + radius * scale)
            line.color = color
            line.strokeWidth = radius * width
            line.alpha = (alpha * strength * 255f).toInt()
            canvas.drawArc(box, -90f, 360f * ignite, false, line)
        }
        ring(1f, 0.014f, gold, 0.9f)
        ring(0.92f, 0.009f, accent, 0.9f)
        ring(0.48f, 0.009f, accent, 0.6f)

        line.color = gold
        for (i in 0 until (72 * ignite).toInt()) {
            val a = i * 6.283f / 72f + t * 0.12f
            val inner = if (i % 6 == 0) 0.84f else 0.88f
            line.strokeWidth = radius * if (i % 6 == 0) 0.014f else 0.006f
            line.alpha = (alpha * 190f).toInt()
            canvas.drawLine(
                x + cos(a) * radius * inner, y + sin(a) * radius * inner,
                x + cos(a) * radius * 0.92f, y + sin(a) * radius * 0.92f, line
            )
        }

        var lastX = 0f
        var lastY = 0f
        for (i in 0 until 8) {
            val a = stars[i * 2] * 0.12f + i * 0.785f - t * 0.07f
            val r = radius * stars[i * 2 + 1]
            val sx = x + cos(a) * r
            val sy = y + sin(a) * r
            if (i % 4 != 0) {
                line.strokeWidth = radius * 0.004f
                line.alpha = (alpha * ignite * 100f).toInt()
                canvas.drawLine(lastX, lastY, sx, sy, line)
            }
            fill.color = silver
            fill.alpha = (alpha * ignite * (150 + 100 * sin(t * 2f + i))).toInt().coerceIn(0, 255)
            canvas.drawCircle(sx, sy, radius * 0.016f, fill)
            lastX = sx
            lastY = sy
        }

        // Two tilted astrolabe hoops, turning against each other.
        for (k in 0 until 2) {
            canvas.save()
            canvas.rotate(if (k == 0) t * 14f % 360f else -t * 9f % 360f, x, y)
            box.set(x - radius * 0.99f, y - radius * 0.34f, x + radius * 0.99f, y + radius * 0.34f)
            line.color = if (k == 0) gold else silver
            line.strokeWidth = radius * 0.007f
            line.alpha = (alpha * ignite * 150f).toInt()
            canvas.drawOval(box, line)
            fill.color = line.color
            fill.alpha = (alpha * ignite * 255f).toInt()
            canvas.drawCircle(x + radius * 0.99f, y, radius * 0.026f, fill)
            canvas.restore()
        }
    }

    fun embers(canvas: Canvas, x: Float, y: Float, radius: Float, t: Float, alpha: Float = 1f) {
        fill.color = gold
        for (i in 0 until EMBERS) {
            val a = angle[i] + t * rate[i]
            val r = radius * (reach[i] + 0.04f * sin(t * 1.3f + i))
            fill.alpha = (alpha * (90 + 120 * sin(t * 2.4f + i * 1.7f).coerceAtLeast(0f))).toInt()
            canvas.drawCircle(x + cos(a) * r, y + sin(a) * r * 0.92f, radius * (0.006f + 0.008f * (i % 3) / 2f), fill)
        }
    }

    companion object {
        const val TWO_PI = (2.0 * PI).toFloat()
        fun serif(): Typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }
}
