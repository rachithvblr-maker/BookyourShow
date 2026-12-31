package com.doomsday.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.doomsday.launcher.audio.RealmSoundEngine

/** A diagonal blade wipes the old realm away and uncovers the new one. */
@Composable
fun RealmBlade() {
    val target = ThemeState.pending ?: return
    val context = LocalContext.current
    val progress = remember(target) { Animatable(0f) }
    LaunchedEffect(target) {
        progress.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        ThemeState.commit(context, target)
        RealmSoundEngine.realmChanged(context)
        progress.animateTo(2f, tween(340, easing = FastOutSlowInEasing))
        ThemeState.pending = null
    }
    val edgeColor = if (target == ThemeMode.MOON_KNIGHT) Color(0xFFD4AF37) else Color(0xFF00FF88)
    val curtain = Path()
    Canvas(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
        val p = progress.value
        val slant = size.width * 0.5f
        val span = size.width + slant
        val left = if (p <= 1f) -slant else -slant + span * (p - 1f)
        val right = if (p <= 1f) span * p else span
        curtain.reset()
        curtain.moveTo(left, size.height)
        curtain.lineTo(left + slant, 0f)
        curtain.lineTo(right + slant, 0f)
        curtain.lineTo(right, size.height)
        curtain.close()
        drawPath(curtain, Color(0xFF050607))
        val edge = if (p <= 1f) right else left
        drawLine(edgeColor, Offset(edge, size.height), Offset(edge + slant, 0f), 14.dp.toPx(), alpha = 0.3f)
        drawLine(Color(0xFFEFE6D5), Offset(edge, size.height), Offset(edge + slant, 0f), 2.dp.toPx())
    }
}
