package com.doomsday.launcher.ui.panels

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.doomsday.launcher.core.sensors.Stats
import com.doomsday.launcher.core.sensors.SystemStats
import com.doomsday.launcher.core.sensors.Torch
import com.doomsday.launcher.core.sensors.Track
import com.doomsday.launcher.core.sensors.Usage
import com.doomsday.launcher.peek.PeekStore
import com.doomsday.launcher.ui.Doom
import com.doomsday.launcher.ui.safeStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.sin

private val TIMEOUTS = listOf(30_000 to "30s", 60_000 to "1m", 300_000 to "5m")

/** Sacred Codex: the phone's vital signs and switches. */
@Composable
fun CodexPanel(onClose: () -> Unit) {
    val context = LocalContext.current
    var stats by remember { mutableStateOf<Stats?>(null) }
    var usage by remember { mutableStateOf<List<Usage>>(emptyList()) }
    var track by remember { mutableStateOf<Track?>(null) }
    var tick by remember { mutableStateOf(0) }
    // Readings refresh only while this page is open.
    LaunchedEffect(Unit) {
        while (true) {
            stats = withContext(Dispatchers.IO) { SystemStats.read(context) }
            if (tick % 15 == 0) usage = withContext(Dispatchers.IO) { SystemStats.topApps(context) }
            track = SystemStats.track(context)
            tick++
            delay(2000)
        }
    }

    Page("Sacred Codex", onClose) {
        item {
            Slab("VITAL SIGNS") {
                stats?.let {
                    Gauge("Memory", it.ramUsed, it.ramText)
                    Gauge("Storage", it.diskUsed, it.diskText)
                    Gauge("Battery", it.battery / 100f, "${it.battery}% · ${it.health}")
                    Gauge("Heat", (it.batteryTemp - 20f) / 30f, "%.1f°C battery · %s".format(it.batteryTemp, it.thermal))
                }
            }
        }
        item { QuickStrip(context) }
        item {
            Slab("SCREEN TIME TODAY") {
                if (!SystemStats.usageAllowed(context)) {
                    Line("Allow usage access to see your most used apps", "Allow") {
                        context.safeStart(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    }
                } else if (usage.isEmpty()) {
                    Plain("Nothing over a minute yet today.", color = Doom.Steel)
                } else {
                    val most = usage.first().minutes.coerceAtLeast(1)
                    usage.forEach {
                        Gauge(it.name, it.minutes.toFloat() / most, "${it.minutes / 60}h ${it.minutes % 60}m")
                    }
                }
            }
        }
        item { MusicCard(context, track) }
    }
}

@Composable
private fun QuickStrip(context: Context) {
    val audio = remember { context.getSystemService(AudioManager::class.java) }
    val max = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat() }
    var volume by remember { mutableFloatStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()) }
    var light by remember { mutableStateOf(Torch.on) }
    var timeout by remember {
        mutableStateOf(Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 30_000))
    }
    Slab("QUICK SWITCHES") {
        // Android only lets apps open these panels, not flip the radios themselves.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
            Chip("Wi-Fi") {
                context.safeStart(
                    Intent(if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS)
                )
            }
            Chip("Bluetooth") { context.safeStart(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
            Chip("Flashlight", light) { if (Torch.toggle(context)) light = Torch.on }
        }
        Row(Modifier.fillMaxWidth()) {
            Chip("Hotspot") { context.safeStart(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
            Chip("Airplane") { context.safeStart(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)) }
            val label = TIMEOUTS.firstOrNull { it.first == timeout }?.second ?: "${timeout / 1000}s"
            Chip("Screen off $label") {
                if (!Settings.System.canWrite(context)) {
                    context.safeStart(
                        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + context.packageName))
                    )
                } else {
                    val next = TIMEOUTS.firstOrNull { it.first > timeout }?.first ?: TIMEOUTS.first().first
                    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, next)
                    timeout = next
                }
            }
        }
        Dial("Media volume", volume, 0f..max.coerceAtLeast(1f)) {
            volume = it
            runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, it.toInt(), 0) }
        }
    }
}

@Composable
private fun MusicCard(context: Context, track: Track?) {
    Slab("MUSIC") {
        if (!PeekStore.allowed(context)) {
            Line("Allow notification access to control music", "Allow") {
                context.safeStart(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        } else if (track == null) {
            Plain("Start a song in any player and it shows here.", color = Doom.Steel)
        } else {
            Plain(track.title.ifEmpty { "Unknown track" }, size = 15, lines = 1)
            Plain(track.artist, color = Doom.Steel, size = 12, lines = 1)
            Wave(track.playing)
            Row {
                Chip("Previous") { track.controller.transportControls.skipToPrevious() }
                Chip(if (track.playing) "Pause" else "Play") {
                    if (track.playing) track.controller.transportControls.pause()
                    else track.controller.transportControls.play()
                }
                Chip("Next") { track.controller.transportControls.skipToNext() }
            }
        }
    }
}

/** Moves while music plays. It is decoration, not a reading of the sound. */
@Composable
private fun Wave(playing: Boolean) {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        while (playing) withFrameNanos { time.floatValue = it / 1_000_000_000f % 1000f }
    }
    Canvas(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(34.dp)) {
        val bars = 36
        val step = size.width / bars
        for (i in 0 until bars) {
            val t = time.floatValue
            val level = if (playing) abs(sin(t * 4f + i * 0.55f) * sin(t * 2.3f + i * 0.21f)) else 0.05f
            val half = 2.dp.toPx() + level * size.height / 2f
            val x = step * (i + 0.5f)
            drawLine(
                Doom.Emerald, Offset(x, size.height / 2f - half), Offset(x, size.height / 2f + half),
                step * 0.45f, StrokeCap.Round
            )
        }
    }
}
