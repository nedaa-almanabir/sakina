package com.zad.almoslem;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/**
 * The account that lets a «حلقة الذكر» live on the server instead of on one phone.
 *
 * Nothing else in the app needs it: prayer times, the mushaf, azkar, the individual khatma and
 * everything downloaded all work signed out. Only circles need a name to attach membership to.
 */
public class AccountActivity extends Activity {

    private EditText emailInput;
    private EditText passwordInput;
    private EditText nameInput;
    private TextView statusText;
    private boolean busy;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        AppThemeColors.apply(this);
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

    private EditText field(String hint, int inputType) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setTextSize(15);
        input.setInputType(inputType);
        input.setTextDirection(View.TEXT_DIRECTION_RTL);
        return input;
    }

    private FirebaseAuth auth() { return FirebaseAuth.getInstance(); }

    private void build() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(14), dp(14), dp(28));
        root.setBackgroundColor(AppThemeColors.bg(this));
        scroll.addView(root);

        TextView title = label("الحساب", 24, AppThemeColors.text(this), true);
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        TextView sub = label("الحساب مستخدم في حلقة الذكر بس: بيه تعرف مين معاك في الحلقة ومين خلّص إيه. باقي التطبيق شغال من غير حساب خالص.", 13, AppThemeColors.muted(this), false);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(6), 0, dp(14));
        root.addView(sub);

        FirebaseUser user = auth().getCurrentUser();
        LinearLayout stateBox = box(root);
        if (user == null) {
            stateBox.addView(label("مش مسجّل دخول", 17, AppThemeColors.text(this), true));
            stateBox.addView(label("الحلقات اللي بتعملها دلوقتي محفوظة على التليفون ده بس. لو سجّلت دخول، الحلقة تبقى على السيرفر وتشتغل مع أصحابك على أجهزتهم.", 12, AppThemeColors.muted(this), false));
        } else {
            String shown = user.getEmail() == null ? "" : user.getEmail();
            stateBox.addView(label("مسجّل دخول", 17, AppThemeColors.text(this), true));
            TextView who = label(shown, 14, AppThemeColors.primary(this), true);
            who.setPadding(0, dp(6), 0, dp(6));
            stateBox.addView(who);
            Button out = new Button(this);
            out.setText("خروج من الحساب");
            out.setOnClickListener(v -> {
                CircleRepositories.signOut(this);
                Toast.makeText(this, "خرجت من الحساب. الحلقات المحلية زي ما هي.", Toast.LENGTH_SHORT).show();
                build();
            });
            stateBox.addView(out);
        }

        LinearLayout form = box(root);
        form.addView(label("الإيميل وكلمة السر", 17, AppThemeColors.text(this), true));
        TextView hint = label("لو أول مرة، اكتب اسمك كمان واختار «حساب جديد». لو عندك حساب، اكتب الإيميل وكلمة السر واختار «دخول».", 12, AppThemeColors.muted(this), false);
        hint.setPadding(0, dp(6), 0, dp(10));
        form.addView(hint);

        nameInput = field("الاسم اللي يظهر لأصحابك في الحلقة", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        form.addView(nameInput);

        emailInput = field("الإيميل", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        form.addView(emailInput);

        passwordInput = field("كلمة السر (٦ حروف على الأقل)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        form.addView(passwordInput);

        statusText = label("", 13, AppThemeColors.primary(this), true);
        statusText.setPadding(0, dp(8), 0, 0);
        form.addView(statusText);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(0, dp(10), 0, 0);

        Button signIn = new Button(this);
        signIn.setText("دخول");
        signIn.setOnClickListener(v -> doSignIn());
        buttons.addView(signIn, new LinearLayout.LayoutParams(0, dp(48), 1f));

        Button signUp = new Button(this);
        signUp.setText("حساب جديد");
        signUp.setOnClickListener(v -> doSignUp());
        buttons.addView(signUp, new LinearLayout.LayoutParams(0, dp(48), 1f));
        form.addView(buttons);

        Button reset = new Button(this);
        reset.setText("نسيت كلمة السر");
        reset.setOnClickListener(v -> doReset());
        form.addView(reset);

        LinearLayout note = box(root);
        note.addView(label("الخصوصية: السيرفر بيشوف إيميلك واسمك اللي كتبته واسم الحلقة، والأوراد اللي خلّصتها. مفيش صوت ولا صور ولا أي حاجة تانية من التطبيق بتترفع.", 12, AppThemeColors.muted(this), false));

        setContentView(AppTabs.wrap(this, scroll, "more"));
    }

    private String email() { return emailInput.getText().toString().trim(); }

    private String password() { return passwordInput.getText().toString(); }

    private String name() { return nameInput.getText().toString().trim(); }

    private void say(String message, boolean ok) {
        if (statusText == null) return;
        statusText.setText(message);
        statusText.setTextColor(ok ? AppThemeColors.primary(this) : 0xFFB3261E);
    }

    private void doSignIn() {
        if (busy) return;
        if (email().isEmpty() || password().isEmpty()) {
            say("اكتب الإيميل وكلمة السر الأول.", false);
            return;
        }
        busy = true;
        say("جاري الدخول…", true);
        auth().signInWithEmailAndPassword(email(), password())
                .addOnSuccessListener(result -> {
                    busy = false;
                    saveNameIfAny();
                    Toast.makeText(this, "تم الدخول.", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(error -> {
                    busy = false;
                    say(explain(error), false);
                });
    }

    private void doSignUp() {
        if (busy) return;
        if (email().isEmpty() || password().isEmpty()) {
            say("اكتب الإيميل وكلمة السر الأول.", false);
            return;
        }
        if (password().length() < 6) {
            say("كلمة السر لازم ٦ حروف على الأقل.", false);
            return;
        }
        if (name().isEmpty()) {
            say("اكتب اسمك اللي هيظهر لأصحابك في الحلقة.", false);
            return;
        }
        busy = true;
        say("جاري إنشاء الحساب…", true);
        auth().createUserWithEmailAndPassword(email(), password())
                .addOnSuccessListener(result -> {
                    busy = false;
                    saveNameIfAny();
                    Toast.makeText(this, "تم إنشاء الحساب.", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(error -> {
                    busy = false;
                    say(explain(error), false);
                });
    }

    private void doReset() {
        if (email().isEmpty()) {
            say("اكتب الإيميل الأول، وبعدها اطلب استعادة كلمة السر.", false);
            return;
        }
        say("جاري إرسال اللينك…", true);
        auth().sendPasswordResetEmail(email())
                .addOnSuccessListener(unused -> say("بعتنالك لينك تغيير كلمة السر على الإيميل. شوف صندوق الوارد (أو الـ Spam).", true))
                .addOnFailureListener(error -> say(explain(error), false));
    }

    private void saveNameIfAny() {
        if (name().isEmpty()) return;
        new FirestoreCircleRepository(this).setMyName(name());
    }

    private String explain(Exception error) {
        String code = "";
        String message = error == null ? "" : String.valueOf(error.getMessage());
        if (error instanceof com.google.firebase.auth.FirebaseAuthException) {
            code = String.valueOf(((com.google.firebase.auth.FirebaseAuthException) error).getErrorCode());
        }
        if (code.contains("email-already-in-use")) return "الإيميل ده معمول بيه حساب قبل كده. اختار «دخول».";
        if (code.contains("invalid-email")) return "الإيميل مش مكتوب صح.";
        if (code.contains("weak-password")) return "كلمة السر ضعيفة، خليها ٦ حروف على الأقل.";
        if (code.contains("wrong-password") || code.contains("invalid-credential")) return "الإيميل أو كلمة السر مش صح.";
        if (code.contains("user-not-found")) return "مفيش حساب بالإيميل ده. اختار «حساب جديد».";
        if (code.contains("too-many-requests")) return "محاولات كتير. استنى شوية وجرّب تاني.";
        if (code.contains("network")) return "مفيش اتصال بالنت.";
        if (message.contains("CONFIGURATION_NOT_FOUND")) return "تسجيل الدخول بالإيميل لسه مش مفعّل على السيرفر.";
        return message.isEmpty() ? "حصل خطأ. جرّب تاني." : message;
    }
}
