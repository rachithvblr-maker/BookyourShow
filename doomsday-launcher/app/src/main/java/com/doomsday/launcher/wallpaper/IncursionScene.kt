package com.doomsday.launcher.wallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.doomsday.launcher.incursion.IncursionClock
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val TAU = (2.0 * PI).toFloat()

/** Colours of one pair of worlds. */
enum class Worlds(
    val sea: Int, val land: Int, val cloud: Int, val air: Int,
    val sea2: Int, val land2: Int, val cloud2: Int, val air2: Int
) {
    EARTH_RED(
        0xFF0B3D91.toInt(), 0xFF2E8B45.toInt(), 0xFFE8F4FF.toInt(), 0xFF4DA8FF.toInt(),
        0xFF5A1208.toInt(), 0xFFC4521C.toInt(), 0xFFFFB27A.toInt(), 0xFFFF5A2A.toInt()
    ),
    EMERALD_VIOLET(
        0xFF03261A.toInt(), 0xFF12A866.toInt(), 0xFFB8FFE0.toInt(), 0xFF00FF88.toInt(),
        0xFF1C0B3A.toInt(), 0xFF7A3FD6.toInt(), 0xFFE0C8FF.toInt(), 0xFF9D6BFF.toInt()
    ),
    ICE_FIRE(
        0xFF1C4F6E.toInt(), 0xFFBFE9F5.toInt(), 0xFFFFFFFF.toInt(), 0xFF7FE6FF.toInt(),
        0xFF1A0503.toInt(), 0xFFFF6A00.toInt(), 0xFF3A2A28.toInt(), 0xFFFF3D00.toInt()
    ),
    DOOM_GIANT(
        0xFF0C1210.toInt(), 0xFF3C4A45.toInt(), 0xFF00E676.toInt(), 0xFF00E676.toInt(),
        0xFF6B4A1E.toInt(), 0xFFD9A85C.toInt(), 0xFFFFE9C2.toInt(), 0xFFFFC857.toInt()
    )
}

private fun hash(x: Int, y: Int, z: Int): Float {
    var n = x * 374761393 + y * 668265263 + z * 1442695041
    n = (n xor (n ushr 13)) * 1274126177
    return ((n xor (n ushr 16)) and 0xFFFF) / 65535f
}

private fun valueNoise(x: Float, y: Float, z: Float): Float {
    val ix = floor(x).toInt()
    val iy = floor(y).toInt()
    val iz = floor(z).toInt()
    var fx = x - ix
    var fy = y - iy
    var fz = z - iz
    fx = fx * fx * (3f - 2f * fx)
    fy = fy * fy * (3f - 2f * fy)
    fz = fz * fz * (3f - 2f * fz)
    fun mix(a: Float, b: Float, f: Float) = a + (b - a) * f
    return mix(
        mix(mix(hash(ix, iy, iz), hash(ix + 1, iy, iz), fx), mix(hash(ix, iy + 1, iz), hash(ix + 1, iy + 1, iz), fx), fy),
        mix(mix(hash(ix, iy, iz + 1), hash(ix + 1, iy, iz + 1), fx), mix(hash(ix, iy + 1, iz + 1), hash(ix + 1, iy + 1, iz + 1), fx), fy),
        fz
    )
}

private fun fbm(x: Float, y: Float, z: Float): Float {
    var sum = 0f
    var scale = 1f
    var weight = 0.5f
    repeat(4) {
        sum += valueNoise(x * scale, y * scale, z * scale) * weight
        scale *= 2.1f
        weight *= 0.5f
    }
    return sum / 0.9375f
}

private fun blend(a: Int, b: Int, f: Float): Int {
    val t = f.coerceIn(0f, 1f)
    return Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt()
    )
}

private const val STRIPS = 28

/** A world's surface, unwrapped so it can turn. Repeats once so any window of it can be drawn. */
private fun surface(size: Int, sea: Int, land: Int, cloud: Int, seed: Float): Bitmap {
    val around = size * 2
    val pixels = IntArray(around * 2 * size)
    for (py in 0 until size) {
        val y = (py + 0.5f) / size * 2f - 1f
        val ring = sqrt(1f - y * y)
        for (px in 0 until around) {
            val lon = px * TAU / around
            val x = cos(lon) * ring
            val z = sin(lon) * ring
            val ground = fbm(x * 2.2f + seed, y * 2.2f, z * 2.2f)
            var tone = if (ground > 0.52f) {
                blend(land, sea, (0.6f - ground) * 6f)
            } else {
                blend(sea, Color.BLACK, (0.45f - ground) * 2f)
            }
            val puff = fbm(x * 3.4f - seed, y * 6f, z * 3.4f + seed)
            if (puff > 0.55f) tone = blend(tone, cloud, (puff - 0.55f) * 4f)
            pixels[py * around * 2 + px] = tone
            pixels[py * around * 2 + px + around] = tone
        }
    }
    return Bitmap.createBitmap(pixels, around * 2, size, Bitmap.Config.ARGB_8888)
}

/** Night side and atmosphere, laid over the turning surface. [lx],[ly] point towards the light. */
private fun shade(size: Int, air: Int, lx: Float, ly: Float): Bitmap {
    val pixels = IntArray(size * size)
    val half = size / 2f
    val lz = 0.55f
    val length = sqrt(lx * lx + ly * ly + lz * lz)
    for (py in 0 until size) {
        for (px in 0 until size) {
            val x = (px + 0.5f - half) / half
            val y = (py + 0.5f - half) / half
            val square = x * x + y * y
            if (square > 1f) continue
            val z = sqrt(1f - square)
            val light = ((x * lx + y * ly + z * lz) / length).coerceIn(0f, 1f)
            val dark = 1f - (0.08f + light * 1.05f).coerceAtMost(1f)
            val rim = ((1f - z).pow(3) * (0.35f + light)).coerceIn(0f, 1f)
            val alpha = rim + dark * (1f - rim)
            val tone = if (alpha <= 0f) 0 else blend(Color.BLACK, air, rim / alpha)
            val edge = ((1f - sqrt(square)) * half).coerceIn(0f, 1f)
            pixels[py * size + px] = (tone and 0x00FFFFFF) or ((alpha * edge * 255).toInt() shl 24)
        }
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
}

/**
 * Two worlds that close in on each other and shatter at the set time, never before.
 * [override] lets the alert screen and previews use their own moment.
 */
internal class IncursionScene(private val worlds: Worlds, private val override: (() -> Float?)? = null) : LayeredScene() {
    private val skins = arrayOfNulls<Bitmap>(2)
    private val shades = arrayOfNulls<Bitmap>(2)
    private val strip = android.graphics.Rect()
    private val target = android.graphics.RectF()
    private val disc = Path()
    private var spin = 0f
    private var ax = 0.447f
    private var ay = 0.894f
    private val shards = ArrayList<Path>()
    private val centres = ArrayList<FloatArray>()
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG)
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    private var r1 = 0f
    private var r2 = 0f

    override fun paintStill(canvas: Canvas) {
        val random = Random(worlds.ordinal + 200)
        repeat(5) {
            val x = random.nextFloat() * w
            val y = random.nextFloat() * h
            val radius = w * (0.3f + random.nextFloat() * 0.4f)
            paint.color = Color.WHITE
            val tint = if (it % 2 == 0) worlds.air else worlds.air2
            paint.shader = glow(x, y, radius, (tint and 0x00FFFFFF) or (38 shl 24))
            canvas.drawCircle(x, y, radius, paint)
        }
        paint.shader = null
        stars(canvas, 520, random)
    }

    override fun prepare() {
        r1 = w * 0.36f
        r2 = w * 0.29f
        val detail = (w * 0.72f).toInt().coerceIn(64, 380)
        skins[0] = surface(detail, worlds.sea, worlds.land, worlds.cloud, 3f)
        skins[1] = surface(detail, worlds.sea2, worlds.land2, worlds.cloud2, 11f)
        shades[0] = shade(detail, worlds.air, 0.6f, 0.75f)
        shades[1] = shade(detail, worlds.air2, -0.6f, -0.75f)
        // Jagged wedges covering a unit circle: an inner and an outer piece for each.
        shards.clear()
        centres.clear()
        val random = Random(5)
        val count = 9
        val angle = FloatArray(count) { (it + random.nextFloat() * 0.6f - 0.3f) * TAU / count }
        val inner = FloatArray(count) { 0.42f + random.nextFloat() * 0.25f }
        for (i in 0 until count) {
            val j = (i + 1) % count
            val a = angle[i]
            val b = if (j == 0) angle[j] + TAU else angle[j]
            shards.add(Path().apply {
                moveTo(0f, 0f)
                lineTo(cos(a) * inner[i], sin(a) * inner[i])
                lineTo(cos(b) * inner[j], sin(b) * inner[j])
                close()
            })
            val m = (a + b) / 2f
            centres.add(floatArrayOf(cos(m) * 0.33f, sin(m) * 0.33f))
            shards.add(Path().apply {
                moveTo(cos(a) * inner[i], sin(a) * inner[i])
                lineTo(cos(a) * 1.1f, sin(a) * 1.1f)
                lineTo(cos(m) * 1.15f, sin(m) * 1.15f)
                lineTo(cos(b) * 1.1f, sin(b) * 1.1f)
                lineTo(cos(b) * inner[j], sin(b) * inner[j])
                close()
            })
            centres.add(floatArrayOf(cos(m) * 0.78f, sin(m) * 0.78f))
        }
        halo.color = Color.WHITE
    }

    /** Space between the two surfaces. It shrinks all the way and reaches zero only at impact. */
    private fun gap(left: Float?): Float = w * when {
        left == null -> 0.36f
        left > 120f -> 0.14f + 0.30f * ((left - 120f) / total()).coerceIn(0f, 1f)
        left > 0f -> 0.14f * (left / 120f).pow(0.8f)
        else -> 0f
    }

    /** Seconds from setting the time to two minutes before impact. */
    private fun total(): Float =
        if (override != null) 3600f else (IncursionClock.span() - 120f).coerceAtLeast(60f)

    override fun animate(canvas: Canvas, t: Float) {
        val left = if (override != null) override.invoke() else IncursionClock.remaining()
        val cx = w / 2f
        val cy = h * 0.5f
        val after = if (left != null && left <= 0f && left > -600f) -left else null
        val closing = left != null && left > 0f && left <= 120f
        val shake = if (closing) (1f - left!! / 120f) * 4f * d else 0f
        spin = (t * 0.035f) % 1f
        // The pair sways around each other, lining up exactly at the moment of impact.
        val clock = if (left == null) t else if (left > 0f) left % 3600f else 0f
        val angle = 1.107f + 0.34f * sin(clock * TAU / 16f) + 0.08f * sin(clock * TAU / 5f)
        ax = cos(angle)
        ay = sin(angle)
        canvas.save()
        if (shake > 0f) canvas.translate(sin(t * 47f) * shake, cos(t * 53f) * shake)
        if (after != null) {
            if (after < 1.2f) {
                canvas.translate(sin(t * 61f) * 14f * d * (1.2f - after), cos(t * 71f) * 14f * d * (1.2f - after))
            }
            shatter(canvas, after)
        } else {
            val space = gap(left)
            val surge = sin(clock * TAU / 7f) * w * 0.012f * (if (closing) 0f else 1f)
            val d1 = r1 + space / 2f + surge
            val d2 = r2 + space / 2f + surge
            world(canvas, 0, cx - ax * d1, cy - ay * d1, r1, worlds.air)
            world(canvas, 1, cx + ax * d2, cy + ay * d2, r2, worlds.air2)
            if (closing) tension(canvas, t, space, 1f - left!! / 120f)
        }
        canvas.restore()
    }

    private fun world(canvas: Canvas, which: Int, x: Float, y: Float, r: Float, air: Int) {
        halo.shader = glow(x, y, r * 1.35f, (air and 0x00FFFFFF) or (110 shl 24))
        canvas.drawCircle(x, y, r * 1.35f, halo)
        disc.reset()
        disc.addCircle(x, y, r, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(disc)
        globe(canvas, which, x, y, r)
        canvas.restore()
    }

    /** The turning globe, drawn as upright strips so it wraps like a sphere. */
    private fun globe(canvas: Canvas, which: Int, x: Float, y: Float, r: Float) {
        val skin = skins[which] ?: return
        val shadow = shades[which] ?: return
        val around = skin.width / 2
        val turn = if (which == 0) spin else (1f - spin * 0.7f) % 1f
        for (i in 0 until STRIPS) {
            val a = -1f + 2f * i / STRIPS
            val b = -1f + 2f * (i + 1) / STRIPS
            val from = ((asin(a) / TAU + 0.25f + turn) % 1f) * around
            val wide = ((asin(b) - asin(a)) / TAU) * around
            strip.set(from.toInt(), 0, (from + wide).toInt().coerceAtLeast(from.toInt() + 1), skin.height)
            target.set(x + a * r, y - r, x + b * r + 1f, y + r)
            canvas.drawBitmap(skin, strip, target, smooth)
        }
        target.set(x - r, y - r, x + r, y + r)
        canvas.drawBitmap(shadow, null, target, smooth)
    }

    /** Lightning and heat between the surfaces in the last two minutes. */
    private fun tension(canvas: Canvas, t: Float, space: Float, strength: Float) {
        val cx = w / 2f
        val cy = h * 0.5f
        halo.shader = glow(cx, cy, w * (0.1f + 0.25f * strength), ((90 + 150 * strength).toInt() shl 24) or 0xFFF2C8)
        canvas.drawCircle(cx, cy, w * (0.1f + 0.25f * strength), halo)
        val seed = (t * 14f).toInt()
        for (b in 0 until 2 + (strength * 4).toInt()) {
            val side = (noise(seed + b * 9) - 0.5f) * w * 0.3f
            val bolt = Path()
            bolt.moveTo(cx - ax * space / 2f - ay * side, cy - ay * space / 2f + ax * side)
            for (i in 1..6) {
                val f = i / 6f - 0.5f
                val jitter = (noise(seed * 3 + b * 17 + i) - 0.5f) * w * 0.09f
                bolt.lineTo(cx + ax * space * f - ay * (side + jitter), cy + ay * space * f + ax * (side + jitter))
            }
            line.color = worlds.air
            line.alpha = 120
            line.strokeWidth = 6f * d
            canvas.drawPath(bolt, line)
            line.color = Color.WHITE
            line.alpha = 230
            line.strokeWidth = 1.4f * d
            canvas.drawPath(bolt, line)
        }
    }

    private fun shatter(canvas: Canvas, p: Float) {
        val cx = w / 2f
        val cy = h * 0.5f
        // The worlds grind into each other for half a second before breaking.
        val press = (p / 0.5f).coerceAtMost(1f) * w * 0.16f
        val broken = (p - 0.5f).coerceAtLeast(0f)
        // Debris keeps creeping outwards for the whole aftermath.
        val travel = w * (0.55f * (1f - exp(-broken * 0.7f)) + 0.0006f * broken)
        for (which in 0 until 2) {
            val r = if (which == 0) r1 else r2
            val sign = if (which == 0) -1f else 1f
            val x = cx + sign * ax * (r - press)
            val y = cy + sign * ay * (r - press)
            if (broken <= 0f) {
                world(canvas, which, x, y, r, if (which == 0) worlds.air else worlds.air2)
                continue
            }
            shards.forEachIndexed { i, shard ->
                val c = centres[i]
                val px = x + c[0] * r
                val py = y + c[1] * r
                var dx = px - cx
                var dy = py - cy
                val far = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                dx /= far
                dy /= far
                val speed = 0.45f + noise(i + which * 40) + 40f * d / (far + 40f * d)
                canvas.save()
                canvas.translate(dx * travel * speed, dy * travel * speed)
                canvas.rotate((noise(i + 7 + which * 13) - 0.5f) * 90f * broken.coerceAtMost(8f), px, py)
                canvas.translate(x, y)
                canvas.scale(r, r)
                line.color = 0xFFFF8A2A.toInt()
                line.alpha = (255 * exp(-broken * 0.18f)).toInt().coerceIn(40, 255)
                line.strokeWidth = 7f * d / r
                canvas.save()
                canvas.clipPath(shard)
                canvas.save()
                canvas.scale(1f / r, 1f / r)
                canvas.translate(-x, -y)
                canvas.clipPath(disc.apply {
                    reset()
                    addCircle(x, y, r, Path.Direction.CW)
                })
                globe(canvas, which, x, y, r)
                canvas.restore()
                // Molten edges, kept inside the globe.
                canvas.clipPath(Path().apply { addCircle(0f, 0f, 1f, Path.Direction.CW) })
                canvas.drawPath(shard, line)
                canvas.restore()
                canvas.restore()
            }
        }
        // Fireball, shockwaves and sparks from the point of contact.
        val fire = exp(-p * 0.55f)
        halo.shader = glow(cx, cy, w * (0.25f + p.coerceAtMost(2f) * 0.3f), ((250 * fire).toInt() shl 24) or 0xFFB45A)
        canvas.drawCircle(cx, cy, w * (0.25f + p.coerceAtMost(2f) * 0.3f), halo)
        for (i in 0 until 3) {
            val q = (p - 0.45f - i * 0.35f) / 2.2f
            if (q <= 0f || q >= 1f) continue
            line.color = if (i == 1) worlds.air else 0xFFFFF2D0.toInt()
            line.alpha = ((1f - q) * 240).toInt()
            line.strokeWidth = (10f - q * 8f) * d
            canvas.drawCircle(cx, cy, w * 1.4f * q, line)
        }
        if (p > 0.4f && p < 9f) {
            for (i in 0 until 180) {
                val a = noise(i + 300) * TAU
                val far = (p - 0.4f) * w * (0.08f + noise(i + 500) * 0.5f)
                paint.color = if (i % 3 == 0) Color.WHITE else 0xFFFF9A3C.toInt()
                paint.alpha = (255 * (1f - p / 9f)).toInt()
                canvas.drawCircle(cx + cos(a) * far, cy + sin(a) * far, (0.8f + noise(i) * 2.2f) * d, paint)
            }
        }
        if (p in 0.35f..1.4f) {
            val flash = if (p < 0.55f) (p - 0.35f) / 0.2f else (1.4f - p) / 0.85f
            canvas.drawColor(Color.argb((235 * flash).toInt().coerceIn(0, 255), 255, 244, 220))
        }
    }
}
