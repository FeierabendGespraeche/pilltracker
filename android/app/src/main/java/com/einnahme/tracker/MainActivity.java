package com.einnahme.tracker;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.KeyguardManager;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Insets;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private static final int REQ_EXPORT = 10;
    private static final int REQ_IMPORT = 11;
    private static final int REQ_AUTH = 12;
    private static final int REQ_SPEECH = 13;
    private static WeakReference<MainActivity> current = new WeakReference<MainActivity>(null);

    private WebView web;
    private FrameLayout root;
    private String pendingExport;
    private String pendingAuth;
    private String pendingSpeech;
    private Voice voice;
    private int insetTop, insetBottom;
    private float density = 1f;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        current = new WeakReference<MainActivity>(this);
        try {
            Notifier.ensureChannel(this);
        } catch (Throwable e) {
            Alarms.noteError(this, e);
        }
        density = getResources().getDisplayMetrics().density;

        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int paper = night ? Color.parseColor("#11151A") : Color.parseColor("#EEF1F4");
        try {
            setupWindow(night);
        } catch (Throwable e) {
            Alarms.noteError(this, e);
        }

        root = new FrameLayout(this);
        root.setBackgroundColor(paper);
        web = new WebView(this);
        web.setBackgroundColor(paper);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(false);
        s.setSupportZoom(false);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return true; // the app never navigates away
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                pushInsets();
            }
        });
        root.addView(web, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                return applyInsets(v, in);
            }
        });
        setContentView(root);
        web.loadUrl("file:///android_asset/index.html");

        try {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
            }
        } catch (Throwable e) {
            Alarms.noteError(this, e);
        }
        Alarms.rescheduleAll(this);
    }

    @SuppressWarnings("deprecation")
    private void setupWindow(boolean night) {
        Window w = getWindow();
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
            WindowInsetsController ctl = w.getInsetsController();
            if (ctl != null) {
                int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                ctl.setSystemBarsAppearance(night ? 0 : light, light);
            }
        } else {
            int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
            if (!night) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            w.getDecorView().setSystemUiVisibility(flags);
        }
    }

    @SuppressWarnings("deprecation")
    private WindowInsets applyInsets(View v, WindowInsets in) {
        int top, bottom, left, right, ime;
        if (Build.VERSION.SDK_INT >= 30) {
            Insets bars = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            Insets k = in.getInsets(WindowInsets.Type.ime());
            top = bars.top; bottom = bars.bottom; left = bars.left; right = bars.right; ime = k.bottom;
        } else {
            top = in.getSystemWindowInsetTop(); left = in.getSystemWindowInsetLeft(); right = in.getSystemWindowInsetRight();
            int b = in.getSystemWindowInsetBottom();
            // older versions report the keyboard as part of the bottom inset
            bottom = Math.min(b, (int) (64 * density));
            ime = b > bottom ? b : 0;
        }
        // The keyboard shrinks the page; status and navigation bars are padded inside the page.
        v.setPadding(left, 0, right, ime > 0 ? ime : 0);
        insetTop = top;
        insetBottom = ime > 0 ? 0 : bottom;
        pushInsets();
        return in;
    }

    private void pushInsets() {
        if (web == null) return;
        String js = "document.documentElement.style.setProperty('--sat','" + Math.round(insetTop / density) + "px');"
                + "document.documentElement.style.setProperty('--sab','" + Math.round(insetBottom / density) + "px');";
        web.evaluateJavascript(js, null);
    }

    @Override
    protected void onPause() {
        super.onPause();
        // lets the page blur itself for the recent-apps preview and start the app-lock timer
        if (web != null) web.evaluateJavascript("window.ptLife && ptLife('pause')", null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        current = new WeakReference<MainActivity>(this);
        if (web != null) web.evaluateJavascript("window.ptLife && ptLife('resume'); window.appRefresh && appRefresh()", null);
        Alarms.rescheduleAll(this);
    }

    @Override
    protected void onDestroy() {
        if (current.get() == this) current = new WeakReference<MainActivity>(null);
        if (voice != null) voice.shutdown();
        if (web != null) {
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (web == null) {
            super.onBackPressed();
            return;
        }
        web.evaluateJavascript("window.handleBack ? handleBack() : false", new ValueCallback<String>() {
            @Override
            public void onReceiveValue(String v) {
                if (!"true".equals(v)) MainActivity.super.onBackPressed();
            }
        });
    }

    /** Called by receivers after a notification action changed the data. */
    static void refreshIfOpen() {
        final MainActivity a = current.get();
        if (a == null) return;
        a.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (a.web != null) a.web.evaluateJavascript("window.appRefresh && appRefresh()", null);
            }
        });
    }

    private void js(final String code) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (web != null) web.evaluateJavascript(code, null);
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        Uri uri = (resultCode == RESULT_OK && data != null) ? data.getData() : null;
        if (requestCode == REQ_EXPORT) {
            boolean ok = false;
            if (uri != null && pendingExport != null) {
                try {
                    OutputStream out = getContentResolver().openOutputStream(uri, "wt");
                    if (out != null) {
                        out.write(pendingExport.getBytes(StandardCharsets.UTF_8));
                        out.close();
                        ok = true;
                    }
                } catch (Exception e) {
                    ok = false;
                }
            }
            pendingExport = null;
            js("window.onExportDone && onExportDone(" + ok + ")");
        } else if (requestCode == REQ_SPEECH) {
            String id = pendingSpeech;
            pendingSpeech = null;
            java.util.ArrayList<String> heard = (resultCode == RESULT_OK && data != null)
                    ? data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS) : null;
            if (id != null) {
                if (heard != null && !heard.isEmpty()) reply(id, true, heard.get(0));
                else reply(id, false, "nothing");
            }
        } else if (requestCode == REQ_AUTH) {
            String id = pendingAuth;
            pendingAuth = null;
            if (id != null) reply(id, resultCode == RESULT_OK, resultCode == RESULT_OK ? "ok" : "cancel");
        } else if (requestCode == REQ_IMPORT && uri != null) {
            try {
                InputStream in = getContentResolver().openInputStream(uri);
                if (in == null) return;
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                byte[] b = new byte[8192];
                int n;
                while ((n = in.read(b)) > 0) buf.write(b, 0, n);
                in.close();
                String text = new String(buf.toByteArray(), StandardCharsets.UTF_8);
                js("window.onImportFile && onImportFile(" + JSONObject.quote(text) + ")");
            } catch (Exception e) {
                js("window.onImportFile && onImportFile('')");
            }
        }
    }

    /** Methods the web UI calls as window.Android.*. They run on a background thread. */
    public final class Bridge {
        @JavascriptInterface
        public String load() {
            return Store.readRaw(MainActivity.this);
        }

        @JavascriptInterface
        public void save(String json) {
            try {
                new JSONObject(json); // never store anything that is not valid JSON
                Store.writeRaw(MainActivity.this, json);
                Alarms.rescheduleAll(MainActivity.this);
                Notifier.ensureChannel(MainActivity.this); // channel name follows the chosen language
            } catch (Exception ignored) {
            }
        }

        @JavascriptInterface
        public String status() {
            JSONObject o = new JSONObject();
            try {
                NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                o.put("notifications", nm.areNotificationsEnabled());
                o.put("exactAlarms", Alarms.canExact(MainActivity.this));
                o.put("batteryUnrestricted", pm.isIgnoringBatteryOptimizations(getPackageName()));
                o.put("platform", "android");
                o.put("nextAlarm", Alarms.nextPlanned(MainActivity.this));
                o.put("lastError", Alarms.lastError(MainActivity.this));
                // Android 14+: full-screen reminders need a special permission the user can turn off
                o.put("fullScreenAllowed", Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent());
                o.put("voice", true);
            } catch (JSONException ignored) {
            }
            return o.toString();
        }

        @JavascriptInterface
        public void requestNotifications() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                    startSafely(i);
                }
            });
        }

        @JavascriptInterface
        public void openFullScreenSettings() {
            if (Build.VERSION.SDK_INT < 34) return;
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    startSafely(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName())));
                }
            });
        }

        @JavascriptInterface
        public void openExactAlarmSettings() {
            if (Build.VERSION.SDK_INT < 31) return;
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    startSafely(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName())));
                }
            });
        }

        @SuppressLint("BatteryLife")
        @JavascriptInterface
        public void openBatterySettings() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    startSafely(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
                }
            });
        }

        /** Opens a web page (terms of use) in the browser. Only https links. */
        @JavascriptInterface
        public void openUrl(final String url) {
            if (url == null || !url.startsWith("https://")) return;
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    startSafely(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                }
            });
        }

        /**
         * Asynchronous calls: the result comes back as window.__ptCb(id, ok, result).
         * Used for encryption (slow on purpose) and for unlocking with fingerprint, face or the screen lock.
         */
        @JavascriptInterface
        public void call(final String id, final String op, final String args) {
            if ("listen".equals(op) || "speak".equals(op) || "hush".equals(op)) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        voiceCall(id, op, args);
                    }
                });
                return;
            }
            if ("auth".equals(op)) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        authenticate(id, args);
                    }
                });
                return;
            }
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        JSONObject a = new JSONObject(args == null ? "{}" : args);
                        String r;
                        switch (op) {
                            case "kdf":
                                r = Crypto.kdf(a.getString("pw"), a.getString("salt"), a.getInt("iter"));
                                break;
                            case "seal":
                                r = Crypto.seal(a.getString("pw"), a.getString("salt"), a.getString("iv"), a.getInt("iter"), a.getString("text"));
                                break;
                            case "open":
                                r = Crypto.open(a.getString("pw"), a.getString("salt"), a.getString("iv"), a.getInt("iter"), a.getString("data"));
                                break;
                            case "bioinfo":
                                r = bioInfo();
                                break;
                            default:
                                throw new IllegalArgumentException("unknown");
                        }
                        reply(id, true, r);
                    } catch (Crypto.BadPassword e) {
                        reply(id, false, "badpass");
                    } catch (Throwable e) {
                        reply(id, false, "error");
                    }
                }
            }).start();
        }

        @JavascriptInterface
        public void testReminder() {
            Alarms.scheduleTest(MainActivity.this);
        }

        @JavascriptInterface
        public void exportFile(final String name, final String mime, String content) {
            pendingExport = content;
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE)
                            .setType(mime)
                            .putExtra(Intent.EXTRA_TITLE, name);
                    try {
                        startActivityForResult(i, REQ_EXPORT);
                    } catch (Exception e) {
                        js("window.onExportDone && onExportDone(false)");
                    }
                }
            });
        }

        @JavascriptInterface
        public void importFile() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("*/*");
                    try {
                        startActivityForResult(i, REQ_IMPORT);
                    } catch (Exception ignored) {
                    }
                }
            });
        }
    }

    /** Speech input (the phone's own speech recognition screen) and reading aloud, for the easy view. */
    private void voiceCall(final String id, String op, String args) {
        JSONObject a;
        try {
            a = new JSONObject(args == null ? "{}" : args);
        } catch (JSONException e) {
            a = new JSONObject();
        }
        if ("hush".equals(op)) {
            if (voice != null) voice.stop();
            reply(id, true, "ok");
        } else if ("speak".equals(op)) {
            if (voice == null) voice = new Voice(this);
            voice.speak(a.optString("text"), a.optString("lang"), new Runnable() {
                @Override
                public void run() {
                    reply(id, true, "ok");
                }
            });
        } else {
            if (voice != null) voice.stop();
            Intent i = new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS, 1);
            String lang = a.optString("lang");
            if (!lang.isEmpty()) i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, lang);
            String prompt = a.optString("prompt");
            if (!prompt.isEmpty()) i.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, prompt);
            try {
                pendingSpeech = id;
                startActivityForResult(i, REQ_SPEECH);
            } catch (Throwable e) {
                pendingSpeech = null;
                reply(id, false, "unavailable");
            }
        }
    }

    private void reply(String id, boolean ok, String result) {
        js("window.__ptCb && __ptCb(" + JSONObject.quote(id) + "," + ok + "," + JSONObject.quote(result) + ")");
    }

    /** What this phone can do to unlock the app: biometrics (enrolled) and a screen lock (PIN, pattern, password). */
    private String bioInfo() throws JSONException {
        KeyguardManager km = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        boolean device = km != null && km.isDeviceSecure();
        boolean bio = false;
        if (Build.VERSION.SDK_INT >= 30) {
            BiometricManager bm = getSystemService(BiometricManager.class);
            bio = bm != null && bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS;
        } else if (Build.VERSION.SDK_INT == 29) {
            BiometricManager bm = getSystemService(BiometricManager.class);
            bio = bm != null && checkBio29(bm);
        }
        JSONObject o = new JSONObject();
        o.put("bio", bio && device);
        o.put("device", device);
        o.put("name", "");
        return o.toString();
    }

    @SuppressWarnings("deprecation")
    private static boolean checkBio29(BiometricManager bm) {
        return bm.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS;
    }

    /** Shows the system prompt: fingerprint or face, with the phone's PIN, pattern or password as fallback. */
    @SuppressWarnings("deprecation")
    private void authenticate(final String id, String args) {
        String title = "Pill Tracker";
        try {
            title = new JSONObject(args == null ? "{}" : args).optString("reason", title);
        } catch (JSONException ignored) {
        }
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                BiometricPrompt.Builder b = new BiometricPrompt.Builder(this).setTitle(title);
                if (Build.VERSION.SDK_INT >= 30) {
                    b.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL);
                } else {
                    b.setDeviceCredentialAllowed(true);
                }
                b.build().authenticate(new CancellationSignal(), getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                        reply(id, true, "ok");
                    }

                    @Override
                    public void onAuthenticationError(int code, CharSequence msg) {
                        reply(id, false, "cancel");
                    }
                });
            } else {
                KeyguardManager km = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
                Intent i = km == null ? null : km.createConfirmDeviceCredentialIntent(title, null);
                if (i == null) {
                    reply(id, false, "unavailable");
                    return;
                }
                pendingAuth = id;
                startActivityForResult(i, REQ_AUTH);
            }
        } catch (Throwable e) {
            reply(id, false, "unavailable");
        }
    }

    private void startSafely(Intent i) {
        try {
            startActivity(i);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
            } catch (Exception ignored) {
            }
        }
    }
}
