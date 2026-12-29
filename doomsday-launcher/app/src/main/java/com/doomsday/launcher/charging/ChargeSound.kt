package com.doomsday.launcher.charging

import android.os.SystemClock
import android.os.Looper
import android.os.Handler
import android.media.MediaPlayer
import android.media.AudioManager
import android.media.AudioFocusRequest
import android.content.Context

/** The sounds offered for plugging in. */
enum class ChargeTone(val id: String, val label: String, val seconds: Float) {
    CHIME("chime", "Warm Chime", 2.4f),
    POWER("power", "Power Up", 2.2f),
    REACTOR("reactor", "Reactor Start", 2.8f),
    LASER("laser", "Laser Lock", 1.6f),
    WARP("warp", "Warp Drive", 2.6f),
    DIGITAL("digital", "Droid Beeps", 1.6f),
    THUNDER("thunder", "Thunder Core", 2.8f),
    SCANNER("scanner", "Ship Scanner", 2.4f);

    companion object {
        fun of(id: String?) = entries.firstOrNull { it.id == id } ?: CHIME
    }
}

object ChargeSound {
    fun chosen(context: Context) =
        ChargeTone.of(context.getSharedPreferences("doomsday", Context.MODE_PRIVATE).getString("chargeTone", null))

    /** Silent when the phone is on silent or vibrate. */
    fun play(context: Context, tone: ChargeTone = chosen(context)) {
        if (!Synth.allowed(context)) return
        Thread {
            Synth(tone.seconds).apply { compose(tone) }.play()
        }.start()
    }

    private var quietAt = 0L

    /** A desert temple gong, or res/raw/egyptian_charge.mp3 when one is added. */
    fun playEgyptian(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (!Synth.allowed(context) || now < quietAt) return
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
                // A rising run in the desert scale: D, E flat, F sharp, G, A, D.
                floatArrayOf(587.33f, 622.25f, 739.99f, 783.99f, 880f, 1174.66f).forEachIndexed { i, hz ->
                    note(0.35f + i * 0.14f, hz, 0.14f, 0.005f, 2.6f)
                }
                riser(0f, 1.2f, 0.25f)
            }.play()
        }.start()
    }

    private fun Synth.compose(tone: ChargeTone) {
        when (tone) {
            ChargeTone.CHIME -> {
                riser(0f, 0.55f, 0.5f)
                boom(0.55f, 0.55f)
                floatArrayOf(293.66f, 440f, 587.33f, 739.99f, 880f).forEachIndexed { i, hz ->
                    note(0.08f + i * 0.11f, hz, 0.2f, 0.02f, 1.9f, 0.5f)
                }
                note(0.72f, 1760f, 0.12f, 0.004f, 3.5f)
            }
            ChargeTone.POWER -> {
                sweep(0f, 1.3f, 90f, 900f, 0.4f, 0.5f)
                sweep(0.2f, 1.1f, 180f, 1800f, 0.15f)
                note(1.3f, 1318.5f, 0.3f, 0.005f, 3.5f)
                note(1.3f, 1975.5f, 0.2f, 0.005f, 4f)
            }
            ChargeTone.REACTOR -> {
                boom(0f, 0.8f)
                sweep(0.1f, 2.4f, 40f, 160f, 0.45f, 0.7f)
                for (i in 0 until 7) boom(0.5f + i * (0.34f - i * 0.028f), 0.25f + i * 0.06f)
                riser(1f, 2.3f, 0.6f)
                note(2.3f, 220f, 0.3f, 0.01f, 3f, 1f)
            }
            ChargeTone.LASER -> {
                for (i in 0 until 3) sweep(i * 0.17f, 0.15f, 2600f - i * 200f, 300f, 0.35f, 0.4f)
                sweep(0.6f, 0.3f, 500f, 1900f, 0.3f)
                note(0.95f, 1567.98f, 0.35f, 0.003f, 5f)
            }
            ChargeTone.WARP -> {
                riser(0f, 1.7f, 0.9f)
                sweep(0f, 1.7f, 60f, 1400f, 0.3f, 0.3f)
                boom(1.7f, 1f)
                sweep(1.7f, 0.8f, 1400f, 80f, 0.2f)
            }
            ChargeTone.DIGITAL -> {
                floatArrayOf(880f, 1318.5f, 1046.5f, 1760f, 1396.9f, 2093f).forEachIndexed { i, hz ->
                    sweep(i * 0.12f, 0.08f, hz, hz * (if (i % 2 == 0) 1.25f else 0.8f), 0.3f, 0.3f)
                }
                note(0.85f, 2093f, 0.25f, 0.003f, 6f)
                note(1.02f, 2637f, 0.25f, 0.003f, 6f)
            }
            ChargeTone.THUNDER -> {
                riser(0f, 0.4f, 1f)
                boom(0.4f, 1f)
                boom(0.56f, 0.7f)
                riser(0.6f, 1.1f, 0.5f)
                boom(1.1f, 0.8f)
                sweep(0.4f, 2f, 75f, 45f, 0.35f, 0.8f)
            }
            ChargeTone.SCANNER -> {
                for (i in 0 until 3) {
                    sweep(i * 0.6f, 0.45f, 500f, 1500f, 0.28f)
                    note(i * 0.6f + 0.45f, 1500f, 0.15f, 0.003f, 9f)
                }
                sweep(0f, 2f, 55f, 55f, 0.2f, 0.6f)
            }
        }
    }
}
