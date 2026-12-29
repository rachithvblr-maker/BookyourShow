package com.doomsday.launcher.ui

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import kotlin.random.Random

/** Mineral pigments of a painted temple. */
object Egypt {
    const val LAPIS = 0xFF13346E.toInt()
    const val LAPIS_LIGHT = 0xFF1D4C9A.toInt()
    const val BASALT = 0xFF0B0D12.toInt()
    const val TURQUOISE = 0xFF1CA9A0.toInt()
    const val FAIENCE = 0xFF4DD0C7.toInt()
    const val CARNELIAN = 0xFFA83A28.toInt()
    const val ELECTRUM = 0xFFD9B451.toInt()
    const val IVORY = 0xFFE8DDC2.toInt()
    const val SILVER = 0xFFDCEAF7.toInt()

    const val WEDJAT = "𓂀"
    const val SCARAB = "𓆣"
    /** Ankh, wedja, seneb: "life, prosperity, health". */
    const val BLESSING = "𓋹𓍑𓋴"
}

/** Carved temple pieces drawn with paints and paths that are made once. */
class TempleArt {
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sign = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val box = RectF()
    private val path = Path()
    private var grain: Paint? = null

    /** A hieroglyph centred on the point. */
    fun glyph(canvas: Canvas, text: String, x: Float, y: Float, size: Float, color: Int, alpha: Float = 1f) {
        sign.typeface = canvasFace()
        sign.textSize = size
        sign.color = color
        sign.alpha = (alpha * 255f).toInt().coerceIn(0, 255)
        canvas.drawText(text, x, y + size * 0.34f, sign)
    }

    /** The royal name ring: electrum rope, turquoise inlay line and carnelian ties at both ends. */
    fun cartouche(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, unit: Float, alpha: Float = 1f) {
        val a = (alpha * 255f).toInt().coerceIn(0, 255)
        val round = minOf(right - left, bottom - top) / 2f
        box.set(left, top, right, bottom)
        line.color = Egypt.ELECTRUM
        line.alpha = a
        line.strokeWidth = unit * 2.4f
        canvas.drawRoundRect(box, round, round, line)
        box.inset(unit * 4f, unit * 4f)
        line.color = Egypt.TURQUOISE
        line.alpha = a
        line.strokeWidth = unit * 1.2f
        canvas.drawRoundRect(box, round, round, line)
        line.color = Egypt.CARNELIAN
        line.alpha = a
        line.strokeWidth = unit * 4f
        val half = (bottom - top) * 0.34f
        val middle = (top + bottom) / 2f
        canvas.drawLine(left - unit * 3f, middle - half, left - unit * 3f, middle + half, line)
        canvas.drawLine(right + unit * 3f, middle - half, right + unit * 3f, middle + half, line)
    }

    /** Two tapered gateway towers with their cornices, standing on [base]. */
    fun pylons(canvas: Canvas, width: Float, base: Float, height: Float, alpha: Float = 1f) {
        for (side in 0..1) {
            val outer = if (side == 0) 0f else width
            val way = if (side == 0) 1f else -1f
            path.reset()
            path.moveTo(outer, base)
            path.lineTo(outer + way * width * 0.34f, base)
            path.lineTo(outer + way * width * 0.27f, base - height)
            path.lineTo(outer, base - height)
            path.close()
            fill.color = Egypt.BASALT
            fill.alpha = (alpha * 235f).toInt()
            canvas.drawPath(path, fill)
            line.color = Egypt.ELECTRUM
            line.alpha = (alpha * 110f).toInt()
            line.strokeWidth = width * 0.004f
            canvas.drawPath(path, line)
            // Cornice and two painted bands.
            canvas.drawLine(outer, base - height - height * 0.06f, outer + way * width * 0.295f, base - height - height * 0.06f, line)
            line.color = Egypt.TURQUOISE
            line.alpha = (alpha * 120f).toInt()
            canvas.drawLine(outer, base - height * 0.88f, outer + way * width * 0.277f, base - height * 0.88f, line)
            line.color = Egypt.CARNELIAN
            line.alpha = (alpha * 150f).toInt()
            canvas.drawLine(outer, base - height * 0.83f, outer + way * width * 0.281f, base - height * 0.83f, line)
        }
        fill.color = Egypt.BASALT
        fill.alpha = (alpha * 235f).toInt()
        canvas.drawRect(0f, base, width, base + height, fill)
    }

    /** Faint fluted papyrus columns down both margins. */
    fun columns(canvas: Canvas, width: Float, top: Float, bottom: Float, unit: Float, alpha: Float = 0.2f) {
        for (side in 0..1) {
            val x = if (side == 0) unit * 9f else width - unit * 9f
            line.color = Egypt.ELECTRUM
            line.alpha = (alpha * 255f).toInt()
            line.strokeWidth = unit
            for (flute in -2..2) canvas.drawLine(x + flute * unit * 2.6f, top, x + flute * unit * 2.2f, bottom, line)
            // Open papyrus head and binding cords.
            path.reset()
            path.moveTo(x - unit * 5.2f, top)
            path.quadTo(x - unit * 6f, top - unit * 12f, x - unit * 11f, top - unit * 20f)
            path.quadTo(x, top - unit * 27f, x + unit * 11f, top - unit * 20f)
            path.quadTo(x + unit * 6f, top - unit * 12f, x + unit * 5.2f, top)
            canvas.drawPath(path, line)
            line.color = Egypt.TURQUOISE
            line.alpha = (alpha * 255f).toInt()
            for (i in 0 until 3) {
                canvas.drawLine(x - unit * 6f, top + i * unit * 4f, x + unit * 6f, top + i * unit * 4f, line)
            }
        }
    }

    /** The solar barque: a long hull with both ends curling up. */
    fun barque(canvas: Canvas, x: Float, y: Float, half: Float, unit: Float, alpha: Float = 1f) {
        path.reset()
        path.moveTo(x - half * 0.92f, y - half * 0.34f)
        path.cubicTo(x - half * 1.12f, y - half * 0.2f, x - half * 0.96f, y - half * 0.02f, x - half * 0.82f, y)
        path.cubicTo(x - half * 0.4f, y + half * 0.2f, x + half * 0.4f, y + half * 0.2f, x + half * 0.82f, y)
        path.cubicTo(x + half * 0.96f, y - half * 0.02f, x + half * 1.12f, y - half * 0.2f, x + half * 0.92f, y - half * 0.34f)
        line.color = Egypt.ELECTRUM
        line.alpha = (alpha * 220f).toInt()
        line.strokeWidth = unit * 3f
        canvas.drawPath(path, line)
        canvas.save()
        canvas.translate(0f, unit * 6f)
        line.color = Egypt.TURQUOISE
        line.alpha = (alpha * 160f).toInt()
        line.strokeWidth = unit * 1.4f
        canvas.drawPath(path, line)
        canvas.restore()
    }

    /** A ring of lotus petals. */
    fun lotusRing(canvas: Canvas, x: Float, y: Float, radius: Float, count: Int, unit: Float, alpha: Float = 1f) {
        path.reset()
        val length = radius * 0.07f
        path.moveTo(0f, -radius)
        path.quadTo(length * 0.55f, -radius - length * 0.55f, 0f, -radius - length)
        path.quadTo(-length * 0.55f, -radius - length * 0.55f, 0f, -radius)
        line.strokeWidth = unit
        canvas.save()
        canvas.translate(x, y)
        for (i in 0 until count) {
            line.color = if (i % 2 == 0) Egypt.ELECTRUM else Egypt.TURQUOISE
            line.alpha = (alpha * 180f).toInt()
            canvas.drawPath(path, line)
            canvas.rotate(360f / count)
        }
        canvas.restore()
    }

    /** Fine stone speckle. The tile is built once and repeated. */
    fun stone(canvas: Canvas, width: Float, height: Float) {
        val paint = grain ?: Paint().also {
            val size = 160
            val random = Random(5)
            val pixels = IntArray(size * size) {
                val roll = random.nextInt(100)
                when {
                    roll < 5 -> 0x14E8DDC2
                    roll < 12 -> 0x30000000
                    else -> 0
                }
            }
            val tile = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
            it.shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            grain = it
        }
        canvas.drawRect(0f, 0f, width, height, paint)
    }
}
