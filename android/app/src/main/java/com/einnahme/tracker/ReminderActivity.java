package com.einnahme.tracker;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.ArrayList;

/**
 * Full-screen reminder for the easy view: medication name in large letters and two buttons that fill the rest of the
 * screen. Shown over the lock screen when a reminder fires; several reminders at once are shown one after another.
 */
public class ReminderActivity extends Activity {
    private final ArrayList<String[]> queue = new ArrayList<>();
    private String[] current;
    private Voice voice;
    private JSONObject settings;
    private LinearLayout root;

    static PendingIntent intent(Context c, String medId, String slot) {
        Intent i = new Intent(c, ReminderActivity.class)
                .setData(Uri.parse("einnahme://remind/" + Uri.encode(medId) + "/" + Uri.encode(slot)))
                .putExtra("med", medId)
                .putExtra("slot", slot)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(c, 5, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(Color.WHITE);
        getWindow().setNavigationBarColor(Color.WHITE);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        root.setFitsSystemWindows(true);
        root.setPadding(dp(20), dp(20), dp(20), dp(20));
        setContentView(root);
        settings = Store.settings(Store.read(this));
        if (settings.optBoolean("simpleMode", false) && settings.optBoolean("speak", true)) voice = new Voice(this);
        enqueue(getIntent());
        showNext();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        enqueue(intent);
        if (current == null) showNext();
    }

    @Override
    protected void onDestroy() {
        if (voice != null) voice.shutdown();
        super.onDestroy();
    }

    private void enqueue(Intent i) {
        if (i == null) return;
        String med = i.getStringExtra("med"), slot = i.getStringExtra("slot");
        if (med == null || slot == null) return;
        if (current != null && med.equals(current[0]) && slot.equals(current[1])) return;
        for (String[] q : queue) if (q[0].equals(med) && q[1].equals(slot)) return;
        queue.add(new String[]{med, slot});
    }

    private void showNext() {
        current = null;
        JSONObject d = Store.read(this);
        settings = Store.settings(d);
        while (!queue.isEmpty()) {
            String[] next = queue.remove(0);
            JSONObject med = Store.findMed(d, next[0]);
            if (med == null || Store.isHandled(d, next[0], next[1])) continue;
            current = next;
            showDose(med, next[1]);
            return;
        }
        finish();
    }

    private String t(String key, String... vars) {
        return I18n.t(this, settings, key, vars);
    }

    private void showDose(JSONObject med, String slot) {
        root.removeAllViews();
        String time = slot.length() >= 16 ? slot.substring(11, 16) : "";

        TextView title = text(t("n_default"), 24, Color.parseColor("#4F5B69"), false);
        root.addView(title);

        TextView when = text(time, 34, Color.parseColor("#17202B"), true);
        when.setPadding(0, dp(6), 0, dp(10));
        root.addView(when);

        View dot = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(colorOf(med));
        g.setStroke(dp(2), Color.parseColor("#9AA3AE"));
        dot.setBackground(g);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(dp(64), dp(64));
        dl.gravity = Gravity.CENTER_HORIZONTAL;
        dl.bottomMargin = dp(10);
        root.addView(dot, dl);

        TextView name = text(med.optString("name"), 44, Color.parseColor("#17202B"), true);
        name.setMaxLines(3);
        name.setAutoSizeTextTypeUniformWithConfiguration(26, 46, 2, TypedValue.COMPLEX_UNIT_SP);
        root.addView(name, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(130)));

        StringBuilder detail = new StringBuilder();
        String dose = med.optString("dose", "").trim(), note = med.optString("note", "").trim();
        if (!dose.isEmpty()) detail.append(dose);
        if (!note.isEmpty()) detail.append(detail.length() > 0 ? "\n" : "").append(note);
        if (detail.length() > 0) root.addView(text(detail.toString(), 28, Color.parseColor("#333B45"), false));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.VERTICAL);
        buttons.setPadding(0, dp(16), 0, 0);
        root.addView(buttons, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final String medId = med.optString("id");
        final String medName = med.optString("name");
        Button taken = bigButton("✓  " + t("n_taken"), Color.parseColor("#1E7B3A"), Color.WHITE, 40);
        taken.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                act(ActionReceiver.ACTION_TAKEN, medId, slot, t("fs_done"));
            }
        });
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 3f);
        tl.bottomMargin = dp(14);
        buttons.addView(taken, tl);

        final int snooze = Math.max(5, settings.optInt("snoozeMinutes", 15));
        Button later = bigButton(t("n_later", "n", String.valueOf(snooze)), Color.parseColor("#DDE3EA"), Color.parseColor("#17202B"), 32);
        later.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                act(ActionReceiver.ACTION_SNOOZE, medId, slot, t("fs_later_done", "n", String.valueOf(snooze)));
            }
        });
        buttons.addView(later, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 2f));

        if (voice != null) {
            String say = t("fs_say", "name", medName) + (dose.isEmpty() ? "" : ". " + dose) + (note.isEmpty() ? "" : ". " + note);
            voice.speak(say, I18n.lang(this, settings), null);
        }
    }

    private void act(String action, String medId, String slot, String message) {
        if (voice != null) voice.stop();
        ActionReceiver.handle(this, action, medId, slot);
        root.removeAllViews();
        boolean ok = ActionReceiver.ACTION_TAKEN.equals(action);
        View spacer = new View(this);
        root.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1f));
        TextView mark = text(ok ? "✓" : "⏰", ok ? 140 : 110, Color.parseColor(ok ? "#1E7B3A" : "#2350C8"), true);
        root.addView(mark);
        TextView msg = text(message, 34, Color.parseColor("#17202B"), true);
        root.addView(msg);
        View spacer2 = new View(this);
        root.addView(spacer2, new LinearLayout.LayoutParams(1, 0, 1f));
        current = null;
        final Runnable next = new Runnable() {
            @Override
            public void run() {
                if (!isFinishing()) showNext();
            }
        };
        if (voice != null) {
            voice.speak(message, I18n.lang(this, settings), new Runnable() {
                @Override
                public void run() {
                    root.postDelayed(next, 400);
                }
            });
        } else {
            root.postDelayed(next, 1800);
        }
    }

    private int colorOf(JSONObject med) {
        try {
            return Color.parseColor(med.optString("color", "#2350C8"));
        } catch (IllegalArgumentException e) {
            return Color.parseColor("#2350C8");
        }
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTextColor(color);
        v.setGravity(Gravity.CENTER);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    private Button bigButton(String label, int bg, int fg, int sp) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(fg);
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg);
        g.setCornerRadius(dp(28));
        b.setBackground(g);
        b.setStateListAnimator(null);
        b.setContentDescription(label);
        return b;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
