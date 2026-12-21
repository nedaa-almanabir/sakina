package com.zad.almoslem;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything that is not one of the five main destinations lives here, grouped so a
 * section can be found at a glance instead of scrolling one long list of cards.
 */
public class MoreActivity extends Activity {

    private int dp(float n) { return Ui.dp(this, n); }

    private void open(Class<?> target) { startActivity(new Intent(this, target)); }

    @Override
    public void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        AppThemeColors.apply(this);
        build();
    }

    private void build() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 26));
        root.setBackgroundColor(Ui.bg(this));
        scroll.addView(root);

        TextView title = Ui.text(this, "المزيد", 22, Ui.ink(this), true);
        title.setOnLongClickListener(v -> { startActivity(new Intent(this, AdminActivity.class)); return true; });
        root.addView(title);
        TextView subtitle = Ui.text(this, "كل خدمات نداء مرتّبة في مكان واحد", 12, Ui.muted(this), false);
        LinearLayout.LayoutParams subtitleLp = new LinearLayout.LayoutParams(-1, -2);
        subtitleLp.topMargin = dp(4);
        root.addView(subtitle, subtitleLp);

        root.addView(Ui.sectionTitle(this, "الصلاة والأذان"));
        List<View> prayer = new ArrayList<>();
        prayer.add(Ui.tile(this, "prayer", "مواقيت الصلاة", () -> open(PrayerDashboardActivity.class)));
        prayer.add(Ui.tile(this, "azkar", "الأذان والتنبيهات", () -> open(AdhanSettingsActivity.class)));
        prayer.add(Ui.tile(this, "calendar", "خلفيات شاشة الأذان", () -> open(AdhanWallpaperSettingsActivity.class)));
        prayer.add(Ui.tile(this, "more", "التنبيهات اليومية", () -> open(DailyReminderSettingsActivity.class)));
        Ui.grid(root, prayer, 2, 10);
        addPowerSaver(root);

        root.addView(Ui.sectionTitle(this, "القرآن والذكر"));
        List<View> quran = new ArrayList<>();
        quran.add(Ui.tile(this, "mushaf", "المصحف الشريف", () -> open(MushafPageActivity.class)));
        quran.add(Ui.tile(this, "listening", "استماع القرآن", () -> open(QuranListeningActivity.class)));
        quran.add(Ui.tile(this, "azkar", "مكتبة الأذكار", () -> open(AzkarActivity.class)));
        quran.add(Ui.tile(this, "azkar", "وردي اليومي", () -> open(DailyWirdActivity.class)));
        quran.add(Ui.tile(this, "calendar", "ورد يوم الجمعة", () -> open(FridayWirdActivity.class)));
        quran.add(Ui.tile(this, "mushaf", "ختمة القرآن", () -> open(KhatmaActivity.class)));
        quran.add(Ui.tile(this, "more", "حلقة الذكر", () -> open(CircleActivity.class)));
        Ui.grid(root, quran, 2, 10);

        root.addView(Ui.sectionTitle(this, "الصوتيات"));
        List<View> audio = new ArrayList<>();
        audio.add(Ui.tile(this, "radio", "إذاعة القرآن", () -> open(RadioActivity.class)));
        audio.add(Ui.tile(this, "listening", "الرقية الشرعية", () -> open(RuqyahActivity.class)));
        audio.add(Ui.tile(this, "listening", "الابتهالات والإنشاد", () -> open(AudioLibraryActivity.class)));
        Ui.grid(root, audio, 2, 10);

        root.addView(Ui.sectionTitle(this, "خدمات إسلامية"));
        List<View> services = new ArrayList<>();
        services.add(Ui.tile(this, "prayer", "بوصلة القبلة", () -> open(QiblaActivity.class)));
        services.add(Ui.tile(this, "mushaf", "المكتبة الإسلامية", () -> open(FaithLibraryActivity.class)));
        services.add(Ui.tile(this, "calendar", "التقويم الهجري", () -> open(CalendarActivity.class)));
        services.add(Ui.tile(this, "ramadan", "رمضان", () -> open(RamadanActivity.class)));
        services.add(Ui.tile(this, "tasbeeh", "السبحة الإلكترونية", () -> open(TasbeehActivity.class)));
        services.add(Ui.tile(this, "more", "الوقفات الإيمانية", () -> open(FaithReflectionsActivity.class)));
        Ui.grid(root, services, 2, 10);

        List<String[]> extra = AppTabs.contentTabs(this);
        if (!extra.isEmpty()) {
            root.addView(Ui.sectionTitle(this, "أقسام إضافية"));
            List<View> extraTiles = new ArrayList<>();
            for (String[] tab : extra) {
                final String key = tab[0];
                final String label = tab[1];
                final String icon = tab[2];
                extraTiles.add(Ui.tile(this, "more", label, () -> {
                    Intent in = new Intent(this, CustomTabActivity.class);
                    in.putExtra("tab_id", key);
                    in.putExtra("tab_title", label);
                    in.putExtra("tab_icon", icon);
                    startActivity(in);
                }));
            }
            Ui.grid(root, extraTiles, 2, 10);
        }

        root.addView(Ui.sectionTitle(this, "الإعدادات"));
        List<View> settings = new ArrayList<>();
        settings.add(Ui.tile(this, "more", "حالة التنبيهات", () -> open(AlarmHealthActivity.class)));
        settings.add(Ui.tile(this, "home", "اللغة والثيم", () -> open(LanguageSettingsActivity.class)));
        Ui.grid(root, settings, 2, 10);

        setContentView(AppTabs.wrap(this, scroll, "more"));
    }

    private void addPowerSaver(LinearLayout root) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(Ui.card(this));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.addView(Ui.text(this, "وضع توفير الطاقة", 14.5f, Ui.ink(this), true));
        TextView desc = Ui.text(this, "يهدّي أصوات التذكيرات ويخفض صوت الأذان", 11.5f, Ui.muted(this), false);
        LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(-1, -2);
        descLp.topMargin = dp(3);
        body.addView(desc, descLp);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(0, -2, 1f);
        bodyLp.setMarginEnd(dp(10));
        card.addView(body, bodyLp);

        Switch toggle = new Switch(this);
        android.content.SharedPreferences prefs = getSharedPreferences("zad_reminders", MODE_PRIVATE);
        toggle.setChecked(prefs.getBoolean("power_saver_enabled", false));
        toggle.setOnCheckedChangeListener((button, enabled) -> {
            prefs.edit().putBoolean("power_saver_enabled", enabled).apply();
            if (enabled) ReminderAudioService.stop(this);
            Toast.makeText(this, enabled ? "تم تفعيل وضع توفير الطاقة" : "تم إيقاف وضع توفير الطاقة", Toast.LENGTH_SHORT).show();
        });
        card.addView(toggle, new LinearLayout.LayoutParams(-2, -2));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        root.addView(card, lp);
    }
}
