package com.doomsday.launcher.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class PerformanceMode(val label: String) {
    ULTRA_120HZ("Ultra 120Hz"),
    BALANCED("Balanced"),
    BATTERY_SAVER("Saver")
}

/** Settings backed by SharedPreferences and exposed as Compose state. */
class LauncherPrefs(context: Context) {
    private val store = context.getSharedPreferences("doomsday", Context.MODE_PRIVATE)

    var mode by mutableStateOf(
        PerformanceMode.entries.firstOrNull { it.name == store.getString("mode", null) }
            ?: PerformanceMode.ULTRA_120HZ
    )
        private set
    var tintIcons by mutableStateOf(store.getBoolean("tint", true))
        private set
    var showEmblem by mutableStateOf(store.getBoolean("emblem", true))
        private set
    var tilt by mutableStateOf(store.getBoolean("tilt", true))
        private set

    var wallHome by mutableStateOf(store.getString("wallHome", "launcher") ?: "launcher")
        private set

    /** The picker is a separate screen, so read its choice again on return. */
    fun reloadWallpaper() {
        wallHome = store.getString("wallHome", "launcher") ?: "launcher"
    }

    var intro by mutableStateOf(store.getBoolean("intro", true))
        private set

    fun updateIntro(value: Boolean) {
        intro = value
        store.edit().putBoolean("intro", value).apply()
    }

    var sphere by mutableStateOf(store.getBoolean("sphere", false))
        private set

    fun updateSphere(value: Boolean) {
        sphere = value
        store.edit().putBoolean("sphere", value).apply()
    }

    var charging by mutableStateOf(store.getBoolean("charging", true))
        private set

    fun updateCharging(value: Boolean) {
        charging = value
        store.edit().putBoolean("charging", value).apply()
    }

    var hotspot by mutableStateOf(store.getBoolean("hotspot", true))
        private set

    fun updateHotspot(value: Boolean) {
        hotspot = value
        store.edit().putBoolean("hotspot", value).apply()
    }

    var wifi by mutableStateOf(store.getBoolean("wifi", true))
        private set
    var boot by mutableStateOf(store.getBoolean("boot", true))
        private set

    fun updateBoot(value: Boolean) {
        boot = value
        store.edit().putBoolean("boot", value).apply()
    }

    var chargeSound by mutableStateOf(store.getBoolean("chargeSound", true))
        private set

    fun updateWifi(value: Boolean) {
        wifi = value
        store.edit().putBoolean("wifi", value).apply()
    }

    fun updateChargeSound(value: Boolean) {
        chargeSound = value
        store.edit().putBoolean("chargeSound", value).apply()
    }

    /** Apps whose icon style is the opposite of [tintIcons]. */
    var styleExceptions by mutableStateOf(readSet("exceptions"))
        private set
    var hidden by mutableStateOf(readSet("hidden"))
        private set
    /** Legacy pins; they seed the ring until it is first edited. */
    val pinned: List<String> = readList("pinned").orEmpty()

    /** Null until the user edits the list; after that it is exactly what they chose. */
    var ring by mutableStateOf(readList("ring"))
        private set
    var dock by mutableStateOf(readList("dock"))
        private set

    private fun readList(key: String): List<String>? =
        store.getString(key, null)?.split('\n')?.filter { it.isNotEmpty() }

    fun saveRing(keys: List<String>) {
        ring = keys
        store.edit().putString("ring", keys.joinToString("\n")).apply()
    }

    fun saveDock(keys: List<String>) {
        dock = keys
        store.edit().putString("dock", keys.joinToString("\n")).apply()
    }

    private fun readSet(key: String): Set<String> =
        store.getStringSet(key, emptySet()).orEmpty().toSet()

    fun updateMode(value: PerformanceMode) {
        mode = value
        store.edit().putString("mode", value.name).apply()
    }

    fun updateTintAll(value: Boolean) {
        tintIcons = value
        styleExceptions = emptySet()
        store.edit().putBoolean("tint", value).remove("exceptions").apply()
    }

    fun updateEmblem(value: Boolean) {
        showEmblem = value
        store.edit().putBoolean("emblem", value).apply()
    }

    fun updateTilt(value: Boolean) {
        tilt = value
        store.edit().putBoolean("tilt", value).apply()
    }

    fun isTinted(key: String): Boolean = tintIcons != (key in styleExceptions)

    fun toggleStyle(key: String) {
        styleExceptions = if (key in styleExceptions) styleExceptions - key else styleExceptions + key
        store.edit().putStringSet("exceptions", styleExceptions).apply()
    }

    fun setHidden(key: String, value: Boolean) {
        hidden = if (value) hidden + key else hidden - key
        store.edit().putStringSet("hidden", hidden).apply()
    }
}
