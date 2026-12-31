package com.newyear.countdown;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.net.Uri;

/** Wakes the phone for midnight even when the app is closed. */
final class Alarms {
    static final String EARLY = "early";
    static final String MIDNIGHT = "midnight";
    static final String EXTRA_TARGET = "target";
    static final String CH_EARLY = "final_countdown";
    static final String CH_MIDNIGHT = "midnight";
    static final long LEAD = 30_000;

    private Alarms() {}

    static void channels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel early = new NotificationChannel(CH_EARLY, "Final countdown",
                NotificationManager.IMPORTANCE_HIGH);
        early.setSound(null, null);
        nm.createNotificationChannel(early);
        NotificationChannel mid = new NotificationChannel(CH_MIDNIGHT, "Midnight celebration",
                NotificationManager.IMPORTANCE_HIGH);
        mid.setSound(Uri.parse("android.resource://" + c.getPackageName() + "/" + R.raw.midnight),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        mid.enableVibration(true);
        mid.setVibrationPattern(new long[]{0, 500, 150, 500, 150, 900});
        nm.createNotificationChannel(mid);
    }

    static void schedule(Context c) {
        long now = System.currentTimeMillis();
        // A little slack, so the alarm that just fired is not set again.
        schedule(c, NewYear.next(now + 5_000));
    }

    static void schedule(Context c, long target) {
        set(c, EARLY, 1, target - LEAD, target);
        set(c, MIDNIGHT, 2, target, target);
    }

    private static void set(Context c, String action, int code, long at, long target) {
        if (at <= System.currentTimeMillis()) return;
        AlarmManager am = c.getSystemService(AlarmManager.class);
        Intent i = new Intent(c, AlarmReceiver.class).setAction(action).putExtra(EXTRA_TARGET, target);
        PendingIntent pi = PendingIntent.getBroadcast(c, code, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent show = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, show), pi);
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }
}
