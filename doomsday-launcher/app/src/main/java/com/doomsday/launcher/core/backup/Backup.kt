package com.doomsday.launcher.core.backup

import android.content.Context
import android.net.Uri
import com.doomsday.launcher.core.EXTRAS_FILE
import org.json.JSONArray
import org.json.JSONObject

/** The whole launcher as one readable .json file. The vault PIN never leaves the phone. */
object Backup {
    private const val MAIN = "doomsday"
    private val SECRET = setOf("pinHash", "pinSalt")
    /** Apps already private stay private, even when an older backup is restored. */
    private val KEEP = setOf("vault", "hidden")

    private fun files(context: Context): List<String> {
        val folder = java.io.File(context.applicationInfo.dataDir, "shared_prefs")
        val found = folder.list().orEmpty().filter { it.endsWith(".xml") }.map { it.removeSuffix(".xml") }
        return (found + MAIN + EXTRAS_FILE).distinct()
    }

    fun export(context: Context, uri: Uri): Boolean = runCatching {
        val root = JSONObject().put("app", "doomsday-launcher").put("version", 1)
        val all = JSONObject()
        files(context).forEach { file ->
            val values = JSONObject()
            context.getSharedPreferences(file, Context.MODE_PRIVATE).all.forEach { (key, value) ->
                if (key in SECRET || value == null) return@forEach
                val entry = JSONObject()
                when (value) {
                    is Boolean -> entry.put("b", value)
                    is Int -> entry.put("i", value)
                    is Long -> entry.put("l", value)
                    is Float -> entry.put("f", value.toDouble())
                    is String -> entry.put("s", value)
                    is Set<*> -> entry.put("set", JSONArray(value.toList()))
                }
                values.put(key, entry)
            }
            all.put(file, values)
        }
        root.put("prefs", all)
        context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(root.toString(2).toByteArray()) }
    }.isSuccess

    fun restore(context: Context, uri: Uri): Boolean = runCatching {
        val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
        val root = JSONObject(text)
        require(root.getString("app") == "doomsday-launcher")
        val all = root.getJSONObject("prefs")
        all.keys().forEach { file ->
            require(file.matches(Regex("[A-Za-z0-9_.]+")))
            val store = context.getSharedPreferences(file, Context.MODE_PRIVATE)
            val editor = store.edit()
            val values = all.getJSONObject(file)
            values.keys().forEach keys@{ key ->
                if (key in SECRET) return@keys
                val entry = values.getJSONObject(key)
                when {
                    entry.has("b") -> editor.putBoolean(key, entry.getBoolean("b"))
                    entry.has("i") -> editor.putInt(key, entry.getInt("i"))
                    entry.has("l") -> editor.putLong(key, entry.getLong("l"))
                    entry.has("f") -> editor.putFloat(key, entry.getDouble("f").toFloat())
                    entry.has("s") -> editor.putString(key, entry.getString("s"))
                    entry.has("set") -> {
                        val items = entry.getJSONArray("set")
                        var set = List(items.length()) { items.getString(it) }.toSet()
                        if (key in KEEP) set = set + store.getStringSet(key, emptySet()).orEmpty()
                        editor.putStringSet(key, set)
                    }
                }
            }
            check(editor.commit())
        }
    }.isSuccess
}
