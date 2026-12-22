package com.eslam.dawaya.plus;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * The prayer-times widget: the five prayers for the place he chose, worked out on the device.
 *
 * The weekday name is drawn as a bitmap so it can carry a gradient and sit exactly on the clock's
 * baseline, which a widget's TextView cannot do. The next prayer is the only coloured cell, with a
 * red line and the count left under the row.
 */
public class PrayerWidget extends AppWidgetProvider {

    /** A quiet tick so the countdown does not sit still for half an hour. */
    static final String ACTION_TICK = "com.eslam.dawaya.plus.PRAYER_TICK";

    @Override
    public void onUpdate(Context c, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) mgr.updateAppWidget(id, build(c, id));
        tick(c);
    }

    @Override
    public void onEnabled(Context c) {
        tick(c);
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        super.onReceive(c, intent);
        try {
            refresh(c);
        } catch (Throwable ignored) {
        }
    }

    public static void refresh(Context c) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(c);
            ComponentName cn = new ComponentName(c, PrayerWidget.class);
            int[] ids = mgr.getAppWidgetIds(cn);
            for (int id : ids) mgr.updateAppWidget(id, build(c, id));
        } catch (Throwable ignored) {
        }
    }

    /** Every fifteen minutes is enough for a countdown, and needs no exact-alarm permission. */
    private static void tick(Context c) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent i = new Intent(c, PrayerWidget.class);
            i.setAction(ACTION_TICK);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getBroadcast(c, 7301, i, flags);
            am.setInexactRepeating(AlarmManager.RTC, System.currentTimeMillis() + 600000L,
                    15L * 60L * 1000L, pi);
        } catch (Throwable ignored) {
        }
    }

    private static int[] CELLS = {R.id.pw_c0, R.id.pw_c1, R.id.pw_c2, R.id.pw_c3, R.id.pw_c4};
    private static int[] NAMES = {R.id.pw_n0, R.id.pw_n1, R.id.pw_n2, R.id.pw_n3, R.id.pw_n4};
    private static int[] TIMES = {R.id.pw_t0, R.id.pw_t1, R.id.pw_t2, R.id.pw_t3, R.id.pw_t4};

    static RemoteViews build(Context c, int appWidgetId) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.pw_card);
        rv.setInt(R.id.pw_root, "setBackgroundResource", WidgetStyle.cardBg(c));

        int widthDp = 320;
        try {
            Bundle o = AppWidgetManager.getInstance(c).getAppWidgetOptions(appWidgetId);
            int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
            if (w > 0) widthDp = w;
        } catch (Throwable ignored) {
        }
        float density = c.getResources().getDisplayMetrics().density;
        int widthPx = Math.max(1, Math.round(widthDp * density) - Math.round(28 * density));

        TimeZone zone = TimeZone.getTimeZone(Prayer.zoneId(c));
        Calendar now = Calendar.getInstance(zone);
        int h = now.get(Calendar.HOUR_OF_DAY);
        int min = now.get(Calendar.MINUTE);
        int h12 = h % 12;
        if (h12 == 0) h12 = 12;
        rv.setTextViewText(R.id.pw_clock, h12 + ":" + (min < 10 ? "0" : "") + min
                + " " + (h < 12 ? "ص" : "م"));

        int style = WidgetStyle.style(c);
        rv.setViewVisibility(R.id.pw_head, style == PrayerCard.STYLE_TIMES ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.pw_place, style == PrayerCard.STYLE_FULL ? View.VISIBLE : View.GONE);

        if (style != PrayerCard.STYLE_TIMES) {
            int headPx = Math.round(WidgetStyle.HEAD_DP * density);
            String name = Prayer.WEEK[PrayerCard.weekdayIndex(zone)];
            rv.setImageViewBitmap(R.id.pw_day, DayName.render(c, name, widthPx, headPx,
                    WidgetStyle.dayOffset(c), WidgetStyle.dayTop(), WidgetStyle.dayBottom()));
        } else {
            // A recycled widget keeps the last bitmap; an empty one is cheaper than a stale name.
            rv.setImageViewBitmap(R.id.pw_day, null);
        }

        String day = Prayer.todayIn(zone);
        long[] t = Prayer.times(c, day);
        Object[] next = Prayer.next(c);
        int nextIdx = (Integer) next[0];
        long nextAt = (Long) next[1];
        int red = WidgetStyle.red(c);
        int muted = WidgetStyle.muted(c);

        for (int i = 0; i < 5; i++) {
            rv.setTextViewText(NAMES[i], Prayer.NAMES[i]);
            rv.setTextViewText(TIMES[i], Prayer.h12(t[i], zone));
            boolean on = i == nextIdx && sameDay(t[i], nextAt);
            rv.setTextColor(NAMES[i], on ? red : muted);
            rv.setTextColor(TIMES[i], on ? red : muted);
            rv.setInt(CELLS[i], "setBackgroundResource",
                    on ? R.drawable.pw_chip_red : R.drawable.pw_chip_none);
        }
        rv.setTextViewText(R.id.pw_left, Prayer.left(nextAt));
        rv.setTextColor(R.id.pw_left, red);
        rv.setTextViewText(R.id.pw_place, Prayer.placeName(c) + " · "
                + Prayer.METHOD_NAMES[Prayer.method(c)].split(" \\(")[0]);

        // A narrow card loses a point of size rather than a prayer's name.
        if (widthDp < 260) {
            for (int i = 0; i < 5; i++) {
                rv.setTextViewTextSize(NAMES[i], TypedValue.COMPLEX_UNIT_SP, 10.5f);
                rv.setTextViewTextSize(TIMES[i], TypedValue.COMPLEX_UNIT_SP, 9.5f);
            }
        }

        Intent open = new Intent(c, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        rv.setOnClickPendingIntent(R.id.pw_root,
                PendingIntent.getActivity(c, 8100 + appWidgetId, open, flags));
        return rv;
    }

    private static boolean sameDay(long a, long b) {
        Calendar ca = Calendar.getInstance();
        ca.setTimeInMillis(a);
        Calendar cb = Calendar.getInstance();
        cb.setTimeInMillis(b);
        return ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
                && ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR);
    }
}
