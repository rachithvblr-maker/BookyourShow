package com.doomsday.launcher.charging

import android.content.Context

/** A warm rising chord with a soft hit and a sparkle on top. */
object ChargeSound {
    /** Silent when the phone is on silent or vibrate. */
    fun play(context: Context) {
        if (!Synth.allowed(context)) return
        Thread {
            Synth(2.4f).apply {
                riser(0f, 0.55f, 0.5f)
                boom(0.55f, 0.55f)
                // D major, spread upwards.
                floatArrayOf(293.66f, 440f, 587.33f, 739.99f, 880f).forEachIndexed { i, hz ->
                    note(0.08f + i * 0.11f, hz, 0.2f, 0.02f, 1.9f, 0.5f)
                }
                note(0.72f, 1760f, 0.12f, 0.004f, 3.5f)
                note(0.86f, 2349.3f, 0.08f, 0.004f, 4f)
            }.play()
        }.start()
    }
}
