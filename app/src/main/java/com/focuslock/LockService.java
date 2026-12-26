package com.focuslock;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.telecom.TelecomManager;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Watches which app is in front using Usage access. It cannot read or control the screen. */
public class LockService extends Service {
    static final String GEMINI = "com.google.android.apps.bard";
    static final String GOOGLE = "com.google.android.googlequicksearchbox";

    /** Closed for the whole session, breaks included, so the lock cannot be switched off. */
    private static final Set<String> TAMPER = new HashSet<>(Arrays.asList(
            "com.android.settings", "com.android.vending", "com.sec.android.app.samsungapps",
            "com.google.android.packageinstaller", "com.android.packageinstaller",
            "com.samsung.android.packageinstaller", "com.samsung.android.lool",
            "com.samsung.accessibility"));

    /** Always usable: calls, emergencies, system bars. */
    private static final Set<String> SAFE = new HashSet<>(Arrays.asList(
            "android", "com.android.systemui", "com.android.phone", "com.android.server.telecom",
            "com.samsung.android.dialer", "com.samsung.android.incallui", "com.android.incallui",
            "com.google.android.dialer", "com.sec.android.app.safetyassurance",
            "com.google.android.apps.safetyhub", GEMINI));

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService net = Executors.newSingleThreadExecutor();
    /** Screens currently in front (more than one in split screen): "package/activity" to package. */
    private final Map<String, String> resumed = new HashMap<>();
    private String googleScreen = "";
    private long lastQuery, lastBlock, lastPoll, lastAlarm;

    static void ensureRunning(Context c) {
        try {
            c.startForegroundService(new Intent(c, LockService.class));
        } catch (RuntimeException ignored) {
            // Android refused a background start; the next alarm or app open retries.
        }
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long now = SystemClock.elapsedRealtime();
            if (now - lastPoll > 15000) {
                lastPoll = now;
                net.execute(() -> Remote.poll(getApplicationContext()));
            }
            if (now - lastAlarm > 10000) { lastAlarm = now; armAlarm(); }
            check();
            handler.postDelayed(this, 500);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        NotificationChannel ch = new NotificationChannel("lock", "FocusLock", NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
        Notification n = new Notification.Builder(this, "lock")
                .setSmallIcon(android.R.drawable.ic_lock_lock)
                .setContentTitle("FocusLock is running")
                .setOngoing(true).build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, n);
        handler.post(tick);
    }

    @Override public int onStartCommand(Intent i, int flags, int id) { return START_STICKY; }
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onDestroy() { handler.removeCallbacks(tick); net.shutdown(); super.onDestroy(); }

    /** Brings the lock back within about 30 seconds if the phone stops it. */
    private void armAlarm() {
        AlarmManager a = getSystemService(AlarmManager.class);
        PendingIntent p = PendingIntent.getBroadcast(this, 0, new Intent(this, Watchdog.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        long at = SystemClock.elapsedRealtime() + 30000;
        if (Build.VERSION.SDK_INT < 31 || a.canScheduleExactAlarms())
            a.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, p);
        else a.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, p);
    }

    private void readEvents() {
        long now = System.currentTimeMillis();
        // Look back an hour on the first read so an already open app is noticed.
        long from = lastQuery == 0 || lastQuery > now ? now - 3600000 : lastQuery - 2000;
        UsageEvents events = getSystemService(UsageStatsManager.class).queryEvents(from, now);
        lastQuery = now;
        if (events == null) return;
        UsageEvents.Event e = new UsageEvents.Event();
        while (events.hasNextEvent()) {
            events.getNextEvent(e);
            String pkg = e.getPackageName(), cls = String.valueOf(e.getClassName());
            int type = e.getEventType();
            if (type == UsageEvents.Event.ACTIVITY_RESUMED) {
                resumed.put(pkg + "/" + cls, pkg);
                if (GOOGLE.equals(pkg)) googleScreen = cls.toLowerCase();
            } else if (type == UsageEvents.Event.ACTIVITY_PAUSED || type == 23 /* stopped */) {
                resumed.remove(pkg + "/" + cls);
            }
        }
    }

    /** Do Not Disturb during study. Switched back off only if FocusLock switched it on. */
    private void quiet(boolean studying) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (!nm.isNotificationPolicyAccessGranted()) return;
        boolean ours = Store.p(this).getBoolean("dnd", false);
        if (studying) {
            if (nm.getCurrentInterruptionFilter() == NotificationManager.INTERRUPTION_FILTER_ALL) {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
                Store.p(this).edit().putBoolean("dnd", true).apply();
            }
        } else if (ours) {
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL);
            Store.p(this).edit().putBoolean("dnd", false).apply();
        }
    }

    private void check() {
        readEvents();
        Schedule.State st = Store.state(this);
        quiet(st.active && !st.onBreak);
        if (!st.active) return;
        for (String pkg : resumed.values()) {
            if (!blocked(pkg, st)) continue;
            long now = SystemClock.elapsedRealtime();
            if (now - lastBlock > 800) {
                lastBlock = now;
                startActivity(new Intent(this, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
            }
            return;
        }
    }

    private boolean blocked(String pkg, Schedule.State st) {
        if (pkg.equals(getPackageName())) return false;
        if (TAMPER.contains(pkg)) return true;
        if (st.onBreak || SAFE.contains(pkg) || pkg.equals(dialer()) || isKeyboard(pkg)) return false;
        if (isJunio(pkg)) return false; // UPI payments stay available
        boolean strict = Store.p(this).getBoolean("strict", true);
        // Gemini runs inside the Google app, so allow that but shut its search and feed screens.
        if (pkg.equals(GOOGLE)) {
            if (googleScreen.contains("robin") || googleScreen.contains("bard")) return false;
            return googleScreen.contains("searchactivity") || googleScreen.contains("googleapp");
        }
        return strict || Store.locked(this).contains(pkg);
    }

    private boolean isJunio(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString().toLowerCase().startsWith("junio");
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private String dialer() {
        TelecomManager t = getSystemService(TelecomManager.class);
        return t == null ? null : t.getDefaultDialerPackage();
    }

    private boolean isKeyboard(String pkg) {
        String ime = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        return ime != null && ime.startsWith(pkg + "/");
    }
}
