package com.doomsday.launcher.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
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

private fun digitPath(digit: Int, unit: Float): Path = Path().apply {
    DIGITS[digit].forEach { stroke ->
        stroke.split(' ').forEachIndexed { index, pair ->
            val (x, y) = pair.split(',').map { it.toFloat() * unit }
            if (index == 0) moveTo(x, y) else lineTo(x, y)
        }
    }
}

@Composable
fun DoomClock(modifier: Modifier = Modifier) {
    val context = LocalContext.current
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
        now = System.currentTimeMillis()
        onDispose { context.unregisterReceiver(receiver) }
    }

    val is24 = DateFormat.is24HourFormat(context)
    val time = SimpleDateFormat(if (is24) "HH:mm" else "hh:mm", Locale.US).format(Date(now))
    val date = SimpleDateFormat("MMM dd '//' yyyy", Locale.US).format(Date(now)).uppercase(Locale.US)

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(
            Modifier
                .size(width = 236.dp, height = 84.dp)
                .semantics { contentDescription = time }
                .drawWithCache {
                    val unit = 7.2.dp.toPx()
                    val digitWidth = unit * 6f
                    val gap = unit * 1.7f
                    val colon = unit * 1.8f
                    val total = digitWidth * 4 + gap * 4 + colon
                    val startX = (size.width - total) / 2f
                    val startY = (size.height - unit * 10f) / 2f
                    val paths = time.filter { it.isDigit() }.map { digitPath(it.digitToInt(), unit) }
                    val metal = Brush.verticalGradient(Doom.Metal, startY = 0f, endY = unit * 10f)
                    val face = Stroke(unit * 1.05f, cap = StrokeCap.Square, join = StrokeJoin.Miter)
                    val glow = Stroke(unit * 2.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    onDrawBehind {
                        var x = startX
                        paths.forEachIndexed { index, path ->
                            translate(x, startY) {
                                drawPath(path, Doom.Emerald, alpha = 0.10f, style = glow)
                                drawPath(path, metal, style = face)
                            }
                            x += digitWidth + gap
                            if (index == 1) {
                                val cx = x + colon / 2f
                                drawCircle(Doom.Emerald, unit * 0.6f, Offset(cx, startY + unit * 3f))
                                drawCircle(Doom.Emerald, unit * 0.6f, Offset(cx, startY + unit * 7f))
                                x += colon + gap
                            }
                        }
                    }
                }
        )
        Spacer(Modifier.height(10.dp))
        Text(date, color = Doom.Titanium, fontSize = 12.sp, letterSpacing = 5.sp, fontWeight = FontWeight.Medium)
    }
}
