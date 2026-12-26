package com.focuslock;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Restarts the lock after a reboot, an update, or if the phone stopped it. */
public class Watchdog extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { LockService.ensureRunning(c); }
}
