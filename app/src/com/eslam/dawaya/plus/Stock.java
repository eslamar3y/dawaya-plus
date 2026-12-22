package com.eslam.dawaya.plus;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/** Days-of-supply maths shared by the medicine card, the warnings and the basket. */
public final class Stock {

    private Stock() {}

    /** Average doses scheduled per day, from the times and the weekday mask. */
    public static double dosesPerDay(Model.Med m, List<Model.Time> times) {
        int perDay = times == null ? 0 : times.size();
        if (perDay == 0) return 0;
        int days = 0;
        for (int i = 0; i < 7; i++) if ((m.weekdays & (1 << i)) != 0) days++;
        if (days == 0) return 0;
        // An every-other-day (or every-N-day) course takes those doses on one day in N, so the
        // supply lasts N times as long. Without this a twice-a-day every-other-day medicine
        // reported half the days it really has.
        int every = m.everyDays < 1 ? 1 : m.everyDays;
        return perDay * days / (7.0 * every);
    }

    /** Whole days of supply left; -1 when nothing is scheduled, 0 when the balance is gone. */
    public static int daysLeft(Model.Med m, List<Model.Time> times) {
        if (m.inventoryLeft <= 0) return 0;
        double perDay = dosesPerDay(m, times);
        if (perDay <= 0) return -1;
        return (int) Math.floor(m.inventoryLeft / perDay);
    }

    public static int daysLeft(Context c, Model.Med m) {
        return daysLeft(m, Db.get(c).times(m.id));
    }

    public static String daysText(int days) {
        if (days < 0) return "—";
        if (days == 0) return "خلص";
        if (days == 1) return "يوم واحد";
        if (days == 2) return "يومين";
        return days + " يوم";
    }

    /**
     * What he really takes per day, from the last two weeks of the log. -1 when there is not
     * enough history to say, so the planned rate is used instead of a guess.
     */
    public static double actualPerDay(Context c, Model.Med m) {
        String from = Sched.day(System.currentTimeMillis() - 13L * 24 * 3600 * 1000) + " 00:00";
        List<Model.Dose> ds = Db.get(c).dosesForMed(m.id, from);
        int taken = 0;
        for (Model.Dose d : ds) {
            if (d.status == 1) taken++;
        }
        if (taken < 3) return -1;
        return taken / 14.0;
    }

    /** Days left at the real rate when there is enough history, otherwise at the planned rate. */
    public static int daysLeftReal(Context c, Model.Med m) {
        double perDay = actualPerDay(c, m);
        if (perDay <= 0) return daysLeft(c, m);
        if (m.inventoryLeft <= 0) return 0;
        return (int) Math.floor(m.inventoryLeft / perDay);
    }

    /** The day the balance runs out at that rate, empty when nothing is scheduled. */
    public static String runOutDay(Context c, Model.Med m) {
        int d = daysLeftReal(c, m);
        if (d < 0) return "";
        return Sched.day(System.currentTimeMillis() + d * 24L * 3600 * 1000);
    }

    /** True when the supply is at or under the medicine's warning threshold in days. */
    public static boolean low(Context c, Model.Med m) {
        int d = daysLeft(c, m);
        return d >= 0 && d <= m.threshold;
    }

    /** Medicines that need buying, most urgent first. */
    public static List<Model.Med> basket(Context c) {
        List<Model.Med> out = new ArrayList<Model.Med>();
        for (Model.Med m : Db.get(c).meds()) {
            if (m.active != 1) continue;
            int d = daysLeft(c, m);
            if (d >= 0 && d <= m.threshold) out.add(m);
        }
        for (int i = 1; i < out.size(); i++) {
            Model.Med key = out.get(i);
            int kd = daysLeft(c, key);
            int j = i - 1;
            while (j >= 0 && daysLeft(c, out.get(j)) > kd) {
                out.set(j + 1, out.get(j));
                j--;
            }
            out.set(j + 1, key);
        }
        return out;
    }

    /** Taken and missed counts over the last seven days. */
    public static int[] weekCounts(Context c) {
        int taken = 0, missed = 0;
        String from = Sched.day(System.currentTimeMillis() - 6L * 24 * 3600 * 1000) + " 00:00";
        for (Model.Dose d : Db.get(c).dosesSinceMine(from, 4000)) {
            if (d.status == 1) taken++;
            else if (d.status == 2 || d.status == 3) missed++;
        }
        return new int[]{taken, missed};
    }

    /** Medicine with the most missed doses over the last seven days, empty when none. */
    public static String worstMed(Context c) {
        String from = Sched.day(System.currentTimeMillis() - 6L * 24 * 3600 * 1000) + " 00:00";
        java.util.HashMap<String, Integer> counts = new java.util.HashMap<String, Integer>();
        for (Model.Dose d : Db.get(c).dosesSinceMine(from, 4000)) {
            if (d.status != 2 && d.status != 3) continue;
            Integer n = counts.get(d.medName);
            counts.put(d.medName, n == null ? 1 : n + 1);
        }
        String best = "";
        int bestN = 0;
        for (java.util.Map.Entry<String, Integer> e : counts.entrySet()) {
            if (e.getValue() > bestN) {
                bestN = e.getValue();
                best = e.getKey();
            }
        }
        return best;
    }

    /** Medicine with the most missed doses inside its own tracking range, all time. */
    public static Model.Med mostForgotten(Context c, int[] countOut) {
        Model.Med best = null;
        int bestN = 0;
        Db db = Db.get(c);
        for (Model.Med m : db.meds()) {
            int[] ad = db.adherence(m);
            if (ad[1] > bestN) {
                bestN = ad[1];
                best = m;
            }
        }
        if (countOut != null && countOut.length > 0) countOut[0] = bestN;
        return best;
    }
}
