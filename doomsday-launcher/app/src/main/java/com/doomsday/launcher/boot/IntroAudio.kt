package com.doomsday.launcher.boot

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.doomsday.launcher.charging.Synth
import java.util.Locale

private const val GREETING = "Doomsday protocol online. Welcome back."
private const val QUIET_MILLIS = 30 * 60 * 1000L

/** A cinematic swell followed by a spoken greeting from the phone's own voice. */
object IntroAudio {
    private var voice: TextToSpeech? = null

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
        Handler(Looper.getMainLooper()).postDelayed({ speak(app, GREETING) }, 1_700L)
    }

    /** For an ordinary start of the launcher: not again if it played recently. */
    fun playOnStart(context: Context) {
        val prefs = context.getSharedPreferences("doomsday", Context.MODE_PRIVATE)
        val last = prefs.getLong("introAt", -QUIET_MILLIS)
        val since = SystemClock.elapsedRealtime() - last
        if (since in 0 until QUIET_MILLIS) return
        play(context)
    }

    fun speak(app: Context, words: String, alarm: Boolean = false) {
        voice?.shutdown()
        voice = TextToSpeech(app) { status ->
            val tts = voice
            if (status != TextToSpeech.SUCCESS || tts == null) return@TextToSpeech
            tts.language = Locale.US
            tts.setPitch(0.7f)
            if (alarm) {
                tts.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
            }
            tts.setSpeechRate(0.88f)
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) = Unit
                override fun onDone(id: String?) = close()

                @Deprecated("Required by the platform class")
                override fun onError(id: String?) = close()

                private fun close() {
                    tts.shutdown()
                    if (voice === tts) voice = null
                }
            })
            tts.speak(words, TextToSpeech.QUEUE_FLUSH, null, "intro")
        }
    }
}
