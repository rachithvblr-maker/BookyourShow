package com.doomsday.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Animation state shared by every layer. Read its values only in draw or layer blocks. */
@Stable
class Stage(val tilt: Tilt) {
    val pulse = Animatable(0f)
    val ignition = Animatable(1f)
    var origin by mutableStateOf(Offset.Zero)

    /** Assembly progress for the hero bar, orbit and dock, in that order. */
    val shards = List(3) { Animatable(1f) }

    /** Bumped on each unlock or return home to restart the icon cascade. */
    var arrival by mutableIntStateOf(0)
}

val LocalStage = staticCompositionLocalOf<Stage> { error("Stage not provided") }

private fun Path.chamfer(size: Size, cut: Float) {
    moveTo(cut, 0f)
    lineTo(size.width - cut, 0f)
    lineTo(size.width, cut)
    lineTo(size.width, size.height - cut)
    lineTo(size.width - cut, size.height)
    lineTo(cut, size.height)
    lineTo(0f, size.height - cut)
    lineTo(0f, cut)
    close()
}

val ChamferTile = GenericShape { size, _ -> chamfer(size, size.minDimension * 0.22f) }
val ChamferPanel = GenericShape { size, _ -> chamfer(size, size.minDimension * 0.28f) }

/** Uneven light-up while the ignition runs, steady afterwards. */
private fun flicker(progress: Float): Float = when {
    progress >= 1f -> 1f
    (progress * 19f).toInt() % 3 == 1 -> progress * 0.2f
    else -> progress
}

/** Flies a panel in from depth on a turned axis and locks it into place. */
fun Modifier.shard(stage: Stage, index: Int, fromX: Float, fromY: Float, turnX: Float, turnY: Float): Modifier =
    graphicsLayer {
        val p = stage.shards[index].value
        val away = 1f - p
        translationX = fromX.dp.toPx() * away
        translationY = fromY.dp.toPx() * away
        rotationX = turnX * away
        rotationY = turnY * away
        scaleX = 1f - 0.45f * away
        scaleY = 1f - 0.45f * away
        alpha = p.coerceIn(0f, 1f)
        cameraDistance = 9f * density
    }

/** Floats a glass card above the core: it shifts and turns slightly with the phone. */
fun Modifier.floating(stage: Stage, depth: Dp): Modifier = graphicsLayer {
    val x = stage.tilt.x.floatValue
    val y = stage.tilt.y.floatValue
    translationX = x * depth.toPx()
    translationY = -y * depth.toPx()
    rotationY = x * 4f
    rotationX = y * 4f
    cameraDistance = 16f * density
}

/** Emerald rim light that moves from edge to edge as the phone tilts. */
fun Modifier.edgeLight(stage: Stage, shape: androidx.compose.ui.graphics.Shape): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val stroke = Stroke(1.6.dp.toPx())
    val wide = Stroke(5.dp.toPx())
    val left = Brush.horizontalGradient(0f to Doom.Emerald, 0.55f to Color.Transparent)
    val right = Brush.horizontalGradient(0.45f to Color.Transparent, 1f to Doom.Emerald)
    onDrawWithContent {
        drawContent()
        val power = flicker(stage.ignition.value)
        val x = stage.tilt.x.floatValue
        val leftAlpha = (0.4f + x * 0.9f).coerceIn(0.05f, 1f) * power
        val rightAlpha = (0.4f - x * 0.9f).coerceIn(0.05f, 1f) * power
        drawOutline(outline, left, alpha = leftAlpha * 0.18f, style = wide)
        drawOutline(outline, left, alpha = leftAlpha, style = stroke)
        drawOutline(outline, right, alpha = rightAlpha * 0.18f, style = wide)
        drawOutline(outline, right, alpha = rightAlpha, style = stroke)
    }
}
