package com.doomsday.launcher.ui

import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import android.content.Context
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.doomsday.launcher.R

val GlyphFont = FontFamily(Font(R.font.noto_sans_egyptian_hieroglyphs))

private var typeface: Typeface? = null

/** The loaded glyph font for canvas code that has no context. */
fun canvasFace(): Typeface = typeface ?: Typeface.DEFAULT

/** For canvas drawing. Falls back to the phone's own fonts if the bundled one fails to load. */
fun glyphTypeface(context: Context): Typeface =
    typeface ?: (runCatching { ResourcesCompat.getFont(context, R.font.noto_sans_egyptian_hieroglyphs) }
        .getOrNull() ?: Typeface.DEFAULT).also { typeface = it }

private const val READ_AFTER = 180L

/**
 * Shows readable words while a finger rests on the text. Letting go after a read does not also
 * count as a tap on whatever is underneath.
 */
fun Modifier.pressToRead(onRead: (Boolean) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        val early = withTimeoutOrNull(READ_AFTER) {
            waitForUpOrCancellation()
            true
        }
        if (early != null) return@awaitEachGesture
        onRead(true)
        ThemeState.reading = true
        try {
            do {
                val event = awaitPointerEvent()
                event.changes.forEach { if (it.changedToUp()) it.consume() }
            } while (event.changes.any { it.pressed })
        } finally {
            onRead(false)
            ThemeState.reading = false
        }
    }
}

/** Stands in for Material's Text so every label follows the active realm. */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    maxLines: Int = Int.MAX_VALUE
) {
    var read by remember { mutableStateOf(false) }
    val realm = ThemeState.glyphs
    val glyphs = realm && !read
    androidx.compose.material3.Text(
        if (glyphs) tr(text) else text,
        // Screen readers still hear the real name.
        modifier = if (realm) modifier.semantics { contentDescription = text }.pressToRead { read = it } else modifier,
        color = color,
        fontSize = fontSize,
        fontWeight = if (glyphs) null else fontWeight,
        fontFamily = if (glyphs) GlyphFont else null,
        letterSpacing = if (glyphs) 1.sp else letterSpacing,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        maxLines = maxLines
    )
}

@Composable
fun BasicText(text: String, modifier: Modifier = Modifier, style: TextStyle = TextStyle.Default) {
    var read by remember { mutableStateOf(false) }
    val realm = ThemeState.glyphs
    val glyphs = realm && !read
    androidx.compose.foundation.text.BasicText(
        if (glyphs) tr(text) else text,
        modifier = if (realm) modifier.semantics { contentDescription = text }.pressToRead { read = it } else modifier,
        style = if (glyphs) style.copy(fontFamily = GlyphFont, letterSpacing = 1.sp) else style
    )
}
