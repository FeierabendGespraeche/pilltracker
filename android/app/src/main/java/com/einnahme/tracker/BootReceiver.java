package com.einnahme.tracker;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Alarms are lost on reboot and must follow time-zone or clock changes. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        Notifier.ensureChannel(c);
        Alarms.rescheduleAll(c);
    }
}
