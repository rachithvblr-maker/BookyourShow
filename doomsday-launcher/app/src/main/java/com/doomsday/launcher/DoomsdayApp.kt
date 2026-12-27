package com.doomsday.launcher

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.doomsday.launcher.charging.ChargingActivity

/** As the home app, this process normally stays alive, so it can watch for the charger. */
class DoomsdayApp : Application() {
    private val charger = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val prefs = context.getSharedPreferences("doomsday", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("charging", true)) return
            // Android ignores this from the background unless "Display over other apps" is allowed.
            runCatching {
                context.startActivity(
                    Intent(context, ChargingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        ContextCompat.registerReceiver(
            this,
            charger,
            IntentFilter(Intent.ACTION_POWER_CONNECTED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }
}
