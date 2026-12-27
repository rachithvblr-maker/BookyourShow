package com.doomsday.launcher.hotspot

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

private const val SHOW_MILLIS = 5_000L
const val EXTRA_RECEIVING = "receiving"

/** Plays the beacon for a few seconds after the hotspot or Wi-Fi comes on. Tap to close. */
class HotspotActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val close = Runnable { finish() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val view = BroadcastView(this, intent.getBooleanExtra(EXTRA_RECEIVING, false))
        view.setOnClickListener { finish() }
        setContentView(view)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, view).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onResume() {
        super.onResume()
        handler.postDelayed(close, SHOW_MILLIS)
    }

    override fun onPause() {
        handler.removeCallbacks(close)
        super.onPause()
    }
}
