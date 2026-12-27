package com.einnahme.tracker;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** Same rules as isDueOn()/dosesOn() in index.html. */
final class Schedule {
    private Schedule() {}

    static final class Dose {
        final JSONObject med;
        final String slot; // yyyy-MM-ddTHH:mm, local time
        final long at;

        Dose(JSONObject med, String slot, long at) {
            this.med = med;
            this.slot = slot;
            this.at = at;
        }
    }

    static LocalDate parseDate(String s) {
        try {
            return (s == null || s.isEmpty()) ? null : LocalDate.parse(s);
        } catch (RuntimeException e) {
            return null;
        }
    }

    static boolean isDueOn(JSONObject med, LocalDate date) {
        JSONObject sc = med.optJSONObject("schedule");
        if (sc == null) return false;
        String kind = sc.optString("kind", "daily");
        if ("asneeded".equals(kind)) return false;
        LocalDate start = parseDate(med.optString("startDate", ""));
        LocalDate end = parseDate(med.optString("endDate", ""));
        if (start != null && date.isBefore(start)) return false;
        if (end != null && date.isAfter(end)) return false;
        if ("weekdays".equals(kind)) {
            JSONArray wd = sc.optJSONArray("weekdays");
            if (wd == null) return false;
            int dow = date.getDayOfWeek().getValue(); // Monday = 1
            for (int i = 0; i < wd.length(); i++) if (wd.optInt(i) == dow) return true;
            return false;
        }
        if ("interval".equals(kind)) {
            int n = Math.max(1, sc.optInt("intervalDays", 1));
            LocalDate s = start != null ? start : date;
            long diff = ChronoUnit.DAYS.between(s, date);
            return diff >= 0 && diff % n == 0;
        }
        return true; // daily
    }

    /** Medication that should produce notifications. */
    static boolean wantsReminder(JSONObject med) {
        if (med == null) return false;
        if (!med.optBoolean("active", true)) return false;
        if (!med.optBoolean("remind", true)) return false;
        JSONObject sc = med.optJSONObject("schedule");
        return sc != null && !"asneeded".equals(sc.optString("kind"));
    }

    static List<String> times(JSONObject med) {
        TreeSet<String> out = new TreeSet<String>();
        JSONObject sc = med.optJSONObject("schedule");
        JSONArray t = sc == null ? null : sc.optJSONArray("times");
        if (t == null) return new ArrayList<String>();
        for (int i = 0; i < t.length(); i++) {
            String s = t.optString(i, "");
            if (s.matches("\\d\\d:\\d\\d")) out.add(s);
        }
        return new ArrayList<String>(out);
    }

    static long epoch(LocalDate date, String time) {
        return LocalDateTime.of(date, LocalTime.parse(time)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    static String slot(LocalDate date, String time) {
        return date.toString() + "T" + time;
    }

    static LocalDate dateOf(long ms) {
        return Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private static List<JSONObject> reminderMeds(JSONObject d) {
        List<JSONObject> out = new ArrayList<JSONObject>();
        JSONArray meds = d.optJSONArray("meds");
        if (meds == null) return out;
        for (int i = 0; i < meds.length(); i++) {
            JSONObject m = meds.optJSONObject(i);
            if (wantsReminder(m)) out.add(m);
        }
        return out;
    }

    /** Earliest reminder time strictly after {@code after}, or -1. */
    static long nextAfter(JSONObject d, long after) {
        List<JSONObject> meds = reminderMeds(d);
        if (meds.isEmpty()) return -1;
        LocalDate day = dateOf(after).minusDays(1); // DST safety
        for (int i = 0; i < 400; i++, day = day.plusDays(1)) {
            long best = -1;
            for (JSONObject m : meds) {
                if (!isDueOn(m, day)) continue;
                for (String t : times(m)) {
                    long at = epoch(day, t);
                    if (at > after && (best < 0 || at < best)) best = at;
                }
            }
            if (best > 0) return best;
        }
        return -1;
    }

    /** All reminder doses that fall exactly on {@code at}. */
    static List<Dose> dosesAt(JSONObject d, long at) {
        List<Dose> out = new ArrayList<Dose>();
        LocalDate base = dateOf(at);
        for (JSONObject m : reminderMeds(d)) {
            for (int k = -1; k <= 0; k++) {
                LocalDate day = base.plusDays(k);
                if (!isDueOn(m, day)) continue;
                for (String t : times(m)) {
                    if (epoch(day, t) == at) out.add(new Dose(m, slot(day, t), at));
                }
            }
        }
        return out;
    }

    static long slotEpoch(String slot) {
        try {
            return epoch(LocalDate.parse(slot.substring(0, 10)), slot.substring(11, 16));
        } catch (RuntimeException e) {
            return 0;
        }
    }
}
