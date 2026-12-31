package com.doomsday.launcher.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Options that unfold from where empty space was pressed and held. */
@Composable
fun HoloMenu(
    anchor: Offset,
    onEditApps: () -> Unit,
    onWallpaper: () -> Unit,
    onSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val options = listOfNotNull(
        "EDIT APPS" to onEditApps,
        "Wallpaper" to onWallpaper,
        "SETTINGS" to onSettings,
        // Not offered while the evening curfew holds the Moon realm.
        if (ThemeState.locked) null else "Switch Realm" to {
            onDismiss()
            ThemeState.switchRealm()
        }
    )
    val rows = remember { List(4) { Animatable(0f) } }
    rows.forEachIndexed { index, row ->
        LaunchedEffect(row) {
            delay(index * 55L)
            row.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 420f))
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color(0xA0000000))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
    ) {
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val itemWidth = with(density) { 210.dp.toPx() }
        val itemHeight = with(density) { 54.dp.toPx() }
        val step = with(density) { 66.dp.toPx() }
        val margin = with(density) { 24.dp.toPx() }
        val left = (anchor.x - itemWidth / 2f).coerceIn(margin, width - itemWidth - margin)
        val top = (anchor.y - step * 4.4f).coerceIn(margin * 3f, height - step * 4f - margin * 3f)

        Canvas(Modifier.fillMaxSize()) {
            val p = rows[0].value
            val end = Offset(left + itemWidth / 2f, top + step * 4f - (step - itemHeight))
            drawLine(Doom.Emerald, anchor, anchor + (end - anchor) * p, 1.5.dp.toPx(), alpha = 0.7f)
            drawCircle(Doom.Emerald, 30.dp.toPx() * p, anchor, alpha = 0.6f, style = Stroke(2.dp.toPx()))
            drawCircle(Doom.Titanium, 5.dp.toPx() * p, anchor)
        }

        options.forEachIndexed { index, option ->
            Box(
                Modifier
                    .offset { IntOffset(left.roundToInt(), (top + step * index).roundToInt()) }
                    .size(210.dp, 54.dp)
                    .graphicsLayer {
                        val p = rows[index].value
                        alpha = p.coerceIn(0f, 1f)
                        rotationX = (1f - p) * -80f
                        translationY = (1f - p) * 40.dp.toPx()
                        scaleX = 0.6f + 0.4f * p
                        cameraDistance = 10f * this.density
                    }
                    .glass(ChamferPanel, Doom.GlassSolid)
                    .clickable {
                        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        option.second()
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    option.first,
                    color = if (index == 0) Doom.Emerald else Doom.Titanium,
                    fontSize = 13.sp,
                    letterSpacing = 4.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
