package com.zad.almoslem;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.Random;

/**
 * Publishing panel for the sermon library.
 *
 * Publishing means one commit to the website repository: a single markdown file under
 * _sermons/. Everything else on the site and in the apps is generated from that file by
 * the repository's own workflow, so there is nothing else to keep in step.
 *
 * The panel only ever claims a sermon is published after GitHub confirms the commit.
 */
public class AdminActivity extends Activity {
    private static final String REPO = "nedaa-almanabir/nedaa-almanabir.github.io";
    private static final String SERMONS_PATH = "_sermons/";
    private static final int GREEN = Color.rgb(8, 48, 40);

    private final Handler main = new Handler(Looper.getMainLooper());
    private LinearLayout root;
    private TextView state;
    private EditText titleField, topicField, summaryField, minutesField, sourceField, bodyField, tokenField;
    private TextView dateView;
    private Calendar publishDate = Calendar.getInstance();
    private boolean publishing;

    private int dp(float n) { return (int) (n * getResources().getDisplayMetrics().density + .5f); }

    private GradientDrawable bg(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.RIGHT);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        AppThemeColors.apply(this);
        if (!AdminStore.hasPasscode(this)) showPasscodeSetup();
        else showUnlock();
    }

    // ---- gate ------------------------------------------------------------

    private void showPasscodeSetup() {
        LinearLayout box = screen("لوحة التحكم", "اختر رمزًا سريًا للدخول إلى لوحة نشر الخطب. لن يظهر هذا الرمز في أي مكان، ولا يمكن استعادته إذا نسيته.");
        EditText first = field("الرمز السري", false);
        EditText second = field("تأكيد الرمز", false);
        box.addView(first, match());
        box.addView(second, match());
        Button save = action("حفظ الرمز");
        box.addView(save, match());
        save.setOnClickListener(v -> {
            String a = first.getText().toString().trim();
            String b = second.getText().toString().trim();
            if (a.length() < 4) { toast("الرمز قصير جدًا، أربعة أرقام على الأقل."); return; }
            if (!a.equals(b)) { toast("الرمزان غير متطابقين."); return; }
            AdminStore.setPasscode(this, a);
            toast("تم حفظ الرمز.");
            showEditor();
        });
    }

    private void showUnlock() {
        LinearLayout box = screen("لوحة التحكم", "أدخل الرمز السري للدخول.");
        EditText pass = field("الرمز السري", false);
        box.addView(pass, match());
        Button open = action("دخول");
        box.addView(open, match());
        open.setOnClickListener(v -> {
            if (AdminStore.checkPasscode(this, pass.getText().toString().trim())) showEditor();
            else toast("الرمز غير صحيح.");
        });
    }

    // ---- editor ----------------------------------------------------------

    private void showEditor() {
        String savedDraft = AdminStore.draft(this);
        JSONObject draft = null;
        try { if (savedDraft != null) draft = new JSONObject(savedDraft); } catch (Exception ignored) {}

        LinearLayout box = screen("لوحة التحكم — نشر خطبة",
                "اكتب العنوان ونص الخطبة. عند النشر يُحفظ ملف واحد في الموقع، ويظهر في الموقع وفي التطبيقين بعد دقائق.");
        state = label("لم يُنشر بعد.", 13, Color.rgb(120, 90, 20), false);
        state.setPadding(0, 0, 0, dp(10));
        box.addView(state, match());
        addVisitorStats(box);

        titleField = field("عنوان الخطبة", false);
        topicField = field("الموضوع (مثال: خطبة الجمعة، المناسبات)", false);
        summaryField = field("سطر تعريفي قصير يظهر في نتائج البحث", false);
        minutesField = field("مدة القراءة بالدقائق", false);
        sourceField = field("المصدر أو صاحب الخطبة", false);
        bodyField = field("نص الخطبة", true);

        if (draft != null) {
            titleField.setText(draft.optString("title", ""));
            topicField.setText(draft.optString("topic", ""));
            summaryField.setText(draft.optString("summary", ""));
            minutesField.setText(draft.optString("minutes", "20"));
            bodyField.setText(draft.optString("body", ""));
            sourceField.setText(draft.optString("source", ""));
            String savedDate = draft.optString("date", "");
            if (!savedDate.isEmpty()) {
                try {
                    publishDate.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(savedDate));
                } catch (Exception ignored) {}
            }
        } else {
            topicField.setText("خطبة الجمعة");
            minutesField.setText("20");
            sourceField.setText(AdminStore.prefs(this).getString(AdminStore.KEY_AUTHOR, "تامر نبوي"));
        }

        box.addView(label("العنوان", 13, GREEN, true));
        box.addView(titleField, match());
        box.addView(label("الموضوع", 13, GREEN, true));
        box.addView(topicField, match());
        box.addView(label("سطر تعريفي", 13, GREEN, true));
        box.addView(summaryField, match());
        box.addView(label("المدة بالدقائق", 13, GREEN, true));
        box.addView(minutesField, match());
        box.addView(label("المصدر (يظهر على الصفحة وفي التطبيق)", 13, GREEN, true));
        box.addView(sourceField, match());

        dateView = label("", 15, GREEN, true);
        dateView.setPadding(0, dp(12), 0, dp(4));
        refreshDateLabel();
        box.addView(dateView, match());
        Button pickDate = action("تغيير يوم النشر");
        box.addView(pickDate, match());
        pickDate.setOnClickListener(v -> new DatePickerDialog(this, (view, year, month, day) -> {
            publishDate.set(year, month, day);
            refreshDateLabel();
        }, publishDate.get(Calendar.YEAR), publishDate.get(Calendar.MONTH),
                publishDate.get(Calendar.DAY_OF_MONTH)).show());

        box.addView(label("نص الخطبة", 13, GREEN, true));
        box.addView(bodyField, match());

        Button preview = action("معاينة كما ستظهر");
        Button publish = action("نشر");
        Button saveDraft = action("حفظ كمسودة");
        box.addView(preview, match());
        box.addView(publish, match());
        box.addView(saveDraft, match());

        preview.setOnClickListener(v -> showPreview());
        saveDraft.setOnClickListener(v -> { saveDraft(); toast("تم حفظ المسودة على الجهاز."); });
        publish.setOnClickListener(v -> publish());

        // Token setup lives below the editor, so it is only reachable after unlocking.
        if (AdminStore.getSecret(this, AdminStore.KEY_TOKEN) == null) {
            box.addView(label("رمز GitHub (يُحفظ مشفرًا على هذا الجهاز فقط)", 13, GREEN, true));
            tokenField = field("github_pat_...", false);
            box.addView(tokenField, match());
            Button saveToken = action("حفظ الرمز");
            box.addView(saveToken, match());
            saveToken.setOnClickListener(v -> {
                String value = tokenField.getText().toString().trim();
                if (value.length() < 20) { toast("الرمز غير مكتمل."); return; }
                AdminStore.putSecret(this, AdminStore.KEY_TOKEN, value);
                tokenField.setText("");
                toast("تم حفظ الرمز مشفرًا على الجهاز.");
                showEditor();
            });
        }

        retryPendingIfAny();
    }

    private void refreshDateLabel() {
        String text = new SimpleDateFormat("EEEE d MMMM yyyy", new Locale("ar")).format(publishDate.getTime());
        dateView.setText("يوم النشر: " + text);
    }

    private EditText field(String hint, boolean multiline) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextSize(15);
        e.setTextColor(AppThemeColors.text(this));
        e.setHintTextColor(AppThemeColors.muted(this));
        e.setGravity(Gravity.RIGHT);
        e.setTextDirection(View.TEXT_DIRECTION_RTL);
        e.setBackground(bg(AppThemeColors.surface(this), 12));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, multiline ? dp(260) : -2);
        lp.bottomMargin = dp(8);
        e.setLayoutParams(lp);
        if (multiline) {
            e.setGravity(Gravity.TOP | Gravity.RIGHT);
            e.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            e.setVerticalScrollBarEnabled(true);
        }
        return e;
    }

    private Button action(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackground(bg(Color.rgb(20, 82, 66), 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(46));
        lp.topMargin = dp(8);
        b.setLayoutParams(lp);
        return b;
    }

    private TextView statToday, statWeek, statTotal, statStamp;
    private Button statRefresh;

    /**
     * Visitor numbers from the site's own counter.
     *
     * GoatCounter answers a public JSON endpoint without any token:
     * https://<site>.goatcounter.com/counter/TOTAL.json returns the running total, and the
     * same endpoint with ?start=YYYY-MM-DD returns the total since that day. So today is
     * ?start=today and the last seven days is ?start=six days ago. No key is stored, and
     * nothing is cached: if the counter cannot be reached the panel says so instead of
     * showing an old number or a zero.
     */
    private void addVisitorStats(LinearLayout box) {
        TextView heading = label("زوار الموقع", 15, GREEN, true);
        heading.setPadding(0, dp(6), 0, dp(6));
        box.addView(heading, match());
        statToday = label("زوار اليوم: ...", 13, Color.DKGRAY, false);
        statWeek = label("آخر ٧ أيام: ...", 13, Color.DKGRAY, false);
        statTotal = label("الإجمالي: ...", 13, Color.DKGRAY, false);
        statStamp = label("", 11, Color.GRAY, false);
        box.addView(statToday, match());
        box.addView(statWeek, match());
        box.addView(statTotal, match());
        box.addView(statStamp, match());
        statRefresh = new Button(this);
        statRefresh.setText("تحديث الأرقام");
        statRefresh.setOnClickListener(v -> loadVisitorStats());
        box.addView(statRefresh, match());
        loadVisitorStats();
    }

    private void loadVisitorStats() {
        if (statToday == null) return;
        statToday.setText("زوار اليوم: ...");
        statWeek.setText("آخر ٧ أيام: ...");
        statTotal.setText("الإجمالي: ...");
        statStamp.setText("جارٍ القراءة من عدّاد الموقع...");
        new Thread(() -> {
            SimpleDateFormat day = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            java.util.Calendar calendar = java.util.Calendar.getInstance();
            String today = day.format(calendar.getTime());
            calendar.add(java.util.Calendar.DAY_OF_YEAR, -6);
            String weekAgo = day.format(calendar.getTime());
            String todayCount = null, weekCount = null, totalCount = null;
            try { todayCount = readCounter("?start=" + today); } catch (Exception ignored) {}
            try { weekCount = readCounter("?start=" + weekAgo); } catch (Exception ignored) {}
            try { totalCount = readCounter(""); } catch (Exception ignored) {}
            final String t = todayCount, w = weekCount, all = totalCount;
            runOnUiThread(() -> {
                if (statToday == null) return;
                if (t == null && w == null && all == null) {
                    statToday.setText("تعذر الوصول إلى عدّاد الزوار الآن. تحقق من الاتصال ثم اضغط «تحديث الأرقام».");
                    statWeek.setText("");
                    statTotal.setText("");
                    statStamp.setText("لم تُعرض أي أرقام، حتى لا يُعرض رقم قديم على أنه حديث.");
                    return;
                }
                statToday.setText("زوار اليوم: " + (t == null ? "غير متاح" : t));
                statWeek.setText("آخر ٧ أيام: " + (w == null ? "غير متاح" : w));
                statTotal.setText("الإجمالي: " + (all == null ? "غير متاح" : all));
                statStamp.setText("آخر تحديث: " + new SimpleDateFormat("HH:mm", Locale.US).format(new java.util.Date()));
            });
        }).start();
    }

    private String readCounter(String query) throws Exception {
        java.net.HttpURLConnection connection = null;
        try {
            connection = (java.net.HttpURLConnection) new java.net.URL(
                    "https://nedaa-almanabir.goatcounter.com/counter/TOTAL.json" + query).openConnection();
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(8000);
            connection.setRequestProperty("User-Agent", "ZadAlmoslem-Android");
            if (connection.getResponseCode() != 200) throw new Exception("HTTP " + connection.getResponseCode());
            java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
            try (java.io.InputStream in = connection.getInputStream()) {
                byte[] chunk = new byte[4096];
                int read;
                while ((read = in.read(chunk)) != -1) buffer.write(chunk, 0, read);
            }
            JSONObject json = new JSONObject(new String(buffer.toByteArray(), "UTF-8"));
            return json.optString("count_unique", json.optString("count", ""));
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private LinearLayout screen(String heading, String hint) {
        ScrollView scroll = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(28));
        root.setBackgroundColor(AppThemeColors.bg(this));
        scroll.addView(root);
        TextView title = label(heading, 21, AppThemeColors.text(this), true);
        title.setGravity(Gravity.CENTER);
        root.addView(title, match());
        TextView sub = label(hint, 12, AppThemeColors.muted(this), false);
        sub.setPadding(0, dp(8), 0, dp(14));
        root.addView(sub, match());
        setContentView(scroll);
        return root;
    }

    private LinearLayout.LayoutParams match() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(4);
        return lp;
    }

    private void toast(String text) { Toast.makeText(this, text, Toast.LENGTH_SHORT).show(); }

    // ---- preview ---------------------------------------------------------

    private void showPreview() {
        saveDraft();
        ScrollView scroll = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(18), dp(18), dp(28));
        box.setBackgroundColor(AppThemeColors.surface(this));
        scroll.addView(box);

        TextView title = label(titleField.getText().toString().trim(), 24, GREEN, true);
        title.setGravity(Gravity.CENTER);
        box.addView(title, match());
        TextView meta = label(topicField.getText().toString().trim() + " · "
                + new SimpleDateFormat("d MMMM yyyy", new Locale("ar")).format(publishDate.getTime())
                + " · " + sourceField.getText().toString().trim(), 12, Color.DKGRAY, false);
        meta.setGravity(Gravity.CENTER);
        meta.setPadding(0, dp(8), 0, dp(16));
        box.addView(meta, match());

        for (String block : bodyField.getText().toString().split("\n")) {
            String line = block.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("###")) {
                TextView h = label(line.replace("#", "").trim(), 19, GREEN, true);
                h.setPadding(0, dp(14), 0, dp(6));
                box.addView(h, match());
            } else if (line.startsWith("##")) {
                TextView h = label(line.replace("#", "").trim(), 21, GREEN, true);
                h.setPadding(0, dp(16), 0, dp(6));
                box.addView(h, match());
            } else {
                TextView p = label(line.replaceAll("^[*>-]\\s*", ""), 17, Color.rgb(30, 45, 40), false);
                p.setLineSpacing(dp(6), 1.15f);
                p.setPadding(0, dp(5), 0, dp(5));
                box.addView(p, match());
            }
        }

        Button back = action("رجوع إلى التحرير");
        box.addView(back, match());
        back.setOnClickListener(v -> showEditor());
        setContentView(scroll);
    }

    // ---- publish ---------------------------------------------------------

    private JSONObject collect() throws Exception {
        JSONObject sermon = new JSONObject();
        sermon.put("title", titleField.getText().toString().trim());
        sermon.put("topic", topicField.getText().toString().trim());
        sermon.put("summary", summaryField.getText().toString().trim());
        sermon.put("minutes", minutesField.getText().toString().trim());
        sermon.put("source", sourceField.getText().toString().trim());
        sermon.put("body", bodyField.getText().toString().trim());
        sermon.put("date", new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(publishDate.getTime()));
        return sermon;
    }

    private void saveDraft() {
        try { AdminStore.saveDraft(this, collect().toString()); } catch (Exception ignored) {}
    }

    private void publish() {
        if (publishing) return;
        String token = AdminStore.getSecret(this, AdminStore.KEY_TOKEN);
        if (token == null) {
            state.setText("لا يوجد رمز GitHub محفوظ على هذا الجهاز، فلا يمكن النشر.");
            state.setTextColor(Color.rgb(150, 40, 40));
            return;
        }
        JSONObject sermon;
        try { sermon = collect(); } catch (Exception error) { toast("تعذر تجهيز الخطبة."); return; }
        if (sermon.optString("title").isEmpty() || sermon.optString("body").isEmpty()) {
            toast("العنوان ونص الخطبة مطلوبان.");
            return;
        }
        saveDraft();
        if (!online()) {
            AdminStore.savePending(this, sermon.toString());
            setState("في انتظار الاتصال — لم تُنشر بعد، وسيُعاد المحاولة تلقائيًا.", Color.rgb(150, 90, 20));
            return;
        }
        sendToGitHub(sermon, token);
    }

    private void retryPendingIfAny() {
        String pending = AdminStore.pending(this);
        if (pending == null) return;
        String token = AdminStore.getSecret(this, AdminStore.KEY_TOKEN);
        if (token == null || !online()) {
            setState("خطبة في انتظار الاتصال — لم تُنشر بعد، وسيُعاد المحاولة.", Color.rgb(150, 90, 20));
            return;
        }
        try { sendToGitHub(new JSONObject(pending), token); } catch (Exception ignored) {}
    }

    private void setState(String text, int color) {
        if (state == null) return;
        state.setText(text);
        state.setTextColor(color);
    }

    private boolean online() {
        try {
            ConnectivityManager manager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo info = manager == null ? null : manager.getActiveNetworkInfo();
            return info != null && info.isConnected();
        } catch (Exception error) {
            return false;
        }
    }

    private void sendToGitHub(JSONObject sermon, String token) {
        publishing = true;
        setState("جارٍ النشر…", Color.rgb(120, 90, 20));
        final String fileName = SERMONS_PATH + fileNameFor(sermon);
        final String markdown = markdownFor(sermon);
        new Thread(() -> {
            String resultSha = null;
            String errorText = null;
            HttpURLConnection connection = null;
            try {
                JSONObject payload = new JSONObject();
                payload.put("message", "sermon: " + sermon.optString("title"));
                payload.put("content", Base64.encodeToString(markdown.getBytes("UTF-8"), Base64.NO_WRAP));
                payload.put("branch", "main");
                connection = (HttpURLConnection) new URL("https://api.github.com/repos/" + REPO
                        + "/contents/" + fileName).openConnection();
                connection.setRequestMethod("PUT");
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(30000);
                connection.setDoOutput(true);
                connection.setRequestProperty("Authorization", "Bearer " + token);
                connection.setRequestProperty("Accept", "application/vnd.github+json");
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setRequestProperty("User-Agent", "Nidaa-Publishing-Panel");
                try (OutputStream out = connection.getOutputStream()) {
                    out.write(payload.toString().getBytes("UTF-8"));
                }
                int code = connection.getResponseCode();
                InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                if (stream != null) {
                    byte[] chunk = new byte[8192];
                    int read;
                    while ((read = stream.read(chunk)) != -1) buffer.write(chunk, 0, read);
                    stream.close();
                }
                String body = new String(buffer.toByteArray(), "UTF-8");
                if (code == 200 || code == 201) {
                    resultSha = new JSONObject(body).optJSONObject("commit") == null ? "ok"
                            : new JSONObject(body).getJSONObject("commit").optString("sha", "ok");
                } else {
                    errorText = "HTTP " + code + ": " + body;
                }
            } catch (Exception error) {
                errorText = error.getClass().getSimpleName() + ": " + error.getMessage();
            } finally {
                if (connection != null) connection.disconnect();
            }
            final String sha = resultSha;
            final String failure = errorText;
            main.post(() -> {
                publishing = false;
                if (sha != null) {
                    AdminStore.clearPending(this);
                    AdminStore.prefs(this).edit().remove(AdminStore.KEY_DRAFT).apply();
                    setState("تم النشر. رقم الحفظ في الموقع: " + sha.substring(0, Math.min(10, sha.length())), Color.rgb(20, 110, 60));
                } else {
                    AdminStore.savePending(this, sermon.toString());
                    boolean retryable = failure != null && (failure.contains("UnknownHost")
                            || failure.contains("ConnectException") || failure.contains("SocketTimeout")
                            || failure.contains("HTTP 5"));
                    setState(retryable
                            ? "لم يكتمل النشر بسبب الشبكة — لم تُنشر بعد، وسيُعاد المحاولة."
                            : "فشل النشر: " + failure, Color.rgb(150, 40, 40));
                }
            });
        }).start();
    }

    private String fileNameFor(JSONObject sermon) {
        String date = sermon.optString("date", "");
        int suffix = 1000 + new Random().nextInt(9000);
        return "khutba-" + (date.isEmpty() ? "draft" : date) + "-" + suffix + ".md";
    }

    private String markdownFor(JSONObject sermon) {
        StringBuilder text = new StringBuilder();
        text.append("---\n");
        text.append("title: \"").append(yaml(sermon.optString("title"))).append("\"\n");
        text.append("topic: \"").append(yaml(sermon.optString("topic"))).append("\"\n");
        text.append("summary: \"").append(yaml(sermon.optString("summary"))).append("\"\n");
        text.append("minutes: \"").append(yaml(sermon.optString("minutes"))).append("\"\n");
        text.append("date: ").append(sermon.optString("date")).append("\n");
        text.append("source: \"").append(yaml(sermon.optString("source"))).append("\"\n");
        text.append("---\n\n");
        text.append(sermon.optString("body")).append("\n");
        return text.toString();
    }

    private String yaml(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        try {
            InputMethodManager manager = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (manager != null && getCurrentFocus() != null) manager.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
        } catch (Exception ignored) {}
    }
}
