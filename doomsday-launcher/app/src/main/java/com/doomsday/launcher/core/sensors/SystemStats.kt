package com.doomsday.launcher.core.sensors

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.StatFs
import android.os.VibrationEffect
import android.os.Vibrator
import com.doomsday.launcher.peek.PeekService
import java.util.Calendar

data class Stats(
    val ramUsed: Float, val ramText: String,
    val diskUsed: Float, val diskText: String,
    val battery: Int, val batteryTemp: Float, val health: String, val thermal: String
)

data class Usage(val name: String, val minutes: Long)

data class Track(val title: String, val artist: String, val playing: Boolean, val controller: MediaController)

object SystemStats {
    private const val GB = 1_073_741_824f

    fun read(context: Context): Stats {
        val memory = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
        val disk = StatFs(Environment.getDataDirectory().path)
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val temp = (battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val health = when (battery?.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheating"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Failed"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            else -> "Unknown"
        }
        // Android does not let apps read the processor temperature; this is its heat warning level.
        val thermal = if (Build.VERSION.SDK_INT >= 29) {
            when (context.getSystemService(PowerManager::class.java).currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Cool"
                PowerManager.THERMAL_STATUS_LIGHT -> "Warm"
                PowerManager.THERMAL_STATUS_MODERATE -> "Hot"
                else -> "Very hot"
            }
        } else "Not reported"
        val used = memory.totalMem - memory.availMem
        val diskUsed = disk.totalBytes - disk.availableBytes
        return Stats(
            used.toFloat() / memory.totalMem, "%.1f / %.1f GB".format(used / GB, memory.totalMem / GB),
            diskUsed.toFloat() / disk.totalBytes, "%.0f / %.0f GB".format(diskUsed / GB, disk.totalBytes / GB),
            level * 100 / scale.coerceAtLeast(1), temp, health, thermal
        )
    }

    fun usageAllowed(context: Context): Boolean {
        @Suppress("DEPRECATION")
        val mode = context.getSystemService(AppOpsManager::class.java)
            .checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun topApps(context: Context): List<Usage> {
        if (!usageAllowed(context)) return emptyList()
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
        }.timeInMillis
        val manager = context.getSystemService(UsageStatsManager::class.java)
        val pm = context.packageManager
        return manager.queryAndAggregateUsageStats(start, System.currentTimeMillis()).values
            .filter { it.totalTimeInForeground >= 60_000 && it.packageName != context.packageName }
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
            .sortedByDescending { it.totalTimeInForeground }
            .take(5)
            .map {
                val name = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(it.packageName, 0)).toString()
                }.getOrDefault(it.packageName)
                Usage(name, it.totalTimeInForeground / 60_000)
            }
    }

    fun track(context: Context): Track? = runCatching {
        val sessions = context.getSystemService(MediaSessionManager::class.java)
            .getActiveSessions(ComponentName(context, PeekService::class.java))
        val chosen = sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: sessions.firstOrNull() ?: return null
        Track(
            chosen.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
            chosen.metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
            chosen.playbackState?.state == PlaybackState.STATE_PLAYING,
            chosen
        )
    }.getOrNull()
}

/** The flashlight, following changes made from the quick panel too. */
object Torch {
    var on = false
        private set
    private var id: String? = null

    fun load(context: Context) {
        val manager = context.getSystemService(CameraManager::class.java)
        runCatching {
            id = manager.cameraIdList.firstOrNull {
                manager.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            manager.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == id) on = enabled
                }
            }, Handler(Looper.getMainLooper()))
        }
    }

    fun toggle(context: Context): Boolean {
        val camera = id ?: return false
        return runCatching {
            context.getSystemService(CameraManager::class.java).setTorchMode(camera, !on)
            on = !on
        }.isSuccess
    }
}

object Haptics {
    fun buzz(context: Context, millis: Long, strength: Int) {
        val vibrator = context.getSystemService(Vibrator::class.java) ?: return
        runCatching { vibrator.vibrate(VibrationEffect.createOneShot(millis, strength.coerceIn(1, 255))) }
    }

    fun pattern(context: Context, timings: LongArray) {
        val vibrator = context.getSystemService(Vibrator::class.java) ?: return
        runCatching { vibrator.vibrate(VibrationEffect.createWaveform(timings, -1)) }
    }
}
