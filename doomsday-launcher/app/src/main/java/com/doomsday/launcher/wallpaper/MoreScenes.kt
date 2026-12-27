package com.doomsday.launcher.wallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private const val TAU = (2.0 * PI).toFloat()
private const val GREEN = 0xFF00FF88.toInt()
private const val AQUA = 0xFF00E5FF.toInt()
private const val ORANGE = 0xFFFF7A2F.toInt()
private const val RED = 0xFFFF2D55.toInt()
private const val GOLD = 0xFFFFC857.toInt()
private const val VIOLET = 0xFF9D6BFF.toInt()
private const val ICE = 0xFFEFFFF8.toInt()
private const val STEEL = 0xFF4A5E58.toInt()

private fun alphaOf(tint: Int, alpha: Int) = (tint and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

internal class HexShieldScene : LayeredScene() {
    private val hex = Path()
    private var r = 0f
    private var cells = FloatArray(0)

    override fun prepare() {}

    override fun paintStill(canvas: Canvas) {
        r = w * 0.085f
        val list = ArrayList<Float>()
        var row = 0
        var y = 0f
        while (y < h + r) {
            var x = if (row % 2 == 0) 0f else r * 0.866f
            while (x < w + r) {
                list.add(x)
                list.add(y)
                x += r * 1.732f
            }
            y += r * 1.5f
            row++
        }
        cells = list.toFloatArray()
        hex.reset()
        for (i in 0 until 6) {
            val a = i * TAU / 6f + TAU / 12f
            val px = cos(a) * r * 0.93f
            val py = sin(a) * r * 0.93f
            if (i == 0) hex.moveTo(px, py) else hex.lineTo(px, py)
        }
        hex.close()
        line.color = GREEN
        line.alpha = 40
        line.strokeWidth = d
        for (i in cells.indices step 2) {
            canvas.save()
            canvas.translate(cells[i], cells[i + 1])
            canvas.drawPath(hex, line)
            canvas.restore()
        }
    }

    override fun animate(canvas: Canvas, t: Float) {
        val wave = (t * 0.35f) % 1.4f * h
        for (i in cells.indices step 2) {
            val distance = hypot(cells[i] - w / 2f, cells[i + 1] - h * 0.52f)
            val near = 1f - abs(distance - wave) / (r * 2.2f)
            val twinkle = sin(t * 1.3f + i * 12.9f) - 0.93f
            val lit = maxOf(near, twinkle * 12f)
            if (lit <= 0f) continue
            canvas.save()
            canvas.translate(cells[i], cells[i + 1])
            paint.color = alphaOf(GREEN, (lit * 70).toInt())
            canvas.drawPath(hex, paint)
            line.color = alphaOf(ICE, (lit * 220).toInt())
            line.strokeWidth = 1.5f * d
            canvas.drawPath(hex, line)
            canvas.restore()
        }
    }
}

internal class WarpScene : LayeredScene() {
    private val count = 260
    private val streaks = Array(3) { FloatArray(count / 3 * 4 + 4) }

    override fun paintStill(canvas: Canvas) {
        paint.shader = glow(w / 2f, h * 0.5f, w * 0.6f, 0x9000E5FF.toInt())
        paint.color = Color.WHITE
        canvas.drawCircle(w / 2f, h * 0.5f, w * 0.6f, paint)
        paint.shader = null
    }

    override fun animate(canvas: Canvas, t: Float) {
        val reach = h * 0.65f
        val per = count / 3
        for (i in 0 until per * 3) {
            val p = (noise(i) + t * (0.25f + noise(i + 7) * 0.45f)) % 1f
            val a = noise(i + 31) * TAU
            val head = reach * p * p + w * 0.03f
            val tail = head - reach * 0.16f * p * p
            val s = streaks[i % 3]
            val at = (i / 3) * 4
            s[at] = w / 2f + cos(a) * tail
            s[at + 1] = h * 0.5f + sin(a) * tail
            s[at + 2] = w / 2f + cos(a) * head
            s[at + 3] = h * 0.5f + sin(a) * head
        }
        val tints = intArrayOf(ICE, AQUA, VIOLET)
        for (i in 0 until 3) {
            line.color = tints[i]
            line.alpha = 210
            line.strokeWidth = (1f + i * 0.6f) * d
            canvas.drawLines(streaks[i], 0, per * 4, line)
        }
    }
}

internal class CircuitScene : LayeredScene() {
    private val traces = ArrayList<FloatArray>()

    override fun paintStill(canvas: Canvas) {
        traces.clear()
        val random = Random(404)
        val step = w / 14f
        repeat(46) {
            var x = (random.nextInt(15)) * step
            var y = random.nextInt((h / step).toInt() + 1) * step
            val points = FloatArray(10)
            val path = Path()
            path.moveTo(x, y)
            for (i in 0 until 5) {
                points[i * 2] = x
                points[i * 2 + 1] = y
                val length = (1 + random.nextInt(4)) * step * if (random.nextBoolean()) 1f else -1f
                if (i % 2 == 0) x += length else y += length
                if (i < 4) path.lineTo(x, y)
            }
            line.color = STEEL
            line.alpha = 130
            line.strokeWidth = 1.6f * d
            canvas.drawPath(path, line)
            paint.color = STEEL
            canvas.drawCircle(points[0], points[1], 3f * d, paint)
            canvas.drawCircle(points[8], points[9], 3f * d, paint)
            traces.add(points)
        }
    }

    override fun animate(canvas: Canvas, t: Float) {
        traces.forEachIndexed { index, p ->
            val at = ((t * (0.25f + noise(index) * 0.3f) + noise(index + 3)) % 1f) * 4f
            val tint = if (index % 4 == 0) AQUA else GREEN
            for (back in 0 until 5) {
                val pos = at - back * 0.09f
                if (pos < 0f) continue
                val i = pos.toInt().coerceAtMost(3)
                val f = pos - i
                val x = p[i * 2] + (p[i * 2 + 2] - p[i * 2]) * f
                val y = p[i * 2 + 1] + (p[i * 2 + 3] - p[i * 2 + 1]) * f
                paint.color = alphaOf(if (back == 0) ICE else tint, 255 - back * 48)
                canvas.drawCircle(x, y, (3.2f - back * 0.45f) * d, paint)
            }
        }
    }
}

internal class CrimsonScene : LayeredScene() {
    private val embers = Embers(90, 21)

    override fun paintStill(canvas: Canvas) {
        val cx = w / 2f
        val cy = h * 0.46f
        val r = w * 0.3f
        stars(canvas, 260, Random(8))
        paint.color = Color.WHITE
        paint.shader = glow(cx, cy, r * 2.4f, 0xD0FF2D55.toInt())
        canvas.drawCircle(cx, cy, r * 2.4f, paint)
        paint.shader = null
        val random = Random(9)
        repeat(380) {
            val a = random.nextFloat() * TAU
            val far = r * (1f + random.nextFloat() * random.nextFloat() * 0.8f)
            line.color = if (it % 7 == 0) GOLD else RED
            line.alpha = 30 + random.nextInt(130)
            line.strokeWidth = (0.6f + random.nextFloat() * 1.6f) * d
            canvas.drawLine(cx + cos(a) * r, cy + sin(a) * r, cx + cos(a + 0.12f) * far, cy + sin(a + 0.12f) * far, line)
        }
        paint.color = Color.BLACK
        canvas.drawCircle(cx, cy, r, paint)
        line.color = GOLD
        line.alpha = 255
        line.strokeWidth = 2.5f * d
        canvas.drawCircle(cx, cy, r, line)
    }

    override fun animate(canvas: Canvas, t: Float) {
        val r = w * 0.3f
        for (i in 0 until 3) {
            val p = (t * 0.25f + i / 3f) % 1f
            line.color = RED
            line.alpha = ((1f - p) * 140).toInt()
            line.strokeWidth = 2f * d
            canvas.drawCircle(w / 2f, h * 0.46f, r * (1f + p * 1.3f), line)
        }
        embers.draw(canvas, paint, t, w, h * 0.3f, h, d, GOLD)
    }
}

internal class AuroraScene : LayeredScene() {
    private val ribbon = Path()
    private val sheet = Array(3) { Paint(Paint.ANTI_ALIAS_FLAG) }

    override fun paintStill(canvas: Canvas) {
        stars(canvas, 420, Random(3))
        val hills = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.82f)
            val random = Random(5)
            for (i in 1..9) lineTo(w * i / 9f, h * (0.76f + random.nextFloat() * 0.1f))
            lineTo(w, h)
            close()
        }
        paint.color = 0xFF020B08.toInt()
        canvas.drawPath(hills, paint)
    }

    override fun prepare() {
        val tints = intArrayOf(GREEN, AQUA, VIOLET)
        for (i in 0 until 3) {
            sheet[i].shader = LinearGradient(
                0f, h * (0.14f + i * 0.09f), 0f, h * (0.56f + i * 0.09f),
                intArrayOf(Color.TRANSPARENT, alphaOf(tints[i], 120), Color.TRANSPARENT),
                floatArrayOf(0f, 0.72f, 1f), Shader.TileMode.CLAMP
            )
        }
    }

    override fun animate(canvas: Canvas, t: Float) {
        for (k in 0 until 3) {
            ribbon.reset()
            val base = h * (0.24f + k * 0.09f)
            fun wave(i: Int) = sin(i * 0.35f + t * (0.5f + k * 0.17f) + k * 2f) * h * 0.05f +
                sin(i * 0.13f - t * 0.3f) * h * 0.03f
            ribbon.moveTo(0f, base + wave(0) - h * 0.1f)
            for (i in 0..24) ribbon.lineTo(w * i / 24f, base + wave(i) - h * 0.1f)
            for (i in 24 downTo 0) ribbon.lineTo(w * i / 24f, base + wave(i) + h * 0.14f)
            ribbon.close()
            canvas.drawPath(ribbon, sheet[k])
        }
    }
}

internal class HorizonScene : LayeredScene() {
    override fun paintStill(canvas: Canvas) {
        stars(canvas, 220, Random(44))
        val cy = h * 0.55f
        val r = w * 0.32f
        paint.color = Color.WHITE
        paint.shader = LinearGradient(0f, cy - r, 0f, cy + r * 0.4f, GOLD, RED, Shader.TileMode.CLAMP)
        canvas.drawCircle(w / 2f, cy, r, paint)
        paint.shader = null
        paint.color = Color.BLACK
        for (i in 0 until 7) {
            val y = cy - r * 0.35f + i * r * 0.19f
            canvas.drawRect(w / 2f - r, y, w / 2f + r, y + (1f + i) * 1.3f * d, paint)
        }
        canvas.drawRect(0f, h * 0.6f, w, h, paint)
        line.color = VIOLET
        line.alpha = 220
        line.strokeWidth = 2f * d
        canvas.drawLine(0f, h * 0.6f, w, h * 0.6f, line)
    }

    override fun animate(canvas: Canvas, t: Float) {
        line.strokeWidth = 1.2f * d
        line.color = VIOLET
        line.alpha = 170
        for (i in -8..8) canvas.drawLine(w / 2f + i * w * 0.05f, h * 0.6f, w / 2f + i * w * 0.36f, h, line)
        for (i in 0 until 12) {
            val p = (i + (t * 0.8f) % 1f) / 12f
            line.alpha = (p * 230).toInt()
            val y = h * 0.6f + h * 0.4f * p * p
            canvas.drawLine(0f, y, w, y, line)
        }
    }
}

internal class MeteorScene : LayeredScene() {
    override fun paintStill(canvas: Canvas) {
        stars(canvas, 500, Random(61))
        paint.color = Color.WHITE
        paint.shader = glow(w * 0.5f, h * 1.08f, w * 1.1f, 0xB0FF7A2F.toInt())
        canvas.drawCircle(w * 0.5f, h * 1.08f, w * 1.1f, paint)
        paint.shader = null
    }

    override fun animate(canvas: Canvas, t: Float) {
        for (i in 0 until 16) {
            val p = (noise(i) + t * (0.18f + noise(i + 5) * 0.25f)) % 1f
            val x = noise(i + 11) * w * 1.6f - p * w * 0.7f
            val y = p * h * 1.2f - h * 0.1f
            val long = (50f + noise(i + 2) * 110f) * d
            val tint = if (i % 3 == 0) GREEN else ORANGE
            for (k in 0 until 6) {
                line.color = alphaOf(tint, 210 - k * 34)
                line.strokeWidth = (3.6f - k * 0.5f) * d
                val a = k / 6f * long
                val b = (k + 1) / 6f * long
                canvas.drawLine(x + a * 0.5f, y - a * 0.86f, x + b * 0.5f, y - b * 0.86f, line)
            }
            paint.color = ICE
            canvas.drawCircle(x, y, 2.4f * d, paint)
        }
    }
}

internal class GearScene : LayeredScene() {
    private val gears = Array(5) { Path() }
    private val places = arrayOf(
        floatArrayOf(0.5f, 0.52f, 0.36f, 18f),
        floatArrayOf(0.06f, 0.30f, 0.24f, -27f),
        floatArrayOf(0.95f, 0.26f, 0.20f, 33f),
        floatArrayOf(0.92f, 0.80f, 0.30f, -21f),
        floatArrayOf(0.08f, 0.78f, 0.22f, 29f)
    )

    override fun paintStill(canvas: Canvas) {
        paint.color = Color.WHITE
        paint.shader = glow(w / 2f, h * 0.52f, w * 0.8f, 0x70FFC857)
        canvas.drawCircle(w / 2f, h * 0.52f, w * 0.8f, paint)
        paint.shader = null
    }

    override fun prepare() {
        places.forEachIndexed { index, g ->
            val path = gears[index]
            path.reset()
            val r = w * g[2]
            val teeth = (g[2] * 90).toInt()
            for (i in 0 until teeth * 4) {
                val a = i * TAU / (teeth * 4)
                val far = if (i % 4 < 2) r else r * 0.9f
                if (i == 0) path.moveTo(cos(a) * far, sin(a) * far) else path.lineTo(cos(a) * far, sin(a) * far)
            }
            path.close()
            path.addCircle(0f, 0f, r * 0.68f, Path.Direction.CW)
            path.addCircle(0f, 0f, r * 0.14f, Path.Direction.CW)
            for (i in 0 until 6) {
                val a = i * TAU / 6f
                path.moveTo(cos(a) * r * 0.14f, sin(a) * r * 0.14f)
                path.lineTo(cos(a) * r * 0.68f, sin(a) * r * 0.68f)
            }
        }
    }

    override fun animate(canvas: Canvas, t: Float) {
        places.forEachIndexed { index, g ->
            canvas.save()
            canvas.translate(w * g[0], h * g[1])
            // Ticks like a clock rather than gliding.
            val step = t.toInt() + min(1f, (t % 1f) * 4f)
            canvas.rotate((step * g[3] * 0.5f + t * g[3] * 0.25f) % 360f)
            line.color = if (index == 0) GOLD else STEEL
            line.alpha = if (index == 0) 210 else 190
            line.strokeWidth = 1.8f * d
            canvas.drawPath(gears[index], line)
            canvas.restore()
        }
    }
}

internal class HelixScene : LayeredScene() {
    override fun paintStill(canvas: Canvas) = stars(canvas, 240, Random(71))

    override fun animate(canvas: Canvas, t: Float) {
        val rungs = 34
        for (i in 0 until rungs) {
            val y = h * i / (rungs - 1f)
            val a = i * 0.36f + t * 1.4f
            val x1 = w / 2f + cos(a) * w * 0.3f
            val x2 = w / 2f - cos(a) * w * 0.3f
            val depth = (sin(a) + 1f) / 2f
            line.color = alphaOf(STEEL, 150)
            line.strokeWidth = 1.5f * d
            canvas.drawLine(x1, y, x2, y, line)
            paint.color = alphaOf(GREEN, (80 + 175 * depth).toInt())
            canvas.drawCircle(x1, y, (3f + 6f * depth) * d, paint)
            paint.color = alphaOf(AQUA, (80 + 175 * (1f - depth)).toInt())
            canvas.drawCircle(x2, y, (3f + 6f * (1f - depth)) * d, paint)
        }
    }
}

internal class RadarScene : LayeredScene() {
    private val box = RectF()

    override fun paintStill(canvas: Canvas) {
        val cx = w / 2f
        val cy = h * 0.52f
        line.color = GREEN
        line.strokeWidth = d
        for (i in 1..6) {
            line.alpha = 90 - i * 8
            canvas.drawCircle(cx, cy, w * 0.11f * i, line)
        }
        line.alpha = 50
        for (i in 0 until 12) {
            val a = i * TAU / 12f
            canvas.drawLine(cx, cy, cx + cos(a) * w * 0.66f, cy + sin(a) * w * 0.66f, line)
        }
    }

    override fun animate(canvas: Canvas, t: Float) {
        val cx = w / 2f
        val cy = h * 0.52f
        val r = w * 0.66f
        box.set(cx - r, cy - r, cx + r, cy + r)
        val sweep = (t * 70f) % 360f
        for (i in 0 until 24) {
            paint.color = alphaOf(GREEN, 70 - i * 3)
            canvas.drawArc(box, sweep - i * 2.5f, 2.6f, true, paint)
        }
        for (i in 0 until 14) {
            val angle = noise(i) * 360f
            val far = (0.15f + noise(i + 20) * 0.8f) * r
            val age = ((sweep - angle + 360f) % 360f) / 360f
            val x = cx + cos(angle * TAU / 360f) * far
            val y = cy + sin(angle * TAU / 360f) * far
            val tint = if (i % 5 == 0) RED else ICE
            paint.color = alphaOf(tint, ((1f - age) * 255).toInt())
            canvas.drawCircle(x, y, 4f * d, paint)
            line.color = alphaOf(tint, ((1f - age) * 150).toInt())
            canvas.drawCircle(x, y, (6f + age * 26f) * d, line)
        }
    }
}

internal class PlasmaScene : LayeredScene() {
    private val orbs = Array(5) { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val tints = intArrayOf(GREEN, AQUA, VIOLET, RED, GOLD)

    override fun paintStill(canvas: Canvas) {}

    override fun prepare() {
        for (i in orbs.indices) {
            orbs[i].shader = RadialGradient(
                0f, 0f, w * 0.55f,
                intArrayOf(alphaOf(tints[i], 190), alphaOf(tints[i], 60), Color.TRANSPARENT),
                floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
            )
        }
    }

    override fun animate(canvas: Canvas, t: Float) {
        for (i in orbs.indices) {
            val x = w / 2f + sin(t * (0.21f + i * 0.05f) + i * 2.1f) * w * 0.42f
            val y = h / 2f + cos(t * (0.17f + i * 0.04f) + i * 1.3f) * h * 0.36f
            canvas.save()
            canvas.translate(x, y)
            canvas.drawCircle(0f, 0f, w * 0.55f, orbs[i])
            canvas.restore()
        }
    }
}

internal class CrystalScene : LayeredScene() {
    private val shard = Path()
    private val edge = Path()

    override fun paintStill(canvas: Canvas) {
        stars(canvas, 260, Random(91))
        paint.color = Color.WHITE
        paint.shader = glow(w / 2f, h * 0.9f, w * 0.9f, 0x9000E5FF.toInt())
        canvas.drawCircle(w / 2f, h * 0.9f, w * 0.9f, paint)
        paint.shader = null
    }

    override fun prepare() {
        shard.reset()
        shard.moveTo(0f, -1f)
        shard.lineTo(0.34f, -0.35f)
        shard.lineTo(0.24f, 0.7f)
        shard.lineTo(0f, 1f)
        shard.lineTo(-0.3f, 0.5f)
        shard.lineTo(-0.36f, -0.3f)
        shard.close()
        edge.reset()
        edge.moveTo(0f, -1f)
        edge.lineTo(0.04f, 0.05f)
        edge.lineTo(0f, 1f)
        edge.moveTo(-0.36f, -0.3f)
        edge.lineTo(0.04f, 0.05f)
        edge.lineTo(0.34f, -0.35f)
    }

    override fun animate(canvas: Canvas, t: Float) {
        for (i in 0 until 11) {
            val size = w * (0.05f + noise(i) * 0.13f)
            val x = noise(i + 3) * w
            val y = noise(i + 8) * h + sin(t * (0.3f + noise(i + 4) * 0.4f) + i) * h * 0.03f
            val tint = if (i % 3 == 0) GREEN else AQUA
            canvas.save()
            canvas.translate(x, y)
            canvas.rotate(sin(t * 0.25f + i) * 24f + noise(i + 6) * 40f - 20f)
            canvas.scale(size, size)
            paint.color = alphaOf(tint, 55)
            canvas.drawPath(shard, paint)
            line.color = alphaOf(ICE, (130 + 110 * sin(t + i * 1.7f)).toInt())
            line.strokeWidth = 1.4f * d / size
            canvas.drawPath(shard, line)
            line.color = alphaOf(tint, 180)
            canvas.drawPath(edge, line)
            canvas.restore()
        }
    }
}

internal class GyroScene : LayeredScene() {
    private val box = RectF()

    override fun paintStill(canvas: Canvas) {
        stars(canvas, 260, Random(101))
        paint.color = Color.WHITE
        paint.shader = glow(w / 2f, h * 0.52f, w * 0.34f, 0xE0FFC857.toInt())
        canvas.drawCircle(w / 2f, h * 0.52f, w * 0.34f, paint)
        paint.shader = null
    }

    override fun animate(canvas: Canvas, t: Float) {
        val cx = w / 2f
        val cy = h * 0.52f
        for (i in 0 until 6) {
            val r = w * (0.17f + i * 0.055f)
            val flat = r * (0.12f + 0.88f * abs(sin(t * (0.35f + i * 0.09f) + i)))
            canvas.save()
            canvas.rotate(i * 30f + t * (if (i % 2 == 0) 14f else -18f), cx, cy)
            box.set(cx - r, cy - flat, cx + r, cy + flat)
            line.color = if (i % 2 == 0) GOLD else ICE
            line.alpha = 200 - i * 18
            line.strokeWidth = (3f - i * 0.3f) * d
            canvas.drawOval(box, line)
            paint.color = ICE
            val a = t * (1.2f + i * 0.2f)
            canvas.drawCircle(cx + cos(a) * r, cy + sin(a) * flat, 3f * d, paint)
            canvas.restore()
        }
        paint.color = ICE
        canvas.drawCircle(cx, cy, w * 0.025f * (1f + 0.2f * sin(t * 3f)), paint)
    }
}

internal class WebScene : LayeredScene() {
    private val count = 54
    private val xs = FloatArray(count)
    private val ys = FloatArray(count)

    override fun paintStill(canvas: Canvas) = stars(canvas, 160, Random(111))

    override fun animate(canvas: Canvas, t: Float) {
        for (i in 0 until count) {
            xs[i] = noise(i) * w + sin(t * (0.1f + noise(i + 1) * 0.3f) + i) * w * 0.09f
            ys[i] = noise(i + 2) * h + cos(t * (0.1f + noise(i + 3) * 0.3f) + i) * w * 0.09f
        }
        val reach = w * 0.27f
        line.strokeWidth = d
        for (i in 0 until count) {
            for (j in i + 1 until count) {
                val dx = xs[i] - xs[j]
                val dy = ys[i] - ys[j]
                val square = dx * dx + dy * dy
                if (square < reach * reach) {
                    line.color = alphaOf(AQUA, ((1f - square / (reach * reach)) * 170).toInt())
                    canvas.drawLine(xs[i], ys[i], xs[j], ys[j], line)
                }
            }
        }
        paint.color = ICE
        for (i in 0 until count) canvas.drawCircle(xs[i], ys[i], (1.6f + i % 3) * d, paint)
    }
}

internal class MoltenScene : LayeredScene() {
    private val cracks = Path()
    private val embers = Embers(80, 121)

    override fun paintStill(canvas: Canvas) {
        cracks.reset()
        val random = Random(131)
        repeat(26) {
            var x = random.nextFloat() * w
            var y = h * (0.25f + random.nextFloat() * 0.75f)
            cracks.moveTo(x, y)
            repeat(7) {
                x += (random.nextFloat() - 0.5f) * w * 0.2f
                y += (random.nextFloat() - 0.35f) * h * 0.05f
                cracks.lineTo(x, y)
            }
        }
        paint.color = Color.WHITE
        paint.shader = LinearGradient(0f, 0f, 0f, h, Color.BLACK, 0xFF2A0A02.toInt(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
    }

    override fun animate(canvas: Canvas, t: Float) {
        val heat = 0.5f + 0.5f * sin(t * 1.6f)
        line.color = alphaOf(RED, (40 + 45 * heat).toInt())
        line.strokeWidth = 11f * d
        canvas.drawPath(cracks, line)
        line.color = alphaOf(ORANGE, (170 + 80 * heat).toInt())
        line.strokeWidth = 3f * d
        canvas.drawPath(cracks, line)
        line.color = alphaOf(GOLD, (90 + 160 * (1f - heat)).toInt())
        line.strokeWidth = d
        canvas.drawPath(cracks, line)
        embers.draw(canvas, paint, t, w, h * 0.15f, h, d, ORANGE)
    }
}
