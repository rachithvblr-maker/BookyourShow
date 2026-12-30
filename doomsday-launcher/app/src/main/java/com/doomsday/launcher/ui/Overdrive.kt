package com.doomsday.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.doomsday.launcher.core.sensors.Haptics
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Triple tap: a two second eclipse (or incursion) with a shockwave. */
@Composable
fun Overdrive(onDone: () -> Unit) {
    val context = LocalContext.current
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        Haptics.pattern(context, longArrayOf(0, 60, 200, 60, 180, 80, 120, 450))
        progress.animateTo(1f, tween(2000, easing = LinearEasing))
        onDone()
    }
    Canvas(Modifier.fillMaxSize()) {
        val p = progress.value
        val center = Offset(size.width / 2f, size.height * CORE_HEIGHT)
        val dim = (sin(p * PI.toFloat()) * 1.4f).coerceIn(0f, 1f)
        drawRect(Color.Black, alpha = 0.85f * dim)
        val radius = size.width * 0.24f
        val glow = if (ThemeState.moon) Color(Egypt.ELECTRUM) else Color(0xFF00E676)
        drawCircle(
            Brush.radialGradient(listOf(glow.copy(alpha = 0.8f * dim), Color.Transparent), center, radius * 2.4f),
            radius * 2.4f, center
        )
        // The shadow slides across until it covers the light.
        val slide = (p / 0.55f).coerceAtMost(1f)
        drawCircle(Color.White, radius, center, alpha = dim)
        drawCircle(Color.Black, radius * 0.97f, center + Offset((1f - slide) * radius * 2.4f, 0f), alpha = dim)
        if (p > 0.55f) {
            val wave = (p - 0.55f) / 0.45f
            repeat(3) { i ->
                val w = (wave - i * 0.12f).coerceIn(0f, 1f)
                if (w > 0f) drawCircle(
                    glow, radius + size.height * w, center, alpha = 1f - w, style = Stroke((14 - i * 4).dp.toPx())
                )
            }
            for (i in 0 until 40) {
                val angle = i * 2f * PI.toFloat() / 40f
                val reach = radius + size.width * wave * (0.6f + (i % 5) * 0.15f)
                drawCircle(
                    glow, 3.dp.toPx(), center + Offset(cos(angle) * reach, sin(angle) * reach), alpha = 1f - wave
                )
            }
        }
    }
}

/** Energy gathering round the core while it is held. [charge] runs 0 to 1. */
@Composable
fun CoreCharge(charge: State<Float>) {
    Canvas(Modifier.fillMaxSize()) {
        val c = charge.value
        if (c <= 0f) return@Canvas
        val center = Offset(size.width / 2f, size.height * CORE_HEIGHT)
        val radius = size.width * CORE
        drawArc(
            Doom.Emerald, -90f, 360f * c, false,
            Offset(center.x - radius, center.y - radius),
            androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
            style = Stroke(6.dp.toPx())
        )
        for (i in 0 until 48) {
            val angle = i * 2.39996f + c * 7f
            val travel = 1f - ((c * 3f + i / 48f) % 1f)
            val reach = radius * (1f + travel * 0.9f)
            drawCircle(
                Doom.Emerald, (1.5f + 2.5f * c).dp.toPx(),
                center + Offset(cos(angle) * reach, sin(angle) * reach), alpha = c * (1f - travel * 0.7f)
            )
        }
    }
}
