package com.focuslock;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.provider.Settings;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

final class Store {
    static SharedPreferences p(Context c) { return c.getSharedPreferences("focus", Context.MODE_PRIVATE); }

    static Set<String> locked(Context c) {
        return new HashSet<>(p(c).getStringSet("locked", new HashSet<>(Arrays.asList(
                "com.google.android.youtube", "com.instagram.android"))));
    }

    private static int boot(Context c) {
        return Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, 0);
    }

    static void start(Context c, int study, int brk, int sessions, boolean strict) {
        p(c).edit().putInt("study", study).putInt("brk", brk).putInt("sessions", sessions)
                .putBoolean("strict", strict).putBoolean("running", true)
                .putInt("boot", boot(c))
                .putLong("startUp", SystemClock.elapsedRealtime())
                .putLong("startWall", System.currentTimeMillis()).commit();
    }

    /** Uses the uptime clock, so changing the phone's time does nothing. Wall clock only after a restart. */
    static Schedule.State state(Context c) {
        SharedPreferences s = p(c);
        if (!s.getBoolean("running", false)) return new Schedule.State(false, false, 0, 0);
        long elapsed = boot(c) == s.getInt("boot", 0)
                ? SystemClock.elapsedRealtime() - s.getLong("startUp", 0)
                : System.currentTimeMillis() - s.getLong("startWall", 0);
        Schedule.State st = Schedule.at(Math.max(0, elapsed),
                s.getInt("study", 0), s.getInt("brk", 0), s.getInt("sessions", 0));
        if (!st.active) s.edit().putBoolean("running", false).apply();
        return st;
    }
}
