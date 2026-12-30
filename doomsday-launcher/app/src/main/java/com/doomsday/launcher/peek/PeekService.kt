package com.doomsday.launcher.peek

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class Peek(
    val key: String,
    val app: String,
    val title: String,
    val text: String,
    val time: Long,
    val clearable: Boolean,
    val open: PendingIntent?,
    val pkg: String
)

/** The notifications currently showing. Kept in memory only; nothing is stored or sent anywhere. */
object PeekStore {
    var items by mutableStateOf<List<Peek>>(emptyList())
    var service: PeekService? = null
    /** Apps with something waiting, for the glow on their icons. */
    var packages by mutableStateOf<Set<String>>(emptySet())

    fun allowed(context: Context): Boolean {
        val own = ComponentName(context, PeekService::class.java)
        return Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            .orEmpty().split(':').any { ComponentName.unflattenFromString(it) == own }
    }

    fun dismiss(key: String) {
        runCatching { service?.cancelNotification(key) }
    }
}

class PeekService : NotificationListenerService() {
    override fun onListenerConnected() {
        PeekStore.service = this
        refresh()
    }

    override fun onListenerDisconnected() {
        PeekStore.service = null
        PeekStore.items = emptyList()
        PeekStore.packages = emptySet()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = refresh()

    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refresh()

    private fun refresh() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        PeekStore.items = active.mapNotNull(::read).sortedByDescending { it.time }.take(40)
        PeekStore.packages = active.filter { it.isClearable }.map { it.packageName }.toSet()
    }

    private fun read(sbn: StatusBarNotification): Peek? {
        val note = sbn.notification
        // Group headers only repeat what their children say.
        if (note.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
        val extras = note.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return null
        val app = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
        }.getOrDefault(sbn.packageName)
        return Peek(sbn.key, app, title, text, sbn.postTime, sbn.isClearable, note.contentIntent, sbn.packageName)
    }
}
