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

    /** Apps whose icon style is the opposite of [tintIcons]. */
    var styleExceptions by mutableStateOf(readSet("exceptions"))
        private set
    var hidden by mutableStateOf(readSet("hidden"))
        private set
    var pinned by mutableStateOf(
        store.getString("pinned", "").orEmpty().split('\n').filter { it.isNotEmpty() }
    )
        private set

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

    fun togglePinned(key: String) {
        pinned = if (key in pinned) pinned - key else pinned + key
        store.edit().putString("pinned", pinned.joinToString("\n")).apply()
    }
}
