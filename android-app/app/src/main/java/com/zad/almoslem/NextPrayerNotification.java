package com.zad.almoslem;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/**
 * A quiet, ongoing notification with the next prayer, like the widget but in the shade.
 *
 * It is not an alarm: no sound, no vibration, no heads-up. It is rebuilt by the same events
 * that refresh the widget - the prayer alarm, boot and clock changes, and the dashboard
 * recompute - so nothing has to keep a service alive for it to stay correct.
 */
final class NextPrayerNotification {
    private static final String CHANNEL_ID = "zad_next_prayer_v1";
    private static final int ID = 7401;

    private NextPrayerNotification() {}

    static void update(Context context) {
        try {
            SharedPreferences prefs = context.getSharedPreferences("zad_reminders", Context.MODE_PRIVATE);
            NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager == null) return;
            if (!prefs.getBoolean("next_prayer_notification_enabled", false)) {
                manager.cancel(ID);
                return;
            }
            PrayerWidget.Next next = PrayerWidget.next(context);
            if (next.hour < 0) {
                manager.cancel(ID);
                return;
            }
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "الصلاة القادمة", NotificationManager.IMPORTANCE_LOW);
                channel.setDescription("إشعار هادئ يعرض الصلاة القادمة ووقتها والوقت الباقي عليها");
                channel.setSound(null, null);
                channel.enableVibration(false);
                channel.enableLights(false);
                channel.setShowBadge(false);
                channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
                manager.createNotificationChannel(channel);
            }
            String time = timeText(prefs, next.hour, next.minute);
            String remaining = remainingText(next.at);
            String second = next.tomorrow ? remaining + " · غدًا" : remaining;

            Intent open = new Intent(context, PrayerDashboardActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent content = PendingIntent.getActivity(context, 7402, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(context, CHANNEL_ID) : new Notification.Builder(context);
            builder.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle("الصلاة القادمة: " + next.name + " " + time)
                    .setContentText(second)
                    .setContentIntent(content)
                    .setOngoing(true)
                    .setAutoCancel(false)
                    .setOnlyAlertOnce(true)
                    .setShowWhen(false)
                    .setCategory(Notification.CATEGORY_STATUS)
                    .setVisibility(Notification.VISIBILITY_PUBLIC);
            // Silence comes from the channel on Android 8+, and from the builder itself
            // below that: no sound, no vibration, no lights.
            builder.setSound(null).setVibrate(null).setDefaults(0);
            if (Build.VERSION.SDK_INT < 26) builder.setPriority(Notification.PRIORITY_LOW);
            manager.notify(ID, builder.build());
        } catch (Throwable ignored) {
            // A status notification must never be able to break the caller, which is often
            // the receiver delivering a prayer alarm.
        }
    }

    private static String timeText(SharedPreferences prefs, int hour, int minute) {
        if (prefs.getBoolean("prayer_time_format_24", true)) return String.format(Locale.getDefault(), "%02d:%02d", hour, minute);
        int h = hour % 12;
        if (h == 0) h = 12;
        return String.format(Locale.getDefault(), "%d:%02d %s", h, minute, hour < 12 ? "ص" : "م");
    }

    static String remainingText(long at) {
        long minutes = Math.max(0L, (at - System.currentTimeMillis() + 59999L) / 60000L);
        if (minutes <= 0L) return "الآن";
        long hours = minutes / 60L;
        long rest = minutes % 60L;
        if (hours <= 0L) return "باقي " + minutesText(minutes);
        if (rest == 0L) return "باقي " + hoursText(hours);
        return "باقي " + hoursText(hours) + " و" + minutesText(rest);
    }

    /** Arabic counts agree with the number: one, two, a few, and many each take a form. */
    private static String hoursText(long hours) {
        if (hours == 1L) return "ساعة واحدة";
        if (hours == 2L) return "ساعتان";
        if (hours >= 3L && hours <= 10L) return hours + " ساعات";
        return hours + " ساعة";
    }

    private static String minutesText(long minutes) {
        if (minutes == 1L) return "دقيقة واحدة";
        if (minutes == 2L) return "دقيقتان";
        if (minutes >= 3L && minutes <= 10L) return minutes + " دقائق";
        return minutes + " دقيقة";
    }
}
