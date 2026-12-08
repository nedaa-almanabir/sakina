package com.zad.almoslem;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/**
 * The Quran khatma: pick how many days, get a daily portion, mark what you finished, and see
 * the progress. The pages are the same pages the mushaf reader records, so a portion ticks
 * itself when its pages have been read, and marking it here records those pages.
 * Everything is on the phone and works offline with no account.
 */
public class KhatmaActivity extends Activity {

    private ProgressBar progressBar;
    private TextView percentText;
    private TextView metaText;
    private boolean firstResume = true;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        AppThemeColors.apply(this);
        KhatmaStore.refresh(this);
        build();
    }

    @Override protected void onResume() {
        super.onResume();
        // Pages may have been read in the mushaf while this screen was away.
        if (firstResume) {
            firstResume = false;
            return;
        }
        if (KhatmaStore.refresh(this)) {
            build();
            return;
        }
        if (KhatmaStore.isActive(this)) build();
    }

    private int dp(float n) { return (int) (n * getResources().getDisplayMetrics().density + .5f); }

    private TextView label(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.RIGHT);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        t.setLineSpacing(dp(4), 1.08f);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private LinearLayout box(LinearLayout root) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable d = new GradientDrawable();
        d.setColor(AppThemeColors.surface(this));
        d.setCornerRadius(dp(16));
        b.setBackground(d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(10);
        root.addView(b, lp);
        return b;
    }

    private void build() {
        progressBar = null;
        percentText = null;
        metaText = null;

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(14), dp(14), dp(28));
        root.setBackgroundColor(AppThemeColors.bg(this));
        scroll.addView(root);

        TextView title = label("ختمة القرآن", 24, AppThemeColors.text(this), true);
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        TextView sub = label("وردك اليومي من المصحف، محسوب من الصفحات اللي بتقرأها فعلًا.", 13, AppThemeColors.muted(this), false);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(6), 0, dp(14));
        root.addView(sub);

        if (KhatmaStore.isActive(this)) activeView(root);
        else if (KhatmaStore.justCompleted(this)) completedView(root);
        else setupView(root);

        groupLink(root);
        historyView(root);
        setContentView(AppTabs.wrap(this, scroll, "more"));
    }

    // ---- no plan yet ----

    private void setupView(LinearLayout root) {
        LinearLayout b = box(root);
        b.addView(label("في كام يوم تحب تختم؟", 17, AppThemeColors.text(this), true));
        TextView hint = label("التطبيق هيقسّم صفحات المصحف (604 صفحة) على الأيام اللي تختارها، ويعرضلك ورد النهاردة بالظبط: الصفحات والجزء اللي هي فيه. الختمة محفوظة على تليفونك وتشتغل من غير إنترنت.", 12, AppThemeColors.muted(this), false);
        hint.setPadding(0, dp(6), 0, dp(10));
        b.addView(hint);

        int pages = KhatmaStore.pagesRead(this);
        if (pages > 0) {
            TextView carried = label("عندك " + pages + " صفحة مسجّلة من قبل، وهتتحسب في الختمة دي. مش هتبدأ من صفر.", 12, AppThemeColors.primary(this), true);
            carried.setPadding(0, 0, 0, dp(8));
            b.addView(carried);
        }

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int d : KhatmaStore.SUGGESTED_DAYS) {
            final int chosen = d;
            Button btn = new Button(this);
            btn.setText(chosen + " يوم");
            btn.setOnClickListener(v -> startKhatma(chosen));
            row.addView(btn, new LinearLayout.LayoutParams(0, dp(46), 1f));
        }
        b.addView(row);

        LinearLayout custom = new LinearLayout(this);
        custom.setOrientation(LinearLayout.HORIZONTAL);
        custom.setPadding(0, dp(10), 0, 0);
        final EditText daysInput = new EditText(this);
        daysInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        daysInput.setHint("عدد أيام مخصص");
        daysInput.setTextSize(15);
        custom.addView(daysInput, new LinearLayout.LayoutParams(0, -2, 1f));
        Button customStart = new Button(this);
        customStart.setText("ابدأ");
        customStart.setOnClickListener(v -> {
            int d;
            try {
                d = Integer.parseInt(daysInput.getText().toString().trim());
            } catch (Exception e) {
                d = 0;
            }
            if (d < 1 || d > 365) {
                Toast.makeText(this, "اكتب عدد أيام من 1 إلى 365", Toast.LENGTH_SHORT).show();
                return;
            }
            startKhatma(d);
        });
        custom.addView(customStart, new LinearLayout.LayoutParams(dp(96), -2));
        b.addView(custom);
    }

    private void startKhatma(int dayCount) {
        KhatmaStore.start(this, dayCount);
        KhatmaReminderReceiver.scheduleNext(this);
        build();
    }

    // ---- active plan ----

    private void activeView(LinearLayout root) {
        final int days = KhatmaStore.days(this);
        final int todayIndex = KhatmaStore.todayIndex(this);
        final int doneCount = KhatmaStore.completedPortions(this);

        LinearLayout progress = box(root);
        progress.addView(label("تقدمك في الختمة", 15, AppThemeColors.muted(this), false));
        percentText = label(KhatmaStore.percent(this) + "%", 34, AppThemeColors.primary(this), true);
        percentText.setGravity(Gravity.CENTER);
        progress.addView(percentText);
        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(days);
        progressBar.setProgress(doneCount);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, dp(12));
        blp.topMargin = dp(6);
        progress.addView(progressBar, blp);
        metaText = label("", 13, AppThemeColors.text(this), false);
        metaText.setPadding(0, dp(8), 0, 0);
        progress.addView(metaText);
        updateMeta(days, doneCount);

        KhatmaStore.Portion today = KhatmaStore.portion(todayIndex, days);
        int todayPages = KhatmaStore.pagesDoneIn(this, todayIndex);
        LinearLayout todayBox = box(root);
        todayBox.addView(label("ورد النهاردة", 15, AppThemeColors.muted(this), false));
        todayBox.addView(label(today.label(), 21, AppThemeColors.text(this), true));
        todayBox.addView(label("قرأت " + todayPages + " من " + today.pageCount() + " صفحة", 13, AppThemeColors.primary(this), true));
        if (!KhatmaStore.portionDone(this, todayIndex)) {
            Button mark = new Button(this);
            mark.setText("تم الورد");
            mark.setOnClickListener(v -> {
                KhatmaStore.markPortion(this, todayIndex, true);
                afterChange(true);
            });
            todayBox.addView(mark);
        } else {
            todayBox.addView(label("خلصت ورد النهاردة، تقبّل الله.", 14, AppThemeColors.primary(this), true));
            if (todayIndex + 1 < days && !KhatmaStore.portionDone(this, todayIndex + 1)) {
                Button ahead = new Button(this);
                ahead.setText("علّم الورد اللي بعده");
                ahead.setOnClickListener(v -> {
                    KhatmaStore.markPortion(this, todayIndex + 1, true);
                    afterChange(true);
                });
                todayBox.addView(ahead);
            }
        }

        reminderView(root);

        LinearLayout list = box(root);
        list.addView(label("كل الأوراد", 15, AppThemeColors.muted(this), false));
        for (int i = 0; i < days; i++) {
            final int idx = i;
            KhatmaStore.Portion portion = KhatmaStore.portion(i, days);
            CheckBox cb = new CheckBox(this);
            String text = "ورد " + (i + 1) + ": " + portion.label();
            if (i == todayIndex) text = "ورد النهاردة · " + text;
            cb.setText(text);
            cb.setTextSize(14);
            cb.setChecked(KhatmaStore.portionDone(this, i));
            cb.setOnCheckedChangeListener((b, checked) -> {
                KhatmaStore.markPortion(this, idx, checked);
                afterChange(false);
            });
            list.addView(cb);
        }

        Button restart = new Button(this);
        restart.setText("ابدأ ختمة جديدة");
        restart.setOnClickListener(v -> confirmRestart());
        root.addView(restart);
    }

    /** Rebuilds only when the screen content changed, otherwise just moves the progress bar. */
    private void afterChange(boolean rebuild) {
        int days = KhatmaStore.days(this);
        int doneCount = KhatmaStore.completedPortions(this);
        if (KhatmaStore.refresh(this)) {
            KhatmaReminderReceiver.cancel(this);
            build();
            return;
        }
        if (rebuild) {
            build();
            return;
        }
        if (progressBar != null) progressBar.setProgress(doneCount);
        if (percentText != null) {
            percentText.setText(Math.min(100, (int) Math.round(doneCount * 100.0 / days)) + "%");
        }
        updateMeta(days, doneCount);
    }

    private void updateMeta(int days, int doneCount) {
        if (metaText == null) return;
        int remaining = KhatmaStore.remainingDays(this);
        int elapsed = KhatmaStore.elapsedDays(this);
        String s = "أنجزت " + doneCount + " من " + days + " ورد، وفاضل " + remaining + " يوم";
        if (elapsed > doneCount && remaining > 0) s = s + "، وفاتك " + (elapsed - doneCount) + " ورد";
        s = s + " · قرأت " + KhatmaStore.pagesRead(this) + " صفحة من المصحف";
        metaText.setText(s);
    }

    private void reminderView(LinearLayout root) {
        LinearLayout b = box(root);
        b.addView(label("تذكير بالورد", 15, AppThemeColors.muted(this), false));
        final Switch sw = new Switch(this);
        sw.setText("ذكّرني كل يوم بورد الختمة");
        sw.setTextSize(14);
        sw.setChecked(KhatmaStore.reminderEnabled(this));
        b.addView(sw);
        final Button time = new Button(this);
        time.setText("وقت التذكير: " + String.format(Locale.US, "%02d:%02d", KhatmaStore.reminderHour(this), KhatmaStore.reminderMinute(this)));
        b.addView(time);
        sw.setOnCheckedChangeListener((btn, checked) -> {
            KhatmaStore.setReminder(this, checked, KhatmaStore.reminderHour(this), KhatmaStore.reminderMinute(this));
            if (checked) KhatmaReminderReceiver.scheduleNext(this);
            else KhatmaReminderReceiver.cancel(this);
            Toast.makeText(this, checked ? "هيوصلك تذكير بالورد كل يوم في الوقت ده" : "اتوقف التذكير", Toast.LENGTH_SHORT).show();
        });
        time.setOnClickListener(v -> new TimePickerDialog(this, (picker, hour, minute) -> {
            KhatmaStore.setReminder(this, true, hour, minute);
            KhatmaReminderReceiver.scheduleNext(this);
            build();
        }, KhatmaStore.reminderHour(this), KhatmaStore.reminderMinute(this), true).show());
    }

    private void confirmRestart() {
        new AlertDialog.Builder(this)
                .setTitle("ختمة جديدة")
                .setMessage("هتبدأ ختمة جديدة من الأول، والصفحات المسجّلة في الختمة الحالية هتتصفّر. تاريخ ختماتك اللي خلصتها هيفضل محفوظ. تحب تبدأ؟")
                .setPositiveButton("ابدأ من جديد", (d, w) -> {
                    int dayCount = KhatmaStore.days(this);
                    KhatmaStore.startFresh(this, dayCount);
                    KhatmaReminderReceiver.scheduleNext(this);
                    build();
                })
                .setNegativeButton("رجوع", null)
                .show();
    }

    // ---- finished ----

    private void completedView(LinearLayout root) {
        LinearLayout b = box(root);
        TextView t = label("تمت الختمة، تقبّل الله منك.", 21, AppThemeColors.primary(this), true);
        t.setGravity(Gravity.CENTER);
        b.addView(t);
        TextView s = label("ختمة كاملة، وورد رجع لك أجر من قرأ وسمع.", 13, AppThemeColors.muted(this), false);
        s.setGravity(Gravity.CENTER);
        s.setPadding(0, dp(6), 0, 0);
        b.addView(s);

        duaa(root,
                "اللهم إني عبدك، ابن عبدك، ابن أمتك، ناصيتي بيدك، ماضٍ فيّ حكمك، عدل فيّ قضاؤك، أسألك بكل اسم هو لك، سميت به نفسك، أو أنزلته في كتابك، أو علمته أحدًا من خلقك، أو استأثرت به في علم الغيب عندك، أن تجعل القرآن ربيع قلبي، ونور صدري، وجلاء حزني، وذهاب همي.",
                "رواه أحمد، وصححه الألباني");
        duaa(root,
                "اللهم إني أعوذ بك من قلب لا يخشع، ومن دعاء لا يُسمع، ومن علم لا ينفع، ومن نفس لا تشبع.",
                "رواه مسلم");
        LinearLayout note = box(root);
        note.addView(label("الدعاء المشهور عند الختم («اللهم ارحمني بالقرآن واجعله لي إمامًا ونورًا وهدى ورحمة») لم يثبت مرفوعًا إلى النبي ﷺ، فاخترنا هنا أدعية ثابتة في الصحيح تدعو بها عند ختمك.", 12, AppThemeColors.muted(this), false));

        Button again = new Button(this);
        again.setText("ابدأ ختمة جديدة");
        again.setOnClickListener(v -> {
            KhatmaStore.clearJustCompleted(this);
            build();
        });
        root.addView(again);
    }

    private void duaa(LinearLayout root, String text, String source) {
        LinearLayout b = box(root);
        b.addView(label(text, 17, AppThemeColors.text(this), false));
        TextView src = label("المصدر: " + source, 12, AppThemeColors.muted(this), false);
        src.setPadding(0, dp(8), 0, 0);
        b.addView(src);
    }

    /** The optional group khatma; the individual one above never depends on it. */
    private void groupLink(LinearLayout root) {
        LinearLayout b = box(root);
        b.addView(label("حلقة الذكر (ختمة جماعية)", 16, AppThemeColors.text(this), true));
        b.addView(label("لو عايز تختم مع أصحابك، وتشوف كل واحد فيهم خلص إيه. اختيارية، ومش محتاجة الختمة الفردية ولا بتأثر عليها.", 12, AppThemeColors.muted(this), false));
        Button open = new Button(this);
        open.setText("افتح حلقة الذكر");
        open.setOnClickListener(v -> startActivity(new android.content.Intent(this, CircleActivity.class)));
        b.addView(open);
    }

    // ---- history ----

    private void historyView(LinearLayout root) {
        JSONArray arr = KhatmaStore.history(this);
        if (arr.length() == 0) return;
        LinearLayout b = box(root);
        b.addView(label("ختمات خلصتها: " + arr.length(), 16, AppThemeColors.text(this), true));
        for (int i = arr.length() - 1; i >= 0; i--) {
            JSONObject row = arr.optJSONObject(i);
            if (row == null) continue;
            String line = "ختمة في " + row.optInt("days", 0) + " يوم، من " + row.optString("start", "") + " إلى " + row.optString("end", "");
            TextView t = label(line, 13, AppThemeColors.muted(this), false);
            t.setPadding(0, dp(6), 0, 0);
            b.addView(t);
        }
    }
}
