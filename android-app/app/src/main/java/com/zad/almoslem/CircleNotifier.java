package com.zad.almoslem;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * One local notification per finished circle: «تمت ختمة الحلقة». It fires when the app sees
 * that every portion of a circle is marked done, and never twice for the same circle.
 *
 * No server and no push: the phone notices it when the circle list is checked, which happens
 * every time the circles screen opens. Tapping the notification opens the circle, where the
 * completion du'a is shown.
 */
public final class CircleNotifier {

    private static final String PREFS = "zad_circles";
    private static final String KEY_NOTIFIED = "notified_circle_ids";
    private static final String CHANNEL_ID = "zad_circle_done_v1";

    private CircleNotifier() { }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static Set<String> notified(Context context) {
        try {
            Set<String> saved = prefs(context).getStringSet(KEY_NOTIFIED, null);
            return saved == null ? new HashSet<String>() : new HashSet<>(saved);
        } catch (Exception error) {
            return new HashSet<>();
        }
    }

    private static boolean canPost(Context context) {
        if (Build.VERSION.SDK_INT < 33) return true;
        return context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    /**
     * Posts the completion notification for any circle in the list that is finished and has not
     * been announced yet. Safe to call as often as the screens refresh.
     */
    static void check(Context context, List<Circle> circles) {
        if (context == null || circles == null || circles.isEmpty()) return;
        if (!canPost(context)) return; // stay unannounced so it lands once permission is granted
        Set<String> already = notified(context);
        Set<String> fresh = new HashSet<>();
        for (Circle circle : circles) {
            if (circle == null || circle.id == null || circle.id.isEmpty()) continue;
            if (!circle.finished() || already.contains(circle.id)) continue;
            post(context, circle);
            fresh.add(circle.id);
        }
        if (fresh.isEmpty()) return;
        Set<String> merged = new HashSet<>(already);
        merged.addAll(fresh);
        prefs(context).edit().putStringSet(KEY_NOTIFIED, merged).apply();
    }

    private static void post(Context context, Circle circle) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "حلقات الذكر", NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("إشعار لما تخلص ختمة حلقة الذكر اللي أنت مشارك فيها");
            nm.createNotificationChannel(channel);
        }

        Intent open = new Intent(context, CircleActivity.class);
        open.putExtra("circle_id", circle.id);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent content = PendingIntent.getActivity(context, circle.id.hashCode(), open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String name = circle.name == null || circle.name.isEmpty() ? "حلقة الذكر" : circle.name;
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);
        builder.setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("تمت ختمة «" + name + "»")
                .setContentText("الحلقة خلصت " + circle.totalPortions() + " ورد. تقبّل الله منكم، ادخل تشوف دعاء الختم.")
                .setStyle(new Notification.BigTextStyle().bigText(
                        "الحلقة خلصت " + circle.totalPortions() + " ورد على " + circle.members.size() + " عضو."
                        + "\nتقبّل الله منكم، وادخل الحلقة تقرأ دعاء الختم."))
                .setAutoCancel(true)
                .setContentIntent(content);
        nm.notify(("circle_done_" + circle.id).hashCode(), builder.build());
    }
}
