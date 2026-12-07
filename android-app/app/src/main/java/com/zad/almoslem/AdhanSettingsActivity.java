package com.zad.almoslem;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Locale;

/**
 * What happens at each prayer, decided by the user instead of by one global setting.
 *
 * Four choices per prayer - full adhan, short adhan, silent, nothing - plus an optional
 * iqama reminder whose gap from the adhan the user sets. Everything is saved the moment it
 * is changed; the alarms themselves keep running either way, so a change here takes effect
 * at the next prayer without re-arming anything.
 */
public class AdhanSettingsActivity extends Activity {
    private static final String[] PRAYERS = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};
    private static final String[] MODES = {"full", "short", "silent", "none"};
    private static final String[] MODE_LABELS = {"أذان كامل", "أذان قصير", "صامت", "بلا تنبيه"};
    private SharedPreferences prefs;

    private int dp(float n) { return (int) (n * getResources().getDisplayMetrics().density + .5f); }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.RIGHT);
        view.setTextDirection(View.TEXT_DIRECTION_RTL);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        AppThemeColors.apply(this);
        prefs = getSharedPreferences("zad_reminders", MODE_PRIVATE);
        build();
    }

    private void build() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(14), dp(14), dp(24));
        root.setBackgroundColor(AppThemeColors.bg(this));
        scroll.addView(root);

        TextView title = label("الأذان والتنبيهات", 23, AppThemeColors.text(this), true);
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        TextView intro = label("لكل صلاة ما يناسبها. اختر ما يحدث عند دخول الوقت، وحدّد إن أردت تذكيرًا للإقامة بعدد الدقائق بين الأذان والإقامة.", 12, AppThemeColors.muted(this), false);
        intro.setPadding(0, dp(6), 0, dp(12));
        root.addView(intro);

        root.addView(nextPrayerSwitch());

        for (String prayer : PRAYERS) root.addView(card(prayer));

        TextView note = label("التنبيهات تُضبط على هاتفك مباشرة وتعمل بدون إنترنت. إن كان وضع توفير الطاقة مفعّلًا يصبح الأذان إشعارًا صامتًا حتى توقفه.", 11, AppThemeColors.muted(this), false);
        note.setPadding(0, dp(14), 0, 0);
        root.addView(note);
        setContentView(AppTabs.wrap(this, scroll, "more"));
    }

    private LinearLayout nextPrayerSwitch() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(AppThemeColors.surface(this));
        bg.setCornerRadius(dp(15));
        card.setBackground(bg);

        final android.widget.Switch toggle = new android.widget.Switch(this);
        toggle.setText("إشعار الصلاة القادمة");
        toggle.setTextSize(15);
        toggle.setTextColor(AppThemeColors.text(this));
        toggle.setChecked(prefs.getBoolean("next_prayer_notification_enabled", false));
        card.addView(toggle);
        TextView hint = label("إشعار ثابت في شريط الإشعارات يعرض الصلاة القادمة ووقتها والوقت الباقي عليها، بدون صوت ولا اهتزاز. لا يمكن سحبه بعيدًا ما دام مفعّلًا، ويختفي فورًا عند إيقافه.", 12, AppThemeColors.muted(this), false);
        hint.setPadding(0, dp(4), 0, 0);
        card.addView(hint);
        toggle.setOnCheckedChangeListener((button, checked) -> {
            prefs.edit().putBoolean("next_prayer_notification_enabled", checked).apply();
            NextPrayerNotification.update(AdhanSettingsActivity.this);
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(10);
        card.setLayoutParams(lp);
        return card;
    }

    private LinearLayout card(final String prayer) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(AppThemeColors.surface(this));
        bg.setCornerRadius(dp(15));
        card.setBackground(bg);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = label(prayer, 17, AppThemeColors.text(this), true);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        header.addView(name);
        TextView time = label(savedTime(prayer), 13, AppThemeColors.muted(this), false);
        header.addView(time);
        card.addView(header);

        final RadioGroup group = new RadioGroup(this);
        group.setOrientation(RadioGroup.HORIZONTAL);
        group.setPadding(0, dp(6), 0, 0);
        final RadioButton[] buttons = new RadioButton[MODES.length];
        for (int i = 0; i < MODES.length; i++) {
            RadioButton button = new RadioButton(this);
            button.setId(View.generateViewId());
            button.setText(MODE_LABELS[i]);
            button.setTextSize(12);
            button.setButtonTintList(android.content.res.ColorStateList.valueOf(AppThemeColors.primary(this)));
            buttons[i] = button;
            group.addView(button, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        String saved = ReminderReceiver.prayerMode(prefs, prayer);
        for (int i = 0; i < MODES.length; i++) if (MODES[i].equals(saved)) group.check(buttons[i].getId());
        group.setOnCheckedChangeListener((g, id) -> {
            for (int i = 0; i < buttons.length; i++) {
                if (buttons[i].getId() == id) {
                    prefs.edit()
                            .putString("prayer_mode_" + prayer, MODES[i])
                            // Keep the older switch in step: it decides whether an alarm is
                            // scheduled at all, and "بلا تنبيه" means no alarm is wanted.
                            .putBoolean("prayer_enabled_" + prayer, !"none".equals(MODES[i]))
                            .apply();
                    ReminderReceiver.refreshPrayer(AdhanSettingsActivity.this, prayer);
                    ReminderReceiver.refreshIqama(AdhanSettingsActivity.this, prayer);
                    return;
                }
            }
        });
        card.addView(group);

        final LinearLayout iqamaRow = new LinearLayout(this);
        iqamaRow.setOrientation(LinearLayout.HORIZONTAL);
        iqamaRow.setGravity(Gravity.CENTER_VERTICAL);
        iqamaRow.setPadding(0, dp(8), 0, 0);
        final CheckBox iqama = new CheckBox(this);
        iqama.setText("تذكير الإقامة");
        iqama.setTextSize(13);
        iqama.setTextColor(AppThemeColors.text(this));
        iqama.setChecked(prefs.getBoolean("iqama_enabled_" + prayer, false));
        iqamaRow.addView(iqama, new LinearLayout.LayoutParams(0, -2, 1f));

        final LinearLayout stepper = new LinearLayout(this);
        stepper.setOrientation(LinearLayout.HORIZONTAL);
        stepper.setGravity(Gravity.CENTER_VERTICAL);
        final TextView minutesValue = label(String.valueOf(prefs.getInt("iqama_minutes_" + prayer, 15)), 15, AppThemeColors.text(this), true);
        minutesValue.setGravity(Gravity.CENTER);
        Button minus = smallButton("−");
        Button plus = smallButton("+");
        stepper.addView(minus);
        stepper.addView(minutesValue, new LinearLayout.LayoutParams(dp(38), -2));
        stepper.addView(plus);
        TextView unit = label("دقيقة", 12, AppThemeColors.muted(this), false);
        unit.setPadding(dp(6), 0, 0, 0);
        stepper.addView(unit);
        iqamaRow.addView(stepper);
        card.addView(iqamaRow);

        View.OnClickListener step = v -> {
            int current = prefs.getInt("iqama_minutes_" + prayer, 15);
            int delta = v == minus ? -1 : 1;
            int updated = Math.max(1, Math.min(60, current + delta));
            prefs.edit().putInt("iqama_minutes_" + prayer, updated).apply();
            minutesValue.setText(String.valueOf(updated));
            ReminderReceiver.refreshIqama(this, prayer);
        };
        minus.setOnClickListener(step);
        plus.setOnClickListener(step);

        stepper.setVisibility(iqama.isChecked() ? View.VISIBLE : View.GONE);
        iqama.setOnCheckedChangeListener((button, checked) -> {
            prefs.edit().putBoolean("iqama_enabled_" + prayer, checked).apply();
            stepper.setVisibility(checked ? View.VISIBLE : View.GONE);
            ReminderReceiver.refreshIqama(this, prayer);
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(10);
        card.setLayoutParams(lp);
        return card;
    }

    private Button smallButton(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(16);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(0, 0, 0, 0);
        button.setLayoutParams(new LinearLayout.LayoutParams(dp(38), dp(34)));
        return button;
    }

    private String savedTime(String prayer) {
        int hour = prefs.getInt("native_time_hour_" + prayer, -1);
        int minute = prefs.getInt("native_time_minute_" + prayer, 0);
        if (hour < 0) return "الوقت غير محدد بعد";
        if (prefs.getBoolean("prayer_time_format_24", true)) return String.format(Locale.getDefault(), "%02d:%02d", hour, minute);
        int h = hour % 12;
        if (h == 0) h = 12;
        return String.format(Locale.getDefault(), "%d:%02d %s", h, minute, hour < 12 ? "ص" : "م");
    }
}
