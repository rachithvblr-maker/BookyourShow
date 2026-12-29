package com.doomsday.launcher.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doomsday.launcher.LauncherViewModel
import com.doomsday.launcher.data.AppEntry
import com.doomsday.launcher.data.RING_LIMIT
import com.doomsday.launcher.data.dockApps
import com.doomsday.launcher.data.ringApps
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class MenuAction { PIN, STYLE, INFO, HIDE, GLYPH }

/** A curved fan of glass buttons opening around the thumb. */
@Composable
fun RadialMenu(app: AppEntry, anchor: Offset, viewModel: LauncherViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val prefs = viewModel.prefs
    val open = remember { Animatable(0f) }
    val ringKeys = ringApps(viewModel.apps, prefs).map { it.key }
    val dockKeys = dockApps(viewModel.apps, prefs).map { it.key }
    val onRing = app.key in ringKeys
    val onDock = app.key in dockKeys
    LaunchedEffect(Unit) { open.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 420f)) }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color(0xC0000000))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
    ) {
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val button = with(density) { 66.dp.toPx() }
        val reach = with(density) { 108.dp.toPx() }
        // Open upwards, or downwards near the top, leaning towards the screen centre.
        val upward = anchor.y > with(density) { 220.dp.toPx() }
        val lean = ((width / 2f - anchor.x) / (width / 2f)).coerceIn(-1f, 1f) * 75f
        val base = if (upward) -90f + lean else 90f - lean

        Canvas(Modifier.fillMaxSize()) {
            val grow = open.value
            val radius = reach * grow
            drawArc(
                Doom.Emerald, base - 85f, 170f * grow.coerceIn(0f, 1f), false,
                Offset(anchor.x - radius, anchor.y - radius), Size(radius * 2f, radius * 2f),
                alpha = 0.35f, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round)
            )
            drawCircle(Doom.Emerald, 26.dp.toPx() * grow, anchor, alpha = 0.5f, style = Stroke(2.dp.toPx()))
        }

        val titleTop = if (upward) anchor.y - reach - button * 1.5f else anchor.y + reach + button
        Text(
            app.label.uppercase(),
            color = Doom.Emerald,
            fontSize = 13.sp,
            letterSpacing = 3.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier
                .offset { IntOffset(0, titleTop.coerceIn(0f, height - button).roundToInt()) }
                .width(maxWidth)
        )

        // Changing an app's glyphs only makes sense while glyphs are showing.
        val actions = MenuAction.entries.filter { it != MenuAction.GLYPH || ThemeState.glyphs }
        actions.forEachIndexed { index, action ->
            val step = if (actions.size > 4) 44f else 50f
            val offset = (index - (actions.size - 1) / 2f) * step
            // Keep left-to-right order the same whichever way the fan opens.
            val spread = if (upward) offset else -offset
            val angle = Math.toRadians((base + spread).toDouble())
            val targetX = (anchor.x + cos(angle).toFloat() * reach - button / 2f).coerceIn(0f, width - button)
            val targetY = (anchor.y + sin(angle).toFloat() * reach - button / 2f).coerceIn(0f, height - button)
            val label = when (action) {
                MenuAction.PIN -> if (onDock || onRing) "Remove" else "Add"
                MenuAction.STYLE -> "Icon Tint"
                MenuAction.INFO -> "App Info"
                MenuAction.HIDE -> "Hide"
                MenuAction.GLYPH -> "Glyph"
            }
            Column(
                Modifier
                    .offset { IntOffset(targetX.roundToInt(), targetY.roundToInt()) }
                    .size(66.dp)
                    .graphicsLayer {
                        val p = open.value
                        translationX = (anchor.x - targetX - size.width / 2f) * (1f - p)
                        translationY = (anchor.y - targetY - size.height / 2f) * (1f - p)
                        scaleX = 0.3f + 0.7f * p
                        scaleY = 0.3f + 0.7f * p
                        alpha = p.coerceIn(0f, 1f)
                    }
                    .glass(CircleShape, Doom.GlassSolid)
                    .clickable(onClickLabel = label) {
                        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        when (action) {
                            MenuAction.PIN -> when {
                                onDock -> prefs.saveDock(dockKeys - app.key)
                                onRing -> prefs.saveRing(ringKeys - app.key)
                                ringKeys.size < RING_LIMIT -> prefs.saveRing(ringKeys + app.key)
                                else -> Toast.makeText(context, "Ring is full", Toast.LENGTH_SHORT).show()
                            }
                            MenuAction.STYLE -> prefs.toggleStyle(app.key)
                            MenuAction.INFO -> context.safeStart(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", app.component.packageName, null)
                                )
                            )
                            MenuAction.HIDE -> prefs.setHidden(app.key, true)
                            MenuAction.GLYPH -> ThemeState.reglyph(context, app.label)
                        }
                        onDismiss()
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(12.dp))
                Canvas(Modifier.size(24.dp)) { drawAction(action) }
                Spacer(Modifier.height(4.dp))
                Box { Text(label, color = Doom.Titanium, fontSize = 9.sp, maxLines = 1) }
            }
        }
    }
}

private fun DrawScope.drawAction(action: MenuAction) {
    val w = size.width
    val line = 2.dp.toPx()
    fun stroke(x1: Float, y1: Float, x2: Float, y2: Float, color: Color = Doom.Titanium) =
        drawLine(color, Offset(x1 * w, y1 * w), Offset(x2 * w, y2 * w), line, StrokeCap.Round)
    when (action) {
        MenuAction.PIN -> {
            drawCircle(Doom.Emerald, w * 0.22f, Offset(w * 0.5f, w * 0.3f), style = Stroke(line))
            stroke(0.5f, 0.52f, 0.5f, 0.95f)
        }
        MenuAction.STYLE -> {
            drawCircle(Doom.Titanium, w * 0.4f, style = Stroke(line))
            drawArc(Doom.Emerald, -90f, 180f, true, Offset(w * 0.1f, w * 0.1f), Size(w * 0.8f, w * 0.8f))
        }
        MenuAction.INFO -> {
            drawCircle(Doom.Titanium, w * 0.42f, style = Stroke(line))
            stroke(0.5f, 0.45f, 0.5f, 0.72f, Doom.Emerald)
            stroke(0.5f, 0.28f, 0.5f, 0.29f, Doom.Emerald)
        }
        MenuAction.HIDE -> {
            drawOval(Doom.Titanium, Offset(w * 0.05f, w * 0.25f), Size(w * 0.9f, w * 0.5f), style = Stroke(line))
            stroke(0.15f, 0.88f, 0.85f, 0.12f, Doom.Emerald)
        }
        MenuAction.GLYPH -> {
            drawArc(Doom.Titanium, 40f, 280f, false, Offset(w * 0.1f, w * 0.1f), Size(w * 0.8f, w * 0.8f), style = Stroke(line))
            drawCircle(Doom.Emerald, w * 0.14f)
        }
    }
}
