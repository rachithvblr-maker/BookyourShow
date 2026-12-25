package com.focuslock;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private LinearLayout root;
    private TextView title, clock;
    private Boolean showingTimer;

    private final Runnable tick = new Runnable() {
        @Override public void run() { refresh(); handler.postDelayed(this, 500); }
    };

    @Override protected void onResume() { super.onResume(); showingTimer = null; handler.post(tick); }
    @Override protected void onPause() { super.onPause(); handler.removeCallbacks(tick); }
    @Override public void onBackPressed() { if (!Store.state(this).active) super.onBackPressed(); }

    private void refresh() {
        Schedule.State st = Store.state(this);
        if (showingTimer == null || showingTimer != st.active) {
            showingTimer = st.active;
            if (st.active) buildTimer(); else buildSetup();
        }
        if (st.active) {
            long s = (st.leftMs + 999) / 1000;
            clock.setText(String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60));
            title.setText(st.onBreak ? "Break: apps are open" : "Study session " + st.session + ": stay with it");
        }
    }

    private void page() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int d = (int) (24 * getResources().getDisplayMetrics().density);
        root.setPadding(d, d * 2, d, d);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.BLACK);
        scroll.addView(root);
        setContentView(scroll);
    }

    private TextView text(String s, int size) {
        TextView v = new TextView(this);
        v.setText(s); v.setTextSize(size); v.setTextColor(Color.WHITE);
        v.setPadding(0, 16, 0, 16);
        root.addView(v);
        return v;
    }

    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s); b.setAllCaps(false); b.setOnClickListener(l);
        root.addView(b);
        return b;
    }

    private void buildTimer() {
        page();
        title = text("", 20);
        clock = text("", 56);
        clock.setGravity(Gravity.CENTER);
        button("Open Gemini", v -> {
            Intent i = getPackageManager().getLaunchIntentForPackage(LockService.GEMINI);
            if (i != null) startActivity(i); else toast("Gemini app is not installed");
        });
        button("Open Junio (UPI)", v -> openJunio());
        if (!Store.p(this).getBoolean("strict", true))
            button("Add more apps to lock", v -> chooseApps());
        button("Phone", v -> startActivity(new Intent(Intent.ACTION_DIAL)));
        text(Remote.paired(this) ? "Only your parents can unlock." : "The timer cannot be stopped or changed.", 14);
    }

    private EditText number(String label, String key, int def) {
        text(label, 16);
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setTextColor(Color.WHITE);
        e.setText(String.valueOf(Store.p(this).getInt(key, def)));
        root.addView(e);
        return e;
    }

    private void buildSetup() {
        page();
        text("FocusLock", 32);
        if (!serviceOn()) {
            text("Step 1: turn on FocusLock under Accessibility, Installed apps.", 16);
            button("Open Accessibility settings", v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        }
        EditText study = number("Study minutes (1 to 240)", "study", 120);
        EditText brk = number("Break minutes (1 to 60)", "brk", 20);
        EditText sessions = number("Number of study sessions (1 to 8)", "sessions", 2);
        CheckBox strict = new CheckBox(this);
        strict.setText("Strict: lock everything except Gemini and calls");
        strict.setTextColor(Color.WHITE);
        strict.setChecked(Store.p(this).getBoolean("strict", true));
        root.addView(strict);
        button("Add more apps to lock", v -> { strict.setChecked(false); Store.p(this).edit().putBoolean("strict", false).apply(); chooseApps(); });
        if (Remote.paired(this)) text("Parent phone paired.", 16);
        else button("Pair with parent phone", v -> pair());
        button("Start lock", v -> {
            int s = read(study), b = read(brk), n = read(sessions);
            if (!serviceOn()) { toast("Turn on the Accessibility service first"); return; }
            if (s < 1 || s > 240 || b < 1 || b > 60 || n < 1 || n > 8) { toast("Check the numbers"); return; }
            long end = System.currentTimeMillis() + Schedule.totalMs(s, b, n);
            new AlertDialog.Builder(this)
                    .setTitle("Lock until " + android.text.format.DateFormat.getTimeFormat(this).format(new Date(end)) + "?")
                    .setMessage("You will not be able to stop or change this.")
                    .setPositiveButton("Lock", (d, w) -> { Store.start(this, s, b, n, strict.isChecked()); refresh(); })
                    .setNegativeButton("Cancel", null).show();
        });
    }

    private void openJunio() {
        PackageManager pm = getPackageManager();
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo r : pm.queryIntentActivities(q, 0)) {
            if (!r.loadLabel(pm).toString().toLowerCase().startsWith("junio")) continue;
            Intent i = pm.getLaunchIntentForPackage(r.activityInfo.packageName);
            if (i != null) { startActivity(i); return; }
        }
        toast("Junio app is not installed");
    }

    private void pair() {
        try {
            getPackageManager().getPackageInfo("com.focuskey", 0);
            toast("Remove Parent Key from this phone. It belongs on your parents' phone.");
            return;
        } catch (PackageManager.NameNotFoundException expected) { }
        EditText code = new EditText(this);
        code.setHint("10 letter code from Parent Key");
        new AlertDialog.Builder(this).setTitle("Pair with parent phone")
                .setMessage("Ask your parent to tap Send pairing key first. Pairing cannot be undone from this app.")
                .setView(code)
                .setPositiveButton("Pair", (d, w) -> {
                    String c = code.getText().toString().trim().toLowerCase();
                    if (!c.matches("[a-z0-9]{10}")) { toast("The code has 10 characters"); return; }
                    new Thread(() -> {
                        boolean ok = Remote.pair(getApplicationContext(), c);
                        runOnUiThread(() -> { toast(ok ? "Paired" : "Pairing failed. Check the code and internet."); showingTimer = null; });
                    }).start();
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void chooseApps() {
        PackageManager pm = getPackageManager();
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = pm.queryIntentActivities(q, 0);
        apps.sort((a, b) -> a.loadLabel(pm).toString().compareToIgnoreCase(b.loadLabel(pm).toString()));
        Set<String> locked = Store.locked(this);
        List<String> names = new ArrayList<>(), pkgs = new ArrayList<>();
        for (ResolveInfo r : apps) {
            String p = r.activityInfo.packageName;
            if (p.equals(getPackageName()) || p.equals(LockService.GEMINI) || pkgs.contains(p)) continue;
            pkgs.add(p);
            names.add(r.loadLabel(pm).toString());
        }
        boolean[] on = new boolean[pkgs.size()];
        for (int i = 0; i < on.length; i++) on[i] = locked.contains(pkgs.get(i));
        new AlertDialog.Builder(this).setTitle("Apps to lock")
                .setMultiChoiceItems(names.toArray(new String[0]), on, (d, i, c) -> {
                    if (c) locked.add(pkgs.get(i)); else locked.remove(pkgs.get(i));
                })
                .setPositiveButton("Save", (d, w) -> {
                    // While a timer runs, apps can only be added, never removed.
                    if (Store.state(this).active) locked.addAll(Store.locked(this));
                    Store.p(this).edit().putStringSet("locked", locked).apply();
                })
                .setNegativeButton("Cancel", null).show();
    }

    private boolean serviceOn() {
        String on = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        ComponentName me = new ComponentName(this, LockService.class);
        return on != null && (on.contains(me.flattenToString()) || on.contains(me.flattenToShortString()));
    }

    private static int read(EditText e) {
        try { return Integer.parseInt(e.getText().toString().trim()); } catch (NumberFormatException x) { return -1; }
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
