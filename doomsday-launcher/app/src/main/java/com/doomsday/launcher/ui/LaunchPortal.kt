package com.doomsday.launcher.ui

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** Where in the sequence the app is started. */
const val PORTAL_LAUNCH = 0.8f
const val PORTAL_MILLIS = 800

private const val BLADES = 8

/**
 * The doorway an app opens through. Moon: two carved stone doors slam, the seal turns and they
 * part on a flood of light. Doomsday: a metal iris closes, locks and opens on plasma.
 */
class PortalArt {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val stoneLeft = Paint()
    private val stoneRight = Paint()
    private val metal = Paint(Paint.ANTI_ALIAS_FLAG)
    private val light = Paint()
    private val blade = Path()
    private val temple = TempleArt()
    private val random = Random(3)
    private val dust = FloatArray(160) { random.nextFloat() }
    private var w = 0f
    private var h = 0f
    private var lightGold = true

    private fun prepare(width: Float, height: Float, moon: Boolean) {
        if (w == width && h == height && lightGold == moon) return
        w = width
        h = height
        lightGold = moon
        stoneLeft.shader = LinearGradient(
            0f, 0f, width / 2f, 0f,
            intArrayOf(0xFF17130D.toInt(), 0xFF4A3F2C.toInt(), 0xFF2C251A.toInt()), floatArrayOf(0f, 0.8f, 1f),
            Shader.TileMode.CLAMP
        )
        stoneRight.shader = LinearGradient(
            width / 2f, 0f, width, 0f,
            intArrayOf(0xFF2C251A.toInt(), 0xFF4A3F2C.toInt(), 0xFF17130D.toInt()), floatArrayOf(0f, 0.2f, 1f),
            Shader.TileMode.CLAMP
        )
        metal.shader = LinearGradient(
            0f, 0f, width, height * 0.6f,
            intArrayOf(0xFF0B100E.toInt(), 0xFF59645F.toInt(), 0xFF151C19.toInt(), 0xFF747F7A.toInt(), 0xFF0B100E.toInt()),
            null, Shader.TileMode.MIRROR
        )
        light.shader = RadialGradient(
            width / 2f, height / 2f, height * 0.62f,
            if (moon) intArrayOf(0xFFFFF8E0.toInt(), 0xFFD9B451.toInt(), 0x00D9B451)
            else intArrayOf(0xFFEFFFF6.toInt(), 0xFF00E676.toInt(), 0x0000E676),
            floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP
        )
    }

    fun draw(canvas: Canvas, width: Float, height: Float, density: Float, p: Float, moon: Boolean) {
        if (p <= 0f) return
        prepare(width, height, moon)
        val close = (p / 0.4f).coerceAtMost(1f)
        val turn = ((p - 0.4f) / 0.2f).coerceIn(0f, 1f)
        val open = ((p - 0.6f) / 0.4f).coerceIn(0f, 1f)
        // Heavy things gather speed as they close and ease as they part.
        val shut = close * close * close
        val apart = open * open * (3f - 2f * open)
        val shake = if (p > 0.4f && p < 0.5f) sin(p * 260f) * (0.5f - p) * 60f * density else 0f
        canvas.save()
        canvas.translate(shake, 0f)
        if (open > 0f) {
            light.alpha = (255 * (1f - open * open)).toInt()
            canvas.drawRect(0f, 0f, width, height, light)
        }
        if (moon) doors(canvas, density, shut * (1f - apart), turn, open) else iris(canvas, density, shut * (1f - apart), turn, open)
        // Dust shaken loose by the impact.
        if (p > 0.38f && p < 0.85f) {
            val age = (p - 0.38f) / 0.47f
            fill.color = if (moon) Egypt.ELECTRUM else 0xFF8FA39B.toInt()
            fill.alpha = (200 * (1f - age)).toInt()
            for (i in 0 until 80) {
                val x = width / 2f + (dust[i] - 0.5f) * width * 0.9f * age
                val y = dust[i + 80] * height + age * age * 120f * density
                canvas.drawCircle(x, y, (1f + i % 3) * density, fill)
            }
        }
        canvas.restore()
    }

    private fun doors(canvas: Canvas, d: Float, cover: Float, turn: Float, open: Float) {
        if (cover <= 0.001f) return
        for (side in 0..1) {
            val way = if (side == 0) -1f else 1f
            canvas.save()
            canvas.translate(way * w / 2f * (1f - cover), 0f)
            val left = if (side == 0) 0f else w / 2f
            canvas.drawRect(left, 0f, left + w / 2f, h, if (side == 0) stoneLeft else stoneRight)
            // Carved panel, courses of masonry and a painted pillar on each leaf.
            line.strokeWidth = 2f * d
            line.color = 0xFF120E08.toInt()
            for (i in 1 until 9) canvas.drawLine(left, h * i / 9f, left + w / 2f, h * i / 9f, line)
            line.color = Egypt.ELECTRUM
            line.alpha = 150
            canvas.drawRect(left + 18f * d, h * 0.08f, left + w / 2f - 18f * d, h * 0.92f, line)
            val column = left + w / 4f
            temple.glyph(canvas, if (side == 0) "𓋹" else "𓊽", column, h * 0.22f, 64f * d, Egypt.ELECTRUM, 0.9f)
            temple.glyph(canvas, "𓅓", column, h * 0.36f, 52f * d, Egypt.FAIENCE, 0.7f)
            temple.glyph(canvas, "𓇳", column, h * 0.64f, 52f * d, Egypt.FAIENCE, 0.7f)
            temple.glyph(canvas, if (side == 0) "𓆓" else "𓌳", column, h * 0.78f, 64f * d, Egypt.ELECTRUM, 0.9f)
            temple.stone(canvas, w, h)
            fill.color = Egypt.ELECTRUM
            val edge = if (side == 0) w / 2f else w / 2f
            canvas.drawRect(edge - 3f * d, 0f, edge + 3f * d, h, fill)
            canvas.restore()
        }
        // The seal across the join, which turns to unlock.
        if (cover > 0.9f && open < 0.25f) {
            val alpha = 1f - open * 4f
            val cx = w / 2f
            val cy = h / 2f
            val r = w * 0.2f
            fill.color = Egypt.BASALT
            fill.alpha = (255 * alpha).toInt()
            canvas.drawCircle(cx, cy, r, fill)
            canvas.save()
            canvas.rotate(turn * 120f, cx, cy)
            temple.lotusRing(canvas, cx, cy, r * 1.02f, 24, d, alpha)
            line.color = Egypt.CARNELIAN
            line.alpha = (255 * alpha).toInt()
            line.strokeWidth = 6f * d
            canvas.drawCircle(cx, cy, r * 0.86f, line)
            canvas.restore()
            temple.glyph(canvas, Egypt.WEDJAT, cx, cy, r * 1.1f, Egypt.ELECTRUM, alpha)
        }
    }

    private fun iris(canvas: Canvas, d: Float, cover: Float, turn: Float, open: Float) {
        if (cover <= 0.001f) return
        val cx = w / 2f
        val cy = h / 2f
        val far = hypot(cx, cy) * 1.25f
        val hole = far * (1f - cover)
        val twist = (1f - cover) * 1.1f + turn * 0.12f
        for (i in 0 until BLADES) {
            val a = i * 2f * PI.toFloat() / BLADES + twist
            val b = a + 2f * PI.toFloat() / BLADES
            blade.reset()
            blade.moveTo(cx + cos(a) * hole, cy + sin(a) * hole)
            blade.lineTo(cx + cos(b) * hole, cy + sin(b) * hole)
            blade.lineTo(cx + cos(b + 0.35f) * far * 1.6f, cy + sin(b + 0.35f) * far * 1.6f)
            blade.lineTo(cx + cos(a + 0.35f) * far * 1.6f, cy + sin(a + 0.35f) * far * 1.6f)
            blade.close()
            canvas.drawPath(blade, metal)
            line.color = 0xFF020403.toInt()
            line.strokeWidth = 5f * d
            canvas.drawPath(blade, line)
            line.color = 0xFF00E676.toInt()
            line.alpha = (90 + 150 * turn).toInt().coerceAtMost(255)
            line.strokeWidth = 1.5f * d
            canvas.drawPath(blade, line)
        }
        if (cover > 0.9f && open < 0.25f) {
            val alpha = (255 * (1f - open * 4f)).toInt()
            val r = w * 0.16f
            fill.color = 0xFF050807.toInt()
            fill.alpha = alpha
            canvas.drawCircle(cx, cy, r, fill)
            line.color = 0xFF00E676.toInt()
            line.alpha = alpha
            line.strokeWidth = 4f * d
            for (k in 0 until 6) {
                val start = k * 60f + turn * 180f
                canvas.drawArc(cx - r, cy - r, cx + r, cy + r, start, 36f, false, line)
            }
            canvas.drawCircle(cx, cy, r * (0.25f + 0.25f * turn), line)
        }
    }
}

@Composable
fun LaunchPortal(stage: Stage) {
    val art = remember { PortalArt() }
    ComposeCanvas(Modifier.fillMaxSize()) {
        val p = stage.pulse.value
        if (p > 0f) {
            drawIntoCanvas { art.draw(it.nativeCanvas, size.width, size.height, density, p, ThemeState.moon) }
        }
    }
}
