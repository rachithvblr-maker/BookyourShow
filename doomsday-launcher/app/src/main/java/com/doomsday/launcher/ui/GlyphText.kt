package com.doomsday.launcher.ui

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
    val glyphs = ThemeState.glyphs
    androidx.compose.material3.Text(
        tr(text),
        // Screen readers still hear the real name.
        modifier = if (glyphs) modifier.semantics { contentDescription = text } else modifier,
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
    val glyphs = ThemeState.glyphs
    androidx.compose.foundation.text.BasicText(
        tr(text),
        modifier = if (glyphs) modifier.semantics { contentDescription = text } else modifier,
        style = if (glyphs) style.copy(fontFamily = GlyphFont, letterSpacing = 1.sp) else style
    )
}
