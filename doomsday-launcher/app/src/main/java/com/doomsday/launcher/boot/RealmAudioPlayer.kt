package com.doomsday.launcher.boot

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import com.doomsday.launcher.R
import com.doomsday.launcher.audio.DoomsdayProfile
import com.doomsday.launcher.audio.MoonKnightProfile
import com.doomsday.launcher.audio.RealmSoundEngine
import com.doomsday.launcher.core.Extras
import com.doomsday.launcher.ui.ThemeState

/**
 * Plays the intro sound of the realm in use, ducking other audio while it does.
 * The Moon theme is the .mp3; Doomsday has its own reactor cue.
 */
class RealmAudioPlayer(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(attributes)
        .build()
    private var player: MediaPlayer? = null

    var playing = false
        private set
    var durationMs = if (ThemeState.moon) 18_180 else 9_000
        private set
    val positionMs: Int get() = player?.takeIf { playing }?.currentPosition ?: 0

    /** Decoding is prepared in the background; [onStarted] runs once sound begins. */
    fun start(onStarted: () -> Unit) {
        val moon = ThemeState.moon
        val volume = if (moon) MoonKnightProfile.volume else DoomsdayProfile.volume
        if (volume <= 0f || (!moon && !Extras.doomCue)) return
        runCatching {
            val media = MediaPlayer()
            player = media
            media.setAudioAttributes(attributes)
            val raw = if (moon) R.raw.moon_knight_theme else RealmSoundEngine.doomTheme(context)
            if (raw != 0) {
                context.resources.openRawResourceFd(raw).use {
                    media.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
            } else {
                media.setDataSource(RealmSoundEngine.wav(context, "doom_boot", DoomsdayProfile.bootCue()).path)
            }
            media.setVolume(volume, volume)
            media.setOnPreparedListener {
                if (player !== it) return@setOnPreparedListener
                audio.requestAudioFocus(focus)
                if (it.duration > 0) durationMs = it.duration
                it.start()
                playing = true
                onStarted()
            }
            media.prepareAsync()
        }.onFailure { release() }
    }

    fun release() {
        playing = false
        player?.let {
            runCatching { it.release() }
            audio.abandonAudioFocusRequest(focus)
        }
        player = null
    }
}
