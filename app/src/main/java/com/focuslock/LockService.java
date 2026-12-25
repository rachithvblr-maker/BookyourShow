package com.focuslock;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.telecom.TelecomManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LockService extends AccessibilityService {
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
    private String googleScreen = "";
    private long lastBlock;

    private final ExecutorService net = Executors.newSingleThreadExecutor();
    private final Runnable listen = new Runnable() {
        @Override public void run() {
            net.execute(() -> Remote.poll(getApplicationContext()));
            handler.postDelayed(this, 15000);
        }
    };

    private final Runnable tick = new Runnable() {
        @Override public void run() { check(); handler.postDelayed(this, 1000); }
    };

    @Override protected void onServiceConnected() { handler.removeCallbacks(tick); handler.post(tick);
        handler.removeCallbacks(listen); handler.post(listen); }
    @Override public void onInterrupt() { }
    @Override public void onDestroy() { handler.removeCallbacks(tick); handler.removeCallbacks(listen); net.shutdown(); super.onDestroy(); }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && e.getPackageName() != null && GOOGLE.contentEquals(e.getPackageName())
                && e.getClassName() != null) {
            String n = e.getClassName().toString();
            if (n.startsWith("com.google.")) googleScreen = n.toLowerCase();
        }
        check();
    }

    private void check() {
        Schedule.State st = Store.state(this);
        if (!st.active) return;
        List<AccessibilityWindowInfo> windows = getWindows();
        for (AccessibilityWindowInfo w : windows) {
            if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION || w.isInPictureInPictureMode()) continue;
            if (blockIfNeeded(w.getRoot(), st)) return;
        }
        blockIfNeeded(getRootInActiveWindow(), st);
    }

    private boolean blockIfNeeded(AccessibilityNodeInfo root, Schedule.State st) {
        if (root == null || root.getPackageName() == null) return false;
        String pkg = root.getPackageName().toString();
        if (!blocked(pkg, st)) return false;
        long now = System.currentTimeMillis();
        if (now - lastBlock > 800) {
            lastBlock = now;
            performGlobalAction(GLOBAL_ACTION_HOME);
            startActivity(new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        }
        return true;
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
