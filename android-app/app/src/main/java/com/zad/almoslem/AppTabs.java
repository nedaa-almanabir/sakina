package com.zad.almoslem;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.HorizontalScrollView;
import android.widget.TextView;
import com.google.firebase.firestore.FirebaseFirestore;
import org.json.JSONArray;
import org.json.JSONObject;

public final class AppTabs {
    private static final String PREFS = "zad_app_navigation";
    private static final String[] KEYS = {"more","ramadan","tasbeeh","calendar","radio","quran","mushaf","home"};
    private static final String[] LABELS = {"المزيد","رمضان","السبحة","التقويم","الإذاعة","استماع","المصحف","الرئيسية"};
    private static final String[] ICONS = {"⋯","☾","۞","▦","◉","♫","📖","⌂"};
    private static final Class<?>[] SCREENS = {MoreActivity.class,RamadanActivity.class,TasbeehActivity.class,CalendarActivity.class,RadioActivity.class,QuranListeningActivity.class,MushafPageActivity.class,HomeActivity.class};
    private AppTabs() {}

    public static View wrap(Activity a, View content, String active) {
        return wrap(a, content, active, active);
    }

    public static View wrap(Activity a, View content, String active, String wallpaperStyle) {
        ScrollView scroll;
        if (content instanceof ScrollView) scroll=(ScrollView)content;
        else { scroll=new ScrollView(a); scroll.setFillViewport(true); scroll.addView(content); }
        scroll.setFillViewport(true); scroll.setClipToPadding(false);
        View page = scroll.getChildAt(0);
        LinearLayout shell=new LinearLayout(a); shell.setOrientation(1); shell.setBackgroundColor(AppThemeColors.bg(a));
        shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1f));
        View nowPlaying=createNowPlayingBar(a);
        if(nowPlaying!=null) shell.addView(nowPlaying,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout bar=createBar(a,active);
        shell.addView(bar,new LinearLayout.LayoutParams(-1,dp(a,62)));
        shell.setOnApplyWindowInsetsListener((v,insets)->{
            int bottom=0,top=0;
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets nav=insets.getInsets(WindowInsets.Type.navigationBars()|WindowInsets.Type.displayCutout());
                android.graphics.Insets status=insets.getInsets(WindowInsets.Type.statusBars()|WindowInsets.Type.displayCutout());
                bottom=nav.bottom;top=status.top;
            } else { bottom=insets.getSystemWindowInsetBottom();top=insets.getSystemWindowInsetTop(); }
            int safe=Math.max(0,bottom);shell.setPadding(0,Math.max(0,top),0,0);
            bar.setPadding(dp(a,6),dp(a,2),dp(a,6),safe);
            LinearLayout.LayoutParams p=(LinearLayout.LayoutParams)bar.getLayoutParams();int h=dp(a,62)+safe;
            if(p.height!=h){p.height=h;bar.setLayoutParams(p);}return insets;
        });
        shell.setFitsSystemWindows(false);shell.requestApplyInsets();
        return shell;
    }

    /**
     * A strip that stays on every page while something is playing, so the state is visible
     * and controllable from anywhere. It reads the player's own state from the service's
     * preferences and hides itself when nothing is running.
     */
    private static View createNowPlayingBar(final Activity a) {
        final LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(a, 10), dp(a, 6), dp(a, 10), dp(a, 6));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(AppThemeColors.isDark(a) ? 0xFF16232B : 0xFFE7F1EA);
        shape.setCornerRadius(dp(a, 14));
        bar.setBackground(shape);
        bar.setVisibility(View.GONE);

        final TextView title = new TextView(a);
        title.setTextSize(13);
        title.setTextColor(AppThemeColors.text(a));
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setTextDirection(View.TEXT_DIRECTION_RTL);
        bar.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        final Button toggle = new Button(a);
        toggle.setText("II");
        toggle.setTextSize(15);
        toggle.setAllCaps(false);
        toggle.setTextColor(Color.WHITE);
        GradientDrawable toggleShape = new GradientDrawable();
        toggleShape.setColor(0xFF244D61);
        toggleShape.setCornerRadius(dp(a, 14));
        toggle.setBackground(toggleShape);
        bar.addView(toggle, new LinearLayout.LayoutParams(dp(a, 54), dp(a, 40)));

        Button stop = new Button(a);
        stop.setText("■");
        stop.setTextSize(14);
        stop.setAllCaps(false);
        stop.setTextColor(Color.WHITE);
        GradientDrawable stopShape = new GradientDrawable();
        stopShape.setColor(0xFF53636B);
        stopShape.setCornerRadius(dp(a, 14));
        stop.setBackground(stopShape);
        LinearLayout.LayoutParams stopLp = new LinearLayout.LayoutParams(dp(a, 48), dp(a, 40));
        stopLp.leftMargin = dp(a, 6);
        bar.addView(stop, stopLp);

        final Handler handler = new Handler(android.os.Looper.getMainLooper());
        final Runnable tick = new Runnable() {
            @Override public void run() {
                SharedPreferences p = a.getSharedPreferences("zad_audio", Activity.MODE_PRIVATE);
                boolean playing = p.getBoolean("radio_playing", false) && p.getBoolean("radio_ready", false);
                String label = p.getString("radio_title", "");
                if (label == null || label.trim().isEmpty()) label = "نداء — الصوت";
                boolean anything = p.getBoolean("radio_playing", false);
                bar.setVisibility(anything ? View.VISIBLE : View.GONE);
                if (anything) {
                    title.setText((playing ? "يعمل الآن: " : "متوقف مؤقتًا: ") + label);
                    toggle.setText(playing ? "II" : "▶");
                    GradientDrawable s2 = new GradientDrawable();
                    s2.setColor(playing ? 0xFF53636B : 0xFF244D61);
                    s2.setCornerRadius(dp(a, 14));
                    toggle.setBackground(s2);
                }
                handler.postDelayed(this, 1000);
            }
        };
        toggle.setOnClickListener(v -> {
            SharedPreferences p = a.getSharedPreferences("zad_audio", Activity.MODE_PRIVATE);
            boolean playing = p.getBoolean("radio_playing", false) && p.getBoolean("radio_ready", false);
            Intent control = new Intent(a, RadioPlaybackService.class);
            control.setAction(playing ? RadioPlaybackService.ACTION_PAUSE : RadioPlaybackService.ACTION_RESUME);
            try { a.startService(control); } catch (Exception ignored) {}
            handler.postDelayed(tick, 500);
        });
        stop.setOnClickListener(v -> {
            Intent control = new Intent(a, RadioPlaybackService.class);
            control.setAction(RadioPlaybackService.ACTION_STOP);
            try { a.startService(control); } catch (Exception ignored) {}
            handler.postDelayed(tick, 500);
        });
        bar.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { handler.removeCallbacks(tick); handler.post(tick); }
            @Override public void onViewDetachedFromWindow(View v) { handler.removeCallbacks(tick); }
        });
        return bar;
    }

    private static JSONArray readCached(Activity a) {
        try { return new JSONArray(a.getSharedPreferences(PREFS, Activity.MODE_PRIVATE).getString("tabs", "[]")); }
        catch (Exception ignored) { return new JSONArray(); }
    }

    /** The five fixed destinations. Everything else stays reachable inside «المزيد». */
    static final String[][] TABS = {
        {"home", "\u0627\u0644\u0631\u0626\u064a\u0633\u064a\u0629"},
        {"prayer", "\u0627\u0644\u0635\u0644\u0627\u0629"},
        {"quran", "\u0627\u0644\u0642\u0631\u0622\u0646"},
        {"azkar", "\u0627\u0644\u0623\u0630\u0643\u0627\u0631"},
        {"more", "\u0627\u0644\u0645\u0632\u064a\u062f"}
    };

    /** Maps every screen's own key onto the tab that owns it, so the bar always shows where you are. */
    public static String tabFor(String active) {
        if (active == null) return "home";
        switch (active) {
            case "home": return "home";
            case "prayer": case "prayerDashboard": return "prayer";
            case "mushaf": case "quran": case "listening": case "listen": case "recordings": return "quran";
            case "azkar": case "wird": case "friday": return "azkar";
            default: return "more";
        }
    }

    private static Class<?> targetFor(String key) {
        switch (key) {
            case "home": return HomeActivity.class;
            case "prayer": return PrayerDashboardActivity.class;
            case "quran": return MushafPageActivity.class;
            case "azkar": return AzkarActivity.class;
            default: return MoreActivity.class;
        }
    }

    /** Consistent line icon for cards and headers, drawn by the same renderer as the bar. */
    public static View icon(Activity a, String kind) {
        return new IllustratedTabIcon(a, kind == null ? "more" : kind, true);
    }

    private static LinearLayout createBar(Activity a, String active) {
        String current = tabFor(active);
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(AppThemeColors.surface(a));
        bg.setCornerRadii(new float[]{dp(a, 22), dp(a, 22), dp(a, 22), dp(a, 22), 0, 0, 0, 0});
        bar.setBackground(bg);
        bar.setElevation(dp(a, 10));
        bar.setPadding(dp(a, 6), dp(a, 4), dp(a, 6), dp(a, 4));
        for (String[] tab : TABS) {
            bar.addView(makeTabItem(a, tab[0], tab[1], tab[0].equals(current)),
                new LinearLayout.LayoutParams(0, -1, 1f));
        }
        return bar;
    }

    private static View makeTabItem(Activity a, final String key, String labelText, boolean selected) {
        LinearLayout item = new LinearLayout(a);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setPadding(dp(a, 3), dp(a, 5), dp(a, 3), dp(a, 5));
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(a, 16));
        shape.setColor(selected ? Ui.soft(a) : Color.TRANSPARENT);
        item.setBackground(shape);
        item.addView(new IllustratedTabIcon(a, key, selected), new LinearLayout.LayoutParams(dp(a, 25), dp(a, 25)));
        TextView label = new TextView(a);
        label.setText(labelText);
        label.setTextSize(10.5f);
        label.setSingleLine(true);
        label.setGravity(Gravity.CENTER);
        label.setIncludeFontPadding(false);
        label.setTypeface(Typeface.DEFAULT, selected ? Typeface.BOLD : Typeface.NORMAL);
        label.setTextColor(selected ? AppThemeColors.primary(a) : AppThemeColors.muted(a));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(a, 3);
        item.addView(label, lp);
        item.setClickable(true);
        item.setFocusable(true);
        item.setOnClickListener(v -> {
            Intent in = new Intent(a, targetFor(key));
            in.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            a.startActivity(in);
        });
        return item;
    }

    /** The extra sections the cloud config publishes, shown inside «المزيد» so none is lost. */
    public static java.util.List<String[]> contentTabs(Activity a) {
        java.util.List<String[]> out = new java.util.ArrayList<>();
        JSONArray config = readCached(a);
        if (config == null) return out;
        for (int i = 0; i < config.length(); i++) {
            JSONObject row = config.optJSONObject(i);
            if (row == null || !row.optBoolean("visible", true)) continue;
            String key = row.optString("key", "");
            String label = row.optString("label", "").trim().replace("\u0640", "");
            if (key.isEmpty() || label.isEmpty()) continue;
            String lowerKey = key.toLowerCase(java.util.Locale.ROOT);
            String flat = label.replaceAll("\\s+", "");
            if ("reels".equals(lowerKey) || "islamic-reels".equals(lowerKey) || flat.contains("\u0631\u064a\u0644\u0632")) continue;
            if ("qalbi-itmaann".equals(key) || "dua".equals(key) || "khutbah".equals(key) || "khutbahs".equals(key)) continue;
            boolean content = "hadith".equals(lowerKey) || "hadiths".equals(lowerKey) || "khutbah".equals(lowerKey)
                || "sermons".equals(lowerKey) || "sahaba".equals(lowerKey) || "companions".equals(lowerKey)
                || "stories_sahaba".equals(lowerKey) || "home".equals(lowerKey) || "more".equals(lowerKey)
                || flat.contains("\u062d\u062f\u064a\u062b") || flat.contains("\u062e\u0637\u0628") || flat.contains("\u0635\u062d\u0627\u0628");
            if (content) continue;
            if (!key.matches("[A-Za-z][A-Za-z0-9_-]{0,59}")) continue;
            out.add(new String[]{key, label, row.optString("icon", "")});
        }
        return out;
    }

    private static final class IllustratedTabIcon extends View {
        private final String kind;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int gold = Color.rgb(211, 185, 137);
        private final int page = Color.rgb(241, 235, 219);
        private final int ink = Color.rgb(27, 76, 61);
        IllustratedTabIcon(Activity activity, String kind, boolean selected) {
            super(activity);
            this.kind = kind;
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            setAlpha(selected ? 1f : .98f);
        }
        private float d(float value) { return value * getResources().getDisplayMetrics().density; }
        private void fill(Canvas c, int color) { paint.setColor(color); paint.setStyle(Paint.Style.FILL); }
        private void line(int color, float width) { paint.setColor(color); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(d(width)); paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float cx=getWidth()/2f, cy=getHeight()/2f;
            canvas.save();
            float fit = Math.min(getWidth(), getHeight()) / 30f;
            canvas.translate(cx, cy);
            canvas.scale(fit, fit);
            switch (kind) {
                case "prayer": drawMosque3D(canvas); break;
                case "bell": drawBell3D(canvas); break;
                case "gear": drawGear3D(canvas); break;
                case "compass": drawCompass3D(canvas); break;
                case "book": drawBook3D(canvas); break;
                case "moon": drawMoon3D(canvas); break;
                case "shield": drawShield3D(canvas); break;
                case "image": drawImage3D(canvas); break;
                case "palette": drawPalette3D(canvas); break;
                case "azkar": drawTasbeeh3D(canvas); break;
                case "mushaf": drawMushaf3D(canvas); break;
                case "radio": drawMicrophone3D(canvas); break;
                case "quran": case "listening": case "listen": drawMusicNote3D(canvas); break;
                case "tasbeeh": case "sebha": drawTasbeeh3D(canvas); break;
                case "ramadan": drawRamadan3D(canvas); break;
                case "calendar": drawCalendar3D(canvas); break;
                case "home": drawHome3D(canvas); break;
                case "more": drawMore3D(canvas); break;
                default: drawDefault3D(canvas); break;
            }
            canvas.restore();
        }
        private void drawMushaf3D(Canvas c) {
            // A small carved wooden rehal remains visible beneath the open mushaf.
            canvasShadow(c,0xAA000000,1.8f,.7f,1.4f);
            fill(c,0xFF70401F);
            Path standLeft=new Path();standLeft.moveTo(-8,5);standLeft.lineTo(-1,9);standLeft.lineTo(-4,14);standLeft.lineTo(-10,10);standLeft.close();
            Path standRight=new Path();standRight.moveTo(8,5);standRight.lineTo(1,9);standRight.lineTo(4,14);standRight.lineTo(10,10);standRight.close();
            c.drawPath(standLeft,paint);c.drawPath(standRight,paint);
            paint.clearShadowLayer();
            fill(c,0xFFC18445);
            Path standLight=new Path();standLight.moveTo(-7,6);standLight.lineTo(-2,9);standLight.lineTo(-4,11);standLight.close();
            c.drawPath(standLight,paint);
            Path standLight2=new Path();standLight2.moveTo(7,6);standLight2.lineTo(2,9);standLight2.lineTo(4,11);standLight2.close();
            c.drawPath(standLight2,paint);
            line(0xFF5A321B,.7f);c.drawLine(-8,7,-4,10,paint);c.drawLine(8,7,4,10,paint);
            canvasShadow(c, 0x99000000, 2.2f, 1.2f, 1.8f);
            fill(c, 0xFF075A3D); c.drawRoundRect(new RectF(-11,-10,11,10),3,3,paint);
            paint.clearShadowLayer();
            fill(c, 0xFF13A66A); c.drawRoundRect(new RectF(-9,-9,9,8),2,2,paint);
            line(gold,1.2f); c.drawRoundRect(new RectF(-10,-10,10,10),3,3,paint);
            fill(c, page);
            Path l=new Path(); l.moveTo(0,-6);l.quadTo(-5,-9,-8,-6);l.lineTo(-8,6);l.quadTo(-4,4,0,7);l.close();
            Path r=new Path(); r.moveTo(0,-6);r.quadTo(5,-9,8,-6);r.lineTo(8,6);r.quadTo(4,4,0,7);r.close();
            c.drawPath(l,paint);c.drawPath(r,paint);
            line(ink,.75f);c.drawPath(l,paint);c.drawPath(r,paint);c.drawLine(0,-6,0,7,paint);
            line(gold,.8f);c.drawLine(-5,-2,-1,-2,paint);c.drawLine(1,-2,5,-2,paint);c.drawLine(-5,1,-1,1,paint);c.drawLine(1,1,5,1,paint);
            fill(c,0xFFFFE7A8);c.drawCircle(0,-11,1.5f,paint);
        }
        private void drawMicrophone3D(Canvas c) {
            canvasShadow(c,0xAA000000,2f,1f,2f);
            fill(c,0xFF075BC8);c.drawRoundRect(new RectF(-5,-12,5,5),5,5,paint);
            paint.clearShadowLayer();
            fill(c,0xFF12A8E8);c.drawRoundRect(new RectF(-3.7f,-10.5f,2,-1),3,3,paint);
            line(gold,1.1f);c.drawRoundRect(new RectF(-5,-12,5,5),5,5,paint);
            line(page,.7f);for(int x=-2;x<=2;x+=2)c.drawLine(x,-8,x,-2,paint);
            line(gold,1.5f);c.drawArc(new RectF(-9,-7,9,10),0,180,false,paint);c.drawLine(0,10,0,13,paint);c.drawLine(-5,13,5,13,paint);
            line(0xFFFFE7A8,.8f);c.drawArc(new RectF(-12,-13,12,14),205,130,false,paint);
        }
        private void drawMusicNote3D(Canvas c) {
            Path note=new Path();note.moveTo(2,-10);note.lineTo(9,-12);note.lineTo(9,4);note.cubicTo(9,8,3,9,2,6);note.cubicTo(1,3,5,1,7,3);note.lineTo(7,-7);note.lineTo(2,-6);note.close();
            canvasShadow(c,0xAA000000,2f,1f,2f);fill(c,0xFFFF9D00);c.drawPath(note,paint);paint.clearShadowLayer();
            fill(c,0xFFFFD21C);Path shine=new Path();shine.moveTo(3,-9);shine.lineTo(8,-10);shine.lineTo(8,-8);shine.lineTo(3,-7);shine.close();c.drawPath(shine,paint);
            fill(c,0xFFFFF3A6);c.drawOval(new RectF(-7,3,-1,8),paint);
            fill(c,0xFFD6AD68);c.drawOval(new RectF(-8,4,-2,9),paint);
            line(0xFFFFE7B0,.8f);c.drawLine(2,-5,2,1,paint);
        }
        private void drawTasbeeh3D(Canvas c) {
            line(0xFF8C6638,1.8f);c.drawArc(new RectF(-10,-10,10,10),-205,230,false,paint);
            for(int i=0;i<13;i++){double a=Math.toRadians(-205+i*(230.0/12));float x=(float)Math.cos(a)*9.5f,y=(float)Math.sin(a)*9.5f;
                canvasShadow(c,0x99000000,1.4f,.6f,1f);fill(c,(i%2==0)?0xFF13BFA0:0xFF00A878);c.drawCircle(x,y,2.05f,paint);paint.clearShadowLayer();
                fill(c,0xFFFFF0C9);c.drawCircle(x-.55f,y-.65f,.65f,paint);
            }
            fill(c,0xFF9D713E);c.drawCircle(0,-12,2.2f,paint);fill(c,0xFFFFE2A0);c.drawCircle(-.6f,-12.6f,.7f,paint);line(gold,1);c.drawLine(0,-10,0,-8,paint);
        }
        private void drawRamadan3D(Canvas c) {
            // Crescent with a softly raised gold edge.
            canvasShadow(c,0xAA000000,2f,1f,2f);
            fill(c,0xFFB98643);c.drawCircle(-5,-3,8.5f,paint);
            fill(c,0xFFFFE3A0);c.drawCircle(-6,-4,7.6f,paint);
            fill(c,0xFF0C5AC8);c.drawCircle(-2,-6,7.2f,paint);
            paint.clearShadowLayer();
            fill(c,0xFFFFE8B0);c.drawCircle(7,-8,1.2f,paint);c.drawCircle(10,-3,.8f,paint);
            // Hanging Ramadan lantern.
            line(0xFFD7B477,1f);c.drawLine(0,2,0,4,paint);
            Path cap=new Path();cap.moveTo(-4,4);cap.lineTo(4,4);cap.lineTo(3,6);cap.lineTo(-3,6);cap.close();
            fill(c,0xFF9D6B35);c.drawPath(cap,paint);
            canvasShadow(c,0x99000000,1.8f,.6f,1.4f);
            fill(c,0xFF00A6E8);c.drawRoundRect(new RectF(-3.2f,6,3.2f,13),1,1,paint);
            paint.clearShadowLayer();
            fill(c,0xFFFFE64D);c.drawRoundRect(new RectF(-1.7f,7,1.4f,12),.7f,.7f,paint);
            line(0xFF8B6339,.9f);c.drawLine(-4,7,-3,6,paint);c.drawLine(4,7,3,6,paint);c.drawLine(-3,13,3,13,paint);
            fill(c,0xFFFFE3A0);c.drawCircle(0,14,1,paint);
        }
        private void drawCalendar3D(Canvas c) {
            canvasShadow(c,0xAA000000,2f,1f,2f);fill(c,0xFFFFF5E5);c.drawRoundRect(new RectF(-10,-10,10,11),3,3,paint);paint.clearShadowLayer();
            fill(c,0xFFE53935);c.drawRoundRect(new RectF(-9,-9,9,-3),2,2,paint);
            line(gold,1f);c.drawRoundRect(new RectF(-10,-10,10,11),3,3,paint);c.drawLine(-5,-12,-5,-7,paint);c.drawLine(5,-12,5,-7,paint);
            fill(c,0xFF1689E8);for(int row=0;row<2;row++)for(int col=0;col<3;col++)c.drawCircle(-5+col*5,1+row*5,1.2f,paint);
            fill(c,0xFFD9A85F);c.drawCircle(5,6,1.3f,paint);
            fill(c,0xFFFFFFFF);c.drawCircle(-5.4f,-6.5f,.7f,paint);
        }
        private void drawHome3D(Canvas c) {
            Path roof=new Path();roof.moveTo(-12,-1);roof.lineTo(0,-11);roof.lineTo(12,-1);roof.close();
            canvasShadow(c,0xAA000000,2f,1f,2f);fill(c,0xFFB84A16);c.drawPath(roof,paint);paint.clearShadowLayer();
            fill(c,0xFFFFC928);Path roofLight=new Path();roofLight.moveTo(-10,-2);roofLight.lineTo(0,-10);roofLight.lineTo(0,-7);roofLight.lineTo(-7,-1);roofLight.close();c.drawPath(roofLight,paint);
            fill(c,0xFFEEE4CC);c.drawRoundRect(new RectF(-9,-1,9,11),2,2,paint);
            fill(c,0xFF00A6A6);c.drawRoundRect(new RectF(-2,3,2,11),1,1,paint);
            line(gold,.9f);c.drawRoundRect(new RectF(-9,-1,9,11),2,2,paint);
        }
        private void drawMore3D(Canvas c) {
            for(int i=0;i<3;i++){float x=(i-1)*7;
                canvasShadow(c,0xAA000000,1.5f,.5f,1f);fill(c,0xFF9B713B);c.drawCircle(x,0,2.8f,paint);paint.clearShadowLayer();
                fill(c,0xFFFFE4A5);c.drawCircle(x-.7f,-.8f,.9f,paint);
            }
        }
        private void drawMosque3D(Canvas c) {
            // Dome, two minarets and an arched door, in the same green and gold as the rest of the bar.
            canvasShadow(c, 0xAA000000, 2f, 1f, 1.6f);
            fill(c, 0xFF0C5A45);
            c.drawRect(new RectF(-10, -1, 10, 11), paint);
            paint.clearShadowLayer();
            fill(c, 0xFF13A66A);
            c.drawRect(new RectF(-8, 1, 8, 11), paint);
            canvasShadow(c, 0x88000000, 1.6f, .8f, 1f);
            fill(c, 0xFFC9A15B);
            c.drawArc(new RectF(-7, -10, 7, 4), 180, 180, true, paint);
            paint.clearShadowLayer();
            fill(c, 0xFFE8C98C);
            c.drawArc(new RectF(-5.4f, -8.6f, 2f, 2f), 180, 180, true, paint);
            fill(c, 0xFF0C5A45);
            c.drawRect(new RectF(-12, -6, -9, 11), paint);
            c.drawRect(new RectF(9, -6, 12, 11), paint);
            fill(c, 0xFFE8C98C);
            c.drawCircle(-10.5f, -7, 1.6f, paint);
            c.drawCircle(10.5f, -7, 1.6f, paint);
            fill(c, 0xFFF2E7CE);
            c.drawArc(new RectF(-3.4f, 3, 3.4f, 10), 180, 180, true, paint);
            fill(c, gold);
            c.drawCircle(0, -12.5f, 1.2f, paint);
            line(gold, .9f);
            c.drawLine(-10, 11, 10, 11, paint);
        }

        private void drawBell3D(Canvas c) {
            canvasShadow(c, 0xAA000000, 1.8f, .8f, 1.4f);
            fill(c, 0xFF0C5A45);
            Path bell = new Path();
            bell.moveTo(-7, 6);
            bell.lineTo(-7, -1);
            bell.quadTo(-7, -8, 0, -8);
            bell.quadTo(7, -8, 7, -1);
            bell.lineTo(7, 6);
            bell.close();
            c.drawPath(bell, paint);
            paint.clearShadowLayer();
            fill(c, 0xFF13A66A);
            c.drawRoundRect(new RectF(-5.2f, -5.6f, 5.2f, 5.2f), 5, 5, paint);
            fill(c, gold);
            c.drawCircle(0, -9.4f, 1.3f, paint);
            c.drawRoundRect(new RectF(-3, 6.4f, 3, 8.6f), 1.4f, 1.4f, paint);
            line(gold, .9f);
            c.drawLine(-8.4f, 6, 8.4f, 6, paint);
        }

        private void drawGear3D(Canvas c) {
            fill(c, 0xFF0C5A45);
            for (int i = 0; i < 8; i++) {
                c.save();
                c.rotate(i * 45);
                c.drawRoundRect(new RectF(-1.7f, -11.4f, 1.7f, -6.6f), 1.2f, 1.2f, paint);
                c.restore();
            }
            c.drawCircle(0, 0, 8, paint);
            fill(c, 0xFF13A66A);
            c.drawCircle(0, 0, 5.6f, paint);
            fill(c, gold);
            c.drawCircle(0, 0, 2.2f, paint);
        }

        private void drawCompass3D(Canvas c) {
            canvasShadow(c, 0xAA000000, 1.8f, .8f, 1.4f);
            fill(c, 0xFF0C5A45);
            c.drawCircle(0, 0, 11, paint);
            paint.clearShadowLayer();
            fill(c, 0xFFF2E7CE);
            c.drawCircle(0, 0, 8.6f, paint);
            fill(c, gold);
            Path north = new Path();
            north.moveTo(0, -7); north.lineTo(3.2f, 0); north.lineTo(-3.2f, 0); north.close();
            c.drawPath(north, paint);
            fill(c, 0xFF7C8C84);
            Path south = new Path();
            south.moveTo(0, 7); south.lineTo(3.2f, 0); south.lineTo(-3.2f, 0); south.close();
            c.drawPath(south, paint);
            fill(c, 0xFF0C5A45);
            c.drawCircle(0, 0, 1.2f, paint);
        }

        private void drawBook3D(Canvas c) {
            canvasShadow(c, 0xAA000000, 1.8f, .8f, 1.4f);
            fill(c, 0xFF0C5A45);
            c.drawRoundRect(new RectF(-9, -10, 9, 10), 2, 2, paint);
            paint.clearShadowLayer();
            fill(c, 0xFFF2E7CE);
            c.drawRoundRect(new RectF(-6.4f, -10, 9, 10), 1.6f, 1.6f, paint);
            fill(c, gold);
            c.drawRoundRect(new RectF(-9, -10, -6.4f, 10), 1.6f, 1.6f, paint);
            line(c == null ? gold : 0xFFB9C7BE, .9f);
            c.drawLine(-3.6f, -5, 6, -5, paint);
            c.drawLine(-3.6f, -1.5f, 6, -1.5f, paint);
            c.drawLine(-3.6f, 2, 2.5f, 2, paint);
        }

        private void drawMoon3D(Canvas c) {
            canvasShadow(c, 0xAA000000, 1.8f, .8f, 1.4f);
            fill(c, gold);
            c.drawCircle(0, 0, 10, paint);
            paint.clearShadowLayer();
            fill(c, 0xFFF6F1E4);
            c.drawCircle(-3.4f, -2.2f, 9, paint);
            fill(c, gold);
            c.drawCircle(7.6f, -7.4f, 1.5f, paint);
            c.drawCircle(10.2f, 1.6f, 1.1f, paint);
        }

        private void drawShield3D(Canvas c) {
            canvasShadow(c, 0xAA000000, 1.8f, .8f, 1.4f);
            Path shield = new Path();
            shield.moveTo(0, -11);
            shield.lineTo(9, -7);
            shield.lineTo(9, 1);
            shield.quadTo(9, 8, 0, 11);
            shield.quadTo(-9, 8, -9, 1);
            shield.lineTo(-9, -7);
            shield.close();
            fill(c, 0xFF0C5A45);
            c.drawPath(shield, paint);
            paint.clearShadowLayer();
            line(gold, 1.1f);
            c.drawPath(shield, paint);
            fill(c, gold);
            c.drawCircle(0, 0, 2.6f, paint);
        }

        private void drawImage3D(Canvas c) {
            canvasShadow(c, 0xAA000000, 1.8f, .8f, 1.4f);
            fill(c, 0xFF0C5A45);
            c.drawRoundRect(new RectF(-11, -8, 11, 8), 2.4f, 2.4f, paint);
            paint.clearShadowLayer();
            fill(c, 0xFF13A66A);
            c.drawRoundRect(new RectF(-9, -6, 9, 6), 1.8f, 1.8f, paint);
            fill(c, 0xFFF2E7CE);
            Path hill = new Path();
            hill.moveTo(-9, 6); hill.lineTo(-2, -1); hill.lineTo(3, 4); hill.lineTo(6, 1); hill.lineTo(9, 6); hill.close();
            c.drawPath(hill, paint);
            fill(c, gold);
            c.drawCircle(5, -3.4f, 1.8f, paint);
        }

        private void drawPalette3D(Canvas c) {
            canvasShadow(c, 0xAA000000, 1.8f, .8f, 1.4f);
            fill(c, 0xFF0C5A45);
            c.drawCircle(0, 0, 10.5f, paint);
            paint.clearShadowLayer();
            fill(c, 0xFFF2E7CE);
            c.drawCircle(0, 0, 8.4f, paint);
            fill(c, gold); c.drawCircle(-3.4f, -3.4f, 2, paint);
            fill(c, 0xFF13A66A); c.drawCircle(3.4f, -3.4f, 2, paint);
            fill(c, 0xFFB0553F); c.drawCircle(0, 3.4f, 2, paint);
        }

        private void drawDefault3D(Canvas c) { drawMusicNote3D(c); }
        private void canvasShadow(Canvas c,int color,float radius,float dx,float dy) { paint.setShadowLayer(d(radius),d(dx),d(dy),color); }
        private void drawRamadan(Canvas c) {
            line(gold,1.7f); c.drawArc(new RectF(-9,-10,9,10),-55,290,false,paint);
            fill(c,gold); c.drawCircle(5,-6,1.2f,paint); c.drawCircle(9,-10,1f,paint);
            fill(c,page); c.drawCircle(-2,0,7,paint);
            fill(c,ink); c.drawCircle(1,-3,7,paint);
            fill(c,gold); c.drawCircle(-8,9,1.2f,paint); c.drawCircle(0,12,1f,paint); c.drawCircle(8,9,1.2f,paint);
        }
        private void drawTasbeeh(Canvas c) {
            line(gold,1.2f); c.drawArc(new RectF(-10,-10,10,10),-205,230,false,paint);
            for(int i=0;i<11;i++){ double a=Math.toRadians(-205+i*23); float x=(float)Math.cos(a)*9.5f,y=(float)Math.sin(a)*9.5f; fill(c,(i%2==0)?page:gold); c.drawCircle(x,y,1.65f,paint); }
            fill(c,gold); c.drawCircle(0,-12,2,paint); c.drawLine(0,-10,0,-7,paint);
        }
        private void drawListening(Canvas c) {
            fill(c,0xFF173F34); c.drawRoundRect(new RectF(-10,-10,10,10),3,3,paint);
            line(gold,1f); c.drawRoundRect(new RectF(-10,-10,10,10),3,3,paint);
            line(page,1.1f); c.drawLine(-5,-5,-5,5,paint); c.drawLine(-5,-5,1,-5,paint); c.drawLine(-5,0,0,0,paint);
            fill(c,gold); Path p=new Path(); p.moveTo(2,-4);p.lineTo(8,0);p.lineTo(2,4);p.close();c.drawPath(p,paint);
        }
        private void drawHome(Canvas c) {
            Path roof=new Path(); roof.moveTo(-12,-1);roof.lineTo(0,-11);roof.lineTo(12,-1);roof.close();
            fill(c,gold);c.drawPath(roof,paint);
            fill(c,page);c.drawRoundRect(new RectF(-9,-1,9,11),2,2,paint);
            fill(c,ink);c.drawRoundRect(new RectF(-2,3,2,11),1,1,paint);
            fill(c,gold);c.drawRect(-11,-1,-9,1,paint);c.drawRect(9,-1,11,1,paint);
        }
        private void drawMore(Canvas c) {
            fill(c,gold); c.drawCircle(-7,0,2.2f,paint);c.drawCircle(0,0,2.2f,paint);c.drawCircle(7,0,2.2f,paint);
        }
        private void drawMushaf(Canvas c) {
            RectF cover=new RectF(-10,-10,10,10);
            fill(c,0xFF173F34);c.drawRoundRect(cover,3,3,paint);
            line(gold,1.1f);c.drawRoundRect(cover,3,3,paint);
            fill(c,page);c.drawRoundRect(new RectF(-8,-8,8,8),2,2,paint);
            Path left=new Path();left.moveTo(0,-6);left.quadTo(-4,-8,-7,-6);left.lineTo(-7,6);left.quadTo(-3,4,0,7);left.close();
            Path right=new Path();right.moveTo(0,-6);right.quadTo(4,-8,7,-6);right.lineTo(7,6);right.quadTo(3,4,0,7);right.close();
            fill(c,page);c.drawPath(left,paint);c.drawPath(right,paint);
            line(ink,.7f);c.drawPath(left,paint);c.drawPath(right,paint);c.drawLine(0,-6,0,7,paint);
            line(gold,.7f);c.drawLine(-5,-2,-1,-2,paint);c.drawLine(1,-2,5,-2,paint);c.drawLine(-5,1,-1,1,paint);c.drawLine(1,1,5,1,paint);
            fill(c,gold);c.drawCircle(0,-11.5f,1.4f,paint);
        }
        private void drawMicrophone(Canvas c) {
            fill(c,0xFF173D50);c.drawRoundRect(new RectF(-5,-11,5,5),5,5,paint);
            line(gold,1);c.drawRoundRect(new RectF(-5,-11,5,5),5,5,paint);
            line(page,.65f);for(int x=-2;x<=2;x+=2)c.drawLine(x,-7,x,-1,paint);
            line(gold,1.3f);c.drawArc(new RectF(-9,-7,9,10),0,180,false,paint);
            c.drawLine(0,10,0,13,paint);c.drawLine(-5,13,5,13,paint);
            line(0x99EBC77E,.8f);c.drawArc(new RectF(-12,-13,12,14),205,130,false,paint);
        }
        private void drawCalendar(Canvas c) {
            fill(c,page);c.drawRoundRect(new RectF(-10,-10,10,10),2,2,paint);
            line(gold,1.1f);c.drawRoundRect(new RectF(-10,-10,10,10),2,2,paint);
            fill(c,0xFF1B5948);c.drawRoundRect(new RectF(-9,-9,9,-3),1.5f,1.5f,paint);
            line(gold,1.2f);c.drawLine(-5,-12,-5,-7,paint);c.drawLine(5,-12,5,-7,paint);
            fill(c,ink);
            for(int row=0;row<2;row++)for(int col=0;col<3;col++)c.drawCircle(-5+col*5,1+row*5,1.05f,paint);
            fill(c,gold);c.drawCircle(5,6,1.2f,paint);
        }
    }

    private static String emojiForTab(String key, String fallback) {
        switch (key) {
            case "mushaf": return "📖";
            case "ramadan": return "🏮";
            case "dua": return "💚";
            case "qalbi-itmaann": return "💚";
            case "radio": return "🎙️";
            case "quran": case "listening": case "listen": return "🎧";
            case "calendar": return "📆";
            case "tasbeeh": case "sebha": return "📿";
            case "home": return "🏠";
            case "website": return "🌐";
            case "more": return "⋯";
            default: return (fallback == null || fallback.trim().isEmpty()) ? "✨" : fallback;
        }
    }

    private static String localizedLabel(int index,int lang,String fallback) {
        String[][] names={{"المزيد","More","Plus","مزید","Daha Fazla"},{"رمضان","Ramadan","Ramadan","رمضان","Ramazan"},{"السبحة","Tasbeeh","Tasbih","تسبیح","Tesbih"},{"النتيجة","Calendar","Calendrier","کیلنڈر","Takvim"},{"الإذاعة","Radio","Radio","ریڈیو","Radyo"},{"استماع","Listen","Écoute","تلاوت","Dinle"},{"المصحف","Mushaf","Coran","قرآن","Mushaf"},{"الرئيسية","Home","Accueil","مرکزی","Ana Sayfa"}};
        return index>=0&&index<names.length?names[index][lang]:fallback;
    }
    private static int indexOf(String key){for(int i=0;i<KEYS.length;i++)if(KEYS[i].equals(key))return i;return -1;}
    private static int dp(Activity a,float n){return(int)(n*a.getResources().getDisplayMetrics().density+.5f);}
}
