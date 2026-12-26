package com.doomsday.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
private val MonochromeFilter = ColorFilter.tint(Doom.Titanium)
private val Squircle = RoundedCornerShape(32)

/** Remembers where an icon sits without triggering recomposition. */
private class BoundsHolder {
    var rect: Rect = Rect.Zero
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppTile(
    app: AppEntry,
    tinted: Boolean,
    repository: AppRepository,
    onLaunch: (AppEntry, Rect) -> Unit,
    onMenu: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true
) {
    val bounds = remember { BoundsHolder() }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    Column(
        modifier
            .graphicsLayer {
                val s = if (pressed) 0.92f else 1f
                scaleX = s
                scaleY = s
            }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = { onLaunch(app, bounds.rect) },
                onLongClick = { onMenu(app) }
            )
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AppIcon(
            app, tinted, repository,
            Modifier
                .size(58.dp)
                .onGloballyPositioned { bounds.rect = it.boundsInRoot() }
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

@Composable
fun AppIcon(app: AppEntry, tinted: Boolean, repository: AppRepository, modifier: Modifier = Modifier) {
    Box(modifier.glass(Squircle), contentAlignment = Alignment.Center) {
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
                        it.monochrome -> MonochromeFilter
                        tinted -> TitaniumFilter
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
