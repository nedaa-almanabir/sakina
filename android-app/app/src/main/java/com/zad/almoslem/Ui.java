package com.zad.almoslem;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The app's design system: one place for spacing, shapes, type and colour so every
 * screen shares the same quiet look. Screens build views with these helpers instead
 * of inventing their own padding, radius and colour on each line.
 */
public final class Ui {
    private Ui() {}

    public static int dp(Activity a, float value) {
        return (int) (value * a.getResources().getDisplayMetrics().density + .5f);
    }

    public static int bg(Activity a) { return AppThemeColors.bg(a); }
    public static int surface(Activity a) { return AppThemeColors.surface(a); }
    public static int ink(Activity a) { return AppThemeColors.text(a); }
    public static int muted(Activity a) { return AppThemeColors.muted(a); }
    public static int primary(Activity a) { return AppThemeColors.primary(a); }

    /** Soft tint behind selected items and icon badges. */
    public static int soft(Activity a) {
        return AppThemeColors.isDark(a) ? Color.rgb(27, 46, 40) : Color.rgb(232, 240, 234);
    }

    public static int gold(Activity a) {
        return AppThemeColors.isDark(a) ? Color.rgb(214, 180, 120) : Color.rgb(166, 128, 66);
    }

    public static int line(Activity a) {
        return AppThemeColors.isDark(a) ? Color.rgb(34, 48, 43) : Color.rgb(226, 231, 225);
    }

    public static GradientDrawable round(Activity a, int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(a, radius));
        return d;
    }

    /** The standard surface card: white panel, hairline border, generous radius. */
    public static GradientDrawable card(Activity a) {
        GradientDrawable d = round(a, surface(a), 18);
        d.setStroke(dp(a, 1), line(a));
        return d;
    }

    public static TextView text(Activity a, String value, float size, int color, boolean bold) {
        TextView t = new TextView(a);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    /** Section label with a short gold rule above it, used to separate groups. */
    public static View sectionTitle(Activity a, String title) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(a, 18), 0, dp(a, 10));
        View rule = new View(a);
        rule.setBackground(round(a, gold(a), 2));
        LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(dp(a, 26), dp(a, 3));
        ruleLp.bottomMargin = dp(a, 8);
        box.addView(rule, ruleLp);
        TextView t = text(a, title, 15.5f, ink(a), true);
        box.addView(t);
        return box;
    }

    public static View badge(Activity a, String icon, float size) {
        LinearLayout holder = new LinearLayout(a);
        holder.setGravity(Gravity.CENTER);
        holder.setBackground(round(a, soft(a), 14));
        View glyph = AppTabs.icon(a, icon);
        holder.addView(glyph, new LinearLayout.LayoutParams(dp(a, size), dp(a, size)));
        return holder;
    }

    /** A tappable row: icon badge, title, optional subtitle, chevron. */
    public static View row(Activity a, String icon, String title, String subtitle, final Runnable action) {
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(a, 12), dp(a, 12), dp(a, 12), dp(a, 12));
        card.setBackground(card(a));
        card.addView(badge(a, icon, 24), new LinearLayout.LayoutParams(dp(a, 42), dp(a, 42)));

        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = text(a, title, 14.5f, ink(a), true);
        body.addView(name);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = text(a, subtitle, 11.5f, muted(a), false);
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-1, -2);
            subLp.topMargin = dp(a, 3);
            sub.setMaxLines(2);
            body.addView(sub, subLp);
        }
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(0, -2, 1f);
        bodyLp.setMargins(dp(a, 10), 0, dp(a, 6), 0);
        card.addView(body, bodyLp);

        TextView arrow = text(a, "‹", 22, muted(a), false);
        arrow.setGravity(Gravity.CENTER);
        card.addView(arrow, new LinearLayout.LayoutParams(dp(a, 18), -2));

        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> action.run());
        return card;
    }

    /** A compact tile for the two-column grids. */
    public static View tile(Activity a, String icon, String title, final Runnable action) {
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(a, 12), dp(a, 12), dp(a, 12), dp(a, 12));
        card.setBackground(card(a));
        card.setMinimumHeight(dp(a, 84));
        card.addView(badge(a, icon, 22), new LinearLayout.LayoutParams(dp(a, 36), dp(a, 36)));
        TextView name = text(a, title, 13.5f, ink(a), true);
        name.setMaxLines(2);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(-1, -2);
        nameLp.topMargin = dp(a, 8);
        card.addView(name, nameLp);
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> action.run());
        return card;
    }

    /** Lays views out in equal-width columns with a fixed gap. */
    public static void grid(LinearLayout root, java.util.List<View> items, int columns, int gapDp) {
        Activity a = (Activity) root.getContext();
        for (int i = 0; i < items.size(); i += columns) {
            LinearLayout line = new LinearLayout(a);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            for (int c = 0; c < columns; c++) {
                int index = i + c;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                if (c < columns - 1) lp.setMarginEnd(dp(a, gapDp));
                if (index < items.size()) {
                    line.addView(items.get(index), lp);
                } else {
                    View filler = new View(a);
                    line.addView(filler, lp);
                }
            }
            LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(-1, -2);
            lineLp.bottomMargin = dp(a, gapDp);
            root.addView(line, lineLp);
        }
    }

    public interface Pick { void onPick(int index); }

    /** Two-option (or more) segmented switch, the same shape everywhere it appears. */
    public static LinearLayout segmented(final Activity a, String[] labels, int selected, final Pick pick) {
        final LinearLayout seg = new LinearLayout(a);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        seg.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        seg.setBackground(round(a, soft(a), 14));
        seg.setPadding(dp(a, 4), dp(a, 4), dp(a, 4), dp(a, 4));
        for (String label : labels) {
            TextView opt = text(a, label, 12, muted(a), true);
            opt.setGravity(Gravity.CENTER);
            opt.setPadding(dp(a, 18), dp(a, 7), dp(a, 18), dp(a, 7));
            seg.addView(opt, new LinearLayout.LayoutParams(-2, -2));
        }
        paintSegmented(a, seg, selected);
        for (int i = 0; i < seg.getChildCount(); i++) {
            final int index = i;
            seg.getChildAt(i).setOnClickListener(v -> { paintSegmented(a, seg, index); pick.onPick(index); });
        }
        return seg;
    }

    public static void paintSegmented(Activity a, LinearLayout seg, int selected) {
        if (seg == null) return;
        for (int i = 0; i < seg.getChildCount(); i++) {
            TextView item = (TextView) seg.getChildAt(i);
            boolean on = i == selected;
            item.setTextColor(on ? Color.WHITE : muted(a));
            item.setBackground(on ? round(a, primary(a), 10) : round(a, Color.TRANSPARENT, 10));
        }
    }

    /** Solid primary action button with a rounded, flat look. */
    public static TextView button(Activity a, String label, boolean filled, final Runnable action) {
        TextView b = text(a, label, 14f, filled ? Color.WHITE : primary(a), true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(a, 14), dp(a, 13), dp(a, 14), dp(a, 13));
        b.setBackground(filled ? round(a, primary(a), 14) : card(a));
        b.setClickable(true);
        b.setFocusable(true);
        b.setOnClickListener(v -> action.run());
        return b;
    }
}
