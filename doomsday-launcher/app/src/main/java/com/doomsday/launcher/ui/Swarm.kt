package com.doomsday.launcher.ui

import android.graphics.Paint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val COUNT = 140

/**
 * Orbiting motes with simple physics. Each is sprung towards its own orbit; a finger adds a
 * gravity well, and lifting it throws nearby motes outward. All storage is allocated once.
 */
class Swarm {
    private val random = Random(2026)
    private val orbit = FloatArray(COUNT) { 1.08f + random.nextFloat() * 0.85f }
    private val angle = FloatArray(COUNT) { random.nextFloat() * (2f * PI.toFloat()) }
    private val speed = FloatArray(COUNT) { 0.05f + random.nextFloat() * 0.22f }
    private val x = FloatArray(COUNT)
    private val y = FloatArray(COUNT)
    private val vx = FloatArray(COUNT)
    private val vy = FloatArray(COUNT)

    /** Streak segments for Canvas.drawLines: x0, y0, x1, y1 per mote. */
    val lines = FloatArray(COUNT * 4)
    val bright = paint(0xE600E676.toInt(), 5.5f)
    val dim = paint(0x80D0D7D4.toInt(), 3.5f)
    val size: Int get() = lines.size

    private var width = 0f
    private var height = 0f

    private fun paint(argb: Int, stroke: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = argb
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
    }

    fun resize(newWidth: Float, newHeight: Float) {
        if (newWidth == width && newHeight == height) return
        width = newWidth
        height = newHeight
        val radius = width * 0.33f
        for (i in 0 until COUNT) {
            x[i] = width / 2f + cos(angle[i]) * radius * orbit[i]
            y[i] = height * 0.43f + sin(angle[i]) * radius * orbit[i]
            vx[i] = 0f
            vy[i] = 0f
            writeLine(i)
        }
    }

    fun step(dt: Float, well: TouchWell) {
        if (width == 0f) return
        val cx = width / 2f
        val cy = height * 0.43f
        val radius = width * 0.33f
        val fling = well.released
        well.released = false
        for (i in 0 until COUNT) {
            angle[i] = (angle[i] + speed[i] * dt) % (2f * PI.toFloat())
            val homeX = cx + cos(angle[i]) * radius * orbit[i]
            val homeY = cy + sin(angle[i]) * radius * orbit[i]
            var ax = (homeX - x[i]) * 14f
            var ay = (homeY - y[i]) * 14f
            val dx = well.x - x[i]
            val dy = well.y - y[i]
            val distance = sqrt(dx * dx + dy * dy) + 1f
            if (well.down) {
                val pull = width * 24f / (1f + distance / (width * 0.35f))
                ax += dx / distance * pull
                ay += dy / distance * pull
            }
            if (fling && distance < width * 0.45f) {
                val kick = width * 2.2f * (1f - distance / (width * 0.45f))
                vx[i] -= dx / distance * kick
                vy[i] -= dy / distance * kick
            }
            val damping = 1f - (3.2f * dt).coerceAtMost(0.5f)
            vx[i] = (vx[i] + ax * dt) * damping
            vy[i] = (vy[i] + ay * dt) * damping
            x[i] += vx[i] * dt
            y[i] += vy[i] * dt
            writeLine(i)
        }
    }

    private fun writeLine(i: Int) {
        val j = i * 4
        lines[j] = x[i]
        lines[j + 1] = y[i]
        lines[j + 2] = x[i] - vx[i] * 0.035f - 0.5f
        lines[j + 3] = y[i] - vy[i] * 0.035f
    }
}
