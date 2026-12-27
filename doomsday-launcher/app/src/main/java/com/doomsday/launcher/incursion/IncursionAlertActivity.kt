package com.doomsday.launcher.incursion

import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.doomsday.launcher.boot.IntroAudio
import com.doomsday.launcher.charging.RATE
import com.doomsday.launcher.charging.Synth
import com.doomsday.launcher.wallpaper.IncursionScene
import com.doomsday.launcher.wallpaper.Worlds
import kotlin.math.ceil
import kotlin.math.sin

private const val STAY_AFTER = 20_000L

/** Full-screen countdown over the collision itself, with siren and voice. Uses the alarm volume. */
class IncursionAlertActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private var siren: AudioTrack? = null
    private var target = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        target = intent.getLongExtra(EXTRA_TARGET, System.currentTimeMillis() + WARNING_MILLIS)

        val view = AlertView(this, target, IncursionClock.place(this))
        view.setOnClickListener { finish() }
        setContentView(view)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, view).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        schedule()
    }

    private fun schedule() {
        val left = target - System.currentTimeMillis()
        if (left <= 0L) return finish()
        val place = IncursionClock.place(this)
        siren = loop(Synth(2.4f).apply {
            sweep(0f, 0.9f, 420f, 880f, 0.5f, 0.6f)
            sweep(0.95f, 0.9f, 880f, 420f, 0.5f, 0.6f)
            boom(1.9f, 0.7f)
        })
        val words = if (left > 45_000L) {
            "Incursion alert. Two worlds are on a collision course over $place. Impact in ${(left + 30_000L) / 60_000L} minutes."
        } else {
            "Incursion alert. Collision over $place is imminent."
        }
        say(1_200L, words)
        if (left > 75_000L) say(left - 60_000L, "Sixty seconds to impact over $place.")
        if (left > 35_000L) say(left - 30_000L, "Thirty seconds. The worlds are closing.")
        if (left > 11_000L) say(left - 10_000L, "Ten. Nine. Eight. Seven. Six. Five. Four. Three. Two. One.")
        handler.postDelayed({ impact(place) }, left)
        handler.postDelayed({ finish() }, left + STAY_AFTER)
    }

    private fun say(after: Long, words: String) {
        handler.postDelayed({ IntroAudio.speak(applicationContext, words, alarm = true) }, after)
    }

    private fun impact(place: String) {
        silence()
        Synth(6f).apply {
            boom(0f, 1f)
            boom(0.18f, 0.9f)
            boom(0.55f, 1f)
            riser(0f, 0.5f, 1f)
            sweep(0.5f, 4f, 90f, 28f, 0.7f, 0.9f)
            boom(1.4f, 0.6f)
            boom(2.6f, 0.4f)
        }.play(AudioAttributes.USAGE_ALARM)
        say(3_500L, "Impact. The incursion has reached $place.")
    }

    /** Repeats a short sound until stopped. */
    private fun loop(synth: Synth): AudioTrack? = runCatching {
        val samples = synth.finish()
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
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
        track.write(samples, 0, samples.size)
        track.setLoopPoints(0, samples.size, -1)
        // Low enough for the voice to be heard over it.
        track.setVolume(0.4f)
        track.play()
        track
    }.getOrNull()

    private fun silence() {
        siren?.let { runCatching { it.stop(); it.release() } }
        siren = null
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        silence()
        getSystemService(NotificationManager::class.java).cancel(NOTE_ID)
        super.onDestroy()
    }
}

private class AlertView(context: Context, private val target: Long, private val place: String) : View(context) {
    private val born = SystemClock.uptimeMillis()
    private val dp = resources.displayMetrics.density
    private val scene = IncursionScene(Worlds.EARTH_RED, { (target - System.currentTimeMillis()) / 1000f }, 120f)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        setShadowLayer(8f * dp, 0f, 0f, Color.BLACK)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w > 0 && h > 0) scene.build(w.toFloat(), h.toFloat(), dp)
    }

    private fun line(canvas: Canvas, words: String, y: Float, size: Float, color: Int) {
        text.textSize = size * dp
        text.color = color
        // Long place names shrink to fit.
        val wide = text.measureText(words)
        if (wide > width * 0.92f) text.textSize *= width * 0.92f / wide
        canvas.drawText(words, width / 2f, y, text)
    }

    override fun onDraw(canvas: Canvas) {
        val t = (SystemClock.uptimeMillis() - born) / 1000f
        scene.render(canvas, t, 1f, 100)
        val left = (target - System.currentTimeMillis()) / 1000f
        val red = 0xFFFF2D55.toInt()
        if (left > 0f) {
            val pulse = (90 + 80 * sin(t * 6f)).toInt()
            canvas.drawRect(0f, 0f, width.toFloat(), 7f * dp, Paint().apply { color = Color.argb(pulse, 255, 45, 85) })
            canvas.drawRect(0f, height - 7f * dp, width.toFloat(), height.toFloat(), Paint().apply { color = Color.argb(pulse, 255, 45, 85) })
            val seconds = ceil(left).toInt()
            line(canvas, "INCURSION ALERT", height * 0.1f, 30f, red)
            line(canvas, "%d:%02d".format(seconds / 60, seconds % 60), height * 0.2f, 68f, Color.WHITE)
            line(canvas, "COLLISION POINT: ${place.uppercase()}", height * 0.88f, 17f, Color.WHITE)
        } else if (left < -1.6f) {
            line(canvas, "IMPACT", height * 0.15f, 54f, red)
            line(canvas, place.uppercase(), height * 0.88f, 19f, Color.WHITE)
        }
        line(canvas, "Tap to stop", height * 0.95f, 13f, 0xFFD0D7D4.toInt())
        postInvalidateOnAnimation()
    }
}
