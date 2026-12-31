package com.einnahme.tracker;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.Icon;
import android.net.Uri;

import org.json.JSONObject;

final class Notifier {
    static final String CHANNEL = "reminders";
    static final String TAG_PREFIX = "dose|";
    static final int ID = 1;

    private Notifier() {}

    static void ensureChannel(Context c) {
        // Re-creating an existing channel only updates its name and description (e.g. after a language change).
        JSONObject settings = Store.settings(Store.read(c));
        NotificationChannel ch = new NotificationChannel(CHANNEL, I18n.t(c, settings, "n_channel"), NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription(I18n.t(c, settings, "n_channel_desc"));
        ch.enableVibration(true);
        ch.setShowBadge(true);
        nm(c).createNotificationChannel(ch);
    }

    private static NotificationManager nm(Context c) {
        return (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    static String tag(String medId, String slot) {
        return TAG_PREFIX + medId + "|" + slot;
    }

    static PendingIntent openApp(Context c) {
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent action(Context c, String action, String medId, String slot) {
        Intent i = new Intent(c, ActionReceiver.class)
                .setAction(action)
                .setData(Uri.parse("einnahme://act/" + Uri.encode(medId) + "/" + Uri.encode(slot)))
                .putExtra("med", medId)
                .putExtra("slot", slot);
        return PendingIntent.getBroadcast(c, 3, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static int color(JSONObject med) {
        try {
            int c = Color.parseColor(med.optString("color", "#2350C8"));
            // very light colours (white, cream) would make the action buttons unreadable: darken them
            double lum = (0.2126 * Color.red(c) + 0.7152 * Color.green(c) + 0.0722 * Color.blue(c)) / 255.0;
            if (lum > 0.75) {
                c = Color.rgb((int) (Color.red(c) * 0.5), (int) (Color.green(c) * 0.5), (int) (Color.blue(c) * 0.5));
            }
            return c;
        } catch (IllegalArgumentException e) {
            return Color.parseColor("#2350C8");
        }
    }

    static void showDose(Context c, JSONObject med, String slot, int attempt, JSONObject settings) {
        ensureChannel(c);
        String medId = med.optString("id");
        String time = slot.length() >= 16 ? slot.substring(11, 16) : "";
        StringBuilder text = new StringBuilder();
        String dose = med.optString("dose", "").trim();
        String note = med.optString("note", "").trim();
        if (!dose.isEmpty()) text.append(dose);
        if (!note.isEmpty()) text.append(text.length() > 0 ? ", " : "").append(note);
        if (text.length() == 0) text.append(I18n.t(c, settings, "n_default"));
        String sub = I18n.t(c, settings, attempt > 0 ? "n_reminder" : "n_planned", "time", time);

        int snooze = Math.max(5, settings.optInt("snoozeMinutes", 15));
        Icon icon = Icon.createWithResource(c, R.drawable.ic_stat_pill);
        // Easy view: the reminder opens as a full-screen page with two large buttons (also over the lock screen).
        boolean easy = settings.optBoolean("simpleMode", false);
        boolean fullScreen = easy && settings.optBoolean("fullScreen", true);
        PendingIntent big = easy ? ReminderActivity.intent(c, medId, slot) : null;
        Notification.Builder b = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_pill)
                .setColor(color(med))
                .setContentTitle(med.optString("name", "Pill Tracker"))
                .setContentText(text.toString())
                .setSubText(sub)
                .setWhen(Schedule.slotEpoch(slot))
                .setShowWhen(true)
                .setCategory(fullScreen ? Notification.CATEGORY_ALARM : Notification.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setOnlyAlertOnce(false)
                .setContentIntent(big != null ? big : openApp(c))
                .addAction(new Notification.Action.Builder(icon, I18n.t(c, settings, "n_taken"), action(c, ActionReceiver.ACTION_TAKEN, medId, slot)).build())
                .addAction(new Notification.Action.Builder(icon, I18n.t(c, settings, "n_later", "n", String.valueOf(snooze)), action(c, ActionReceiver.ACTION_SNOOZE, medId, slot)).build());
        if (!easy) {
            b.addAction(new Notification.Action.Builder(icon, I18n.t(c, settings, "n_skip"), action(c, ActionReceiver.ACTION_SKIP, medId, slot)).build());
        }
        if (fullScreen) b.setFullScreenIntent(big, true);
        Notification n = b.build();
        try {
            nm(c).notify(tag(medId, slot), ID, n);
        } catch (SecurityException ignored) {
            // notifications not permitted
        }
    }

    static void cancel(Context c, String medId, String slot) {
        nm(c).cancel(tag(medId, slot), ID);
    }

    static void showTest(Context c) {
        ensureChannel(c);
        JSONObject settings = Store.settings(Store.read(c));
        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_pill)
                .setColor(Color.parseColor("#2350C8"))
                .setContentTitle(I18n.t(c, settings, "n_test_title"))
                .setContentText(I18n.t(c, settings, "n_test_body"))
                .setCategory(Notification.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(openApp(c))
                .build();
        try {
            nm(c).notify("test", 2, n);
        } catch (SecurityException ignored) {
        }
    }
}
