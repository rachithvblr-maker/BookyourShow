package com.doomsday.launcher.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class ThemeMode { MOON_KNIGHT, DOOMSDAY }

/** Only one charging show can ever be chosen, so the two never overlap. */
enum class ChargingAnimMode { OFF, MOON_KNIGHT_ONLY, DOOMSDAY_ONLY }

/** The active realm, readable from Compose, canvas views and the wallpaper service. */
object ThemeState {
    var mode by mutableStateOf(ThemeMode.MOON_KNIGHT)
        private set
    /** The readability escape hatch: keeps the Moon colours but shows Latin letters. */
    var latin by mutableStateOf(false)
        private set
    var chargingOn by mutableStateOf(true)
        private set
    /** The charging show always belongs to the realm in use, so the other one can never appear. */
    val chargeMode
        get() = when {
            !chargingOn -> ChargingAnimMode.OFF
            moon -> ChargingAnimMode.MOON_KNIGHT_ONLY
            else -> ChargingAnimMode.DOOMSDAY_ONLY
        }
    /** True while a finger is reading a label, so long presses underneath stay quiet. */
    var reading = false
    /** A realm waiting for the blade transition to reveal it. */
    var pending by mutableStateOf<ThemeMode?>(null)
    var revision by mutableIntStateOf(0)
        private set

    val moon get() = mode == ThemeMode.MOON_KNIGHT
    val glyphs get() = moon && !latin

    private fun store(context: Context) = context.getSharedPreferences("doomsday", Context.MODE_PRIVATE)

    fun load(context: Context) {
        val store = store(context)
        mode = ThemeMode.entries.firstOrNull { it.name == store.getString("realm", null) } ?: ThemeMode.MOON_KNIGHT
        latin = store.getBoolean("latin", false)
        chargingOn = store.getBoolean("charging", true) && store.getString("chargeMode", null) != "OFF"
        HieroglyphMapper.variants = store.getStringSet("glyphVariants", emptySet()).orEmpty()
            .mapNotNull { entry ->
                val cut = entry.lastIndexOf('\t')
                if (cut < 0) null else entry.substring(0, cut) to (entry.substring(cut + 1).toIntOrNull() ?: 0)
            }.toMap()
    }

    fun commit(context: Context, value: ThemeMode) {
        mode = value
        store(context).edit().putString("realm", value.name).apply()
    }

    /** Starts the blade transition towards the other realm. */
    fun switchRealm() {
        if (pending == null) pending = if (moon) ThemeMode.DOOMSDAY else ThemeMode.MOON_KNIGHT
    }

    fun toggleLatin(context: Context) {
        latin = !latin
        store(context).edit().putBoolean("latin", latin).apply()
    }

    fun setCharging(context: Context, on: Boolean) {
        chargingOn = on
        store(context).edit().putBoolean("charging", on).remove("chargeMode").apply()
    }

    /** Gives one name a different set of glyphs. */
    fun reglyph(context: Context, label: String) {
        HieroglyphMapper.variants = HieroglyphMapper.variants + (label to (HieroglyphMapper.variants[label] ?: 0) + 1)
        store(context).edit()
            .putStringSet("glyphVariants", HieroglyphMapper.variants.map { "${it.key}\t${it.value}" }.toSet())
            .apply()
        revision++
    }
}

/** The text to show on screen: hieroglyphs in the Moon realm. */
fun tr(text: String): String {
    ThemeState.revision
    return if (ThemeState.glyphs) HieroglyphMapper.translate(text) else text
}
