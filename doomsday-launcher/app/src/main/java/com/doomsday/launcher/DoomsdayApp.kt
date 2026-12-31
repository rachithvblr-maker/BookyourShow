package com.doomsday.launcher

import com.doomsday.launcher.ui.glyphTypeface
import com.doomsday.launcher.ui.ChargingAnimMode
import com.doomsday.launcher.ui.ThemeState
import com.doomsday.launcher.incursion.IncursionAlarm
import android.app.Application
import com.doomsday.launcher.audio.RealmSoundEngine
import com.doomsday.launcher.core.Extras
import com.doomsday.launcher.core.sensors.Torch
import com.doomsday.launcher.wallpaper.IncursionScene
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat
import com.doomsday.launcher.charging.ChargingActivity
import com.doomsday.launcher.hotspot.EXTRA_RECEIVING
import com.doomsday.launcher.hotspot.HotspotActivity

/** As the home app, this process normally stays alive, so it can watch for the charger. */
class DoomsdayApp : Application() {
    private val charger = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            ThemeState.enforce(context)
            if (ThemeState.chargeMode == ChargingAnimMode.OFF) return
            // Android ignores this from the background unless "Display over other apps" is allowed.
            runCatching {
                context.startActivity(
                    Intent(context, ChargingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    private val hotspot = object : BroadcastReceiver() {
        private var on = false

        override fun onReceive(context: Context, intent: Intent) {
            // 13 is Android's "hotspot enabled" state.
            val enabled = intent.getIntExtra("wifi_state", 0) == 13
            val turnedOn = enabled && !on && !isInitialStickyBroadcast
            on = enabled
            if (!turnedOn) return
            val prefs = context.getSharedPreferences("doomsday", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("hotspot", true)) return
            runCatching {
                context.startActivity(
                    Intent(context, HotspotActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    private val wifi = object : BroadcastReceiver() {
        private var on = false

        override fun onReceive(context: Context, intent: Intent) {
            val state = intent.getIntExtra(WifiManager.EXTRA_WIFI_STATE, WifiManager.WIFI_STATE_UNKNOWN)
            val enabled = state == WifiManager.WIFI_STATE_ENABLED
            val turnedOn = enabled && !on && !isInitialStickyBroadcast
            on = enabled
            if (!turnedOn) return
            val prefs = context.getSharedPreferences("doomsday", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("wifi", true)) return
            runCatching {
                context.startActivity(
                    Intent(context, HotspotActivity::class.java)
                        .putExtra(EXTRA_RECEIVING, true)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        ThemeState.load(this)
        Extras.load(this)
        RealmSoundEngine.load(this)
        Torch.load(this)
        glyphTypeface(this)
        IncursionScene.assets = applicationContext.assets
        IncursionAlarm.restore(this)
        ContextCompat.registerReceiver(
            this,
            charger,
            IntentFilter(Intent.ACTION_POWER_CONNECTED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        // Exported, because the Wi-Fi service that sends this is not part of this app.
        ContextCompat.registerReceiver(
            this,
            hotspot,
            IntentFilter("android.net.wifi.WIFI_AP_STATE_CHANGED"),
            ContextCompat.RECEIVER_EXPORTED
        )
        ContextCompat.registerReceiver(
            this,
            wifi,
            IntentFilter(WifiManager.WIFI_STATE_CHANGED_ACTION),
            ContextCompat.RECEIVER_EXPORTED
        )
    }
}
