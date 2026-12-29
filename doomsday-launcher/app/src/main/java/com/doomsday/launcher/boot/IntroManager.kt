package com.doomsday.launcher.boot

import android.content.Context
import android.content.Intent
import android.provider.Settings

/** The intro plays on the first launch and once after each full restart, never on a return home. */
object IntroManager {
    private const val KEY = "lastIntroBootCount"

    private fun store(context: Context) = context.getSharedPreferences("doomsday", Context.MODE_PRIVATE)

    private fun boots(context: Context) =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)

    fun playIfDue(context: Context) {
        val store = store(context)
        if (!store.getBoolean("boot", true) || store.getInt(KEY, -1) == boots(context)) return
        context.startActivity(Intent(context, BootActivity::class.java))
    }

    fun markPlayed(context: Context) {
        store(context).edit().putInt(KEY, boots(context)).apply()
    }
}
