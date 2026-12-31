package com.doomsday.launcher.core

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

data class Note(val id: Long, val text: String, val pinned: Boolean)
data class Habit(val name: String, val last: String, val streak: Int)
data class Ring(val name: String, val apps: List<String>)
data class Override(val label: String, val glyph: String, val tint: Int)

const val EXTRAS_FILE = "doomsday_extras"

fun day(offset: Int = 0): String {
    val calendar = Calendar.getInstance()
    calendar.time = Date()
    calendar.add(Calendar.DAY_OF_YEAR, offset)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(calendar.time)
}

/** Every new setting, readable from Compose. A change to any of them bumps [revision]. */
object Extras {
    private lateinit var store: SharedPreferences
    private var revision by mutableIntStateOf(0)

    fun load(context: Context) {
        store = context.applicationContext.getSharedPreferences(EXTRAS_FILE, Context.MODE_PRIVATE)
    }

    private fun edit(change: SharedPreferences.Editor.() -> Unit) {
        store.edit().apply(change).apply()
        revision++
    }

    private fun <T> pref(
        key: String,
        read: SharedPreferences.(String) -> T,
        write: SharedPreferences.Editor.(String, T) -> Unit
    ) = object : ReadWriteProperty<Any?, T> {
        override fun getValue(thisRef: Any?, property: KProperty<*>): T {
            revision
            return store.read(key)
        }

        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) = edit { write(key, value) }
    }

    private fun float(key: String, fallback: Float) =
        pref(key, { getFloat(it, fallback) }, { k, v: Float -> putFloat(k, v) })
    private fun flag(key: String, fallback: Boolean) =
        pref(key, { getBoolean(it, fallback) }, { k, v: Boolean -> putBoolean(k, v) })
    private fun text(key: String, fallback: String) =
        pref(key, { getString(it, fallback) ?: fallback }, { k, v: String -> putString(k, v) })
    private fun number(key: String, fallback: Long) =
        pref(key, { getLong(it, fallback) }, { k, v: Long -> putLong(k, v) })
    private fun set(key: String) =
        pref(key, { getStringSet(it, emptySet()).orEmpty().toSet() }, { k, v: Set<String> -> putStringSet(k, v) })

    var ringTilt by float("ringTilt", 1f)
    var friction by float("friction", 1f)
    var podSize by float("podSize", 74f)
    var particles by float("particles", 70f)
    var parallax by float("parallax", 1f)

    var labUnlocked by flag("labUnlocked", false)
    var particleBoost by float("particleBoost", 1f)
    var ringSpeed by float("ringSpeed", 1f)
    var wireframe by flag("wireframe", false)
    var tint by number("tint", 0L)

    var doomAudio by flag("doomAudio", true)
    var moonAudio by flag("moonAudio", true)
    var wheelClicks by flag("wheelClicks", true)
    var doomCue by flag("doomCue", true)
    var doomVolume by float("doomVolume", 0.8f)
    var moonVolume by float("moonVolume", 0.8f)
    var clickVolume by float("clickVolume", 0.7f)
    var centerpiece by text("centerpiece", "ORBITAL_RING")
    var shake by flag("shake", true)

    var onboarded by flag("onboarded", false)
    var badges by flag("badges", true)
    var doubleTap by text("doubleTap", "NONE")
    var swipeDown by text("swipeDown", "NOTIFICATIONS")
    var swipeUp by text("swipeUp", "DRAWER")
    var pinch by text("pinch", "CODEX")
    var rotate by text("rotate", "SWITCH_REALM")
    var quickAction by text("quickAction", "FLASHLIGHT")
    var quickApp by text("quickApp", "")
    var iconPack by text("iconPack", "")

    var vault by set("vault")
    var focusApps by set("focusApps")
    var focusUntil by number("focusUntil", 0L)
    fun focused(key: String) = focusUntil > System.currentTimeMillis() && key in focusApps

    private var pinHash by text("pinHash", "")
    private var pinSalt by text("pinSalt", "")
    val hasPin get() = pinHash.isNotEmpty()

    private fun hash(pin: String, salt: String) = MessageDigest.getInstance("SHA-256")
        .digest((salt + pin).toByteArray()).joinToString("") { "%02x".format(it) }

    fun setPin(pin: String) {
        val salt = SecureRandom().nextLong().toString()
        pinSalt = salt
        pinHash = hash(pin, salt)
    }

    fun checkPin(pin: String) = hash(pin, pinSalt) == pinHash

    private var notesJson by text("notes", "[]")
    private var habitsJson by text("habits", "[]")
    private var ringsJson by text("rings", "[]")
    private var overridesJson by text("overrides", "{}")
    private var ringIndexRaw by number("ringIndex", 0L)

    private fun array(source: String): List<JSONObject> = runCatching {
        val items = JSONArray(source)
        List(items.length()) { items.getJSONObject(it) }
    }.getOrDefault(emptyList())

    var notes: List<Note>
        get() = array(notesJson).map { Note(it.optLong("id"), it.optString("text"), it.optBoolean("pinned")) }
        set(value) {
            notesJson = JSONArray(value.map {
                JSONObject().put("id", it.id).put("text", it.text).put("pinned", it.pinned)
            }).toString()
        }

    var habits: List<Habit>
        get() = array(habitsJson).map { Habit(it.optString("name"), it.optString("last"), it.optInt("streak")) }
        set(value) {
            habitsJson = JSONArray(value.map {
                JSONObject().put("name", it.name).put("last", it.last).put("streak", it.streak)
            }).toString()
        }

    /** Extra orbits. Orbit 0 is always the original ring edited from "Edit apps". */
    var rings: List<Ring>
        get() = array(ringsJson).map { item ->
            val apps = item.optJSONArray("apps") ?: JSONArray()
            Ring(item.optString("name"), List(apps.length()) { apps.getString(it) })
        }
        set(value) {
            ringsJson = JSONArray(value.map {
                JSONObject().put("name", it.name).put("apps", JSONArray(it.apps))
            }).toString()
        }

    var ringIndex: Int
        get() = ringIndexRaw.toInt().coerceIn(0, rings.size)
        set(value) {
            ringIndexRaw = value.toLong()
        }

    fun overrides(): Map<String, Override> = runCatching {
        val all = JSONObject(overridesJson)
        all.keys().asSequence().associateWith {
            val item = all.getJSONObject(it)
            Override(item.optString("label"), item.optString("glyph"), item.optInt("tint"))
        }
    }.getOrDefault(emptyMap())

    fun setOverride(key: String, value: Override?) {
        val all = runCatching { JSONObject(overridesJson) }.getOrDefault(JSONObject())
        if (value == null) all.remove(key)
        else all.put(key, JSONObject().put("label", value.label).put("glyph", value.glyph).put("tint", value.tint))
        overridesJson = all.toString()
    }
}
