package com.einnahme.tracker;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/** The single data file (data.json) shared by the web UI and the reminder code. */
final class Store {
    private static final Object LOCK = new Object();
    private static final Random RND = new Random();

    private Store() {}

    private static File file(Context c) {
        return new File(c.getFilesDir(), "data.json");
    }

    static String readRaw(Context c) {
        synchronized (LOCK) {
            File f = file(c);
            if (!f.exists()) return null;
            InputStream in = null;
            try {
                in = new FileInputStream(f);
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                return new String(out.toByteArray(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                return null;
            } finally {
                if (in != null) try { in.close(); } catch (IOException ignored) {}
            }
        }
    }

    /** Lenient read: an empty object if the file is missing or broken. Only for reading. */
    static JSONObject read(Context c) {
        try {
            String raw = readRaw(c);
            return raw == null ? new JSONObject() : new JSONObject(raw);
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    static void writeRaw(Context c, String json) throws IOException {
        synchronized (LOCK) {
            File f = file(c);
            File tmp = new File(f.getPath() + ".tmp");
            FileOutputStream out = new FileOutputStream(tmp);
            try {
                out.write(json.getBytes(StandardCharsets.UTF_8));
                out.getFD().sync();
            } finally {
                out.close();
            }
            if (!tmp.renameTo(f)) throw new IOException("rename failed");
        }
    }

    static JSONObject settings(JSONObject d) {
        JSONObject s = d.optJSONObject("settings");
        return s != null ? s : new JSONObject();
    }

    static JSONObject findMed(JSONObject d, String id) {
        JSONArray meds = d.optJSONArray("meds");
        if (meds == null || id == null) return null;
        for (int i = 0; i < meds.length(); i++) {
            JSONObject m = meds.optJSONObject(i);
            if (m != null && id.equals(m.optString("id"))) return m;
        }
        return null;
    }

    static boolean isHandled(JSONObject d, String medId, String slot) {
        JSONArray log = d.optJSONArray("log");
        if (log == null) return false;
        for (int i = log.length() - 1; i >= 0; i--) {
            JSONObject l = log.optJSONObject(i);
            if (l != null && medId.equals(l.optString("medId")) && slot.equals(l.optString("slot"))) return true;
        }
        return false;
    }

    /**
     * Adds a log entry for a scheduled dose (replacing an earlier one for the same slot).
     * Does nothing if the file cannot be parsed, so a damaged file is never overwritten.
     */
    static boolean addLog(Context c, String medId, String slot, String status, long takenAt, String source) {
        synchronized (LOCK) {
            try {
                String raw = readRaw(c);
                if (raw == null) return false;
                JSONObject d = new JSONObject(raw);
                JSONObject med = findMed(d, medId);
                if (med == null) return false;
                JSONArray log = d.optJSONArray("log");
                JSONArray next = new JSONArray();
                if (log != null) {
                    for (int i = 0; i < log.length(); i++) {
                        JSONObject l = log.optJSONObject(i);
                        if (l == null) continue;
                        if (medId.equals(l.optString("medId")) && slot.equals(l.optString("slot"))) continue;
                        next.put(l);
                    }
                }
                JSONObject e = new JSONObject();
                e.put("id", Long.toString(System.currentTimeMillis(), 36) + Integer.toString(RND.nextInt(1 << 30), 36));
                e.put("medId", medId);
                e.put("medName", med.optString("name"));
                e.put("dose", med.optString("dose"));
                e.put("type", med.optString("type", "medication"));
                e.put("slot", slot);
                e.put("takenAt", takenAt);
                e.put("status", status);
                e.put("source", source);
                next.put(e);
                d.put("log", next);
                writeRaw(c, d.toString());
                return true;
            } catch (JSONException e) {
                return false;
            } catch (IOException e) {
                return false;
            }
        }
    }
}
