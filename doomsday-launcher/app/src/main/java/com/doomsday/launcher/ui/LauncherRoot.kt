package com.doomsday.launcher.ui

import com.doomsday.launcher.peek.PeekStore
import android.os.SystemClock
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalContext
import com.doomsday.launcher.core.Extras
import com.doomsday.launcher.core.backup.Backup
import com.doomsday.launcher.core.gestures.GestureAction
import com.doomsday.launcher.core.gestures.twoFingerGestures
import com.doomsday.launcher.core.sensors.Haptics
import com.doomsday.launcher.core.sensors.Torch
import com.doomsday.launcher.ui.panels.CodexPanel
import com.doomsday.launcher.ui.panels.NotesPanel
import com.doomsday.launcher.ui.panels.Spotlight
import com.doomsday.launcher.ui.settings.Onboarding
import com.doomsday.launcher.ui.settings.Studio
import com.doomsday.launcher.ui.vault.HiddenVault
import kotlinx.coroutines.Job
import kotlin.math.abs
import androidx.compose.ui.draw.clip
import androidx.compose.animation.core.LinearEasing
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
    var showPeek by remember { mutableStateOf(false) }
    var startedShut by remember { mutableStateOf(false) }
    var holoAnchor by remember { mutableStateOf<Offset?>(null) }
    var page by remember { mutableStateOf(Panel.NONE) }
    var eclipse by remember { mutableStateOf(false) }
    val charge = remember { Animatable(0f) }
    val taps = remember { TapCount() }
    val context = LocalContext.current
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val done = Backup.export(context, uri)
            Toast.makeText(context, if (done) "Backup saved" else "Could not save", Toast.LENGTH_SHORT).show()
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            if (Backup.restore(context, uri)) {
                Toast.makeText(context, "Restored. Restarting.", Toast.LENGTH_SHORT).show()
                // Every screen reads its settings once, so start the launcher afresh.
                view.postDelayed({ android.os.Process.killProcess(android.os.Process.myPid()) }, 900)
            } else {
                Toast.makeText(context, "That is not a launcher backup", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // These change only when a threshold is crossed, not on every animation frame.
    val drawerOpen = remember { derivedStateOf { drawer.value > 0.01f } }
    val drawerCovers = remember { derivedStateOf { drawer.value > 0.98f } }

    val saver = prefs.mode == PerformanceMode.BATTERY_SAVER
    val ultra = prefs.mode == PerformanceMode.ULTRA_120HZ
    val tilt = rememberTilt(enabled = !saver && prefs.tilt && !drawerCovers.value)
    val stage = remember(tilt) { Stage(tilt) }
    val pulse = stage.pulse
    val motes = (Extras.particles * Extras.particleBoost).toInt()
    val swarm = remember(motes) { Swarm(motes) }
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
        if (Extras.focused(app.key)) {
            Toast.makeText(view.context, "Focus is on. This app can wait.", Toast.LENGTH_SHORT).show()
            return
        }
        // A second tap while the doors are moving would start the app twice.
        if (pulse.isRunning) return
        scope.launch {
            stage.origin = if (point == Offset.Zero) Offset(view.width / 2f, view.height / 2f) else point
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            pulse.snapTo(0f)
            val animation = launch { pulse.animateTo(1f, tween(PORTAL_MILLIS, easing = LinearEasing)) }
            // Start the app as the doors stand open.
            delay((PORTAL_MILLIS * PORTAL_LAUNCH).toLong())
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

    fun launch(app: AppEntry) {
        page = Panel.NONE
        openApp(app, Rect.Zero, Offset.Zero)
    }

    fun perform(action: GestureAction) {
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.DRAWER -> animateDrawer(true)
            GestureAction.SEARCH -> page = Panel.SEARCH
            GestureAction.NOTIFICATIONS -> showPeek = true
            GestureAction.QUICK_APP -> {
                val app = viewModel.apps.firstOrNull { it.key == Extras.quickApp }
                if (app != null) launch(app)
                else Toast.makeText(view.context, "Choose a quick app in the Studio", Toast.LENGTH_SHORT).show()
            }
            GestureAction.CODEX -> page = Panel.CODEX
            GestureAction.NOTES -> page = Panel.NOTES
            GestureAction.FLASHLIGHT -> Torch.toggle(view.context)
            GestureAction.SWITCH_REALM -> ThemeState.switchRealm()
            GestureAction.SETTINGS -> showSettings = true
        }
    }

    /** Runs when a charged core is let go. */
    fun quickAction() {
        when (Extras.quickAction) {
            "FLASHLIGHT" -> Torch.toggle(view.context)
            "CAMERA" -> view.context.safeStart(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            "ASSISTANT" -> view.context.safeStart(Intent(Intent.ACTION_VOICE_COMMAND))
            else -> viewModel.apps.filter { it.key !in prefs.hidden && !Extras.focused(it.key) }
                .randomOrNull()?.let { launch(it) }
        }
    }

    // Two taps and three taps share one counter, so a triple tap never also double taps.
    fun tapped() {
        taps.count++
        taps.job?.cancel()
        if (taps.count >= 3) {
            taps.count = 0
            eclipse = true
            return
        }
        taps.job = scope.launch {
            delay(320)
            if (taps.count == 2) perform(GestureAction.of(Extras.doubleTap))
            taps.count = 0
        }
    }

    // Lift the dimming when a focus session ends.
    val focusUntil = Extras.focusUntil
    LaunchedEffect(focusUntil) {
        if (focusUntil > 0) {
            delay((focusUntil - System.currentTimeMillis()).coerceAtLeast(0))
            Extras.focusUntil = 0
        }
    }

    fun openMenu(app: AppEntry, point: Offset) {
        if (ThemeState.reading) return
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
                    showPeek = false
                    showSettings = false
                    showEditor = false
                    holoAnchor = null
                    page = Panel.NONE
                    eclipse = false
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
            showPeek = false
            showEditor = false
            holoAnchor = null
            showSettings = false
            page = Panel.NONE
            drawer.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = 420f))
        }
    }

    // A launcher is the root screen, so Back only ever closes overlays.
    BackHandler {
        when {
            page != Panel.NONE -> page = Panel.NONE
            showPeek -> showPeek = false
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
                .twoFingerGestures(
                    onPinch = { perform(GestureAction.of(Extras.pinch)) },
                    onRotate = { perform(GestureAction.of(Extras.rotate)) }
                )
                .draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState {
                        // A swipe on the core turns orbits; a remapped swipe up leaves the drawer alone.
                        val orbiting = taps.onCore && Extras.rings.isNotEmpty() && drawer.value < 0.01f
                        if (!orbiting && (drawer.value > 0.01f || Extras.swipeUp == GestureAction.DRAWER.name)) drag(it)
                        else taps.dy += it
                    },
                    onDragStarted = {
                        startedShut = drawer.value < 0.01f
                        taps.dy = 0f
                    },
                    onDragStopped = { velocity ->
                        if (taps.onCore && startedShut && Extras.rings.isNotEmpty() && abs(velocity) > 300f) {
                            val orbits = Extras.rings.size + 1
                            Extras.ringIndex = (Extras.ringIndex + if (velocity < 0) 1 else orbits - 1) % orbits
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        } else if (startedShut && velocity > 700f && drawer.value < 0.01f) {
                            perform(GestureAction.of(Extras.swipeDown))
                        } else if (startedShut && velocity < -700f && Extras.swipeUp != GestureAction.DRAWER.name) {
                            perform(GestureAction.of(Extras.swipeUp))
                        } else if (drawer.value > 0.01f) {
                            settle(velocity)
                        }
                    }
                )
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        if (taps.onRing) scope.launch { orbit.drag(delta, view.width.toFloat()) }
                        else taps.dx += delta
                    },
                    onDragStarted = { taps.dx = 0f },
                    onDragStopped = { velocity ->
                        if (taps.onRing) {
                            scope.launch { orbit.fling(velocity, view.width.toFloat()) }
                        } else if (abs(taps.dx) > view.width * 0.2f) {
                            // Swipe left for the Codex, right for notes.
                            page = if (taps.dx < 0) Panel.CODEX else Panel.NOTES
                        }
                    }
                )
                .pointerInput(Unit) {
                    // Remember where each touch began, before anything else claims it.
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val core = Offset(size.width / 2f, size.height * CORE_HEIGHT)
                        taps.onCore = (down.position - core).getDistance() < size.width * CORE * 1.1f
                        taps.onRing = abs(down.position.y - core.y) < size.width * 0.32f
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { tapped() },
                        onPress = {
                            if (!taps.onCore || ThemeState.reading) return@detectTapGestures
                            val gathering = scope.launch {
                                delay(250)
                                launch {
                                    var strength = 30
                                    while (true) {
                                        Haptics.buzz(view.context, 60, strength)
                                        strength = (strength + 25).coerceAtMost(255)
                                        delay(110)
                                    }
                                }
                                charge.animateTo(1f, tween(1100, easing = LinearEasing))
                            }
                            val released = tryAwaitRelease()
                            val full = charge.value >= 1f
                            gathering.cancel()
                            scope.launch { charge.snapTo(0f) }
                            if (released && full) quickAction()
                        },
                        onLongPress = { point ->
                            if (ThemeState.reading || taps.onCore) return@detectTapGestures
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            holoAnchor = point
                        }
                    )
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
            val tint = Extras.tint
            if (tint != 0L) Box(Modifier.fillMaxSize().background(Color(tint.toInt())))
            RippleCanvas(ripples)
            CoreCharge(charge.asState())
            HomeContent(viewModel, orbit, time, ::openApp, ::openMenu, { page = it }) { showPeek = true }
            if (Extras.wireframe) Wireframe()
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
                },
                onStudio = {
                    showSettings = false
                    page = Panel.STUDIO
                }
            ) { showSettings = false }
        }
        if (showEditor) HomeEditor(viewModel) { showEditor = false }

        if (showPeek) PeekPanel { showPeek = false }

        val close = { page = Panel.NONE }
        when (page) {
            Panel.NONE -> Unit
            Panel.CODEX -> CodexPanel(close)
            Panel.NOTES -> NotesPanel(close)
            Panel.SEARCH -> Spotlight(
                viewModel.apps.filter { it.key !in prefs.hidden }, ::launch, { page = Panel.NOTES }, close
            )
            Panel.VAULT -> HiddenVault(viewModel, ::launch, close)
            Panel.STUDIO -> Studio(
                viewModel,
                onExport = { exporter.launch("doomsday-launcher-backup.json") },
                onImport = { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                onTour = { page = Panel.NONE; Extras.onboarded = false },
                onVault = { page = Panel.VAULT },
                onClose = close
            )
        }
        if (eclipse) Overdrive { eclipse = false }
        if (!Extras.onboarded) Onboarding { Extras.onboarded = true }

        LaunchPortal(stage)
    }
    }
}

@Composable
private fun HomeContent(
    viewModel: LauncherViewModel,
    orbit: OrbitState,
    time: FloatState,
    onLaunch: (AppEntry, Rect, Offset) -> Unit,
    onMenu: (AppEntry, Offset) -> Unit,
    onPage: (Panel) -> Unit,
    onPeek: () -> Unit
) {
    val stage = LocalStage.current
    val prefs = viewModel.prefs
    val apps = viewModel.apps
    val dock = remember(apps, prefs.hidden, prefs.dock) { dockApps(apps, prefs) }
    val main = remember(apps, prefs.hidden, prefs.ring, prefs.dock) { ringApps(apps, prefs) }
    val extra = Extras.rings.getOrNull(Extras.ringIndex - 1)
    val ring = if (extra == null) main else {
        val byKey = apps.filter { it.key !in prefs.hidden }.associateBy { it.key }
        extra.apps.mapNotNull { byKey[it] }
    }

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
                // Five quick taps on the clock open the Hidden Chamber.
                val knocks = remember { TapCount() }
                Box(
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            val now = SystemClock.uptimeMillis()
                            knocks.count = if (now - knocks.last < 600) knocks.count + 1 else 1
                            knocks.last = now
                            if (knocks.count >= 5) {
                                knocks.count = 0
                                onPage(Panel.VAULT)
                            }
                        }
                    }
                ) { DoomClock(time) }
                BatteryArc(time)
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, top = 10.dp, end = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val pill = Modifier.glass(CircleShape).padding(horizontal = 16.dp, vertical = 8.dp)
                val waiting = PeekStore.items.size
                Box(Modifier.clip(CircleShape).clickable { onPeek() }.then(pill)) {
                    Text(
                        if (waiting > 0) "Peek $waiting" else "Peek",
                        color = Doom.Titanium, fontSize = 11.sp, letterSpacing = 3.sp
                    )
                }
                // The realm switch, always one tap away.
                Box(Modifier.clip(CircleShape).clickable { ThemeState.switchRealm() }.then(pill)) {
                    Text("Switch Realm", color = Doom.Emerald, fontSize = 11.sp, letterSpacing = 3.sp)
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, top = 8.dp, end = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val pill = Modifier.glass(CircleShape).padding(horizontal = 16.dp, vertical = 8.dp)
                listOf("Codex" to Panel.CODEX, "Search" to Panel.SEARCH, "Notes" to Panel.NOTES).forEach { (name, to) ->
                    Box(Modifier.clip(CircleShape).clickable { onPage(to) }.then(pill)) {
                        Text(name, color = Doom.Titanium, fontSize = 11.sp, letterSpacing = 2.sp)
                    }
                }
            }
            if (extra != null) {
                Text(extra.name, color = Doom.Emerald, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            }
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

private enum class Panel { NONE, CODEX, NOTES, SEARCH, VAULT, STUDIO }

/** Plain fields: touch bookkeeping never needs to redraw anything. */
private class TapCount {
    var count = 0
    var last = 0L
    var job: Job? = null
    var onCore = false
    var onRing = false
    var dx = 0f
    var dy = 0f
}

/** The lab's view of where the ring and core are. */
@Composable
private fun Wireframe() {
    Canvas(Modifier.fillMaxSize()) {
        val centre = Offset(size.width / 2f, size.height * CORE_HEIGHT)
        val line = Stroke(1.dp.toPx())
        drawCircle(Color.Magenta, size.width * CORE, centre, style = line)
        val rx = size.width * 0.385f
        val ry = size.width * 0.21f * Extras.ringTilt
        drawOval(Color.Cyan, Offset(centre.x - rx, centre.y - ry), Size(rx * 2, ry * 2), style = line)
        drawLine(Color.Yellow, Offset(0f, centre.y), Offset(size.width, centre.y))
        drawLine(Color.Yellow, Offset(centre.x, 0f), Offset(centre.x, size.height))
    }
}
