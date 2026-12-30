package com.doomsday.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doomsday.launcher.data.AppEntry
import com.doomsday.launcher.core.Extras
import com.doomsday.launcher.peek.PeekStore
import androidx.compose.ui.draw.drawWithContent
import com.doomsday.launcher.data.AppRepository
import com.doomsday.launcher.data.Glyph
import com.doomsday.launcher.data.IconBitmap

/** Luminance mapped onto a silver-to-mint ramp, so any icon matches the theme. */
private val TitaniumFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.17f, 0.57f, 0.06f, 0f, 12f,
            0.19f, 0.65f, 0.07f, 0f, 20f,
            0.18f, 0.61f, 0.06f, 0f, 17f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)
/** The same treatment warmed to ivory and gold. */
private val GoldFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.24f, 0.80f, 0.08f, 0f, 14f,
            0.19f, 0.66f, 0.07f, 0f, 8f,
            0.11f, 0.36f, 0.04f, 0f, 4f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)
private val Squircle = RoundedCornerShape(32)

/** Remembers where an icon sits and where it was touched, without recomposing. */
private class BoundsHolder {
    var rect: Rect = Rect.Zero
    var press: Offset = Offset.Zero
    val point: Offset get() = rect.topLeft + press
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppTile(
    app: AppEntry,
    tinted: Boolean,
    repository: AppRepository,
    onLaunch: (AppEntry, Rect, Offset) -> Unit,
    onMenu: (AppEntry, Offset) -> Unit,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
    cascadeIndex: Int? = null
) {
    val stage = LocalStage.current
    val bounds = remember { BoundsHolder() }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val glow = animateFloatAsState(if (pressed) 1f else 0f, spring(stiffness = 600f), label = "glow")
    val enter = remember { Animatable(1f) }

    LaunchedEffect(stage.arrival) {
        if (cascadeIndex != null && stage.arrival > 0) {
            enter.snapTo(0f)
            delay(40L + cascadeIndex * 30L)
            enter.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 360f))
        }
    }

    Column(
        modifier
            .onGloballyPositioned { bounds.rect = it.boundsInRoot() }
            .pointerInput(Unit) {
                awaitEachGesture {
                    bounds.press = awaitFirstDown(requireUnconsumed = false).position
                }
            }
            .graphicsLayer {
                val arrived = enter.value
                var scale = (0.4f + 0.6f * arrived) * (1f - 0.1f * glow.value)
                var shiftX = 0f
                var shiftY = (1f - arrived) * 70.dp.toPx()
                // Singularity: the tapped tile swells and its neighbours are dragged towards it.
                val breach = stage.pulse.value
                if (breach > 0f && breach < 1f) {
                    val away = bounds.rect.center - stage.origin
                    val distance = away.getDistance()
                    val wave = sin(breach * PI.toFloat())
                    if (distance < bounds.rect.width * 0.6f) {
                        scale *= 1f + 0.22f * wave
                    } else {
                        val push = -30.dp.toPx() * wave / (1f + distance / 320.dp.toPx())
                        shiftX = away.x / distance * push
                        shiftY += away.y / distance * push
                        scale *= 1f - 0.08f * wave
                    }
                }
                scaleX = scale
                scaleY = scale
                translationX = shiftX
                translationY = shiftY
                alpha = arrived.coerceIn(0f, 1f) * if (Extras.focused(app.key)) 0.22f else 1f
            }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = { onLaunch(app, bounds.rect, bounds.point) },
                onLongClick = { onMenu(app, bounds.point) }
            )
            .drawWithContent {
                drawContent()
                // A turquoise or emerald light on apps with notifications waiting.
                if (Extras.badges && app.component.packageName in PeekStore.packages) {
                    val at = Offset(size.width / 2f + 24.dp.toPx(), size.height / 2f - 24.dp.toPx())
                    drawCircle(Doom.DeepEmerald, 9.dp.toPx(), at, alpha = 0.35f)
                    drawCircle(Doom.Emerald, 5.dp.toPx(), at)
                }
            }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AppIcon(
            app, tinted, repository,
            Modifier
                .size(58.dp)
                .drawBehind {
                    val g = glow.value
                    if (g > 0f) {
                        drawCircle(Doom.Emerald, size.width * 0.82f, alpha = 0.22f * g)
                        drawCircle(Doom.Emerald, size.width * 0.66f, alpha = 0.3f * g)
                    }
                }
                .border(1.dp, Doom.Hairline, ChamferTile)
        )
        if (showLabel) {
            Spacer(Modifier.height(6.dp))
            Text(
                app.label,
                color = Doom.Titanium,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

/** One cell of the drawer's two-column matrix. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppCard(
    app: AppEntry,
    tinted: Boolean,
    repository: AppRepository,
    onLaunch: (AppEntry, Rect, Offset) -> Unit,
    onMenu: (AppEntry, Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val bounds = remember { BoundsHolder() }
    Row(
        modifier
            .padding(5.dp)
            .fillMaxWidth()
            .glass(ChamferPanel, Doom.Glass)
            .onGloballyPositioned { bounds.rect = it.boundsInRoot() }
            .pointerInput(Unit) {
                awaitEachGesture {
                    bounds.press = awaitFirstDown(requireUnconsumed = false).position
                }
            }
            .combinedClickable(
                onClick = { onLaunch(app, bounds.rect, bounds.point) },
                onLongClick = { onMenu(app, bounds.point) }
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(app, tinted, repository, Modifier.size(48.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            app.label,
            color = Doom.Titanium,
            fontSize = 13.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AppIcon(app: AppEntry, tinted: Boolean, repository: AppRepository, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(ChamferTile)
            .background(Doom.Glass)
            .drawWithCache {
                val edge = Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.5f to Color(0xF0F4F7F6),
                    1f to Color.Transparent
                )
                val cut = size.minDimension * 0.22f
                val line = 1.5.dp.toPx()
                onDrawWithContent {
                    drawContent()
                    drawRect(edge, Offset(cut, 0f), Size(size.width - cut * 2f, line))
                    drawLine(Doom.Emerald, Offset(size.width - cut, size.height), Offset(size.width, size.height - cut), line * 2f)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (tinted && app.glyph != null) {
            GlyphIcon(app.glyph, Modifier.size(30.dp))
        } else {
            val icon by produceState<IconBitmap?>(repository.cached(app, tinted), app, tinted) {
                value = repository.loadIcon(app, tinted)
            }
            icon?.let {
                Image(
                    bitmap = it.image,
                    contentDescription = app.label,
                    colorFilter = when {
                        it.custom -> null
                        it.monochrome -> ColorFilter.tint(Doom.Titanium)
                        tinted -> if (ThemeState.moon) GoldFilter else TitaniumFilter
                        else -> null
                    },
                    modifier = if (it.monochrome) Modifier.size(40.dp) else Modifier.size(42.dp).clip(Squircle)
                )
            }
        }
    }
}

/** Glyph outlines on a 24 x 24 grid, built once. The second path is the emerald accent. */
private val GLYPHS: Map<Glyph, Pair<Path, Path>> by lazy {
    Glyph.entries.associateWith { glyph ->
        val line = Path()
        val accent = Path()
        fun Path.circle(x: Float, y: Float, r: Float) = addOval(Rect(x - r, y - r, x + r, y + r))
        fun Path.box(l: Float, t: Float, r: Float, b: Float, c: Float) =
            addRoundRect(RoundRect(l, t, r, b, CornerRadius(c, c)))
        when (glyph) {
            Glyph.PHONE -> {
                line.apply {
                    moveTo(5f, 4f); lineTo(9f, 3.5f); lineTo(11f, 8.5f); lineTo(8.5f, 10f)
                    cubicTo(10f, 13f, 11f, 14f, 14f, 15.5f)
                    lineTo(15.5f, 13f); lineTo(20.5f, 15f); lineTo(20f, 19f)
                    cubicTo(19f, 23f, 3f, 14f, 5f, 4f)
                    close()
                }
                accent.apply { moveTo(14f, 4f); cubicTo(17.5f, 4.5f, 19.5f, 6.5f, 20f, 10f) }
            }
            Glyph.MESSAGES -> {
                line.apply {
                    moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 16f); lineTo(10f, 16f)
                    lineTo(5f, 20f); lineTo(5f, 16f); lineTo(4f, 16f); close()
                }
                accent.apply { moveTo(8f, 9f); lineTo(16f, 9f); moveTo(8f, 12f); lineTo(13f, 12f) }
            }
            Glyph.CAMERA -> {
                line.apply {
                    box(3f, 7f, 21f, 19f, 2.5f)
                    moveTo(8f, 7f); lineTo(9.5f, 4.5f); lineTo(14.5f, 4.5f); lineTo(16f, 7f)
                }
                accent.circle(12f, 13f, 3.5f)
            }
            Glyph.BROWSER -> {
                line.circle(12f, 12f, 9f)
                accent.apply { moveTo(16f, 8f); lineTo(13.5f, 13.5f); lineTo(8f, 16f); lineTo(10.5f, 10.5f); close() }
            }
            Glyph.SETTINGS -> {
                line.apply {
                    moveTo(12f, 3f); lineTo(19.8f, 7.5f); lineTo(19.8f, 16.5f); lineTo(12f, 21f)
                    lineTo(4.2f, 16.5f); lineTo(4.2f, 7.5f); close()
                }
                accent.circle(12f, 12f, 3.2f)
            }
            Glyph.MUSIC -> {
                line.apply { moveTo(9f, 18f); lineTo(9f, 5f); lineTo(19f, 3.5f); lineTo(19f, 16f) }
                accent.apply { circle(6.5f, 18f, 2.5f); circle(16.5f, 16f, 2.5f) }
            }
        }
        line to accent
    }
}

@Composable
fun GlyphIcon(glyph: Glyph, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val (line, accent) = GLYPHS.getValue(glyph)
        val stroke = Stroke(1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        scale(size.width / 24f, pivot = Offset.Zero) {
            drawPath(line, Doom.Titanium, style = stroke)
            drawPath(accent, Doom.Emerald, style = stroke)
        }
    }
}
