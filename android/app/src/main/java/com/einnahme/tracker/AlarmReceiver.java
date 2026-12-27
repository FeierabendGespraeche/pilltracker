package com.einnahme.tracker;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.json.JSONObject;

import java.util.List;

public class AlarmReceiver extends BroadcastReceiver {
    private static final long MAX_LATE = 6L * 3600_000L;

    @Override
    public void onReceive(Context c, Intent intent) {
        String action = intent.getAction();
        if (Alarms.ACTION_TICK.equals(action)) {
            onTick(c, intent.getLongExtra("at", -1));
        } else if (Alarms.ACTION_REMIND.equals(action)) {
            onRemind(c, intent.getStringExtra("med"), intent.getStringExtra("slot"), intent.getIntExtra("attempt", 0));
        } else if (Alarms.ACTION_TEST.equals(action)) {
            Notifier.showTest(c);
        }
    }

    private void onTick(Context c, long at) {
        JSONObject d = Store.read(c);
        JSONObject settings = Store.settings(d);
        long now = System.currentTimeMillis();
        // Normally only `at`. If the alarm came late (phone in deep sleep), also catch up on slots in between.
        long t = at;
        int guard = 0;
        while (t > 0 && t <= now && guard++ < 50) {
            if (now - t < MAX_LATE) {
                List<Schedule.Dose> doses = Schedule.dosesAt(d, t);
                for (Schedule.Dose dose : doses) {
                    String medId = dose.med.optString("id");
                    if (Store.isHandled(d, medId, dose.slot)) continue;
                    Notifier.showDose(c, dose.med, dose.slot, 0, settings);
                    scheduleFollowUp(c, settings, medId, dose.slot, 1, now);
                }
            }
            t = Schedule.nextAfter(d, t);
        }
        Alarms.rescheduleAll(c);
        MainActivity.refreshIfOpen();
    }

    private void onRemind(Context c, String medId, String slot, int attempt) {
        if (medId == null || slot == null) return;
        JSONObject d = Store.read(c);
        JSONObject med = Store.findMed(d, medId);
        if (!Schedule.wantsReminder(med) || Store.isHandled(d, medId, slot)) return;
        JSONObject settings = Store.settings(d);
        Notifier.showDose(c, med, slot, Math.max(1, attempt), settings);
        scheduleFollowUp(c, settings, medId, slot, attempt + 1, System.currentTimeMillis());
    }

    /** Re-notifies after the configured interval if the dose is still open. attempt = number of the next reminder. */
    static void scheduleFollowUp(Context c, JSONObject settings, String medId, String slot, int attempt, long now) {
        if (!settings.optBoolean("repeatEnabled", true)) return;
        int max = settings.optInt("maxRepeats", 3);
        if (attempt > max) return;
        int minutes = Math.max(1, settings.optInt("repeatMinutes", 15));
        Alarms.scheduleRemind(c, medId, slot, attempt, now + minutes * 60_000L);
    }
}
