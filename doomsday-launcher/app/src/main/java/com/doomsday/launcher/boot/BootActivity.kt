package com.doomsday.launcher.boot

import android.app.Activity
import android.os.Bundle
import android.os.SystemClock
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.doomsday.launcher.charging.Synth

/** The start-up sequence, with a skip button. */
class BootActivity : Activity() {
    private var player: RealmAudioPlayer? = null
    private var born = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        born = SystemClock.uptimeMillis()
        val audio = RealmAudioPlayer(this)
        player = audio
        val view = IntroView(this) {
            val elapsed = if (audio.playing) audio.positionMs.toLong() else SystemClock.uptimeMillis() - born
            // The extra second covers a player that stops just short of its full length.
            val over = SystemClock.uptimeMillis() - born > audio.durationMs + 1_000L
            if (over) 1f else elapsed / audio.durationMs.toFloat()
        }
        view.onSkip = ::end
        view.onDone = ::end
        setContentView(view)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, view).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val sound = getSharedPreferences("doomsday", MODE_PRIVATE).getBoolean("intro", true)
        if (sound && Synth.allowed(this)) audio.start { born = SystemClock.uptimeMillis() }
    }

    private fun end() {
        IntroManager.markPlayed(this)
        player?.release()
        finish()
    }

    override fun onStop() {
        // A screen that was only up for a moment was never really seen, so it plays next time.
        if (SystemClock.uptimeMillis() - born > 1_500L) IntroManager.markPlayed(this)
        player?.release()
        super.onStop()
        finish()
    }

    override fun onDestroy() {
        player?.release()
        super.onDestroy()
    }
}
