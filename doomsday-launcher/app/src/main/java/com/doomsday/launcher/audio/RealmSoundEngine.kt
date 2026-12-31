package com.doomsday.launcher.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.SystemClock
import com.doomsday.launcher.charging.RATE
import com.doomsday.launcher.charging.Synth
import com.doomsday.launcher.core.Extras
import com.doomsday.launcher.ui.ThemeState
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * The reactor voice. Nothing here is used by the Moon Knight realm: high, metallic
 * transients, electric sweeps and sub-bass.
 */
object DoomsdayProfile {
    val enabled get() = Extras.doomAudio
    val volume get() = if (enabled) Extras.doomVolume else 0f

    /** A ratchet tooth: two tiny metallic strikes that die almost at once. */
    fun click(): ShortArray {
        val random = Random(41)
        var last = 0f
        return ShortArray((RATE * 0.022f).toInt()) { i ->
            val t = i / RATE.toFloat()
            val noise = random.nextFloat() * 2f - 1f
            val hiss = noise - last // keeps only the bright edge of the noise
            last = noise
            var out = hiss * 0.45f * exp(-t * 900f)
            out += (sin(2.0 * PI * 3150 * t) * 0.5 + sin(2.0 * PI * 4730 * t) * 0.3).toFloat() * exp(-t * 420f)
            val second = t - 0.007f
            if (second > 0f) out += (sin(2.0 * PI * 5600 * second)).toFloat() * 0.35f * exp(-second * 600f)
            (out.coerceIn(-1f, 1f) * 24_000f).toInt().toShort()
        }
    }

    /** Heard on switching to this realm: the reactor sweeps up and locks in. */
    fun switchCue() = Synth(2.4f).apply {
        sweep(0f, 1.25f, 120f, 1900f, 0.3f, 0.5f)
        riser(0.2f, 1.25f, 0.35f)
        boom(1.25f, 1f)
        sweep(1.25f, 0.9f, 62f, 36f, 0.6f)
        note(1.25f, 1975.5f, 0.14f, 0.002f, 6f)
    }.finish()

    /** The longer start-up version; the hits land with the flashes on screen. */
    fun bootCue() = Synth(9f).apply {
        sweep(0f, 6.9f, 32f, 74f, 0.4f, 0.7f)
        for (i in 0 until 9) sweep(0.8f + i * 0.62f - i * i * 0.012f, 0.14f, 700f + i * 160f, 1500f + i * 220f, 0.1f + i * 0.012f, 0.6f)
        sweep(3.2f, 3.7f, 90f, 1600f, 0.18f, 0.5f)
        riser(4.6f, 6.9f, 0.6f)
        boom(6.93f, 1f)
        note(6.93f, 110f, 0.35f, 0.005f, 2f, 1f)
        boom(8.19f, 0.9f)
        note(8.19f, 1760f, 0.2f, 0.003f, 5f)
    }.finish()
}

/** The temple voice: warm carved stone and ivory, nothing electric. */
object MoonKnightProfile {
    val enabled get() = Extras.moonAudio
    val volume get() = if (enabled) Extras.moonVolume else 0f

    /** A soft tock on sandstone with a short hollow ring behind it. */
    fun click(): ShortArray {
        val random = Random(7)
        var soft = 0f
        return ShortArray((RATE * 0.16f).toInt()) { i ->
            val t = i / RATE.toFloat()
            soft += (random.nextFloat() * 2f - 1f - soft) * 0.16f
            val knock = soft * exp(-t * 700f) * 1.3f
            val stone = (sin(2.0 * PI * 268 * t) * 0.6 + sin(2.0 * PI * 431 * t) * 0.3).toFloat() * exp(-t * 70f)
            val hall = sin(2.0 * PI * 184 * t).toFloat() * 0.18f * exp(-t * 24f)
            val attack = (t / 0.0015f).coerceAtMost(1f)
            (((knock + stone + hall) * attack).coerceIn(-1f, 1f) * 24_000f).toInt().toShort()
        }
    }
}

/** Routes every launcher sound to the profile of the realm in use. */
object RealmSoundEngine {
    private var pool: SoundPool? = null
    private var doomClick = 0
    private var moonClick = 0
    private var lastClick = 0L
    private var cue: MediaPlayer? = null

    private val cueAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    /** Makes the two wheel clicks once, in the background. */
    fun load(context: Context) {
        val app = context.applicationContext
        val sounds = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(cueAttributes).build()
        pool = sounds
        Thread {
            runCatching {
                doomClick = sounds.load(wav(app, "doom_click", DoomsdayProfile.click()).path, 1)
                moonClick = sounds.load(wav(app, "moon_click", MoonKnightProfile.click()).path, 1)
            }
        }.start()
    }

    /** One wheel detent. */
    fun click(context: Context) {
        if (!Extras.wheelClicks || !Synth.allowed(context)) return
        val now = SystemClock.uptimeMillis()
        if (now - lastClick < 30) return
        lastClick = now
        val moon = ThemeState.moon
        val volume = Extras.clickVolume * if (moon) MoonKnightProfile.volume else DoomsdayProfile.volume
        val id = if (moon) moonClick else doomClick
        if (volume > 0f && id != 0) pool?.play(id, volume, volume, 1, 0, 1f)
    }

    /** res/raw/doomsday_theme.mp3 replaces the made-in-code cues when it is there. */
    fun doomTheme(context: Context) =
        context.resources.getIdentifier("doomsday_theme", "raw", context.packageName)

    /** The reactor lock-in heard on switching to Doomsday. The Moon realm is left quiet. */
    fun realmChanged(context: Context) {
        stopCue()
        if (ThemeState.moon || !Extras.doomCue || DoomsdayProfile.volume <= 0f || !Synth.allowed(context)) return
        val app = context.applicationContext
        Thread {
            runCatching {
                val own = doomTheme(app)
                val player = MediaPlayer()
                player.setAudioAttributes(cueAttributes)
                if (own != 0) {
                    app.resources.openRawResourceFd(own).use {
                        player.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                    }
                } else {
                    player.setDataSource(wav(app, "doom_switch", DoomsdayProfile.switchCue()).path)
                }
                player.prepare()
                val volume = DoomsdayProfile.volume
                player.setVolume(volume, volume)
                player.setOnCompletionListener { it.release(); if (cue === it) cue = null }
                cue = player
                player.start()
            }
        }.start()
    }

    fun stopCue() {
        cue?.let { runCatching { it.release() } }
        cue = null
    }

    /** Wraps mono 16 bit samples as a .wav file in the cache. */
    fun wav(context: Context, name: String, samples: ShortArray): File {
        val bytes = ByteBuffer.allocate(44 + samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        bytes.put("RIFF".toByteArray()).putInt(36 + samples.size * 2).put("WAVE".toByteArray())
        bytes.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
        bytes.putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16)
        bytes.put("data".toByteArray()).putInt(samples.size * 2)
        samples.forEach { bytes.putShort(it) }
        return File(context.cacheDir, "$name.wav").apply { writeBytes(bytes.array()) }
    }
}
