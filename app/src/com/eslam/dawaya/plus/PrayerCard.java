package com.eslam.dawaya.plus;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * The prayer card as a real view, used inside «شكل الويدجت» as the live preview. The home-screen
 * widget draws the same card through RemoteViews; both read the numbers from here and from
 * {@link WidgetStyle}, so the preview cannot promise something the widget will not do.
 */
public class PrayerCard extends LinearLayout {

    /** The three shapes he can pick from the thumbnails. */
    public static final int STYLE_FULL = 0;     // day name over the clock, the row, the countdown
    public static final int STYLE_TIMES = 1;    // the row and the countdown, no clock
    public static final int STYLE_DAY = 2;      // day name and clock, the row underneath, no caption

    private final Context c;
    private final TextView clock;
    private final ImageView dayName;
    private final FrameLayout head;
    private final LinearLayout row;
    private final TextView[] names = new TextView[5];
    private final TextView[] times = new TextView[5];
    private final LinearLayout[] cells = new LinearLayout[5];
    private final TextView left;
    private final View line;
    private final TextView place;
    private int style;

    public PrayerCard(Context c) {
        super(c);
        this.c = c;
        setOrientation(VERTICAL);
        setBackgroundResource(WidgetStyle.cardBg(c));
        int p = Ui.dp(c, 14);
        setPadding(p, Ui.dp(c, 12), p, Ui.dp(c, 12));

        head = new FrameLayout(c);
        addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, WidgetStyle.HEAD_DP)));

        clock = new TextView(c);
        clock.setTextSize(58);
        clock.setTextColor(WidgetStyle.clockInk(c));
        clock.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        clock.setGravity(Gravity.CENTER);
        clock.setIncludeFontPadding(false);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.CENTER;
        head.addView(clock, clp);

        dayName = new ImageView(c);
        dayName.setScaleType(ImageView.ScaleType.FIT_XY);
        head.addView(dayName, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        row = new LinearLayout(c);
        row.setOrientation(HORIZONTAL);
        row.setLayoutDirection(LAYOUT_DIRECTION_RTL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(c, 4);
        addView(row, rlp);
        for (int i = 0; i < 5; i++) {
            LinearLayout cell = new LinearLayout(c);
            cell.setOrientation(VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(Ui.dp(c, 4), Ui.dp(c, 6), Ui.dp(c, 4), Ui.dp(c, 6));
            names[i] = new TextView(c);
            names[i].setTextSize(11.5f);
            names[i].setTextColor(WidgetStyle.muted(c));
            names[i].setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            names[i].setGravity(Gravity.CENTER);
            names[i].setSingleLine(true);
            times[i] = new TextView(c);
            times[i].setTextSize(10.5f);
            times[i].setTextColor(WidgetStyle.muted(c));
            times[i].setGravity(Gravity.CENTER);
            times[i].setSingleLine(true);
            cell.addView(names[i]);
            cell.addView(times[i]);
            cells[i] = cell;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.setMarginStart(Ui.dp(c, 4));
            row.addView(cell, lp);
        }

        LinearLayout leftRow = new LinearLayout(c);
        leftRow.setOrientation(HORIZONTAL);
        leftRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.topMargin = Ui.dp(c, 10);
        addView(leftRow, llp);
        left = new TextView(c);
        left.setTextSize(10.5f);
        left.setTextColor(WidgetStyle.red(c));
        left.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.setMarginEnd(Ui.dp(c, 8));
        leftRow.addView(left, tlp);
        line = new View(c);
        line.setBackgroundColor(WidgetStyle.red(c));
        leftRow.addView(line, new LinearLayout.LayoutParams(0, Ui.dp(c, 2), 1f));

        place = new TextView(c);
        place.setTextSize(9.5f);
        place.setTextColor(WidgetStyle.muted(c));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = Ui.dp(c, 6);
        addView(place, plp);

        post(new Runnable() {
            @Override
            public void run() {
                refresh();
            }
        });
    }

    public void setStyle(int s) {
        style = s;
        refresh();
    }

    public void refresh() {
        int st = style;
        head.setVisibility(st == STYLE_TIMES ? GONE : VISIBLE);
        place.setVisibility(st == STYLE_FULL ? VISIBLE : GONE);

        TimeZone zone = TimeZone.getTimeZone(Prayer.zoneId(c));
        long now = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance(zone);
        cal.setTimeInMillis(now);
        int h = cal.get(Calendar.HOUR_OF_DAY);
        int min = cal.get(Calendar.MINUTE);
        int h12 = h % 12;
        if (h12 == 0) h12 = 12;
        clock.setText(h12 + ":" + (min < 10 ? "0" : "") + min + " " + (h < 12 ? "ص" : "م"));

        String day = Prayer.todayIn(zone);
        long[] t = Prayer.times(c, day);
        Object[] next = Prayer.next(c);
        int nextIdx = (Integer) next[0];
        long nextAt = (Long) next[1];

        for (int i = 0; i < 5; i++) {
            names[i].setText(Prayer.NAMES[i]);
            times[i].setText(Prayer.h12(t[i], zone));
            boolean on = i == nextIdx && sameDay(t[i], nextAt);
            names[i].setTextColor(on ? WidgetStyle.red(c) : WidgetStyle.muted(c));
            times[i].setTextColor(on ? WidgetStyle.red(c) : WidgetStyle.muted(c));
            cells[i].setBackgroundResource(on ? R.drawable.pw_chip_red : R.drawable.pw_chip_none);
        }
        left.setText(Prayer.left(nextAt));
        place.setText(Prayer.placeName(c) + " · " + Prayer.METHOD_NAMES[Prayer.method(c)].split(" \\(")[0]);

        if (head.getVisibility() == VISIBLE) {
            final int w = head.getWidth() > 0 ? head.getWidth() : Ui.dp(c, 300);
            final int hh = Ui.dp(c, WidgetStyle.HEAD_DP);
            dayName.post(new Runnable() {
                @Override
                public void run() {
                    String name = Prayer.WEEK[weekdayIndex(TimeZone.getTimeZone(Prayer.zoneId(c)))];
                    dayName.setImageBitmap(DayName.render(c, name, w, hh,
                            WidgetStyle.dayOffset(c), WidgetStyle.dayTop(), WidgetStyle.dayBottom()));
                }
            });
        }
    }

    private static boolean sameDay(long a, long b) {
        Calendar ca = Calendar.getInstance();
        ca.setTimeInMillis(a);
        Calendar cb = Calendar.getInstance();
        cb.setTimeInMillis(b);
        return ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR);
    }

    /** 0 = Saturday, the first column of his week. */
    public static int weekdayIndex(TimeZone zone) {
        Calendar cal = Calendar.getInstance(zone);
        int d = cal.get(Calendar.DAY_OF_WEEK); // Sunday = 1
        int[] map = {0, 1, 2, 3, 4, 5, 6};     // Sunday..Saturday -> السبت..الجمعة
        // Sunday is index 1, Monday 2 ... Saturday 0
        int[] idx = {1, 2, 3, 4, 5, 6, 0};
        return idx[(d - 1) % 7];
    }
}
