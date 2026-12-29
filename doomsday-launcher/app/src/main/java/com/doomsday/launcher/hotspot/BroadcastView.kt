package com.doomsday.launcher.hotspot

import com.doomsday.launcher.ui.tr
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.os.SystemClock
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val NODES = 7
private const val TWO_PI = (2.0 * PI).toFloat()
private const val EMERALD = 0xFF00FF88.toInt()
private const val CYAN = 0xFF00E5FF.toInt()
private const val SILVER = 0xFFD0D7D4.toInt()

/**
 * A beacon powering up: signal waves, a radar sweep and nodes linking in.
 * When [receiving], waves and data flow inwards instead.
 */
class BroadcastView(context: Context, private val receiving: Boolean) : View(context) {
    private val density = resources.displayMetrics.density
    private val nodeAngle = FloatArray(NODES) { it * TWO_PI / NODES + (if (it % 2 == 0) 0.25f else -0.15f) }
    private val nodeReach = FloatArray(NODES) { 1.9f + (it * 3 % NODES) * 0.22f }
    private val tower = Path()
    private val box = RectF()
    private var born = SystemClock.uptimeMillis()
    private var unit = 0f

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sweep = Paint(Paint.ANTI_ALIAS_FLAG)
    private val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        letterSpacing = 0.3f
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        born = SystemClock.uptimeMillis()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        unit = min(w * 0.13f, h * 0.075f)
        val cx = w / 2f
        val cy = h * 0.43f
        sweep.shader = SweepGradient(cx, cy, intArrayOf(0, 0, 0x8000FF88.toInt()), floatArrayOf(0f, 0.72f, 1f))
        tower.reset()
        tower.moveTo(cx - unit * 0.38f, cy + unit * 0.75f)
        tower.lineTo(cx, cy - unit * 0.1f)
        tower.lineTo(cx + unit * 0.38f, cy + unit * 0.75f)
        tower.moveTo(cx - unit * 0.22f, cy + unit * 0.4f)
        tower.lineTo(cx + unit * 0.22f, cy + unit * 0.4f)
    }

    override fun onDraw(canvas: Canvas) {
        val t = (SystemClock.uptimeMillis() - born) / 1000f
        val cx = width / 2f
        val cy = height * 0.43f
        val top = cy - unit * 0.1f
        canvas.drawColor(0xFF010202.toInt())

        // Radar sweep.
        canvas.save()
        canvas.rotate((t * 170f) % 360f, cx, cy)
        canvas.drawCircle(cx, cy, unit * 3.4f, sweep)
        canvas.restore()

        line.strokeWidth = density
        line.color = 0xFF4A5E58.toInt()
        line.alpha = 170
        for (i in 1..3) canvas.drawCircle(cx, cy, unit * (1.1f * i + 0.1f), line)

        // Signal waves racing outwards.
        for (i in 0 until 5) {
            val flow = (t * 0.7f + i / 5f) % 1f
            val p = if (receiving) 1f - flow else flow
            line.color = if (i % 2 == 0) EMERALD else CYAN
            line.alpha = ((1f - p) * 210f).toInt()
            line.strokeWidth = (3.5f - 2.5f * p) * density
            canvas.drawCircle(cx, top, unit * (0.4f + 4.8f * p), line)
        }

        // Side arcs, like an antenna transmitting.
        line.color = EMERALD
        line.strokeWidth = 3f * density
        for (i in 1..3) {
            val radius = unit * 0.35f * i
            box.set(cx - radius, top - radius, cx + radius, top + radius)
            val wave = 0.5f + 0.5f * sin(t * 7f - i * 1.2f)
            line.alpha = (60 + 195 * wave).toInt()
            canvas.drawArc(box, -38f, 76f, false, line)
            canvas.drawArc(box, 142f, 76f, false, line)
        }

        // Nodes pop up one by one and receive packets.
        for (i in 0 until NODES) {
            val shown = ((t - 0.35f - i * 0.18f) / 0.35f).coerceIn(0f, 1f)
            if (shown == 0f) continue
            val x = cx + cos(nodeAngle[i]) * unit * nodeReach[i]
            val y = cy + sin(nodeAngle[i]) * unit * nodeReach[i]
            line.color = EMERALD
            line.alpha = (70 * shown).toInt()
            line.strokeWidth = density
            canvas.drawLine(cx, top, cx + (x - cx) * shown, top + (y - top) * shown, line)
            val packet = (t * 0.9f + i * 0.37f) % 1f
            val p = if (receiving) 1f - packet else packet
            fill.color = Color.WHITE
            fill.alpha = (230 * shown).toInt()
            canvas.drawCircle(cx + (x - cx) * p, top + (y - top) * p, 2.2f * density, fill)
            fill.color = CYAN
            fill.alpha = (60 * shown).toInt()
            canvas.drawCircle(x, y, 10f * density * shown, fill)
            fill.alpha = (255 * shown).toInt()
            canvas.drawCircle(x, y, 4f * density * shown, fill)
        }

        line.color = SILVER
        line.alpha = 255
        line.strokeWidth = 3f * density
        canvas.drawPath(tower, line)
        fill.color = EMERALD
        fill.alpha = 255
        canvas.drawCircle(cx, top, (5f + 2f * sin(t * 9f)) * density, fill)

        title.textSize = 22f * density
        title.color = Color.WHITE
        canvas.drawText(tr(if (receiving) "RECEIVING" else "BROADCASTING"), cx, cy + unit * 4.3f, title)
        title.textSize = 12f * density
        title.color = EMERALD
        canvas.drawText(tr(if (receiving) "WI-FI ONLINE" else "HOTSPOT ONLINE"), cx, cy + unit * 4.3f + 28f * density, title)

        if (isShown) postInvalidateOnAnimation()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible) invalidate()
    }
}
