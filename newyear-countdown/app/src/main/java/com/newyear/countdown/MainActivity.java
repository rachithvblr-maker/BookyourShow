package com.newyear.countdown;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Toast;

public class MainActivity extends Activity {
    static boolean visible;
    private ShowView show;
    private Sounds sounds;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        sounds = new Sounds(this);
        show = new ShowView(this, sounds);
        show.onAlarmTest = this::testClosedAlarm;
        setContentView(show);
        Alarms.channels(this);
        Alarms.schedule(this);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        boolean fromAlarm = getIntent().hasExtra(Alarms.EXTRA_TARGET);
        show.start(!fromAlarm && state == null, getIntent().getLongExtra(Alarms.EXTRA_TARGET, 0));
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent.hasExtra(Alarms.EXTRA_TARGET)) {
            show.start(false, intent.getLongExtra(Alarms.EXTRA_TARGET, 0));
        }
    }

    private void testClosedAlarm() {
        Alarms.schedule(this, System.currentTimeMillis() + Alarms.LEAD + 10_000);
        Toast.makeText(this, "Test: lock your phone now. It wakes in 10s, midnight 30s later.",
                Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        visible = true;
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.cancel(1);
        nm.cancel(2);
        show.resume();
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.systemBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        }
    }

    @Override
    protected void onPause() {
        visible = false;
        show.pause();
        sounds.pause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        sounds.release();
        super.onDestroy();
    }
}
