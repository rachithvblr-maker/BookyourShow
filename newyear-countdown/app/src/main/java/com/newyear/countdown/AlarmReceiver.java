package com.newyear.countdown;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        boolean midnight = Alarms.MIDNIGHT.equals(intent.getAction());
        long target = intent.getLongExtra(Alarms.EXTRA_TARGET, 0);
        // The open app plays its own show.
        if (!MainActivity.visible) {
            Alarms.channels(c);
            Intent open = new Intent(c, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra(Alarms.EXTRA_TARGET, target);
            PendingIntent pi = PendingIntent.getActivity(c, midnight ? 11 : 10, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification n = new Notification.Builder(c, midnight ? Alarms.CH_MIDNIGHT : Alarms.CH_EARLY)
                    .setSmallIcon(R.drawable.ic_fg)
                    .setContentTitle(midnight ? "HAPPY NEW YEAR " + NewYear.year(NewYear.isNewYearsDay(target)
                            ? target : NewYear.next(target)) + "!"
                            : "Final countdown!")
                    .setContentText("Tap for the celebration")
                    .setCategory(Notification.CATEGORY_ALARM)
                    .setContentIntent(pi)
                    .setFullScreenIntent(pi, true)
                    .setAutoCancel(true)
                    .build();
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            if (midnight) nm.cancel(1);
            nm.notify(midnight ? 2 : 1, n);
        }
        if (midnight) Alarms.schedule(c);
    }
}
