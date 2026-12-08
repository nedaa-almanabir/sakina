package com.zad.almoslem;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;

/**
 * One quiet daily reminder for the khatma portion, on the same notification channel the rest
 * of the app already uses. It re-arms itself for the next day after each fire, so the khatma
 * reminder survives reboots and long gaps exactly like the other reminders do.
 */
public class KhatmaReminderReceiver extends BroadcastReceiver {

    private static final String KEY = "khatma_daily";

    @Override public void onReceive(Context context, Intent intent) {
        if (KhatmaStore.isActive(context) && KhatmaStore.reminderEnabled(context)) notifyPortion(context);
        scheduleNext(context);
    }

    private static void notifyPortion(Context context) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        String channel = ReminderReceiver.CHANNEL_ID;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(channel, "تنبيهات نداء", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("تنبيهات الأذكار وقيام الليل");
            nm.createNotificationChannel(ch);
        }
        int days = KhatmaStore.days(context);
        int index = KhatmaStore.todayIndex(context);
        String portion = KhatmaStore.portion(index, days).label();
        int doneCount = KhatmaStore.completedPortions(context);

        Intent open = new Intent(context, KhatmaActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent content = PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(context, channel)
                : new Notification.Builder(context);
        b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("ورد ختمتك النهاردة")
                .setContentText(portion + "، أنجزت " + doneCount + " من " + days)
                .setStyle(new Notification.BigTextStyle().bigText(
                        portion + "\nأنجزت " + doneCount + " من " + days + " ورد في ختمتك."))
                .setAutoCancel(true)
                .setDefaults(Notification.DEFAULT_SOUND | Notification.DEFAULT_VIBRATE)
                .setContentIntent(content);
        nm.notify(KEY.hashCode(), b.build());
    }

    /** Arms the next fire at the user's chosen local time, or clears it when the khatma is over. */
    static void scheduleNext(Context context) {
        if (!KhatmaStore.isActive(context) || !KhatmaStore.reminderEnabled(context)) {
            cancel(context);
            return;
        }
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, KhatmaStore.reminderHour(context));
        c.set(Calendar.MINUTE, KhatmaStore.reminderMinute(context));
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        if (c.getTimeInMillis() <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_YEAR, 1);

        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(context, KhatmaReminderReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(context, KEY.hashCode(), i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.getTimeInMillis(), pi);
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.getTimeInMillis(), pi);
        }
    }

    static void cancel(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(context, KhatmaReminderReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(context, KEY.hashCode(), i,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pi != null) {
            am.cancel(pi);
            pi.cancel();
        }
    }
}
