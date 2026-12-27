package com.doomsday.launcher.incursion

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings

const val EXTRA_TARGET = "target"
const val WARNING_MILLIS = 2 * 60 * 1000L
private const val CHANNEL = "incursion"
const val NOTE_ID = 616

/** Wakes the phone two minutes before the collision. */
object IncursionAlarm {
    private fun pending(context: Context, target: Long) = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, IncursionReceiver::class.java).putExtra(EXTRA_TARGET, target),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /** Returns false when Android refuses exact alarms. */
    fun schedule(context: Context, target: Long): Boolean {
        val manager = context.getSystemService(AlarmManager::class.java)
        manager.cancel(pending(context, target))
        if (target <= System.currentTimeMillis()) return false
        val wake = (target - WARNING_MILLIS).coerceAtLeast(System.currentTimeMillis() + 500L)
        val show = PendingIntent.getActivity(
            context, 1, Intent(context, IncursionActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return runCatching {
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(wake, show), pending(context, target))
        }.isSuccess
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(pending(context, 0L))
    }

    /** After a restart or an update, alarms have to be set again. */
    fun restore(context: Context) {
        var target = IncursionClock.load(context)
        if (target <= 0L) return
        if (target <= System.currentTimeMillis()) {
            if (!IncursionClock.daily) return
            target = IncursionClock.nextDay(target)
        }
        schedule(context, target)
    }
}

class IncursionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            IncursionAlarm.restore(context)
            return
        }
        val target = intent.getLongExtra(EXTRA_TARGET, 0L)
        if (target <= 0L) return
        IncursionClock.load(context)
        alert(context, target)
        if (IncursionClock.daily) IncursionAlarm.schedule(context, IncursionClock.nextDay(target))
    }

    private fun alert(context: Context, target: Long) {
        val open = Intent(context, IncursionAlertActivity::class.java)
            .putExtra(EXTRA_TARGET, target)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val full = PendingIntent.getActivity(
            context, 2, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notes = context.getSystemService(NotificationManager::class.java)
        notes.createNotificationChannel(
            NotificationChannel(CHANNEL, "Incursion alert", NotificationManager.IMPORTANCE_HIGH)
                .apply { setSound(null, null) }
        )
        val note = Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Incursion alert")
            .setContentText("Two worlds are about to collide")
            .setCategory(Notification.CATEGORY_ALARM)
            .setContentIntent(full)
            .setFullScreenIntent(full, true)
            .setTimeoutAfter(WARNING_MILLIS + 60_000L)
            .build()
        runCatching { notes.notify(NOTE_ID, note) }
        // With "show over other apps" allowed, open straight away even while the phone is in use.
        if (Settings.canDrawOverlays(context)) runCatching { context.startActivity(open) }
    }
}
