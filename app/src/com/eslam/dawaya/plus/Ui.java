package com.eslam.dawaya.plus;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.app.Dialog;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.Window;
import android.view.WindowManager;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.OvershootInterpolator;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Design tokens (light + dark) and small view builders. Call apply() before building views. */
public final class Ui {
    // surfaces
    public static int BG = 0xFFF4F9FA;
    public static int CARD = 0xFFFFFFFF;
    public static int CARD2 = 0xFFE9F1F4;
    public static int FIELD = 0xFFEFF5F7;
    public static int LINE = 0xFFDEE8EC;
    // ink
    public static int TEXT = 0xFF0B2545;
    public static int MUTED = 0xFF5B6B79;
    // brand
    public static int ACCENT = 0xFF0E7A6E;
    public static int ACCENT_INK = 0xFF0B6E64;
    public static int ACCENT_SOFT = 0xFFDCF0EC;
    public static int ON_ACCENT = 0xFFFFFFFF;
    // status
    public static int BAD = 0xFFB3261E;
    public static int BAD_SOFT = 0xFFFCE8E6;
    public static int WARN = 0xFF8A5B00;
    public static int WARN_SOFT = 0xFFFFF3DC;

    private Ui() {}

    /** Explicit dialog theme so DatePickerDialog/TimePickerDialog/AlertDialog always match app theme. */
    public static int dialogTheme(Context c) {
        return Theme.dark(c) ? R.style.AppDialogDark : R.style.AppDialogLight;
    }

    /** Load the palette for the current theme mode. */
    public static void apply(Context c) {
        if (Theme.dark(c)) {
            BG = 0xFF0A0F17;
            CARD = 0xFF121A26;
            CARD2 = 0xFF1B2636;
            FIELD = 0xFF16202E;
            LINE = 0xFF233245;
            TEXT = 0xFFF0F5FA;
            MUTED = 0xFF93A5B8;
            ACCENT = 0xFF2DD4BF;
            ACCENT_INK = 0xFF5EEAD4;
            ACCENT_SOFT = 0xFF113538;
            ON_ACCENT = 0xFF042420;
            BAD = 0xFFF87171;
            BAD_SOFT = 0xFF3A1D22;
            WARN = 0xFFFBBF24;
            WARN_SOFT = 0xFF362A14;
        } else {
            BG = 0xFFF4F9FA;
            CARD = 0xFFFFFFFF;
            CARD2 = 0xFFE9F1F4;
            FIELD = 0xFFEFF5F7;
            LINE = 0xFFDEE8EC;
            TEXT = 0xFF0B2545;
            MUTED = 0xFF5B6B79;
            ACCENT = 0xFF0E7A6E;
            ACCENT_INK = 0xFF0B6E64;
            ACCENT_SOFT = 0xFFDCF0EC;
            ON_ACCENT = 0xFFFFFFFF;
            BAD = 0xFFB3261E;
            BAD_SOFT = 0xFFFCE8E6;
            WARN = 0xFF8A5B00;
            WARN_SOFT = 0xFFFFF3DC;
        }
    }

    /** A stock amount as it should read on screen: 30, not 30.0; and 12.5 stays 12.5. */
    public static String qty(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.001) return String.valueOf((long) Math.rint(v));
        String t = String.format(java.util.Locale.US, "%.2f", v);
        while (t.endsWith("0")) t = t.substring(0, t.length() - 1);
        if (t.endsWith(".")) t = t.substring(0, t.length() - 1);
        return t;
    }

    /** Reads a stock amount typed by the user, whole or fractional. -1 when it is not a number. */
    public static double numOf(String raw) {
        try {
            String t = raw == null ? "" : raw.trim().replace('\u066B', '.').replace(',', '.');
            if (t.length() == 0) return -1;
            double d = Double.parseDouble(t);
            return d < 0 ? -1 : d;
        } catch (Throwable e) {
            return -1;
        }
    }

    public static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics());
    }

    public static TextView text(Context c, String s, float sp, int color, boolean bold) {
        views++;
        TextView t = new TextView(c);
        t.setText(s == null ? "" : s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(bold ? Typeface.create("sans-serif-medium", Typeface.BOLD) : Typeface.DEFAULT);
        t.setLineSpacing(dp(c, 2), 1f);
        // A dialog is its own window and does not inherit the shell's RTL, so the paragraph
        // direction is pinned here: an Arabic-first string must lay out right to left whatever
        // the window thinks, or a date like «الخميس 10 ديسمبر» comes out in reverse order.
        t.setTextDirection(TextView.TEXT_DIRECTION_FIRST_STRONG_RTL);
        return t;
    }

    public static TextView h1(Context c, String s) {
        return text(c, s, 24, TEXT, true);
    }

    public static TextView h2(Context c, String s) {
        return text(c, s, 16.5f, TEXT, true);
    }

    public static TextView cap(Context c, String s) {
        return text(c, s, 12.5f, MUTED, false);
    }

    public static TextView label(Context c, String s) {
        return text(c, s, 11.5f, MUTED, true);
    }

    public static GradientDrawable bg(int color, float radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static GradientDrawable stroke(int fill, float radiusDp, int strokeColor, float strokeDp, Context c) {
        GradientDrawable d = bg(fill, radiusDp, c);
        d.setStroke(Math.max(1, dp(c, strokeDp)), strokeColor);
        return d;
    }

    public static LinearLayout card(Context c) {
        views++;
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(stroke(CARD, 18, LINE, 0.8f, c));
        int p = dp(c, 16);
        l.setPadding(p, p, p, p);
        l.setElevation(dp(c, 1.5f));
        return l;
    }

    public static LinearLayout card(Context c, int color, float radiusDp, float padDp) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(bg(color, radiusDp, c));
        int p = dp(c, padDp);
        l.setPadding(p, p, p, p);
        return l;
    }

    public static LinearLayout row(Context c) {
        views++;
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    /** Small rounded label. */
    public static TextView pill(Context c, String label, int bg, int fg, float sp) {
        TextView t = text(c, label, sp, fg, true);
        t.setGravity(Gravity.CENTER);
        // A pill holds a whole label: if it does not fit one line it takes a second, it never
        // ends in an ellipsis or a clipped letter.
        t.setSingleLine(false);
        t.setMaxLines(2);
        t.setEllipsize(null);
        t.setBackground(bg(bg, 12, c));
        t.setPadding(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 8));
        return t;
    }

    /** Status chip: soft background, coloured text, fixed height so rows line up. */
    public static TextView chip(Context c, String label, int bg, int fg) {
        TextView t = text(c, label, 11.5f, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(false);
        t.setMaxLines(2);
        t.setEllipsize(null);
        t.setMinWidth(dp(c, 62));
        t.setBackground(bg(bg, 10, c));
        t.setPadding(dp(c, 8), dp(c, 8), dp(c, 8), dp(c, 8));
        return t;
    }

    public static TextView button(Context c, String label) {
        TextView t = text(c, label, 15, ON_ACCENT, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(bg(ACCENT, 14, c));
        t.setPadding(dp(c, 16), dp(c, 16), dp(c, 16), dp(c, 16));
        t.setMinHeight(dp(c, 48));
        press(t);
        return t;
    }

    public static TextView buttonSmall(Context c, String label) {
        TextView t = text(c, label, 13, ON_ACCENT, true);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(false);
        t.setMaxLines(2);
        t.setEllipsize(null);
        t.setBackground(bg(ACCENT, 12, c));
        t.setPadding(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 8));
        t.setMinHeight(dp(c, 48));
        press(t);
        return t;
    }

    public static TextView ghost(Context c, String label, int color) {
        TextView t = text(c, label, 13.5f, color, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 8), dp(c, 8), dp(c, 8), dp(c, 8));
        t.setMinHeight(dp(c, 48));
        press(t);
        return t;
    }

    /** Outline button, used for secondary actions so they read as buttons, not loose words. */
    public static TextView outline(Context c, String label, int color) {
        TextView t = text(c, label, 13.5f, color, true);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(false);
        t.setMaxLines(2);
        t.setEllipsize(null);
        t.setBackground(stroke(CARD, 12, LINE, 1, c));
        t.setPadding(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 8));
        t.setMinHeight(dp(c, 48));
        press(t);
        return t;
    }

    public static View hairline(Context c) {
        views++;
        View v = new View(c);
        v.setBackgroundColor(LINE);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
        return v;
    }

    public static View hairline(Context c, float topDp, float bottomDp) {
        View v = hairline(c);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1);
        p.topMargin = dp(c, topDp);
        p.bottomMargin = dp(c, bottomDp);
        v.setLayoutParams(p);
        return v;
    }

    /** Thin progress bar; pct 0..100. */
    public static LinearLayout bar(Context c, int pct, int color) {
        if (pct < 0) pct = 0;
        if (pct > 100) pct = 100;
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setBackground(bg(CARD2, 5, c));
        if (pct > 0) {
            View f = new View(c);
            f.setBackground(bg(color, 5, c));
            l.addView(f, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, pct));
        }
        if (pct < 100) {
            View e = new View(c);
            l.addView(e, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 100 - pct));
        }
        return l;
    }

    public static LinearLayout.LayoutParams barLp(Context c, float topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 7));
        p.topMargin = dp(c, topDp);
        return p;
    }

    public static ImageView icon(Context c, int res, int color, int sizeDp) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(res);
        iv.setColorFilter(color);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return iv;
    }

    public static View space(Context c, float dp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, dp)));
        return v;
    }

    public static View gap(Context c, float dp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, dp), 1));
        return v;
    }

    public static LinearLayout.LayoutParams wide(Context c, float topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(c, topDp);
        return p;
    }

    public static LinearLayout.LayoutParams wideGap(Context c, float topDp, float bottomDp) {
        LinearLayout.LayoutParams p = wide(c, topDp);
        p.bottomMargin = dp(c, bottomDp);
        return p;
    }

    /** The screen's own title with an optional line under it, sized like the approved home header. */
    public static LinearLayout headCol(Context c, String title, String sub) {
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(h1(c, title));
        if (sub != null && sub.length() > 0) {
            TextView s = cap(c, sub);
            s.setPadding(0, dp(c, 8), 0, 0);
            col.addView(s);
        }
        return col;
    }

    /** A heading inside a card, with an optional count chip on the far side of the row. */
    public static LinearLayout cardHead(Context c, String title, String chipText) {
        LinearLayout row = row(c);
        // The title keeps its own width and the count sits right beside it. A weighted title
        // filled the row and pushed the count into the opposite corner, away from its heading.
        TextView head = h2(c, title);
        row.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (chipText != null && chipText.length() > 0) {
            TextView chip = chip(c, chipText, CARD2, MUTED);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginStart(dp(c, 10));
            row.addView(chip, lp);
        }
        View spacer = new View(c);
        row.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        return row;
    }

    /** A soft panel for grouped facts or numbers; the home tally and the form's balance use it. */
    public static LinearLayout panel(Context c, float padDp) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(bg(CARD2, 14, c));
        int p = dp(c, padDp);
        l.setPadding(p, p, p, p);
        return l;
    }

    /** One number over its label, equal width in a row of them. */
    public static LinearLayout statBox(Context c, String value, String label, int color) {
        if ("0".equals(value)) color = MUTED;
        LinearLayout b = new LinearLayout(c);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setBackground(bg(CARD2, 14, c));
        int p = dp(c, 10);
        b.setPadding(p, dp(c, 16), p, dp(c, 16));
        TextView v = text(c, value, 21, color, true);
        v.setGravity(Gravity.CENTER);
        v.setSingleLine(true);
        b.addView(v);
        TextView l = label(c, label);
        l.setGravity(Gravity.CENTER);
        l.setPadding(0, dp(c, 8), 0, 0);
        b.addView(l);
        return b;
    }

    /** A field-shaped row that opens a picker, with the value and a chevron. */
    public static LinearLayout pickRow(Context c, String value, int heightDp) {
        LinearLayout r = row(c);
        r.setBackground(bg(FIELD, 12, c));
        int p = dp(c, 16);
        r.setPadding(p, 0, p, 0);
        TextView t = text(c, value, 15, TEXT, false);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        r.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView chev = text(c, "\u2039", 16, MUTED, true);
        chev.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMarginStart(dp(c, 10));
        r.addView(chev, clp);
        r.setMinimumHeight(0);
        return r;
    }

    /** Rounded field background shared by every text input, so they all sit at the same height. */
    public static void fieldStyle(Context c, android.widget.EditText e, int heightDp) {
        e.setTextColor(TEXT);
        e.setHintTextColor(MUTED);
        e.setTextSize(15);
        e.setBackground(bg(FIELD, 12, c));
        e.setPadding(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 8));
        e.setIncludeFontPadding(false);
        fieldAlign(e);
        // The height is carried by the layout params, not by a minimum: a min-height is not
        // honoured by every parent (a ScrollView measures with UNSPECIFIED height), and the
        // field came out at its text height on the device.
        e.setMinimumHeight(0);
        e.setMinHeight(0);
    }

    /** A text box's own text sits on the right and reads RTL, whatever field it is. */
    public static void fieldAlign(android.widget.EditText e) {
        e.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        e.setTextDirection(TextView.TEXT_DIRECTION_FIRST_STRONG_RTL);
    }

    /** The line under a screen title: centred, and full width so it does not have to wrap. */
    public static TextView pageNote(Context c, String sub) {
        TextView s = cap(c, sub);
        s.setGravity(Gravity.START);
        return s;
    }

    /** The layout params a field needs: a fixed height, so every box on a page is the same. */
    public static LinearLayout.LayoutParams fieldLp(Context c, int heightDp) {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, heightDp));
    }

    /** Force right-to-left layout on a whole view tree. A dialog is its own window and does not
     *  inherit the shell's direction, so every dialog root has to be told; children inherit from
     *  the root they are added to, and the walk covers views built before the call. */
    public static void rtl(View v) {
        if (v == null) return;
        v.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) rtl(g.getChildAt(i));
        }
    }

    /** The screen's own title, on the same start line as everything else, with an optional
     *  line under it. Same type as the home header so every screen reads at the same size. */
    public static LinearLayout pageTitle(Context c, String title, String sub) {
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.START);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        TextView t = h1(c, title);
        t.setGravity(Gravity.START);
        col.addView(t, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (sub != null && sub.length() > 0) {
            TextView s = cap(c, sub);
            s.setGravity(Gravity.START);
            s.setPadding(0, dp(c, 8), 0, 0);
            col.addView(s, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return col;
    }

    /** How tall the system navigation bar is, so a full-screen sheet can keep clear of it. */
    public static int navBar(Context c) {
        try {
            int id = c.getResources().getIdentifier("navigation_bar_height", "dimen", "android");
            if (id > 0) return c.getResources().getDimensionPixelSize(id);
        } catch (Throwable ignored) {
        }
        return dp(c, 48);
    }

    /** The one add action of a screen, in its header, where nothing floats over the content. */
    public static TextView headerAdd(Context c) {
        TextView t = text(c, "+", 24, ON_ACCENT, false);
        t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);
        t.setBackground(bg(ACCENT, 14, c));
        press(t);
        return t;
    }

    // ---------- how much work a rebuild is ----------
    private static int views = 0;

    /** Views built since the process started; the log uses the delta of a rebuild. */
    public static int viewCount() {
        return views;
    }

    // ---------- one spacing scale ----------
    /** The only spacing steps in the app: 8 inside a group, 16 for a card, 24 between groups. */
    public static final int GAP = 8;
    public static final int PAD = 16;
    public static final int GROUP = 24;

    // ---------- motion ----------
    /** Nothing linear, nothing near a second. */
    public static final int PRESS_IN = 110;
    public static final int PRESS_OUT = 240;
    public static final int MOVE = 260;

    /** Ease-out for every movement; the spring back is the only overshoot. */
    public static Interpolator ease() {
        return new DecelerateInterpolator(1.8f);
    }

    /** Press feedback: shrink to 0.96 while the finger is down, spring back on release. */
    public static void press(final View v) {
        if (v == null) return;
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    view.animate().scaleX(0.96f).scaleY(0.96f)
                            .setDuration(PRESS_IN).setInterpolator(ease()).start();
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    view.animate().scaleX(1f).scaleY(1f).setDuration(PRESS_OUT)
                            .setInterpolator(new OvershootInterpolator(1.6f)).start();
                }
                return false;
            }
        });
    }

    /** A rounded rectangle with only its top corners rounded: the shape of a sheet. */
    public static GradientDrawable roundedTop(int color, float radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        float r = dp(c, radiusDp);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        return g;
    }

    /**
     * A secondary panel is a sheet, not a page: it comes up from the bottom edge and stops short of
     * the top, over a dimmed page that stays visible behind it. A full-height window would cover
     * the page completely, which is why the height is set here and not left to the content.
     */
    public static void sheet(Dialog d, View root) {
        try {
            Window w = d == null ? null : d.getWindow();
            if (w == null) return;
            Context c = d.getContext();
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.5f);
            w.setGravity(Gravity.BOTTOM);
            int screenH = c.getResources().getDisplayMetrics().heightPixels;
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, screenH - dp(c, 96));
            if (root != null) root.setBackground(roundedTop(BG, 24, c));
        } catch (Throwable ignored) {
        }
    }

    /** A sheet or a dialog comes up from the bottom edge, eased out. */
    public static void slideUp(final Dialog d) {
        try {
            // Every panel dims the page behind it: the page does not disappear, it steps back.
            if (d != null && d.getWindow() != null) {
                d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
                d.getWindow().setDimAmount(0.5f);
            }
            final View v = d == null || d.getWindow() == null ? null : d.getWindow().getDecorView();
            if (v == null) return;
            v.post(new Runnable() {
                @Override
                public void run() {
                    float h = v.getHeight();
                    if (h <= 0) return;
                    v.setTranslationY(h);
                    v.animate().translationY(0f).setDuration(MOVE).setInterpolator(ease()).start();
                }
            });
        } catch (Throwable ignored) {
        }
    }

    /** List entrance on a real navigation only: a few tens of ms apart, from the start edge. */
    public static void stagger(Context c, final ViewGroup parent) {
        if (parent == null) return;
        final int step = dp(c, 40);
        int n = Math.min(parent.getChildCount(), 7);
        for (int i = 0; i < n; i++) {
            final View v = parent.getChildAt(i);
            if (v == null) continue;
            v.setTranslationX(step);
            v.setAlpha(0f);
            v.animate().translationX(0f).alpha(1f).setDuration(MOVE)
                    .setStartDelay(40L * i).setInterpolator(ease()).start();
        }
    }
}
