package com.doomsday.launcher.ui

import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doomsday.launcher.LauncherViewModel
import com.doomsday.launcher.data.AppEntry
import com.doomsday.launcher.core.Extras
import kotlinx.coroutines.flow.drop
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import com.doomsday.launcher.audio.RealmSoundEngine
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.random.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Core radius, ring radii and centre height, as fractions of the screen. */
const val CORE = 0.21f
const val RING_X = 0.385f
const val RING_Y = 0.21f
const val CORE_HEIGHT = 0.43f

/**
 * Ring position measured in apps: a value of 2 puts the third app at the front.
 * Dragging moves it directly; a fling carries momentum into a detent.
 */
class OrbitState {
    val position = Animatable(0f)
    /** How far the apps are thrown outwards by a shake, 0 to 1. */
    val scatter = Animatable(0f)
    var count = 0

    /** A shake spins the wheel to a random app, flinging the pods out on the way. */
    suspend fun scramble() = coroutineScope {
        if (count < 2) return@coroutineScope
        val jump = (count + Random.nextInt(1, count)) * if (Random.nextBoolean()) 1 else -1
        launch {
            scatter.animateTo(1f, tween(180))
            scatter.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 180f))
        }
        position.animateTo(
            (position.value.roundToInt() + jump).toFloat(),
            spring(dampingRatio = 0.72f, stiffness = 55f)
        )
    }

    /** Pixels of finger travel that advance the ring by one app. */
    private fun travel(width: Float): Float =
        (2f * PI.toFloat() * width * RING_X) / count.coerceAtLeast(1)

    suspend fun drag(pixels: Float, width: Float) {
        position.snapTo(position.value - pixels / travel(width))
    }

    suspend fun fling(velocity: Float, width: Float) {
        val speed = -velocity / travel(width)
        val friction = Extras.friction
        val reach = count.coerceAtLeast(1) * 2f / friction
        val projected = position.value + (speed * 0.22f / friction).coerceIn(-reach, reach)
        position.animateTo(
            projected.roundToInt().toFloat(),
            spring(dampingRatio = 0.8f, stiffness = 110f * friction),
            initialVelocity = speed
        )
    }
}

/**
 * Apps orbit the core on a tilted ellipse. Only placement reads the ring position, so
 * spinning never recomposes, and apps on the far side pass behind the sphere.
 */
@Composable
fun OrbitRing(
    apps: List<AppEntry>,
    orbit: OrbitState,
    time: FloatState,
    viewModel: LauncherViewModel,
    onLaunch: (AppEntry, Rect, Offset) -> Unit,
    onMenu: (AppEntry, Offset) -> Unit
) {
    val stage = LocalStage.current
    val view = LocalView.current
    val count = apps.size
    orbit.count = count

    LaunchedEffect(orbit) {
        snapshotFlow { orbit.position.value.roundToInt() }.drop(1).collect {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            RealmSoundEngine.click(view.context)
        }
    }
    val front by remember(orbit, count) {
        derivedStateOf { if (count == 0) -1 else orbit.position.value.roundToInt().mod(count) }
    }

    Layout(
        modifier = Modifier.fillMaxSize().shard(stage, 1, 0f, 60f, 0f, -28f),
        content = {
            // The dark centre sphere is optional, so wallpapers show through.
            val sphere = viewModel.prefs.sphere
            when {
                // The orrery is open rings and a crescent, never a solid disc.
                ThemeState.moon -> MoonOrrery(time, stage)
                sphere -> EclipseCore(time, stage)
                else -> Box(Modifier)
            }
            apps.forEach { app ->
                key(app.key) {
                    AppTile(
                        app = app,
                        tinted = viewModel.prefs.isTinted(app.key),
                        repository = viewModel.repository,
                        onLaunch = onLaunch,
                        onMenu = onMenu,
                        showLabel = false
                    )
                }
            }
            // Emerald pool cast by the front app onto the core.
            Box(
                Modifier
                    .size(width = 130.dp, height = 56.dp)
                    .drawWithCache {
                        val glow = Brush.radialGradient(
                            listOf(Doom.Emerald.copy(alpha = 0.56f), Color.Transparent),
                            radius = size.width / 2f
                        )
                        onDrawBehind {
                            if (viewModel.prefs.sphere) drawOval(glow)
                        }
                    }
            )
            Text(
                apps.getOrNull(front)?.label.orEmpty(),
                color = Doom.Titanium,
                fontSize = 14.sp,
                letterSpacing = 2.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                // With extra orbits, tapping the name moves to the next one.
                modifier = Modifier
                    .clickable(enabled = Extras.rings.isNotEmpty()) {
                        Extras.ringIndex = (Extras.ringIndex + 1) % (Extras.rings.size + 1)
                    }
                    .padding(horizontal = 24.dp, vertical = 6.dp)
            )
            OrbitTrack(time, near = false)
            OrbitTrack(time, near = true)
            if (ThemeState.moon) PodCartouche() else Reticle(time)
            WheelTrails(orbit, time)
            RealmRim(time)
        }
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val loose = Constraints(maxWidth = width, maxHeight = height)
        val coreSize = (width * if (ThemeState.moon) 0.66f else CORE * 2f).roundToInt()
        val tileSize = Extras.podSize.dp.roundToPx()

        val core = measurables[0].measure(Constraints.fixed(coreSize, coreSize))
        val tiles = List(count) { measurables[it + 1].measure(Constraints.fixed(tileSize, tileSize)) }
        val pool = measurables[count + 1].measure(loose)
        val label = measurables[count + 2].measure(loose)
        val full = Constraints.fixed(width, height)
        val farTrack = measurables[count + 3].measure(full)
        val nearTrack = measurables[count + 4].measure(full)
        val reticleSize = 104.dp.roundToPx()
        val reticle = measurables[count + 5].measure(Constraints.fixed(reticleSize, reticleSize))
        val trails = measurables[count + 6].measure(full)
        val rim = measurables[count + 7].measure(full)
        val spot = Spot()

        layout(width, height) {
            val cx = width / 2f
            val cy = height * CORE_HEIGHT
            val ringY = width * RING_Y * Extras.ringTilt
            val position = orbit.position.value
            val piece = Centerpiece.current
            val scatter = orbit.scatter.value

            core.placeWithLayer((cx - coreSize / 2f).roundToInt(), (cy - coreSize / 2f).roundToInt(), 0f)
            pool.placeWithLayer((cx - pool.width / 2f).roundToInt(), (cy + ringY * 0.72f).roundToInt(), 0.5f)

            rim.place(0, 0, -2.5f)
            farTrack.place(0, 0, -2f)
            trails.place(0, 0, -1.6f)
            nearTrack.place(0, 0, 0.01f)
            if (count > 0) {
                piece.spot(0f, count, width.toFloat(), height.toFloat(), spot)
                reticle.place(
                    (spot.x - reticleSize / 2f).roundToInt(), (spot.y - reticleSize / 2f).roundToInt(), 1.05f
                )
            }

            tiles.forEachIndexed { index, tile ->
                piece.spot(index - position, count, width.toFloat(), height.toFloat(), spot)
                // Faded helix pods are left out, so they cannot be tapped unseen.
                if (spot.alpha < 0.05f) return@forEachIndexed
                val throwOut = 1f + scatter * if (index % 2 == 0) 0.22f else -0.3f
                val x = cx + (spot.x - cx) * throwOut - tileSize / 2f
                val y = cy + (spot.y - cy) * throwOut - tileSize / 2f
                val size = spot.scale
                val fade = spot.alpha
                val turn = spot.turn
                tile.placeWithLayer(x.roundToInt(), y.roundToInt(), spot.depth) {
                    scaleX = size
                    scaleY = size
                    alpha = fade
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    rotationY = turn
                    rotationZ = scatter * if (index % 2 == 0) 24f else -24f
                    cameraDistance = 12f * density
                }
            }
            label.placeWithLayer((cx - label.width / 2f).roundToInt(), (cy + ringY + tileSize * 0.72f).roundToInt(), 2f)
        }
    }
}

/** Half of the orbit path, with a comet running along it. */
@Composable
private fun OrbitTrack(time: FloatState, near: Boolean) {
    Box(
        Modifier.drawWithCache {
            val rx = size.width * RING_X
            val ry = size.width * RING_Y * Extras.ringTilt
            val cx = size.width / 2f
            val cy = size.height * CORE_HEIGHT
            val topLeft = Offset(cx - rx, cy - ry)
            val box = Size(rx * 2f, ry * 2f)
            val start = if (near) 0f else 180f
            val line = Stroke(1.2.dp.toPx())
            val soft = Stroke(6.dp.toPx())
            val dot = 3.dp.toPx()
            val radar = RadarArt(cx, cy, size.width * 0.36f)
            val helix = helixPath(size.width, size.height)
            onDrawBehind {
                val strength = if (near) 1f else 0.4f
                val piece = Centerpiece.current
                if (piece == Centerpiece.HELIX_ARC) {
                    if (!near) {
                        drawPath(helix, Doom.Emerald, alpha = 0.10f, style = soft)
                        drawPath(helix, Doom.Emerald, alpha = 0.40f, style = line)
                    }
                    return@onDrawBehind
                }
                if (piece == Centerpiece.ECLIPSE_RADAR) {
                    if (!near) radar.draw(this, time.floatValue)
                    return@onDrawBehind
                }
                drawArc(Doom.Emerald, start, 180f, false, topLeft, box, alpha = 0.10f * strength, style = soft)
                drawArc(Doom.Emerald, start, 180f, false, topLeft, box, alpha = 0.45f * strength, style = line)
                val head = time.floatValue * 1.1f
                for (i in 0 until 14) {
                    val a = (head - i * 0.045f) % (2f * PI.toFloat())
                    val angle = if (a < 0f) a + 2f * PI.toFloat() else a
                    if ((angle < PI.toFloat()) == near) {
                        val fade = 1f - i / 14f
                        drawCircle(
                            Doom.Titanium,
                            dot * fade,
                            Offset(cx + cos(angle) * rx, cy + sin(angle) * ry),
                            alpha = fade * strength
                        )
                    }
                }
            }
        }
    )
}

/** A standing cartouche around the front app. */
@Composable
private fun PodCartouche() {
    Box(
        Modifier.drawWithCache {
            val art = TempleArt()
            val unit = 1.dp.toPx()
            onDrawBehind {
                drawIntoCanvas {
                    val canvas = it.nativeCanvas
                    // Drawn on its side and turned, so the carnelian ties sit at top and bottom.
                    canvas.save()
                    canvas.rotate(90f, size.width / 2f, size.height / 2f)
                    val half = size.width / 2f
                    art.cartouche(canvas, half - 46 * unit, half - 42 * unit, half + 46 * unit, half + 42 * unit, unit)
                    canvas.restore()
                }
            }
        }
    )
}

/** Turning brackets that lock on to the front app. */
@Composable
private fun Reticle(time: FloatState) {
    Box(
        Modifier
            .graphicsLayer {
                rotationZ = time.floatValue * 40f
                val beat = 1f + 0.04f * sin(time.floatValue * 3f)
                scaleX = beat
                scaleY = beat
            }
            .drawWithCache {
                val inset = 4.dp.toPx()
                val corner = Offset(inset, inset)
                val box = Size(size.width - inset * 2f, size.height - inset * 2f)
                val thick = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round)
                val glow = Stroke(8.dp.toPx(), cap = StrokeCap.Round)
                onDrawBehind {
                    for (i in 0 until 3) {
                        drawArc(Doom.Emerald, i * 120f, 46f, false, corner, box, alpha = 0.22f, style = glow)
                        drawArc(Doom.Emerald, i * 120f, 46f, false, corner, box, style = thick)
                    }
                }
            }
    )
}

/** The sphere itself, with accretion arcs and astrolabe rings turning on the GPU. */
@Composable
private fun EclipseCore(time: FloatState, stage: Stage) {
    Box(
        Modifier.graphicsLayer {
            val breach = stage.pulse.value
            val beat = 1f + 0.025f * sin(time.floatValue * 1.6f)
            val flare = if (breach > 0f && breach < 1f) 0.16f * sin(breach * PI.toFloat()) else 0f
            scaleX = beat + flare
            scaleY = beat + flare
        }
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .drawWithCache {
                    val radius = size.minDimension / 2f
                    val center = Offset(radius, radius)
                    val body = Brush.radialGradient(
                        listOf(Color(0xFF000101), Color(0xFF06120C), Color(0xFF123A27)),
                        center = center,
                        radius = radius
                    )
                    val flash = Brush.radialGradient(
                        listOf(Color(0xFFEFFFF6), Color(0xFF00E676), Color.Transparent),
                        center = center,
                        radius = radius
                    )
                    val rim = Stroke(2.dp.toPx())
                    onDrawBehind {
                        drawCircle(body, radius, center)
                        drawCircle(Doom.Emerald, radius - 1.dp.toPx(), center, style = rim)
                        val breach = stage.pulse.value
                        if (breach > 0f && breach < 1f) {
                            drawCircle(flash, radius, center, alpha = sin(breach * PI.toFloat()))
                        }
                    }
                }
        )
        AccretionArcs(time, 0.78f, 34f, Doom.Emerald)
        AccretionArcs(time, 0.56f, -52f, Doom.DeepEmerald)
        AstrolabeRing(time, 68f, 20f, 23f)
        AstrolabeRing(time, 74f, -50f, -17f)
    }
}

@Composable
private fun AccretionArcs(time: FloatState, scale: Float, degreesPerSecond: Float, color: Color) {
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { rotationZ = time.floatValue * degreesPerSecond }
            .drawWithCache {
                val radius = size.minDimension / 2f * scale
                val topLeft = Offset(size.width / 2f - radius, size.height / 2f - radius)
                val box = Size(radius * 2f, radius * 2f)
                val thin = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
                val soft = Stroke(9.dp.toPx(), cap = StrokeCap.Round)
                onDrawBehind {
                    repeat(3) { i ->
                        drawArc(color, i * 120f, 64f, false, topLeft, box, alpha = 0.2f, style = soft)
                        drawArc(color, i * 120f, 64f, false, topLeft, box, alpha = 0.85f, style = thin)
                    }
                }
            }
    )
}

@Composable
private fun AstrolabeRing(time: FloatState, tiltX: Float, lean: Float, degreesPerSecond: Float) {
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = 1.18f
                scaleY = 1.18f
                rotationZ = lean + sin(time.floatValue * 0.3f) * 8f
                rotationX = tiltX
                rotationY = time.floatValue * degreesPerSecond % 360f
                cameraDistance = 14f * density
            }
            .drawWithCache {
                val radius = size.minDimension / 2f - 2.dp.toPx()
                val line = Stroke(1.6.dp.toPx())
                onDrawBehind {
                    drawCircle(Doom.Titanium, radius, alpha = 0.8f, style = line)
                    drawCircle(Doom.Emerald, 3.5.dp.toPx(), Offset(size.width / 2f + radius, size.height / 2f))
                }
            }
    )
}
