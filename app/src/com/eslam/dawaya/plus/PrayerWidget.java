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
 * Two-column prayer-times widget matching the exact reference design:
 * Left: 6 prayers vertically (Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha) with hollow/solid dot.
 * Right: Refined Hijri date, extra-tall condensed gradient clock, delicate Aref Ruqaa
 * calligraphic Arabic weekday name overlapping the lower digits, and refined Gregorian date.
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
                    5L * 60L * 1000L, pi);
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

        int activeInk = 0xFFFFFFFF;
        int activeDot = 0xFFD8F5D0;
        int upcomingTime = 0xFFE6E8EC;
        int mutedInk = 0xFF969BA3;
        int mutedDot = 0xFF888D96;

        for (int i = 0; i < 6; i++) {
            rv.setTextViewText(NAMES[i], Prayer.NAMES6[i]);
            rv.setTextViewText(TIMES[i], Prayer.h12Short(t6[i], zone));
            boolean isNext = (i == nextIdx);
            boolean isUpcoming = (t6[i] > nowMs);
            rv.setTextViewText(DOTS[i], isNext ? "●" : "○");
            rv.setTextColor(DOTS[i], isNext ? activeDot : mutedDot);
            rv.setTextColor(NAMES[i], isNext ? activeInk : mutedInk);
            rv.setTextColor(TIMES[i], isNext ? activeInk : (isUpcoming ? upcomingTime : mutedInk));
        }

        float density = c.getResources().getDisplayMetrics().density;
        int heroW = Math.max(280, Math.round(widthDp * 0.54f * density));
        int heroH = Math.max(260, Math.round(heightDp * 0.92f * density));
        if (heroW > 680) {
            heroH = Math.round(heroH * (680f / heroW));
            heroW = 680;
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

    /** Draw Hijri date, extra-tall gradient clock, delicate Aref Ruqaa day name, and Gregorian date. */
    private static Bitmap renderHero(Context c, int w, int h, String hijri,
                                     String clock, String dayName, String greg) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        float cx = w / 2f;

        // 1. Top Hijri date (clean, refined size)
        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setColor(0xFFE6E9EE);
        hp.setTextAlign(Paint.Align.CENTER);
        hp.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        hp.setTextSize(h * 0.064f);
        hp.setShadowLayer(4f, 0f, 1.5f, 0xCC000000);
        canvas.drawText(hijri, cx, h * 0.11f, hp);

        // 2. Extra-tall condensed clock digits with smooth top-to-bottom fade
        Paint cp = new Paint(Paint.ANTI_ALIAS_FLAG);
        cp.setTextAlign(Paint.Align.CENTER);
        cp.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        cp.setTextScaleX(0.46f);
        float clockSize = h * 0.66f;
        cp.setTextSize(clockSize);
        float cw = cp.measureText(clock);
        if (cw > w * 0.90f) {
            clockSize = clockSize * (w * 0.90f) / cw;
            cp.setTextSize(clockSize);
        }
        Paint.FontMetrics cfm = cp.getFontMetrics();
        float clockBase = h * 0.77f;
        float clockTop = clockBase + cfm.ascent;
        cp.setShader(new LinearGradient(0, clockTop, 0, clockBase,
                new int[]{0xFFFFFFFF, 0xFFECEFF3, 0x55A8AEB8, 0x0AFFFFFF},
                new float[]{0f, 0.42f, 0.80f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawText(clock, cx, clockBase, cp);

        // 3. Delicate calligraphic Arabic weekday name (Aref Ruqaa) overlapping bottom of clock
        Paint dpStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        dpStroke.setTypeface(calligraphy(c));
        dpStroke.setTextAlign(Paint.Align.CENTER);
        dpStroke.setSubpixelText(true);
        dpStroke.setStyle(Paint.Style.STROKE);
        dpStroke.setStrokeWidth(Math.max(2f, h * 0.012f));
        dpStroke.setColor(0xCC06080A);

        Paint dpFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        dpFill.setTypeface(calligraphy(c));
        dpFill.setTextAlign(Paint.Align.CENTER);
        dpFill.setSubpixelText(true);
        dpFill.setStyle(Paint.Style.FILL);

        float daySize = h * 0.22f;
        dpFill.setTextSize(daySize);
        float dw = dpFill.measureText(dayName);
        if (dw > w * 0.90f) {
            daySize = daySize * (w * 0.90f) / dw;
            dpFill.setTextSize(daySize);
        }
        dpStroke.setTextSize(daySize);

        Paint.FontMetrics dfm = dpFill.getFontMetrics();
        float dayBase = h * 0.76f;
        dpFill.setShadowLayer(h * 0.025f, 0, h * 0.01f, 0xCC000000);
        dpFill.setShader(new LinearGradient(0, dayBase + dfm.ascent, 0, dayBase + dfm.descent,
                new int[]{0xFFF6FFF2, 0xFFCFF4C4}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawText(dayName, cx, dayBase, dpStroke);
        canvas.drawText(dayName, cx, dayBase, dpFill);

        // 4. Bottom Gregorian date (clean, refined size)
        Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
        gp.setColor(0xFFC8CCD4);
        gp.setTextAlign(Paint.Align.CENTER);
        gp.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        gp.setTextSize(h * 0.058f);
        gp.setShadowLayer(4f, 0f, 1.5f, 0xCC000000);
        canvas.drawText(greg, cx, h * 0.94f, gp);

        return bmp;
    }
}
