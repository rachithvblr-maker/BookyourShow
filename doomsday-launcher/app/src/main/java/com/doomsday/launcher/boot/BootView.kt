package com.doomsday.launcher.boot

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.SystemClock
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

const val BOOT_SECONDS = 4.6f
private const val TAU = (2.0 * PI).toFloat()
private const val SPARKS = 90

/** Spark, ignition, rings locking on, name reveal, then a flash into the home screen. */
class BootView(context: Context) : View(context) {
    private var started = 0L
    private val dp = resources.displayMetrics.density
    private val random = Random(2026)
    private val angles = FloatArray(SPARKS) { random.nextFloat() * TAU }
    private val speeds = FloatArray(SPARKS) { 0.3f + random.nextFloat() * 0.7f }
    private val box = RectF()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        glow.shader = RadialGradient(
            w / 2f, h * 0.42f, w * 0.6f,
            intArrayOf(0xCC00FF88.toInt(), 0x3300E5FF, Color.TRANSPARENT),
            floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
        )
    }

    private fun phase(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)

    override fun onDraw(canvas: Canvas) {
        if (started == 0L) started = SystemClock.uptimeMillis()
        val t = (SystemClock.uptimeMillis() - started) / 1000f
        val cx = width / 2f
        val cy = height * 0.42f
        val r = min(width, height) * 0.2f
        canvas.drawColor(Color.BLACK)

        // A single line of light opens out from the centre.
        val slit = phase(t, 0.1f, 0.7f)
        line.color = 0xFF00FF88.toInt()
        line.strokeWidth = 2f * dp
        line.alpha = (255 * (1f - phase(t, 0.7f, 1.2f))).toInt()
        canvas.drawLine(cx - width / 2f * slit, cy, cx + width / 2f * slit, cy, line)

        // Ignition.
        val ignite = phase(t, 0.7f, 1.3f)
        glow.alpha = (255 * ignite * (0.85f + 0.15f * sin(t * 6f))).toInt()
        canvas.drawCircle(cx, cy, width * 0.6f, glow)

        val burst = phase(t, 0.7f, 2.2f)
        if (burst > 0f && burst < 1f) {
            line.strokeWidth = 1.6f * dp
            line.alpha = (255 * (1f - burst)).toInt()
            for (i in 0 until SPARKS) {
                val far = r + width * 0.8f * burst * speeds[i]
                val near = far - r * 0.35f * (1f - burst)
                val c = cos(angles[i])
                val s = sin(angles[i])
                canvas.drawLine(cx + c * near, cy + s * near, cx + c * far, cy + s * far, line)
            }
        }

        fill.color = Color.BLACK
        canvas.drawCircle(cx, cy, r * ignite, fill)
        line.alpha = 255
        line.strokeWidth = 3f * dp
        canvas.drawCircle(cx, cy, r * ignite, line)

        // Three rings spin in and lock on.
        for (ring in 0 until 3) {
            val p = phase(t, 1.0f + ring * 0.25f, 2.4f + ring * 0.25f)
            if (p <= 0f) continue
            val eased = 1f - (1f - p) * (1f - p) * (1f - p)
            val radius = r * (1.3f + ring * 0.27f) + width * 0.5f * (1f - eased)
            val turn = (if (ring % 2 == 0) 1f else -1f) * (240f * (1f - eased) + t * 14f)
            box.set(cx - radius, cy - radius, cx + radius, cy + radius)
            line.color = if (ring == 1) 0xFF00E5FF.toInt() else 0xFF00FF88.toInt()
            line.alpha = (220 * eased).toInt()
            line.strokeWidth = (2.6f - ring * 0.6f) * dp
            for (arc in 0 until 3) canvas.drawArc(box, turn + arc * 120f, 76f - ring * 14f, false, line)
        }

        // Name and progress.
        val reveal = phase(t, 2.0f, 2.9f)
        text.color = 0xFFD0D7D4.toInt()
        text.alpha = (255 * reveal).toInt()
        text.textSize = 30f * dp
        text.letterSpacing = 0.18f + 0.5f * (1f - reveal)
        canvas.drawText("DOOMSDAY", cx, height * 0.70f, text)

        val load = phase(t, 2.2f, 4.0f)
        val half = width * 0.22f
        line.strokeWidth = 2f * dp
        line.color = 0xFF4A5E58.toInt()
        line.alpha = (255 * reveal).toInt()
        canvas.drawLine(cx - half, height * 0.745f, cx + half, height * 0.745f, line)
        line.color = 0xFF00FF88.toInt()
        line.alpha = (255 * reveal).toInt()
        canvas.drawLine(cx - half, height * 0.745f, cx - half + 2f * half * load, height * 0.745f, line)

        // Flash out.
        val flash = phase(t, 4.1f, BOOT_SECONDS)
        if (flash > 0f) {
            fill.color = 0xFF9FFFD0.toInt()
            fill.alpha = (255 * sin(flash * PI.toFloat())).toInt()
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
        }
        if (t < BOOT_SECONDS) postInvalidateOnAnimation()
    }
}
