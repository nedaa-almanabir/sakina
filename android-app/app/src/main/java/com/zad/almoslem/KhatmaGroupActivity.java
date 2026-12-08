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
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The optional group khatma: open one, share the code, everyone takes a share of the portions
 * and sees how far the others have got. The individual khatma stays the default and needs
 * nothing; this screen only talks to {@link KhatmaGroupRepository}, so the day the backend
 * arrives the screens do not change.
 */
public class KhatmaGroupActivity extends Activity {

    private KhatmaGroupRepository repo;
    private String meId;
    private String openCode;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        AppThemeColors.apply(this);
        repo = new LocalKhatmaGroupRepository(this);
        meId = repo.memberId();
        build();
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

    private Button button(LinearLayout parent, String text, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(listener);
        parent.addView(b);
        return b;
    }

    private void build() {
        ScrollView scroll = new ScrollView(this);
        final LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(14), dp(14), dp(28));
        root.setBackgroundColor(AppThemeColors.bg(this));
        scroll.addView(root);

        TextView title = label("الختمة الجماعية", 24, AppThemeColors.text(this), true);
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        TextView sub = label("اختيارية تمامًا. الختمة الفردية شغالة من غير أي حساب.", 13, AppThemeColors.muted(this), false);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(6), 0, dp(14));
        root.addView(sub);

        if (openCode == null) {
            repo.myGroups((groups, error) -> {
                if (isFinishing()) return;
                listView(root, groups == null ? new ArrayList<KhatmaGroup>() : groups);
                setContentView(AppTabs.wrap(this, scroll, "more"));
            });
        } else {
            repo.load(openCode, (group, error) -> {
                if (isFinishing()) return;
                if (group == null) {
                    openCode = null;
                    listView(root, new ArrayList<KhatmaGroup>());
                    if (error != null) Toast.makeText(this, error, Toast.LENGTH_LONG).show();
                } else {
                    detailView(root, group);
                }
                setContentView(AppTabs.wrap(this, scroll, "more"));
            });
        }
    }

    // ---- list ----

    private void listView(LinearLayout root, List<KhatmaGroup> groups) {
        LinearLayout intro = box(root);
        intro.addView(label("إيه الختمة الجماعية؟", 16, AppThemeColors.text(this), true));
        TextView hint = label("تفتح ختمة، وتطلع كود دعوة، وأصحابك يدخلوا الكود وياخد كل واحد نصيبه. كل واحد يشوف تقدمه وتقدم الباقي. الختمة الفردية مش محتاجة ده خالص.", 12, AppThemeColors.muted(this), false);
        hint.setPadding(0, dp(6), 0, 0);
        intro.addView(hint);

        LinearLayout open = box(root);
        open.addView(label("افتح ختمة جماعية", 16, AppThemeColors.text(this), true));
        final EditText name = new EditText(this);
        name.setHint("اسمك اللي هيظهر للمشاركين");
        name.setText(repo.memberName());
        name.setTextSize(15);
        open.addView(name);
        open.addView(label("في كام يوم نختم؟", 13, AppThemeColors.muted(this), false));
        LinearLayout daysRow = new LinearLayout(this);
        daysRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int d : KhatmaStore.SUGGESTED_DAYS) {
            final int chosen = d;
            Button b = new Button(this);
            b.setText(chosen + " يوم");
            b.setOnClickListener(v -> createGroup(name.getText().toString(), chosen));
            daysRow.addView(b, new LinearLayout.LayoutParams(0, dp(46), 1f));
        }
        open.addView(daysRow);
        LinearLayout customRow = new LinearLayout(this);
        customRow.setOrientation(LinearLayout.HORIZONTAL);
        final EditText customDays = new EditText(this);
        customDays.setInputType(InputType.TYPE_CLASS_NUMBER);
        customDays.setHint("عدد أيام مخصص");
        customDays.setTextSize(15);
        customRow.addView(customDays, new LinearLayout.LayoutParams(0, -2, 1f));
        Button customStart = new Button(this);
        customStart.setText("افتح");
        customStart.setOnClickListener(v -> {
            int d;
            try { d = Integer.parseInt(customDays.getText().toString().trim()); }
            catch (Exception e) { d = 0; }
            if (d < 1 || d > 365) {
                Toast.makeText(this, "اكتب عدد أيام من 1 إلى 365", Toast.LENGTH_SHORT).show();
                return;
            }
            createGroup(name.getText().toString(), d);
        });
        customRow.addView(customStart, new LinearLayout.LayoutParams(dp(96), -2));
        open.addView(customRow);

        LinearLayout joinBox = box(root);
        joinBox.addView(label("عندك كود دعوة؟", 16, AppThemeColors.text(this), true));
        final EditText code = new EditText(this);
        code.setHint("اكتب الكود");
        code.setTextSize(16);
        code.setInputType(InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        joinBox.addView(code);
        button(joinBox, "انضم للختمة", v -> joinGroup(code.getText().toString(), name.getText().toString()));

        if (!groups.isEmpty()) {
            LinearLayout mine = box(root);
            mine.addView(label("ختماتك الجماعية", 16, AppThemeColors.text(this), true));
            for (final KhatmaGroup group : groups) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(0, dp(10), 0, dp(4));
                TextView head = label("كود " + group.code + " · " + group.percent() + "%", 15, AppThemeColors.text(this), true);
                row.addView(head);
                TextView meta = label(group.members.size() + " مشاركين · " + group.doneCount() + " من " + group.totalPortions() + " ورد · " + group.days + " يوم", 12, AppThemeColors.muted(this), false);
                row.addView(meta);
                row.setOnClickListener(v -> {
                    openCode = group.code;
                    build();
                });
                mine.addView(row);
            }
        }
    }

    private void createGroup(String name, int days) {
        repo.create(name, days, (group, error) -> {
            if (group == null) {
                Toast.makeText(this, error == null ? "تعذر فتح الختمة" : error, Toast.LENGTH_LONG).show();
                return;
            }
            openCode = group.code;
            build();
        });
    }

    private void joinGroup(String code, String name) {
        repo.join(code, name, (group, error) -> {
            if (group == null) {
                new AlertDialog.Builder(this)
                        .setTitle("مش قادر أنضم")
                        .setMessage(error == null ? "تعذر الانضمام للختمة." : error)
                        .setPositiveButton("تمام", null)
                        .show();
                return;
            }
            openCode = group.code;
            build();
        });
    }

    // ---- one group ----

    private void detailView(LinearLayout root, final KhatmaGroup group) {
        Button back = new Button(this);
        back.setText("‹ كل الختمات");
        back.setOnClickListener(v -> {
            openCode = null;
            build();
        });
        root.addView(back);

        LinearLayout hero = box(root);
        hero.addView(label("كود الدعوة", 13, AppThemeColors.muted(this), false));
        TextView codeView = label(group.code, 34, AppThemeColors.primary(this), true);
        codeView.setGravity(Gravity.CENTER);
        hero.addView(codeView);
        button(hero, "شارك الكود", v -> shareCode(group));

        LinearLayout progress = box(root);
        progress.addView(label("تقدم الختمة", 13, AppThemeColors.muted(this), false));
        TextView pct = label(group.percent() + "%", 32, AppThemeColors.primary(this), true);
        pct.setGravity(Gravity.CENTER);
        progress.addView(pct);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(group.totalPortions());
        bar.setProgress(group.doneCount());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, dp(12));
        blp.topMargin = dp(6);
        progress.addView(bar, blp);
        TextView meta = label("خلصنا " + group.doneCount() + " من " + group.totalPortions() + " ورد · " + group.members.size() + " مشاركين", 13, AppThemeColors.text(this), false);
        meta.setPadding(0, dp(8), 0, 0);
        progress.addView(meta);

        // my portions
        List<Integer> mine = group.portionsOf(meId);
        LinearLayout myBox = box(root);
        myBox.addView(label("وردي في الختمة", 16, AppThemeColors.text(this), true));
        if (mine.isEmpty()) {
            myBox.addView(label("مفيش ورد متوزّع عليك دلوقتي.", 13, AppThemeColors.muted(this), false));
        }
        for (final int portion : mine) {
            CheckBox cb = new CheckBox(this);
            cb.setText("ورد " + (portion + 1) + ": " + KhatmaStore.portion(portion, group.days).label());
            cb.setTextSize(14);
            cb.setChecked(group.isDone(portion));
            cb.setOnCheckedChangeListener((b, checked) -> repo.setDone(group.code, meId, portion, checked, (updated, error) -> {
                if (updated == null) {
                    Toast.makeText(this, error == null ? "تعذر الحفظ" : error, Toast.LENGTH_SHORT).show();
                    return;
                }
                build();
            }));
            myBox.addView(cb);
        }

        // members
        LinearLayout people = box(root);
        people.addView(label("المشاركين", 16, AppThemeColors.text(this), true));
        for (KhatmaGroup.Member member : group.membersOrdered(meId)) {
            int assigned = group.memberAssigned(member.id);
            int done = group.memberDone(member.id);
            boolean finished = group.memberFinished(member.id);
            String name = member.name == null || member.name.isEmpty() ? "مشارك" : member.name;
            if (member.id.equals(meId)) name = name + " (أنت)";
            String line = name + " · " + done + " من " + assigned + " ورد";
            if (finished) line = line + " · خلص";
            TextView row = label(line, 14, finished ? AppThemeColors.primary(this) : AppThemeColors.text(this), finished);
            row.setPadding(0, dp(7), 0, 0);
            people.addView(row);
        }

        // distribution, with a swap
        LinearLayout dist = box(root);
        dist.addView(label("توزيع الأوراد", 16, AppThemeColors.text(this), true));
        dist.addView(label("اضغط على أي ورد تنقله لعضو تاني.", 12, AppThemeColors.muted(this), false));
        for (int portion = 0; portion < group.totalPortions(); portion++) {
            final int index = portion;
            String ownerName = group.myName(group.ownerOf(portion));
            if (ownerName.isEmpty()) ownerName = "مش متوزّع";
            String text = "ورد " + (portion + 1) + ": " + ownerName + (group.isDone(portion) ? " · تم" : "");
            TextView row = label(text, 13, group.isDone(portion) ? AppThemeColors.muted(this) : AppThemeColors.text(this), false);
            row.setPadding(0, dp(6), 0, 0);
            row.setOnClickListener(v -> askSwap(group, index));
            dist.addView(row);
        }

        if (group.finished()) {
            LinearLayout done = box(root);
            TextView t = label("تمت الختمة، تقبّل الله منكم جميعًا.", 20, AppThemeColors.primary(this), true);
            t.setGravity(Gravity.CENTER);
            done.addView(t);
            duaa(root, "اللهم إني عبدك، ابن عبدك، ابن أمتك، ناصيتي بيدك، ماضٍ فيّ حكمك، عدل فيّ قضاؤك، أسألك بكل اسم هو لك، سميت به نفسك، أو أنزلته في كتابك، أو علمته أحدًا من خلقك، أو استأثرت به في علم الغيب عندك، أن تجعل القرآن ربيع قلبي، ونور صدري، وجلاء حزني، وذهاب همي.", "رواه أحمد، وصححه الألباني");
            duaa(root, "اللهم إني أعوذ بك من قلب لا يخشع، ومن دعاء لا يُسمع، ومن علم لا ينفع، ومن نفس لا تشبع.", "رواه مسلم");
        }

        Button leave = new Button(this);
        leave.setText(group.ownerId.equals(meId) ? "اقفل الختمة (إنت صاحبها)" : "اسيب الختمة");
        leave.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("تأكيد")
                .setMessage(group.ownerId.equals(meId)
                        ? "إنت صاحب الختمة، وقفلها بيشيلها من الجهاز. تحب تكمل؟"
                        : "هتخرج من الختمة دي. تحب تكمل؟")
                .setPositiveButton("آه", (d, w) -> repo.leave(group.code, meId, (left, error) -> {
                    openCode = null;
                    build();
                }))
                .setNegativeButton("رجوع", null)
                .show());
        root.addView(leave);
    }

    private void askSwap(final KhatmaGroup group, final int portion) {
        if (group.members.size() < 2) {
            Toast.makeText(this, "لازم يكون فيه مشاركين اتنين على الأقل.", Toast.LENGTH_SHORT).show();
            return;
        }
        final List<KhatmaGroup.Member> others = new ArrayList<>();
        final List<String> names = new ArrayList<>();
        for (KhatmaGroup.Member member : group.members) {
            if (member.id.equals(group.ownerOf(portion))) continue;
            others.add(member);
            names.add(member.name == null || member.name.isEmpty() ? "مشارك" : member.name);
        }
        if (others.isEmpty()) return;
        new AlertDialog.Builder(this)
                .setTitle("تنقل ورد " + (portion + 1) + " لمين؟")
                .setItems(names.toArray(new String[0]), (dialog, which) -> {
                    KhatmaGroup.Member target = others.get(which);
                    repo.reassign(group.code, portion, target.id, (updated, error) -> {
                        if (updated == null) {
                            Toast.makeText(this, error == null ? "تعذر النقل" : error, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        build();
                    });
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void shareCode(KhatmaGroup group) {
        String text = String.format(Locale.US,
                "تعالى نختم القرآن مع بعض على تطبيق نداء. كود الختمة: %s (%d يوم). نزّل نداء وادخل الكود من الختمة الجماعية.",
                group.code, group.days);
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, text);
        try {
            startActivity(Intent.createChooser(send, "شارك كود الدعوة"));
        } catch (Exception error) {
            Toast.makeText(this, "مفيش تطبيق يشارك على الجهاز ده.", Toast.LENGTH_SHORT).show();
        }
    }

    private void duaa(LinearLayout root, String text, String source) {
        LinearLayout b = box(root);
        b.addView(label(text, 17, AppThemeColors.text(this), false));
        TextView src = label("المصدر: " + source, 12, AppThemeColors.muted(this), false);
        src.setPadding(0, dp(8), 0, 0);
        b.addView(src);
    }
}
