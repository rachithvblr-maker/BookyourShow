package com.doomsday.launcher.charging

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.SystemClock
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

private const val RATE = 44_100
private const val SECONDS = 1.6f

/** A power-up sweep ending in a ping, generated in code so no audio file is needed. */
object ChargeSound {
    private fun synthesise(): ShortArray {
        val samples = ShortArray((RATE * SECONDS).toInt())
        var sweep = 0.0
        var hum = 0.0
        for (i in samples.indices) {
            val t = i / RATE.toFloat()
            // Rising tone for the first second.
            val climb = (t / 1.0f).coerceAtMost(1f)
            sweep += 2.0 * PI * (120.0 + 1100.0 * climb * climb) / RATE
            hum += 2.0 * PI * 62.0 / RATE
            val rise = if (t < 1.05f) (t / 0.15f).coerceAtMost(1f) * ((1.05f - t) / 0.2f).coerceIn(0f, 1f) else 0f
            var value = (sin(sweep) * 0.30 + sin(sweep * 2.01) * 0.10 + sin(hum) * 0.22) * rise
            // Two bright notes as the core locks in.
            val ping = t - 0.95f
            if (ping > 0f) {
                val decay = exp(-ping * 6f) * (ping / 0.005f).coerceAtMost(1f)
                value += (sin(2.0 * PI * 1318.5 * ping) * 0.30 + sin(2.0 * PI * 1975.5 * ping) * 0.18) * decay
            }
            samples[i] = (value.coerceIn(-1.0, 1.0) * 28_000).toInt().toShort()
        }
        return samples
    }

    /** Silent when the phone is on silent or vibrate. */
    fun play(context: Context) {
        val audio = context.getSystemService(AudioManager::class.java)
        if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        Thread {
            runCatching {
                val samples = synthesise()
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(samples.size * 2)
                    .build()
                try {
                    track.write(samples, 0, samples.size)
                    track.play()
                    SystemClock.sleep((SECONDS * 1000).toLong() + 200L)
                } finally {
                    track.release()
                }
            }
        }.start()
    }
}
