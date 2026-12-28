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
import com.doomsday.launcher.wallpaper.Wallpaper
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

private const val TAU = (2.0 * PI).toFloat()
private const val GREEN = 0xFF00FF88.toInt()
private const val AQUA = 0xFF00E5FF.toInt()
private const val ORANGE = 0xFFFF7A2F.toInt()
private const val RED = 0xFFFF2D55.toInt()
private const val GOLD = 0xFFFFC857.toInt()
private const val VIOLET = 0xFF9D6BFF.toInt()
private const val ICE = 0xFFEFFFF8.toInt()
private const val STEEL = 0xFF4A5E58.toInt()

/** Every charging animation that can be picked. */
enum class ChargeStyle(val id: String, val label: String, val tint: Int) {
    REACTOR("reactor", "Doomsday Core", GREEN),
    STARJUMP("starjump", "Hyperspace Jump", AQUA),
    DYSON("dyson", "Dyson Swarm", 0xFFFFC857.toInt()),
    MECH("mech", "Titan Awakening", RED),
    DEFENSE("defense", "Meteor Defense", GREEN),
    RACER("racer", "Neon Racer", 0xFFFF2D95.toInt()),
    SAUCER("saucer", "Saucer Harvest", GREEN),
    NANO("nano", "Nanobot Morph", AQUA),
    FLEET("fleet", "Fleet Battle", VIOLET),
    ELEVATOR("elevator", "Space Elevator", AQUA),
    TUNNEL("tunnel", "Hyper Tunnel", VIOLET),
    ROCKET("rocket", "Rocket Launch", ORANGE),
    DRAGON("dragon", "Energy Dragon", AQUA),
    TESSERACT("tesseract", "Tesseract", VIOLET),
    TERRAFORM("terraform", "Terraform", GREEN),
    SUPERNOVA("supernova", "Supernova", GOLD),
    TANK("tank", "Liquid Tank", AQUA),
    CELL("cell", "Power Cell", GREEN),
    RING("ring", "Neon Ring", VIOLET),
    LIGHTNING("lightning", "Lightning Strike", AQUA),
    WARP("warp", "Warp Charge", ICE),
    HIVE("hive", "Hex Hive", GOLD),
    TESLA("tesla", "Tesla Coils", VIOLET),
    PORTAL("portal", "Portal Gate", GREEN),
    HELIX("helix", "Helix Stream", AQUA),
    PULSE("pulse", "Sound Pulse", RED),
    BUBBLES("bubbles", "Rising Plasma", GREEN),
    SHIELD("shield", "Shield Assembly", GOLD),
    SOLAR("solar", "Solar Flare", ORANGE),
    ATOM("atom", "Atom Core", AQUA),
    CIRCUIT("circuit", "Circuit Power", GREEN),
    BLACKHOLE("blackhole", "Black Hole Siphon", 0xFFFF8A2A.toInt()),
    WORMHOLE("wormhole", "Wormhole Jump", AQUA),
    HOLO("holo", "Hologram Planet", AQUA),
    THRUSTER("thruster", "Thruster Ignition", AQUA),
    FUSION("fusion", "Fusion Chamber", 0xFFFF2D95.toInt()),
    MEGACITY("megacity", "Megacity Grid", AQUA);

    /** The looping stories drawn by [StoryArt]. */
    val isStory get() = this in STARJUMP..SUPERNOVA

    companion object {
        fun of(id: String?) = entries.firstOrNull { it.id == id } ?: REACTOR
    }
}

/** Draws every style except the reactor, which lives in [ChargingView]. */
class ChargeArt(private val style: ChargeStyle) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val box = RectF()

    /** Some styles reuse a wallpaper scene behind the charge gauge. */
    private val scene = when (style) {
        ChargeStyle.BLACKHOLE, ChargeStyle.WORMHOLE, ChargeStyle.HOLO,
        ChargeStyle.THRUSTER, ChargeStyle.FUSION, ChargeStyle.MEGACITY -> Wallpaper.of(style.id).create()
        else -> null
    }

    private var w = 0f
    private var h = 0f
    private var d = 1f
    private var cx = 0f
    private var cy = 0f
    private var r = 0f

    private val story = if (style.isStory) StoryArt(style) else null

    fun build(width: Float, height: Float, density: Float) {
        story?.build(width, height, density)
        w = width
        h = height
        d = density
        scene?.build(width, height, density)
        cx = w / 2f
        cy = h * 0.44f
        r = min(w * 0.3f, h * 0.17f)
        val tint = style.tint and 0x00FFFFFF
        halo.shader = RadialGradient(
            cx, cy, r * 2.2f,
            intArrayOf(tint or (0x70 shl 24), tint or (0x20 shl 24), Color.TRANSPARENT),
            floatArrayOf(0.2f, 0.6f, 1f), Shader.TileMode.CLAMP
        )
    }

    private fun noise(seed: Int): Float {
        val value = sin(seed * 12.9898f) * 43758.547f
        return value - floor(value)
    }

    private fun color(tint: Int, alpha: Int) = (tint and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

    private fun stroke(tint: Int, alpha: Int, width: Float): Paint {
        line.color = color(tint, alpha)
        line.strokeWidth = width * d
        return line
    }

    private fun paint(tint: Int, alpha: Int = 255): Paint {
        fill.color = color(tint, alpha)
        return fill
    }

    private fun arc(canvas: Canvas, radius: Float, from: Float, sweep: Float, p: Paint) {
        box.set(cx - radius, cy - radius, cx + radius, cy + radius)
        canvas.drawArc(box, from, sweep, false, p)
    }

    private fun bolt(canvas: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, seed: Int, tint: Int, jag: Float) {
        path.reset()
        path.moveTo(x0, y0)
        for (i in 1..9) {
            val f = i / 9f
            val shake = if (i == 9) 0f else (noise(seed + i) - 0.5f) * jag
            path.lineTo(x0 + (x1 - x0) * f + shake, y0 + (y1 - y0) * f + shake * 0.4f)
        }
        canvas.drawPath(path, stroke(tint, 90, 8f))
        canvas.drawPath(path, stroke(ICE, 240, 1.6f))
    }

    private fun hexagon(x: Float, y: Float, radius: Float) {
        path.reset()
        for (i in 0 until 6) {
            val a = i * TAU / 6f - TAU / 4f
            val px = x + cos(a) * radius
            val py = y + sin(a) * radius
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
    }

    /** [level] is 0..100. The percentage text is drawn afterwards by the caller. */
    fun draw(canvas: Canvas, t: Float, level: Int) {
        val tint = if (level < 20) RED else style.tint
        val full = level / 100f
        if (story != null) {
            story.draw(canvas, t, level)
            return
        }
        canvas.drawColor(0xFF010202.toInt())
        canvas.drawCircle(cx, cy, r * 2.2f, halo)
        scene?.render(canvas, t, 1f, level)
        when (style) {
            ChargeStyle.BLACKHOLE, ChargeStyle.WORMHOLE, ChargeStyle.HOLO,
            ChargeStyle.THRUSTER, ChargeStyle.FUSION, ChargeStyle.MEGACITY -> Unit
            ChargeStyle.REACTOR -> Unit
            ChargeStyle.STARJUMP, ChargeStyle.DYSON, ChargeStyle.MECH, ChargeStyle.DEFENSE, ChargeStyle.RACER,
            ChargeStyle.SAUCER, ChargeStyle.NANO, ChargeStyle.FLEET, ChargeStyle.ELEVATOR, ChargeStyle.TUNNEL,
            ChargeStyle.ROCKET, ChargeStyle.DRAGON, ChargeStyle.TESSERACT, ChargeStyle.TERRAFORM,
            ChargeStyle.SUPERNOVA -> Unit
            ChargeStyle.TANK -> {
                val surface = h - h * 0.92f * full
                for (layer in 0 until 3) {
                    path.reset()
                    path.moveTo(0f, h)
                    for (i in 0..30) {
                        val y = surface + sin(i * 0.4f + t * (1.6f + layer * 0.7f) + layer * 2f) * (16f - layer * 3f) * d
                        path.lineTo(w * i / 30f, y + layer * 14f * d)
                    }
                    path.lineTo(w, h)
                    path.close()
                    canvas.drawPath(path, paint(tint, 55 + layer * 25))
                }
                for (i in 0 until 40) {
                    val p = (noise(i) + t * (0.1f + noise(i + 1) * 0.2f)) % 1f
                    canvas.drawCircle(noise(i + 2) * w, h - (h - surface) * p, (2f + noise(i + 3) * 4f) * d, stroke(ICE, 150, 1f))
                }
            }
            ChargeStyle.CELL -> {
                val half = r * 0.75f
                val top = cy - r * 1.55f
                val tall = r * 3.1f
                box.set(cx - half, top, cx + half, top + tall)
                canvas.drawRoundRect(box, 18f * d, 18f * d, stroke(ICE, 220, 3f))
                box.set(cx - half * 0.35f, top - 16f * d, cx + half * 0.35f, top - 4f * d)
                canvas.drawRoundRect(box, 5f * d, 5f * d, paint(ICE))
                val step = (tall - 16f * d) / 10f
                for (i in 0 until 10) {
                    val bottom = top + tall - 8f * d - step * i
                    box.set(cx - half + 9f * d, bottom - step + 5f * d, cx + half - 9f * d, bottom)
                    val on = level >= (i + 1) * 10
                    val next = !on && level >= i * 10
                    val alpha = when {
                        on -> 190 + (65 * sin(t * 4f - i * 0.6f)).toInt()
                        next -> (120 + 120 * sin(t * 6f)).toInt()
                        else -> 25
                    }
                    canvas.drawRoundRect(box, 5f * d, 5f * d, paint(tint, alpha))
                }
            }
            ChargeStyle.RING -> {
                arc(canvas, r * 1.25f, 0f, 360f, stroke(STEEL, 90, 16f))
                arc(canvas, r * 1.25f, -90f, 360f * full, stroke(tint, 70, 30f))
                arc(canvas, r * 1.25f, -90f, 360f * full, stroke(tint, 255, 14f))
                for (i in 0 until 3) {
                    arc(canvas, r * (1.45f + i * 0.14f), t * (60f - i * 40f) + i * 120f, 80f, stroke(if (i == 1) AQUA else tint, 170 - i * 40, 2.5f))
                }
                val a = (full * 360f - 90f) * TAU / 360f
                canvas.drawCircle(cx + cos(a) * r * 1.25f, cy + sin(a) * r * 1.25f, (8f + 3f * sin(t * 5f)) * d, paint(ICE))
            }
            ChargeStyle.LIGHTNING -> {
                val seed = (t * 14f).toInt()
                for (i in 0 until 3) {
                    bolt(canvas, w * noise(seed / 3 + i), 0f, cx + (i - 1) * r * 0.6f, cy - r, seed * 11 + i * 37, tint, w * 0.12f)
                    bolt(canvas, cx, h, cx + (i - 1) * r * 0.8f, cy + r, seed * 7 + i * 53, tint, w * 0.1f)
                }
                canvas.drawCircle(cx, cy, r, paint(Color.BLACK))
                canvas.drawCircle(cx, cy, r, stroke(tint, 255, 3f))
                arc(canvas, r * 0.88f, 90f, 360f * full, stroke(GOLD, 255, 5f))
                if (seed % 17 == 0) canvas.drawColor(color(tint, 30))
            }
            ChargeStyle.WARP -> {
                for (i in 0 until 170) {
                    val p = (noise(i) + t * (0.4f + noise(i + 4) * 0.6f) * (0.5f + full)) % 1f
                    val a = noise(i + 9) * TAU
                    val head = r * 1.05f + h * 0.6f * p * p
                    val tail = head - h * 0.14f * p * p
                    canvas.drawLine(
                        cx + cos(a) * tail, cy + sin(a) * tail, cx + cos(a) * head, cy + sin(a) * head,
                        stroke(if (i % 4 == 0) AQUA else tint, (p * 255).toInt(), 1.6f)
                    )
                }
                canvas.drawCircle(cx, cy, r, stroke(AQUA, 120, 2f))
                arc(canvas, r, -90f, 360f * full, stroke(ICE, 255, 6f))
            }
            ChargeStyle.HIVE -> {
                val size = r * 0.29f
                var index = 0
                val cells = 37
                val lit = level * cells / 100
                // Fill from the bottom row upwards.
                for (row in 3 downTo -3) {
                    val inRow = 7 - abs(row)
                    for (i in 0 until inRow) {
                        val x = cx + (i - (inRow - 1) / 2f) * size * 1.85f
                        val y = cy + row * size * 1.6f
                        hexagon(x, y, size)
                        if (index < lit) {
                            canvas.drawPath(path, paint(tint, 150 + (80 * sin(t * 3f + index * 0.4f)).toInt()))
                        } else if (index == lit) {
                            canvas.drawPath(path, paint(tint, (90 + 90 * sin(t * 7f)).toInt()))
                        }
                        canvas.drawPath(path, stroke(tint, 190, 1.5f))
                        index++
                    }
                }
            }
            ChargeStyle.TESLA -> {
                val seed = (t * 18f).toInt()
                for (side in -1..1 step 2) {
                    val x = cx + side * w * 0.36f
                    canvas.drawLine(x, cy + r * 1.9f, x, cy, stroke(STEEL, 255, 9f))
                    for (i in 0 until 6) {
                        val y = cy + r * 0.35f + i * r * 0.24f
                        canvas.drawLine(x - 20f * d, y, x + 20f * d, y - 8f * d, stroke(tint, 120 + (120 * sin(t * 8f - i)).toInt(), 4f))
                    }
                    canvas.drawCircle(x, cy, 17f * d, paint(tint, 90))
                    canvas.drawCircle(x, cy, 9f * d, paint(ICE))
                }
                for (i in 0 until 3) {
                    bolt(canvas, cx - w * 0.36f, cy, cx + w * 0.36f, cy, seed * 13 + i * 41, tint, h * 0.09f)
                }
            }
            ChargeStyle.PORTAL -> {
                for (i in 0 until 130) {
                    val far = r * (0.95f + noise(i) * 0.75f)
                    val from = noise(i + 6) * 360f + t * (200f - far / r * 90f)
                    arc(canvas, far, from, 16f + noise(i + 2) * 34f, stroke(if (i % 5 == 0) ICE else tint, (255 - (far / r - 0.95f) * 270).toInt(), 2.4f))
                }
                canvas.drawCircle(cx, cy, r * 0.93f, paint(Color.BLACK))
                canvas.drawCircle(cx, cy, r * 0.93f, stroke(tint, 255, 3f))
                arc(canvas, r * 0.82f, -90f, 360f * full, stroke(ICE, 255, 4f))
            }
            ChargeStyle.HELIX -> {
                for (i in 0 until 40) {
                    val y = h - h * i / 39f
                    val a = i * 0.34f - t * 4f
                    val spread = w * 0.38f
                    val x1 = cx + cos(a) * spread
                    val x2 = cx - cos(a) * spread
                    val on = i / 39f <= full
                    canvas.drawLine(x1, y, x2, y, stroke(if (on) tint else STEEL, if (on) 70 else 45, 1.5f))
                    canvas.drawCircle(x1, y, (4f + 3f * sin(a)) * d, paint(if (on) tint else STEEL))
                    canvas.drawCircle(x2, y, (4f - 3f * sin(a)) * d, paint(if (on) ICE else STEEL, 200))
                }
                canvas.drawCircle(cx, cy, r * 0.8f, paint(Color.BLACK, 225))
                canvas.drawCircle(cx, cy, r * 0.8f, stroke(tint, 255, 2.5f))
            }
            ChargeStyle.PULSE -> {
                val bars = 72
                for (i in 0 until bars) {
                    val a = i * TAU / bars - TAU / 4f
                    val beat = abs(sin(t * 5f + noise(i) * TAU)) * 0.6f + abs(sin(t * 2.3f + i * 0.3f)) * 0.4f
                    val on = i < bars * full
                    val near = r * 1.1f
                    val far = near + r * (if (on) 0.18f + 0.55f * beat else 0.07f)
                    canvas.drawLine(
                        cx + cos(a) * near, cy + sin(a) * near, cx + cos(a) * far, cy + sin(a) * far,
                        stroke(if (on) tint else STEEL, 255, 4f)
                    )
                }
                canvas.drawCircle(cx, cy, r * (0.96f + 0.03f * sin(t * 5f)), stroke(tint, 200, 2f))
                val p = (t * 0.8f) % 1f
                canvas.drawCircle(cx, cy, r * (1f + 1.6f * p), stroke(tint, ((1f - p) * 110).toInt(), 1.5f))
            }
            ChargeStyle.BUBBLES -> {
                for (i in 0 until 90) {
                    val p = (noise(i) + t * (0.12f + noise(i + 1) * 0.28f)) % 1f
                    val pull = p * p
                    val x = noise(i + 2) * w * (1f - pull) + cx * pull
                    val y = h * (1f - p) + cy * p
                    val size = (3f + noise(i + 3) * 13f) * (1f - p * 0.6f) * d
                    canvas.drawCircle(x, y, size, paint(tint, (p * 120).toInt() + 20))
                    canvas.drawCircle(x, y, size, stroke(ICE, (p * 150).toInt(), 1f))
                }
                canvas.drawCircle(cx, cy, r * 0.9f, paint(Color.BLACK, 210))
                canvas.drawCircle(cx, cy, r * (0.9f + 0.04f * sin(t * 3f)), stroke(tint, 255, 4f))
            }
            ChargeStyle.SHIELD -> {
                val lit = level * 24 / 100
                for (ring in 0 until 2) {
                    for (i in 0 until 12) {
                        val order = ring * 12 + i
                        val arrive = (t * 2.2f - order * 0.08f).coerceIn(0f, 1f)
                        val away = 1f - arrive
                        val radius = r * (1.12f + ring * 0.3f) + w * away * 0.7f
                        val turn = i * 30f + t * (if (ring == 0) 20f else -14f) + away * 160f
                        val on = order < lit
                        arc(canvas, radius, turn, 23f, stroke(if (on) tint else STEEL, if (on) 255 else 120, 17f - ring * 5f))
                    }
                }
                hexagon(cx, cy, r * 0.92f)
                canvas.drawPath(path, paint(tint, (25 + 20 * sin(t * 2f)).toInt()))
                canvas.drawPath(path, stroke(tint, 255, 2.5f))
            }
            ChargeStyle.SOLAR -> {
                for (i in 0 until 220) {
                    val a = noise(i) * TAU + t * 0.08f
                    val life = (noise(i + 4) + t * (0.3f + noise(i + 8) * 0.6f)) % 1f
                    val near = r * (1f + life * 0.35f)
                    val far = near + r * (0.1f + noise(i + 2) * 0.55f) * full.coerceAtLeast(0.3f)
                    val b = a + sin(t * 2f + i) * 0.12f
                    canvas.drawLine(
                        cx + cos(a) * near, cy + sin(a) * near, cx + cos(b) * far, cy + sin(b) * far,
                        stroke(if (i % 6 == 0) GOLD else tint, ((1f - life) * 230).toInt(), 2.2f)
                    )
                }
                canvas.drawCircle(cx, cy, r, paint(Color.BLACK))
                canvas.drawCircle(cx, cy, r, stroke(GOLD, 255, 4f))
            }
            ChargeStyle.ATOM -> {
                for (i in 0 until 3) {
                    canvas.save()
                    canvas.rotate(i * 60f + t * 12f, cx, cy)
                    box.set(cx - r * 1.55f, cy - r * 0.55f, cx + r * 1.55f, cy + r * 0.55f)
                    canvas.drawOval(box, stroke(tint, 150, 2f))
                    for (k in 0 until 8) {
                        val a = t * (2.6f + i * 0.5f) - k * 0.11f
                        canvas.drawCircle(cx + cos(a) * r * 1.55f, cy + sin(a) * r * 0.55f, (8f - k * 0.8f) * d, paint(if (k == 0) ICE else tint, 255 - k * 30))
                    }
                    canvas.restore()
                }
                canvas.drawCircle(cx, cy, r * 0.62f, paint(Color.BLACK))
                canvas.drawCircle(cx, cy, r * 0.62f, stroke(tint, 255, 3f))
                arc(canvas, r * 0.7f, -90f, 360f * full, stroke(ICE, 255, 4f))
            }
            ChargeStyle.CIRCUIT -> {
                for (i in 0 until 12) {
                    val side = if (i % 2 == 0) -1f else 1f
                    val row = i / 2
                    val startX = cx + side * w * 0.5f
                    val startY = cy + (row - 2.5f) * r * 0.72f
                    val midX = cx + side * r * (1.25f + (row % 3) * 0.08f)
                    val endY = cy + (row - 2.5f) * r * 0.22f
                    val endX = cx + side * r * 0.92f
                    path.reset()
                    path.moveTo(startX, startY)
                    path.lineTo(midX, startY)
                    path.lineTo(endX, endY)
                    canvas.drawPath(path, stroke(STEEL, 170, 3f))
                    val p = (t * 0.9f + noise(i)) % 1f
                    val x = if (p < 0.6f) startX + (midX - startX) * p / 0.6f else midX + (endX - midX) * (p - 0.6f) / 0.4f
                    val y = if (p < 0.6f) startY else startY + (endY - startY) * (p - 0.6f) / 0.4f
                    canvas.drawCircle(x, y, 9f * d, paint(tint, 80))
                    canvas.drawCircle(x, y, 3.5f * d, paint(ICE))
                }
                box.set(cx - r * 0.92f, cy - r * 0.92f, cx + r * 0.92f, cy + r * 0.92f)
                canvas.drawRoundRect(box, 20f * d, 20f * d, paint(Color.BLACK))
                canvas.drawRoundRect(box, 20f * d, 20f * d, stroke(tint, 255, 3f))
                canvas.drawRect(
                    cx - r * 0.7f, cy + r * 0.68f, cx - r * 0.7f + r * 1.4f * full, cy + r * 0.78f, paint(tint)
                )
            }
        }
        frame(canvas, t, tint, full)
    }

    /** Corner brackets, a side gauge and a passing scan line. */
    private fun frame(canvas: Canvas, t: Float, tint: Int, full: Float) {
        val m = 18f * d
        val long = 42f * d
        val p = stroke(tint, 200, 2f)
        for (sx in 0..1) for (sy in 0..1) {
            val x = if (sx == 0) m else w - m
            val y = if (sy == 0) m * 2.4f else h - m * 2.4f
            val dx = if (sx == 0) long else -long
            val dy = if (sy == 0) long else -long
            canvas.drawLine(x, y, x + dx, y, p)
            canvas.drawLine(x, y, x, y + dy, p)
        }
        val top = h * 0.3f
        val tall = h * 0.36f
        for (i in 0 until 24) {
            val y = top + tall - tall * i / 23f
            val on = i / 23f <= full
            val paintNow = stroke(if (on) tint else STEEL, if (on) 230 else 100, 3f)
            canvas.drawLine(m * 0.7f, y, m * 0.7f + 9f * d, y, paintNow)
            canvas.drawLine(w - m * 0.7f, y, w - m * 0.7f - 9f * d, y, paintNow)
        }
        val scan = (t * 0.22f % 1f) * h
        canvas.drawRect(0f, scan, w, scan + 2f * d, paint(tint, 46))
    }
}
