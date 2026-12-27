package com.doomsday.launcher.charging

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.BatteryManager
import android.os.SystemClock
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private const val MOTES = 90
private const val TWO_PI = (2.0 * PI).toFloat()
private const val EMERALD = 0xFF00FF88.toInt()
private const val CYAN = 0xFF00E5FF.toInt()
private const val SILVER = 0xFFD0D7D4.toInt()
private const val CRIMSON = 0xFFFF2D55.toInt()

/** Energy streams into the core, which fills with plasma up to the battery level. */
class ChargingView(context: Context) : View(context) {
    private val random = Random(77)
    private val moteAngle = FloatArray(MOTES) { random.nextFloat() * TWO_PI }
    private val motePhase = FloatArray(MOTES) { random.nextFloat() }
    private val moteRate = FloatArray(MOTES) { 0.25f + random.nextFloat() * 0.45f }
    private val streaks = FloatArray(MOTES * 4)

    private val plasma = Path()
    private val sphere = Path()
    private val bolt = Path()
    private val box = RectF()

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val liquid = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val number = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }
    private val caption = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = SILVER
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.35f
    }

    private var level = 0
    private var levelText = "0%"
    private var status = "CHARGING"
    private var born = SystemClock.uptimeMillis()
    private var core = 0f
    private val density = resources.displayMetrics.density

    private val battery = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = read(intent)
    }

    private fun read(intent: Intent?) {
        if (intent == null) return
        val raw = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (raw >= 0 && scale > 0) level = raw * 100 / scale
        levelText = "$level%"
        val manager = context.getSystemService(BatteryManager::class.java)
        val remaining = manager.computeChargeTimeRemaining()
        status = when {
            level >= 100 -> "FULLY CHARGED"
            intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) == 0 -> "ON BATTERY"
            remaining > 0 -> "${(remaining / 60_000L).coerceAtLeast(1)} MIN TO FULL"
            else -> "CHARGING"
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        born = SystemClock.uptimeMillis()
        read(
            ContextCompat.registerReceiver(
                context,
                battery,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        )
    }

    override fun onDetachedFromWindow() {
        context.unregisterReceiver(battery)
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        core = min(w * 0.27f, h * 0.15f)
        val cx = w / 2f
        val cy = h * 0.46f
        sphere.reset()
        sphere.addCircle(cx, cy, core, Path.Direction.CW)
        liquid.shader = LinearGradient(0f, cy - core, 0f, cy + core, CYAN, 0xFF006B3C.toInt(), Shader.TileMode.CLAMP)
        glow.shader = RadialGradient(
            cx, cy, core * 2.1f,
            intArrayOf(0x7000FF88, 0x2000E5FF, 0),
            floatArrayOf(0.42f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    private fun noise(seed: Int): Float {
        val value = sin(seed * 12.9898f) * 43758.547f
        return value - floor(value)
    }

    override fun onDraw(canvas: Canvas) {
        val t = (SystemClock.uptimeMillis() - born) / 1000f
        val intro = (t / 0.8f).coerceAtMost(1f)
        val away = 1f - intro
        // A slow drift keeps static pixels from resting in one place on AMOLED.
        val cx = width / 2f + sin(t * 0.07f) * 7f * density
        val cy = height * 0.46f + cos(t * 0.05f) * 9f * density
        val tint = if (level < 20) CRIMSON else EMERALD

        canvas.drawColor(0xFF010202.toInt())
        canvas.save()
        canvas.translate(cx - width / 2f, cy - height * 0.46f)
        val x0 = width / 2f
        val y0 = height * 0.46f
        val zoom = 1f + away * away * away
        canvas.scale(zoom, zoom, x0, y0)

        glow.alpha = (210 + 45 * sin(t * 2.2f)).toInt()
        canvas.drawCircle(x0, y0, core * 2.1f, glow)

        // Energy falling into the core.
        val reach = height * 0.55f
        for (i in 0 until MOTES) {
            var p = (motePhase[i] + t * moteRate[i]) % 1f
            p *= p
            val head = reach + (core * 1.05f - reach) * p
            val tail = head + (4f + 26f * p) * density
            val swirl = moteAngle[i] + p * 1.3f
            streaks[i * 4] = x0 + cos(swirl) * head
            streaks[i * 4 + 1] = y0 + sin(swirl) * head
            streaks[i * 4 + 2] = x0 + cos(swirl - 0.06f) * tail
            streaks[i * 4 + 3] = y0 + sin(swirl - 0.06f) * tail
        }
        line.color = tint
        line.alpha = 190
        line.strokeWidth = 1.8f * density
        canvas.drawLines(streaks, line)

        // The dark sphere and its plasma.
        fill.color = Color.BLACK
        canvas.drawCircle(x0, y0, core, fill)
        val surface = y0 + core - 2f * core * (level / 100f) * intro
        plasma.reset()
        plasma.moveTo(x0 - core, y0 + core)
        for (i in 0..32) {
            val x = x0 - core + i * core / 16f
            val wave = sin(i * 0.42f + t * 3.2f) * 4f + sin(i * 0.23f - t * 2.1f) * 3f
            plasma.lineTo(x, surface + wave * density)
        }
        plasma.lineTo(x0 + core, y0 + core)
        plasma.close()
        canvas.save()
        canvas.clipPath(sphere)
        liquid.alpha = 215
        canvas.drawPath(plasma, liquid)
        fill.color = Color.WHITE
        fill.alpha = 150
        for (i in 0 until 14) {
            val rise = (t * (0.18f + noise(i) * 0.3f) + noise(i + 40)) % 1f
            val bubbleY = y0 + core - (y0 + core - surface) * rise
            val bubbleX = x0 + (noise(i + 80) - 0.5f) * core * 1.6f
            canvas.drawCircle(bubbleX, bubbleY, (1f + noise(i + 9) * 2f) * density, fill)
        }
        canvas.restore()

        // Rim and rotating containment rings.
        line.color = tint
        line.alpha = 255
        line.strokeWidth = 2f * density
        canvas.drawCircle(x0, y0, core, line)
        ring(canvas, x0, y0, core * 1.14f, t * 70f, 3, 54f, 3.5f, tint)
        ring(canvas, x0, y0, core * 1.27f, -t * 38f, 6, 34f, 1.3f, CYAN)
        ring(canvas, x0, y0, core * 1.42f, t * 14f, 24, 5f, 4f, 0xFF4A5E58.toInt())

        // Arcs of lightning as power arrives.
        val cycle = t % 1.3f
        if (cycle < 0.2f) {
            val strike = (t / 1.3f).toInt()
            for (b in 0 until 3) {
                val angle = noise(strike * 7 + b * 31) * TWO_PI
                bolt.reset()
                bolt.moveTo(x0 + cos(angle) * core, y0 + sin(angle) * core)
                for (step in 1..6) {
                    val jitter = (noise(strike * 13 + b * 5 + step * 3 + (t * 30f).toInt()) - 0.5f) * 0.35f
                    val radius = core * (1f + step * 0.15f)
                    bolt.lineTo(x0 + cos(angle + jitter) * radius, y0 + sin(angle + jitter) * radius)
                }
                line.color = tint
                line.alpha = 80
                line.strokeWidth = 6f * density
                canvas.drawPath(bolt, line)
                line.color = Color.WHITE
                line.alpha = 235
                line.strokeWidth = 1.2f * density
                canvas.drawPath(bolt, line)
            }
        }

        number.textSize = core * 0.62f
        number.setShadowLayer(12f * density, 0f, 0f, Color.BLACK)
        canvas.drawText(levelText, x0, y0 + core * 0.22f, number)
        caption.textSize = 14f * density
        canvas.drawText(status, x0, y0 + core * 1.85f, caption)
        caption.textSize = 10f * density
        canvas.drawText("DOOMSDAY CORE", x0, y0 + core * 1.85f + 24f * density, caption)
        canvas.restore()

        if (isShown) postInvalidateOnAnimation()
    }

    private fun ring(
        canvas: Canvas, x: Float, y: Float, radius: Float,
        turn: Float, parts: Int, sweep: Float, width: Float, color: Int
    ) {
        box.set(x - radius, y - radius, x + radius, y + radius)
        line.color = color
        line.strokeWidth = width * density
        for (i in 0 until parts) {
            canvas.drawArc(box, turn + i * 360f / parts, sweep, false, line)
        }
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible) invalidate()
    }
}
