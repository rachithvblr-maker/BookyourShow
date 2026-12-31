package com.doomsday.launcher.core

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * Opens whichever assistant the phone will allow. One UI can refuse the voice command
 * outright, so each way in is tried in turn. Call this with the Activity's context.
 */
object Assistant {
    private val PACKAGES = listOf(
        "com.google.android.apps.bard",
        "com.google.android.googlequicksearchbox",
        "com.samsung.android.bixby.agent"
    )

    /** [start] is only replaced in tests. */
    fun open(context: Context, start: (Intent) -> Unit = context::startActivity): Boolean {
        val choices = sequence {
            yield(Intent(Intent.ACTION_VOICE_COMMAND))
            yield(Intent(Intent.ACTION_ASSIST))
            for (name in PACKAGES) context.packageManager.getLaunchIntentForPackage(name)?.let { yield(it) }
        }
        for (intent in choices) {
            try {
                start(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (_: SecurityException) {
                // Blocked; try the next one.
            } catch (_: ActivityNotFoundException) {
                // Nothing answers this one; try the next one.
            }
        }
        Toast.makeText(context, "No assistant available. Set one in Default apps.", Toast.LENGTH_LONG).show()
        return false
    }
}
