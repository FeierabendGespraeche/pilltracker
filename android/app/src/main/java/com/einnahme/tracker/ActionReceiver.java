package com.einnahme.tracker;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.json.JSONObject;

/** Handles the buttons in a reminder notification. */
public class ActionReceiver extends BroadcastReceiver {
    static final String ACTION_TAKEN = "com.einnahme.tracker.TAKEN";
    static final String ACTION_SNOOZE = "com.einnahme.tracker.SNOOZE";
    static final String ACTION_SKIP = "com.einnahme.tracker.SKIP";

    @Override
    public void onReceive(Context c, Intent intent) {
        String medId = intent.getStringExtra("med");
        String slot = intent.getStringExtra("slot");
        String action = intent.getAction();
        if (medId == null || slot == null || action == null) return;
        handle(c, action, medId, slot);
    }

    /** Records the answer to a reminder; used by the notification buttons and the full-screen reminder. */
    static void handle(Context c, String action, String medId, String slot) {
        Notifier.cancel(c, medId, slot);
        Alarms.cancelRemind(c, medId, slot);

        if (ACTION_TAKEN.equals(action)) {
            Store.addLog(c, medId, slot, "taken", System.currentTimeMillis(), "notification");
        } else if (ACTION_SKIP.equals(action)) {
            Store.addLog(c, medId, slot, "skipped", System.currentTimeMillis(), "notification");
        } else if (ACTION_SNOOZE.equals(action)) {
            JSONObject settings = Store.settings(Store.read(c));
            int minutes = Math.max(5, settings.optInt("snoozeMinutes", 15));
            Alarms.scheduleRemind(c, medId, slot, 0, System.currentTimeMillis() + minutes * 60_000L);
        }
        MainActivity.refreshIfOpen();
    }
}
