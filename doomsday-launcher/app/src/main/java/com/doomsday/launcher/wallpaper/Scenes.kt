package com.doomsday.launcher.wallpaper

import com.doomsday.launcher.ui.ThemeState
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private const val TAU = (2.0 * PI).toFloat()
private const val EMERALD = 0xFF00FF88.toInt()
private const val CYAN = 0xFF00E5FF.toInt()
private const val EMBER = 0xFFFF7A2F.toInt()
private const val PALE = 0xFFEFFFF8.toInt()

const val WALL_LAUNCHER = "launcher"

/** Each realm keeps its own home and lock choices. */
fun wallKey(base: String) = if (ThemeState.moon) "${base}Moon" else base

fun homeChoice(context: android.content.Context): String =
    context.getSharedPreferences("doomsday", android.content.Context.MODE_PRIVATE)
        .getString(wallKey("wallHome"), null) ?: WALL_LAUNCHER

/** The lock screen's own picture. It never follows the home screen. */
fun lockChoice(context: android.content.Context): String {
    val saved = context.getSharedPreferences("doomsday", android.content.Context.MODE_PRIVATE)
        .getString(wallKey("wallLock"), null)
    return Wallpaper.entries.firstOrNull { it.id == saved }?.id
        ?: if (ThemeState.moon) Wallpaper.MOON.id else Wallpaper.CITY.id
}

/** Every wallpaper that can be picked. */
enum class Wallpaper(val id: String, val label: String) {
    MOON("moon", "Khonshu Night Sky"),
    INC_EARTH("incursion1", "Incursion: Earth vs Red"),
    INC_VIOLET("incursion2", "Incursion: Emerald vs Violet"),
    INC_ICE("incursion3", "Incursion: Ice vs Fire"),
    INC_DOOM("incursion4", "Incursion: Doom vs Giant"),
    BLACKHOLE("blackhole", "Black Hole"),
    WORMHOLE("wormhole", "Wormhole"),
    HOLO("holo", "Hologram Planet"),
    MEGACITY("megacity", "Megacity 2099"),
    THRUSTER("thruster", "Starship Thruster"),
    FUSION("fusion", "Fusion Reactor"),
    CORE("core", "Containment Core"),
    CITY("city", "Eclipse City"),
    WORLDS("worlds", "Colliding Worlds"),
    PORTAL("portal", "Portal Vortex"),
    STORM("storm", "Emerald Storm"),
    HEX("hex", "Hex Shield"),
    WARP("warp", "Warp Speed"),
    CIRCUIT("circuit", "Circuit Grid"),
    CRIMSON("crimson", "Crimson Eclipse"),
    AURORA("aurora", "Aurora"),
    HORIZON("horizon", "Neon Horizon"),
    METEOR("meteor", "Meteor Shower"),
    GEARS("gears", "Time Gears"),
    HELIX("helix", "Energy Helix"),
    RADAR("radar", "Radar Sweep"),
    PLASMA("plasma", "Plasma Orbs"),
    CRYSTAL("crystal", "Crystal Field"),
    GYRO("gyro", "Gyro Rings"),
    WEB("web", "Star Web"),
    MOLTEN("molten", "Molten Cracks");

    fun create(): Scene = when (this) {
        MOON -> MoonScene()
        INC_EARTH -> IncursionScene(Worlds.EARTH_RED)
        INC_VIOLET -> IncursionScene(Worlds.EMERALD_VIOLET)
        INC_ICE -> IncursionScene(Worlds.ICE_FIRE)
        INC_DOOM -> IncursionScene(Worlds.DOOM_GIANT)
        BLACKHOLE -> BlackHoleScene()
        WORMHOLE -> WormholeScene()
        HOLO -> HoloGlobeScene()
        MEGACITY -> MegacityScene()
        THRUSTER -> ThrusterScene()
        FUSION -> FusionScene()
        CORE -> CoreScene()
        CITY -> CityScene()
        WORLDS -> WorldsScene()
        PORTAL -> PortalScene()
        STORM -> StormScene()
        HEX -> HexShieldScene()
        WARP -> WarpScene()
        CIRCUIT -> CircuitScene()
        CRIMSON -> CrimsonScene()
        AURORA -> AuroraScene()
        HORIZON -> HorizonScene()
        METEOR -> MeteorScene()
        GEARS -> GearScene()
        HELIX -> HelixScene()
        RADAR -> RadarScene()
        PLASMA -> PlasmaScene()
        CRYSTAL -> CrystalScene()
        GYRO -> GyroScene()
        WEB -> WebScene()
        MOLTEN -> MoltenScene()
    }

    companion object {
        fun of(id: String?) = entries.firstOrNull { it.id == id } ?: CORE
    }
}

interface Scene {
    fun build(width: Float, height: Float, density: Float)

    /** [t] is in seconds; [intro] runs from 0 to 1 as the screen wakes. */
    fun render(canvas: Canvas, t: Float, intro: Float, battery: Int)
}

private class CoreScene : Scene {
    private val core = CoreRenderer()
    override fun build(width: Float, height: Float, density: Float) = core.build(width, height, density)
    override fun render(canvas: Canvas, t: Float, intro: Float, battery: Int) =
        core.render(canvas, t, intro, battery)
}

/** Heavy artwork is painted once into a bitmap; each frame only adds light movement on top. */
internal abstract class LayeredScene : Scene {
    protected var w = 0f
    protected var h = 0f
    protected var d = 1f
    private var still: Bitmap? = null
    protected val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    protected val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    override fun build(width: Float, height: Float, density: Float) {
        w = width
        h = height
        d = density
        val bitmap = Bitmap.createBitmap(width.toInt(), height.toInt(), Bitmap.Config.ARGB_8888)
        paintStill(Canvas(bitmap))
        still = bitmap
        prepare()
    }

    override fun render(canvas: Canvas, t: Float, intro: Float, battery: Int) {
        canvas.drawColor(Color.BLACK)
        still?.let { canvas.drawBitmap(it, 0f, 0f, null) }
        animate(canvas, t)
        if (intro < 1f) canvas.drawColor(Color.argb(((1f - intro) * 255).toInt(), 0, 0, 0))
    }

    protected abstract fun paintStill(canvas: Canvas)
    protected open fun prepare() {}
    protected abstract fun animate(canvas: Canvas, t: Float)

    protected fun glow(x: Float, y: Float, radius: Float, tint: Int) = RadialGradient(
        x, y, radius,
        intArrayOf(tint, tint and 0x40FFFFFF, Color.TRANSPARENT),
        floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
    )

    protected fun stars(canvas: Canvas, count: Int, random: Random) {
        repeat(count) {
            paint.color = Color.argb(30 + random.nextInt(180), 210, 255, 240)
            canvas.drawCircle(
                random.nextFloat() * w, random.nextFloat() * h,
                (0.3f + random.nextFloat() * random.nextFloat() * 1.7f) * d, paint
            )
        }
    }

    protected fun noise(seed: Int): Float {
        val value = sin(seed * 12.9898f) * 43758.547f
        return value - floor(value)
    }
}

/** A list of drifting sparks that rise and fade, computed from the time alone. */
internal class Embers(count: Int, seed: Int) {
    private val random = Random(seed)
    private val x = FloatArray(count) { random.nextFloat() }
    private val phase = FloatArray(count) { random.nextFloat() }
    private val speed = FloatArray(count) { 0.03f + random.nextFloat() * 0.08f }

    fun draw(canvas: Canvas, paint: Paint, t: Float, w: Float, top: Float, bottom: Float, d: Float, tint: Int) {
        paint.color = tint
        for (i in x.indices) {
            val p = (phase[i] + t * speed[i]) % 1f
            val px = x[i] * w + sin(t * 0.8f + i) * 9f * d
            paint.alpha = (sin(p * PI.toFloat()) * 210).toInt().coerceIn(0, 255)
            canvas.drawCircle(px, bottom - (bottom - top) * p, (0.8f + i % 3 * 0.6f) * d, paint)
        }
    }
}

private class CityScene : LayeredScene() {
    private val embers = Embers(60, 4)
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun paintStill(canvas: Canvas) = drawLockArt(canvas, w, h, d)

    override fun prepare() {
        val r = w * 0.27f
        halo.shader = RadialGradient(
            w / 2f, h * 0.53f, r * 1.7f,
            intArrayOf(Color.TRANSPARENT, 0x8000FF88.toInt(), Color.TRANSPARENT),
            floatArrayOf(0.55f, 0.6f, 1f), Shader.TileMode.CLAMP
        )
    }

    override fun animate(canvas: Canvas, t: Float) {
        val cx = w / 2f
        val cy = h * 0.53f
        val r = w * 0.27f
        halo.alpha = (150 + 105 * sin(t * 1.7f)).toInt()
        canvas.drawCircle(cx, cy, r * 1.7f, halo)
        val p = (t % 3f) / 3f
        line.color = EMERALD
        line.alpha = ((1f - p) * 150).toInt()
        line.strokeWidth = 2f * d
        canvas.drawCircle(cx, cy, r * (1.02f + p), line)
        line.color = PALE
        line.alpha = 220
        line.strokeWidth = 3f * d
        val box = RectF(cx - r, cy - r, cx + r, cy + r)
        canvas.drawArc(box, (t * 50f) % 360f, 40f, false, line)
        embers.draw(canvas, paint, t, w, h * 0.4f, h, d, 0xFFBEFFDC.toInt())
        // Lightning lights the sky now and then.
        if (t % 4.3f < 0.12f) canvas.drawColor(Color.argb(38, 120, 255, 190))
    }
}

private class WorldsScene : LayeredScene() {
    private val embers = Embers(70, 9)
    private val seam = Paint(Paint.ANTI_ALIAS_FLAG)
    private val crack = Path()

    override fun paintStill(canvas: Canvas) {
        val random = Random(77)
        stars(canvas, 480, random)
        planet(canvas, w * 0.08f, h * 0.30f, w * 0.52f, EMERALD, random)
        planet(canvas, w * 0.96f, h * 0.74f, w * 0.62f, EMBER, random)
    }

    private fun planet(canvas: Canvas, x: Float, y: Float, r: Float, tint: Int, random: Random) {
        paint.color = Color.WHITE
        paint.shader = glow(x, y, r * 1.5f, tint and 0x90FFFFFF.toInt())
        canvas.drawCircle(x, y, r * 1.5f, paint)
        // Lit on the side facing the collision.
        paint.shader = RadialGradient(
            x + (w / 2f - x) * 0.55f, y + (h * 0.52f - y) * 0.55f, r * 1.5f,
            intArrayOf(tint, 0xFF06120E.toInt(), Color.BLACK),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawCircle(x, y, r, paint)
        paint.shader = null
        repeat(70) {
            val a = random.nextFloat() * TAU
            val far = random.nextFloat() * r * 0.92f
            paint.color = Color.argb(20 + random.nextInt(60), 0, 0, 0)
            canvas.drawCircle(x + cos(a) * far, y + sin(a) * far, (2f + random.nextFloat() * 14f) * d, paint)
        }
        line.color = tint
        line.alpha = 200
        line.strokeWidth = 2f * d
        canvas.drawCircle(x, y, r, line)
    }

    override fun prepare() {
        seam.shader = glow(w / 2f, h * 0.52f, w * 0.42f, 0xFFE8FFF2.toInt())
        crack.reset()
        crack.moveTo(0f, h * 0.60f)
        for (i in 1..16) {
            crack.lineTo(w * i / 16f, h * (0.60f - 0.16f * i / 16f) + (noise(i * 3) - 0.5f) * 46f * d)
        }
    }

    override fun animate(canvas: Canvas, t: Float) {
        seam.alpha = (170 + 70 * sin(t * 2.3f)).toInt()
        canvas.drawCircle(w / 2f, h * 0.52f, w * 0.42f, seam)
        line.color = EMERALD
        line.alpha = (90 + 60 * sin(t * 3f)).toInt()
        line.strokeWidth = 9f * d
        canvas.drawPath(crack, line)
        line.color = PALE
        line.alpha = 235
        line.strokeWidth = 1.6f * d
        canvas.drawPath(crack, line)
        val p = (t % 2.6f) / 2.6f
        line.alpha = ((1f - p) * 120).toInt()
        canvas.drawCircle(w / 2f, h * 0.52f, w * 0.75f * p, line)
        // Debris thrown out from the impact.
        for (i in 0 until 34) {
            val q = (noise(i) + t * (0.04f + noise(i + 50) * 0.08f)) % 1f
            val a = noise(i + 100) * TAU
            val x = w / 2f + cos(a) * w * 0.8f * q
            val y = h * 0.52f + sin(a) * w * 0.8f * q
            paint.color = if (i % 2 == 0) EMERALD else EMBER
            paint.alpha = ((1f - q) * 230).toInt()
            canvas.drawCircle(x, y, (1f + noise(i + 7) * 3f) * d, paint)
        }
        embers.draw(canvas, paint, t, w, 0f, h, d, PALE)
    }
}

private class PortalScene : LayeredScene() {
    private var arms: Bitmap? = null
    private val spin = Matrix()
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)

    override fun paintStill(canvas: Canvas) = stars(canvas, 300, Random(12))

    override fun prepare() {
        val size = (w * 1.3f).toInt()
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val c = size / 2f
        val random = Random(31)
        paint.color = Color.WHITE
        paint.shader = glow(c, c, c, 0xB000FF88.toInt())
        canvas.drawCircle(c, c, c, paint)
        paint.shader = null
        repeat(900) {
            val arm = random.nextInt(5)
            val far = 0.2f + random.nextFloat() * random.nextFloat() * 0.8f
            val a = arm * TAU / 5f + far * 4.6f + (random.nextFloat() - 0.5f) * 0.45f
            val box = RectF(c - c * far, c - c * far, c + c * far, c + c * far)
            line.color = when (random.nextInt(8)) {
                0 -> PALE
                1, 2 -> CYAN
                else -> EMERALD
            }
            line.alpha = ((1.05f - far) * (60 + random.nextInt(170))).toInt().coerceIn(0, 255)
            line.strokeWidth = (0.6f + random.nextFloat() * 2.6f) * d
            canvas.drawArc(box, a * 360f / TAU, 8f + random.nextFloat() * 24f, false, line)
        }
        arms = bitmap
    }

    override fun animate(canvas: Canvas, t: Float) {
        val image = arms ?: return
        val cx = w / 2f
        val cy = h * 0.52f
        val half = image.width / 2f
        for (layer in 0 until 2) {
            spin.reset()
            spin.postTranslate(-half, -half)
            spin.postRotate((-t * (26f + layer * 22f)) % 360f)
            val scale = 1f - layer * 0.38f
            spin.postScale(scale, scale)
            spin.postTranslate(cx, cy)
            canvas.drawBitmap(image, spin, smooth)
        }
        for (i in 0 until 60) {
            val q = (noise(i) + t * (0.12f + noise(i + 3) * 0.16f)) % 1f
            val far = w * 0.7f * (1f - q)
            val a = noise(i + 9) * TAU - q * 5f
            paint.color = PALE
            paint.alpha = (q * 230).toInt()
            canvas.drawCircle(cx + cos(a) * far, cy + sin(a) * far, (0.7f + q * 1.6f) * d, paint)
        }
        paint.color = Color.BLACK
        paint.alpha = 255
        val core = w * 0.11f * (1f + 0.05f * sin(t * 2f))
        canvas.drawCircle(cx, cy, core, paint)
        line.color = PALE
        line.alpha = 255
        line.strokeWidth = 2.4f * d
        canvas.drawCircle(cx, cy, core, line)
    }
}

private class StormScene : LayeredScene() {
    private val bolt = Path()
    private val drops = FloatArray(110 * 4)

    override fun paintStill(canvas: Canvas) {
        val random = Random(55)
        repeat(150) {
            val x = random.nextFloat() * w
            val y = random.nextFloat() * random.nextFloat() * h * 0.6f
            val r = w * (0.08f + random.nextFloat() * 0.22f)
            paint.color = Color.WHITE
            paint.shader = glow(x, y, r, Color.argb(34, 30, 150 + random.nextInt(90), 115))
            canvas.drawCircle(x, y, r, paint)
        }
        paint.shader = null
        // A lone tower for the lightning to find.
        val tower = Path().apply {
            moveTo(w * 0.36f, h)
            lineTo(w * 0.44f, h * 0.76f)
            lineTo(w * 0.47f, h * 0.77f)
            lineTo(w * 0.50f, h * 0.66f)
            lineTo(w * 0.53f, h * 0.77f)
            lineTo(w * 0.57f, h * 0.75f)
            lineTo(w * 0.65f, h)
            close()
        }
        paint.color = 0xFF03100B.toInt()
        canvas.drawPath(tower, paint)
        line.color = EMERALD
        line.alpha = 130
        line.strokeWidth = 1.2f * d
        canvas.drawPath(tower, line)
    }

    override fun animate(canvas: Canvas, t: Float) {
        for (i in 0 until drops.size / 4) {
            val p = (noise(i) + t * (0.7f + noise(i + 2) * 0.5f)) % 1f
            val x = noise(i + 5) * w * 1.2f - p * w * 0.2f
            val y = p * h
            drops[i * 4] = x
            drops[i * 4 + 1] = y
            drops[i * 4 + 2] = x - 4f * d
            drops[i * 4 + 3] = y + 20f * d
        }
        line.color = 0xFF7FFFC4.toInt()
        line.alpha = 70
        line.strokeWidth = d
        canvas.drawLines(drops, line)

        val cycle = t % 2.4f
        if (cycle > 0.35f) return
        val strike = (t / 2.4f).toInt()
        val flicker = (cycle * 24f).toInt()
        if (flicker % 3 == 1) return
        canvas.drawColor(Color.argb((60 * (1f - cycle / 0.35f)).toInt(), 90, 255, 170))
        val startX = w * (0.15f + noise(strike * 3) * 0.7f)
        var x = startX
        bolt.reset()
        bolt.moveTo(x, -10f)
        val steps = 14
        for (i in 1..steps) {
            val f = i / steps.toFloat()
            x = startX + (w / 2f - startX) * f +
                if (i == steps) 0f else (noise(strike * 31 + i + flicker) - 0.5f) * w * 0.14f
            val y = h * 0.66f * f
            bolt.lineTo(x, y)
            if (i % 4 == 2) {
                val side = if (noise(strike + i) > 0.5f) 1f else -1f
                bolt.lineTo(x + side * w * 0.13f, y + h * 0.05f)
                bolt.lineTo(x + side * w * 0.17f, y + h * 0.10f)
                bolt.moveTo(x, y)
            }
        }
        line.color = EMERALD
        line.alpha = 90
        line.strokeWidth = min(12f * d, w * 0.04f)
        canvas.drawPath(bolt, line)
        line.color = PALE
        line.alpha = 245
        line.strokeWidth = 2f * d
        canvas.drawPath(bolt, line)
    }
}
