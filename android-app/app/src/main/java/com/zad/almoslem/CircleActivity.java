package com.zad.almoslem;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * «حلقة الذكر»: a group khatma. One person opens the circle and gets an invite code, everyone
 * who enters the code is in, the portions are split between them, and every member ticks what
 * they read. No sheikh, no student, no approval, no audio.
 *
 * The screen only knows {@link CircleRepository}. Signed out it reads and writes this phone;
 * signed in it reads and writes the server. Which one is decided in {@link CircleRepositories}.
 */
public class CircleActivity extends Activity {

    private CircleRepository repo;
    private LinearLayout body;
    private String openCircleId;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        AppThemeColors.apply(this);
        repo = CircleRepositories.forContext(this);
        if (getIntent() != null) openCircleId = getIntent().getStringExtra("circle_id");
        build();
    }

    @Override protected void onResume() {
        super.onResume();
        // Signing in or out in AccountActivity changes which store this screen talks to.
        CircleRepository current = CircleRepositories.forContext(this);
        if (current.isRemote() != repo.isRemote()) {
            repo = current;
            openCircleId = null;
            refresh();
        }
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

    private Button button(String text) {
        Button b = new Button(this);
        b.setText(text);
        return b;
    }

    private void build() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(14), dp(14), dp(28));
        root.setBackgroundColor(AppThemeColors.bg(this));
        scroll.addView(root);

        TextView title = label("حلقة الذكر", 24, AppThemeColors.text(this), true);
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        TextView sub = label("ختمة جماعية: حد يفتح الحلقة، الباقي يدخلوا بالكود، والأجزاء تتقسم عليكم، وكل واحد يعلّم اللي قرأه.", 13, AppThemeColors.muted(this), false);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(6), 0, dp(14));
        root.addView(sub);

        accountBox(root);

        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        root.addView(body);

        setContentView(AppTabs.wrap(this, scroll, "more"));
        refresh();
    }

    // ---- account strip ----

    private void accountBox(LinearLayout root) {
        LinearLayout b = box(root);
        if (repo.isRemote()) {
            String me = repo.myName();
            b.addView(label("متصل بالحساب" + (me.isEmpty() ? "" : ": " + me), 14, AppThemeColors.text(this), true));
            b.addView(label("الحلقات هنا محفوظة على السيرفر، وأي حد يدخل بالكود بيشوفها من تليفونه.", 12, AppThemeColors.muted(this), false));
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            Button account = button("الحساب");
            account.setOnClickListener(v -> startActivity(new Intent(this, AccountActivity.class)));
            row.addView(account, new LinearLayout.LayoutParams(0, -2, 1f));
            Button out = button("خروج");
            out.setOnClickListener(v -> {
                CircleRepositories.signOut(this);
                repo = CircleRepositories.forContext(this);
                openCircleId = null;
                build();
            });
            row.addView(out, new LinearLayout.LayoutParams(0, -2, 1f));
            b.addView(row);
        } else {
            b.addView(label("من غير حساب", 14, AppThemeColors.text(this), true));
            b.addView(label("تقدر تفتح حلقة على تليفونك وتسجّل أورادك. عشان حد تاني يدخل بالكود، لازم تسجيل دخول — الحلقة تبقى على السيرفر.", 12, AppThemeColors.muted(this), false));
            Button signIn = button("تسجيل الدخول أو حساب جديد");
            signIn.setOnClickListener(v -> startActivity(new Intent(this, AccountActivity.class)));
            b.addView(signIn);
        }
    }

    // ---- body ----

    private void refresh() {
        if (body == null) return;
        body.removeAllViews();
        if (openCircleId != null) renderDetail();
        else renderList();
    }

    private void renderList() {
        body.addView(label("بنجيب الحلقات…", 13, AppThemeColors.muted(this), false));
        repo.listMine((circles, error) -> {
            body.removeAllViews();
            List<Circle> list = circles == null ? new ArrayList<Circle>() : circles;

            if (error != null && list.isEmpty()) {
                LinearLayout b = box(body);
                b.addView(label("مش قادر أجيب الحلقات", 15, AppThemeColors.text(this), true));
                b.addView(label(error, 12, AppThemeColors.muted(this), false));
            }

            CircleNotifier.check(this, list);
            if (!list.isEmpty()) profileBox(list);

            if (list.isEmpty()) {
                LinearLayout b = box(body);
                b.addView(label("مفيش حلقات لسه", 16, AppThemeColors.text(this), true));
                b.addView(label("افتح حلقة جديدة وابعت الكود لأصحابك، أو ادخل بكود حد بعتلك.", 12, AppThemeColors.muted(this), false));
            } else {
                for (Circle circle : list) listRow(circle);
            }

            createBox();
            joinBox();
        });
    }

    private void listRow(final Circle circle) {
        LinearLayout b = box(body);
        String name = circle.name == null || circle.name.isEmpty() ? "حلقة الذكر" : circle.name;
        b.addView(label(name, 17, AppThemeColors.text(this), true));
        int done = circle.doneCount();
        int total = circle.totalPortions();
        b.addView(label("خلصتوا " + done + " من " + total + " ورد (" + circle.percent() + "%)", 13, AppThemeColors.primary(this), true));
        b.addView(label(circle.members.size() + " عضو · ورد كل واحد " + (circle.members.isEmpty() ? 0 : total / circle.members.size()) + " تقريبًا", 12, AppThemeColors.muted(this), false));
        Button open = button("افتح الحلقة");
        open.setOnClickListener(v -> {
            openCircleId = circle.id;
            refresh();
        });
        b.addView(open);
    }

    /** How many circles this person is in, and how many of them finished. Counted on the phone. */
    private void profileBox(List<Circle> circles) {
        int finished = 0;
        for (Circle circle : circles) if (circle.finished()) finished++;
        LinearLayout b = box(body);
        b.addView(label("شاركت في " + circles.size() + " حلقة، خلّصت " + finished, 15, AppThemeColors.text(this), true));
        if (finished > 0) b.addView(label("تقبّل الله منك.", 12, AppThemeColors.muted(this), false));
    }

    private void createBox() {
        LinearLayout b = box(body);
        b.addView(label("حلقة جديدة", 16, AppThemeColors.text(this), true));
        b.addView(label("اكتب اسم الحلقة وعدد الأيام، وهيطلعلك كود تدعو بيه أصحابك.", 12, AppThemeColors.muted(this), false));

        final EditText nameInput = new EditText(this);
        nameInput.setHint("اسم الحلقة (مثال: ختمة الشهر)");
        nameInput.setTextSize(15);
        nameInput.setTextDirection(View.TEXT_DIRECTION_RTL);
        b.addView(nameInput);

        final EditText daysInput = new EditText(this);
        daysInput.setHint("عدد الأيام (٣٠ مثلًا)");
        daysInput.setTextSize(15);
        daysInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        b.addView(daysInput);

        Button create = button("افتح الحلقة");
        create.setOnClickListener(v -> {
            int days;
            try {
                days = Integer.parseInt(daysInput.getText().toString().trim());
            } catch (Exception e) {
                days = 30;
            }
            if (days < 1 || days > 365) {
                Toast.makeText(this, "عدد الأيام من 1 إلى 365", Toast.LENGTH_SHORT).show();
                return;
            }
            final int chosen = days;
            final String name = nameInput.getText().toString().trim();
            repo.create(name, chosen, (circle, error) -> {
                if (circle == null) {
                    Toast.makeText(this, error == null ? "مش قادر أفتح الحلقة." : error, Toast.LENGTH_LONG).show();
                    return;
                }
                openCircleId = circle.id;
                refresh();
            });
        });
        b.addView(create);
    }

    private void joinBox() {
        LinearLayout b = box(body);
        b.addView(label("عندك كود دعوة؟", 16, AppThemeColors.text(this), true));
        final EditText codeInput = new EditText(this);
        codeInput.setHint("الكود (٦ حروف وأرقام)");
        codeInput.setTextSize(17);
        codeInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        b.addView(codeInput);
        Button join = button("ادخل الحلقة");
        join.setOnClickListener(v -> {
            String code = codeInput.getText().toString().trim();
            if (code.isEmpty()) {
                Toast.makeText(this, "اكتب الكود الأول", Toast.LENGTH_SHORT).show();
                return;
            }
            repo.join(code, (circle, error) -> {
                if (circle == null) {
                    Toast.makeText(this, error == null ? "مش قادر أدخل الحلقة." : error, Toast.LENGTH_LONG).show();
                    return;
                }
                openCircleId = circle.id;
                refresh();
            });
        });
        b.addView(join);
    }

    // ---- one circle ----

    private void renderDetail() {
        final String circleId = openCircleId;
        body.addView(label("بنجيب الحلقة…", 13, AppThemeColors.muted(this), false));
        repo.load(circleId, (circle, error) -> {
            body.removeAllViews();
            if (circle == null) {
                LinearLayout b = box(body);
                b.addView(label("مش قادر أفتح الحلقة", 15, AppThemeColors.text(this), true));
                b.addView(label(error == null ? "" : error, 12, AppThemeColors.muted(this), false));
                Button back = button("رجوع للحلقات");
                back.setOnClickListener(v -> {
                    openCircleId = null;
                    refresh();
                });
                b.addView(back);
                return;
            }
            detailHeader(circle);
            if (circle.finished()) finishedBox(circle);
            progressBox(circle);
            myPortionsBox(circle);
            membersBox(circle);
            distributionBox(circle);
            leaveBox(circle);
            CircleNotifier.check(this, java.util.Collections.singletonList(circle));
        });
    }

    private String dateText(long millis) {
        if (millis <= 0) return "—";
        try {
            return new SimpleDateFormat("d MMMM yyyy", new Locale("ar")).format(new Date(millis));
        } catch (Exception error) {
            return new SimpleDateFormat("yyyy/MM/dd", Locale.US).format(new Date(millis));
        }
    }

    private void detailHeader(final Circle circle) {
        LinearLayout b = box(body);
        b.addView(label(circle.name == null || circle.name.isEmpty() ? "حلقة الذكر" : circle.name, 19, AppThemeColors.text(this), true));
        b.addView(label("الميعاد المتوقع للختم: " + dateText(circle.expectedEndAt()), 13, AppThemeColors.muted(this), false));

        b.addView(label("كود الدعوة", 13, AppThemeColors.muted(this), false));
        TextView code = label(circle.inviteCode == null || circle.inviteCode.isEmpty() ? "—" : circle.inviteCode, 30, AppThemeColors.primary(this), true);
        code.setGravity(Gravity.CENTER);
        code.setLetterSpacing(0.15f);
        b.addView(code);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button share = button("ابعت الكود");
        share.setOnClickListener(v -> shareCode(circle));
        row.addView(share, new LinearLayout.LayoutParams(0, -2, 1f));
        Button back = button("كل الحلقات");
        back.setOnClickListener(v -> {
            openCircleId = null;
            refresh();
        });
        row.addView(back, new LinearLayout.LayoutParams(0, -2, 1f));
        b.addView(row);
    }

    private void shareCode(Circle circle) {
        String code = circle.inviteCode == null ? "" : circle.inviteCode;
        String name = circle.name == null || circle.name.isEmpty() ? "حلقة الذكر" : circle.name;
        String text = "تعالى نختم القرآن مع بعض في «" + name + "» على تطبيق نداء.\nكود الدعوة: " + code;
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, text);
        try {
            startActivity(Intent.createChooser(send, "ابعت الكود"));
        } catch (Exception error) {
            Toast.makeText(this, "الكود: " + code, Toast.LENGTH_LONG).show();
        }
    }

    private void progressBox(Circle circle) {
        LinearLayout b = box(body);
        b.addView(label("تقدّم الحلقة", 15, AppThemeColors.muted(this), false));
        TextView percent = label(circle.percent() + "%", 32, AppThemeColors.primary(this), true);
        percent.setGravity(Gravity.CENTER);
        b.addView(percent);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(circle.totalPortions());
        bar.setProgress(circle.doneCount());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(12));
        lp.topMargin = dp(6);
        b.addView(bar, lp);
        b.addView(label("خلصتوا " + circle.doneCount() + " من " + circle.totalPortions() + " ورد", 13, AppThemeColors.text(this), false));
    }

    private void myPortionsBox(final Circle circle) {
        final String me = repo.myUid();
        LinearLayout b = box(body);
        List<Integer> mine = circle.portionsOf(me);
        b.addView(label("وردك: " + mine.size() + " ورد", 16, AppThemeColors.text(this), true));
        if (mine.isEmpty()) {
            b.addView(label("مفيش أوراد متخصصة لك في الحلقة دي.", 12, AppThemeColors.muted(this), false));
            return;
        }
        b.addView(label("علّم الورد لما تخلصه، ويفضل تعلّمه بعد ما تقرأه فعلًا.", 12, AppThemeColors.muted(this), false));
        for (final Integer portion : mine) {
            boolean done = circle.isDone(portion);
            String line = "ورد " + (portion + 1) + " · " + KhatmaStore.portion(portion, circle.days).label();
            Button tick = button((done ? "✓ خلصته · " : "علّم كخلصان · ") + line);
            tick.setAllCaps(false);
            if (done) tick.setTextColor(AppThemeColors.primary(this));
            tick.setOnClickListener(v -> repo.setDone(circle.id, portion, !circle.isDone(portion), (updated, error) -> {
                if (updated == null) {
                    Toast.makeText(this, error == null ? "مش قادر أسجّل الورد." : error, Toast.LENGTH_LONG).show();
                    return;
                }
                refresh();
            }));
            b.addView(tick);
        }
    }

    private void membersBox(Circle circle) {
        LinearLayout b = box(body);
        b.addView(label("المشاركين", 16, AppThemeColors.text(this), true));
        String me = repo.myUid();
        for (String uid : circle.membersOrdered(me)) {
            int assigned = circle.assignedTo(uid);
            int done = circle.doneBy(uid);
            String name = circle.nameOf(uid) + (uid.equals(me) ? " (أنت)" : "");
            String state = circle.finishedBy(uid) ? " · خلّص كل أوراده ✓" : "";
            TextView row = label(name + ": " + done + " من " + assigned + state, 14, AppThemeColors.text(this), false);
            row.setPadding(0, dp(6), 0, 0);
            b.addView(row);
        }
    }

    private void distributionBox(final Circle circle) {
        LinearLayout b = box(body);
        b.addView(label("توزيع الأوراد", 16, AppThemeColors.text(this), true));
        b.addView(label("كل ورد لصاحبه، واللي بيخلص بيتعلّم.", 12, AppThemeColors.muted(this), false));
        boolean owner = repo.myUid().equals(circle.ownerUid);
        for (int i = 0; i < circle.totalPortions(); i++) {
            final int portion = i;
            String ownerName = circle.nameOf(circle.ownerOf(portion));
            String state = circle.isDone(portion) ? " ✓" : "";
            TextView row = label("ورد " + (portion + 1) + ": " + ownerName + state, 13, AppThemeColors.text(this), false);
            row.setPadding(0, dp(5), 0, dp(5));
            if (owner) {
                row.setOnClickListener(v -> pickMember(circle, portion));
                row.setOnLongClickListener(v -> {
                    pickMember(circle, portion);
                    return true;
                });
            }
            b.addView(row);
        }
        if (owner) {
            b.addView(label("اضغط على أي ورد تنقله لعضو تاني.", 12, AppThemeColors.muted(this), false));
        }
    }

    private void pickMember(final Circle circle, final int portion) {
        final List<String> uids = new ArrayList<>(circle.members);
        final String[] names = new String[uids.size()];
        for (int i = 0; i < uids.size(); i++) names[i] = circle.nameOf(uids.get(i));
        new AlertDialog.Builder(this)
                .setTitle("ورد " + (portion + 1) + " لمين؟")
                .setItems(names, (dialog, which) -> repo.reassign(circle.id, portion, uids.get(which), (updated, error) -> {
                    if (updated == null) {
                        Toast.makeText(this, error == null ? "مش قادر أنقل الورد." : error, Toast.LENGTH_LONG).show();
                        return;
                    }
                    refresh();
                }))
                .setNegativeButton("رجوع", null)
                .show();
    }

    private void finishedBox(Circle circle) {
        LinearLayout b = box(body);
        TextView t = label("تمت ختمة الحلقة، تقبّل الله منكم.", 19, AppThemeColors.primary(this), true);
        t.setGravity(Gravity.CENTER);
        b.addView(t);
        b.addView(label("اللهم إني عبدك، ابن عبدك، ابن أمتك، ناصيتي بيدك، ماضٍ فيّ حكمك، عدل فيّ قضاؤك، أسألك بكل اسم هو لك، سميت به نفسك، أو أنزلته في كتابك، أو علمته أحدًا من خلقك، أو استأثرت به في علم الغيب عندك، أن تجعل القرآن ربيع قلبي، ونور صدري، وجلاء حزني، وذهاب همي.", 16, AppThemeColors.text(this), false));
        b.addView(label("المصدر: رواه أحمد، وصححه الألباني", 12, AppThemeColors.muted(this), false));
        b.addView(label("اللهم إني أعوذ بك من قلب لا يخشع، ومن دعاء لا يُسمع، ومن علم لا ينفع، ومن نفس لا تشبع.", 16, AppThemeColors.text(this), false));
        b.addView(label("المصدر: رواه مسلم", 12, AppThemeColors.muted(this), false));
    }

    private void leaveBox(final Circle circle) {
        LinearLayout b = box(body);
        boolean owner = repo.myUid().equals(circle.ownerUid);
        Button leave = button(owner ? "أقفل الحلقة" : "خروج من الحلقة");
        leave.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(owner ? "أقفل الحلقة؟" : "تخرج من الحلقة؟")
                .setMessage(owner
                        ? "الحلقة هتتشال من عندك، والباقي مش هيشوفوها."
                        : "هتخرج من الحلقة، وأورادك هتتوزع من جديد على الباقي.")
                .setPositiveButton("أيوه", (d, w) -> repo.leave(circle.id, (result, error) -> {
                    if (error != null) {
                        Toast.makeText(this, error, Toast.LENGTH_LONG).show();
                        return;
                    }
                    openCircleId = null;
                    refresh();
                }))
                .setNegativeButton("رجوع", null)
                .show());
        b.addView(leave);
    }
}
