package com.doomsday.launcher.wallpaper

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val TAU = (2.0 * PI).toFloat()

/**
 * The still lock screen picture: a burning eclipse over a broken city, with the sky split open.
 * The top third stays dark for the clock. Drawn once, so effects can be heavy.
 */
fun drawLockArt(canvas: Canvas, width: Float, height: Float, density: Float) {
    val random = Random(616)
    val cx = width / 2f
    val cy = height * 0.53f
    val r = width * 0.27f
    val horizon = height * 0.76f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Sky.
    paint.shader = LinearGradient(
        0f, 0f, 0f, horizon,
        intArrayOf(0xFF000000.toInt(), 0xFF02100C.toInt(), 0xFF0A3B2A.toInt()),
        floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, 0f, width, horizon, paint)
    paint.shader = null

    // Stars.
    repeat(420) {
        paint.color = Color.argb(30 + random.nextInt(170), 200, 255, 235)
        canvas.drawCircle(
            random.nextFloat() * width, random.nextFloat() * horizon,
            (0.3f + random.nextFloat() * random.nextFloat() * 1.6f) * density, paint
        )
    }

    // Glow around the eclipse.
    paint.color = Color.WHITE
    paint.shader = RadialGradient(
        cx, cy, r * 2.6f,
        intArrayOf(0xE000FF88.toInt(), 0x7000C97A, 0x2000E5FF, Color.TRANSPARENT),
        floatArrayOf(0.34f, 0.47f, 0.7f, 1f), Shader.TileMode.CLAMP
    )
    canvas.drawCircle(cx, cy, r * 2.6f, paint)
    paint.shader = null

    // Flames leaping off the rim.
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    repeat(520) {
        val angle = random.nextFloat() * TAU
        val length = r * (0.04f + random.nextFloat() * random.nextFloat() * 0.75f)
        val bend = angle + (random.nextFloat() - 0.5f) * 0.5f
        line.color = if (random.nextInt(6) == 0) 0xFF9FF8FF.toInt() else 0xFF00FF88.toInt()
        line.alpha = 30 + random.nextInt(120)
        line.strokeWidth = (0.6f + random.nextFloat() * 1.4f) * density
        canvas.drawLine(
            cx + cos(angle) * r, cy + sin(angle) * r,
            cx + cos(bend) * (r + length), cy + sin(bend) * (r + length), line
        )
    }

    // The dead sun and its white-hot edge.
    paint.color = Color.BLACK
    canvas.drawCircle(cx, cy, r, paint)
    line.color = 0xFF00FF88.toInt()
    line.alpha = 255
    line.strokeWidth = 7f * density
    line.maskFilter = BlurMaskFilter(9f * density, BlurMaskFilter.Blur.NORMAL)
    canvas.drawCircle(cx, cy, r, line)
    line.maskFilter = null
    line.color = 0xFFEFFFF8.toInt()
    line.strokeWidth = 1.8f * density
    canvas.drawCircle(cx, cy, r, line)

    // The rift: forked cracks tearing down from the top into the eclipse.
    fun crack(x0: Float, y0: Float, x1: Float, y1: Float, weight: Float, forks: Int) {
        val path = Path().apply { moveTo(x0, y0) }
        var x = x0
        var y = y0
        val steps = 11
        for (i in 1..steps) {
            val f = i / steps.toFloat()
            val jitter = if (i == steps) 0f else width * 0.045f * weight
            x = x0 + (x1 - x0) * f + (random.nextFloat() - 0.5f) * jitter
            y = y0 + (y1 - y0) * f + (random.nextFloat() - 0.5f) * jitter * 0.5f
            path.lineTo(x, y)
            if (forks > 0 && i % 4 == 2) {
                val side = if (random.nextBoolean()) 1f else -1f
                crack(
                    x, y,
                    x + side * width * (0.1f + random.nextFloat() * 0.18f),
                    y + height * (0.03f + random.nextFloat() * 0.08f),
                    weight * 0.55f, forks - 1
                )
            }
        }
        line.color = 0xFF00FF88.toInt()
        line.alpha = 170
        line.strokeWidth = 7f * density * weight
        line.maskFilter = BlurMaskFilter(8f * density, BlurMaskFilter.Blur.NORMAL)
        canvas.drawPath(path, line)
        line.maskFilter = null
        line.color = 0xFFEFFFF8.toInt()
        line.alpha = 235
        line.strokeWidth = 1.6f * density * weight
        canvas.drawPath(path, line)
    }
    crack(width * 0.93f, -10f, cx + r * 0.62f, cy - r * 0.78f, 1f, 2)
    crack(width * 0.02f, height * 0.30f, cx - r * 0.98f, cy - r * 0.2f, 0.7f, 1)

    // Floating shards of rock, lit from the eclipse side.
    repeat(46) {
        val x = random.nextFloat() * width
        val y = height * (0.36f + random.nextFloat() * 0.38f)
        val size = (3f + random.nextFloat() * random.nextFloat() * 22f) * density
        val spin = random.nextFloat() * TAU
        val path = Path()
        for (i in 0 until 5) {
            val a = spin + i * TAU / 5f
            val d = size * (0.35f + random.nextFloat() * 0.65f)
            val px = x + cos(a) * d
            val py = y + sin(a) * d
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        paint.color = 0xFF030807.toInt()
        canvas.drawPath(path, paint)
        line.color = 0xFF00FF88.toInt()
        line.alpha = 110
        line.strokeWidth = 0.9f * density
        canvas.drawPath(path, line)
    }

    // Ruined city: a hazy far row, then a black near row.
    fun skyline(tone: Int, rise: Float, windows: Boolean) {
        var x = -10f
        while (x < width) {
            val w = width * (0.045f + random.nextFloat() * 0.08f)
            val middle = kotlin.math.abs(x + w / 2f - cx) < r * 0.8f
            val tall = height * rise * (0.25f + random.nextFloat() * 0.75f) * (if (middle) 0.55f else 1f)
            val top = horizon - tall
            val roof = Path().apply {
                moveTo(x, horizon)
                lineTo(x, top + random.nextFloat() * tall * 0.2f)
                lineTo(x + w * 0.35f, top)
                lineTo(x + w * 0.55f, top + random.nextFloat() * tall * 0.25f)
                lineTo(x + w, top + random.nextFloat() * tall * 0.12f)
                lineTo(x + w, horizon)
                close()
            }
            paint.color = tone
            canvas.drawPath(roof, paint)
            if (windows) {
                repeat(7) {
                    paint.color = Color.argb(60 + random.nextInt(160), 0, 255, 136)
                    val wx = x + random.nextFloat() * w * 0.85f
                    val wy = top + tall * (0.3f + random.nextFloat() * 0.65f)
                    canvas.drawRect(wx, wy, wx + 1.6f * density, wy + 2.6f * density, paint)
                }
            }
            x += w * 0.92f
        }
    }
    skyline(0xFF07261C.toInt(), 0.13f, false)
    skyline(0xFF010504.toInt(), 0.09f, true)

    // Flooded ground mirroring the light.
    paint.color = Color.BLACK
    canvas.drawRect(0f, horizon, width, height, paint)
    line.strokeCap = Paint.Cap.ROUND
    repeat(260) {
        val depth = random.nextFloat()
        val y = horizon + (height - horizon) * depth * depth
        val spread = r * (0.35f + depth * 1.3f)
        val x = cx + (random.nextFloat() - 0.5f) * 2f * spread
        val half = (3f + random.nextFloat() * 26f) * density
        line.color = 0xFF00FF88.toInt()
        line.alpha = ((1f - depth) * (40 + random.nextInt(170))).toInt()
        line.strokeWidth = (0.7f + random.nextFloat()) * density
        canvas.drawLine(x - half, y, x + half, y, line)
    }

    // Embers.
    repeat(150) {
        val x = random.nextFloat() * width
        val y = height * (0.4f + random.nextFloat() * 0.58f)
        val size = (0.5f + random.nextFloat() * 1.5f) * density
        paint.color = Color.argb(40, 0, 255, 136)
        canvas.drawCircle(x, y, size * 3f, paint)
        paint.color = Color.argb(90 + random.nextInt(160), 190, 255, 220)
        canvas.drawCircle(x, y, size, paint)
    }
}
