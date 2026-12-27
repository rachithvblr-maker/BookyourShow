package com.doomsday.launcher.charging

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.SystemClock
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

const val RATE = 44_100

/** Small building blocks for sounds made in code, so no audio files are needed. */
class Synth(private val seconds: Float) {
    private val mix = FloatArray((RATE * seconds).toInt())

    /** A soft bell-like or pad-like note. [attack] and [decay] shape how it swells and fades. */
    fun note(at: Float, hz: Float, gain: Float, attack: Float, decay: Float, shimmer: Float = 0f) {
        val start = (at * RATE).toInt()
        for (i in start until mix.size) {
            val t = (i - start) / RATE.toFloat()
            val envelope = (t / attack).coerceAtMost(1f) * exp(-t * decay)
            val phase = 2.0 * PI * hz * t
            val tone = sin(phase) + 0.35 * sin(phase * 2.003) * exp(-t * 3f) + shimmer * sin(phase * 1.006)
            mix[i] += (tone * envelope * gain).toFloat()
        }
    }

    /** A low hit that drops in pitch. */
    fun boom(at: Float, gain: Float) {
        val start = (at * RATE).toInt()
        var phase = 0.0
        for (i in start until mix.size) {
            val t = (i - start) / RATE.toFloat()
            phase += 2.0 * PI * (38.0 + 70.0 * exp(-t * 9f)) / RATE
            mix[i] += (sin(phase) * exp(-t * 2.6f) * (t / 0.008f).coerceAtMost(1f) * gain).toFloat()
        }
    }

    /** A breath of filtered noise that builds up to [end]. */
    fun riser(from: Float, end: Float, gain: Float) {
        val random = Random(9)
        var smooth = 0f
        val a = (from * RATE).toInt()
        val b = (end * RATE).toInt().coerceAtMost(mix.size)
        for (i in a until b) {
            val f = (i - a) / (b - a).toFloat()
            smooth += (random.nextFloat() * 2f - 1f - smooth) * (0.02f + 0.25f * f * f)
            val tail = ((1f - f) / 0.06f).coerceAtMost(1f)
            mix[i] += smooth * f * f * tail * gain
        }
    }

    private fun finish(): ShortArray {
        // Echoes give the sound some space.
        for (echo in floatArrayOf(0.113f, 0.191f, 0.283f)) {
            val delay = (echo * RATE).toInt()
            for (i in delay until mix.size) mix[i] += mix[i - delay] * 0.22f
        }
        var peak = 0.001f
        for (value in mix) if (abs(value) > peak) peak = abs(value)
        val fade = RATE / 5
        return ShortArray(mix.size) { i ->
            val out = ((mix.size - i) / fade.toFloat()).coerceAtMost(1f)
            (mix[i] / peak * 26_000f * out).toInt().toShort()
        }
    }

    /** Plays on a background thread. */
    fun play() {
        Thread {
            runCatching {
                val samples = finish()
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
                    SystemClock.sleep((seconds * 1000).toLong() + 200L)
                } finally {
                    track.release()
                }
            }
        }.start()
    }

    companion object {
        fun allowed(context: Context) =
            context.getSystemService(AudioManager::class.java).ringerMode == AudioManager.RINGER_MODE_NORMAL
    }
}
