package com.einnahme.tracker;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;

/** Entry point. Opens the app, or shows the error text if the last start crashed. */
public class LaunchActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        File f = App.crashFile(this);
        String crash = f.exists() ? read(f) : null;
        if (crash == null) {
            openApp();
            return;
        }
        showCrash(crash);
    }

    private void openApp() {
        startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
        finish();
        overridePendingTransition(0, 0);
    }

    private void showCrash(final String crash) {
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad * 3, pad, pad * 2);
        box.setBackgroundColor(Color.WHITE);

        TextView head = new TextView(this);
        head.setTextColor(Color.BLACK);
        head.setTextSize(18);
        head.setText("Pill Tracker ist beim letzten Start abgestürzt.\n\nBitte tippe auf „Fehlertext teilen“ oder mach einen Screenshot und schick ihn an Claude.");
        box.addView(head);

        Button share = new Button(this);
        share.setText("Fehlertext teilen");
        share.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, crash);
                startActivity(Intent.createChooser(i, "Fehlertext teilen"));
            }
        });
        box.addView(share);

        Button retry = new Button(this);
        retry.setText("Nochmal starten");
        retry.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                App.crashFile(LaunchActivity.this).delete();
                openApp();
            }
        });
        box.addView(retry);

        TextView trace = new TextView(this);
        trace.setTextColor(Color.DKGRAY);
        trace.setTextSize(11);
        trace.setTypeface(Typeface.MONOSPACE);
        trace.setTextIsSelectable(true);
        trace.setText(crash);
        trace.setPadding(0, pad, 0, 0);
        box.addView(trace);

        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        setContentView(sv);
    }

    private static String read(File f) {
        try {
            FileInputStream in = new FileInputStream(f);
            byte[] b = new byte[(int) Math.min(f.length(), 64 * 1024)];
            int n = in.read(b);
            in.close();
            return n > 0 ? new String(b, 0, n, StandardCharsets.UTF_8) : null;
        } catch (Exception e) {
            return null;
        }
    }
}
