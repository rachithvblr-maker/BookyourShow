package com.doomsday.launcher.charging

import android.content.Context
import com.doomsday.launcher.audio.DoomsdayProfile

/** The sounds offered for plugging in. */
enum class ChargeTone(val id: String, val label: String, val seconds: Float) {
    ARC("arc", "Containment Arc", 2.6f),
    CHIME("chime", "Warm Chime", 2.4f),
    POWER("power", "Power Up", 2.2f),
    REACTOR("reactor", "Reactor Start", 2.8f),
    LASER("laser", "Laser Lock", 1.6f),
    WARP("warp", "Warp Drive", 2.6f),
    DIGITAL("digital", "Droid Beeps", 1.6f),
    THUNDER("thunder", "Thunder Core", 2.8f),
    SCANNER("scanner", "Ship Scanner", 2.4f);

    companion object {
        fun of(id: String?) = entries.firstOrNull { it.id == id } ?: ARC
    }
}

object ChargeSound {
    fun chosen(context: Context) =
        ChargeTone.of(context.getSharedPreferences("doomsday", Context.MODE_PRIVATE).getString("chargeTone", null))

    /** Silent when the phone is on silent or vibrate. */
    fun play(context: Context, tone: ChargeTone = chosen(context)) {
        val volume = DoomsdayProfile.volume
        if (volume <= 0f || !Synth.allowed(context)) return
        Thread {
            Synth(tone.seconds).apply { compose(tone) }.play(volume = volume)
        }.start()
    }

    private fun Synth.compose(tone: ChargeTone) {
        when (tone) {
            ChargeTone.ARC -> {
                // The arc strikes, chirps as it climbs, then settles into a hum.
                sweep(0f, 0.9f, 70f, 440f, 0.35f, 0.9f)
                for (i in 0 until 6) sweep(0.1f + i * 0.14f, 0.07f, 1400f + i * 260f, 2900f + i * 300f, 0.2f, 0.4f)
                boom(0.95f, 0.8f)
                sweep(0.95f, 1.6f, 110f, 108f, 0.35f, 0.8f)
                note(1f, 1318.5f, 0.16f, 0.004f, 3f, 1f)
            }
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
