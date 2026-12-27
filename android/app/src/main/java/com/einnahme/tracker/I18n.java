package com.einnahme.tracker;

import android.content.Context;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Notification texts from the shared translation file web/i18n.js (packaged as asset). */
final class I18n {
    private static JSONObject all;

    private I18n() {}

    private static synchronized JSONObject all(Context c) {
        if (all != null) return all;
        try {
            InputStream in = c.getAssets().open("i18n.js");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            in.close();
            String s = new String(out.toByteArray(), StandardCharsets.UTF_8);
            all = new JSONObject(s.substring(s.indexOf('{'), s.lastIndexOf('}') + 1));
        } catch (Exception e) {
            all = new JSONObject();
        }
        return all;
    }

    /** Language chosen in the app, or the device language, or English. */
    static String lang(Context c, JSONObject settings) {
        JSONObject a = all(c);
        String chosen = settings == null ? "auto" : settings.optString("language", "auto");
        String code = "auto".equals(chosen) || chosen.isEmpty() ? Locale.getDefault().getLanguage() : chosen;
        code = code.toLowerCase(Locale.ROOT);
        if (code.equals("no") || code.equals("nn")) code = "nb";
        return a.has(code) ? code : "en";
    }

    /** t(c, settings, "n_later", "n", "15") replaces {n} with 15. */
    static String t(Context c, JSONObject settings, String key, String... vars) {
        JSONObject a = all(c);
        JSONObject l = a.optJSONObject(lang(c, settings));
        JSONObject en = a.optJSONObject("en");
        String s = l != null ? l.optString(key, null) : null;
        if (s == null && en != null) s = en.optString(key, null);
        if (s == null) s = key;
        for (int i = 0; i + 1 < vars.length; i += 2) s = s.replace("{" + vars[i] + "}", vars[i + 1]);
        return s;
    }
}
