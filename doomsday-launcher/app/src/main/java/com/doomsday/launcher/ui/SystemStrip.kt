package com.doomsday.launcher.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sin

private val Crimson = Color(0xFFFF2D55)

/** Battery segments, plus a pulse line while something is playing. */
@Composable
fun SystemStrip(time: FloatState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val stage = LocalStage.current
    var level by remember { mutableIntStateOf(100) }
    var charging by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        fun read(intent: Intent?) {
            if (intent == null) return
            val raw = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (raw >= 0 && scale > 0) level = raw * 100 / scale
            charging = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) = read(intent)
        }
        read(
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        )
        onDispose { context.unregisterReceiver(receiver) }
    }
    LaunchedEffect(owner) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                playing = audio.isMusicActive
                delay(1200L)
            }
        }
    }

    val color = if (level < 20) Crimson else Doom.Emerald
    Row(
        modifier
            .edgeLight(stage, CircleShape)
            .glass(CircleShape)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(Modifier.size(width = 96.dp, height = 10.dp)) {
            val gap = 2.dp.toPx()
            val segment = (size.width - gap * 9) / 10f
            val lit = (level + 9) / 10
            for (i in 0 until 10) {
                val at = Offset(i * (segment + gap), 0f)
                if (i < lit) {
                    drawRect(color, Offset(at.x - 1.dp.toPx(), -2.dp.toPx()), Size(segment + 2.dp.toPx(), size.height + 4.dp.toPx()), alpha = 0.2f)
                    drawRect(color, at, Size(segment, size.height))
                } else {
                    drawRect(Doom.Steel, at, Size(segment, size.height), alpha = 0.25f)
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            if (charging) "$level% +" else "$level%",
            color = Doom.Titanium,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        if (playing) {
            Spacer(Modifier.width(14.dp))
            Canvas(Modifier.size(width = 54.dp, height = 16.dp)) {
                val t = time.floatValue
                val step = size.width / 11f
                for (i in 0 until 11) {
                    val swing = abs(sin(t * (4f + i % 4) + i * 1.7f))
                    val half = 1.dp.toPx() + swing * size.height * 0.42f
                    val x = step * i + step / 2f
                    drawLine(Doom.Emerald, Offset(x, size.height / 2f - half), Offset(x, size.height / 2f + half), 2.dp.toPx(), StrokeCap.Round)
                }
            }
        }
    }
}
