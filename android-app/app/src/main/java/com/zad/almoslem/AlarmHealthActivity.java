package com.zad.almoslem;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Shows, in plain words, whether the reminders can actually fire on time.
 *
 * Two things stop an alarm on this phone: a missing exact-alarm permission, which
 * turns a 5:12 adhan into "some time around 5:12", and ColorOS, which freezes apps
 * that are not allowed to run in the background. Both are shown here with the button
 * that fixes them, and the next alarm time is printed so it can be checked by eye.
 */
public class AlarmHealthActivity extends Activity {
    private static final String[] PRAYERS = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};
    private SharedPreferences prefs;
    private LinearLayout statusBox;
    private TextView nextAlarm;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        AppThemeColors.apply(this);
        prefs = getSharedPreferences("zad_reminders", MODE_PRIVATE);
        build();
    }

    private int dp(float n) { return (int) (n * getResources().getDisplayMetrics().density + .5f); }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTextDirection(TextView.TEXT_DIRECTION_RTL);
        view.setGravity(Gravity.RIGHT);
        if (bold) view.setTypeface(null, android.graphics.Typeface.BOLD);
        return view;
    }

    private void build() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(18), dp(16), dp(28));
        root.setBackgroundColor(AppThemeColors.bg(this));
        scroll.addView(root);

        TextView title = text("حالة التنبيهات", 23, AppThemeColors.text(this), true);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        statusBox = new LinearLayout(this);
        statusBox.setOrientation(LinearLayout.VERTICAL);
        statusBox.setPadding(dp(14), dp(14), dp(14), dp(14));
        android.graphics.drawable.GradientDrawable card = new android.graphics.drawable.GradientDrawable();
        card.setColor(AppThemeColors.surface(this));
        card.setCornerRadius(dp(16));
        statusBox.setBackground(card);
        LinearLayout.LayoutParams boxParams = new LinearLayout.LayoutParams(-1, -2);
        boxParams.topMargin = dp(16);
        root.addView(statusBox, boxParams);

        nextAlarm = text("", 15, AppThemeColors.text(this), true);
        nextAlarm.setPadding(0, dp(14), 0, dp(4));
        root.addView(nextAlarm);

        Button fixNotifications = new Button(this);
        fixNotifications.setText("السماح بالإشعارات");
        fixNotifications.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 2402);
            else openAppNotificationSettings();
        });
        root.addView(fixNotifications);

        Button fixExact = new Button(this);
        fixExact.setText("السماح بالتنبيهات الدقيقة");
        fixExact.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName())));
            } catch (Exception error) {
                openAppNotificationSettings();
            }
        });
        root.addView(fixExact);

        Button fixBattery = new Button(this);
        fixBattery.setText("إلغاء تحسين البطارية لنداء");
        fixBattery.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
            } catch (Exception error) {
                try {
                    startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                } catch (Exception ignored) {}
            }
        });
        root.addView(fixBattery);

        Button testIqama = new Button(this);
        testIqama.setText("جرّب صوت الإقامة");
        testIqama.setOnClickListener(v -> {
            try {
                ReminderAudioService.play(this, "iqama", "الإقامة");
            } catch (Exception error) {
                android.widget.Toast.makeText(this, "تعذر تشغيل صوت الإقامة", android.widget.Toast.LENGTH_SHORT).show();
            }
        });
        root.addView(testIqama);

        Button rearm = new Button(this);
        rearm.setText("إعادة تسليح كل التنبيهات الآن");
        rearm.setOnClickListener(v -> {
            sendBroadcast(new Intent(Intent.ACTION_BOOT_COMPLETED).setClass(this, BootReceiver.class));
            refresh();
        });
        root.addView(rearm);

        TextView guideTitle = text("حتى لا يوقف النظام التنبيهات (ColorOS / Oppo)", 17, AppThemeColors.text(this), true);
        guideTitle.setPadding(0, dp(22), 0, dp(6));
        root.addView(guideTitle);
        TextView guide = text(
                "١. الإعدادات ← التطبيقات ← إدارة التطبيقات ← نداء ← استخدام البطارية ← «السماح بالنشاط في الخلفية».\n" +
                "٢. الإعدادات ← التطبيقات ← إدارة التطبيقات ← نداء ← التشغيل التلقائي ← شغّله.\n" +
                "٣. الإعدادات ← البطارية ← تحسين استخدام البطارية ← نداء ← «لا تُحسِّن» (أو «غير مقيّد»).\n" +
                "٤. من قائمة التطبيقات المفتوحة: اسحب كارت نداء لأسفل ثم اضغط «قفل».\n" +
                "بعد كل تحديث للنظام راجع هذه الخطوات، لأنها تعود إلى وضعها.",
                14, AppThemeColors.muted(this), false);
        guide.setLineSpacing(dp(6), 1f);
        guide.setTextIsSelectable(true);
        root.addView(guide);

        setContentView(AppTabs.wrap(this, scroll, "more"));
    }

    private void openAppNotificationSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(intent);
        } catch (Exception error) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        refresh();
    }

    private void refresh() {
        if (statusBox == null) return;
        statusBox.removeAllViews();
        NotificationManager notifications = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        boolean canNotify = notifications != null && notifications.areNotificationsEnabled();
        statusBox.addView(line(canNotify, canNotify ? "الإشعارات مسموحة." : "الإشعارات ممنوعة: لن يظهر أي تنبيه حتى تسمح بها من الزر أسفل الشاشة."));

        boolean exact = true;
        if (Build.VERSION.SDK_INT >= 31) {
            AlarmManager manager = (AlarmManager) getSystemService(ALARM_SERVICE);
            exact = manager != null && manager.canScheduleExactAlarms();
        }
        statusBox.addView(line(exact, exact
                ? "التنبيهات الدقيقة مسموحة: الأذان والتذكيرات يضربون في الدقيقة المحددة."
                : "التنبيهات الدقيقة غير مسموحة: النظام سيؤخر التنبيه إلى أقرب نافذة سماح له، وقد يتأخر دقائق. اسمح بها من الزر أسفل الشاشة."));

        boolean batteryFree = true;
        if (Build.VERSION.SDK_INT >= 23) {
            android.os.PowerManager power = (android.os.PowerManager) getSystemService(POWER_SERVICE);
            batteryFree = power != null && power.isIgnoringBatteryOptimizations(getPackageName());
        }
        statusBox.addView(line(batteryFree, batteryFree
                ? "تحسين البطارية متوقف لنداء: النظام مش هيقيّد التطبيق في الخلفية."
                : "تحسين البطارية شغال على نداء: النظام ممكن يقيّد التطبيق ويأخر الأذان أو يمنعه. أوقفه من الزر أسفل الشاشة (وإن لم يفتح، اختَر «غير مقيّد» من إعدادات البطارية)."));

        if (Build.VERSION.SDK_INT >= 26 && notifications != null) {
            for (String channelId : new String[]{"zad_iqama_v2", "zad_iqama_v2_playback"}) {
                android.app.NotificationChannel iqamaChannel = notifications.getNotificationChannel(channelId);
                if (iqamaChannel == null) {
                    statusBox.addView(line(false, "قناة تنبيه الإقامة (" + channelId + ") لم تُنشأ بعد: افتح التطبيق مرة أخرى أو أعد تسليح التنبيهات."));
                } else if (iqamaChannel.getImportance() == NotificationManager.IMPORTANCE_NONE) {
                    statusBox.addView(line(false, "قناة الإقامة مكتومة من إعدادات إشعارات النظام (" + channelId + "): افتح إشعارات نداء ← الإقامة وشغّلها، وإلا مش هتسمع صوت الإقامة."));
                }
            }
            android.app.NotificationChannel mainChannel = notifications.getNotificationChannel("zad_iqama_v2");
            android.app.NotificationChannel companion = notifications.getNotificationChannel("zad_iqama_v2_playback");
            boolean bothOk = mainChannel != null && companion != null
                    && mainChannel.getImportance() != NotificationManager.IMPORTANCE_NONE
                    && companion.getImportance() != NotificationManager.IMPORTANCE_NONE;
            if (bothOk) statusBox.addView(line(true, "تنبيه الإقامة مسموح."));
        }

        long next = nextAlarmTime();
        if (next <= 0) {
            nextAlarm.setText("لا يوجد تنبيه مسجّل الآن. اضغط «إعادة تسليح كل التنبيهات» أو اضغط «تطبيق» في شاشة المواقيت.");
        } else {
            SimpleDateFormat format = new SimpleDateFormat("EEEE d MMMM — hh:mm a", new Locale("ar"));
            long minutes = Math.max(0, (next - System.currentTimeMillis()) / 60000L);
            nextAlarm.setText("أقرب تنبيه: " + format.format(new Date(next)) + "  (بعد " + minutes + " دقيقة)");
        }
    }

    private TextView line(boolean ok, String message) {
        TextView view = text((ok ? "✓  " : "✕  ") + message, 14, ok ? AppThemeColors.text(this) : android.graphics.Color.rgb(190, 70, 60), false);
        view.setPadding(0, 0, 0, dp(8));
        view.setLineSpacing(dp(4), 1f);
        return view;
    }

    private long nextAlarmTime() {
        long now = System.currentTimeMillis();
        long best = 0;
        for (String prayer : PRAYERS) {
            if (!prefs.getBoolean("prayer_enabled_" + prayer, true)) continue;
            long at = prefs.getLong("prayer_" + prayer, 0L);
            if (at > now && (best == 0 || at < best)) best = at;
        }
        for (String prayer : PRAYERS) {
            long at = prefs.getLong("iqama_at_" + prayer, 0L);
            if (at > now && (best == 0 || at < best)) best = at;
        }
        for (String key : new String[]{"morning", "evening", "qiyam"}) {
            if (!prefs.getBoolean(key + "_enabled", false)) continue;
            java.util.Calendar next = java.util.Calendar.getInstance();
            next.set(java.util.Calendar.HOUR_OF_DAY, prefs.getInt(key + "_hour", 7));
            next.set(java.util.Calendar.MINUTE, prefs.getInt(key + "_minute", 0));
            next.set(java.util.Calendar.SECOND, 0);
            next.set(java.util.Calendar.MILLISECOND, 0);
            if (next.getTimeInMillis() <= now) next.add(java.util.Calendar.DAY_OF_YEAR, 1);
            long at = next.getTimeInMillis();
            if (best == 0 || at < best) best = at;
        }
        return best;
    }
}
