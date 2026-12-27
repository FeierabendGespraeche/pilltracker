package com.einnahme.tracker;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.service.notification.StatusBarNotification;

import org.json.JSONObject;

final class Alarms {
    static final String ACTION_TICK = "com.einnahme.tracker.TICK";
    static final String ACTION_REMIND = "com.einnahme.tracker.REMIND";
    static final String ACTION_TEST = "com.einnahme.tracker.TEST";
    static final String PREFS = "alarms";

    private Alarms() {}

    private static AlarmManager am(Context c) {
        return (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    }

    static boolean canExact(Context c) {
        return Build.VERSION.SDK_INT < 31 || am(c).canScheduleExactAlarms();
    }

    private static void setAt(Context c, long at, PendingIntent pi) {
        AlarmManager am = am(c);
        if (canExact(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
    }

    private static PendingIntent tickIntent(Context c, long at) {
        Intent i = new Intent(c, AlarmReceiver.class).setAction(ACTION_TICK).putExtra("at", at);
        return PendingIntent.getBroadcast(c, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Plans the next regular reminder and tidies up notifications for doses already handled. */
    static void rescheduleAll(Context c) {
        try {
            doReschedule(c);
            c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("error").apply();
        } catch (Throwable e) {
            noteError(c, e);
        }
    }

    /** Remembers a non-fatal problem so the settings screen can show it. */
    static void noteError(Context c, Throwable e) {
        try {
            c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("error", e.toString()).apply();
        } catch (Throwable ignored) {
        }
    }

    static String lastError(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("error", "");
    }

    private static void doReschedule(Context c) {
        JSONObject d = Store.read(c);
        long next = Schedule.nextAfter(d, System.currentTimeMillis());
        PendingIntent pi = tickIntent(c, next);
        if (next < 0) am(c).cancel(pi);
        else setAt(c, next, pi);
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong("next", Math.max(next, 0)).apply();
        cleanupNotifications(c, d);
    }

    static long nextPlanned(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("next", 0);
    }

    private static PendingIntent remindIntent(Context c, String medId, String slot, int attempt, int flags) {
        Intent i = new Intent(c, AlarmReceiver.class)
                .setAction(ACTION_REMIND)
                .setData(Uri.parse("einnahme://dose/" + Uri.encode(medId) + "/" + Uri.encode(slot)))
                .putExtra("med", medId)
                .putExtra("slot", slot)
                .putExtra("attempt", attempt);
        return PendingIntent.getBroadcast(c, 2, i, flags | PendingIntent.FLAG_IMMUTABLE);
    }

    static void scheduleRemind(Context c, String medId, String slot, int attempt, long at) {
        setAt(c, at, remindIntent(c, medId, slot, attempt, PendingIntent.FLAG_UPDATE_CURRENT));
    }

    static void cancelRemind(Context c, String medId, String slot) {
        PendingIntent pi = remindIntent(c, medId, slot, 0, PendingIntent.FLAG_NO_CREATE);
        if (pi != null) {
            am(c).cancel(pi);
            pi.cancel();
        }
    }

    static void scheduleTest(Context c) {
        Intent i = new Intent(c, AlarmReceiver.class).setAction(ACTION_TEST);
        PendingIntent pi = PendingIntent.getBroadcast(c, 4, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        setAt(c, System.currentTimeMillis() + 10_000L, pi);
    }

    /** Removes notifications for doses that were confirmed in the app or no longer exist. */
    static void cleanupNotifications(Context c, JSONObject d) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        StatusBarNotification[] active;
        try {
            active = nm.getActiveNotifications();
        } catch (RuntimeException e) {
            return;
        }
        for (StatusBarNotification sbn : active) {
            String tag = sbn.getTag();
            if (tag == null || !tag.startsWith(Notifier.TAG_PREFIX)) continue;
            String[] p = tag.split("\\|");
            if (p.length != 3) continue;
            JSONObject med = Store.findMed(d, p[1]);
            if (med == null || !Schedule.wantsReminder(med) || Store.isHandled(d, p[1], p[2])) {
                nm.cancel(tag, sbn.getId());
                cancelRemind(c, p[1], p[2]);
            }
        }
    }
}
