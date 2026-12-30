package com.doomsday.launcher.charging

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.doomsday.launcher.ui.Egypt
import com.doomsday.launcher.ui.MoonArt
import com.doomsday.launcher.ui.TempleArt
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The Egyptian charging shows. */
enum class MoonStyle(val id: String, val label: String) {
    KHEPRI("khepri", "Scarab Pyramid"),
    LOTUS("lotus", "Nile Lotus"),
    OBELISK("obelisk", "Obelisk of Light"),
    BARQUE("barque", "Solar Barque"),
    MAAT("maat", "Scales of Maat"),
    WEDJAT("wedjat", "Eye of Horus");

    companion object {
        fun of(id: String?) = entries.firstOrNull { it.id == id } ?: KHEPRI
    }
}

private const val TWO_PI = (2.0 * PI).toFloat()
private val OBELISK_SIGNS = listOf("𓋹", "𓊽", "𓆓", "𓅓", "𓂋", "𓇳", "𓈖", "𓆣", "𓂀")

/** Five scenes that keep their action above the percentage readout. */
class MoonScenes {
    private val temple = TempleArt()
    private val moon = MoonArt()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val sky = Paint()
    private val path = Path()
    private val box = RectF()
    private var w = 0f
    private var h = 0f
    private var d = 1f

    fun build(width: Float, height: Float, density: Float) {
        w = width
        h = height
        d = density
        sky.shader = LinearGradient(
            0f, 0f, 0f, height,
            intArrayOf(Egypt.BASALT, Egypt.LAPIS, Egypt.BASALT), floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    fun draw(style: MoonStyle, canvas: Canvas, t: Float, level: Int) {
        val full = level / 100f * (t / 1.2f).coerceAtMost(1f)
        canvas.drawRect(0f, 0f, w, h, sky)
        temple.stone(canvas, w, h)
        when (style) {
            MoonStyle.LOTUS -> lotus(canvas, t, full)
            MoonStyle.OBELISK -> obelisk(canvas, t, full)
            MoonStyle.BARQUE -> barque(canvas, t, full)
            MoonStyle.MAAT -> scales(canvas, t, full)
            MoonStyle.WEDJAT -> eye(canvas, t, full)
            MoonStyle.KHEPRI -> Unit
        }
        motes(canvas, t)
    }

    private fun motes(canvas: Canvas, t: Float) {
        for (i in 0 until 46) {
            val rise = (t * (0.04f + (i % 5) * 0.012f) + i * 0.173f) % 1f
            val x = w * ((i * 0.618f) % 1f) + sin(t + i) * 8f * d
            fill.color = if (i % 3 == 0) Egypt.FAIENCE else Egypt.ELECTRUM
            fill.alpha = (150 * sin(rise * PI.toFloat())).toInt().coerceIn(0, 255)
            canvas.drawCircle(x, h * (1f - rise), (1f + i % 3 * 0.6f) * d, fill)
        }
    }

    private fun petal(x: Float, y: Float, angle: Float, length: Float, width: Float) {
        val ux = sin(angle)
        val uy = -cos(angle)
        path.reset()
        path.moveTo(x, y)
        path.quadTo(x + ux * length * 0.5f - uy * width, y + uy * length * 0.5f + ux * width, x + ux * length, y + uy * length)
        path.quadTo(x + ux * length * 0.5f + uy * width, y + uy * length * 0.5f - ux * width, x, y)
        path.close()
    }

    /** The flood rises with the charge and carries a lotus that opens as it goes. */
    private fun lotus(canvas: Canvas, t: Float, full: Float) {
        moon.crescent(canvas, w * 0.74f, h * 0.14f, w * 0.09f, -20f)
        val surface = h * 0.66f - h * 0.3f * full
        val x = w / 2f
        val y = surface + sin(t * 1.5f) * 4f * d
        for (i in -4..4) {
            val open = 0.12f + 0.3f * full
            petal(x, y, i * open + sin(t + i) * 0.02f, w * 0.26f * (1f - kotlin.math.abs(i) * 0.05f), w * 0.055f)
            fill.color = if (i % 2 == 0) Egypt.FAIENCE else Egypt.LAPIS_LIGHT
            fill.alpha = 225
            canvas.drawPath(path, fill)
            line.color = Egypt.ELECTRUM
            line.alpha = 230
            line.strokeWidth = 1.6f * d
            canvas.drawPath(path, line)
        }
        fill.color = Egypt.ELECTRUM
        fill.alpha = 255
        canvas.drawCircle(x, y - w * 0.04f, w * 0.035f * (1f + 0.15f * sin(t * 3f)), fill)
        for (band in 0 until 5) {
            path.reset()
            path.moveTo(0f, h)
            val level = surface + band * h * 0.035f
            for (i in 0..24) {
                val px = w * i / 24f
                path.lineTo(px, level + sin(i * 0.7f + t * (2f - band * 0.25f) + band) * 6f * d)
            }
            path.lineTo(w, h)
            path.close()
            fill.color = if (band % 2 == 0) Egypt.LAPIS_LIGHT else Egypt.TURQUOISE
            fill.alpha = 70
            canvas.drawPath(path, fill)
        }
    }

    /** Signs light from the foot of the obelisk upwards; a full charge sets the tip ablaze. */
    private fun obelisk(canvas: Canvas, t: Float, full: Float) {
        val x = w / 2f
        val top = h * 0.14f
        val base = h * 0.64f
        path.reset()
        path.moveTo(x - w * 0.13f, base)
        path.lineTo(x - w * 0.085f, top)
        path.lineTo(x, top - h * 0.055f)
        path.lineTo(x + w * 0.085f, top)
        path.lineTo(x + w * 0.13f, base)
        path.close()
        fill.color = Egypt.BASALT
        fill.alpha = 255
        canvas.drawPath(path, fill)
        line.color = Egypt.ELECTRUM
        line.alpha = 220
        line.strokeWidth = 2f * d
        canvas.drawPath(path, line)
        canvas.drawLine(x - w * 0.085f, top, x + w * 0.085f, top, line)
        val lit = full * OBELISK_SIGNS.size
        OBELISK_SIGNS.forEachIndexed { i, sign ->
            val y = base - (base - top) * (i + 0.5f) / OBELISK_SIGNS.size
            val on = (lit - i).coerceIn(0f, 1f)
            val pulse = 0.8f + 0.2f * sin(t * 3f - i * 0.6f)
            temple.glyph(canvas, sign, x, y, w * 0.095f, if (i % 2 == 0) Egypt.ELECTRUM else Egypt.FAIENCE, 0.15f + 0.85f * on * pulse)
        }
        for (i in 0 until 14) {
            val a = i * TWO_PI / 14f + t * 0.3f
            line.color = Egypt.ELECTRUM
            line.alpha = (200 * full * full).toInt()
            val tip = top - h * 0.055f
            canvas.drawLine(x + cos(a) * w * 0.04f, tip + sin(a) * w * 0.04f, x + cos(a) * w * 0.17f, tip + sin(a) * w * 0.17f, line)
        }
        temple.pylons(canvas, w, base, h * 0.12f)
    }

    /** The sun sails across the sky from horizon to horizon as the battery fills. */
    private fun barque(canvas: Canvas, t: Float, full: Float) {
        val cx = w / 2f
        val horizon = h * 0.56f
        val rx = w * 0.4f
        val ry = h * 0.32f
        box.set(cx - rx, horizon - ry, cx + rx, horizon + ry)
        line.color = Egypt.SILVER
        line.alpha = 70
        line.strokeWidth = 1.5f * d
        canvas.drawArc(box, 180f, 180f, false, line)
        line.color = Egypt.ELECTRUM
        line.alpha = 255
        line.strokeWidth = 4f * d
        canvas.drawArc(box, 180f, 180f * full, false, line)
        val a = PI.toFloat() * (1f + full)
        val x = cx + cos(a) * rx
        val y = horizon + sin(a) * ry + sin(t * 2f) * 3f * d
        for (i in 0 until 16) {
            val ray = i * TWO_PI / 16f + t * 0.25f
            line.strokeWidth = 2f * d
            line.alpha = 170
            canvas.drawLine(x + cos(ray) * w * 0.075f, y + sin(ray) * w * 0.075f, x + cos(ray) * w * 0.115f, y + sin(ray) * w * 0.115f, line)
        }
        fill.color = Egypt.ELECTRUM
        fill.alpha = 255
        canvas.drawCircle(x, y, w * 0.062f, fill)
        line.color = Egypt.CARNELIAN
        line.strokeWidth = 3f * d
        canvas.drawCircle(x, y, w * 0.062f, line)
        temple.barque(canvas, x, y + w * 0.09f, w * 0.16f, d)
        line.color = Egypt.TURQUOISE
        for (row in 0 until 6) {
            line.alpha = 190 - row * 26
            line.strokeWidth = 2f * d
            var last = horizon + row * h * 0.018f
            var lastX = 0f
            for (i in 1..28) {
                val px = w * i / 28f
                val py = horizon + row * h * 0.018f + sin(i * 0.9f + t * 2.2f + row) * 4f * d
                canvas.drawLine(lastX, last, px, py, line)
                lastX = px
                last = py
            }
        }
    }

    /** The heart is heavy when empty; it grows as light as the feather when full. */
    private fun scales(canvas: Canvas, t: Float, full: Float) {
        val cx = w / 2f
        val pivot = h * 0.2f
        val arm = w * 0.33f
        val tilt = (1f - full) * 0.34f + sin(t * 1.3f) * 0.025f
        line.color = Egypt.ELECTRUM
        line.alpha = 255
        line.strokeWidth = 6f * d
        canvas.drawLine(cx, pivot, cx, h * 0.6f, line)
        canvas.drawLine(cx - w * 0.14f, h * 0.6f, cx + w * 0.14f, h * 0.6f, line)
        temple.glyph(canvas, Egypt.WEDJAT, cx, pivot - h * 0.065f, w * 0.2f, Egypt.FAIENCE)
        val dx = cos(tilt) * arm
        val dy = sin(tilt) * arm
        canvas.drawLine(cx - dx, pivot + dy, cx + dx, pivot - dy, line)
        for (side in -1..1 step 2) {
            val x = cx + side * dx
            val y = pivot - side * dy
            val pan = y + h * 0.18f
            line.strokeWidth = 1.5f * d
            canvas.drawLine(x, y, x - w * 0.11f, pan, line)
            canvas.drawLine(x, y, x + w * 0.11f, pan, line)
            box.set(x - w * 0.11f, pan - w * 0.07f, x + w * 0.11f, pan + w * 0.07f)
            fill.color = Egypt.TURQUOISE
            fill.alpha = 235
            canvas.drawArc(box, 0f, 180f, true, fill)
            // Heart jar on the left, the feather of truth on the right.
            temple.glyph(canvas, if (side < 0) "𓄣" else "𓆄", x, pan - w * 0.07f, w * 0.13f, if (side < 0) Egypt.CARNELIAN else Egypt.IVORY)
        }
        for (i in 0 until 10) {
            fill.color = if (i < (full * 10f).toInt()) Egypt.ELECTRUM else Egypt.LAPIS_LIGHT
            fill.alpha = 255
            canvas.drawCircle(cx + (i - 4.5f) * w * 0.065f, h * 0.645f, 5f * d, fill)
        }
    }

    /** The eye's six sacred parts return one by one, ringed by the charge. */
    private fun eye(canvas: Canvas, t: Float, full: Float) {
        val cx = w / 2f
        val cy = h * 0.34f
        val r = w * 0.38f
        moon.disk(canvas, cx, cy, r, t, 1f, 0.55f)
        val parts = (full * 6f)
        for (i in 0 until 6) {
            box.set(cx - r * 1.1f, cy - r * 1.1f, cx + r * 1.1f, cy + r * 1.1f)
            val on = (parts - i).coerceIn(0f, 1f)
            line.color = Egypt.LAPIS_LIGHT
            line.alpha = 255
            line.strokeWidth = 9f * d
            canvas.drawArc(box, -90f + i * 60f + 3f, 54f, false, line)
            line.color = if (i % 2 == 0) Egypt.ELECTRUM else Egypt.FAIENCE
            canvas.drawArc(box, -90f + i * 60f + 3f, 54f * on, false, line)
        }
        temple.glyph(canvas, Egypt.WEDJAT, cx, cy, r * 1.45f, Egypt.ELECTRUM, 0.2f)
        // The gold pours up into the eye from below.
        canvas.save()
        canvas.clipRect(0f, cy + r * 0.6f - r * 1.2f * full, w, cy + r)
        temple.glyph(canvas, Egypt.WEDJAT, cx, cy, r * 1.45f, Egypt.ELECTRUM, 0.85f + 0.15f * sin(t * 2.5f))
        canvas.restore()
    }
}
