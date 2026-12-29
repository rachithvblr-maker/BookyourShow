package com.doomsday.launcher.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.doomsday.launcher.LauncherViewModel
import com.doomsday.launcher.data.AppEntry
import kotlin.math.abs
import kotlin.math.exp
import kotlinx.coroutines.launch

/** A banana-shaped slab of glass, highest in the middle. */
private val ArcShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    moveTo(0f, h * 0.3f)
    quadraticBezierTo(w / 2f, -h * 0.3f, w, h * 0.3f)
    lineTo(w, h)
    quadraticBezierTo(w / 2f, h * 0.65f, 0f, h)
    close()
}

/** Icons swell in a wave under the thumb, with an emerald glow that follows it. */
@Composable
fun MagneticDock(
    apps: List<AppEntry>,
    viewModel: LauncherViewModel,
    onLaunch: (AppEntry, Rect, Offset) -> Unit,
    onMenu: (AppEntry, Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val stage = LocalStage.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val finger = remember { mutableFloatStateOf(0f) }
    val engage = remember { Animatable(0f) }

    Box(
        modifier
            .floating(stage, 4.dp)
            .fillMaxWidth()
            .height(110.dp)
            .edgeLight(stage, ArcShape)
            .background(Doom.Glass, ArcShape)
            .border(1.dp, Doom.Hairline, ArcShape)
            .drawWithCache {
                val reach = 64.dp.toPx()
                val glow = Brush.radialGradient(
                    listOf(Doom.Emerald.copy(alpha = 0.69f), Color.Transparent),
                    center = Offset(0f, size.height),
                    radius = reach
                )
                onDrawBehind {
                    val power = engage.value
                    if (power > 0.01f) {
                        translate(left = finger.floatValue) {
                            drawCircle(glow, reach, Offset(0f, size.height), alpha = power.coerceIn(0f, 1f))
                        }
                    }
                }
            }
            .pointerInput(apps.size) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    finger.floatValue = down.position.x
                    scope.launch { engage.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 360f)) }
                    val slot = size.width.toFloat() / apps.size.coerceAtLeast(1)
                    var hovered = (down.position.x / slot).toInt()
                    var sliding = false
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Initial)
                            .changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        finger.floatValue = change.position.x
                        val moved = change.position - down.position
                        if (abs(moved.x) > viewConfiguration.touchSlop && abs(moved.x) > abs(moved.y)) sliding = true
                        if (sliding) {
                            // Claiming the slide cancels the tap and keeps the drawer closed.
                            change.consume()
                            val now = (change.position.x / slot).toInt()
                            if (now != hovered) {
                                hovered = now
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                        }
                    }
                    scope.launch { engage.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 360f)) }
                }
            }
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
            apps.forEachIndexed { index, app ->
                AppTile(
                    app = app,
                    tinted = viewModel.prefs.isTinted(app.key),
                    repository = viewModel.repository,
                    onLaunch = onLaunch,
                    onMenu = onMenu,
                    showLabel = false,
                    cascadeIndex = index,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            val slot = size.width.coerceAtLeast(1f)
                            val offset = (finger.floatValue - slot * (index + 0.5f)) / slot
                            val power = engage.value
                            val wave = exp(-offset * offset * 1.3f) * power
                            scaleX = 1f + 0.45f * wave
                            scaleY = 1f + 0.45f * wave
                            // Follow the curve of the slab.
                            val curve = (index - (apps.size - 1) / 2f) / 2f
                            translationY = 8.dp.toPx() + curve * curve * 27.dp.toPx() - 22.dp.toPx() * wave
                            translationX = -offset * exp(-offset * offset * 0.5f) * power * 11.dp.toPx()
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        }
                )
            }
        }
    }
}
