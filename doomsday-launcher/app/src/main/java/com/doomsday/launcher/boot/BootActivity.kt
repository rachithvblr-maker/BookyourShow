package com.doomsday.launcher.boot

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/** The start-up sequence. Tap to skip. */
class BootActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val close = Runnable { finish() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val view = BootView(this)
        view.setOnClickListener { finish() }
        setContentView(view)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, view).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        if (savedInstanceState == null) IntroAudio.play(this)
        handler.postDelayed(close, (BOOT_SECONDS * 1000).toLong() + 100L)
    }

    override fun onDestroy() {
        handler.removeCallbacks(close)
        super.onDestroy()
    }

    companion object {
        /** Plays the sequence on the first home screen after each restart of the phone. */
        fun playAfterRestart(context: Context): Boolean {
            val prefs = context.getSharedPreferences("doomsday", Context.MODE_PRIVATE)
            val boots = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
            if (boots < 0 || prefs.getInt("bootSeen", -1) == boots) return false
            prefs.edit().putInt("bootSeen", boots).apply()
            if (!prefs.getBoolean("boot", true)) return false
            // The clock behind the quiet period restarts with the phone.
            prefs.edit().remove("introAt").apply()
            context.startActivity(Intent(context, BootActivity::class.java))
            return true
        }
    }
}
