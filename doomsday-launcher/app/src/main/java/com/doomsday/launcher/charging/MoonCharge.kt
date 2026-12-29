package com.doomsday.launcher.charging

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.doomsday.launcher.ui.Egypt
import com.doomsday.launcher.ui.TempleArt
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val COURSES = 14
private const val FILAMENTS = 7
private const val WING = 9

/**
 * The Khepri charge: threads of turquoise and electrum rise through a pyramid that is built
 * course by course to the battery level, up to a winged scarab holding the sun seal inside
 * a turning broad collar.
 */
class MoonCharge {
    private val temple = TempleArt()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val sky = Paint()
    private val sun = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thread = Path()
    private val seal = Path()
    private val box = RectF()
    private var w = 0f
    private var h = 0f
    private var cx = 0f
    private var cy = 0f
    private var r = 0f
    private var d = 1f

    fun build(width: Float, height: Float, density: Float) {
        w = width
        h = height
        d = density
        cx = width / 2f
        cy = height * 0.31f
        r = minOf(width * 0.17f, height * 0.1f)
        sky.shader = LinearGradient(
            0f, 0f, 0f, height,
            intArrayOf(Egypt.BASALT, Egypt.LAPIS, Egypt.BASALT), floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        sun.shader = LinearGradient(
            0f, cy - r, 0f, cy + r, 0xFFFFEDB0.toInt(), Egypt.CARNELIAN, Shader.TileMode.CLAMP
        )
        seal.reset()
        seal.addCircle(cx, cy, r * 0.82f, Path.Direction.CW)
    }

    fun draw(canvas: Canvas, t: Float, level: Int) {
        val intro = (t / 1.2f).coerceAtMost(1f)
        val full = level / 100f
        canvas.drawRect(0f, 0f, w, h, sky)
        temple.stone(canvas, w, h)
        temple.columns(canvas, w, h * 0.3f, h * 0.9f, d, 0.35f)

        pyramid(canvas, t, full * intro)
        threads(canvas, t)
        wings(canvas, t, intro)
        collar(canvas, t, intro)

        // The seal: a sun that fills from below, rimmed in carnelian.
        canvas.save()
        canvas.clipPath(seal)
        fill.color = Egypt.BASALT
        canvas.drawCircle(cx, cy, r, fill)
        canvas.drawRect(cx - r, cy + r * 0.82f - r * 1.64f * full * intro, cx + r, cy + r, sun)
        canvas.restore()
        line.color = Egypt.CARNELIAN
        line.alpha = 255
        line.strokeWidth = r * 0.1f
        canvas.drawCircle(cx, cy, r * 0.87f, line)
        line.color = Egypt.ELECTRUM
        line.strokeWidth = d * 1.5f
        canvas.drawCircle(cx, cy, r * 0.94f, line)
        temple.glyph(canvas, Egypt.SCARAB, cx, cy, r * 1.05f, Egypt.FAIENCE, intro)

        // Motes of gold drifting up.
        for (i in 0 until 50) {
            val rise = (t * (0.04f + (i % 5) * 0.012f) + i * 0.173f) % 1f
            val x = w * ((i * 0.618f) % 1f) + sin(t + i) * 8f * d
            fill.color = if (i % 3 == 0) Egypt.FAIENCE else Egypt.ELECTRUM
            fill.alpha = (170 * sin(rise * PI.toFloat())).toInt().coerceIn(0, 255)
            canvas.drawCircle(x, h * (1f - rise), (1f + i % 3 * 0.6f) * d, fill)
        }
    }

    /** Rows of blocks; the lit height is the charge. */
    private fun pyramid(canvas: Canvas, t: Float, full: Float) {
        val top = h * 0.45f
        val base = h * 0.635f
        val row = (base - top) / COURSES
        val lit = full * COURSES
        for (i in 0 until COURSES) {
            val y = base - (i + 1) * row
            val half = w * 0.36f * (1f - i / (COURSES + 1f))
            val blocks = (COURSES - i + 1) / 2 + 1
            val step = half * 2f / blocks
            for (b in 0 until blocks) {
                val x = cx - half + b * step
                box.set(x + d, y + d, x + step - d, y + row - d)
                if (i < lit) {
                    val glint = 0.75f + 0.25f * sin(t * 2.4f - i * 0.55f + b * 0.2f)
                    fill.color = if ((i + b) % 5 == 0) Egypt.TURQUOISE else Egypt.ELECTRUM
                    fill.alpha = (255 * glint * (lit - i).coerceAtMost(1f)).toInt()
                    canvas.drawRect(box, fill)
                } else {
                    line.color = Egypt.ELECTRUM
                    line.alpha = 70
                    line.strokeWidth = d
                    canvas.drawRect(box, line)
                }
            }
        }
    }

    private fun threads(canvas: Canvas, t: Float) {
        for (i in 0 until FILAMENTS) {
            val off = i - FILAMENTS / 2
            thread.reset()
            thread.moveTo(cx + off * w * 0.13f, h)
            val sway = sin(t * 1.3f + i * 1.9f) * w * 0.07f
            thread.cubicTo(cx + off * w * 0.1f + sway, h * 0.82f, cx - sway, h * 0.6f, cx + off * d * 3f, cy + r * 1.7f)
            line.color = if (i % 2 == 0) Egypt.FAIENCE else Egypt.ELECTRUM
            line.alpha = 55
            line.strokeWidth = 5f * d
            canvas.drawPath(thread, line)
            line.alpha = 210
            line.strokeWidth = 1.3f * d
            canvas.drawPath(thread, line)
            // A spark climbing each thread.
            val p = (t * 0.45f + i * 0.31f) % 1f
            val q = 1f - p
            val x0 = cx + off * w * 0.13f
            val x1 = cx + off * w * 0.1f + sway
            val x = q * q * q * x0 + 3f * q * q * p * x1 + 3f * q * p * p * (cx - sway) + p * p * p * (cx + off * d * 3f)
            val y = q * q * q * h + 3f * q * q * p * h * 0.82f + 3f * q * p * p * h * 0.6f + p * p * p * (cy + r * 1.7f)
            fill.color = Egypt.IVORY
            fill.alpha = 240
            canvas.drawCircle(x, y, 2.6f * d, fill)
        }
    }

    /** Layered feathers that open as charging begins, then breathe. */
    private fun wings(canvas: Canvas, t: Float, open: Float) {
        for (side in -1..1 step 2) {
            for (i in 0 until WING) {
                val spread = (-34f + i * 7.5f + sin(t * 1.4f) * 3f) * open
                canvas.save()
                canvas.translate(cx, cy)
                canvas.scale(side.toFloat(), 1f)
                canvas.rotate(spread)
                val length = minOf(w * 0.46f, r * 2.9f) * (1f - i * 0.045f)
                box.set(r * 0.9f, -r * 0.07f, r * 0.9f + (length - r * 0.9f) * open, r * 0.07f)
                fill.color = when (i % 3) {
                    0 -> Egypt.TURQUOISE
                    1 -> Egypt.LAPIS_LIGHT
                    else -> Egypt.ELECTRUM
                }
                fill.alpha = 225
                canvas.drawRoundRect(box, r * 0.07f, r * 0.07f, fill)
                canvas.restore()
            }
        }
    }

    /** The broad collar: rings of painted beads turning against each other. */
    private fun collar(canvas: Canvas, t: Float, intro: Float) {
        for (ring in 0 until 3) {
            val radius = r * (1.12f + ring * 0.19f)
            val beads = 30 + ring * 8
            val turn = t * (if (ring % 2 == 0) 0.25f else -0.18f)
            fill.color = when (ring) {
                0 -> Egypt.ELECTRUM
                1 -> Egypt.TURQUOISE
                else -> Egypt.CARNELIAN
            }
            fill.alpha = (255 * intro).toInt()
            for (i in 0 until beads) {
                val a = i * 2f * PI.toFloat() / beads + turn
                canvas.drawCircle(cx + cos(a) * radius, cy + sin(a) * radius, r * 0.055f, fill)
            }
        }
    }
}
