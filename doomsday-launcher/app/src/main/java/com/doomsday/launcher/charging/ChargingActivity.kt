package com.doomsday.launcher.charging

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

private const val SHOW_MILLIS = 60_000L

/** Full-screen charging show. Tap, unplug or wait to dismiss it. */
class ChargingActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val close = Runnable { finish() }

    private val unplugged = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // The picker previews the chosen Doomsday style whatever the charging choice is.
        val moon = !intent.getBooleanExtra("styles", false) && ChargingView.moonChosen()
        val view = ChargingView(this, moon)
        view.setOnClickListener { finish() }
        setContentView(view)

        val prefs = getSharedPreferences("doomsday", Context.MODE_PRIVATE)
        if (savedInstanceState == null && prefs.getBoolean("chargeSound", true)) {
            if (moon) ChargeSound.playEgyptian(this) else ChargeSound.play(this)
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, view).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        ContextCompat.registerReceiver(
            this,
            unplugged,
            IntentFilter(Intent.ACTION_POWER_DISCONNECTED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onResume() {
        super.onResume()
        handler.postDelayed(close, SHOW_MILLIS)
    }

    override fun onPause() {
        handler.removeCallbacks(close)
        super.onPause()
    }

    override fun onDestroy() {
        unregisterReceiver(unplugged)
        super.onDestroy()
    }
}
