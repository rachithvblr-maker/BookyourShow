package com.doomsday.launcher.wallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val TAU = (2.0 * PI).toFloat()
private const val GREEN = 0xFF00FF88.toInt()
private const val AQUA = 0xFF00E5FF.toInt()
private const val ORANGE = 0xFFFF8A2A.toInt()
private const val PINK = 0xFFFF2D95.toInt()
private const val ICE = 0xFFEFFFF8.toInt()

private fun a(tint: Int, alpha: Int) = (tint and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

internal class BlackHoleScene : LayeredScene() {
    private var disk: Bitmap? = null
    private val matrix = Matrix()
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val box = RectF()

    override fun paintStill(canvas: Canvas) = stars(canvas, 650, Random(301))

    override fun prepare() {
        val size = (w * 1.35f).toInt()
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val c = size / 2f
        val random = Random(33)
        repeat(1500) {
            val far = 0.3f + random.nextFloat() * random.nextFloat() * 0.68f
            val heat = (far - 0.3f) / 0.68f
            line.color = when {
                heat < 0.14f -> ICE
                heat < 0.45f -> 0xFFFFD27A.toInt()
                else -> ORANGE
            }
            line.alpha = ((1f - heat) * (70 + random.nextInt(180))).toInt()
            line.strokeWidth = (0.6f + random.nextFloat() * 2.6f) * d
            box.set(c - c * far, c - c * far, c + c * far, c + c * far)
            canvas.drawArc(box, random.nextFloat() * 360f, 8f + random.nextFloat() * 50f, false, line)
        }
        disk = bitmap
    }

    private fun disk(canvas: Canvas, t: Float, cx: Float, cy: Float) {
        val image = disk ?: return
        val half = image.width / 2f
        matrix.reset()
        matrix.postTranslate(-half, -half)
        matrix.postRotate((t * 40f) % 360f)
        matrix.postScale(1f, 0.24f)
        matrix.postRotate(-12f)
        matrix.postTranslate(cx, cy)
        canvas.drawBitmap(image, matrix, smooth)
    }

    override fun animate(canvas: Canvas, t: Float) {
        val cx = w / 2f
        val cy = h * 0.48f
        val r = w * 0.19f
        disk(canvas, t, cx, cy)
        // Light bent over and under the hole.
        for (i in 0 until 12) {
            val ring = r * (1.06f + i * 0.045f)
            box.set(cx - ring, cy - ring, cx + ring, cy + ring)
            line.color = if (i < 3) ICE else ORANGE
            line.alpha = 220 - i * 17
            line.strokeWidth = 3f * d
            canvas.drawArc(box, 185f + sin(t * 2f + i) * 4f, 170f, false, line)
            if (i < 5) canvas.drawArc(box, 20f, 140f, false, line)
        }
        paint.color = Color.BLACK
        canvas.drawCircle(cx, cy, r, paint)
        line.color = ICE
        line.alpha = 255
        line.strokeWidth = 1.6f * d
        canvas.drawCircle(cx, cy, r, line)
        // The near side of the disk passes in front.
        canvas.save()
        canvas.rotate(-12f, cx, cy)
        canvas.clipRect(0f, cy, w, h)
        canvas.rotate(12f, cx, cy)
        disk(canvas, t, cx, cy)
        canvas.restore()
    }
}

internal class WormholeScene : LayeredScene() {
    private val ring = Path()

    override fun paintStill(canvas: Canvas) {}

    override fun animate(canvas: Canvas, t: Float) {
        val rings = 26
        val flow = (t * 2.2f) % 1f
        for (i in rings - 1 downTo 0) {
            val z = (i + 1f - flow) / rings
            val depth = z * z
            val radius = w * 0.06f / (depth + 0.045f)
            val number = i + (t * 2.2f).toInt()
            // The tunnel bends as it recedes.
            val cx = w / 2f + sin(t * 0.7f + z * 3f) * w * 0.22f * z
            val cy = h * 0.48f + cos(t * 0.5f + z * 4f) * h * 0.08f * z
            ring.reset()
            val sides = 8
            for (s in 0 until sides) {
                val angle = s * TAU / sides + number * 0.12f + t * 0.25f
                val x = cx + cos(angle) * radius
                val y = cy + sin(angle) * radius
                if (s == 0) ring.moveTo(x, y) else ring.lineTo(x, y)
            }
            ring.close()
            val tint = when (number % 3) {
                0 -> AQUA
                1 -> 0xFF5A6BFF.toInt()
                else -> PINK
            }
            line.color = a(tint, ((1f - z) * 120).toInt())
            line.strokeWidth = (10f - 8f * z) * d
            canvas.drawPath(ring, line)
            line.color = a(ICE, ((1f - z) * 210).toInt())
            line.strokeWidth = 1.3f * d
            canvas.drawPath(ring, line)
        }
        for (i in 0 until 90) {
            val p = (noise(i) + t * (0.3f + noise(i + 5) * 0.6f)) % 1f
            val angle = noise(i + 9) * TAU + p
            val near = p * p * h * 0.6f
            val far = near * 1.18f + 4f * d
            line.color = a(ICE, (p * 255).toInt())
            line.strokeWidth = 1.5f * d
            canvas.drawLine(w / 2f + cos(angle) * near, h * 0.48f + sin(angle) * near, w / 2f + cos(angle) * far, h * 0.48f + sin(angle) * far, line)
        }
    }
}

internal class HoloGlobeScene : LayeredScene() {
    private val beam = Paint()
    private val box = RectF()

    override fun paintStill(canvas: Canvas) {
        line.color = a(AQUA, 26)
        line.strokeWidth = d
        var y = 0f
        while (y < h) {
            canvas.drawLine(0f, y, w, y, line)
            y += 6f * d
        }
    }

    override fun prepare() {
        beam.shader = LinearGradient(0f, h * 0.45f, 0f, h * 0.82f, Color.TRANSPARENT, a(AQUA, 110), Shader.TileMode.CLAMP)
    }

    override fun animate(canvas: Canvas, t: Float) {
        val cx = w / 2f
        val cy = h * 0.45f
        val r = w * 0.34f
        val cone = Path().apply {
            moveTo(cx - w * 0.08f, h * 0.82f)
            lineTo(cx - r, cy)
            lineTo(cx + r, cy)
            lineTo(cx + w * 0.08f, h * 0.82f)
            close()
        }
        canvas.drawPath(cone, beam)
        for (i in 0 until 4) {
            val rx = w * (0.1f + i * 0.09f)
            box.set(cx - rx, h * 0.82f - rx * 0.22f, cx + rx, h * 0.82f + rx * 0.22f)
            line.color = a(AQUA, 220 - i * 45)
            line.strokeWidth = 2f * d
            canvas.drawArc(box, t * (50f - i * 24f), 300f - i * 30f, false, line)
        }
        // Dots on a turning sphere; the far side is fainter.
        val spin = t * 0.45f
        for (lat in 1 until 18) {
            val phi = lat * PI.toFloat() / 18f
            val ringR = sin(phi)
            val count = (ringR * 46).toInt() + 4
            for (i in 0 until count) {
                val theta = i * TAU / count + spin
                val x = ringR * cos(theta)
                val z = ringR * sin(theta)
                val y = cos(phi)
                val land = sin(theta * 0f + (i * TAU / count) * 3f + phi * 4f) + sin((i * TAU / count) * 5f - phi * 7f)
                val tint = if (land > 0.4f) GREEN else AQUA
                val alpha = if (z > 0) 250 else 60
                paint.color = a(tint, if (land > 0.4f) alpha else alpha / 2)
                canvas.drawCircle(cx + x * r, cy - y * r, (if (land > 0.4f) 2.4f else 1.3f) * d * (1f + z * 0.3f), paint)
            }
        }
        for (i in 0 until 3) {
            canvas.save()
            canvas.rotate(-24f + i * 34f, cx, cy)
            box.set(cx - r * 1.35f, cy - r * 0.34f, cx + r * 1.35f, cy + r * 0.34f)
            line.color = a(ICE, 70)
            line.strokeWidth = d
            canvas.drawOval(box, line)
            val angle = t * (0.9f + i * 0.35f) + i * 2f
            paint.color = ICE
            canvas.drawCircle(cx + cos(angle) * r * 1.35f, cy + sin(angle) * r * 0.34f, 4f * d, paint)
            canvas.restore()
        }
        val scan = cy - r + (t * 0.35f % 1f) * 2f * r
        line.color = a(ICE, 170)
        line.strokeWidth = 1.5f * d
        val half = sqrt((r * r - (scan - cy) * (scan - cy)).coerceAtLeast(0f))
        canvas.drawLine(cx - half, scan, cx + half, scan, line)
    }
}

internal class MegacityScene : LayeredScene() {
    private val light = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun paintStill(canvas: Canvas) {
        paint.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(0xFF02030A.toInt(), 0xFF1A0833.toInt(), 0xFF4A0E45.toInt()), floatArrayOf(0f, 0.55f, 0.85f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        val random = Random(505)
        stars(canvas, 160, random)
        paint.color = Color.WHITE
        paint.shader = glow(w * 0.74f, h * 0.2f, w * 0.3f, a(PINK, 180))
        canvas.drawCircle(w * 0.74f, h * 0.2f, w * 0.3f, paint)
        paint.shader = null
        paint.color = 0xFFFFC2E0.toInt()
        canvas.drawCircle(w * 0.74f, h * 0.2f, w * 0.11f, paint)
        val tones = intArrayOf(0xFF2A1450.toInt(), 0xFF160A30.toInt(), 0xFF05030F.toInt())
        for (layer in 0 until 3) {
            var x = -w * 0.05f
            while (x < w) {
                val wide = w * (0.08f + random.nextFloat() * 0.13f)
                val top = h * (0.4f + layer * 0.13f + random.nextFloat() * 0.2f)
                paint.color = tones[layer]
                canvas.drawRect(x, top, x + wide, h, paint)
                if (random.nextBoolean()) canvas.drawRect(x + wide * 0.45f, top - h * 0.04f, x + wide * 0.52f, top, paint)
                val tint = if (random.nextBoolean()) AQUA else PINK
                var wy = top + 8f * d
                while (wy < h) {
                    var wx = x + 4f * d
                    while (wx < x + wide - 5f * d) {
                        if (random.nextInt(4) == 0) {
                            paint.color = a(if (random.nextInt(6) == 0) 0xFFFFD27A.toInt() else tint, 90 + layer * 70)
                            canvas.drawRect(wx, wy, wx + 3f * d, wy + 4f * d, paint)
                        }
                        wx += 8f * d
                    }
                    wy += 11f * d
                }
                line.color = a(tint, 190)
                line.strokeWidth = 1.5f * d
                canvas.drawLine(x, top, x + wide, top, line)
                x += wide * 1.04f
            }
        }
    }

    override fun animate(canvas: Canvas, t: Float) {
        // Searchlights sweeping the clouds.
        for (i in 0 until 2) {
            val foot = w * (0.25f + i * 0.5f)
            val angle = -PI.toFloat() / 2f + sin(t * (0.4f + i * 0.13f) + i * 3f) * 0.6f
            val cone = Path().apply {
                moveTo(foot, h * 0.75f)
                lineTo(foot + cos(angle - 0.06f) * h * 0.7f, h * 0.75f + sin(angle - 0.06f) * h * 0.7f)
                lineTo(foot + cos(angle + 0.06f) * h * 0.7f, h * 0.75f + sin(angle + 0.06f) * h * 0.7f)
                close()
            }
            light.color = a(AQUA, 28)
            canvas.drawPath(cone, light)
        }
        // Flying traffic.
        for (i in 0 until 18) {
            val way = if (i % 2 == 0) 1f else -1f
            val p = (noise(i) + t * (0.06f + noise(i + 3) * 0.16f)) % 1f
            val x = if (way > 0) p * w * 1.4f - w * 0.2f else w * 1.2f - p * w * 1.4f
            val y = h * (0.28f + noise(i + 8) * 0.5f) + sin(t + i) * 3f * d
            val tint = if (way > 0) AQUA else PINK
            line.color = a(tint, 90)
            line.strokeWidth = 2f * d
            canvas.drawLine(x, y, x - way * 46f * d, y, line)
            paint.color = ICE
            canvas.drawCircle(x, y, 2.6f * d, paint)
        }
        line.color = a(0xFF9FD8FF.toInt(), 60)
        line.strokeWidth = d
        for (i in 0 until 80) {
            val p = (noise(i + 60) + t * 0.9f) % 1f
            val x = noise(i + 90) * w
            canvas.drawLine(x, p * h, x - 3f * d, p * h + 16f * d, line)
        }
    }
}

internal class ThrusterScene : LayeredScene() {
    private val flame = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun paintStill(canvas: Canvas) {
        stars(canvas, 300, Random(606))
        fun plate(points: FloatArray, tone: Int) {
            val path = Path()
            path.moveTo(points[0] * w, points[1] * h)
            for (i in 2 until points.size step 2) path.lineTo(points[i] * w, points[i + 1] * h)
            path.close()
            paint.color = tone
            canvas.drawPath(path, paint)
            line.color = a(AQUA, 130)
            line.strokeWidth = 1.4f * d
            canvas.drawPath(path, line)
        }
        plate(floatArrayOf(0.18f, 0f, 0.82f, 0f, 0.76f, 0.2f, 0.24f, 0.2f), 0xFF111A1F.toInt())
        plate(floatArrayOf(0.24f, 0.2f, 0.76f, 0.2f, 0.68f, 0.25f, 0.32f, 0.25f), 0xFF1B282E.toInt())
        plate(floatArrayOf(0.32f, 0.25f, 0.68f, 0.25f, 0.74f, 0.33f, 0.26f, 0.33f), 0xFF26363D.toInt())
        plate(floatArrayOf(0f, 0.02f, 0.14f, 0.05f, 0.2f, 0.24f, 0f, 0.3f), 0xFF0C1317.toInt())
        plate(floatArrayOf(1f, 0.02f, 0.86f, 0.05f, 0.8f, 0.24f, 1f, 0.3f), 0xFF0C1317.toInt())
    }

    override fun prepare() {
        flame.shader = LinearGradient(0f, h * 0.33f, 0f, h * 0.9f, intArrayOf(ICE, a(AQUA, 190), a(0xFF2D4BFF.toInt(), 80), Color.TRANSPARENT), floatArrayOf(0f, 0.18f, 0.55f, 1f), Shader.TileMode.CLAMP)
    }

    override fun animate(canvas: Canvas, t: Float) {
        val cx = w / 2f
        val mouth = h * 0.33f
        for (layer in 0 until 3) {
            val wide = w * (0.23f - layer * 0.06f)
            val long = h * (0.6f - layer * 0.11f) * (1f + 0.05f * sin(t * 31f + layer))
            val path = Path().apply {
                moveTo(cx - wide, mouth)
                quadTo(cx - wide * 0.9f, mouth + long * 0.4f, cx, mouth + long)
                quadTo(cx + wide * 0.9f, mouth + long * 0.4f, cx + wide, mouth)
                close()
            }
            canvas.drawPath(path, flame)
        }
        // Shock diamonds down the middle of the exhaust.
        for (i in 0 until 6) {
            val y = mouth + h * 0.05f + i * h * 0.066f
            val size = w * 0.07f * (1f - i / 7f) * (1f + 0.15f * sin(t * 24f - i))
            val path = Path().apply {
                moveTo(cx, y - size)
                lineTo(cx + size * 0.6f, y)
                lineTo(cx, y + size)
                lineTo(cx - size * 0.6f, y)
                close()
            }
            paint.color = a(ICE, 230 - i * 30)
            canvas.drawPath(path, paint)
        }
        for (i in 0 until 130) {
            val p = (noise(i) + t * (0.8f + noise(i + 4))) % 1f
            val x = cx + (noise(i + 9) - 0.5f) * w * (0.3f + p * 0.8f)
            val y = mouth + p * h * 0.68f
            line.color = a(if (i % 3 == 0) ICE else AQUA, ((1f - p) * 220).toInt())
            line.strokeWidth = 1.6f * d
            canvas.drawLine(x, y, x, y + (8f + 30f * p) * d, line)
        }
    }
}

internal class FusionScene : LayeredScene() {
    private val box = RectF()

    override fun paintStill(canvas: Canvas) {
        val cx = w / 2f
        val cy = h * 0.48f
        line.strokeWidth = 2f * d
        for (i in 0 until 16) {
            val angle = i * TAU / 16f
            line.color = a(0xFF5C7A72.toInt(), 120)
            canvas.drawLine(cx + cos(angle) * w * 0.48f, cy + sin(angle) * w * 0.48f, cx + cos(angle) * w, cy + sin(angle) * w, line)
        }
        for (i in 0 until 3) {
            line.color = a(0xFF5C7A72.toInt(), 150 - i * 35)
            canvas.drawCircle(cx, cy, w * (0.48f + i * 0.13f), line)
        }
    }

    override fun animate(canvas: Canvas, t: Float) {
        val cx = w / 2f
        val cy = h * 0.48f
        val major = w * 0.33f
        val beat = 1f + 0.03f * sin(t * 5f)
        paint.color = Color.WHITE
        paint.shader = RadialGradient(cx, cy, w * 0.5f, intArrayOf(a(PINK, 90), a(0xFF7A3FD6.toInt(), 50), Color.TRANSPARENT), floatArrayOf(0.2f, 0.6f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, w * 0.5f, paint)
        paint.shader = null
        // Plasma winding around a ring.
        for (strand in 0 until 5) {
            val path = Path()
            for (i in 0..140) {
                val u = i * TAU / 140f
                val twist = u * 7f + t * (3f + strand * 0.4f) + strand * TAU / 5f
                val radius = major * beat + cos(twist) * w * 0.075f
                val x = cx + cos(u) * radius
                val y = cy + sin(u) * radius + sin(twist) * w * 0.03f
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            val tint = if (strand % 2 == 0) PINK else AQUA
            line.color = a(tint, 60)
            line.strokeWidth = 8f * d
            canvas.drawPath(path, line)
            line.color = a(tint, 220)
            line.strokeWidth = 1.6f * d
            canvas.drawPath(path, line)
        }
        // Magnet coils.
        for (i in 0 until 12) {
            val angle = i * TAU / 12f
            canvas.save()
            canvas.translate(cx + cos(angle) * major, cy + sin(angle) * major)
            canvas.rotate(angle * 360f / TAU)
            box.set(-w * 0.115f, -w * 0.028f, w * 0.115f, w * 0.028f)
            paint.color = 0xE0121B1E.toInt()
            canvas.drawRoundRect(box, 6f * d, 6f * d, paint)
            val lit = (abs(sin(t * 4f - i * 0.5f)) * 230).toInt()
            line.color = a(GREEN, lit)
            line.strokeWidth = 1.8f * d
            canvas.drawRoundRect(box, 6f * d, 6f * d, line)
            canvas.restore()
        }
        paint.color = Color.WHITE
        paint.shader = glow(cx, cy, w * 0.14f * beat, ICE)
        canvas.drawCircle(cx, cy, w * 0.14f * beat, paint)
        paint.shader = null
    }
}
