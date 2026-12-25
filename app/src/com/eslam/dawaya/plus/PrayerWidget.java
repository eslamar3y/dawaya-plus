package com.eslam.dawaya.plus;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.widget.RemoteViews;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Transparent two-column prayer-times widget matching the exact target design:
 * Left: 6 compact prayer rows with larger ○/● circles and pastel-mint active time + dot.
 * Right: Tight Hijri date, extra-tall narrow gradient clock, wide Amiri kashida Arabic
 * weekday name sitting cleanly on the clock's lower baseline, and Gregorian date below.
 */
public class PrayerWidget extends AppWidgetProvider {

    static final String ACTION_TICK = "com.eslam.dawaya.plus.PRAYER_TICK";
    private static Typeface calligraphyFace;

    private static final int[] NAMES = {
            R.id.pw_n0, R.id.pw_n1, R.id.pw_n2, R.id.pw_n3, R.id.pw_n4, R.id.pw_n5
    };
    private static final int[] TIMES = {
            R.id.pw_t0, R.id.pw_t1, R.id.pw_t2, R.id.pw_t3, R.id.pw_t4, R.id.pw_t5
    };
    private static final int[] DOTS = {
            R.id.pw_d0, R.id.pw_d1, R.id.pw_d2, R.id.pw_d3, R.id.pw_d4, R.id.pw_d5
    };

    private static Typeface calligraphy(Context c) {
        if (calligraphyFace == null) {
            try {
                calligraphyFace = Typeface.createFromAsset(c.getAssets(), "fonts/calligraphy.ttf");
            } catch (Throwable t) {
                calligraphyFace = DayName.face(c);
            }
        }
        return calligraphyFace;
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) mgr.updateAppWidget(id, build(c, id));
        tick(c);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager mgr, int id, Bundle opts) {
        mgr.updateAppWidget(id, build(c, id));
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

    private static void tick(Context c) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent i = new Intent(c, PrayerWidget.class);
            i.setAction(ACTION_TICK);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getBroadcast(c, 7301, i, flags);
            am.setInexactRepeating(AlarmManager.RTC, System.currentTimeMillis() + 60000L,
                    60000L, pi);
        } catch (Throwable ignored) {
        }
    }

    static RemoteViews build(Context c, int appWidgetId) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.pw_card);

        int widthDp = 320, heightDp = 175;
        try {
            Bundle o = AppWidgetManager.getInstance(c).getAppWidgetOptions(appWidgetId);
            int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
            int h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT);
            if (w > 0) widthDp = w;
            if (h > 0) heightDp = h;
        } catch (Throwable ignored) {
        }

        TimeZone zone = TimeZone.getTimeZone(Prayer.zoneId(c));
        Calendar now = Calendar.getInstance(zone);
        String day = Prayer.todayIn(zone);
        long[] t6 = Prayer.times6(c, day);
        long nowMs = System.currentTimeMillis();

        int nextIdx = -1;
        for (int i = 0; i < 6; i++) {
            if (t6[i] > nowMs) {
                nextIdx = i;
                break;
            }
        }
        if (nextIdx == -1) nextIdx = 0;

        int activeMint = 0xFFD9F5BE;
        int activeName = 0xFFFFFFFF;
        int upcomingTime = 0xFFECEEF2;
        int upcomingName = 0xFFC4C8D0;
        int pastInk = 0xFF8A909A;

        for (int i = 0; i < 6; i++) {
            rv.setTextViewText(NAMES[i], Prayer.NAMES6[i]);
            rv.setTextViewText(TIMES[i], Prayer.h12Short(t6[i], zone));
            boolean isNext = (i == nextIdx);
            boolean isUpcoming = (t6[i] > nowMs);
            rv.setTextViewText(DOTS[i], isNext ? "●" : "○");
            rv.setTextColor(DOTS[i], isNext ? activeMint : (isUpcoming ? 0xFF969CA6 : pastInk));
            rv.setTextColor(NAMES[i], isNext ? activeName : (isUpcoming ? upcomingName : pastInk));
            rv.setTextColor(TIMES[i], isNext ? activeMint : (isUpcoming ? upcomingTime : pastInk));
        }

        float density = c.getResources().getDisplayMetrics().density;
        int heroW = Math.max(320, Math.round(widthDp * 0.58f * density));
        int heroH = Math.max(260, Math.round(heightDp * 0.96f * density));
        if (heroW > 700) {
            heroH = Math.round(heroH * (700f / heroW));
            heroW = 700;
        }
        if (heroH > 580) {
            heroW = Math.round(heroW * (580f / heroH));
            heroH = 580;
        }

        int h12 = now.get(Calendar.HOUR_OF_DAY) % 12;
        if (h12 == 0) h12 = 12;
        int min = now.get(Calendar.MINUTE);
        String clockStr = (h12 < 10 ? "0" : "") + h12 + ":" + (min < 10 ? "0" : "") + min;
        String hijri = Prayer.hijriDate(now);
        String greg = Prayer.gregorianDate(now);
        String weekName = Prayer.WEEK_TASHKEEL[PrayerCard.weekdayIndex(zone)];

        rv.setImageViewBitmap(R.id.pw_hero, renderHero(c, heroW, heroH, hijri, clockStr, weekName, greg));

        Intent open = new Intent(c, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        rv.setOnClickPendingIntent(R.id.pw_root,
                PendingIntent.getActivity(c, 8100 + appWidgetId, open, flags));
        return rv;
    }

    /** Draw tight Hijri date, extra-tall gradient clock, wide Amiri kashida day name, and Gregorian date. */
    private static Bitmap renderHero(Context c, int w, int h, String hijri,
                                     String clock, String dayName, String greg) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        float cx = w / 2f;

        // 1. Top Hijri date (compact, sitting cleanly just above clock)
        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setColor(0xFFEAECEF);
        hp.setTextAlign(Paint.Align.CENTER);
        hp.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        hp.setTextSize(h * 0.072f);
        hp.setShadowLayer(3f, 0f, 1f, 0xAA000000);
        canvas.drawText(hijri, cx, h * 0.095f, hp);

        // 2. Extra-tall narrow condensed clock filling the vertical span between dates
        Paint cp = new Paint(Paint.ANTI_ALIAS_FLAG);
        cp.setTextAlign(Paint.Align.CENTER);
        cp.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        cp.setTextScaleX(0.43f);
        float clockSize = h * 0.78f;
        cp.setTextSize(clockSize);
        float cw = cp.measureText(clock);
        if (cw > w * 0.90f) {
            clockSize = clockSize * (w * 0.90f) / cw;
            cp.setTextSize(clockSize);
        }
        Paint.FontMetrics cfm = cp.getFontMetrics();
        float clockBase = h * 0.79f;
        float clockTop = clockBase + cfm.ascent;
        cp.setShader(new LinearGradient(0, clockTop, 0, clockBase,
                new int[]{0xFFFFFFFF, 0xFFEAEFF4, 0x559AA0A8, 0x05FFFFFF},
                new float[]{0f, 0.38f, 0.78f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawText(clock, cx, clockBase, cp);

        // 3. Delicate, wide Amiri kashida Arabic weekday name right on the bottom baseline (no heavy blur)
        Paint dpStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        dpStroke.setTypeface(calligraphy(c));
        dpStroke.setTextAlign(Paint.Align.CENTER);
        dpStroke.setSubpixelText(true);
        dpStroke.setStyle(Paint.Style.STROKE);
        dpStroke.setStrokeWidth(Math.max(1.5f, h * 0.008f));
        dpStroke.setColor(0xDD000000);

        Paint dpFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        dpFill.setTypeface(calligraphy(c));
        dpFill.setTextAlign(Paint.Align.CENTER);
        dpFill.setSubpixelText(true);
        dpFill.setStyle(Paint.Style.FILL);
        dpFill.setColor(0xFFD9F5BE);

        float daySize = h * 0.21f;
        dpFill.setTextSize(daySize);
        float dw = dpFill.measureText(dayName);
        if (dw > w * 0.94f) {
            daySize = daySize * (w * 0.94f) / dw;
            dpFill.setTextSize(daySize);
        }
        dpStroke.setTextSize(daySize);

        float dayBase = h * 0.80f;
        canvas.drawText(dayName, cx, dayBase, dpStroke);
        canvas.drawText(dayName, cx, dayBase, dpFill);

        // 4. Bottom Gregorian date (compact, refined muted grey)
        Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
        gp.setColor(0xFF9EA4AE);
        gp.setTextAlign(Paint.Align.CENTER);
        gp.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        gp.setTextSize(h * 0.064f);
        gp.setShadowLayer(3f, 0f, 1f, 0xAA000000);
        canvas.drawText(greg, cx, h * 0.96f, gp);

        return bmp;
    }
}
