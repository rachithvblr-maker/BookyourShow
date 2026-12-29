package com.doomsday.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Colours of the active realm. In the Moon realm "emerald" is temple gold. */
object Doom {
    private val moon get() = ThemeState.moon

    val Obsidian get() = if (moon) Color(Egypt.BASALT) else Color(0xFF040605)
    val Glass get() = if (moon) Color(0xB30D1526) else Color(0xB3111614)
    val GlassSolid get() = if (moon) Color(0xF20D1526) else Color(0xF2111614)
    val Titanium get() = if (moon) Color(Egypt.IVORY) else Color(0xFFD0D7D4)
    val Steel get() = if (moon) Color(0xFF8A8577) else Color(0xFF6F7C77)
    val Emerald get() = if (moon) Color(Egypt.ELECTRUM) else Color(0xFF00E676)
    val DeepEmerald get() = if (moon) Color(Egypt.TURQUOISE) else Color(0xFF0A8F4D)

    val Hairline: Brush
        get() = Brush.linearGradient(
            if (moon) listOf(Color(0xCCD9B451), Color(0x991CA9A0), Color(0x331D4C9A), Color(0xCCD9B451))
            else listOf(Color(0x99D0D7D4), Color(0x660A8F4D), Color(0x22D0D7D4), Color(0x8000E676))
        )
    val Metal: List<Color>
        get() = if (moon) listOf(Color(0xFFF6E7B4), Color(0xFFD9B451), Color(0xFF8E6E22), Color(0xFFEFD485))
        else listOf(Color(0xFFF4F7F6), Color(0xFFD0D7D4), Color(0xFF7F8C87), Color(0xFFC3CCC8))
}

fun Modifier.glass(shape: Shape = RoundedCornerShape(24.dp), fill: Color = Doom.Glass): Modifier =
    clip(shape).background(fill).border(1.dp, Doom.Hairline, shape)

@Composable
fun DoomsdayTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Doom.Emerald,
            background = Doom.Obsidian,
            surface = Doom.Obsidian,
            onBackground = Doom.Titanium,
            onSurface = Doom.Titanium
        ),
        content = content
    )
}
