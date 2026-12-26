package com.doomsday.launcher.ui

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
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.doomsday.launcher.data.Glyph
import com.doomsday.launcher.data.PerformanceMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val BLUR_STEPS = 6

@Composable
fun LauncherRoot(viewModel: LauncherViewModel) {
    val prefs = viewModel.prefs
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val density = LocalDensity.current
    val owner = LocalLifecycleOwner.current

    val drawer = remember { Animatable(0f) }
    val flare = remember { Animatable(1f) }
    val settleScale = remember { Animatable(1f) }
    val pulse = remember { Animatable(0f) }
    var pulseOrigin by remember { mutableStateOf(Offset.Zero) }
    var menuApp by remember { mutableStateOf<AppEntry?>(null) }
    var showSettings by remember { mutableStateOf(false) }

    // These change only when a threshold is crossed, not on every animation frame.
    val drawerOpen = remember { derivedStateOf { drawer.value > 0.01f } }
    val drawerCovers = remember { derivedStateOf { drawer.value > 0.98f } }

    val saver = prefs.mode == PerformanceMode.BATTERY_SAVER
    val ultra = prefs.mode == PerformanceMode.ULTRA_120HZ
    val time = rememberAmbientClock(running = !saver && !drawerCovers.value)
    val tilt = rememberTilt(enabled = !saver && prefs.tilt && !drawerCovers.value)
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

    fun openApp(app: AppEntry, bounds: Rect) {
        scope.launch {
            pulseOrigin = if (bounds == Rect.Zero) Offset(view.width / 2f, view.height / 2f) else bounds.center
            val animation = launch { pulse.animateTo(1f, tween(320, easing = FastOutSlowInEasing)) }
            delay(110)
            val intent = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(ComponentName(app.component.packageName, app.component.className))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            val options = ActivityOptions.makeScaleUpAnimation(
                view,
                pulseOrigin.x.toInt(),
                pulseOrigin.y.toInt(),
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

    fun openMenu(app: AppEntry) {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        menuApp = app
    }

    // Eclipse flare and spring settle each time the launcher comes back into view.
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    scope.launch {
                        pulse.snapTo(0f)
                        flare.snapTo(0f)
                        flare.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
                    }
                    scope.launch {
                        settleScale.snapTo(0.93f)
                        settleScale.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 420f))
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    menuApp = null
                    showSettings = false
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
            showSettings = false
            drawer.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = 420f))
        }
    }

    // A launcher is the root screen, so Back only ever closes overlays.
    BackHandler {
        when {
            menuApp != null -> menuApp = null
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
                    alpha = 1f - 0.7f * p
                    val launching = pulse.value
                    val s = settleScale.value + 0.10f * launching
                    scaleX = s
                    scaleY = s
                    transformOrigin = if (launching > 0f && size.width > 0f) {
                        TransformOrigin(pulseOrigin.x / size.width, pulseOrigin.y / size.height)
                    } else {
                        TransformOrigin.Center
                    }
                }
                .draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { drag(it) },
                    onDragStopped = { velocity -> settle(velocity) }
                )
                .pointerInput(Unit) {
                    detectTapGestures(onLongPress = {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        showSettings = true
                    })
                }
                .rippleTouches(ripples)
        ) {
            EclipseBackground(time, tilt, useShader = !saver)
            RippleCanvas(ripples)
            HomeContent(viewModel, ::openApp, ::openMenu)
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

        menuApp?.let { AppMenu(it, viewModel) { menuApp = null } }
        if (showSettings) SettingsSheet(viewModel) { showSettings = false }

        // Launch shockwave and return-home flare.
        Canvas(Modifier.fillMaxSize()) {
            val p = pulse.value
            if (p > 0f && p < 1f) {
                val radius = 28.dp.toPx() + size.height * 0.45f * p
                drawCircle(Doom.Emerald, radius, pulseOrigin, alpha = (1f - p) * 0.9f, style = Stroke(3.dp.toPx()))
                drawCircle(Doom.Emerald, radius * 0.82f, pulseOrigin, alpha = (1f - p) * 0.3f, style = Stroke(12.dp.toPx()))
            }
            val f = flare.value
            if (f < 1f) {
                val center = Offset(size.width / 2f, size.height * 0.43f)
                drawRect(Doom.Obsidian, alpha = (1f - f * 1.6f).coerceIn(0f, 1f))
                val radius = size.width * (0.33f + 0.9f * f)
                drawCircle(Doom.Emerald, radius, center, alpha = 1f - f, style = Stroke(2.dp.toPx() + 10.dp.toPx() * (1f - f)))
                drawCircle(Doom.Titanium, radius * 0.9f, center, alpha = 0.4f * (1f - f), style = Stroke(1.dp.toPx()))
            }
        }
    }
}

@Composable
private fun HomeContent(
    viewModel: LauncherViewModel,
    onLaunch: (AppEntry, Rect) -> Unit,
    onMenu: (AppEntry) -> Unit
) {
    val prefs = viewModel.prefs
    val apps = viewModel.apps
    val byKey = remember(apps) { apps.associateBy { it.key } }
    val pinned = prefs.pinned.mapNotNull { byKey[it] }.filter { it.key !in prefs.hidden }.take(12)
    val dock = remember(apps, prefs.hidden) {
        listOf(Glyph.PHONE, Glyph.MESSAGES, Glyph.BROWSER, Glyph.CAMERA)
            .mapNotNull { glyph -> apps.firstOrNull { it.glyph == glyph && it.key !in prefs.hidden } }
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(36.dp))
        DoomClock()
        Spacer(Modifier.weight(1f))
        Column(Modifier.padding(horizontal = 12.dp)) {
            pinned.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { app ->
                        AppTile(app, prefs.isTinted(app.key), viewModel.repository, onLaunch, onMenu, Modifier.weight(1f))
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        if (prefs.showEmblem) {
            Text(
                "DOOMSDAY",
                color = Doom.Titanium.copy(alpha = 0.35f),
                fontSize = 10.sp,
                letterSpacing = 9.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        }
        Row(
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .glass(RoundedCornerShape(30.dp))
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            dock.forEach { app ->
                AppTile(
                    app, prefs.isTinted(app.key), viewModel.repository, onLaunch, onMenu,
                    Modifier.weight(1f), showLabel = false
                )
            }
        }
        Box(
            Modifier
                .padding(top = 12.dp, bottom = 8.dp)
                .height(3.dp)
                .fillMaxWidth(0.16f)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, Doom.Emerald, Color.Transparent)))
        )
    }
}
