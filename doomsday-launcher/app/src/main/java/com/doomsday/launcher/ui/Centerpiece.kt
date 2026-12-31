package com.doomsday.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.doomsday.launcher.core.Extras
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

private const val TAU = (2.0 * PI).toFloat()
/** Apps in one turn of the helix, and the height between neighbours. */
private const val HELIX_TURN = 6f
private const val HELIX_STEP = 0.045f
private const val HELIX_DROP = 0.2f

/** Where one app sits. Reused, so placing the wheel allocates nothing. */
class Spot {
    var x = 0f
    var y = 0f
    var depth = 0f
    var scale = 1f
    var alpha = 1f
    var turn = 0f
}

/** The three shapes the app wheel can take. */
enum class Centerpiece(val label: String) {
    ORBITAL_RING("Orbital ring"),
    HELIX_ARC("Helix arc"),
    ECLIPSE_RADAR("Eclipse radar");

    /** Fills [out] for the app [steps] places from the front. */
    fun spot(steps: Float, count: Int, width: Float, height: Float, out: Spot) {
        val cx = width / 2f
        val cy = height * CORE_HEIGHT
        when (this) {
            ORBITAL_RING -> {
                val theta = steps * TAU / count.coerceAtLeast(1)
                val depth = cos(theta)
                val near = (depth + 1f) / 2f
                out.x = cx + sin(theta) * width * RING_X
                out.y = cy + depth * width * RING_Y * Extras.ringTilt
                out.depth = depth
                out.scale = 0.6f + 0.65f * near * near * near
                out.alpha = 0.4f + 0.6f * near
                out.turn = -sin(theta) * 32f
            }
            HELIX_ARC -> {
                val all = count.coerceAtLeast(1).toFloat()
                val d = ((steps % all) + all * 1.5f) % all - all / 2f
                val theta = d * TAU / HELIX_TURN
                val near = (cos(theta) + 1f) / 2f
                out.x = cx + sin(theta) * width * 0.34f
                out.y = cy + width * HELIX_DROP + d * height * HELIX_STEP
                out.depth = cos(theta) - abs(d) * 0.1f
                out.scale = (0.62f + 0.55f * near * near) * (1f - min(abs(d), 5f) * 0.05f)
                // Pods fade out before they jump from one end of the spiral to the other.
                val seam = if (all > 3f) ((all / 2f - abs(d)) * 1.6f).coerceIn(0f, 1f) else 1f
                out.alpha = (1f - abs(d) / 5.5f).coerceIn(0f, 1f) * (0.5f + 0.5f * near) * seam
                out.turn = -sin(theta) * 32f
            }
            ECLIPSE_RADAR -> {
                val theta = steps * TAU / count.coerceAtLeast(1)
                val near = (cos(theta) + 1f) / 2f
                out.x = cx + sin(theta) * width * 0.36f
                out.y = cy + cos(theta) * width * 0.34f
                out.depth = 0.1f + near
                out.scale = 0.76f + 0.39f * near * near * near * near
                out.alpha = 0.7f + 0.3f * near
                out.turn = 0f
            }
        }
    }

    /** Whether a touch starting at [at] belongs to the wheel. */
    fun holds(at: Offset, width: Float, height: Float): Boolean {
        val cy = height * CORE_HEIGHT
        return when (this) {
            ORBITAL_RING -> abs(at.y - cy) < width * 0.32f
            HELIX_ARC -> at.y > cy - height * 0.15f && at.y < cy + width * HELIX_DROP + height * 0.15f
            ECLIPSE_RADAR -> (at - Offset(width / 2f, cy)).getDistance() < width * 0.5f
        }
    }

    companion object {
        val current get() = entries.firstOrNull { it.name == Extras.centerpiece } ?: ORBITAL_RING

        fun next() {
            Extras.centerpiece = entries[(current.ordinal + 1) % entries.size].name
        }
    }
}

/** The spiral drawn behind the helix pods. */
fun helixPath(width: Float, height: Float): Path {
    val path = Path()
    val cy = height * CORE_HEIGHT + width * HELIX_DROP
    var d = -4.5f
    while (d <= 4.5f) {
        val x = width / 2f + sin(d * TAU / HELIX_TURN) * width * 0.34f
        val y = cy + d * height * HELIX_STEP
        if (d == -4.5f) path.moveTo(x, y) else path.lineTo(x, y)
        d += 0.125f
    }
    return path
}

/** Range rings, cross hairs, a sweeping scanner and the blips it picks up. */
class RadarArt(private val cx: Float, private val cy: Float, private val radius: Float) {
    private val centre = Offset(cx, cy)
    private val beam = Brush.sweepGradient(
        0f to Color.Transparent, 0.75f to Color.Transparent, 1f to Doom.Emerald.copy(alpha = 0.42f),
        center = centre
    )
    private val blips = List(14) {
        val angle = it * 2.39996f
        val reach = radius * (0.34f + (it % 5) * 0.14f)
        Offset(cx + cos(angle) * reach, cy + sin(angle) * reach) to (angle % TAU)
    }

    fun draw(scope: DrawScope, time: Float) = with(scope) {
        val line = Stroke(1.dp.toPx())
        for (ring in 1..4) drawCircle(Doom.Emerald, radius * ring / 4f, centre, alpha = 0.22f, style = line)
        drawLine(Doom.Emerald, Offset(cx - radius, cy), Offset(cx + radius, cy), 1.dp.toPx(), alpha = 0.18f)
        drawLine(Doom.Emerald, Offset(cx, cy - radius), Offset(cx, cy + radius), 1.dp.toPx(), alpha = 0.18f)
        val head = (time * 2f) % TAU
        rotate(head * 180f / PI.toFloat(), centre) {
            drawCircle(beam, radius, centre)
            drawLine(Doom.Emerald, centre, Offset(cx + radius, cy), 2.dp.toPx(), alpha = 0.85f)
        }
        blips.forEach { (at, angle) ->
            // Bright as the beam passes, then fading until it comes round again.
            val since = (head - angle + TAU) % TAU
            val glow = exp(-since * 0.9f)
            if (glow > 0.03f) drawCircle(Doom.Titanium, (2f + 3f * glow).dp.toPx(), at, alpha = glow)
        }
    }
}

/** Speed of the wheel, kept between frames for the trails. */
private class Wake {
    var position = 0f
    var nanos = 0L
    var speed = 0f
}

/** Emerald plasma behind a fast wheel, or limestone dust in the Moon realm. */
@Composable
fun WheelTrails(orbit: OrbitState, time: FloatState) {
    val wake = remember { Wake() }
    val spot = remember { Spot() }
    Canvas(Modifier.fillMaxSize()) {
        time.floatValue // keeps fading after the wheel stops
        val position = orbit.position.value
        val now = System.nanoTime()
        val gap = ((now - wake.nanos) / 1_000_000_000f).coerceIn(0.004f, 0.5f)
        val instant = (position - wake.position) / gap
        val faded = wake.speed * exp(-gap * 6f)
        wake.speed = if (abs(instant) > abs(faded)) instant.coerceIn(-30f, 30f) else faded
        wake.position = position
        wake.nanos = now

        val count = orbit.count
        val strength = ((abs(wake.speed) - 1.2f) / 9f).coerceIn(0f, 1f)
        if (count == 0 || strength <= 0f) return@Canvas
        val piece = Centerpiece.current
        val moon = ThemeState.moon
        // A positive speed moves pods towards smaller step numbers, so the tail lies above.
        val back = if (wake.speed > 0f) 1f else -1f
        val length = 0.25f + 1.1f * strength
        val parts = 9
        for (index in 0 until count) {
            var px = 0f
            var py = 0f
            for (part in 0..parts) {
                val f = part / parts.toFloat()
                piece.spot(index - position + back * length * f, count, size.width, size.height, spot)
                if (part > 0 && spot.alpha > 0.05f && abs(spot.y - py) < size.width * 0.2f) {
                    val fade = (1f - f) * strength * spot.alpha
                    if (moon) {
                        val spread = f * 9.dp.toPx()
                        repeat(3) { grain ->
                            val seed = index * 31 + part * 7 + grain * 13
                            drawCircle(
                                Color(0xFFD8C7A0),
                                (1.2f + (seed % 3)).dp.toPx() * spot.scale,
                                Offset(spot.x + sin(seed * 2.1f) * spread, spot.y + cos(seed * 1.3f) * spread),
                                alpha = fade * 0.85f
                            )
                        }
                    } else {
                        val from = Offset(px, py)
                        val to = Offset(spot.x, spot.y)
                        drawLine(Doom.Emerald, from, to, 12.dp.toPx() * (1f - f) * spot.scale, StrokeCap.Round, alpha = fade * 0.4f)
                        drawLine(Color(0xFFD8FFE9), from, to, 3.dp.toPx() * (1f - f), StrokeCap.Round, alpha = fade)
                    }
                }
                px = spot.x
                py = spot.y
            }
        }
    }
}
