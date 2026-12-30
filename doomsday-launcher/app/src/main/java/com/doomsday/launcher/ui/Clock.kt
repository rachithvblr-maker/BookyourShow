package com.doomsday.launcher.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import java.util.Calendar
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Chamfered geometric numerals on a 6 x 10 grid; each inner list is one stroke. */
private val DIGITS: List<List<String>> = listOf(
    listOf("1,0 5,0 6,1 6,9 5,10 1,10 0,9 0,1 1,0"),
    listOf("1,2 3.5,0 3.5,10"),
    listOf("0,1 1,0 5,0 6,1 6,4 0,9 0,10 6,10"),
    listOf("0,0 5,0 6,1 6,4 5,5 6,6 6,9 5,10 0,10", "2,5 5,5"),
    listOf("4.5,10 4.5,0 0,6.5 0,7 6,7"),
    listOf("6,0 0,0 0,4.5 5,4.5 6,5.5 6,9 5,10 0,10"),
    listOf("5,0 1,0 0,1 0,9 1,10 5,10 6,9 6,5.5 5,4.5 0,4.5"),
    listOf("0,0 6,0 6,1 2,10"),
    listOf("1,0 5,0 6,1 6,4 5,5 1,5 0,4 0,1 1,0", "1,5 0,6 0,9 1,10 5,10 6,9 6,6 5,5"),
    listOf("6,5.5 1,5.5 0,4.5 0,1 1,0 5,0 6,1 6,9 5,10 1,10")
)

private fun Path.addDigit(digit: Int, left: Float, unit: Float) {
    DIGITS[digit].forEach { stroke ->
        stroke.split(' ').forEachIndexed { index, pair ->
            val (x, y) = pair.split(',').map { it.toFloat() * unit }
            if (index == 0) moveTo(left + x, y) else lineTo(left + x, y)
        }
    }
}

@Composable
fun DoomClock(time: FloatState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                now = System.currentTimeMillis()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            now = System.currentTimeMillis()
        }
    }

    val is24 = DateFormat.is24HourFormat(context)
    val digits = SimpleDateFormat(if (is24) "HHmm" else "hhmm", Locale.US).format(Date(now))
    val date = SimpleDateFormat("MMM dd '//' yyyy", Locale.US).format(Date(now)).uppercase(Locale.US)

    var read by remember { mutableStateOf(false) }
    val realm = ThemeState.glyphs
    // The outer box stays put while its contents swap, so it keeps hold of the finger.
    Box(
        if (realm) modifier.pressToRead { read = it } else modifier,
        contentAlignment = Alignment.Center
    ) {
        if (realm && !read) {
            val calendar = Calendar.getInstance().apply { timeInMillis = now }
            CartoucheClock(
                HieroglyphTimeFormatter.time(digits.take(2).toInt(), digits.drop(2).toInt()),
                HieroglyphTimeFormatter.date(calendar[Calendar.DAY_OF_MONTH], calendar[Calendar.MONTH] + 1),
                digits.take(2) + ":" + digits.drop(2) + ", " + date
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                run {
                    Spacer(
                        Modifier
                            .size(width = 214.dp, height = 74.dp)
                            .semantics { contentDescription = digits.take(2) + ":" + digits.drop(2) }
                            .drawWithCache {
                                val unit = 6.4.dp.toPx()
                                val digitWidth = unit * 6f
                                val gap = unit * 1.7f
                                val colon = unit * 1.7f
                                val total = digitWidth * 4 + gap * 3 + colon
                                val startX = (size.width - total) / 2f
                                val startY = (size.height - unit * 10f) / 2f
                                val lefts = floatArrayOf(
                                    0f,
                                    digitWidth + gap,
                                    digitWidth * 2 + gap * 2 + colon,
                                    digitWidth * 3 + gap * 3 + colon
                                )
                                val path = Path()
                                digits.forEachIndexed { i, c -> path.addDigit(c.digitToInt(), lefts[i], unit) }
                                val native = path.asAndroidPath()
                                val colors = IntArray(Doom.Metal.size) { Doom.Metal[it].toArgb() }
                                val metal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    style = Paint.Style.STROKE
                                    strokeWidth = unit * 1.05f
                                    strokeCap = Paint.Cap.SQUARE
                                    shader = LinearGradient(0f, 0f, 0f, unit * 10f, colors, null, Shader.TileMode.CLAMP)
                                }
                                val glow = Paint(metal).apply {
                                    shader = null
                                    color = Doom.Emerald.copy(alpha = 0.15f).toArgb()
                                    strokeWidth = unit * 2.3f
                                }
                                val sheen = LinearGradient(
                                    0f, 0f, unit * 9f, unit * 4f,
                                    intArrayOf(0, 0xF0FFFFFF.toInt(), Doom.Emerald.copy(alpha = 0.56f).toArgb(), 0),
                                    floatArrayOf(0f, 0.45f, 0.65f, 1f),
                                    Shader.TileMode.CLAMP
                                )
                                val shine = Paint(metal).apply { shader = sheen }
                                val shift = Matrix()
                                val colonX = digitWidth * 2 + gap * 1.5f + colon / 2f
                                onDrawBehind {
                                    translate(startX, startY) {
                                        drawIntoCanvas {
                                            val canvas = it.nativeCanvas
                                            canvas.drawPath(native, glow)
                                            canvas.drawPath(native, metal)
                                            // A sweep lasting about a second, every five seconds.
                                            val phase = time.floatValue % 5f
                                            if (phase < 1.2f) {
                                                shift.setTranslate(-unit * 9f + (total + unit * 18f) * (phase / 1.2f), 0f)
                                                sheen.setLocalMatrix(shift)
                                                canvas.drawPath(native, shine)
                                            }
                                        }
                                        drawCircle(Doom.Emerald, unit * 0.62f, Offset(colonX, unit * 3f))
                                        drawCircle(Doom.Emerald, unit * 0.62f, Offset(colonX, unit * 7f))
                                    }
                                }
                            }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(date, color = Doom.Titanium, fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

/** The Moon realm's time and date, written in numerals inside a royal name ring. */
@Composable
private fun CartoucheClock(time: String, date: String, spoken: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .size(width = 236.dp, height = 104.dp)
            .semantics(mergeDescendants = true) { contentDescription = spoken }
            .drawWithCache {
                val art = TempleArt()
                val unit = 1.dp.toPx()
                onDrawBehind {
                    drawIntoCanvas {
                        art.cartouche(it.nativeCanvas, 8 * unit, 3 * unit, size.width - 8 * unit, size.height - 3 * unit, unit)
                    }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        androidx.compose.material3.Text(
            time, color = Color(Egypt.IVORY), fontSize = 42.sp, lineHeight = 54.sp, fontFamily = GlyphFont, maxLines = 1
        )
        androidx.compose.material3.Text(
            date, color = Color(Egypt.FAIENCE), fontSize = 18.sp, lineHeight = 26.sp, fontFamily = GlyphFont, maxLines = 1
        )
    }
}
