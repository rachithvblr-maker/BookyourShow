package com.doomsday.launcher.charging

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val TAU = (2.0 * PI).toFloat()
private const val CYAN = 0xFF00E5FF.toInt()
private const val GREEN = 0xFF00FF88.toInt()
private const val ORANGE = 0xFFFF7A2F.toInt()
private const val GOLD = 0xFFFFC857.toInt()
private const val PINK = 0xFFFF2D95.toInt()
private const val RED = 0xFFFF2D55.toInt()
private const val VIOLET = 0xFF9D6BFF.toInt()
private const val BLUE = 0xFF2F7BFF.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()
private const val METAL = 0xFF222B33.toInt()
private const val METAL_LIGHT = 0xFF44525E.toInt()

private const val SWARM = 420
private const val BODY = 46

/** Charging shows that play out as short looping stories. */
class StoryArt(private val style: ChargeStyle) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val glows = HashMap<Int, Paint>()
    private val path = Path()
    private val box = RectF()
    private val shapes = Array(4) { FloatArray(SWARM * 3) }
    private val turned = FloatArray(16 * 2)

    private var w = 0f
    private var h = 0f
    private var d = 1f
    private var u = 0f
    private var cx = 0f
    private var cy = 0f

    fun build(width: Float, height: Float, density: Float) {
        w = width
        h = height
        d = density
        u = min(w, h * 0.5f)
        cx = w / 2f
        cy = h * 0.38f
        glows.clear()
        if (style == ChargeStyle.NANO) buildSwarm()
    }

    fun draw(canvas: Canvas, t: Float, level: Int) {
        canvas.drawColor(0xFF020308.toInt())
        val full = level / 100f
        when (style) {
            ChargeStyle.STARJUMP -> starJump(canvas, t, full)
            ChargeStyle.DYSON -> dyson(canvas, t, full)
            ChargeStyle.MECH -> mech(canvas, t, full)
            ChargeStyle.DEFENSE -> defense(canvas, t)
            ChargeStyle.RACER -> racer(canvas, t)
            ChargeStyle.SAUCER -> saucer(canvas, t)
            ChargeStyle.NANO -> nano(canvas, t)
            ChargeStyle.FLEET -> fleet(canvas, t)
            ChargeStyle.ELEVATOR -> elevator(canvas, t, full)
            ChargeStyle.TUNNEL -> tunnel(canvas, t)
            ChargeStyle.ROCKET -> rocket(canvas, t)
            ChargeStyle.DRAGON -> dragon(canvas, t)
            ChargeStyle.TESSERACT -> tesseract(canvas, t, full)
            ChargeStyle.TERRAFORM -> terraform(canvas, t)
            ChargeStyle.SUPERNOVA -> supernova(canvas, t)
            else -> Unit
        }
    }

    // ---- Drawing helpers ----------------------------------------------------

    private fun noise(seed: Int): Float {
        val value = sin(seed * 12.9898f) * 43758.547f
        return value - floor(value)
    }

    private fun tint(color: Int, alpha: Int) = (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

    private fun ramp(value: Float, from: Float, to: Float) = ((value - from) / (to - from)).coerceIn(0f, 1f)

    private fun paint(color: Int, alpha: Int = 255): Paint {
        fill.color = tint(color, alpha)
        return fill
    }

    private fun stroke(color: Int, alpha: Int, width: Float): Paint {
        line.color = tint(color, alpha)
        line.strokeWidth = width * d
        return line
    }

    /** A soft light. The gradient is made once per colour and then only moved and scaled. */
    private fun glow(canvas: Canvas, x: Float, y: Float, radius: Float, color: Int, alpha: Int = 255) {
        if (radius <= 0f || alpha <= 0) return
        val brush = glows.getOrPut(color) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    0f, 0f, 1f,
                    intArrayOf(tint(color, 255), tint(color, 90), tint(color, 0)),
                    floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP
                )
            }
        }
        brush.alpha = alpha.coerceAtMost(255)
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(radius, radius)
        canvas.drawCircle(0f, 0f, 1f, brush)
        canvas.restore()
    }

    private fun beam(canvas: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, color: Int, width: Float, alpha: Int = 255) {
        canvas.drawLine(x0, y0, x1, y1, stroke(color, alpha / 4, width * 4f))
        canvas.drawLine(x0, y0, x1, y1, stroke(color, alpha, width))
        canvas.drawLine(x0, y0, x1, y1, stroke(WHITE, alpha, width * 0.35f))
    }

    /** A closed shape from x, y pairs in units of [size]; [flip] = -1 mirrors it left to right. */
    private fun shape(x: Float, y: Float, size: Float, vararg points: Float, flip: Float = 1f): Path {
        path.reset()
        path.moveTo(x + points[0] * size * flip, y + points[1] * size)
        var i = 2
        while (i < points.size) {
            path.lineTo(x + points[i] * size * flip, y + points[i + 1] * size)
            i += 2
        }
        path.close()
        return path
    }

    private fun stars(canvas: Canvas, t: Float, count: Int = 90) {
        for (i in 0 until count) {
            val twinkle = 0.5f + 0.5f * sin(t * (1f + noise(i + 3) * 2f) + i)
            canvas.drawCircle(noise(i) * w, noise(i + 1) * h, (0.5f + noise(i + 2)) * d, paint(WHITE, (50 + 140 * twinkle).toInt()))
        }
    }

    private fun explosion(canvas: Canvas, x: Float, y: Float, age: Float, size: Float, seed: Int) {
        if (age <= 0f || age >= 1f) return
        val fade = ((1f - age) * 255).toInt()
        glow(canvas, x, y, size * (0.5f + age), ORANGE, fade)
        glow(canvas, x, y, size * 0.5f * (1f - age), WHITE, fade)
        canvas.drawCircle(x, y, size * 1.3f * age, stroke(GOLD, fade / 2, 2f))
        for (k in 0 until 16) {
            val a = noise(seed + k) * TAU
            val far = size * (0.3f + noise(seed + k + 20) * 1.2f) * age
            canvas.drawLine(
                x + cos(a) * far * 0.7f, y + sin(a) * far * 0.7f, x + cos(a) * far, y + sin(a) * far,
                stroke(if (k % 3 == 0) WHITE else ORANGE, fade, 2f)
            )
        }
    }

    // ---- The fifteen stories ------------------------------------------------

    /** A ship drinks energy from a star, then jumps to light speed. */
    private fun starJump(canvas: Canvas, t: Float, full: Float) {
        val c = t % 9f
        val charge = ramp(c, 0.5f, 5.5f)
        val jump = ramp(c, 6.2f, 7.2f)
        val back = ramp(c, 7.6f, 9f)
        val speed = ramp(c, 5.6f, 6.6f) * (1f - back)
        for (i in 0 until 150) {
            val a = noise(i) * TAU
            val p = (noise(i + 1) + t * 0.05f + speed * c * 0.5f) % 1f
            val far = u * 0.08f + h * 0.7f * p
            val long = d + speed * far * 0.55f
            canvas.drawLine(
                cx + cos(a) * far, cy + sin(a) * far, cx + cos(a) * (far + long), cy + sin(a) * (far + long),
                stroke(if (i % 3 == 0) CYAN else WHITE, (80 + 170 * p).toInt(), 1f + speed)
            )
        }
        val starX = w * 0.16f
        val starY = h * 0.14f
        glow(canvas, starX, starY, u * 0.42f, ORANGE, (255 * (1f - speed)).toInt())
        glow(canvas, starX, starY, u * 0.13f, GOLD, (255 * (1f - speed)).toInt())

        // It leaves towards the far centre, then a new one slides in from below.
        val away = jump * jump
        val size = u * 0.3f * if (back > 0f) 1f else 1f - away * 0.97f
        val x = cx
        val y = if (back > 0f) cy + h * 0.6f * (1f - back) * (1f - back) else cy + h * 0.06f - h * 0.18f * away + sin(t * 1.4f) * 5f * d
        if (c < 7.2f || back > 0f) {
            if (charge > 0f && c < 5.8f) {
                for (k in 0 until 3) {
                    val wob = sin(t * 9f + k * 2f) * 7f * d
                    beam(canvas, starX, starY, x + (k - 1) * size * 0.15f + wob, y - size * 0.3f, GOLD, 1.6f, 180)
                }
            }
            for (side in -1..1 step 2) {
                glow(canvas, x + side * size * 0.32f, y + size * (0.62f + speed * 0.3f), size * (0.3f + speed * 0.5f + 0.04f * sin(t * 30f)), CYAN)
            }
            canvas.drawPath(shape(x, y, size, 0f, -1f, 0.22f, -0.3f, 0.95f, 0.45f, 0.45f, 0.5f, 0.3f, 0.65f, -0.3f, 0.65f, -0.45f, 0.5f, -0.95f, 0.45f, -0.22f, -0.3f), paint(METAL))
            canvas.drawPath(path, stroke(CYAN, 220, 1.6f))
            canvas.drawPath(shape(x, y, size, 0f, -0.55f, 0.12f, -0.1f, 0f, 0.05f, -0.12f, -0.1f), paint(CYAN, 160 + (charge * 90).toInt()))
            for (i in 0 until 8) {
                if (i / 8f < charge * full) {
                    canvas.drawCircle(x, y + size * (0.12f + i * 0.06f), size * 0.022f, paint(GOLD))
                }
            }
            if (charge >= 1f && c < 6.2f) canvas.drawCircle(x, y, size * (1.1f + 0.2f * sin(t * 20f)), stroke(CYAN, 190, 2f))
        }
        val flash = 1f - abs(c - 7.15f) / 0.25f
        if (flash > 0f) {
            glow(canvas, x, cy - h * 0.12f, w * flash * 1.2f, CYAN)
            beam(canvas, 0f, cy - h * 0.12f, w, cy - h * 0.12f, CYAN, 3f * flash, (flash * 255).toInt())
        }
    }

    /** Collector plates gather around a sun until the swarm closes and fires. */
    private fun dyson(canvas: Canvas, t: Float, full: Float) {
        stars(canvas, t)
        val c = t % 10f
        val built = ramp(c, 0f, 7f)
        val fire = ramp(c, 7.2f, 7.8f) * (1f - ramp(c, 9f, 10f))
        val sun = u * 0.17f * (1f + 0.05f * sin(t * 3f) + fire * 0.25f)
        val orbit = u * 0.4f
        val count = 96
        fun plates(front: Boolean) {
            for (i in 0 until count) {
                val arrive = ramp(built * (count + 14), i.toFloat(), i + 14f)
                if (arrive <= 0f) continue
                val band = i % 6
                val lat = (band - 2.5f) * 0.42f
                val lon = i / 6 * TAU / (count / 6) + t * 0.55f + band * 0.21f
                val deep = cos(lat) * cos(lon)
                if ((deep >= 0f) != front) continue
                val spread = 1f + (1f - arrive) * 1.8f
                val x = cx + orbit * cos(lat) * sin(lon) * spread
                val y = cy + (orbit * sin(lat) + orbit * 0.22f * deep) * spread
                val half = u * 0.036f * (0.8f + 0.25f * deep)
                val wide = half * (0.3f + 0.7f * abs(cos(lon)))
                box.set(x - wide, y - half * 0.7f, x + wide, y + half * 0.7f)
                canvas.drawRect(box, paint(if (front) METAL_LIGHT else METAL, (230 * arrive).toInt()))
                canvas.drawRect(box, stroke(GOLD, (if (front) 210 else 80), 1f))
            }
        }
        plates(false)
        glow(canvas, cx, cy, sun * 3.2f, ORANGE)
        canvas.drawCircle(cx, cy, sun, paint(GOLD))
        glow(canvas, cx, cy, sun * 1.1f, WHITE, 200)
        for (i in 0 until 26) {
            val a = noise(i) * TAU + t * 0.2f
            val reach = sun * (1.15f + 0.5f * abs(sin(t * 2f + i)))
            canvas.drawLine(cx + cos(a) * sun, cy + sin(a) * sun, cx + cos(a) * reach, cy + sin(a) * reach, stroke(ORANGE, 150, 2f))
        }
        plates(true)
        if (fire > 0f) {
            beam(canvas, cx, cy + sun, cx, h * 0.72f, GOLD, 9f * fire, (255 * fire).toInt())
            for (i in 0 until 3) {
                val p = (t * 1.3f + i / 3f) % 1f
                canvas.drawCircle(cx, cy, orbit * (1f + p * 1.4f), stroke(GOLD, ((1f - p) * 180 * fire).toInt(), 2f))
            }
        }
        if (full > 0f) canvas.drawArc(cx - orbit * 1.25f, cy - orbit * 1.25f, cx + orbit * 1.25f, cy + orbit * 1.25f, -90f, 360f * full, false, stroke(GOLD, 130, 3f))
    }

    /** A giant machine wakes piece by piece, then its eyes and chest ignite. */
    private fun mech(canvas: Canvas, t: Float, full: Float) {
        val c = t % 10f
        val awake = ramp(c, 5.2f, 5.6f)
        val s = u * 0.5f
        val y = cy + u * 0.02f
        for (i in 0 until 14) {
            val x = w * i / 13f
            canvas.drawLine(x, 0f, x, h * 0.7f, stroke(BLUE, 26, 1f))
        }
        glow(canvas, cx, y, u * 0.8f, RED, (90 * awake).toInt())
        val slide = 1f - ramp(c, 0f, 1.2f)
        for (side in -1..1 step 2) {
            val sx = side.toFloat()
            val off = sx * slide * w * 0.6f
            canvas.drawPath(shape(cx + off, y, s, 0.34f, 0.2f, 0.95f, 0.12f, 1.02f, 0.5f, 0.72f, 0.62f, 0.62f, 0.45f, 0.34f, 0.5f, flip = sx), paint(METAL))
            canvas.drawPath(path, stroke(METAL_LIGHT, 255, 2f))
        }
        val rise = (1f - ramp(c, 1.2f, 2.4f)) * h * 0.5f
        canvas.drawPath(shape(cx, y + rise, s, -0.45f, 0.2f, 0.45f, 0.2f, 0.34f, 0.85f, -0.34f, 0.85f), paint(METAL))
        canvas.drawPath(path, stroke(METAL_LIGHT, 255, 2f))
        val drop = -(1f - ramp(c, 2.4f, 3.6f)) * h * 0.55f
        canvas.drawPath(shape(cx, y + drop, s, -0.3f, -0.62f, 0f, -0.75f, 0.3f, -0.62f, 0.36f, -0.2f, 0.18f, 0.12f, -0.18f, 0.12f, -0.36f, -0.2f), paint(METAL_LIGHT))
        canvas.drawPath(path, stroke(CYAN, (80 + 150 * awake).toInt(), 1.6f))
        for (side in -1..1 step 2) {
            val sx = side.toFloat()
            canvas.drawPath(shape(cx, y + drop, s, 0.3f, -0.5f, 0.55f, -0.92f, 0.42f, -0.3f, flip = sx), paint(METAL))
            canvas.drawPath(path, stroke(METAL_LIGHT, 255, 2f))
            canvas.drawPath(shape(cx, y + drop, s, 0.05f, -0.34f, 0.27f, -0.42f, 0.22f, -0.27f, 0.07f, -0.25f, flip = sx), paint(RED, (40 + 215 * awake).toInt()))
            glow(canvas, cx + sx * s * 0.16f, y + drop - s * 0.34f, s * 0.3f * awake, RED)
        }
        for (i in 0 until 4) {
            canvas.drawLine(cx - s * 0.12f, y + drop + s * (-0.12f + i * 0.055f), cx + s * 0.12f, y + drop + s * (-0.12f + i * 0.055f), stroke(METAL, 255, 2.5f))
        }
        val heart = y + rise + s * 0.45f
        val power = ramp(c, 3.8f, 5.2f)
        glow(canvas, cx, heart, s * (0.25f + 0.3f * power + 0.04f * sin(t * 8f)), CYAN, (255 * power).toInt())
        canvas.drawCircle(cx, heart, s * 0.14f, stroke(CYAN, 230, 2.5f))
        canvas.drawArc(cx - s * 0.2f, heart - s * 0.2f, cx + s * 0.2f, heart + s * 0.2f, -90f, 360f * full * power, false, stroke(WHITE, 255, 3f))
        // Power lines climbing into the body while it charges.
        for (i in 0 until 10) {
            val side = if (i % 2 == 0) -1f else 1f
            val p = (t * 0.9f + noise(i)) % 1f
            val px = cx + side * s * (0.9f - 0.75f * p)
            val py = h * 0.72f - (h * 0.72f - heart) * p
            glow(canvas, px, py, 9f * d, CYAN, 230)
        }
        val blast = ramp(c, 5.3f, 6.6f)
        if (blast > 0f && blast < 1f) {
            canvas.drawCircle(cx, heart, w * blast, stroke(CYAN, ((1f - blast) * 220).toInt(), 4f))
        }
        val shoot = ramp(c, 7f, 7.3f) * (1f - ramp(c, 8.6f, 9.2f))
        if (shoot > 0f) {
            for (side in -1..1 step 2) {
                val ex = cx + side * s * 0.16f
                beam(canvas, ex, y - s * 0.34f, cx + side * w * (0.2f + 0.3f * sin((c - 7f) * 2.4f)), 0f, RED, 4f * shoot)
            }
        }
    }

    /** A turret on a shielded world shoots down falling rocks. */
    private fun defense(canvas: Canvas, t: Float) {
        stars(canvas, t)
        val base = h * 0.66f
        val dome = u * 0.56f
        glow(canvas, cx, base + u * 0.9f, u * 1.5f, BLUE, 190)
        canvas.drawOval(cx - u * 1.1f, base, cx + u * 1.1f, base + u * 1.4f, paint(0xFF07141F.toInt()))
        canvas.drawOval(cx - u * 1.1f, base, cx + u * 1.1f, base + u * 1.4f, stroke(CYAN, 190, 2f))
        for (i in 0 until 46) {
            val x = cx + (noise(i + 7) - 0.5f) * u * 1.2f
            canvas.drawCircle(x, base + u * 0.05f + noise(i + 60) * u * 0.25f, 1.3f * d, paint(GOLD, 200))
        }
        val gunX = cx
        val gunY = base - u * 0.02f
        var aimX = cx
        var aimY = 0f
        var soonest = 9f
        for (k in 0 until 6) {
            val clock = t / 3f + k / 6f
            val p = clock - floor(clock)
            val seed = floor(clock).toInt() * 31 + k * 97
            val fromX = w * noise(seed)
            val hitX = cx + (noise(seed + 1) - 0.5f) * w * 0.7f
            val hitY = cy + (noise(seed + 2) - 0.5f) * u * 0.55f
            val boom = 0.62f
            if (p < boom) {
                val f = p / boom
                val x = fromX + (hitX - fromX) * f
                val y = -u * 0.1f + (hitY + u * 0.1f) * f
                canvas.drawLine(x, y, x - (hitX - fromX) * 0.14f, y - (hitY + u * 0.1f) * 0.14f, stroke(ORANGE, 150, 6f))
                val size = u * (0.03f + noise(seed + 3) * 0.025f)
                canvas.save()
                canvas.rotate(t * 90f + seed, x, y)
                canvas.drawPath(shape(x, y, size, -1f, -0.3f, -0.3f, -1f, 0.8f, -0.6f, 1f, 0.4f, 0.1f, 1f, -0.8f, 0.6f), paint(0xFF6B5A52.toInt()))
                canvas.drawPath(path, stroke(ORANGE, 220, 1.4f))
                canvas.restore()
                if (f > 0.8f) beam(canvas, gunX, gunY, x, y, GREEN, 3f)
                if (boom - p < soonest) {
                    soonest = boom - p
                    aimX = x
                    aimY = y
                }
            } else {
                explosion(canvas, hitX, hitY, (p - boom) / 0.3f, u * 0.17f, seed)
            }
        }
        val dx = aimX - gunX
        val dy = aimY - gunY
        val long = max(1f, sqrt(dx * dx + dy * dy))
        canvas.drawLine(gunX, gunY, gunX + dx / long * u * 0.13f, gunY + dy / long * u * 0.13f, stroke(METAL_LIGHT, 255, 9f))
        canvas.drawCircle(gunX, gunY, u * 0.055f, paint(METAL_LIGHT))
        canvas.drawCircle(gunX, gunY, u * 0.025f, paint(GREEN))
        canvas.drawArc(cx - dome, base - dome * 0.62f, cx + dome, base + dome * 0.62f, 180f, 180f, false, stroke(CYAN, (70 + 40 * sin(t * 4f)).toInt(), 3f))
    }

    /** A light racer tears down a neon road, scooping up energy. */
    private fun racer(canvas: Canvas, t: Float) {
        val horizon = h * 0.27f
        stars(canvas, t, 40)
        glow(canvas, cx, horizon, u * 0.75f, PINK, 210)
        canvas.drawCircle(cx, horizon - u * 0.04f, u * 0.2f, paint(ORANGE))
        for (i in 0 until 5) {
            val y = horizon - u * 0.04f + i * u * 0.035f
            canvas.drawRect(cx - u * 0.22f, y, cx + u * 0.22f, y + (i + 1) * 1.4f * d, paint(0xFF020308.toInt()))
        }
        for (i in 0 until 18) {
            val x = w * i / 17f
            val tall = u * (0.04f + noise(i) * 0.14f) * (0.3f + abs(i - 8.5f) / 8.5f)
            canvas.drawRect(x - w * 0.025f, horizon - tall, x + w * 0.025f, horizon, paint(0xFF0B0718.toInt()))
            canvas.drawLine(x - w * 0.025f, horizon - tall, x + w * 0.025f, horizon - tall, stroke(VIOLET, 220, 1.4f))
        }
        canvas.drawRect(0f, horizon, w, h, paint(0xFF050210.toInt()))
        val bend = sin(t * 0.7f) * w * 0.18f
        for (i in -8..8) canvas.drawLine(cx + bend + i * w * 0.02f, horizon, cx + i * w * 0.24f, h, stroke(VIOLET, 120, 1.2f))
        for (i in 0 until 14) {
            val p = (i / 14f + t * 0.55f) % 1f
            val y = horizon + (h - horizon) * p * p
            canvas.drawLine(0f, y, w, y, stroke(PINK, (60 + 170 * p).toInt(), 1f + p))
        }
        val bikeX = cx + sin(t * 1.3f) * w * 0.22f
        val bikeY = h * 0.6f
        for (k in 0 until 3) {
            val p = (t * 0.6f + k / 3f) % 1f
            val y = horizon + (bikeY - horizon) * p * p
            val lane = sin((t + (1f - p) * 1.6f) * 1.3f) * w * 0.22f
            val x = cx + bend * (1f - p) + lane * p
            glow(canvas, x, y, u * 0.12f * p + 3f * d, GREEN)
            canvas.drawCircle(x, y, u * 0.022f * p + d, paint(WHITE))
        }
        for (i in 1..18) {
            val back = t - i * 0.045f
            val x = cx + sin(back * 1.3f) * w * 0.22f
            val before = cx + sin((back + 0.045f) * 1.3f) * w * 0.22f
            canvas.drawLine(before, bikeY + (i - 1) * u * 0.02f, x, bikeY + i * u * 0.02f, stroke(CYAN, 255 - i * 13, 6f))
        }
        val s = u * 0.14f
        canvas.save()
        canvas.rotate(cos(t * 1.3f) * 16f, bikeX, bikeY)
        glow(canvas, bikeX, bikeY, s * 1.6f, CYAN, 180)
        canvas.drawPath(shape(bikeX, bikeY, s, 0f, -1f, 0.34f, -0.2f, 0.45f, 0.35f, 0f, 0.15f, -0.45f, 0.35f, -0.34f, -0.2f), paint(METAL))
        canvas.drawPath(path, stroke(CYAN, 255, 2f))
        canvas.drawLine(bikeX, bikeY - s * 0.7f, bikeX, bikeY - s * 0.05f, stroke(WHITE, 255, 3f))
        canvas.restore()
    }

    /** A saucer beams energy crystals up out of a night city. */
    private fun saucer(canvas: Canvas, t: Float) {
        stars(canvas, t)
        glow(canvas, w * 0.82f, h * 0.12f, u * 0.22f, BLUE, 180)
        val ground = h * 0.67f
        val x = cx + sin(t * 0.55f) * w * 0.2f
        val y = h * 0.2f + sin(t * 1.7f) * 8f * d
        val half = u * 0.24f
        path.reset()
        path.moveTo(x - half * 0.3f, y)
        path.lineTo(x + half * 0.3f, y)
        path.lineTo(x + half, ground)
        path.lineTo(x - half, ground)
        path.close()
        canvas.drawPath(path, paint(GREEN, 34 + (14 * sin(t * 9f)).toInt()))
        for (i in 0 until 9) {
            val p = (t * 0.45f + i / 9f) % 1f
            val py = ground - (ground - y) * p
            val wide = half * (1f - p * 0.72f)
            canvas.drawOval(x - wide, py - wide * 0.14f, x + wide, py + wide * 0.14f, stroke(GREEN, (170 * (1f - p * 0.5f)).toInt(), 1.4f))
        }
        for (i in 0 until 12) {
            val p = (t * (0.2f + noise(i) * 0.12f) + noise(i + 5)) % 1f
            val py = ground - (ground - y) * p * p
            val px = x + (noise(i + 9) - 0.5f) * half * 1.6f * (1f - p)
            val s = u * 0.028f * (1f - p * 0.5f)
            canvas.save()
            canvas.rotate(t * 120f + i * 40f, px, py)
            canvas.drawPath(shape(px, py, s, 0f, -1.3f, 0.8f, 0f, 0f, 1.3f, -0.8f, 0f), paint(if (i % 3 == 0) CYAN else GREEN, 235))
            canvas.drawPath(path, stroke(WHITE, 220, 1f))
            canvas.restore()
        }
        val s = u * 0.34f
        canvas.drawOval(x - s * 0.42f, y - s * 0.46f, x + s * 0.42f, y + s * 0.1f, paint(CYAN, 120))
        canvas.drawOval(x - s, y - s * 0.22f, x + s, y + s * 0.2f, paint(METAL_LIGHT))
        canvas.drawOval(x - s, y - s * 0.22f, x + s, y + s * 0.2f, stroke(CYAN, 220, 1.6f))
        for (i in 0 until 10) {
            val a = i * TAU / 10f + t * 2.4f
            if (sin(a) > -0.2f) canvas.drawCircle(x + cos(a) * s * 0.8f, y + sin(a) * s * 0.13f, (2f + sin(a)) * d * 1.3f, paint(if (i % 2 == 0) GOLD else PINK))
        }
        glow(canvas, x, y + s * 0.16f, s * 0.4f, GREEN)
        for (i in 0 until 16) {
            val bx = w * i / 16f
            val tall = u * (0.08f + noise(i + 30) * 0.26f)
            val top = ground + u * 0.1f - tall
            canvas.drawRect(bx, top, bx + w / 17f, h, paint(0xFF080D16.toInt()))
            val lit = abs(bx + w / 34f - x) < half
            canvas.drawLine(bx, top, bx + w / 17f, top, stroke(if (lit) GREEN else BLUE, if (lit) 255 else 150, 1.6f))
            for (k in 0 until 5) {
                if (noise(i * 7 + k) > 0.45f) canvas.drawRect(bx + w / 60f, top + 8f * d + k * 11f * d, bx + w / 60f + 4f * d, top + 12f * d + k * 11f * d, paint(GOLD, 170))
            }
        }
    }

    private fun buildSwarm() {
        for (i in 0 until SWARM) {
            val k = i * 3
            // Sphere.
            val v = 1f - 2f * (i + 0.5f) / SWARM
            val ring = sqrt(1f - v * v)
            val a = i * 2.39996f
            shapes[0][k] = cos(a) * ring
            shapes[0][k + 1] = v
            shapes[0][k + 2] = sin(a) * ring
            // Cube, points along its twelve edges.
            val edge = i % 12
            val f = (i / 12) / (SWARM / 12f - 1f) * 2f - 1f
            val p = if (edge % 4 < 2) -0.75f else 0.75f
            val q = if (edge % 2 == 0) -0.75f else 0.75f
            val axis = edge / 4
            val along = f * 0.75f
            shapes[1][k] = if (axis == 0) along else p
            shapes[1][k + 1] = if (axis == 1) along else if (axis == 0) p else q
            shapes[1][k + 2] = if (axis == 2) along else q
            // Ring torus.
            val big = i % 60 * TAU / 60f
            val small = (i / 60) * TAU / 7f + big * 2f
            shapes[2][k] = cos(big) * (0.85f + 0.28f * cos(small))
            shapes[2][k + 1] = 0.28f * sin(small)
            shapes[2][k + 2] = sin(big) * (0.85f + 0.28f * cos(small))
            // Lightning bolt: fill a six cornered outline with two slanted bars.
            val row = noise(i)
            val across = noise(i + 500) - 0.5f
            val upper = i % 2 == 0
            shapes[3][k] = if (upper) 0.35f - row * 0.75f + across * 0.42f else 0.4f - row * 0.75f + across * 0.42f * (1f - row)
            shapes[3][k + 1] = if (upper) -1.1f + row * 1.15f else -0.08f + row * 1.18f
            shapes[3][k + 2] = (noise(i + 900) - 0.5f) * 0.22f
        }
    }

    /** A swarm of tiny machines keeps rebuilding itself into new shapes. */
    private fun nano(canvas: Canvas, t: Float) {
        val step = t / 3.2f
        val now = step.toInt() % 4
        val next = (now + 1) % 4
        val move = ramp(step - floor(step), 0.6f, 1f)
        val ease = move * move * (3f - 2f * move)
        val from = shapes[now]
        val to = shapes[next]
        val color = intArrayOf(CYAN, VIOLET, GREEN, GOLD)[now]
        val spin = t * 0.9f
        val cs = cos(spin)
        val sn = sin(spin)
        val scale = u * 0.34f
        glow(canvas, cx, cy, u * 0.7f, color, 70)
        for (i in 0 until SWARM) {
            val k = i * 3
            val scatter = sin(ease * PI.toFloat()) * 0.55f * (noise(i + 17) - 0.3f)
            val x = (from[k] + (to[k] - from[k]) * ease) * (1f + scatter)
            val y = (from[k + 1] + (to[k + 1] - from[k + 1]) * ease) * (1f + scatter)
            val z = (from[k + 2] + (to[k + 2] - from[k + 2]) * ease) * (1f + scatter)
            val rx = x * cs + z * sn
            val rz = z * cs - x * sn
            // A small tilt so the shapes read as solid.
            val ry = y * 0.93f - rz * 0.36f
            val depth = y * 0.36f + rz * 0.93f
            val near = 2.8f / (2.8f - depth)
            canvas.drawCircle(cx + rx * scale * near, cy + ry * scale * near, (1f + near * near * 0.9f) * d, paint(if (i % 9 == 0) WHITE else color, (90 + 80 * (depth + 1f)).toInt()))
        }
        for (i in 0 until 3) {
            val p = (t * 0.4f + i / 3f) % 1f
            val wide = u * 0.55f * p
            canvas.drawOval(cx - wide, h * 0.63f - wide * 0.16f, cx + wide, h * 0.63f + wide * 0.16f, stroke(color, ((1f - p) * 150).toInt(), 1.4f))
        }
    }

    private fun warship(canvas: Canvas, x: Float, y: Float, size: Float, face: Float, color: Int) {
        glow(canvas, x - face * size * 0.9f, y, size * 0.55f, color)
        canvas.drawPath(shape(x, y, size, face * 1.1f, 0f, face * 0.1f, -0.3f, -face * 0.8f, -0.45f, -face * 0.55f, 0f, -face * 0.8f, 0.45f, face * 0.1f, 0.3f), paint(METAL_LIGHT))
        canvas.drawPath(path, stroke(color, 230, 1.4f))
    }

    /** Two fleets trade fire across the screen. */
    private fun fleet(canvas: Canvas, t: Float) {
        stars(canvas, t)
        glow(canvas, cx, cy, u * 0.8f, VIOLET, 70)
        val size = u * 0.1f
        fun place(side: Int, i: Int, out: FloatArray) {
            out[0] = cx + (if (side == 0) -1f else 1f) * w * (0.36f - (i % 2) * 0.1f) + sin(t * 0.7f + i * 2f + side) * 9f * d
            out[1] = h * 0.1f + i * h * 0.12f + side * h * 0.05f + cos(t * 0.9f + i + side * 3f) * 12f * d
        }
        val a = FloatArray(2)
        val b = FloatArray(2)
        for (shot in 0 until 9) {
            val clock = t * 0.8f + shot / 9f * 2.3f
            val p = clock - floor(clock)
            val seed = floor(clock).toInt() * 13 + shot * 71
            val side = shot % 2
            place(side, (noise(seed) * 5).toInt().coerceAtMost(4), a)
            place(1 - side, (noise(seed + 1) * 5).toInt().coerceAtMost(4), b)
            val color = if (side == 0) CYAN else RED
            if (p < 0.5f) {
                val head = p / 0.5f
                val tail = max(0f, head - 0.22f)
                beam(canvas, a[0] + (b[0] - a[0]) * tail, a[1] + (b[1] - a[1]) * tail, a[0] + (b[0] - a[0]) * head, a[1] + (b[1] - a[1]) * head, color, 2.4f)
            } else if (noise(seed + 2) > 0.55f) {
                explosion(canvas, b[0], b[1], (p - 0.5f) / 0.5f, u * 0.13f, seed)
            } else {
                val fade = 1f - (p - 0.5f) * 4f
                if (fade > 0f) canvas.drawCircle(b[0], b[1], size * 1.4f, stroke(if (side == 0) RED else CYAN, (230 * fade).toInt(), 2.4f))
            }
        }
        for (side in 0..1) for (i in 0 until 5) {
            place(side, i, a)
            warship(canvas, a[0], a[1], size * (if (i == 2) 1.45f else 1f), if (side == 0) 1f else -1f, if (side == 0) CYAN else RED)
        }
    }

    /** A pod climbs a cable from the planet to a ring station. */
    private fun elevator(canvas: Canvas, t: Float, full: Float) {
        stars(canvas, t, 140)
        val top = h * 0.13f
        val bottom = h * 0.62f
        glow(canvas, cx, h * 1.02f, w * 1.05f, BLUE)
        canvas.drawOval(-w * 0.5f, bottom, w * 1.5f, h * 1.5f, paint(0xFF06202B.toInt()))
        canvas.drawOval(-w * 0.5f, bottom, w * 1.5f, h * 1.5f, stroke(CYAN, 230, 3f))
        for (i in 0 until 70) {
            val x = (noise(i) * 1.4f - 0.2f + t * 0.012f) % 1.2f * w
            canvas.drawCircle(x, bottom + u * 0.07f + noise(i + 90) * h * 0.2f, 1.3f * d, paint(GOLD, 190))
        }
        canvas.drawLine(cx, top, cx, bottom, stroke(METAL_LIGHT, 255, 4f))
        for (i in 0 until 7) {
            val p = (t * 0.5f + i / 7f) % 1f
            glow(canvas, cx, bottom - (bottom - top) * p, 8f * d, CYAN)
        }
        val ring = u * 0.34f
        canvas.drawOval(cx - ring, top - ring * 0.24f, cx + ring, top + ring * 0.24f, stroke(METAL_LIGHT, 255, 9f))
        for (i in 0 until 18) {
            val a = i * TAU / 18f + t * 0.5f
            canvas.drawCircle(cx + cos(a) * ring, top + sin(a) * ring * 0.24f, 2.4f * d, paint(if (i % 3 == 0) GOLD else CYAN))
        }
        canvas.drawCircle(cx, top, u * 0.05f, paint(METAL_LIGHT))
        val c = t % 8f
        val ride = ramp(c, 0.4f, 6.6f)
        val y = bottom - (bottom - top) * (ride * ride * (3f - 2f * ride))
        val s = u * 0.075f
        glow(canvas, cx, y + s * 1.4f, s * 1.8f, ORANGE, if (c < 6.6f) 220 else 0)
        box.set(cx - s, y - s * 1.2f, cx + s, y + s * 1.2f)
        canvas.drawRoundRect(box, s * 0.6f, s * 0.6f, paint(METAL))
        canvas.drawRoundRect(box, s * 0.6f, s * 0.6f, stroke(CYAN, 255, 1.8f))
        for (i in 0 until 4) {
            val on = (i + 1) / 4f <= full + 0.01f
            canvas.drawRect(cx - s * 0.6f, y + s * (0.55f - i * 0.45f), cx + s * 0.6f, y + s * (0.8f - i * 0.45f), paint(if (on) GREEN else METAL_LIGHT))
        }
        val dock = ramp(c, 6.6f, 7.8f)
        if (dock > 0f && dock < 1f) {
            canvas.drawOval(cx - ring * (1f + dock * 2f), top - ring * 0.24f * (1f + dock * 2f), cx + ring * (1f + dock * 2f), top + ring * 0.24f * (1f + dock * 2f), stroke(GREEN, ((1f - dock) * 255).toInt(), 4f))
            glow(canvas, cx, top, ring * 1.4f, GREEN, ((1f - dock) * 200).toInt())
        }
    }

    /** A flight down a turning tunnel of light. */
    private fun tunnel(canvas: Canvas, t: Float) {
        val phase = t * 3f
        val colors = intArrayOf(CYAN, VIOLET, PINK, BLUE)
        fun centreX(z: Float) = cx + sin((phase + z) * 0.23f) * z * u * 0.035f - sin(phase * 0.23f) * z * u * 0.02f
        fun centreY(z: Float) = cy + cos((phase + z) * 0.17f) * z * u * 0.028f - cos(phase * 0.17f) * z * u * 0.016f
        val base = floor(phase).toInt()
        glow(canvas, centreX(14f), centreY(14f), u * 0.45f, WHITE, 170)
        for (n in 18 downTo 1) {
            val z = n - (phase - base)
            val radius = u * 0.95f / (0.35f + z * 0.42f)
            val x = centreX(z)
            val y = centreY(z)
            val id = base + n
            val color = colors[(id / 4) % colors.size]
            val alpha = (255 * (1f - z / 19f)).toInt()
            val turn = id * 0.16f + t * 0.5f
            path.reset()
            for (k in 0..8) {
                val a = k * TAU / 8f + turn
                if (k == 0) path.moveTo(x + cos(a) * radius, y + sin(a) * radius) else path.lineTo(x + cos(a) * radius, y + sin(a) * radius)
            }
            canvas.drawPath(path, stroke(color, alpha, 1f + 5f / (0.6f + z)))
            // Gates with glowing doors to fly through.
            if (id % 6 == 0) {
                for (k in 0 until 3) {
                    val a = k * TAU / 3f - t * 1.4f
                    canvas.drawLine(x + cos(a) * radius, y + sin(a) * radius, x + cos(a) * radius * 0.45f, y + sin(a) * radius * 0.45f, stroke(GOLD, alpha, 2f + 6f / (0.6f + z)))
                }
            }
        }
        for (i in 0 until 60) {
            val a = noise(i) * TAU
            val p = (noise(i + 4) + t * (0.6f + noise(i + 8))) % 1f
            val far = h * 0.55f * p * p
            canvas.drawLine(cx + cos(a) * far, cy + sin(a) * far, cx + cos(a) * far * 1.18f, cy + sin(a) * far * 1.18f, stroke(WHITE, (p * 230).toInt(), 1.4f))
        }
    }

    /** Countdown, ignition, lift off, then the booster drops away. */
    private fun rocket(canvas: Canvas, t: Float) {
        val c = t % 11f
        val lit = ramp(c, 2.6f, 3f)
        val climb = ramp(c, 3.2f, 7f)
        val space = ramp(c, 4.5f, 7f)
        val split = ramp(c, 7.2f, 9f)
        val leave = ramp(c, 9.4f, 10.6f)
        val scroll = climb * climb * h * 1.6f + max(0f, c - 7f) * h * 0.5f
        for (i in 0 until 110) {
            val y = (noise(i + 1) * h + scroll * (0.2f + noise(i + 2) * 0.3f)) % h
            val long = 1f * d + space * 20f * d * noise(i + 2)
            canvas.drawLine(noise(i) * w, y, noise(i) * w, y + long, stroke(WHITE, (60 + 170 * space).toInt(), 1.3f))
        }
        val ground = h * 0.66f + scroll * 0.5f
        if (ground < h * 1.2f) {
            glow(canvas, cx, ground, u * 0.9f, ORANGE, (120 * lit).toInt())
            canvas.drawRect(0f, ground, w, h * 1.3f, paint(0xFF0A0F14.toInt()))
            canvas.drawLine(0f, ground, w, ground, stroke(BLUE, 200, 2f))
            val tower = cx - u * 0.22f
            canvas.drawLine(tower, ground, tower, ground - u * 0.72f, stroke(METAL_LIGHT, 255, 5f))
            for (i in 0 until 7) canvas.drawLine(tower, ground - i * u * 0.1f, tower + u * 0.08f, ground - (i + 1) * u * 0.1f, stroke(METAL_LIGHT, 255, 2f))
        }
        val s = u * 0.1f
        val shake = if (c > 2.6f && c < 4f) sin(t * 80f) * 2f * d else 0f
        val x = cx + shake
        val y = h * 0.66f - s * 3.2f - climb * (h * 0.66f - s * 3.2f - cy) - leave * h
        if (lit > 0f) {
            val nozzle = if (split > 0f) y + s * 1.2f else y + s * 3.1f
            val flame = s * (1.6f + 2.2f * space + 0.25f * sin(t * 47f)) * lit
            glow(canvas, x, nozzle + flame * 0.5f, flame, ORANGE)
            canvas.drawPath(shape(x, nozzle, s, -0.4f, 0f, 0.4f, 0f, 0f, flame / s * 1.3f), paint(GOLD, 230))
            canvas.drawPath(shape(x, nozzle, s, -0.2f, 0f, 0.2f, 0f, 0f, flame / s * 0.7f), paint(WHITE))
        }
        // Smoke piling up on the pad.
        val smoke = ramp(c, 2.7f, 5f)
        if (smoke > 0f && ground < h) {
            for (i in 0 until 18) {
                val side = if (i % 2 == 0) -1f else 1f
                val px = cx + side * smoke * u * (0.1f + noise(i) * 0.6f)
                canvas.drawCircle(px, ground - noise(i + 3) * u * 0.08f, u * (0.03f + 0.1f * smoke * noise(i + 6)), paint(0xFF8A96A0.toInt(), (90 * (1f - smoke * 0.6f)).toInt()))
            }
        }
        // Booster.
        val fall = split * split * h * 0.5f
        canvas.save()
        canvas.rotate(split * 34f, x, y + s * 2.2f + fall)
        box.set(x - s * 0.55f, y + s * 1.2f + fall, x + s * 0.55f, y + s * 3f + fall)
        canvas.drawRect(box, paint(METAL_LIGHT))
        canvas.drawRect(box, stroke(CYAN, 200, 1.4f))
        for (side in -1..1 step 2) canvas.drawPath(shape(x, y + s * 2.3f + fall, s, 0.55f, 0f, 1.15f, 0.8f, 0.55f, 0.75f, flip = side.toFloat()), paint(RED))
        canvas.restore()
        box.set(x - s * 0.5f, y - s * 0.6f, x + s * 0.5f, y + s * 1.2f)
        canvas.drawRect(box, paint(0xFFD8E0E6.toInt()))
        canvas.drawPath(shape(x, y - s * 0.6f, s, -0.5f, 0f, -0.3f, -0.7f, 0f, -1.1f, 0.3f, -0.7f, 0.5f, 0f), paint(RED))
        canvas.drawCircle(x, y, s * 0.24f, paint(CYAN))
        canvas.drawCircle(x, y, s * 0.24f, stroke(METAL, 255, 2f))
        // Countdown in lights above the pad.
        if (c < 3f) {
            val left = 3 - c.toInt()
            for (i in 0 until 3) {
                val on = i < left
                val px = cx + (i - 1) * u * 0.16f
                if (on) glow(canvas, px, h * 0.14f, u * 0.1f, RED)
                canvas.drawCircle(px, h * 0.14f, u * 0.035f, paint(if (on) RED else METAL_LIGHT))
            }
        }
    }

    /** A serpent of light swoops about, chasing an orb of power. */
    private fun dragon(canvas: Canvas, t: Float) {
        stars(canvas, t)
        fun px(at: Float) = cx + sin(at * 1.1f) * w * 0.3f + sin(at * 2.7f) * w * 0.09f
        fun py(at: Float) = cy + cos(at * 0.8f) * h * 0.17f + sin(at * 2.1f) * h * 0.06f
        val orbX = px(t + 0.55f)
        val orbY = py(t + 0.55f)
        glow(canvas, orbX, orbY, u * 0.17f, GOLD)
        canvas.drawCircle(orbX, orbY, u * 0.028f, paint(WHITE))
        for (i in BODY - 1 downTo 0) {
            val at = t - i * 0.055f
            val x = px(at)
            val y = py(at)
            val taper = 1f - i / (BODY + 4f)
            val size = u * 0.048f * taper + 2f * d
            val color = if (i < BODY / 3) CYAN else if (i < BODY * 2 / 3) BLUE else VIOLET
            if (i % 3 == 0) glow(canvas, x, y, size * 2.6f, color, 130)
            var dx = px(at + 0.02f) - x
            var dy = py(at + 0.02f) - y
            val long = max(0.01f, sqrt(dx * dx + dy * dy))
            dx /= long
            dy /= long
            if (i % 4 == 2) {
                val flap = 1.7f + 0.7f * sin(t * 9f - i * 0.5f)
                canvas.drawLine(x, y, x - dy * size * flap - dx * size, y + dx * size * flap - dy * size, stroke(color, 210, 2f))
                canvas.drawLine(x, y, x + dy * size * flap - dx * size, y - dx * size * flap - dy * size, stroke(color, 210, 2f))
            }
            canvas.drawCircle(x, y, size, paint(0xFF071A2A.toInt()))
            canvas.drawCircle(x, y, size, stroke(color, 240, 1.6f))
        }
        val x = px(t)
        val y = py(t)
        var dx = px(t + 0.02f) - x
        var dy = py(t + 0.02f) - y
        val long = max(0.01f, sqrt(dx * dx + dy * dy))
        dx /= long
        dy /= long
        val s = u * 0.09f
        fun hx(f: Float, side: Float) = x + dx * s * f - dy * s * side
        fun hy(f: Float, side: Float) = y + dy * s * f + dx * s * side
        path.reset()
        path.moveTo(hx(1.3f, 0f), hy(1.3f, 0f))
        path.lineTo(hx(0f, 0.7f), hy(0f, 0.7f))
        path.lineTo(hx(-0.4f, 0f), hy(-0.4f, 0f))
        path.lineTo(hx(0f, -0.7f), hy(0f, -0.7f))
        path.close()
        canvas.drawPath(path, paint(0xFF0C3048.toInt()))
        canvas.drawPath(path, stroke(CYAN, 255, 2f))
        for (side in -1..1 step 2) {
            canvas.drawLine(hx(0f, side * 0.45f), hy(0f, side * 0.45f), hx(-1.3f, side * 1.1f), hy(-1.3f, side * 1.1f), stroke(WHITE, 230, 2.4f))
            glow(canvas, hx(0.45f, side * 0.27f), hy(0.45f, side * 0.27f), s * 0.32f, GOLD)
        }
    }

    /** A four dimensional cube turning itself inside out around a power core. */
    private fun tesseract(canvas: Canvas, t: Float, full: Float) {
        stars(canvas, t, 60)
        val a = t * 0.7f
        val b = t * 0.43f
        for (i in 0 until 16) {
            var x = if (i and 1 == 0) -1f else 1f
            var y = if (i and 2 == 0) -1f else 1f
            var z = if (i and 4 == 0) -1f else 1f
            var q = if (i and 8 == 0) -1f else 1f
            val x1 = x * cos(a) - q * sin(a)
            q = x * sin(a) + q * cos(a)
            x = x1
            val x2 = x * cos(b) - z * sin(b)
            z = x * sin(b) + z * cos(b)
            x = x2
            y = y * 0.92f - z * 0.39f
            val k = u * 0.6f / (3f - q)
            val persp = 4f / (4f - z)
            turned[i * 2] = cx + x * k * persp
            turned[i * 2 + 1] = cy + y * k * persp
        }
        glow(canvas, cx, cy, u * (0.25f + 0.2f * full + 0.03f * sin(t * 4f)), VIOLET)
        glow(canvas, cx, cy, u * 0.1f, WHITE)
        for (i in 0 until 16) {
            for (bit in 0 until 4) {
                val j = i or (1 shl bit)
                if (j == i) continue
                val color = if (bit == 3) PINK else CYAN
                val x0 = turned[i * 2]
                val y0 = turned[i * 2 + 1]
                val x1 = turned[j * 2]
                val y1 = turned[j * 2 + 1]
                canvas.drawLine(x0, y0, x1, y1, stroke(color, 60, 7f))
                canvas.drawLine(x0, y0, x1, y1, stroke(color, 240, 1.6f))
                val p = (t * 0.6f + noise(i * 4 + bit)) % 1f
                canvas.drawCircle(x0 + (x1 - x0) * p, y0 + (y1 - y0) * p, 2.6f * d, paint(WHITE))
            }
        }
        for (i in 0 until 16) glow(canvas, turned[i * 2], turned[i * 2 + 1], 10f * d, WHITE, 230)
        for (i in 0 until 2) {
            val wide = u * (0.52f + i * 0.08f)
            canvas.save()
            canvas.rotate(t * (if (i == 0) 25f else -18f), cx, cy)
            canvas.drawOval(cx - wide, cy - wide * 0.3f, cx + wide, cy + wide * 0.3f, stroke(VIOLET, 110, 1.4f))
            canvas.restore()
        }
    }

    /** Ships bring a dead world to life, ring by ring. */
    private fun terraform(canvas: Canvas, t: Float) {
        stars(canvas, t)
        val c = t % 10f
        val grown = ramp(c, 0.8f, 7.5f) * (1f - ramp(c, 9.2f, 10f))
        val r = u * 0.32f
        glow(canvas, cx, cy, r * 1.8f, if (grown > 0.5f) CYAN else ORANGE, 150)
        canvas.drawCircle(cx, cy, r, paint(0xFF5A2E22.toInt()))
        canvas.save()
        path.reset()
        path.addCircle(cx, cy, r, Path.Direction.CW)
        canvas.clipPath(path)
        // Craters and lava on the dead surface.
        for (i in 0 until 22) {
            val x = cx - r + (noise(i) * 2f * r + t * r * 0.12f) % (2f * r)
            canvas.drawCircle(x, cy + (noise(i + 3) - 0.5f) * 1.8f * r, r * (0.04f + noise(i + 6) * 0.11f), paint(0xFF2E130E.toInt()))
        }
        // Living world spreading out from the point the ships hit.
        val reach = grown * r * 2.3f
        if (reach > 1f) {
            path.reset()
            path.addCircle(cx - r * 0.3f, cy - r * 0.2f, reach, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(path)
            canvas.drawCircle(cx, cy, r, paint(0xFF0B4F8A.toInt()))
            for (i in 0 until 16) {
                val x = cx - r * 1.4f + (noise(i + 40) * 2.8f * r + t * r * 0.12f) % (2.8f * r)
                val y = cy + (noise(i + 44) - 0.5f) * 1.7f * r
                canvas.drawOval(x - r * 0.3f, y - r * 0.14f, x + r * 0.3f, y + r * 0.14f * (0.5f + noise(i)), paint(0xFF1F8A4C.toInt()))
            }
            for (i in 0 until 9) {
                val x = cx - r * 1.4f + (noise(i + 70) * 2.8f * r + t * r * 0.22f) % (2.8f * r)
                val y = cy + (noise(i + 74) - 0.5f) * 1.8f * r
                canvas.drawOval(x - r * 0.28f, y - r * 0.05f, x + r * 0.28f, y + r * 0.05f, paint(WHITE, 150))
            }
            canvas.restore()
            canvas.drawCircle(cx - r * 0.3f, cy - r * 0.2f, reach, stroke(GREEN, 230, 3f))
        }
        glow(canvas, cx + r * 0.75f, cy + r * 0.45f, r * 1.3f, 0xFF000000.toInt(), 210)
        canvas.restore()
        canvas.drawCircle(cx, cy, r, stroke(if (grown > 0.5f) CYAN else ORANGE, 220, 2f))
        for (i in 0 until 3) {
            val a = t * 0.8f + i * TAU / 3f
            val x = cx + cos(a) * r * 1.65f
            val y = cy + sin(a) * r * 0.62f
            if (c < 7.5f) beam(canvas, x, y, cx + cos(a) * r * 0.45f, cy + sin(a) * r * 0.25f, GREEN, 1.8f, 190)
            warship(canvas, x, y, u * 0.055f, if (sin(a) > 0f) -1f else 1f, GREEN)
        }
        val done = ramp(c, 7.5f, 9f)
        if (done > 0f && done < 1f) canvas.drawCircle(cx, cy, r * (1f + done * 2f), stroke(GREEN, ((1f - done) * 255).toInt(), 4f))
    }

    /** A star swells, collapses, explodes and is born again. */
    private fun supernova(canvas: Canvas, t: Float) {
        stars(canvas, t, 110)
        val c = t % 9f
        val swell = ramp(c, 0f, 3.6f)
        val crush = ramp(c, 3.6f, 4.6f)
        val burst = ramp(c, 4.6f, 7.4f)
        val born = ramp(c, 7f, 9f)
        val r = u * 0.2f
        if (c < 4.6f) {
            val size = r * (0.8f + 0.6f * swell) * (1f - crush * 0.88f) + sin(t * 12f) * 3f * d * swell
            val color = if (swell < 0.6f) GOLD else RED
            glow(canvas, cx, cy, size * 3f, color)
            canvas.drawCircle(cx, cy, size, paint(color))
            glow(canvas, cx, cy, size, WHITE, (120 + 135 * crush).toInt())
            for (i in 0 until 70) {
                val a = noise(i) * TAU + t * 0.6f
                val p = (noise(i + 2) + t * (0.3f + crush)) % 1f
                val far = size + u * 0.55f * (1f - p)
                canvas.drawLine(cx + cos(a) * far, cy + sin(a) * far, cx + cos(a) * (far + 9f * d), cy + sin(a) * (far + 9f * d), stroke(color, (p * 230).toInt(), 2f))
            }
        } else {
            val fade = 1f - burst
            val out = 1f - (1f - burst) * (1f - burst)
            for (i in 0 until 3) {
                canvas.drawCircle(cx, cy, u * (0.9f - i * 0.2f) * out, stroke(intArrayOf(CYAN, VIOLET, PINK)[i], (255 * fade).toInt(), 7f - i * 2f))
            }
            for (i in 0 until 180) {
                val a = noise(i + 11) * TAU
                val far = u * (0.15f + noise(i + 13) * 1.0f) * out
                canvas.drawLine(
                    cx + cos(a) * far * 0.88f, cy + sin(a) * far * 0.88f, cx + cos(a) * far, cy + sin(a) * far,
                    stroke(if (i % 4 == 0) WHITE else if (i % 2 == 0) GOLD else PINK, (255 * fade).toInt(), 2.2f)
                )
            }
            glow(canvas, cx, cy, u * 0.8f * out, VIOLET, (150 * (1f - born)).toInt())
            // The spinning remnant, then a new star gathering.
            canvas.save()
            canvas.rotate(t * 200f, cx, cy)
            beam(canvas, cx, cy - u * 0.34f, cx, cy + u * 0.34f, CYAN, 2.4f, (255 * (1f - born)).toInt())
            canvas.restore()
            glow(canvas, cx, cy, r * (0.5f + born * 1.9f), if (born > 0f) GOLD else WHITE)
            canvas.drawCircle(cx, cy, r * 0.8f * born, paint(GOLD))
        }
        val flash = 1f - abs(c - 4.66f) / 0.22f
        if (flash > 0f) canvas.drawColor(tint(WHITE, (flash * 210).toInt()))
    }
}
