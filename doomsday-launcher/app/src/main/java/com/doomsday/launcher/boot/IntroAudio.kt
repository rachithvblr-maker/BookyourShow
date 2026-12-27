package com.doomsday.launcher.boot

import android.content.Context
import android.os.SystemClock
import com.doomsday.launcher.charging.Synth

private const val QUIET_MILLIS = 30 * 60 * 1000L

/** A short cinematic swell. No speech. */
object IntroAudio {
    fun play(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences("doomsday", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("intro", true) || !Synth.allowed(app)) return
        prefs.edit().putLong("introAt", SystemClock.elapsedRealtime()).apply()
        Thread {
            Synth(4.2f).apply {
                riser(0f, 1.1f, 0.6f)
                boom(1.1f, 0.8f)
                // A wide, dark chord that opens up.
                floatArrayOf(73.42f, 110f, 146.83f, 220f, 293.66f).forEach { hz ->
                    note(1.1f, hz, 0.17f, 0.25f, 0.75f, 0.8f)
                }
                note(1.9f, 880f, 0.07f, 0.02f, 1.6f)
                note(2.15f, 1318.5f, 0.06f, 0.02f, 1.6f)
            }.play()
        }.start()
    }

    /** For an ordinary start of the launcher: not again if it played recently. */
    fun playOnStart(context: Context) {
        val prefs = context.getSharedPreferences("doomsday", Context.MODE_PRIVATE)
        val last = prefs.getLong("introAt", -QUIET_MILLIS)
        val since = SystemClock.elapsedRealtime() - last
        if (since in 0 until QUIET_MILLIS) return
        play(context)
    }
}
