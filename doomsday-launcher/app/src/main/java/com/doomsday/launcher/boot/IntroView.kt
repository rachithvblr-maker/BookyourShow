package com.doomsday.launcher.boot

import com.doomsday.launcher.ui.TempleArt
import com.doomsday.launcher.ui.Egypt
import android.graphics.Shader
import android.graphics.LinearGradient
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import com.doomsday.launcher.ui.MoonArt
import com.doomsday.launcher.ui.ThemeState
import com.doomsday.launcher.ui.glyphTypeface
import com.doomsday.launcher.ui.tr
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

// Where the two loud hits of the theme land, as fractions of its length.
private const val FIRST_HIT = 0.77f
private const val SECOND_HIT = 0.91f

/**
 * The intro, timed as fractions of the theme's length: fade in, the astrolabe ignites,
 * crescent blades sweep inward, sand and moonlight flash on the hits, then it dissolves.
 */
class IntroView(context: Context, private val progress: () -> Float) : View(context) {
    var onSkip: () -> Unit = {}
    var onDone: () -> Unit = {}

    private val moon = ThemeState.moon
    private val main = if (moon) Egypt.ELECTRUM else 0xFF00FF88.toInt()
    private val pale = if (moon) Egypt.SILVER else 0xFFD0D7D4.toInt()
    private val art = MoonArt(main, pale)
    private val density = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = if (ThemeState.glyphs) glyphTypeface(context) else MoonArt.serif()
    }
    private val skip = RectF()
    private val temple = TempleArt()
    private val tomb = Paint()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        tomb.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            intArrayOf(Egypt.BASALT, Egypt.LAPIS, Egypt.BASALT), floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    private var done = false

    private fun span(p: Float, from: Float, to: Float) = ((p - from) / (to - from)).coerceIn(0f, 1f)

    override fun onDraw(canvas: Canvas) {
        val p = progress().coerceIn(0f, 1f)
        if (p >= 1f) {
            if (!done) {
                done = true
                post { onDone() }
            }
            return
        }
        val t = p * 18f
        val appear = span(p, 0f, 0.09f)
        // The last stretch fades the whole screen away, showing home underneath.
        alpha = 1f - span(p, 0.94f, 1f)
        if (moon) {
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), tomb)
            temple.pylons(canvas, width.toFloat(), height * 0.9f, height * 0.16f, appear)
            temple.columns(canvas, width.toFloat(), height * 0.24f, height * 0.74f, density, 0.3f * appear)
            temple.stone(canvas, width.toFloat(), height.toFloat())
        } else {
            canvas.drawColor(0xFF010202.toInt())
        }

        val cx = width / 2f
        val cy = height * 0.45f
        val zoom = 0.55f + 0.45f * appear + 0.1f * span(p, 0.44f, FIRST_HIT) + 0.5f * span(p, 0.94f, 1f)
        val radius = width * 0.4f * zoom
        val ignite = span(p, 0.08f, 0.44f)
        val spin = t + 9f * span(p, 0.44f, FIRST_HIT) * span(p, 0.44f, FIRST_HIT)

        art.disk(canvas, cx, cy, radius, spin, ignite, appear)
        if (moon) {
            temple.lotusRing(canvas, cx, cy, radius * 1.03f, 36, density, ignite)
            temple.glyph(canvas, Egypt.WEDJAT, cx, cy, radius * 0.9f, Egypt.ELECTRUM, 0.24f * ignite)
        }
        art.embers(canvas, cx, cy, radius * 1.25f, spin, appear)

        // Crescent blades closing in on the core.
        val sweep = span(p, 0.44f, 0.73f)
        if (sweep > 0f) {
            // They come to rest either side of the core crescent.
            val away = (1f - sweep * sweep) * width * 0.6f + radius * 0.66f
            val turn = (1f - sweep) * 540f
            art.crescent(canvas, cx - away, cy, radius * 0.2f, turn)
            art.crescent(canvas, cx + away, cy, radius * 0.2f, turn + 180f)
        }
        art.crescent(canvas, cx, cy, radius * 0.34f, -12f, ignite)

        val name = span(p, FIRST_HIT, FIRST_HIT + 0.05f)
        if (name > 0f) {
            text.color = main
            text.alpha = (name * 255f).toInt()
            text.textSize = min(width * 0.09f, 40f * density)
            canvas.drawText(tr(if (moon) "MOON KNIGHT" else "DOOMSDAY"), cx, height * 0.74f, text)
        }

        // The blessing is written in its royal ring and stays lit to the end.
        val blessing = span(p, 0.22f, 0.4f)
        if (moon && blessing > 0f) {
            val y = height * 0.18f
            val half = width * 0.3f
            temple.cartouche(canvas, cx - half, y - 34f * density, cx + half, y + 34f * density, density, blessing)
            temple.glyph(canvas, Egypt.BLESSING, cx, y, 34f * density, Egypt.IVORY, blessing)
        }

        for (hit in floatArrayOf(FIRST_HIT, SECOND_HIT)) {
            // A quick rise on the beat and a slower fall.
            val strength = if (p < hit) 1f - (hit - p) / 0.012f else 1f - (p - hit) / 0.05f
            if (strength <= 0f) continue
            fill.color = Color.WHITE
            fill.alpha = (strength * strength * 190f).toInt()
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
            line.color = main
            line.alpha = (strength * 255f).toInt()
            line.strokeWidth = 10f * density * strength
            canvas.drawCircle(cx, cy, radius * (1f + 2f * (1f - strength)), line)
        }
        // Sand carried across on the wind after the first hit.
        val gust = span(p, FIRST_HIT, SECOND_HIT + 0.04f)
        if (gust > 0f && gust < 1f) {
            fill.color = main
            fill.alpha = (sin(gust * 3.14f) * 160f).toInt()
            for (i in 0 until 90) {
                val x = ((i * 137.5f + gust * width * 2.4f) % (width * 1.2f)) - width * 0.1f
                val y = height * abs(sin(i * 7.31f)) + sin(gust * 8f + i) * 14f * density
                canvas.drawCircle(x, y, (1f + i % 3) * density, fill)
            }
        }

        skip.set(cx - 48f * density, height - 96f * density, cx + 48f * density, height - 56f * density)
        line.color = pale
        line.alpha = 130
        line.strokeWidth = density
        canvas.drawRoundRect(skip, 20f * density, 20f * density, line)
        text.color = pale
        text.alpha = 220
        text.textSize = 15f * density
        canvas.drawText(tr("SKIP"), cx, skip.centerY() + 5f * density, text)

        postInvalidateOnAnimation()
    }

    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            skip.inset(-24f * density, -24f * density)
            if (skip.contains(event.x, event.y)) onSkip()
        }
        return true
    }
}
