package com.eslam.dawaya.plus;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.view.View;
import android.widget.RemoteViews;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Five more home-screen widgets beside the first one, each answering a different question about
 * today: what is next, how much of the day is done, when the doses fall, how the week looks, and
 * one dose on its own. All of them read the same records the app does and all of them write
 * through the same receiver, so a tap here and a tap inside the app cannot disagree.
 *
 * A widget cannot hold a custom view or animate, so every shape here is a drawable resource:
 * the ring is one of 21 pre-drawn arcs, the dots and day cells are vectors, and a slot that has
 * no dose is hidden rather than left empty.
 */
public final class Widgets {

    private Widgets() { }

    // ---------- the five cards ----------

    /** 1 · the next dose, big, with the doses already taken down the side. */
    static RemoteViews next(Context c, int id) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.w_next);
        rv.setInt(R.id.w1_root, "setBackgroundResource", WidgetStyle.cardBg(c));
        List<Model.Dose> today = Db.get(c).dosesOn(Sched.today());

        Model.Dose next = null;
        List<Model.Dose> taken = new ArrayList<Model.Dose>();
        for (Model.Dose d : today) {
            if (d.status == 1) taken.add(d);
            else if (next == null && d.status == 0) next = d;
        }

        if (next != null) {
            // The dose line is shown and the empty line is not: both are set on every pass,
            // because a widget view keeps whatever the last update put on it.
            rv.setViewVisibility(R.id.w1_timerow, View.VISIBLE);
            rv.setViewVisibility(R.id.w1_empty, View.GONE);
            rv.setViewVisibility(R.id.w1_med, View.VISIBLE);
            rv.setTextViewText(R.id.w1_time, hm(next.at));
            rv.setTextViewText(R.id.w1_ampm, ampm(next.at));
            rv.setTextViewText(R.id.w1_day, dayWord(next.at));
            rv.setTextViewText(R.id.w1_med, next.medName);
            rv.setOnClickPendingIntent(R.id.w1_main, tap(c, 100000 + id * 20 + 1, Alarm.ACT_TOGGLE, next));
        } else {
            // Every dose of the day is done: one sentence where the dose was, no time, no dash,
            // and the medicine line out of the way.
            rv.setViewVisibility(R.id.w1_timerow, View.GONE);
            rv.setViewVisibility(R.id.w1_empty, View.VISIBLE);
            rv.setViewVisibility(R.id.w1_med, View.GONE);
            rv.setTextViewText(R.id.w1_time, "");
            rv.setTextViewText(R.id.w1_ampm, "");
            rv.setTextViewText(R.id.w1_day, "");
            rv.setTextViewText(R.id.w1_med, "");
            rv.setTextViewText(R.id.w1_empty, taken.isEmpty() ? "مفيش جرعات النهارده" : "خلصت جرعات النهاردة");
            rv.setOnClickPendingIntent(R.id.w1_main, open(c, 100000 + id * 20 + 1, null));
        }
        rv.setTextViewText(R.id.w1_chip, taken.isEmpty()
                ? "لسه مفيش جرعة اتاخدت"
                : "خلصت " + taken.size() + " " + (taken.size() == 1 ? "جرعة" : "جرعات") + " النهارده");

        // The column only ever shows the latest three, so a day with eight doses does not push
        // the card apart; the chip above still carries the real count.
        List<Model.Dose> shown = taken.size() > 3 ? taken.subList(taken.size() - 3, taken.size()) : taken;
        rv.setViewVisibility(R.id.w1_side, shown.isEmpty() ? View.GONE : View.VISIBLE);
        int[] rows = {R.id.w1_row0, R.id.w1_row1, R.id.w1_row2};
        int[] times = {R.id.w1_t0, R.id.w1_t1, R.id.w1_t2};
        for (int i = 0; i < rows.length; i++) {
            if (i < shown.size()) {
                Model.Dose d = shown.get(i);
                rv.setViewVisibility(rows[i], View.VISIBLE);
                rv.setTextViewText(times[i], hm(d.at) + " " + ampm(d.at));
                rv.setOnClickPendingIntent(rows[i], tap(c, 100000 + id * 20 + 2 + i, Alarm.ACT_TOGGLE, d));
            } else {
                rv.setViewVisibility(rows[i], View.GONE);
            }
        }
        return rv;
    }

    /** 2 · the day as one ring, and the ring opens the day. */
    static RemoteViews ring(Context c, int id) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.w_ring);
        rv.setInt(R.id.w2_root, "setBackgroundResource", WidgetStyle.cardBg(c));
        List<Model.Dose> today = Db.get(c).dosesOn(Sched.today());
        int total = today.size();
        int done = 0;
        for (Model.Dose d : today) if (d.status == 1) done++;
        int pct = total == 0 ? 0 : done * 100 / total;

        rv.setTextViewText(R.id.w2_pct, total == 0 ? "—" : String.valueOf(pct));
        rv.setViewVisibility(R.id.w2_sign, total == 0 ? View.INVISIBLE : View.VISIBLE);
        rv.setTextViewText(R.id.w2_line, total == 0
                ? "مفيش جرعات متسجلة النهارده"
                : done + " من " + total + " " + (total == 1 ? "جرعة" : "جرعات") + " اتاخدت");
        rv.setImageViewResource(R.id.w2_ring, ringFor(pct));
        rv.setViewVisibility(R.id.w2_mark, (total > 0 && pct == 100) ? View.VISIBLE : View.INVISIBLE);
        rv.setTextViewText(R.id.w2_date, Sched.prettyDay(Sched.today()));
        rv.setOnClickPendingIntent(R.id.w2_circle, open(c, 200000 + id * 20 + 1, null));
        rv.setOnClickPendingIntent(R.id.w2_root, open(c, 200000 + id * 20 + 2, null));
        return rv;
    }

    /** 3 · the day on a line, one tappable dot per dose. */
    static RemoteViews timeline(Context c, int id) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.w_timeline);
        rv.setInt(R.id.w3_root, "setBackgroundResource", WidgetStyle.cardBg(c));
        List<Model.Dose> today = Db.get(c).dosesOn(Sched.today());
        int done = 0;
        for (Model.Dose d : today) if (d.status == 1) done++;

        rv.setTextViewText(R.id.w3_date, Sched.prettyDay(Sched.today()));
        rv.setTextViewText(R.id.w3_count, done + " من " + today.size());
        rv.setViewVisibility(R.id.w3_row, today.isEmpty() ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.w3_empty, today.isEmpty() ? View.VISIBLE : View.GONE);

        // Four slots. A day with more doses shows the four around the next one to take, so the
        // dose that matters now is never the one that fell off the end.
        int start = 0;
        if (today.size() > 4) {
            int firstPending = 0;
            for (int i = 0; i < today.size(); i++) {
                if (today.get(i).status == 0) {
                    firstPending = i;
                    break;
                }
            }
            start = Math.max(0, Math.min(firstPending - 1, today.size() - 4));
        }

        int[] slots = {R.id.w3_s0, R.id.w3_s1, R.id.w3_s2, R.id.w3_s3};
        int[] names = {R.id.w3_n0, R.id.w3_n1, R.id.w3_n2, R.id.w3_n3};
        int[] dots = {R.id.w3_d0, R.id.w3_d1, R.id.w3_d2, R.id.w3_d3};
        int[] times = {R.id.w3_t0, R.id.w3_t1, R.id.w3_t2, R.id.w3_t3};
        for (int i = 0; i < slots.length; i++) {
            if (start + i < today.size()) {
                Model.Dose d = today.get(start + i);
                rv.setViewVisibility(slots[i], View.VISIBLE);
                rv.setTextViewText(names[i], d.medName);
                rv.setTextViewText(times[i], hm(d.at) + " " + ampm(d.at));
                rv.setImageViewResource(dots[i], dotFor(d));
                rv.setOnClickPendingIntent(slots[i], tap(c, 300000 + id * 20 + 1 + i, Alarm.ACT_TOGGLE, d));
            } else {
                rv.setViewVisibility(slots[i], View.GONE);
            }
        }
        return rv;
    }

    /** 4 · the last seven days, one cell each, and a day opens the app. */
    static RemoteViews week(Context c, int id) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.w_week);
        rv.setInt(R.id.w4_root, "setBackgroundResource", WidgetStyle.cardBg(c));
        Db db = Db.get(c);
        List<Model.Dose> today = db.dosesOn(Sched.today());
        int done = 0;
        for (Model.Dose d : today) if (d.status == 1) done++;
        rv.setTextViewText(R.id.w4_count, done + " من " + today.size());
        rv.setTextViewText(R.id.w4_date, Sched.prettyDay(Sched.today()));

        String[] days = new String[7];
        String walk = Sched.today();
        for (int i = 6; i >= 0; i--) {
            days[i] = walk;
            walk = Sched.dayBefore(walk);
        }
        int[] cells = {R.id.w4_s0, R.id.w4_s1, R.id.w4_s2, R.id.w4_s3, R.id.w4_s4, R.id.w4_s5, R.id.w4_s6};
        int[] dots = {R.id.w4_d0, R.id.w4_d1, R.id.w4_d2, R.id.w4_d3, R.id.w4_d4, R.id.w4_d5, R.id.w4_d6};
        int[] labels = {R.id.w4_l0, R.id.w4_l1, R.id.w4_l2, R.id.w4_l3, R.id.w4_l4, R.id.w4_l5, R.id.w4_l6};
        boolean allGood = true;
        boolean anyData = false;
        for (int i = 0; i < 7; i++) {
            List<Model.Dose> list = db.dosesOn(days[i]);
            int took = 0;
            for (Model.Dose d : list) if (d.status == 1) took++;
            boolean complete = !list.isEmpty() && took == list.size();
            if (!list.isEmpty()) anyData = true;
            if (!list.isEmpty() && !complete) allGood = false;
            // Four states, not three: a day with nothing scheduled and a day where nothing was
            // taken are different facts and must not draw the same circle.
            rv.setImageViewResource(dots[i], complete ? R.drawable.w_day_done
                    : (took > 0 ? R.drawable.w_day_part
                    : (list.isEmpty() ? R.drawable.w_day_none : R.drawable.w_day_miss)));
            rv.setTextViewText(labels[i], letter(days[i]));
            rv.setOnClickPendingIntent(cells[i], open(c, 400000 + id * 20 + 1 + i, days[i]));
        }
        rv.setTextViewText(R.id.w4_state, !anyData ? "مفيش جرعات الأسبوع ده"
                : (allGood ? "كل الجرعات في معادها" : "فيه أيام ناقصة"));
        return rv;
    }

    /** 5 · one dose on its own, with the one after it underneath. */
    static RemoteViews single(Context c, int id) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.w_single);
        rv.setInt(R.id.w5_root, "setBackgroundResource", WidgetStyle.cardBg(c));
        List<Model.Dose> today = Db.get(c).dosesOn(Sched.today());
        int done = 0;
        for (Model.Dose d : today) if (d.status == 1) done++;
        rv.setTextViewText(R.id.w5_date, Sched.prettyDay(Sched.today()));
        rv.setTextViewText(R.id.w5_count, done + " من " + today.size());

        Model.Dose current = null;
        Model.Dose after = null;
        for (Model.Dose d : today) {
            if (d.status == 0) {
                if (current == null) current = d;
                else if (after == null) after = d;
            }
        }
        if (current == null && !today.isEmpty()) current = today.get(today.size() - 1);

        if (current == null) {
            rv.setTextViewText(R.id.w5_name, "مفيش جرعات النهارده");
            rv.setTextViewText(R.id.w5_time, "");
            rv.setTextViewText(R.id.w5_state, "");
            rv.setViewVisibility(R.id.w5_time, View.GONE);
            rv.setViewVisibility(R.id.w5_state, View.GONE);
            rv.setImageViewResource(R.id.w5_dot, R.drawable.w_dot_big_off);
            rv.setOnClickPendingIntent(R.id.w5_action, open(c, 500000 + id * 20 + 1, null));
        } else {
            rv.setViewVisibility(R.id.w5_time, View.VISIBLE);
            rv.setViewVisibility(R.id.w5_state, View.VISIBLE);
            rv.setTextViewText(R.id.w5_name, current.medName);
            rv.setTextViewText(R.id.w5_time, hm(current.at) + " " + ampm(current.at));
            rv.setTextViewText(R.id.w5_state, current.status == 1 ? "اتاخدت"
                    : (current.status == 2 || current.status == 3 ? "فاتت" : "مستنية"));
            rv.setImageViewResource(R.id.w5_dot,
                    current.status == 1 ? R.drawable.w_dot_big : R.drawable.w_dot_big_off);
            rv.setOnClickPendingIntent(R.id.w5_action, tap(c, 500000 + id * 20 + 1, Alarm.ACT_TOGGLE, current));
        }

        int left = today.size() - done;
        rv.setTextViewText(R.id.w5_rest, left == 0 ? "الباقي النهارده: مفيش"
                : "الباقي النهارده: " + left + (left == 1 ? " جرعة" : " جرعات"));
        rv.setTextViewText(R.id.w5_next, after == null ? "الجاية: مفيش"
                : "الجاية: " + after.medName + " " + hm(after.at) + " " + ampm(after.at));
        return rv;
    }

    // ---------- shared bits ----------

    /**
     * A tap on a dose: the same receiver the first widget already uses.
     *
     * The request code carries the widget's own range. Two widgets asking for the same code with
     * the same action and component would be the same PendingIntent, and the second one would
     * quietly take over the first one's dose.
     */
    static PendingIntent tap(Context c, int req, String action, Model.Dose d) {
        Intent i = new Intent(c, Alarm.ActionReceiver.class);
        i.setAction(action);
        i.putExtra("doseId", d.id);
        i.putExtra("medId", d.medId);
        i.putExtra("at", d.at);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(c, req, i, flags);
    }

    /** A tap that opens the app, on a given day when the widget is a calendar. */
    static PendingIntent open(Context c, int req, String day) {
        Intent i = new Intent(c, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (day != null && day.length() >= 10) i.putExtra("day", day);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getActivity(c, req, i, flags);
    }

    static String hm(String at) {
        try {
            return Sched.h12(Integer.parseInt(at.substring(11, 13)), Integer.parseInt(at.substring(14, 16)))
                    .replace(" \u0635", "").replace(" \u0645", "");
        } catch (Throwable t) {
            return "";
        }
    }

    static String ampm(String at) {
        try {
            return Integer.parseInt(at.substring(11, 13)) < 12 ? "\u0635" : "\u0645";
        } catch (Throwable t) {
            return "";
        }
    }

    /** «النهاردة», «بكرة», «أمس», or the day's own name. */
    static String dayWord(String at) {
        String d = at.length() >= 10 ? at.substring(0, 10) : "";
        if (d.equals(Sched.today())) return "النهاردة";
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(Sched.parse(d));
        int dayOfYear = cal.get(Calendar.DAY_OF_YEAR);
        Calendar now = Calendar.getInstance();
        now.setTimeInMillis(Sched.parse(Sched.today()));
        if (dayOfYear == now.get(Calendar.DAY_OF_YEAR) + 1) return "بكرة";
        if (dayOfYear == now.get(Calendar.DAY_OF_YEAR) - 1) return "أمس";
        String[] names = {"الأحد", "الاتنين", "التلات", "الأربع", "الخميس", "الجمعة", "السبت"};
        return names[cal.get(Calendar.DAY_OF_WEEK) - 1];
    }

    /** The one letter the week strip has room for. */
    static String letter(String day) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(Sched.parse(day));
        String[] letters = {"ح", "ن", "ث", "ر", "خ", "ج", "س"};
        return letters[cal.get(Calendar.DAY_OF_WEEK) - 1];
    }

    /** 21 pre-drawn arcs, rounded down to the nearest 5 percent. */
    static int ringFor(int pct) {
        int step = Math.max(0, Math.min(100, pct)) / 5 * 5;
        int[] ids = {R.drawable.ring_000, R.drawable.ring_005, R.drawable.ring_010, R.drawable.ring_015,
                R.drawable.ring_020, R.drawable.ring_025, R.drawable.ring_030, R.drawable.ring_035,
                R.drawable.ring_040, R.drawable.ring_045, R.drawable.ring_050, R.drawable.ring_055,
                R.drawable.ring_060, R.drawable.ring_065, R.drawable.ring_070, R.drawable.ring_075,
                R.drawable.ring_080, R.drawable.ring_085, R.drawable.ring_090, R.drawable.ring_095,
                R.drawable.ring_100};
        return ids[step / 5];
    }

    static int dotFor(Model.Dose d) {
        if (d.status == 1) return R.drawable.w_dot_on;
        if (d.status == 2 || d.status == 3) return R.drawable.w_dot_missed;
        return R.drawable.w_dot_off;
    }

    /** Redraw every widget on the home screen, not just the one that was tapped. */
    public static void refreshAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null) return;
        // The first widget is not in this list: Widget.refresh already redrew it before calling
        // here, and it has its own builder. Handing a null RemoteViews to the launcher would throw.
        Class<?>[] all = {Next.class, Ring.class, Timeline.class, Week.class, Single.class};
        for (Class<?> k : all) {
            try {
                int[] ids = m.getAppWidgetIds(new ComponentName(c, k));
                for (int id : ids) m.updateAppWidget(id, buildFor(c, k, id));
            } catch (Throwable ignored) {
            }
        }
    }

    static RemoteViews buildFor(Context c, Class<?> k, int id) {
        if (k == Next.class) return next(c, id);
        if (k == Ring.class) return ring(c, id);
        if (k == Timeline.class) return timeline(c, id);
        if (k == Week.class) return week(c, id);
        if (k == Single.class) return single(c, id);
        return null;
    }

    // ---------- the five providers ----------

    /** 1 · الجرعة الجاية */
    public static class Next extends AppWidgetProvider {
        @Override
        public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
            for (int id : ids) m.updateAppWidget(id, next(c, id));
        }

        @Override
        public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, android.os.Bundle o) {
            m.updateAppWidget(id, next(c, id));
        }
    }

    /** 2 · دايرة التزام اليوم */
    public static class Ring extends AppWidgetProvider {
        @Override
        public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
            for (int id : ids) m.updateAppWidget(id, ring(c, id));
        }

        @Override
        public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, android.os.Bundle o) {
            m.updateAppWidget(id, ring(c, id));
        }
    }

    /** 3 · خط زمن اليوم */
    public static class Timeline extends AppWidgetProvider {
        @Override
        public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
            for (int id : ids) m.updateAppWidget(id, timeline(c, id));
        }

        @Override
        public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, android.os.Bundle o) {
            m.updateAppWidget(id, timeline(c, id));
        }
    }

    /** 4 · شريط التزام الأسبوع */
    public static class Week extends AppWidgetProvider {
        @Override
        public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
            for (int id : ids) m.updateAppWidget(id, week(c, id));
        }

        @Override
        public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, android.os.Bundle o) {
            m.updateAppWidget(id, week(c, id));
        }
    }

    /** 5 · جرعة واحدة */
    public static class Single extends AppWidgetProvider {
        @Override
        public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
            for (int id : ids) m.updateAppWidget(id, single(c, id));
        }

        @Override
        public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, android.os.Bundle o) {
            m.updateAppWidget(id, single(c, id));
        }
    }
}
