package com.doomsday.launcher.ui

import android.content.Intent
import android.content.IntentFilter
import android.graphics.Paint
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doomsday.launcher.core.Extras
import com.doomsday.launcher.incursion.IncursionClock
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val SYNODIC = 29.530588853
/** A new moon: 6 January 2000, 18:14 UTC. */
private const val NEW_MOON = 947_182_440_000L

/** How far through the lunar month [millis] is: 0 new, 0.5 full. */
fun moonPhase(millis: Long): Float {
    val days = (millis - NEW_MOON) / 86_400_000.0
    return (((days % SYNODIC) + SYNODIC) % SYNODIC / SYNODIC).toFloat()
}

/**
 * The gauge built into the edge of the wheel. Doomsday shows the incursion and the
 * phone's heat; Moon Knight shows the moon's phase on a watch dial.
 */
@Composable
fun RealmRim(time: FloatState) {
    val context = LocalContext.current
    val now = remember { mutableLongStateOf(System.currentTimeMillis()) }
    val heat = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        IncursionClock.load(context)
        while (true) {
            now.longValue = System.currentTimeMillis()
            val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            heat.floatValue = (battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
            delay(20_000)
        }
    }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER } }
    Canvas(Modifier.fillMaxSize()) {
        val moment = now.longValue
        val centre = Offset(size.width / 2f, size.height * CORE_HEIGHT)
        if (ThemeState.moon) lunarDial(centre, moment)
        else incursionGauge(centre, heat.floatValue, time.floatValue, paint)
    }
}

private fun DrawScope.incursionGauge(centre: Offset, heat: Float, time: Float, paint: Paint) {
    val rx = size.width * 0.47f
    val ry = size.width * (RING_Y * Extras.ringTilt + 0.09f)
    val corner = Offset(centre.x - rx, centre.y - ry)
    val box = Size(rx * 2f, ry * 2f)
    val thick = Stroke(5.dp.toPx(), cap = StrokeCap.Butt)
    val remaining = IncursionClock.remaining()
    val closeness = if (remaining == null) 0f
    else (1f - remaining / IncursionClock.span()).coerceIn(0f, 1f)
    val warmth = ((heat - 25f) / 20f).coerceIn(0f, 1f)
    val alarm = remaining != null && remaining < 120f

    // Left arc: the incursion. Right arc: battery heat. Both fill upwards.
    for (i in 0 until 14) {
        val f = i / 14f
        val incursionLit = f < closeness
        val heatLit = f < warmth
        val pulse = if (alarm) 0.6f + 0.4f * sin(time * 8f) else 1f
        drawArc(
            if (incursionLit) Color(0xFFFF5A4D) else Doom.Emerald,
            145f + i * 5f, 3.4f, false, corner, box,
            alpha = if (incursionLit) pulse else 0.2f, style = thick
        )
        drawArc(
            if (heatLit && warmth > 0.65f) Color(0xFFFFB347) else Doom.Emerald,
            35f - i * 5f - 3.4f, 3.4f, false, corner, box,
            alpha = if (heatLit) 0.95f else 0.2f, style = thick
        )
    }
    val countdown = when {
        remaining == null -> "NO INCURSION"
        remaining <= 0f -> "IMPACT"
        remaining >= 3600f -> "T-%d:%02dH".format((remaining / 3600).toInt(), (remaining / 60).toInt() % 60)
        else -> "T-%d:%02d".format((remaining / 60).toInt(), remaining.toInt() % 60)
    }
    paint.color = Doom.Titanium.toArgb()
    paint.textSize = 9.sp.toPx()
    paint.alpha = 190
    val y = centre.y - ry * 0.95f
    drawIntoCanvas {
        it.nativeCanvas.drawText(countdown, size.width * 0.17f, y, paint)
        it.nativeCanvas.drawText("%.0f°C".format(heat), size.width * 0.83f, y, paint)
    }
}

private fun DrawScope.lunarDial(centre: Offset, moment: Long) {
    val gold = Color(Egypt.ELECTRUM)
    val radius = size.width * 0.345f
    drawCircle(gold, radius, centre, alpha = 0.35f, style = Stroke(1.dp.toPx()))
    fun at(turn: Float, reach: Float): Offset {
        val angle = turn * 2f * PI.toFloat() - PI.toFloat() / 2f
        return centre + Offset(cos(angle) * reach, sin(angle) * reach)
    }
    for (i in 0 until 60) {
        val major = i % 5 == 0
        drawLine(
            gold, at(i / 60f, radius), at(i / 60f, radius + (if (major) 9 else 4).dp.toPx()),
            (if (major) 2 else 1).dp.toPx(), alpha = if (major) 0.9f else 0.45f
        )
    }
    val calendar = Calendar.getInstance().apply { timeInMillis = moment }
    val minute = calendar.get(Calendar.MINUTE) / 60f
    val hour = (calendar.get(Calendar.HOUR) + minute) / 12f
    drawLine(Color(Egypt.IVORY), at(hour, radius - 14.dp.toPx()), at(hour, radius), 4.dp.toPx(), StrokeCap.Round)
    drawCircle(Color(Egypt.SILVER), 3.5.dp.toPx(), at(minute, radius + 13.dp.toPx()))

    // The moon as it looks tonight, set into the top of the dial.
    val phase = moonPhase(moment)
    val disc = 13.dp.toPx()
    val top = centre + Offset(0f, -radius - 24.dp.toPx())
    drawCircle(Color(0xFF10131C), disc, top)
    val waxing = phase < 0.5f
    val curve = cos(phase * 2f * PI.toFloat())
    // Lit part drawn as thin rows between the limb and the terminator.
    var dy = -disc
    while (dy <= disc) {
        val half = kotlin.math.sqrt((disc * disc - dy * dy).coerceAtLeast(0f))
        val from = if (waxing) half * curve else -half
        val to = if (waxing) half else -half * curve
        if (abs(to - from) > 0.5f) {
            drawLine(Color(Egypt.IVORY), top + Offset(from, dy), top + Offset(to, dy), 1.6f)
        }
        dy += 1.2f
    }
    drawCircle(gold, disc, top, style = Stroke(1.5.dp.toPx()))
}
