package com.doomsday.launcher.wallpaper

import com.doomsday.launcher.ui.tr
import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import com.doomsday.launcher.incursion.IncursionClock
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val TAU = (2.0 * PI).toFloat()
private const val HALF_PI = (PI / 2.0).toFloat()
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

private const val RINGS = 34
private const val SECTORS = 84
private const val SUN_X = -0.74f
private const val SUN_Y = -0.30f
private const val SUN_Z = 0.60f
private const val GRID = 36
private const val CHUNKS = 34
/** Distance shown at the widest separation: about that of the Moon. */
private const val FAR_KM = 384_400

private fun ramp(value: Float, from: Float, to: Float): Float {
    val x = ((value - from) / (to - from)).coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

private fun argb(a: Float, r: Float, g: Float, b: Float) = Color.argb(
    (a * 255f).toInt().coerceIn(0, 255), (r * 255f).toInt().coerceIn(0, 255),
    (g * 255f).toInt().coerceIn(0, 255), (b * 255f).toInt().coerceIn(0, 255)
)

/** The satellite pictures of Earth, decoded once and shared by every scene. */
internal class EarthMaps(val night: Bitmap, val clouds: Bitmap, val shadows: Bitmap, val cracks: Bitmap)

/** Glowing fracture lines, used where the crust is breaking. */
private fun cracks(width: Int): Bitmap {
    val height = width / 2
    val pixels = IntArray(width * height)
    for (py in 0 until height) {
        val lat = HALF_PI - (py + 0.5f) / height * PI.toFloat()
        val y = sin(lat)
        val ring = cos(lat)
        for (px in 0 until width) {
            val lon = px * TAU / width
            val x = cos(lon) * ring
            val z = sin(lon) * ring
            val wide = abs(fbm(x * 3.1f + 7f, y * 3.1f, z * 3.1f) - 0.5f)
            val fine = abs(fbm(x * 8f, y * 8f + 3f, z * 8f) - 0.5f)
            val glow = max((1f - wide * 22f).coerceIn(0f, 1f), (1f - fine * 26f).coerceIn(0f, 1f) * 0.7f)
            pixels[py * width + px] = argb(1f, glow, glow * glow * 0.55f, glow * glow * glow * 0.2f)
        }
    }
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

/**
 * A copy of a picture with its colours mixed by [m] (rows of red, green, blue and an added amount).
 * The mixing is baked in because colour filters do not draw reliably on a mesh.
 */
private fun recoloured(source: Bitmap, m: FloatArray): Bitmap {
    val pixels = IntArray(source.width * source.height)
    source.getPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
    for (i in pixels.indices) {
        val r = (pixels[i] shr 16) and 0xFF
        val g = (pixels[i] shr 8) and 0xFF
        val b = pixels[i] and 0xFF
        val red = (m[0] * r + m[1] * g + m[2] * b + m[3]).toInt().coerceIn(0, 255)
        val green = (m[4] * r + m[5] * g + m[6] * b + m[7]).toInt().coerceIn(0, 255)
        val blue = (m[8] * r + m[9] * g + m[10] * b + m[11]).toInt().coerceIn(0, 255)
        pixels[i] = (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
    }
    return Bitmap.createBitmap(pixels, source.width, source.height, Bitmap.Config.ARGB_8888)
}

/** The same cloud shapes in black, for the shadow they cast on the ground. */
private fun shade(cloud: Bitmap): Bitmap {
    val pixels = IntArray(cloud.width * cloud.height)
    cloud.getPixels(pixels, 0, cloud.width, 0, 0, cloud.width, cloud.height)
    for (i in pixels.indices) pixels[i] = ((pixels[i] ushr 24) * 9 / 20) shl 24
    return Bitmap.createBitmap(pixels, cloud.width, cloud.height, Bitmap.Config.ARGB_8888)
}

/** Cloud cover arrives as grey levels; turn brightness into transparency. */
private fun veil(grey: Bitmap): Bitmap {
    val pixels = IntArray(grey.width * grey.height)
    grey.getPixels(pixels, 0, grey.width, 0, 0, grey.width, grey.height)
    for (i in pixels.indices) pixels[i] = ((pixels[i] and 0xFF) shl 24) or 0x00FFFFFF
    return Bitmap.createBitmap(pixels, grey.width, grey.height, Bitmap.Config.ARGB_8888)
}

/**
 * The visible half of a globe as a fine mesh. Every point knows which place on the map it shows,
 * so the surface is a true sphere, and turning it is just sliding the map underneath.
 */
private class Sphere {
    private val count = SECTORS * (RINGS * 2 - 1) * 3
    /** Positions on a circle of radius one. */
    val points = FloatArray(count * 2)
    private val depth = FloatArray(count)
    private val lon = FloatArray(count)
    private val lat = FloatArray(count)
    private val texture = FloatArray(count * 2)
    val sunlit = IntArray(count * 2)
    val cityNight = IntArray(count * 2)
    val heat = IntArray(count * 2)

    init {
        var n = 0
        fun add(ring: Int, sector: Int) {
            val radius = sin(ring.toFloat() / RINGS * HALF_PI)
            val angle = sector * TAU / SECTORS
            val x = cos(angle) * radius
            val y = sin(angle) * radius
            val z = sqrt(max(0f, 1f - radius * radius))
            points[n * 2] = x
            points[n * 2 + 1] = y
            depth[n] = z
            // Lean the axis towards the viewer and to one side.
            val tilt = 0.41f
            val roll = -0.28f
            val rx = x * cos(roll) - y * sin(roll)
            val ry = x * sin(roll) + y * cos(roll)
            val up = -ry * cos(tilt) + z * sin(tilt)
            val front = ry * sin(tilt) + z * cos(tilt)
            lat[n] = asin(up.coerceIn(-1f, 1f))
            lon[n] = atan2(rx, front)
            n++
        }
        for (ring in 0 until RINGS) {
            for (s in 0 until SECTORS) {
                if (ring > 0) {
                    add(ring, s); add(ring + 1, s); add(ring, s + 1)
                }
                add(ring, s + 1); add(ring + 1, s); add(ring + 1, s + 1)
            }
        }
        // Triangles that cross the edge of the map must not stretch back across it.
        for (t in 0 until count / 3) {
            val first = lon[t * 3]
            for (k in 1..2) {
                val i = t * 3 + k
                while (lon[i] - first > PI) lon[i] -= TAU
                while (first - lon[i] > PI) lon[i] += TAU
            }
        }
        val length = sqrt(SUN_X * SUN_X + SUN_Y * SUN_Y + SUN_Z * SUN_Z)
        for (i in 0 until count) {
            val light = (points[i * 2] * SUN_X + points[i * 2 + 1] * SUN_Y + depth[i] * SUN_Z) / length
            val day = ramp(light, -0.1f, 0.65f)
            // Sunlight reddens as it skims along the line between day and night.
            val high = ramp(light, 0f, 0.4f)
            sunlit[i] = argb(
                1f, 0.012f + day, 0.016f + day * (0.7f + 0.3f * high), 0.03f + day * (0.52f + 0.48f * high)
            )
            val dark = 1f - ramp(light, -0.12f, 0.12f)
            cityNight[i] = argb(1f, dark, dark, dark)
        }
    }

    fun air(tint: Int): IntArray {
        val haze = IntArray(count * 2)
        val length = sqrt(SUN_X * SUN_X + SUN_Y * SUN_Y + SUN_Z * SUN_Z)
        for (i in 0 until count) {
            val light = (points[i * 2] * SUN_X + points[i * 2 + 1] * SUN_Y + depth[i] * SUN_Z) / length
            val rim = (1f - depth[i]).pow(2.2f) * (0.04f + 0.96f * ramp(light, -0.25f, 0.55f))
            haze[i] = (tint and 0x00FFFFFF) or ((rim.coerceIn(0f, 0.95f) * 255).toInt() shl 24)
        }
        return haze
    }

    /** Lights the fractures within [reach] radians of the point of impact. */
    fun burn(hx: Float, hy: Float, hz: Float, reach: Float, strength: Float) {
        for (i in 0 until count) {
            val near = points[i * 2] * hx + points[i * 2 + 1] * hy + depth[i] * hz
            // A cheap stand-in for the angle from the impact point.
            val angle = (1f - near) * 1.3f + (1f - near.coerceAtLeast(0f)) * 0.3f
            val v = ((reach - angle) * 2.2f).coerceIn(0f, 1f) * strength
            heat[i] = argb(1f, v, v, v)
        }
    }

    /** Where on a map [width] by [height] each point falls, after turning by [turn] of a circle. */
    fun map(width: Int, height: Int, turn: Float, mirror: Boolean): FloatArray {
        val sx = (if (mirror) -width else width) / TAU
        val offset = turn * width + width * 1.5f
        for (i in 0 until count) {
            texture[i * 2] = lon[i] * sx + offset
            texture[i * 2 + 1] = (0.5f - lat[i] / PI.toFloat()) * height
        }
        return texture
    }
}

/** One planet's surface cut into small pieces, grouped into the slabs it first breaks into. */
private class Rubble(seed: Int) {
    val corners: FloatArray
    val middle: FloatArray
    val slab: IntArray
    val slabs = FloatArray(CHUNKS * 2)
    val count: Int

    init {
        val random = Random(seed)
        val grid = Array((GRID + 1) * (GRID + 1)) { i ->
            val step = 2f / GRID
            var x = -1f + (i % (GRID + 1)) * step + (random.nextFloat() - 0.5f) * step * 0.8f
            var y = -1f + (i / (GRID + 1)) * step + (random.nextFloat() - 0.5f) * step * 0.8f
            val far = sqrt(x * x + y * y)
            if (far > 1f) {
                x /= far
                y /= far
            }
            floatArrayOf(x, y)
        }
        for (c in 0 until CHUNKS) {
            val a = random.nextFloat() * TAU
            val r = sqrt(random.nextFloat())
            slabs[c * 2] = cos(a) * r
            slabs[c * 2 + 1] = sin(a) * r
        }
        val triangles = ArrayList<FloatArray>()
        fun add(a: Int, b: Int, c: Int) {
            val t = floatArrayOf(grid[a][0], grid[a][1], grid[b][0], grid[b][1], grid[c][0], grid[c][1])
            val area = (t[2] - t[0]) * (t[5] - t[1]) - (t[4] - t[0]) * (t[3] - t[1])
            if (abs(area) > 0.0002f) triangles.add(t)
        }
        for (row in 0 until GRID) {
            for (col in 0 until GRID) {
                val i = row * (GRID + 1) + col
                add(i, i + 1, i + GRID + 1)
                add(i + 1, i + GRID + 2, i + GRID + 1)
            }
        }
        count = triangles.size
        corners = FloatArray(count * 6)
        middle = FloatArray(count * 2)
        slab = IntArray(count)
        triangles.forEachIndexed { i, t ->
            t.copyInto(corners, i * 6)
            val x = (t[0] + t[2] + t[4]) / 3f
            val y = (t[1] + t[3] + t[5]) / 3f
            middle[i * 2] = x
            middle[i * 2 + 1] = y
            var best = 0
            var near = 9f
            for (c in 0 until CHUNKS) {
                val gap = (slabs[c * 2] - x).pow(2) + (slabs[c * 2 + 1] - y).pow(2)
                if (gap < near) {
                    near = gap
                    best = c
                }
            }
            slab[i] = best
        }
    }
}

/**
 * Two Earths that close in on each other along a straight line and destroy each other at the set
 * time. [override] lets the alert screen and previews use their own moment, over [overrideSpan] seconds.
 */
internal class IncursionScene(
    private val worlds: Worlds,
    private val override: (() -> Float?)? = null,
    private val overrideSpan: Float = 3600f
) : LayeredScene() {
    private val globe = Sphere()
    private val rubble = arrayOf(Rubble(3), Rubble(8))
    private val snapshots = arrayOfNulls<Bitmap>(2)
    private val soft = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glows = HashMap<Int, Shader>()
    private val brushes = HashMap<String, Paint>()
    private val add = PorterDuffXfermode(PorterDuff.Mode.ADD)
    private val plain = Paint(Paint.ANTI_ALIAS_FLAG)
    private val flare = Paint().apply { xfermode = add }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-condensed", Typeface.NORMAL)
        letterSpacing = 0.12f
    }
    private val disc = Path()
    private val piecePoints = FloatArray(GRID * GRID * 2 * 6)
    private val pieceTexture = FloatArray(GRID * GRID * 2 * 6)
    private val pieceShade = IntArray(GRID * GRID * 2 * 6)
    private val pieceGlow = IntArray(GRID * GRID * 2 * 6)

    private val hazes = arrayOfNulls<IntArray>(2)
    private var r1 = 0f
    private var r2 = 0f
    private var now = 0f
    // The line of approach, fixed for the whole countdown.
    private val ax = 0.30f
    private val ay = 0.954f

    override fun paintStill(canvas: Canvas) {
        val random = Random(worlds.ordinal + 200)
        // A faint galaxy band across the sky.
        repeat(90) {
            val f = random.nextFloat()
            val x = w * f
            val y = h * (0.78f - f * 0.55f) + (random.nextFloat() - 0.5f) * h * 0.12f
            val radius = w * (0.06f + random.nextFloat() * 0.16f)
            paint.color = Color.WHITE
            paint.shader = glow(x, y, radius, if (it % 3 == 0) 0x0C9C7BFF else if (it % 3 == 1) 0x0A7FA8FF else 0x08D9A27A)
            canvas.drawCircle(x, y, radius, paint)
        }
        paint.shader = null
        repeat(4200) {
            val f = random.nextFloat()
            paint.color = Color.argb(20 + random.nextInt(100), 220, 228, 255)
            canvas.drawCircle(
                w * f, h * (0.78f - f * 0.55f) + (random.nextFloat() - 0.5f) * (random.nextFloat()) * h * 0.22f,
                0.4f * d, paint
            )
        }
        // Stars in their real spread of colours, most of them faint.
        val tints = intArrayOf(0xFFBFD4FF.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFF2D6.toInt(), 0xFFFFCF9A.toInt())
        repeat(900) {
            val bright = random.nextFloat().pow(5f)
            paint.color = tints[random.nextInt(tints.size)]
            paint.alpha = (50 + 205 * bright).toInt()
            canvas.drawCircle(random.nextFloat() * w, random.nextFloat() * h, (0.35f + bright * 1.3f) * d, paint)
        }
        // The distant sun that lights both worlds.
        paint.color = Color.WHITE
        paint.shader = glow(-w * 0.04f, h * 0.36f, w * 0.6f, 0x70FFE6BC)
        canvas.drawCircle(-w * 0.04f, h * 0.36f, w * 0.6f, paint)
        paint.shader = null
    }

    override fun prepare() {
        r1 = w * 0.34f
        r2 = w * 0.27f
        snapshots.fill(null)
        // Decoding the pictures takes a moment, so keep it off the screen's thread.
        val job = { load(worlds.name, surface(0), surface(1)) }
        if (maps == null || skins["${worlds.name}-1"] == null) {
            if (background) thread(priority = Thread.NORM_PRIORITY - 1) { job() } else job()
        }
    }

    /** A soft round light that adds to whatever is behind it. */
    private fun light(canvas: Canvas, x: Float, y: Float, radius: Float, tint: Int, alpha: Int, glowing: Boolean = true) {
        if (alpha <= 0 || radius <= 0f) return
        soft.shader = glows.getOrPut(tint) {
            RadialGradient(
                0f, 0f, 100f,
                intArrayOf(tint or (0xFF shl 24), (tint and 0x00FFFFFF) or (0x60 shl 24), tint and 0x00FFFFFF),
                floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
            )
        }
        soft.alpha = alpha.coerceAtMost(255)
        soft.xfermode = if (glowing) add else null
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(radius / 100f, radius / 100f)
        canvas.drawCircle(0f, 0f, 100f, soft)
        canvas.restore()
    }

    /** A paint that wraps one map round the sphere. */
    private fun brush(name: String, map: Bitmap, glowing: Boolean = false): Paint =
        brushes.getOrPut(name) {
            Paint(Paint.FILTER_BITMAP_FLAG).apply {
                shader = BitmapShader(map, Shader.TileMode.REPEAT, Shader.TileMode.CLAMP)
                if (glowing) xfermode = add
            }
        }

    private fun tone(rr: Float, rg: Float, rb: Float, gr: Float, gg: Float, gb: Float, br: Float, bg: Float, bb: Float) =
        floatArrayOf(rr, rg, rb, 0f, gr, gg, gb, 0f, br, bg, bb, 0f)

    /** The first world of the classic pair is our own Earth, untouched. */
    private fun surface(which: Int): FloatArray = when (worlds) {
        Worlds.EARTH_RED ->
            if (which == 0) tone(1.22f, 0f, 0f, 0f, 1.22f, 0f, 0f, 0f, 1.25f)
            else tone(1.3f, 0.45f, 0f, 0.14f, 0.5f, 0f, 0f, 0.05f, 0.35f)
        Worlds.EMERALD_VIOLET ->
            if (which == 0) tone(0.3f, 0.2f, 0f, 0.2f, 1.25f, 0.2f, 0f, 0.3f, 0.6f)
            else tone(0.8f, 0.25f, 0.2f, 0f, 0.55f, 0.1f, 0.35f, 0.2f, 1.25f)
        Worlds.ICE_FIRE ->
            if (which == 0) tone(0.55f, 0.6f, 0.2f, 0.3f, 0.95f, 0.3f, 0.3f, 0.5f, 1.3f)
            else tone(1.4f, 0.6f, 0f, 0.15f, 0.45f, 0f, 0f, 0f, 0.2f)
        Worlds.DOOM_GIANT ->
            if (which == 0) tone(0.25f, 0.25f, 0f, 0.25f, 0.65f, 0.1f, 0.1f, 0.25f, 0.35f)
            else tone(1.2f, 0.5f, 0f, 0.55f, 0.75f, 0f, 0.1f, 0.2f, 0.45f)
    }

    private fun mesh(canvas: Canvas, texture: FloatArray?, colors: IntArray, paint: Paint) {
        canvas.drawVertices(
            Canvas.VertexMode.TRIANGLES, globe.points.size, globe.points, 0,
            texture, 0, colors, 0, null, 0, 0, paint
        )
    }

    /** One planet, centred on x, y: ground, cloud shadows, clouds, city lights and air. */
    private fun planet(canvas: Canvas, which: Int, x: Float, y: Float, r: Float) {
        val air = if (which == 0) worlds.air else worlds.air2
        val earth = maps
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(r, r)
        val day = skins["${worlds.name}-$which"]
        if (earth == null || day == null) {
            plain.color = if (which == 0) worlds.sea else worlds.sea2
            canvas.drawCircle(0f, 0f, 1f, plain)
        } else {
            val mirror = which == 1
            val turn = (now * (if (which == 0) 0.006f else 0.0045f) + if (which == 0) 0.12f else 0.55f) % 1f
            val cloudTurn = (turn + now * 0.0016f + which * 0.3f) % 1f
            mesh(canvas, globe.map(day.width, day.height, turn, mirror), globe.sunlit, brush("day$which", day))
            val cloud = earth.clouds
            val shadow = earth.shadows
            canvas.save()
            canvas.translate(-SUN_X * 0.012f, -SUN_Y * 0.012f)
            mesh(canvas, globe.map(shadow.width, shadow.height, cloudTurn, mirror), globe.sunlit, brush("shadow", shadow))
            canvas.restore()
            mesh(canvas, globe.map(cloud.width, cloud.height, cloudTurn, mirror), globe.sunlit, brush("cloud", cloud))
            val night = earth.night
            mesh(canvas, globe.map(night.width, night.height, turn, mirror), globe.cityNight, brush("night", night, true))
        }
        plain.color = Color.WHITE
        mesh(canvas, null, hazes[which] ?: globe.air(air).also { hazes[which] = it }, plain)
        canvas.restore()
    }

    /** Magma showing through the fractures, spreading from where the other world strikes. */
    private fun fractures(canvas: Canvas, which: Int, x: Float, y: Float, r: Float, reach: Float, strength: Float) {
        val earth = maps ?: return
        if (strength <= 0f) return
        val sign = if (which == 0) 1f else -1f
        globe.burn(sign * ax * 0.92f, sign * ay * 0.92f, 0.39f, reach, strength)
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(r, r)
        val lava = earth.cracks
        mesh(canvas, globe.map(lava.width, lava.height, 0.2f + which * 0.4f, false), globe.heat, brush("lava", lava, true))
        canvas.restore()
    }

    private fun world(canvas: Canvas, which: Int, x: Float, y: Float, r: Float, heat: Float) {
        val air = if (which == 0) worlds.air else worlds.air2
        // The thin shell of air standing just off the edge of the planet.
        light(canvas, x + SUN_X * r * 0.07f, y + SUN_Y * r * 0.07f, r * 1.13f, air, 90, glowing = false)
        canvas.save()
        if (heat > 0f) {
            // Each world's gravity draws the other out into a slight egg shape.
            val angle = atan2(ay, ax) * 180f / PI.toFloat()
            canvas.rotate(angle, x, y)
            canvas.scale(1f + 0.07f * heat * heat, 1f - 0.03f * heat * heat, x, y)
            canvas.rotate(-angle, x, y)
        }
        disc.reset()
        disc.addCircle(x, y, r, Path.Direction.CW)
        canvas.clipPath(disc)
        planet(canvas, which, x, y, r)
        if (heat > 0.25f) {
            val e = ramp(heat, 0.25f, 1f)
            fractures(canvas, which, x, y, r, e * 1.1f, e * (0.85f + 0.15f * sin(now * 7f)))
        }
        canvas.restore()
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

    override fun animate(canvas: Canvas, t: Float) {
        val left = if (override != null) override.invoke() else IncursionClock.remaining()
        val cx = w / 2f
        val cy = h * 0.5f
        now = t
        if (left != null && left <= 0f && left > -600f) {
            val p = -left
            canvas.save()
            if (p < 3.5f) {
                val shake = 8f * d * (1f - p / 3.5f)
                canvas.translate(sin(t * 61f) * shake, cos(t * 71f) * shake)
            }
            impact(canvas, p)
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
        world(canvas, 0, cx - ax * d1, cy - ay * d1, r1, heat)
        world(canvas, 1, cx + ax * d2, cy + ay * d2, r2, heat)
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
        canvas.drawText(tr("SEPARATION"), x, h * 0.715f, label)
        label.alpha = 255
        label.textSize = w * 0.052f
        canvas.drawText(tr("%,d KM".format(km)), x, h * 0.745f, label)
        label.alpha = 180
        label.textSize = w * 0.03f
        canvas.drawText(tr("IMPACT IN") + " %d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60), x, h * 0.77f, label)
    }

    /** In the last two minutes air and rock are dragged across the gap between the worlds. */
    private fun tides(canvas: Canvas, t: Float, space: Float, heat: Float) {
        val cx = w / 2f
        val cy = h * 0.5f
        light(canvas, cx, cy, w * (0.04f + 0.13f * heat), 0xFF8A40, (120 * heat * heat).toInt())
        val count = (320 * heat).toInt()
        for (i in 0 until count) {
            val sign = if (i % 2 == 0) -1f else 1f
            val p = (noise(i) + t * (0.08f + noise(i + 3) * 0.2f)) % 1f
            val side = (noise(i + 7) - 0.5f) * w * 0.36f * (1f - p) * (1f - p * 0.4f)
            val along = sign * (space / 2f) * (1f - p * 1.3f)
            val x = cx + ax * along - ay * side
            val y = cy + ay * along + ax * side
            paint.color = if (i % 6 == 0) 0xFFFFC27A.toInt() else 0xFF8C7468.toInt()
            paint.alpha = (230 * sin(p * PI.toFloat())).toInt().coerceIn(0, 255)
            canvas.drawCircle(x, y, (0.35f + noise(i + 11).pow(3) * 2.2f) * d, paint)
        }
    }

    private fun snapshot(which: Int, r: Float): Bitmap {
        snapshots[which]?.let { return it }
        val size = (r * 2f).toInt().coerceIn(2, 720)
        val image = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        val half = size / 2f
        canvas.clipPath(Path().apply { addCircle(half, half, half, Path.Direction.CW) })
        planet(canvas, which, half, half, half)
        if (maps != null && skins["${worlds.name}-$which"] != null) snapshots[which] = image
        return image
    }

    /**
     * The surface comes apart. A shock runs through each world from the point of contact, so the
     * near side goes first; big slabs tear away and then crumble into smaller and smaller rock.
     */
    private fun debris(canvas: Canvas, which: Int, x: Float, y: Float, r: Float, broken: Float) {
        val pieces = rubble[which]
        val image = snapshot(which, r)
        val half = image.width / 2f
        val cx = w / 2f
        val cy = h * 0.5f
        var n = 0
        for (i in 0 until pieces.count) {
            val c = pieces.slab[i]
            val sx = x + pieces.slabs[c * 2] * r
            val sy = y + pieces.slabs[c * 2 + 1] * r
            val mx = x + pieces.middle[i * 2] * r
            val my = y + pieces.middle[i * 2 + 1] * r
            val reached = sqrt((mx - cx) * (mx - cx) + (my - cy) * (my - cy)) / r
            val age = max(0f, broken - reached * 0.75f)
            var dx = sx - cx
            var dy = sy - cy
            val far = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
            dx /= far
            dy /= far
            // Most material is flung out sideways from between the two worlds.
            val across = if (-dx * ay + dy * ax >= 0f) 1f else -1f
            dx += -ay * across * 0.7f
            dy += ax * across * 0.7f
            val speed = r * (0.35f + noise(c + which * 50) * 0.55f + 0.55f / (0.45f + far / r))
            val travel = speed * (1f - exp(-age * 0.3f)) * 1.25f + r * 0.012f * age
            val spin = (noise(c + 9 + which * 31) - 0.5f) * 0.22f * min(age, 20f)
            val cs = cos(spin)
            val sn = sin(spin)
            val crumble = min(age * 0.085f, 1.1f)
            val ox = (mx - sx) * (1f + crumble * (0.3f + noise(i + 3)))
            val oy = (my - sy) * (1f + crumble * (0.3f + noise(i + 4)))
            val scatter = r * 0.02f * min(age, 25f)
            val px = sx + dx * travel + ox * cs - oy * sn + (noise(i + 100) - 0.5f) * scatter
            val py = sy + dy * travel + ox * sn + oy * cs + (noise(i + 200) - 0.5f) * scatter
            val shrink = 1f / (1f + age * 0.11f * (0.2f + noise(i + 5) * 2f))
            val rock = 1f - 0.72f * ramp(age, 0.3f, 9f)
            val shade = argb(1f, rock, rock * 0.94f, rock * 0.9f)
            val hot = ramp(age, 0f, 0.35f) * exp(-age * 0.17f) * (0.3f + 0.7f * exp(-reached * 0.6f))
            val vein = if (noise(i + 300) > 0.72f) 1f else 0.4f
            for (k in 0 until 3) {
                val vx = x + pieces.corners[i * 6 + k * 2] * r - mx
                val vy = y + pieces.corners[i * 6 + k * 2 + 1] * r - my
                piecePoints[n] = px + (vx * cs - vy * sn) * shrink
                piecePoints[n + 1] = py + (vx * sn + vy * cs) * shrink
                pieceTexture[n] = half + pieces.corners[i * 6 + k * 2] * half
                pieceTexture[n + 1] = half + pieces.corners[i * 6 + k * 2 + 1] * half
                // One corner burns hotter than the others, so each rock has a molten edge.
                val v = hot * vein * if (k == i % 3) 1.35f else 0.5f
                pieceShade[n / 2] = shade
                pieceGlow[n / 2] = argb(1f, v, v * v * 0.6f, v * v * v * 0.3f)
                n += 2
            }
        }
        val skin = brushes.getOrPut("piece$which") { Paint(Paint.FILTER_BITMAP_FLAG) }
        if (skin.shader == null || skinOf[which] !== image) {
            skin.shader = BitmapShader(image, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            skinOf[which] = image
        }
        canvas.drawVertices(Canvas.VertexMode.TRIANGLES, n, piecePoints, 0, pieceTexture, 0, pieceShade, 0, null, 0, 0, skin)
        flare.color = Color.WHITE
        canvas.drawVertices(Canvas.VertexMode.TRIANGLES, n, piecePoints, 0, null, 0, pieceGlow, 0, null, 0, 0, flare)
    }

    private val skinOf = arrayOfNulls<Bitmap>(2)

    private fun impact(canvas: Canvas, p: Float) {
        val cx = w / 2f
        val cy = h * 0.5f
        val axis = atan2(ay, ax) * 180f / PI.toFloat()
        // The worlds plough into each other before they give way.
        val press = ramp(p, 0f, 1.3f) * w * 0.19f
        val broken = p - 1.1f
        // What is left of the two cores falls together into one molten body.
        val born = ramp(p, 4f, 22f)
        if (born > 0f) {
            val r = w * (0.07f + 0.12f * born)
            light(canvas, cx, cy, r * 3f, 0xFF5A14, (170 * born).toInt())
            canvas.save()
            disc.reset()
            disc.addCircle(cx, cy, r, Path.Direction.CW)
            canvas.clipPath(disc)
            plain.color = 0xFF2A0A04.toInt()
            plain.alpha = (255 * born).toInt()
            canvas.drawCircle(cx, cy, r, plain)
            plain.alpha = 255
            fractures(canvas, 0, cx, cy, r, 4f, born * (0.85f + 0.15f * sin(now * 2.3f)))
            light(canvas, cx - r * 0.2f, cy - r * 0.2f, r * 0.9f, 0xFF7A22, (130 * born).toInt())
            canvas.restore()
        }
        for (which in 0 until 2) {
            val r = if (which == 0) r1 else r2
            val sign = if (which == 0) -1f else 1f
            val x = cx + sign * ax * (r - press)
            val y = cy + sign * ay * (r - press)
            if (broken <= 0f) {
                world(canvas, which, x, y, r, 1f)
                disc.reset()
                disc.addCircle(x, y, r, Path.Direction.CW)
                canvas.save()
                canvas.clipPath(disc)
                fractures(canvas, which, x, y, r, 1.1f + p * 1.2f, 1f)
                canvas.restore()
            } else {
                debris(canvas, which, x, y, r, broken)
            }
        }
        // The blazing seam where the two surfaces grind together, stretched across the line of impact.
        val seam = ramp(p, 0f, 0.25f) * exp(-max(0f, p - 1.3f) * 0.75f)
        canvas.save()
        canvas.rotate(axis, cx, cy)
        canvas.scale(0.42f, 1f, cx, cy)
        light(canvas, cx, cy, w * (0.16f + min(p, 4f) * 0.22f), 0xFF8A2A, (255 * seam).toInt())
        light(canvas, cx, cy, w * (0.1f + min(p, 3f) * 0.13f), 0xFFF6DC, (255 * seam).toInt())
        canvas.restore()
        // Fireball, then a long cooling glow.
        val fire = ramp(p, 0.8f, 1.5f) * exp(-max(0f, p - 1.5f) * 0.3f)
        light(canvas, cx, cy, w * (0.22f + min(p, 7f) * 0.1f), 0xC8420E, (230 * fire).toInt())
        light(canvas, cx, cy, w * (0.12f + min(p, 4f) * 0.07f), 0xFFC070, (255 * fire * fire).toInt())
        // Vapour and dust, thrown out in a flat sheet and slowly thinning.
        val dust = ramp(p, 1.1f, 2.4f) * exp(-max(0f, p - 2.4f) * 0.09f)
        if (dust > 0.02f) {
            val grow = 1f - exp(-max(0f, broken) * 0.35f)
            for (i in 0 until 70) {
                val side = if (i % 2 == 0) 1f else -1f
                val out = (noise(i + 700) * 0.95f + 0.05f) * w * 0.85f * grow * side
                val off = (noise(i + 800) - 0.5f) * w * 0.3f * grow * (1f - noise(i + 700) * 0.6f)
                val x = cx - ay * out + ax * off
                val y = cy + ax * out + ay * off
                val size = w * (0.04f + noise(i + 900) * 0.11f) * (0.6f + grow)
                // Dark smoke hides what is behind it; the hotter clumps glow.
                if (i % 3 == 0) light(canvas, x, y, size, 0x2A1812, (120 * dust).toInt(), glowing = false)
                else light(canvas, x, y, size, if (i % 3 == 1) 0x8A3214 else 0x4A2A20, (105 * dust).toInt())
            }
        }
        // Glowing sparks fired out of the collision, fastest along the sheet.
        if (p > 0.5f && p < 20f) {
            val age = p - 0.5f
            val fade = (1f - p / 20f)
            flare.strokeCap = Paint.Cap.ROUND
            for (i in 0 until 520) {
                val a = noise(i + 300) * TAU
                val along = cos(a) * w * (0.06f + noise(i + 500).pow(2) * 0.3f)
                val side = sin(a) * w * (0.1f + noise(i + 600).pow(2) * 0.8f)
                val vx = ax * along - ay * side
                val vy = ay * along + ax * side
                val gone = (1f - exp(-age * 0.45f)) * 2f + age * 0.02f
                val tail = gone - 0.16f * exp(-age * 0.35f) - 0.006f
                flare.color = if (i % 7 == 0) 0xFFFFF4DC.toInt() else if (i % 3 == 0) 0xFFFFB25A.toInt() else 0xFFD8521A.toInt()
                flare.alpha = (255 * fade).toInt()
                flare.strokeWidth = (0.4f + noise(i).pow(3) * 1.8f) * d
                canvas.drawLine(cx + vx * tail, cy + vy * tail, cx + vx * gone, cy + vy * gone, flare)
            }
        }
        // The blast wave, seen almost edge on.
        val wave = (p - 1.2f) / 3f
        if (wave > 0f && wave < 1f) {
            canvas.save()
            canvas.rotate(axis, cx, cy)
            val wide = w * 1.5f * (1f - (1f - wave) * (1f - wave))
            line.color = 0xFFCFE4FF.toInt()
            line.alpha = ((1f - wave) * 170).toInt()
            line.strokeWidth = (1.5f + 9f * wave) * d
            canvas.drawOval(cx - wide * 0.3f, cy - wide, cx + wide * 0.3f, cy + wide, line)
            line.alpha = ((1f - wave) * 50).toInt()
            line.strokeWidth = (8f + 30f * wave) * d
            canvas.drawOval(cx - wide * 0.28f, cy - wide * 0.96f, cx + wide * 0.28f, cy + wide * 0.96f, line)
            canvas.restore()
        }
        // The blinding flash as the cores meet.
        if (p in 0.95f..2.1f) {
            val flash = if (p < 1.15f) (p - 0.95f) / 0.2f else (2.1f - p) / 0.95f
            light(canvas, cx, cy, h * 0.9f, 0xFFF4E0, (255 * flash.coerceIn(0f, 1f)).toInt())
        }
    }

    companion object {
        /** Off in tests, so the planets are ready on the first frame. */
        @Volatile var background = true
        /** Set once when the app starts. */
        @Volatile var assets: AssetManager? = null
        @Volatile private var maps: EarthMaps? = null

        /** Earth in the colours of each universe asked for so far. */
        private val skins = ConcurrentHashMap<String, Bitmap>()

        @Synchronized
        private fun load(name: String, first: FloatArray, second: FloatArray) {
            val source = assets ?: return
            fun read(file: String) = source.open("earth/$file.jpg").use { BitmapFactory.decodeStream(it) }
            runCatching {
                if (maps == null) {
                    // Keep only the warm lights of the night picture.
                    val lights = floatArrayOf(2.6f, 0f, -1.3f, -6f, 0f, 2.2f, -1.2f, -6f, 0.5f, 0f, 0f, -6f)
                    val dark = Bitmap.createScaledBitmap(read("night"), 1024, 512, true)
                    val cloud = veil(read("clouds"))
                    maps = EarthMaps(
                        recoloured(dark, lights), cloud,
                        shade(Bitmap.createScaledBitmap(cloud, 1024, 512, true)), cracks(768)
                    )
                }
                if (skins["$name-1"] == null) {
                    // Only one pair of universes is on show at a time; let the others go.
                    if (skins.size >= 4) skins.clear()
                    val day = read("day")
                    skins["$name-0"] = recoloured(day, first)
                    skins["$name-1"] = recoloured(day, second)
                }
            }
        }
    }
}
