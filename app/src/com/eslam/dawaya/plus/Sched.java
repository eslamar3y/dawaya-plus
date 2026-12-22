package com.eslam.dawaya.plus;

import android.content.Context;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class Sched {

    public static final String STAMP = "yyyy-MM-dd HH:mm";
    public static final String DAY = "yyyy-MM-dd";

    private Sched() {}

    public static String stamp(long ms) {
        return new SimpleDateFormat(STAMP, Locale.US).format(new Date(ms));
    }

    public static String day(long ms) {
        return new SimpleDateFormat(DAY, Locale.US).format(new Date(ms));
    }

    /** Same day and minute as stamp(), with seconds, so two doses in one minute stay two rows. */
    public static String stampSec(long ms) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date(ms));
    }

    public static String nowStamp() {
        return stamp(System.currentTimeMillis());
    }

    public static String today() {
        return day(System.currentTimeMillis());
    }

    public static long parse(String s) {
        try {
            return new SimpleDateFormat(STAMP, Locale.US).parse(s).getTime();
        } catch (Throwable t) {
            try {
                return new SimpleDateFormat(DAY, Locale.US).parse(s).getTime();
            } catch (Throwable t2) {
                return 0;
            }
        }
    }

    private static final String[] AR_DAYS = {"\u0627\u0644\u0623\u062d\u062f", "\u0627\u0644\u0627\u062b\u0646\u064a\u0646",
            "\u0627\u0644\u062b\u0644\u0627\u062b\u0627\u0621", "\u0627\u0644\u0623\u0631\u0628\u0639\u0627\u0621",
            "\u0627\u0644\u062e\u0645\u064a\u0633", "\u0627\u0644\u062c\u0645\u0639\u0629",
            "\u0627\u0644\u0633\u0628\u062a"};
    private static final String[] AR_MONTHS = {"\u064a\u0646\u0627\u064a\u0631", "\u0641\u0628\u0631\u0627\u064a\u0631",
            "\u0645\u0627\u0631\u0633", "\u0623\u0628\u0631\u064a\u0644", "\u0645\u0627\u064a\u0648", "\u064a\u0648\u0646\u064a\u0648",
            "\u064a\u0648\u0644\u064a\u0648", "\u0623\u063a\u0633\u0637\u0633", "\u0633\u0628\u062a\u0645\u0628\u0631",
            "\u0623\u0643\u062a\u0648\u0628\u0631", "\u0646\u0648\u0641\u0645\u0628\u0631", "\u062f\u064a\u0633\u0645\u0628\u0631"};

    /** 12-hour clock, e.g. 9:00 \u0645. */
    public static String h12(int hour, int minute) {
        int h = hour % 12;
        if (h == 0) h = 12;
        return h + ":" + two(minute) + " " + (hour < 12 ? "\u0635" : "\u0645");
    }

    public static String pretty(String at) {
        long ms = parse(at);
        if (ms == 0) return at;
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        String t = h12(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
        String d = day(ms);
        long now = System.currentTimeMillis();
        if (d.equals(today())) return t;
        if (d.equals(day(now + 24L * 3600L * 1000L))) return "\u0628\u0643\u0631\u0629 " + t;
        if (d.equals(day(now - 24L * 3600L * 1000L))) return "\u0623\u0645\u0633 " + t;
        return c.get(Calendar.DAY_OF_MONTH) + " " + AR_MONTHS[c.get(Calendar.MONTH)] + " \u00b7 " + t;
    }

    public static String prettyDay(String d) {
        long ms = parse(d);
        if (ms == 0) return d;
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        return AR_DAYS[c.get(Calendar.DAY_OF_WEEK) - 1] + " " + c.get(Calendar.DAY_OF_MONTH)
                + " " + AR_MONTHS[c.get(Calendar.MONTH)];
    }

    public static String two(int v) {
        return v < 10 ? "0" + v : String.valueOf(v);
    }

    public static List<Model.Time> timesFor(Model.Med m, List<Model.Time> stored) {
        List<Model.Time> out = new ArrayList<Model.Time>();
        if (m.mode == 0) {
            out.addAll(stored);
            return out;
        }
        int startHour = 8;
        int startMin = 0;
        if (!stored.isEmpty()) {
            startHour = stored.get(0).hour;
            startMin = stored.get(0).minute;
        }
        int step = Math.max(1, m.everyHours);
        int h = startHour;
        while (h < 24) {
            Model.Time t = new Model.Time();
            t.hour = h;
            t.minute = startMin;
            out.add(t);
            h += step;
        }
        return out;
    }

    public static boolean dayMatches(Model.Med m, Calendar cal) {
        return dayMatches(m.weekdays, cal);
    }

    public static boolean dayMatches(int weekdays, Calendar cal) {
        int bit = cal.get(Calendar.DAY_OF_WEEK) - 1;
        return (weekdays & (1 << bit)) != 0;
    }

    /** The day before a yyyy-MM-dd, used to close a schedule version. */
    public static String dayBefore(String day) {
        long ms = parse(day);
        if (ms <= 0) return day;
        return Sched.day(ms - 24L * 3600 * 1000);
    }

    /** 10 \u062f\u064a\u0633\u0645\u0628\u0631, without the weekday. */
    public static String dayMonth(String day) {
        long ms = parse(day);
        if (ms <= 0) return day;
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        return c.get(Calendar.DAY_OF_MONTH) + " " + AR_MONTHS[c.get(Calendar.MONTH)];
    }

    /** True when a version already describes this schedule, so nothing has really changed. */
    public static boolean sameSchedule(Model.Version v, int mode, int everyHours, int weekdays,
                                       List<Model.Time> times) {
        if (v == null) return false;
        if (v.mode != mode) return false;
        if (mode == 1 && v.everyHours != everyHours) return false;
        int wd = weekdays == 0 ? 127 : weekdays;
        if (v.weekdays != wd) return false;
        List<Model.Time> a = sorted(v.times);
        List<Model.Time> b = sorted(times);
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            if (a.get(i).hour != b.get(i).hour || a.get(i).minute != b.get(i).minute) return false;
        }
        return true;
    }

    private static List<Model.Time> sorted(List<Model.Time> in) {
        List<Model.Time> out = new ArrayList<Model.Time>();
        if (in != null) out.addAll(in);
        for (int i = 1; i < out.size(); i++) {
            Model.Time k = out.get(i);
            int j = i - 1;
            while (j >= 0 && (out.get(j).hour * 60 + out.get(j).minute) > (k.hour * 60 + k.minute)) {
                out.set(j + 1, out.get(j));
                j--;
            }
            out.set(j + 1, k);
        }
        return out;
    }

    public static String versionSummary(Model.Version v) {
        return versionSummary(v, 1);
    }

    public static String versionSummary(Model.Version v, int everyDays) {
        if (v == null) return "";
        List<Model.Time> ts = v.times == null ? new ArrayList<Model.Time>() : v.times;
        int n = ts.size();
        String how;
        if (v.mode == 1) {
            how = "\u0643\u0644 " + v.everyHours + " \u0633\u0627\u0639\u0629";
        } else if (n == 1) {
            how = "\u0645\u0631\u0629 \u0648\u0627\u062d\u062f\u0629 \u064a\u0648\u0645\u064a\u064b\u0627";
        } else if (n == 2) {
            how = "\u0645\u0631\u062a\u064a\u0646 \u064a\u0648\u0645\u064a\u064b\u0627";
        } else if (n >= 3 && n <= 10) {
            how = n + " \u0645\u0631\u0627\u062a \u064a\u0648\u0645\u064a\u064b\u0627";
        } else {
            how = n + " \u0645\u0631\u0629 \u064a\u0648\u0645\u064a\u064b\u0627";
        }
        StringBuilder sb = new StringBuilder(how);
        if (everyDays > 1) {
            // Say the real cadence, not "twice a day": he set this medicine to every other day.
            sb = new StringBuilder(everyDays == 2 ? "\u0643\u0644 \u064a\u0648\u0645\u064a\u0646"
                    : "\u0643\u0644 " + everyDays + " \u064a\u0648\u0645");
        } else if (v.weekdays != 127) {
            sb.append(" \u00b7 ").append(weekdayNames(v.weekdays));
        }
        if (!ts.isEmpty() && v.mode == 0) {
            sb.append(" \u00b7 ");
            for (int i = 0; i < ts.size(); i++) {
                if (i > 0) sb.append("\u060c ");
                sb.append(h12(ts.get(i).hour, ts.get(i).minute));
            }
        }
        return sb.toString();
    }

    public static String changeLine(Model.Version v, int everyDays) {
        return "\u0627\u0644\u062c\u0631\u0639\u0629 \u0627\u062a\u063a\u064a\u0631\u062a " + dayMonth(v.startDay)
                + " \u2014 " + versionSummary(v, everyDays);
    }

    public static String changeLine(Model.Version v) {
        return "\u0627\u0644\u062c\u0631\u0639\u0629 \u0627\u062a\u063a\u064a\u0631\u062a " + dayMonth(v.startDay)
                + " \u2014 " + versionSummary(v);
    }

    public static void ensureDoses(Context c, Model.Med m) {
        Db db = Db.get(c);
        // A medicine taken as needed, or once, has no schedule: it plans no dose, so it can never
        // show in today's list and can never be marked missed. Anything saved for it before this
        // rule existed is cleared here, which is what fixes the medicines he saved earlier.
        if (m.kind != 0) {
            if (!db.times(m.id).isEmpty()) db.saveTimes(m.id, new ArrayList<Model.Time>());
            db.dropUnconfirmedDoses(m.id);
            return;
        }
        if (db.isPaused(m)) return;
        // An empty box has nothing to remind for: no new doses are planned, and any leftover
        // plan is dropped. Taken and missed doses are history and stay exactly as they are.
        if (m.kind == 0 && m.stockTracked == 1 && m.inventoryLeft <= 0) {
            db.dropPendingDoses(m.id);
            return;
        }
        db.ensureVersion(m, timesFor(m, db.times(m.id)));
        List<Model.Version> versions = db.versions(m.id);
        if (versions.isEmpty()) return;

        long now = System.currentTimeMillis();
        long horizon = now + 7L * 24 * 3600 * 1000;
        long floor = now - 60L * 24 * 3600 * 1000;
        long medEnd = 0;
        if (m.endDate != null && m.endDate.length() >= 10) medEnd = parse(m.endDate) + 24L * 3600 * 1000 - 1;

        for (Model.Version v : versions) {
            if (v.times == null || v.times.isEmpty()) continue;
            long vStart = parse(v.startDay);
            if (vStart <= 0) vStart = floor;
            long vEnd = v.open() ? Long.MAX_VALUE : parse(v.endDay) + 24L * 3600 * 1000 - 1;
            if (medEnd > 0 && vEnd > medEnd) vEnd = medEnd;

            long from = Math.max(vStart, floor);
            long to = Math.min(vEnd, horizon);
            if (to < from) continue;

            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(from);
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);

            int guard = 0;
            while (cal.getTimeInMillis() <= to && guard++ < 800) {
                // With an every-N-days course the weekday ticks are ignored on purpose, so a
                // leftover tick can never halve the schedule.
                boolean dayOk = m.everyDays > 1 || dayMatches(v.weekdays, cal);
                if (dayOk && everyDaysOk(m, v, cal, floor)) {
                    for (Model.Time t : v.times) {
                        Calendar d = (Calendar) cal.clone();
                        d.set(Calendar.HOUR_OF_DAY, t.hour);
                        d.set(Calendar.MINUTE, t.minute);
                        long ms = d.getTimeInMillis();
                        if (ms < floor || ms > horizon) continue;
                        if (medEnd > 0 && ms > medEnd) continue;
                        db.ensureDose(m.id, stamp(ms), v.id, taperUnits(m, ms));
                    }
                }
                cal.add(Calendar.DAY_OF_MONTH, 1);
            }
        }
    }

    /** An every-other-day or every-third-day course: the day index decides, not the weekday. */
    static boolean everyDaysOk(Model.Med m, Model.Version v, Calendar cal, long floor) {
        int step = m.everyDays < 1 ? 1 : m.everyDays;
        if (step == 1) return true;
        long base = parse(v.startDay);
        if (base <= 0) base = parse(m.startDate);
        if (base <= 0) base = floor;
        Calendar b = Calendar.getInstance();
        b.setTimeInMillis(base);
        b.set(Calendar.HOUR_OF_DAY, 0);
        b.set(Calendar.MINUTE, 0);
        b.set(Calendar.SECOND, 0);
        b.set(Calendar.MILLISECOND, 0);
        long days = Math.round((cal.getTimeInMillis() - b.getTimeInMillis()) / (24.0 * 3600 * 1000));
        if (days < 0) days = 0;
        return days % step == 0;
    }

    /**
     * How much one dose of a tapering course carries, from a plan like "3:1;3:0.5;7:0.25":
     * three days of one unit, then three of a half, then a week of a quarter. 0 means the course
     * has no plan and the medicine's own amount applies.
     */
    public static double taperUnits(Model.Med m, long ms) {
        if (m == null || m.taperPlan == null || m.taperPlan.trim().length() == 0) return 0;
        long base = parse(m.startDate);
        if (base <= 0) base = parse(m.trackFrom);
        if (base <= 0) return 0;
        long day = (long) Math.floor((ms - base) / (24.0 * 3600 * 1000));
        if (day < 0) day = 0;
        String[] parts = m.taperPlan.split(";");
        long acc = 0;
        for (int i = 0; i < parts.length; i++) {
            String[] kv = parts[i].trim().split(":");
            if (kv.length != 2) continue;
            long d;
            double u;
            try {
                d = Long.parseLong(kv[0].trim());
                u = Double.parseDouble(kv[1].trim());
            } catch (Throwable t) {
                continue;
            }
            if (day < acc + d) return u;
            acc += d;
        }
        return 0;
    }

    /** "بعد الأكل" / "قبل الأكل" for the notification and the cards. */
    public static String foodText(int food) {
        if (food == 1) return "قبل الأكل";
        if (food == 2) return "بعد الأكل";
        return "";
    }

    public static void ensureAll(Context c) {
        Db db = Db.get(c);
        for (Model.Med m : db.allMeds()) {
            // A timed pause ends by itself once its day passes.
            if (m.pausedUntil != null && m.pausedUntil.length() >= 10
                    && !m.pausedUntil.startsWith("9999")
                    && m.pausedUntil.compareTo(Sched.today()) < 0) {
                db.resumeMed(m.id);
                m.pausedUntil = "";
            }
            // A cabinet item has no schedule, so it never generates a dose.
            if (m.active == 1 && m.kind == 0 && !db.isPaused(m)) ensureDoses(c, m);
            else if (m.kind != 0) ensureDoses(c, m);
        }
        db.markOverdue();
    }

    public static Model.Dose nextDue(Context c) {
        List<Model.Dose> list = Db.get(c).dosesSince(stamp(System.currentTimeMillis() - 15L * 60 * 1000), 60);
        Model.Dose best = null;
        for (Model.Dose d : list) {
            if (d.status != 0) continue;
            long ms = parse(d.at);
            if (ms < System.currentTimeMillis() - 15L * 60 * 1000) continue;
            if (best == null || parse(best.at) > ms) best = d;
        }
        return best;
    }

    /**
     * How often this medicine is really taken. Every-other-day and every-N-days win over the
     * weekday ticks: with a cadence set, the weekdays are not a filter and must not be shown as one.
     */
    public static String cadenceText(Model.Med m) {
        int d = m.everyDays < 1 ? 1 : m.everyDays;
        if (d == 2) return "\u064a\u0648\u0645 \u0648\u064a\u0648\u0645";
        if (d == 3) return "\u0643\u0644 3 \u0623\u064a\u0627\u0645";
        if (d > 3) return "\u0643\u0644 " + d + " \u064a\u0648\u0645";
        return weekdayNames(m.weekdays);
    }

    public static String weekdayNames(int mask) {
        String[] names = {"\u0627\u0644\u0623\u062d\u062f", "\u0627\u0644\u0627\u062b\u0646\u064a\u0646",
                "\u0627\u0644\u062b\u0644\u0627\u062b\u0627\u0621", "\u0627\u0644\u0623\u0631\u0628\u0639\u0627\u0621",
                "\u0627\u0644\u062e\u0645\u064a\u0633", "\u0627\u0644\u062c\u0645\u0639\u0629",
                "\u0627\u0644\u0633\u0628\u062a"};
        if (mask == 127) return "\u064a\u0648\u0645\u064a\u064b\u0627";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 7; i++) {
            if ((mask & (1 << i)) != 0) {
                if (sb.length() > 0) sb.append("\u060c ");
                sb.append(names[i]);
            }
        }
        return sb.length() == 0 ? "\u0645\u0641\u064a\u0634 \u0623\u064a\u0627\u0645" : sb.toString();
    }

    public static String scheduleText(Model.Med m, List<Model.Time> times) {
        StringBuilder sb = new StringBuilder();
        List<Model.Time> ts = timesFor(m, times);
        if (m.mode == 1) {
            sb.append("\u0643\u0644 ").append(m.everyHours).append(" \u0633\u0627\u0639\u0629");
        }
        for (Model.Time t : ts) {
            if (sb.length() > 0) sb.append(" \u00b7 ");
            sb.append(h12(t.hour, t.minute));
        }
        return sb.toString();
    }
}
