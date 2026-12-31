package com.doomsday.launcher.charging

import android.content.Context
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.doomsday.launcher.audio.MoonKnightProfile

/** The Moon Knight plug-in sound. The Doomsday realm never comes through here. */
object ChargeSoundPlayer {
    private var quietAt = 0L

    /** res/raw/egyptian_charge.mp3 when one is added, otherwise temple chimes made in code. */
    fun play(context: Context) {
        val now = SystemClock.elapsedRealtime()
        val volume = MoonKnightProfile.volume
        if (volume <= 0f || !Synth.allowed(context) || now < quietAt) return
        quietAt = now + 3_600L
        val app = context.applicationContext
        val audio = app.getSystemService(AudioManager::class.java)
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).build()
        audio.requestAudioFocus(focus)
        Handler(Looper.getMainLooper()).postDelayed({ audio.abandonAudioFocusRequest(focus) }, 3_600L)

        val own = app.resources.getIdentifier("egyptian_charge", "raw", app.packageName)
        if (own != 0) {
            val player = runCatching { MediaPlayer.create(app, own) }.getOrNull()
            if (player != null) {
                player.setVolume(volume, volume)
                player.setOnCompletionListener { it.release() }
                player.start()
                return
            }
        }
        Thread {
            Synth(3.4f).apply {
                // Uneven partials are what make a struck gong sound like metal.
                floatArrayOf(98f, 147.3f, 211f, 263.5f, 389f).forEachIndexed { i, hz ->
                    note(0f, hz, 0.34f - i * 0.05f, 0.012f, 0.8f + i * 0.25f, 0.6f)
                }
                // Chimes rising in the desert scale: D, E flat, F sharp, G, A, D.
                floatArrayOf(587.33f, 622.25f, 739.99f, 783.99f, 880f, 1174.66f).forEachIndexed { i, hz ->
                    note(0.35f + i * 0.14f, hz, 0.14f, 0.005f, 2.6f)
                }
            }.play(volume = volume)
        }.start()
    }
}
