package com.doomsday.launcher.ui

import com.doomsday.launcher.wallpaper.MoonScene
import com.doomsday.launcher.wallpaper.Wallpaper
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import com.doomsday.launcher.wallpaper.WALL_LAUNCHER
import com.doomsday.launcher.wallpaper.WallpaperPickerActivity
import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.doomsday.launcher.LauncherViewModel
import com.doomsday.launcher.data.AppEntry
import com.doomsday.launcher.data.dockApps
import com.doomsday.launcher.data.ringApps
import com.doomsday.launcher.data.PerformanceMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private const val BLUR_STEPS = 6

@Composable
fun LauncherRoot(viewModel: LauncherViewModel) {
    val prefs = viewModel.prefs
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val density = LocalDensity.current
    val owner = LocalLifecycleOwner.current

    val drawer = remember { Animatable(0f) }
    val settleScale = remember { Animatable(1f) }
    var menuAnchor by remember { mutableStateOf(Offset.Zero) }
    var menuApp by remember { mutableStateOf<AppEntry?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var holoAnchor by remember { mutableStateOf<Offset?>(null) }

    // These change only when a threshold is crossed, not on every animation frame.
    val drawerOpen = remember { derivedStateOf { drawer.value > 0.01f } }
    val drawerCovers = remember { derivedStateOf { drawer.value > 0.98f } }

    val saver = prefs.mode == PerformanceMode.BATTERY_SAVER
    val ultra = prefs.mode == PerformanceMode.ULTRA_120HZ
    val tilt = rememberTilt(enabled = !saver && prefs.tilt && !drawerCovers.value)
    val stage = remember(tilt) { Stage(tilt) }
    val pulse = stage.pulse
    val swarm = remember { Swarm() }
    val orbit = remember { OrbitState() }
    val well = remember { TouchWell() }
    val time = rememberAmbientClock(running = !saver && !drawerCovers.value) { swarm.step(it, well) }
    val ripples = rememberRippleField()

    fun animateDrawer(open: Boolean, velocity: Float = 0f) {
        scope.launch {
            drawer.animateTo(
                if (open) 1f else 0f,
                spring(dampingRatio = 0.86f, stiffness = 420f),
                initialVelocity = velocity
            )
        }
    }

    val height = view.resources.displayMetrics.heightPixels.toFloat()
    val drag: (Float) -> Unit = { delta ->
        scope.launch { drawer.snapTo((drawer.value - delta / height).coerceIn(0f, 1f)) }
    }
    val settle: (Float) -> Unit = { velocity ->
        val open = when {
            velocity < -900f -> true
            velocity > 900f -> false
            else -> drawer.value > 0.5f
        }
        animateDrawer(open, -velocity / height)
    }

    fun openApp(app: AppEntry, bounds: Rect, point: Offset) {
        scope.launch {
            stage.origin = if (point == Offset.Zero) Offset(view.width / 2f, view.height / 2f) else point
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            pulse.snapTo(0f)
            val animation = launch { pulse.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
            delay(150)
            val intent = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(ComponentName(app.component.packageName, app.component.className))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            val options = ActivityOptions.makeScaleUpAnimation(
                view,
                stage.origin.x.toInt(),
                stage.origin.y.toInt(),
                bounds.width.toInt(),
                bounds.height.toInt()
            )
            try {
                view.context.startActivity(intent, options.toBundle())
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(view.context, "App not found", Toast.LENGTH_SHORT).show()
                viewModel.refresh()
                pulse.snapTo(0f)
            } catch (_: SecurityException) {
                Toast.makeText(view.context, "Android blocked this app", Toast.LENGTH_SHORT).show()
                pulse.snapTo(0f)
            }
            animation.join()
        }
    }

    fun openMenu(app: AppEntry, point: Offset) {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        menuAnchor = point
        menuApp = app
    }

    // Ignition, cascade and spring settle each time the launcher comes back into view.
    DisposableEffect(owner, stage) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    stage.arrival++
                    scope.launch {
                        pulse.snapTo(0f)
                        stage.ignition.snapTo(0f)
                        stage.ignition.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
                    }
                    stage.shards.forEachIndexed { index, shard ->
                        scope.launch {
                            shard.snapTo(0f)
                            delay(index * 45L)
                            shard.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 380f))
                        }
                    }
                    scope.launch {
                        settleScale.snapTo(0.93f)
                        settleScale.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 420f))
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    menuApp = null
                    showSettings = false
                    showEditor = false
                    holoAnchor = null
                    scope.launch {
                        drawer.snapTo(0f)
                        pulse.snapTo(0f)
                    }
                }
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel.homeSignal) {
        if (viewModel.homeSignal > 0) {
            menuApp = null
            showEditor = false
            holoAnchor = null
            showSettings = false
            drawer.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = 420f))
        }
    }

    // A launcher is the root screen, so Back only ever closes overlays.
    BackHandler {
        when {
            menuApp != null -> menuApp = null
            showEditor -> showEditor = false
            holoAnchor != null -> holoAnchor = null
            showSettings -> showSettings = false
            drawerOpen.value -> animateDrawer(false)
        }
    }

    // Blur effects are built once and picked by drawer position.
    val blurs = remember(density, ultra) {
        if (ultra && Build.VERSION.SDK_INT >= 31) {
            List(BLUR_STEPS) { step ->
                val radius = with(density) { ((step + 1) * 3).dp.toPx() }
                BlurEffect(radius, radius, TileMode.Clamp)
            }
        } else {
            emptyList()
        }
    }

    // Each realm remembers its own wallpaper.
    LaunchedEffect(ThemeState.mode) { prefs.reloadWallpaper() }

    CompositionLocalProvider(LocalStage provides stage) {
    Box(Modifier.fillMaxSize().background(Doom.Obsidian)) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = drawer.value
                    renderEffect = if (p > 0.05f && blurs.isNotEmpty()) {
                        blurs[(p * (BLUR_STEPS - 1)).toInt().coerceIn(0, BLUR_STEPS - 1)]
                    } else {
                        null
                    }
                    alpha = 1f - 0.78f * p
                    val launching = pulse.value
                    // The core tips back and recedes as the index drops in.
                    val s = (settleScale.value + 0.10f * launching * launching) * (1f - 0.14f * p)
                    rotationX = 26f * p
                    cameraDistance = 14f * this.density
                    scaleX = s
                    scaleY = s
                    transformOrigin = if (launching > 0f && size.width > 0f) {
                        TransformOrigin(stage.origin.x / size.width, stage.origin.y / size.height)
                    } else {
                        TransformOrigin.Center
                    }
                }
                .draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { drag(it) },
                    onDragStopped = { velocity -> settle(velocity) }
                )
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        scope.launch { orbit.drag(delta, view.width.toFloat()) }
                    },
                    onDragStopped = { velocity ->
                        scope.launch { orbit.fling(velocity, view.width.toFloat()) }
                    }
                )
                .pointerInput(Unit) {
                    detectTapGestures(onLongPress = { point ->
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        holoAnchor = point
                    })
                }
                .rippleTouches(ripples, well)
        ) {
            if (ThemeState.moon && (prefs.wallHome == WALL_LAUNCHER || prefs.wallHome == Wallpaper.MOON.id)) {
                SceneBackground(Wallpaper.MOON.id, time) { MoonScene(centerpiece = false) }
            } else if (prefs.wallHome == WALL_LAUNCHER) {
                EclipseBackground(time, stage, swarm, ripples, useShader = false)
                SciFiFx(time, stage, orbit)
            } else {
                SceneBackground(prefs.wallHome, time)
            }
            if (ThemeState.moon) MoonTemple()
            RippleCanvas(ripples)
            HomeContent(viewModel, orbit, time, ::openApp, ::openMenu)
        }

        AppDrawer(
            viewModel = viewModel,
            progress = drawer,
            open = drawerOpen,
            drag = drag,
            settle = settle,
            onLaunch = ::openApp,
            onMenu = ::openMenu,
            onSettings = { showSettings = true }
        )

        menuApp?.let { RadialMenu(it, menuAnchor, viewModel) { menuApp = null } }
        holoAnchor?.let { anchor ->
            HoloMenu(
                anchor,
                onEditApps = {
                    holoAnchor = null
                    showEditor = true
                },
                onWallpaper = {
                    holoAnchor = null
                    view.context.safeStart(Intent(view.context, WallpaperPickerActivity::class.java))
                },
                onSettings = {
                    holoAnchor = null
                    showSettings = true
                },
                onDismiss = { holoAnchor = null }
            )
        }
        if (showSettings) {
            SettingsSheet(
                viewModel,
                onEditApps = {
                    showSettings = false
                    showEditor = true
                }
            ) { showSettings = false }
        }
        if (showEditor) HomeEditor(viewModel) { showEditor = false }

        BreachOverlay(stage)
    }
    }
}

/** Shockwave from the tap point and a silver flash with tinted fringes. */
@Composable
private fun BreachOverlay(stage: Stage) {
    Box(
        Modifier
            .fillMaxSize()
            .drawWithCache {
                val band = 90.dp.toPx()
                val flash = Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.3f to Doom.Emerald.copy(alpha = 0.5f),
                    0.5f to Color(0xF0F4F7F6),
                    0.7f to Color(0x808A7CFF),
                    1f to Color.Transparent,
                    startY = -band / 2f,
                    endY = band / 2f
                )
                val chroma = if (Build.VERSION.SDK_INT >= 33) ChromaFlash() else null
                val ring = Stroke(3.dp.toPx())
                val halo = Stroke(16.dp.toPx())
                val start = 24.dp.toPx()
                onDrawBehind {
                    val p = stage.pulse.value
                    if (p > 0f && p < 1f) {
                        val at = stage.origin
                        val radius = start + size.height * 0.7f * p
                        val fade = 1f - p
                        drawCircle(Doom.Emerald, radius, at, alpha = fade, style = ring)
                        drawCircle(Doom.Emerald, radius * 0.85f, at, alpha = fade * 0.3f, style = halo)
                        drawCircle(Doom.Titanium, radius * 0.6f, at, alpha = fade * 0.5f, style = ring)
                        if (Build.VERSION.SDK_INT >= 33 && chroma != null) {
                            chroma.set(at.x, at.y, radius * 0.72f, fade * fade)
                            drawRect(chroma.brush)
                        } else {
                            translate(top = at.y) {
                                scale(1f, 0.15f + sin(p * PI.toFloat()), pivot = Offset.Zero) {
                                    drawRect(flash, Offset(0f, -band / 2f), Size(size.width, band), alpha = fade * fade)
                                }
                            }
                        }
                    }
                }
            }
    )
}

@Composable
private fun HomeContent(
    viewModel: LauncherViewModel,
    orbit: OrbitState,
    time: FloatState,
    onLaunch: (AppEntry, Rect, Offset) -> Unit,
    onMenu: (AppEntry, Offset) -> Unit
) {
    val stage = LocalStage.current
    val prefs = viewModel.prefs
    val apps = viewModel.apps
    val dock = remember(apps, prefs.hidden, prefs.dock) { dockApps(apps, prefs) }
    val ring = remember(apps, prefs.hidden, prefs.ring, prefs.dock) { ringApps(apps, prefs) }

    Box(Modifier.fillMaxSize()) {
        // Full screen, so the sphere lines up with the rings painted behind it.
        OrbitRing(ring, orbit, time, viewModel, onLaunch, onMenu)

        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                Modifier
                    .padding(start = 14.dp, end = 14.dp, top = 14.dp)
                    .shard(stage, 0, -60f, -140f, -55f, 30f)
                    .floating(stage, 8.dp)
                    .fillMaxWidth()
                    .edgeLight(stage, ChamferPanel)
                    .glass(ChamferPanel)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DoomClock(time)
                BatteryArc(time)
            }
            // The realm switch, always one tap away.
            Text(
                "Switch Realm",
                color = Doom.Emerald,
                fontSize = 11.sp,
                letterSpacing = 3.sp,
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(top = 10.dp, end = 18.dp)
                    .glass(CircleShape)
                    .clickable { ThemeState.switchRealm() }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Spacer(Modifier.weight(1f))
            if (prefs.showEmblem) {
                Text(
                    if (ThemeState.moon) "Khonshu" else "DOOMSDAY",
                    color = Doom.Titanium.copy(alpha = 0.4f),
                    fontSize = 10.sp,
                    letterSpacing = 9.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            MagneticDock(
                dock, viewModel, onLaunch, onMenu,
                Modifier.padding(horizontal = 10.dp).shard(stage, 2, 40f, 170f, 60f, -25f)
            )
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 8.dp)
                    .height(3.dp)
                    .fillMaxWidth(0.16f)
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, Doom.Emerald, Color.Transparent)))
            )
        }
    }
}
