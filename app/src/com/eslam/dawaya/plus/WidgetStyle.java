package com.eslam.dawaya.plus;

import android.app.Dialog;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * «شكل الويدجت»: the card colour, the shape of the prayer card, and how far down the weekday name
 * sits. Options sit in their own cards, the shape is picked from three thumbnails, the day name
 * has a slider with the card itself as a live preview, and the two buttons stay put at the bottom
 * so a long preview cannot push them off the screen.
 */
public final class WidgetStyle {

    private WidgetStyle() { }

    public static final int HEAD_DP = 116;
    public static final int OFFSET_MIN = -12;
    public static final int OFFSET_MAX = 28;

    /** The card colours he can choose from; the first one is the one he approved. */
    public static final int[] CARD_COLORS = {0xFF171C29, 0xFF1B2430, 0xFF0F1720, 0xFF232B3A};
    public static final int[] CARD_BG = {
            R.drawable.card_bg_0, R.drawable.card_bg_1, R.drawable.card_bg_2, R.drawable.card_bg_3};
    public static final String[] CARD_NAMES = {"كحلي", "أزرق ليلي", "أسود", "رمادي غامق"};
    public static final String[] STYLE_NAMES = {"كامل", "المواقيت بس", "اسم اليوم والمواقيت"};
    public static final String[] STYLE_NOTES = {
            "اسم اليوم فوق الساعة، وتحته المواقيت والعد التنازلي",
            "من غير ساعة: المواقيت والعد التنازلي بس",
            "اسم اليوم والساعة، ومن غير سطر المكان"};

    // ---------- what the widgets read ----------

    private static android.content.SharedPreferences prefs(android.content.Context c) {
        return c.getSharedPreferences("dawaya", 0);
    }

    public static int card(android.content.Context c) {
        int v = prefs(c).getInt("widget_card", 0);
        return v < 0 || v >= CARD_BG.length ? 0 : v;
    }

    public static void setCard(android.content.Context c, int v) {
        prefs(c).edit().putInt("widget_card", v).apply();
    }

    public static int cardBg(android.content.Context c) {
        return CARD_BG[card(c)];
    }

    public static int style(android.content.Context c) {
        int v = prefs(c).getInt("prayer_style", PrayerCard.STYLE_FULL);
        return v < 0 || v > 2 ? PrayerCard.STYLE_FULL : v;
    }

    public static void setStyle(android.content.Context c, int v) {
        prefs(c).edit().putInt("prayer_style", v).apply();
    }

    /** How far down the day name sits, in dp, from the baseline the card gives it. */
    public static int dayOffset(android.content.Context c) {
        int v = prefs(c).getInt("day_offset", 0);
        return v < OFFSET_MIN ? OFFSET_MIN : (v > OFFSET_MAX ? OFFSET_MAX : v);
    }

    public static void setDayOffset(android.content.Context c, int v) {
        prefs(c).edit().putInt("day_offset", v).apply();
    }

    // ---------- the card's ink ----------

    public static int dayTop() {
        return 0xFFFFFFFF;
    }

    public static int dayBottom() {
        return 0xFF9FB3C6;
    }

    public static int clockInk(android.content.Context c) {
        return Widget.col(c, R.color.w_clock);
    }

    public static int muted(android.content.Context c) {
        return Widget.col(c, R.color.w_muted);
    }

    public static int red(android.content.Context c) {
        return Widget.col(c, R.color.w_red);
    }

    // ---------- the screen ----------

    public static void open(final MainActivity host) {
        final Dialog d = new Dialog(host);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        try {
            d.getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT);
        } catch (Throwable ignored) {
        }

        LinearLayout root = new LinearLayout(host);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        Ui.rtl(root);
        int p = Ui.dp(host, 16);
        root.setPadding(p, Ui.dp(host, 16), p, Ui.dp(host, 16) + Ui.navBar(host));

        ScrollView sc = new ScrollView(host);
        sc.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(host);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, Ui.dp(host, 8), 0, Ui.dp(host, 16));
        sc.addView(body);
        body.addView(Ui.pageTitle(host, "شكل الويدجت", "اللون والشكل ومكان اسم اليوم، والمعاينة بتتغير معاك"),
                Ui.wideGap(host, 0, 16));

        final int[] chosenCard = {card(host)};
        final int[] chosenStyle = {style(host)};
        final int[] offset = {dayOffset(host)};
        final int offsetWas = dayOffset(host);

        // ---- card 1: the colour, shared by the medicine card and the prayer card
        LinearLayout colorCard = Ui.card(host);
        colorCard.addView(Ui.h2(host, "لون الكارت"));
        colorCard.addView(Ui.cap(host, "نفس اللون للكارت بتاع الدوا وبتاع المواقيت."), Ui.wide(host, 8));
        final LinearLayout swatches = Ui.row(host);
        final TextView[] swatchViews = new TextView[CARD_COLORS.length];
        for (int i = 0; i < CARD_COLORS.length; i++) {
            final int idx = i;
            TextView sw = new TextView(host);
            sw.setText(CARD_NAMES[i]);
            sw.setTextSize(10.5f);
            sw.setGravity(Gravity.CENTER);
            sw.setSingleLine(true);
            sw.setTextColor(0xFFFFFFFF);
            sw.setBackground(Ui.stroke(CARD_COLORS[i], 14, 0x00000000, 0, host));
            sw.setPadding(Ui.dp(host, 4), Ui.dp(host, 18), Ui.dp(host, 4), Ui.dp(host, 18));
            sw.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    chosenCard[0] = idx;
                    paintSwatches(swatchViews, chosenCard[0], host);
                }
            });
            swatchViews[i] = sw;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(host, 62), 1f);
            if (i > 0) lp.setMarginStart(Ui.dp(host, 8));
            swatches.addView(sw, lp);
        }
        colorCard.addView(swatches, Ui.wide(host, 12));
        body.addView(colorCard, Ui.wide(host, 0));
        paintSwatches(swatchViews, chosenCard[0], host);

        // ---- card 2: the shape, picked from three thumbnails
        LinearLayout styleCard = Ui.card(host);
        styleCard.addView(Ui.h2(host, "الشكل"));
        final LinearLayout thumbs = Ui.row(host);
        final LinearLayout[] thumbCells = new LinearLayout[3];
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            LinearLayout cell = new LinearLayout(host);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding(Ui.dp(host, 6), Ui.dp(host, 6), Ui.dp(host, 6), Ui.dp(host, 6));
            cell.addView(thumbnail(host, idx), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 62)));
            TextView nm = Ui.cap(host, STYLE_NAMES[i]);
            nm.setGravity(Gravity.CENTER);
            nm.setSingleLine(true);
            cell.addView(nm, Ui.wide(host, 8));
            cell.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    chosenStyle[0] = idx;
                    paintThumbs(thumbCells, chosenStyle[0], host);
                }
            });
            thumbCells[i] = cell;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.setMarginStart(Ui.dp(host, 8));
            thumbs.addView(cell, lp);
        }
        styleCard.addView(thumbs, Ui.wide(host, 12));
        final TextView styleNote = Ui.cap(host, STYLE_NOTES[chosenStyle[0]]);
        styleCard.addView(styleNote, Ui.wide(host, 8));
        body.addView(styleCard, Ui.wide(host, 16));
        paintThumbs(thumbCells, chosenStyle[0], host);

        // ---- card 3: the day name's place, with the card as the preview
        LinearLayout posCard = Ui.card(host);
        posCard.addView(Ui.h2(host, "مكان اسم اليوم"));
        posCard.addView(Ui.cap(host, "انزله تحت شوية أو ارفعه، والمعاينة تحت بتتغير في نفس اللحظة. "
                + "كل يوم له آخر حد آمن، فمفيش حرف بيتقطع."), Ui.wide(host, 8));

        final PrayerCard preview = new PrayerCard(host);
        preview.setStyle(chosenStyle[0]);
        posCard.addView(preview, Ui.wide(host, 12));

        final TextView value = Ui.cap(host, label(offset[0]));
        posCard.addView(value, Ui.wide(host, 12));
        SeekBar bar = new SeekBar(host);
        bar.setMax(OFFSET_MAX - OFFSET_MIN);
        bar.setProgress(offset[0] - OFFSET_MIN);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar b, int progress, boolean fromUser) {
                offset[0] = OFFSET_MIN + progress;
                value.setText(label(offset[0]));
                WidgetStyle.setDayOffset(host, offset[0]);
                preview.refresh();
            }

            @Override
            public void onStartTrackingTouch(SeekBar b) { }

            @Override
            public void onStopTrackingTouch(SeekBar b) { }
        });
        posCard.addView(bar, Ui.wide(host, 4));
        body.addView(posCard, Ui.wide(host, 16));

        root.addView(sc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout btns = Ui.row(host);
        TextView cancel = Ui.outline(host, "إلغاء", Ui.MUTED);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // The slider moves the name as he drags it, so cancelling puts back the value
                // the card had when the screen opened. Colour and shape were never written.
                WidgetStyle.setDayOffset(host, offsetWas);
                Widget.refresh(host);
                d.dismiss();
            }
        });
        TextView save = Ui.text(host, "حفظ", 15.5f, Ui.ON_ACCENT, true);
        save.setGravity(Gravity.CENTER);
        save.setBackground(Ui.bg(Ui.ACCENT, 14, host));
        Ui.press(save);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                WidgetStyle.setCard(host, chosenCard[0]);
                WidgetStyle.setStyle(host, chosenStyle[0]);
                d.dismiss();
                Widget.refresh(host);
                Widgets.refreshAll(host);
                host.toast("اتحفظ شكل الويدجت");
            }
        });
        btns.addView(cancel, new LinearLayout.LayoutParams(0, Ui.dp(host, 56), 0.8f));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, Ui.dp(host, 56), 1.6f);
        slp.setMarginStart(Ui.dp(host, 8));
        btns.addView(save, slp);
        root.addView(btns, Ui.wide(host, 8));

        Ui.rtl(root);
        d.setContentView(root);
        d.show();
        Ui.sheet(d, root);
        Ui.slideUp(d);
    }

    private static String label(int dp) {
        if (dp == 0) return "زي ما هو (0)";
        return (dp > 0 ? "تحت " : "فوق ") + Math.abs(dp) + " نقطة";
    }

    private static void paintSwatches(TextView[] sws, int chosen, android.content.Context c) {
        for (int i = 0; i < sws.length; i++) {
            boolean on = i == chosen;
            sws[i].setBackground(on
                    ? Ui.stroke(CARD_COLORS[i], 14, Ui.ACCENT, 2.5f, c)
                    : Ui.stroke(CARD_COLORS[i], 14, 0x00000000, 0, c));
        }
    }

    private static void paintThumbs(LinearLayout[] cells, int chosen, android.content.Context c) {
        for (int i = 0; i < cells.length; i++) {
            boolean on = i == chosen;
            cells[i].setBackground(on
                    ? Ui.stroke(Ui.CARD, 16, Ui.ACCENT, 2, c)
                    : Ui.bg(Ui.CARD, 16, c));
        }
    }

    /** A small card that shows the shape at a glance: day name, clock, five slots. */
    private static View thumbnail(android.content.Context c, int style) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.bg(CARD_COLORS[0], 10, c));
        card.setPadding(Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6));
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        if (style != PrayerCard.STYLE_TIMES) {
            FrameLayout head = new FrameLayout(c);
            TextView clock = Ui.text(c, "7:42", 13, 0xFF4A5665, true);
            clock.setGravity(Gravity.CENTER);
            head.addView(clock);
            TextView day = Ui.text(c, "الخميس", 15, 0xFFDCE6F0, true);
            day.setGravity(Gravity.CENTER);
            head.addView(day);
            card.addView(head, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, style == PrayerCard.STYLE_DAY ? 1f : 0.9f));
        }
        LinearLayout dots = Ui.row(c);
        for (int i = 0; i < 5; i++) {
            View dot = new View(c);
            dot.setBackground(Ui.bg(i == 2 ? 0xFFF2564A : 0xFF2A3644, 3, c));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(c, 10), 1f);
            if (i > 0) lp.setMarginStart(Ui.dp(c, 3));
            dots.addView(dot, lp);
        }
        card.addView(dots, Ui.wide(c, 4));
        if (style == PrayerCard.STYLE_FULL) {
            View line = new View(c);
            line.setBackgroundColor(0xFFF2564A);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 1.5f));
            lp.topMargin = Ui.dp(c, 4);
            card.addView(line, lp);
        }
        return card;
    }
}
