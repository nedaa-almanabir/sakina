package com.zad.almoslem;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/**
 * The next prayer on the home screen.
 *
 * Everything here is computed on the phone with the same offline calculator the prayer
 * screen uses, so the widget never needs a network call and never needs a service to stay
 * alive. It refreshes in three ways that survive ColorOS killing background work: the
 * launcher's own periodic update, the alarm that fires at each prayer time, and the boot
 * and clock-change receiver.
 */
public class PrayerWidget extends AppWidgetProvider {
    static final String[] PRAYERS = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) updateOne(context, manager, id);
    }

    public static void refreshAll(Context context) {
        try {
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            ComponentName component = new ComponentName(context, PrayerWidget.class);
            int[] ids = manager.getAppWidgetIds(component);
            for (int id : ids) updateOne(context, manager, id);
        } catch (Throwable ignored) {
            // A widget that cannot refresh must never take the app down with it.
        }
    }

    static final class Next {
        String name = "الفجر";
        int hour = -1;
        int minute = 0;
        boolean tomorrow = false;
        long at = 0L;
    }

    /** The next prayer for the saved city, computed offline. */
    static Next next(Context context) {
        Next result = new Next();
        SharedPreferences p = context.getSharedPreferences("zad_reminders", Context.MODE_PRIVATE);
        String zoneId = p.getString("native_city_timezone", "");
        if (zoneId.isEmpty() && "Egypt".equals(p.getString("native_country", "Egypt"))) zoneId = "Africa/Cairo";
        if (zoneId.isEmpty()) zoneId = TimeZone.getDefault().getID();
        TimeZone zone = TimeZone.getTimeZone(zoneId);
        int method = 5;
        try { method = Integer.parseInt(p.getString("native_prayer_method", "5")); } catch (Exception ignored) {}
        boolean hanafi = p.getBoolean("native_prayer_hanafi", false);

        Calendar now = Calendar.getInstance(zone);
        int nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        int[] today = timesFor(context, now, zone, method, hanafi, true);
        for (int i = 0; i < today.length; i++) {
            if (today[i] > nowMinutes) {
                result.name = PRAYERS[i];
                result.hour = today[i] / 60;
                result.minute = today[i] % 60;
                result.at = moment(now, zone, today[i], false);
                return result;
            }
        }
        Calendar tomorrow = (Calendar) now.clone();
        tomorrow.add(Calendar.DAY_OF_YEAR, 1);
        int[] next = timesFor(context, tomorrow, zone, method, hanafi, false);
        for (int i = 0; i < next.length; i++) {
            if (next[i] >= 0) {
                result.name = PRAYERS[i];
                result.hour = next[i] / 60;
                result.minute = next[i] % 60;
                result.tomorrow = true;
                result.at = moment(now, zone, next[i], true);
                return result;
            }
        }
        return result;
    }

    private static long moment(Calendar now, TimeZone zone, int minutesOfDay, boolean tomorrow) {
        Calendar at = (Calendar) now.clone();
        at.setTimeZone(zone);
        at.set(Calendar.HOUR_OF_DAY, minutesOfDay / 60);
        at.set(Calendar.MINUTE, minutesOfDay % 60);
        at.set(Calendar.SECOND, 0);
        at.set(Calendar.MILLISECOND, 0);
        if (tomorrow) at.add(Calendar.DAY_OF_YEAR, 1);
        return at.getTimeInMillis();
    }

    private static int[] timesFor(Context context, Calendar day, TimeZone zone, int method, boolean hanafi, boolean allowSaved) {
        SharedPreferences p = context.getSharedPreferences("zad_reminders", Context.MODE_PRIVATE);
        int[] out = {-1, -1, -1, -1, -1};
        String city = p.getString("native_prayer_city", "Cairo");
        double[] point = CityCoordinates.forCity(city);
        if (point != null) {
            try {
                PrayerTimesCalculator.Times t = PrayerTimesCalculator.compute(day, point[0], point[1], zone, method, hanafi);
                out[0] = t.fajr; out[1] = t.dhuhr; out[2] = t.asr; out[3] = t.maghrib; out[4] = t.isha;
            } catch (Throwable ignored) {}
        }
        for (int i = 0; i < out.length; i++) {
            if (out[i] < 0 && allowSaved) {
                int hour = p.getInt("native_time_hour_" + PRAYERS[i], -1);
                if (hour >= 0) out[i] = hour * 60 + p.getInt("native_time_minute_" + PRAYERS[i], 0);
            }
            if (out[i] >= 0) {
                out[i] = ((out[i] + p.getInt("native_offset_" + PRAYERS[i], 0)) % 1440 + 1440) % 1440;
            }
        }
        return out;
    }

    private static String timeText(Context context, int hour, int minute) {
        if (hour < 0) return "--:--";
        SharedPreferences p = context.getSharedPreferences("zad_reminders", Context.MODE_PRIVATE);
        if (p.getBoolean("prayer_time_format_24", true)) return String.format(Locale.getDefault(), "%02d:%02d", hour, minute);
        int h = hour % 12;
        if (h == 0) h = 12;
        return String.format(Locale.getDefault(), "%d:%02d %s", h, minute, hour < 12 ? "ص" : "م");
    }

    private static void updateOne(Context context, AppWidgetManager manager, int id) {
        Next next = next(context);
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.prayer_widget);
        views.setTextViewText(R.id.prayer_widget_label, next.tomorrow ? "الصلاة القادمة غدًا" : "الصلاة القادمة");
        views.setTextViewText(R.id.prayer_widget_name, next.name);
        views.setTextViewText(R.id.prayer_widget_time, timeText(context, next.hour, next.minute));
        Intent open = new Intent(context, PrayerDashboardActivity.class);
        PendingIntent pending = PendingIntent.getActivity(context, 8201, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.prayer_widget_root, pending);
        manager.updateAppWidget(id, views);
    }
}
