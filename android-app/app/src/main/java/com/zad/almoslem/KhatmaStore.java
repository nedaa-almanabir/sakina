package com.zad.almoslem;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * The Quran khatma plan, kept in the same store the app already used for khatma progress
 * (prefs "zad_ramadan", keys "khatma_tracking" and "khatma_read_pages"). There is no second
 * store and no second counter: the pages recorded in "khatma_read_pages" are the single
 * source of truth, and a daily portion is simply the pages of that day.
 *
 * A portion counts as done when every page in it has been recorded, whether the reader
 * marked it here or simply opened those pages in the mushaf. Marking a portion here writes
 * its pages into the same set, so the two views can never disagree.
 */
public final class KhatmaStore {

    /** Same file the tracker has always used; the plan lives beside the pages. */
    static final String PREFS = "zad_ramadan";
    static final String KEY_PAGES = "khatma_read_pages";
    static final String KEY_PLAN_ACTIVE = "khatma_plan_active";
    static final String KEY_DAYS = "khatma_days";
    static final String KEY_START = "khatma_start";
    static final String KEY_REMINDER_ENABLED = "khatma_reminder_enabled";
    static final String KEY_REMINDER_HOUR = "khatma_reminder_hour";
    static final String KEY_REMINDER_MINUTE = "khatma_reminder_minute";
    static final String KEY_HISTORY = "khatma_history";
    static final String KEY_JUST_COMPLETED = "khatma_just_completed";

    static final int TOTAL_JUZ = 30;
    static final int TOTAL_PAGES = 604;
    static final int[] SUGGESTED_DAYS = {30, 60, 90};
    static final int DEFAULT_HOUR = 21;
    static final int DEFAULT_MINUTE = 0;

    private KhatmaStore() {}

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    // ---- the pages, which are the truth ----

    static Set<Integer> readPages(Context c) {
        Set<Integer> out = new TreeSet<>();
        for (String s : prefs(c).getStringSet(KEY_PAGES, new HashSet<String>())) {
            try { out.add(Integer.parseInt(s)); } catch (Exception ignored) { }
        }
        return out;
    }

    static int pagesRead(Context c) { return Math.min(TOTAL_PAGES, readPages(c).size()); }

    static boolean isPageRead(Context c, int page) { return readPages(c).contains(page); }

    // ---- the plan ----

    static boolean isActive(Context c) { return prefs(c).getBoolean(KEY_PLAN_ACTIVE, false); }

    static int days(Context c) { return Math.max(1, Math.min(365, prefs(c).getInt(KEY_DAYS, 30))); }

    static String startDate(Context c) {
        String s = prefs(c).getString(KEY_START, "");
        return s == null ? "" : s;
    }

    /**
     * Starts a plan and keeps whatever was already read, so a reader who recorded pages
     * before the plan existed carries on from there instead of starting at zero.
     */
    static void start(Context c, int dayCount) {
        int d = Math.max(1, Math.min(365, dayCount));
        prefs(c).edit()
                .putBoolean(KEY_PLAN_ACTIVE, true)
                .putBoolean(KEY_JUST_COMPLETED, false)
                .putInt(KEY_DAYS, d)
                .putString(KEY_START, today())
                .apply();
        QuranKhatmaTracker.start(c);
    }

    /** Starts over: the pages of the previous khatma are cleared, the history is kept. */
    static void startFresh(Context c, int dayCount) {
        prefs(c).edit().remove(KEY_PAGES).apply();
        start(c, dayCount);
    }

    static void stop(Context c) { prefs(c).edit().putBoolean(KEY_PLAN_ACTIVE, false).apply(); }

    static boolean justCompleted(Context c) { return prefs(c).getBoolean(KEY_JUST_COMPLETED, false); }

    static void clearJustCompleted(Context c) { prefs(c).edit().putBoolean(KEY_JUST_COMPLETED, false).apply(); }

    /** Whole days since the plan started, 0 on the first day. */
    static int elapsedDays(Context c) {
        String start = startDate(c);
        if (start.isEmpty()) return 0;
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            f.setLenient(false);
            Date s = f.parse(start);
            Date t = f.parse(today());
            if (s == null || t == null) return 0;
            return Math.max(0, (int) Math.round((t.getTime() - s.getTime()) / 86400000.0));
        } catch (Exception e) {
            return 0;
        }
    }

    static int todayIndex(Context c) {
        int d = days(c);
        return Math.min(elapsedDays(c), d - 1);
    }

    static int remainingDays(Context c) { return Math.max(0, days(c) - elapsedDays(c)); }

    // ---- portions ----

    static final class Portion {
        final int index;
        final int juzFrom;
        final int juzTo;
        final int pageFrom;
        final int pageTo;

        Portion(int index, int juzFrom, int juzTo, int pageFrom, int pageTo) {
            this.index = index;
            this.juzFrom = juzFrom;
            this.juzTo = juzTo;
            this.pageFrom = pageFrom;
            this.pageTo = pageTo;
        }

        String pages() { return "صفحة " + pageFrom + " إلى " + pageTo; }

        int pageCount() { return Math.max(1, pageTo - pageFrom + 1); }

        /** The portion is the pages; the juz is where those pages sit in the mushaf. */
        String label() {
            if (juzFrom == juzTo) return pages() + "، من الجزء " + juzFrom;
            return pages() + "، من الجزء " + juzFrom + " إلى الجزء " + juzTo;
        }
    }

    /**
     * Splits the 604 mushaf pages across the chosen number of days, so the portions always
     * add up to the whole mushaf with no gap and no overlap.
     */
    static Portion portion(int index, int dayCount) {
        int d = Math.max(1, Math.min(365, dayCount));
        int i = Math.max(0, Math.min(index, d - 1));

        double juzStart = i * (double) TOTAL_JUZ / d;
        double juzEnd = (i + 1) * (double) TOTAL_JUZ / d;
        int juzFrom = (int) Math.floor(juzStart) + 1;
        int juzTo = (int) Math.ceil(juzEnd);
        if (juzTo < juzFrom) juzTo = juzFrom;
        if (juzTo > TOTAL_JUZ) juzTo = TOTAL_JUZ;
        if (juzFrom > TOTAL_JUZ) juzFrom = TOTAL_JUZ;

        double pageStart = i * (double) TOTAL_PAGES / d;
        double pageEnd = (i + 1) * (double) TOTAL_PAGES / d;
        int pageFrom = (int) Math.floor(pageStart) + 1;
        int pageTo = (int) Math.floor(pageEnd);
        if (pageTo < pageFrom) pageTo = pageFrom;
        if (pageFrom > TOTAL_PAGES) pageFrom = TOTAL_PAGES;
        if (pageTo > TOTAL_PAGES) pageTo = TOTAL_PAGES;

        return new Portion(i, juzFrom, juzTo, pageFrom, pageTo);
    }

    static int pagesDoneIn(Context c, int portionIndex) {
        Portion p = portion(portionIndex, days(c));
        Set<Integer> pages = readPages(c);
        int n = 0;
        for (int page = p.pageFrom; page <= p.pageTo; page++) if (pages.contains(page)) n++;
        return n;
    }

    static boolean portionDone(Context c, int portionIndex) {
        Portion p = portion(portionIndex, days(c));
        Set<Integer> pages = readPages(c);
        for (int page = p.pageFrom; page <= p.pageTo; page++) if (!pages.contains(page)) return false;
        return true;
    }

    /** Marks a whole portion read, or clears it, in the one page set the app already uses. */
    static void markPortion(Context c, int portionIndex, boolean done) {
        Portion p = portion(portionIndex, days(c));
        Set<String> raw = new HashSet<>(prefs(c).getStringSet(KEY_PAGES, new HashSet<String>()));
        for (int page = p.pageFrom; page <= p.pageTo; page++) {
            if (done) raw.add(String.valueOf(page));
            else raw.remove(String.valueOf(page));
        }
        prefs(c).edit().putStringSet(KEY_PAGES, raw).apply();
        if (done) QuranKhatmaTracker.start(c);
    }

    static int completedPortions(Context c) {
        int n = 0;
        for (int i = 0; i < days(c); i++) if (portionDone(c, i)) n++;
        return n;
    }

    static int percent(Context c) {
        int total = days(c);
        if (total <= 0) return 0;
        return Math.min(100, (int) Math.round(completedPortions(c) * 100.0 / total));
    }

    // ---- daily reminder ----

    static boolean reminderEnabled(Context c) { return prefs(c).getBoolean(KEY_REMINDER_ENABLED, false); }

    static int reminderHour(Context c) { return prefs(c).getInt(KEY_REMINDER_HOUR, DEFAULT_HOUR); }

    static int reminderMinute(Context c) { return prefs(c).getInt(KEY_REMINDER_MINUTE, DEFAULT_MINUTE); }

    static void setReminder(Context c, boolean enabled, int hour, int minute) {
        prefs(c).edit()
                .putBoolean(KEY_REMINDER_ENABLED, enabled)
                .putInt(KEY_REMINDER_HOUR, Math.max(0, Math.min(23, hour)))
                .putInt(KEY_REMINDER_MINUTE, Math.max(0, Math.min(59, minute)))
                .apply();
    }

    // ---- finished khatmas ----

    static JSONArray history(Context c) {
        try {
            return new JSONArray(prefs(c).getString(KEY_HISTORY, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    static int completedCount(Context c) { return history(c).length(); }

    /** Moves the active plan into the history and shows the completion du'a once. */
    static void finish(Context c) {
        JSONArray arr = history(c);
        try {
            JSONObject row = new JSONObject();
            row.put("days", days(c));
            row.put("start", startDate(c));
            row.put("end", today());
            arr.put(row);
        } catch (Exception ignored) { }
        prefs(c).edit()
                .putString(KEY_HISTORY, arr.toString())
                .putBoolean(KEY_PLAN_ACTIVE, false)
                .putBoolean(KEY_JUST_COMPLETED, true)
                .apply();
    }

    /**
     * Finishes the plan when every portion is read, which can happen from the mushaf reader
     * without this screen ever being opened. Returns true when the state changed.
     */
    static boolean refresh(Context c) {
        if (!isActive(c)) return false;
        if (completedPortions(c) < days(c)) return false;
        finish(c);
        return true;
    }

    /** Clears the plan and the recorded pages, keeping the finished-khatma history. */
    static void resetAll(Context c) {
        prefs(c).edit()
                .remove(KEY_PAGES)
                .remove(KEY_PLAN_ACTIVE)
                .remove(KEY_DAYS)
                .remove(KEY_START)
                .apply();
    }
}
