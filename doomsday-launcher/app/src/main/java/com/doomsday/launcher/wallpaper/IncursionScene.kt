package com.doomsday.launcher.wallpaper

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread
import kotlin.math.max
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

private const val STRIPS = 30
private const val SUN_X = -0.74f
private const val SUN_Y = -0.30f
private const val SUN_Z = 0.60f
/** Distance shown at the widest separation: about that of the Moon. */
private const val FAR_KM = 384_400

/** The pictures that make up one globe: ground, clouds, city lights and the fixed sunlight. */
internal class Planet(val ground: Bitmap, val clouds: Bitmap, val lights: Bitmap, val shade: Bitmap)

/** A surface unwrapped so it can turn, repeated once so any window of it can be drawn. */
private fun unwrapped(size: Int, pixel: (Float, Float, Float) -> Int): Bitmap {
    val around = size * 2
    val pixels = IntArray(around * 2 * size)
    for (py in 0 until size) {
        val y = (py + 0.5f) / size * 2f - 1f
        val ring = sqrt(1f - y * y)
        for (px in 0 until around) {
            val lon = px * TAU / around
            val tone = pixel(cos(lon) * ring, y, sin(lon) * ring)
            pixels[py * around * 2 + px] = tone
            pixels[py * around * 2 + px + around] = tone
        }
    }
    return Bitmap.createBitmap(pixels, around * 2, size, Bitmap.Config.ARGB_8888)
}

/** Continents with warped coastlines, hill shading, dry belts and polar ice. */
private fun height(x: Float, y: Float, z: Float, seed: Float): Float {
    val warp = fbm(x * 3f + seed, y * 3f, z * 3f) - 0.5f
    return fbm(x * 2f + seed + warp * 1.6f, y * 2f + warp, z * 2f + warp * 1.3f) +
        (valueNoise(x * 19f, y * 19f + seed, z * 19f) - 0.5f) * 0.07f
}

private fun ground(size: Int, sea: Int, land: Int, ice: Int, seed: Float) = unwrapped(size) { x, y, z ->
    val level = height(x, y, z, seed)
    var tone = if (level > 0.52f) {
        val dry = fbm(x * 4f - seed, y * 4f, z * 4f)
        var earth = blend(land, blend(land, 0xFFB79A62.toInt(), 0.75f), (dry - 0.45f) * 5f)
        earth = blend(earth, 0xFF3A2C22.toInt(), (level - 0.62f) * 6f)
        // Slopes facing the sun are brighter.
        val slope = level - height(x - 0.014f, y - 0.006f, z + 0.01f, seed)
        blend(earth, if (slope > 0f) Color.WHITE else Color.BLACK, (kotlin.math.abs(slope) * 9f).coerceAtMost(0.45f))
    } else {
        // Shallow water near the coast, deep ocean further out.
        blend(blend(sea, Color.BLACK, 0.45f), blend(sea, 0xFF5FC9D8.toInt(), 0.35f), (level - 0.38f) * 7f)
    }
    val cap = kotlin.math.abs(y) + (level - 0.5f) * 0.6f
    if (cap > 0.8f) tone = blend(tone, ice, (cap - 0.8f) * 9f)
    tone
}

private fun clouds(size: Int, tint: Int, seed: Float) = unwrapped(size) { x, y, z ->
    val swirl = fbm(x * 2.5f - seed, y * 2.5f, z * 2.5f) - 0.5f
    val puff = fbm(x * 3.2f + swirl * 3f, y * 7f + swirl * 2f, z * 3.2f + seed)
    val alpha = ((puff - 0.5f) * 3.6f).coerceIn(0f, 0.92f)
    (tint and 0x00FFFFFF) or ((alpha * 255).toInt() shl 24)
}

private fun cityLights(size: Int, seed: Float) = unwrapped(size) { x, y, z ->
    val town = height(x, y, z, seed) > 0.53f && fbm(x * 9f, y * 9f + seed, z * 9f) > 0.6f
    if (town && valueNoise(x * 110f, y * 110f, z * 110f) > 0.68f) 0xB4FFC878.toInt() else 0
}

/** Night side, sunset band, ocean glint and atmosphere, laid over the turning surface. */
private fun sunlight(size: Int, air: Int): Bitmap {
    val pixels = IntArray(size * size)
    val half = size / 2f
    val length = sqrt(SUN_X * SUN_X + SUN_Y * SUN_Y + SUN_Z * SUN_Z)
    for (py in 0 until size) {
        for (px in 0 until size) {
            val x = (px + 0.5f - half) / half
            val y = (py + 0.5f - half) / half
            val square = x * x + y * y
            if (square > 1f) continue
            val z = sqrt(1f - square)
            val light = (x * SUN_X + y * SUN_Y + z * SUN_Z) / length
            val day = ((light - 0.02f) / 0.72f).coerceIn(0f, 1f)
            val soft = day * day * (3f - 2f * day)
            val dark = 0.97f - 0.97f * soft
            var tone = Color.BLACK
            var alpha = dark
            // Reddened light along the line between day and night.
            val dusk = (1f - kotlin.math.abs(light - 0.08f) * 6f).coerceIn(0f, 1f) * 0.07f
            if (dusk > 0f) {
                tone = blend(tone, 0xFFFF6A2A.toInt(), dusk / (alpha + dusk))
                alpha += dusk * (1f - alpha)
            }
            val rim = ((1f - z).pow(2.4f) * (0.12f + soft)).coerceIn(0f, 0.95f)
            tone = blend(tone, air, rim / (alpha + rim + 0.001f))
            alpha += rim * (1f - alpha)
            val hx = SUN_X / length
            val hy = SUN_Y / length
            val hz = SUN_Z / length + 1f
            val glint = ((x * hx + y * hy + z * hz) / sqrt(hx * hx + hy * hy + hz * hz)).coerceAtLeast(0f).pow(40f) * 0.3f
            if (glint > 0.01f) {
                tone = blend(tone, Color.WHITE, glint / (alpha + glint))
                alpha += glint * (1f - alpha)
            }
            val edge = ((1f - sqrt(square)) * half * 0.8f).coerceIn(0f, 1f)
            pixels[py * size + px] = (tone and 0x00FFFFFF) or ((alpha * edge * 255).toInt() shl 24)
        }
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
}

/**
 * Two worlds that close in on each other along a straight line and break apart at the set time.
 * [override] lets the alert screen and previews use their own moment, over [overrideSpan] seconds.
 */
internal class IncursionScene(
    private val worlds: Worlds,
    private val override: (() -> Float?)? = null,
    private val overrideSpan: Float = 3600f
) : LayeredScene() {
    private val planets = arrayOfNulls<Planet>(2)
    private val snapshots = arrayOfNulls<Bitmap>(2)
    private val shards = ArrayList<Path>()
    private val centres = ArrayList<FloatArray>()
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val soft = Paint(Paint.ANTI_ALIAS_FLAG)
    private val globeShape = Path().apply { addCircle(0f, 0f, 1f, Path.Direction.CW) }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-condensed", Typeface.NORMAL)
        letterSpacing = 0.12f
    }
    private val target = RectF()
    private val disc = Path()
    private val night = Path()
    private val glows = HashMap<Int, Shader>()

    private var r1 = 0f
    private var r2 = 0f
    private var now = 0f
    private val brushes = HashMap<Bitmap, Paint>()
    // The line of approach, fixed for the whole countdown.
    private val ax = 0.30f
    private val ay = 0.954f

    override fun paintStill(canvas: Canvas) {
        val random = Random(worlds.ordinal + 200)
        // A faint galaxy band across the sky.
        repeat(70) {
            val f = random.nextFloat()
            val x = w * f
            val y = h * (0.78f - f * 0.55f) + (random.nextFloat() - 0.5f) * h * 0.12f
            val radius = w * (0.08f + random.nextFloat() * 0.16f)
            paint.color = Color.WHITE
            paint.shader = glow(x, y, radius, if (it % 3 == 0) 0x0E9C7BFF else 0x0C7FA8FF)
            canvas.drawCircle(x, y, radius, paint)
        }
        paint.shader = null
        stars(canvas, 700, random)
        repeat(2600) {
            val f = random.nextFloat()
            paint.color = Color.argb(30 + random.nextInt(90), 220, 228, 255)
            canvas.drawCircle(
                w * f, h * (0.78f - f * 0.55f) + (random.nextFloat() - 0.5f) * (random.nextFloat()) * h * 0.2f,
                0.45f * d, paint
            )
        }
        // The distant sun that lights both worlds.
        paint.color = Color.WHITE
        paint.shader = glow(-w * 0.04f, h * 0.36f, w * 0.55f, 0x80FFE6BC.toInt())
        canvas.drawCircle(-w * 0.04f, h * 0.36f, w * 0.55f, paint)
        paint.shader = null
    }

    override fun prepare() {
        r1 = w * 0.34f
        r2 = w * 0.27f
        val detail = (w * 0.68f).toInt().coerceIn(64, 360)
        planets.fill(null)
        snapshots.fill(null)
        brushes.clear()
        val job = {
            planets[0] = planet(0, detail)
            planets[1] = planet(1, detail)
        }
        // Painting the surfaces takes a moment, so keep it off the screen's thread.
        if (background) thread(priority = Thread.NORM_PRIORITY - 1) { job() } else job()
        buildShards()
    }

    private fun planet(which: Int, size: Int): Planet = cache.getOrPut("${worlds.name}-$which-$size") {
        val first = which == 0
        val seed = if (first) 3f else 11f
        val sea = if (first) worlds.sea else worlds.sea2
        val land = if (first) worlds.land else worlds.land2
        val cloud = if (first) worlds.cloud else worlds.cloud2
        val air = if (first) worlds.air else worlds.air2
        Planet(
            ground(size, sea, land, blend(cloud, Color.WHITE, 0.4f), seed),
            clouds(size * 3 / 4, cloud, seed + 5f),
            cityLights(size, seed),
            sunlight(size, air)
        )
    }

    /** Jagged pieces that fit together exactly into a unit circle. */
    private fun buildShards() {
        shards.clear()
        centres.clear()
        val random = Random(5)
        val count = 11
        val rings = floatArrayOf(0f, 0.36f, 0.7f, 1.12f)
        fun point(radius: Float, angle: Float) = floatArrayOf(cos(angle) * radius, sin(angle) * radius)
        val corners = Array(rings.size) { ring ->
            Array(count) { i ->
                point(
                    rings[ring] * (0.85f + random.nextFloat() * 0.3f),
                    (i + random.nextFloat() * 0.6f - 0.3f) * TAU / count
                )
            }
        }
        fun broken(p: FloatArray, q: FloatArray) = floatArrayOf(
            (p[0] + q[0]) / 2f + (random.nextFloat() - 0.5f) * 0.14f,
            (p[1] + q[1]) / 2f + (random.nextFloat() - 0.5f) * 0.14f
        )
        // Shared edges get one crooked midpoint, used by both neighbours.
        val spokes = Array(rings.size - 1) { ring -> Array(count) { broken(corners[ring][it], corners[ring + 1][it]) } }
        val arcs = Array(rings.size) { ring -> Array(count) { broken(corners[ring][it], corners[ring][(it + 1) % count]) } }
        for (ring in 0 until rings.size - 1) {
            for (i in 0 until count) {
                val j = (i + 1) % count
                val outline = listOf(
                    corners[ring][i], spokes[ring][i], corners[ring + 1][i], arcs[ring + 1][i],
                    corners[ring + 1][j], spokes[ring][j], corners[ring][j], arcs[ring][i]
                )
                shards.add(Path().apply {
                    moveTo(outline[0][0], outline[0][1])
                    for (k in 1 until outline.size) lineTo(outline[k][0], outline[k][1])
                    close()
                })
                centres.add(floatArrayOf(outline.sumOf { it[0].toDouble() }.toFloat() / 8f, outline.sumOf { it[1].toDouble() }.toFloat() / 8f))
            }
        }
    }

    private fun span(): Float = if (override != null) overrideSpan else IncursionClock.span()

    /** Space between the surfaces: always shrinking, faster near the end, zero only at impact. */
    private fun gap(left: Float): Float {
        if (left <= 0f) return 0f
        val total = max(span(), 1f)
        val widest = w * 0.86f
        if (total <= 150f) return widest * (left / total).coerceAtMost(1f).pow(0.8f)
        val finale = w * 0.24f
        return if (left > 120f) {
            finale + (widest - finale) * ((left - 120f) / (total - 120f)).coerceIn(0f, 1f).pow(0.8f)
        } else {
            finale * (left / 120f).pow(0.7f)
        }
    }

    /** A soft round light, drawn from a cached gradient so nothing is created each frame. */
    private fun light(canvas: Canvas, x: Float, y: Float, radius: Float, tint: Int, alpha: Int) {
        if (alpha <= 0 || radius <= 0f) return
        soft.shader = glows.getOrPut(tint) {
            RadialGradient(
                0f, 0f, 100f,
                intArrayOf(tint or (0xFF shl 24), (tint and 0x00FFFFFF) or (0x60 shl 24), tint and 0x00FFFFFF),
                floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
            )
        }
        soft.alpha = alpha.coerceAtMost(255)
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(radius / 100f, radius / 100f)
        canvas.drawCircle(0f, 0f, 100f, soft)
        canvas.restore()
    }

    override fun animate(canvas: Canvas, t: Float) {
        val left = if (override != null) override.invoke() else IncursionClock.remaining()
        val cx = w / 2f
        val cy = h * 0.5f
        now = t
        if (left != null && left <= 0f && left > -600f) {
            val p = -left
            canvas.save()
            if (p < 2f) canvas.translate(sin(t * 61f) * 9f * d * (2f - p), cos(t * 71f) * 9f * d * (2f - p))
            shatter(canvas, p)
            canvas.restore()
            return
        }
        snapshots.fill(null)
        // With no time set, or once it is long past, the two simply hang far apart.
        val counting = left != null && left > 0f
        val space = if (counting) gap(left!!) else w * 0.8f
        val heat = if (counting && left!! <= 120f) 1f - left / 120f else 0f
        val d1 = r1 + space / 2f
        val d2 = r2 + space / 2f
        canvas.save()
        if (heat > 0.5f) canvas.translate(sin(t * 43f) * (heat - 0.5f) * 5f * d, cos(t * 37f) * (heat - 0.5f) * 5f * d)
        world(canvas, 0, cx - ax * d1, cy - ay * d1, r1)
        world(canvas, 1, cx + ax * d2, cy + ay * d2, r2)
        if (heat > 0f) tides(canvas, t, space, heat)
        canvas.restore()
        if (counting) readout(canvas, left!!, space)
    }

    private fun readout(canvas: Canvas, left: Float, space: Float) {
        val km = (space / (w * 0.86f) * FAR_KM).toInt()
        val seconds = kotlin.math.ceil(left).toInt()
        val x = w * 0.06f
        label.color = 0xFFD0D7D4.toInt()
        label.alpha = 180
        label.textSize = w * 0.03f
        canvas.drawText("SEPARATION", x, h * 0.715f, label)
        label.alpha = 255
        label.textSize = w * 0.052f
        canvas.drawText("%,d KM".format(km), x, h * 0.745f, label)
        label.alpha = 180
        label.textSize = w * 0.03f
        canvas.drawText("IMPACT IN %d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60), x, h * 0.77f, label)
    }

    private fun world(canvas: Canvas, which: Int, x: Float, y: Float, r: Float) {
        val air = if (which == 0) worlds.air else worlds.air2
        light(canvas, x + SUN_X * r * 0.12f, y + SUN_Y * r * 0.12f, r * 1.22f, air, 120)
        disc.reset()
        disc.addCircle(x, y, r, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(disc)
        globe(canvas, which, x, y, r)
        canvas.restore()
    }

    /**
     * One turning layer, drawn as upright strips so it wraps like a sphere. The strips are placed
     * by moving the canvas, not by cutting out whole texture pixels, so slow turning stays smooth.
     */
    private fun wrap(canvas: Canvas, image: Bitmap, turn: Float, x: Float, y: Float, r: Float) {
        val brush = brushes.getOrPut(image) {
            Paint(Paint.FILTER_BITMAP_FLAG).apply {
                shader = BitmapShader(image, Shader.TileMode.REPEAT, Shader.TileMode.CLAMP)
            }
        }
        val around = image.width / 2f
        val tall = image.height.toFloat()
        for (i in 0 until STRIPS) {
            val a = -cos(i * PI.toFloat() / STRIPS)
            val b = -cos((i + 1) * PI.toFloat() / STRIPS)
            val from = (asin(a) / TAU + 0.25f + turn) * around
            val wide = ((asin(b) - asin(a)) / TAU) * around
            canvas.save()
            canvas.translate(x + a * r, y - r)
            canvas.scale((b - a) * r / wide, 2f * r / tall)
            canvas.translate(-from, 0f)
            canvas.drawRect(from, 0f, from + wide, tall, brush)
            canvas.restore()
        }
    }

    private fun turnOf(perSecond: Float, start: Float) = (now * perSecond + start) % 1f

    private fun globe(canvas: Canvas, which: Int, x: Float, y: Float, r: Float) {
        val planet = planets[which]
        if (planet == null) {
            paint.color = if (which == 0) worlds.sea else worlds.sea2
            canvas.drawCircle(x, y, r, paint)
            return
        }
        val turn = if (which == 0) turnOf(0.005f, 0f) else turnOf(0.0035f, 0.4f)
        val cloudTurn = if (which == 0) turnOf(0.008f, 0f) else turnOf(0.0056f, 0.2f)
        wrap(canvas, planet.ground, turn, x, y, r)
        wrap(canvas, planet.clouds, cloudTurn, x, y, r)
        target.set(x - r, y - r, x + r, y + r)
        canvas.drawBitmap(planet.shade, null, target, smooth)
        // City lights only show on the night side.
        night.reset()
        night.addCircle(x - SUN_X * r * 1.6f, y - SUN_Y * r * 1.6f, r * 1.2f, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(night)
        wrap(canvas, planet.lights, turn, x, y, r)
        canvas.restore()
    }

    /** In the last two minutes gravity heats the facing sides and tears rock into the gap. */
    private fun tides(canvas: Canvas, t: Float, space: Float, heat: Float) {
        val cx = w / 2f
        val cy = h * 0.5f
        for (which in 0 until 2) {
            val sign = if (which == 0) -1f else 1f
            val r = if (which == 0) r1 else r2
            val px = cx + sign * ax * (space / 2f)
            val py = cy + sign * ay * (space / 2f)
            disc.reset()
            disc.addCircle(cx + sign * ax * (r + space / 2f), cy + sign * ay * (r + space / 2f), r, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(disc)
            light(canvas, px, py, r * (0.35f + 0.6f * heat), 0xFF5A1F, (235 * heat).toInt())
            light(canvas, px, py, r * 0.3f * heat, 0xFFE9B0, (255 * heat).toInt())
            canvas.restore()
        }
        light(canvas, cx, cy, w * (0.05f + 0.16f * heat), 0xFFB060, (150 * heat).toInt())
        // Rock streaming from each world towards the other.
        val count = (150 * heat).toInt()
        for (i in 0 until count) {
            val sign = if (i % 2 == 0) -1f else 1f
            val p = (noise(i) + t * (0.1f + noise(i + 3) * 0.25f)) % 1f
            val side = (noise(i + 7) - 0.5f) * w * 0.34f * (1f - p * 0.75f)
            val along = sign * (space / 2f) * (1f - p * 1.3f)
            val x = cx + ax * along - ay * side
            val y = cy + ay * along + ax * side
            paint.color = if (i % 5 == 0) 0xFFFFD08A.toInt() else 0xFF9A6A52.toInt()
            paint.alpha = (255 * sin(p * PI.toFloat())).toInt().coerceIn(0, 255)
            canvas.drawCircle(x, y, (0.6f + noise(i + 11) * 1.7f) * d, paint)
        }
    }

    private fun snapshot(which: Int, r: Float): Bitmap {
        snapshots[which]?.let { return it }
        val size = (r * 2f).toInt().coerceAtLeast(2)
        val image = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        val half = size / 2f
        canvas.clipPath(Path().apply { addCircle(half, half, half, Path.Direction.CW) })
        globe(canvas, which, half, half, half)
        if (planets[which] != null) snapshots[which] = image
        return image
    }

    private fun shatter(canvas: Canvas, p: Float) {
        val cx = w / 2f
        val cy = h * 0.5f
        // The worlds plough into each other before they give way.
        val press = (p / 0.9f).coerceAtMost(1f) * w * 0.17f
        val broken = (p - 0.9f).coerceAtLeast(0f)
        val travel = w * (0.5f * (1f - exp(-broken * 0.45f)) + 0.0008f * broken)
        val cooling = exp(-broken * 0.12f)
        for (which in 0 until 2) {
            val r = if (which == 0) r1 else r2
            val sign = if (which == 0) -1f else 1f
            val x = cx + sign * ax * (r - press)
            val y = cy + sign * ay * (r - press)
            if (broken <= 0f) {
                world(canvas, which, x, y, r)
                continue
            }
            val image = snapshot(which, r)
            target.set(-1f, -1f, 1f, 1f)
            shards.forEachIndexed { i, shard ->
                val c = centres[i]
                val px = x + c[0] * r
                val py = y + c[1] * r
                var dx = px - cx
                var dy = py - cy
                val far = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                dx /= far
                dy /= far
                // Pieces near the point of contact are thrown hardest.
                val speed = 0.25f + noise(i + which * 40) * 0.9f + 60f * d / (far + 50f * d)
                canvas.save()
                canvas.translate(dx * travel * speed, dy * travel * speed)
                canvas.rotate((noise(i + 7 + which * 13) - 0.5f) * 38f * broken.coerceAtMost(14f), px, py)
                canvas.translate(x, y)
                canvas.scale(r, r)
                canvas.clipPath(shard)
                canvas.clipPath(globeShape)
                canvas.drawBitmap(image, null, target, smooth)
                // Fresh fractures glow and then cool.
                line.color = 0xFFFF5A14.toInt()
                line.alpha = (230 * cooling * (r - far * 0.3f).coerceIn(r * 0.3f, r) / r).toInt()
                line.strokeWidth = 5f * d / r
                canvas.drawPath(shard, line)
                line.color = 0xFFFFE2A8.toInt()
                line.alpha = (220 * cooling * cooling).toInt()
                line.strokeWidth = 2f * d / r
                canvas.drawPath(shard, line)
                canvas.restore()
            }
        }
        if (broken <= 0f) {
            light(canvas, cx, cy, w * (0.12f + p * 0.3f), 0xFFC070, (255 * (p / 0.6f).coerceAtMost(1f)).toInt())
        }
        // Fireball and dust thrown out sideways from the point of contact.
        val fire = exp(-p * 0.32f)
        light(canvas, cx, cy, w * (0.2f + p.coerceAtMost(5f) * 0.11f), 0xFF7A22, (240 * fire).toInt())
        light(canvas, cx, cy, w * (0.1f + p.coerceAtMost(3f) * 0.07f), 0xFFF0C8, (255 * fire * fire).toInt())
        // No dust until the crust gives way.
        val puffs = exp(-broken * 0.22f) * (broken * 3f).coerceAtMost(1f)
        for (i in 0 until 46) {
            val side = if (i % 2 == 0) 1f else -1f
            val out = (noise(i + 700) * 0.9f + 0.1f) * travel * 1.5f * side
            val off = (noise(i + 800) - 0.5f) * travel * 0.7f
            light(
                canvas, cx - ay * out + ax * off, cy + ax * out + ay * off,
                w * (0.03f + noise(i + 900) * 0.1f) * (1f + broken * 0.15f),
                if (i % 3 == 0) 0xFF8A3A else 0x8A6A5A, (105 * puffs).toInt()
            )
        }
        val wave = (p - 0.9f) / 2.6f
        if (wave > 0f && wave < 1f) {
            line.color = 0xFFFFE8C8.toInt()
            line.alpha = ((1f - wave) * 150).toInt()
            line.strokeWidth = (2f + 14f * wave) * d
            canvas.drawCircle(cx, cy, w * 1.3f * wave, line)
        }
        // Hot fragments leave streaks behind them.
        if (p > 0.7f && p < 14f) {
            val age = p - 0.7f
            for (i in 0 until 220) {
                val a = noise(i + 300) * TAU
                val speed = w * (0.05f + noise(i + 500).pow(2) * 0.55f)
                val far = speed * (1f - exp(-age * 0.5f)) * 2f
                val tail = far - speed * 0.12f * exp(-age * 0.5f)
                line.color = if (i % 4 == 0) 0xFFFFF0D0.toInt() else 0xFFFF8A32.toInt()
                line.alpha = (255 * (1f - p / 14f)).toInt()
                line.strokeWidth = (0.6f + noise(i) * 1.6f) * d
                canvas.drawLine(cx + cos(a) * tail, cy + sin(a) * tail, cx + cos(a) * far, cy + sin(a) * far, line)
            }
        }
        if (p in 0.75f..2f) {
            val flash = if (p < 0.95f) (p - 0.75f) / 0.2f else (2f - p) / 1.05f
            canvas.drawColor(Color.argb((230 * flash).toInt().coerceIn(0, 255), 255, 240, 214))
        }
    }

    companion object {
        /** Off in tests, so the planets are ready on the first frame. */
        @Volatile var background = true
        private val cache = ConcurrentHashMap<String, Planet>()
    }
}
