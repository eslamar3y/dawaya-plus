package com.eslam.dawaya.plus;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.List;

public final class Alarm {

    public static final String ACT_TOGGLE = "dawayaplus.TOGGLE_DOSE";
    public static final String ACT_TAKEN = "com.eslam.dawaya.plus.TAKEN";
    public static final String ACT_SNOOZE = "com.eslam.dawaya.plus.SNOOZE";
    public static final String ACT_MISSED = "com.eslam.dawaya.plus.MISSED";
    public static final String ACT_SILENCE = "com.eslam.dawaya.plus.SILENCE";

    private static final int REQ = 4711;

    private Alarm() {}

    public static void schedule(Context c) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent i = new Intent(c, Receiver.class);
            PendingIntent pi = PendingIntent.getBroadcast(c, REQ, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Model.Dose next = Sched.nextDue(c);
            long when;
            if (next != null) {
                when = Sched.parse(next.at);
                // A dose that is already due must never re-arm seconds ahead: that turned one
                // reminder into a post every 5 seconds. Move the next check 15 minutes out.
                if (when < System.currentTimeMillis()) when = System.currentTimeMillis() + 15L * 60 * 1000;
            } else {
                when = System.currentTimeMillis() + 6L * 3600 * 1000;
            }
            if (Build.VERSION.SDK_INT >= 23) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, when, pi);
            }
        } catch (Throwable ignored) {
        }
    }

    public static void checkDue(Context c) {
        Db db = Db.get(c);
        db.markOverdue();
        long now = System.currentTimeMillis();
        java.util.Set<Long> paused = db.pausedIds();
        java.util.Map<Long, Model.Med> byId = new java.util.HashMap<Long, Model.Med>();
        for (Model.Med m : db.allMeds()) byId.put(Long.valueOf(m.id), m);
        List<Model.Dose> today = db.dosesOnAll(Sched.today());
        for (Model.Dose d : today) {
            if (d.status != 0) continue;
            if (paused.contains(Long.valueOf(d.medId))) continue;
            Model.Med dm = byId.get(Long.valueOf(d.medId));
            // Never remind for a dose of a medicine whose box is empty.
            if (dm != null && dm.kind == 0 && dm.stockTracked == 1 && dm.inventoryLeft <= 0) continue;
            long ms = Sched.parse(d.at);
            if (ms <= now && ms >= now - 45L * 60 * 1000) {
                // One announcement per due dose: skip a dose that was already posted, and
                // skip one the user snoozed or silenced until that window is over.
                if (c.getSharedPreferences("dawaya", 0).getLong("snooze_" + d.id, 0L) > now) continue;
                if (c.getSharedPreferences("dawaya", 0).getLong("notif_" + d.id, 0L) >= ms) continue;
                Notify.dose(c, d);
                c.getSharedPreferences("dawaya", 0).edit().putLong("notif_" + d.id, ms).apply();
            }
        }
        checkStock(c);
        checkAppointment(c);
        checkWeekly(c);
        checkBackup(c);
        Widget.refresh(c);
    }

    /** One warning per medicine per level, so it stops repeating on every alarm tick. */
    private static void checkStock(Context c) {
        Db db = Db.get(c);
        for (Model.Med m : db.allMeds()) {
            if (m.active != 1 || db.isPaused(m)) continue;
            // This medicine ends with the box: no low-stock warning and no refill nudge for it.
            if (m.stopWhenEmpty == 1) continue;
            int days = Stock.daysLeft(c, m);
            if (days < 0) continue;
            String lowKey = "stock_low_" + m.id;
            String zeroKey = "stock_zero_" + m.id;
            boolean warnedLow = c.getSharedPreferences("dawaya", 0).getBoolean(lowKey, false);
            boolean warnedZero = c.getSharedPreferences("dawaya", 0).getBoolean(zeroKey, false);
            if (days == 0) {
                if (!warnedZero) {
                    Notify.zeroStock(c, m);
                    flag(c, zeroKey, true);
                    flag(c, lowKey, true);
                }
            } else if (days <= m.threshold) {
                if (!warnedLow) {
                    Notify.stock(c, m);
                    flag(c, lowKey, true);
                }
                flag(c, zeroKey, false);
            } else {
                flag(c, lowKey, false);
                flag(c, zeroKey, false);
            }
        }
    }

    static void flag(Context c, String key, boolean value) {
        c.getSharedPreferences("dawaya", 0).edit().putBoolean(key, value).apply();
    }

    /** One nudge a week while no backup has been made in a month. */
    private static void checkBackup(Context c) {
        if (!Backup.due(c)) return;
        long last = c.getSharedPreferences("dawaya", 0).getLong("backup_nudged", 0);
        if (System.currentTimeMillis() - last < 7L * 24 * 3600 * 1000) return;
        c.getSharedPreferences("dawaya", 0).edit()
                .putLong("backup_nudged", System.currentTimeMillis()).apply();
        Notify.backup(c);
    }

    /** Weekly summary, at most once every six days. */
    private static void checkWeekly(Context c) {
        try {
            long now = System.currentTimeMillis();
            long last = c.getSharedPreferences("dawaya", 0).getLong("weekly_at", 0L);
            if (now - last < 6L * 24 * 3600 * 1000) return;
            int[] w = Stock.weekCounts(c);
            int total = w[0] + w[1];
            if (total == 0) return;
            int pct = w[0] * 100 / total;
            Notify.weekly(c, pct, w[0], w[1], Stock.worstMed(c));
            c.getSharedPreferences("dawaya", 0).edit().putLong("weekly_at", now).apply();
        } catch (Throwable ignored) {
        }
    }

    private static void checkAppointment(Context c) {
        String today = Sched.today();
        String soon = Sched.stamp(System.currentTimeMillis() + 24L * 3600 * 1000);
        if (soon.length() > 10) soon = soon.substring(0, 10);
        for (Model.Doctor d : Db.get(c).doctors()) {
            if (d.nextVisit == null || d.nextVisit.length() < 10) continue;
            String day = d.nextVisit.substring(0, 10);
            if (!day.equals(today) && !day.equals(soon)) continue;
            String key = "appt_" + d.id + "_" + day;
            if (c.getSharedPreferences("dawaya", 0).getBoolean(key, false)) continue;
            c.getSharedPreferences("dawaya", 0).edit().putBoolean(key, true).apply();
            Notify.appointment(c, d);
        }
    }

    public static class Receiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context c, Intent intent) {
            try {
                checkDue(c);
            } catch (Throwable ignored) {
            }
            schedule(c);
            // A dose came due or went overdue: the screens in memory are no longer the truth.
            MainActivity.dataChanged();
        }
    }

    public static class Boot extends BroadcastReceiver {
        @Override
        public void onReceive(Context c, Intent intent) {
            try {
                Sched.ensureAll(c);
                schedule(c);
                Widget.refresh(c);
            } catch (Throwable ignored) {
            }
        }
    }

    /** A refusal from a widget tap has to say something, or it reads as a broken button. */
    static void say(Context c, String msg) {
        try {
            android.widget.Toast.makeText(c, msg, android.widget.Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {
        }
    }

    public static class ActionReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context c, Intent intent) {
            String action = intent.getAction();
            long doseId = intent.getLongExtra("doseId", 0);
            long medId = intent.getLongExtra("medId", 0);
            String at = intent.getStringExtra("at");
            Db db = Db.get(c);
            try {
                if (ACT_TOGGLE.equals(action) && doseId > 0 && db.rawStatus(doseId) == 1) {
                    // A second tap on a widget takes the tick back off, and the stock moves with
                    // it exactly as the in-app undo does. Nothing else about the dose changes.
                    db.moveDose(doseId, 0);
                } else if (ACT_TAKEN.equals(action) || ACT_TOGGLE.equals(action)) {
                    // A dose that has not arrived yet is never recorded from a widget tap: that
                    // would mark tomorrow's morning dose as taken today and take it out of the
                    // stock. Only a dose that is due now or already overdue can be confirmed.
                    // A row from another day is a stale widget after midnight: refused, and it
                    // says so instead of failing silently.
                    String when = at;
                    if ((when == null || when.length() < 10) && doseId > 0) when = db.doseAt(doseId);
                    String day = when != null && when.length() >= 10 ? when.substring(0, 10) : "";
                    if (!day.equals(Sched.today())) {
                        say(c, "الجرعة دي مش النهارده");
                        Widget.refresh(c);
                        return;
                    }
                    // One tap is taken, whatever the hour: he asked for no question and no
                    // confirmation, and a dose tapped early is fixed from today's log inside the
                    // app. The only tap still refused is a row left over from another day, which
                    // is a stale widget after midnight rather than a dose of today.
                    // A tap on an already-taken dose must not record a second entry or
                    // decrement stock again, which is what a double tap on stale widget
                    // views would otherwise do.
                    boolean recorded = false;
                    if (doseId > 0) {
                        if (db.rawStatus(doseId) != 1) {
                            // moveDose takes the unit out of the stock and remembers it took one.
                            db.moveDose(doseId, 1);
                            recorded = true;
                        }
                    } else if (medId > 0 && at != null) {
                        db.setDoseStatusAt(medId, at, 1);
                        recorded = true;
                    }
                    if (recorded) checkStock(c);
                    if (recorded && doseId > 0) Notify.cancelDose(c, doseId);
                } else if (ACT_MISSED.equals(action)) {
                    if (doseId > 0) {
                        db.moveDose(doseId, 2);
                        Notify.cancelDose(c, doseId);
                    }
                } else if (ACT_SNOOZE.equals(action)) {
                    if (doseId > 0) Notify.cancelDose(c, doseId);
                    long when = System.currentTimeMillis() + 15L * 60 * 1000;
                    if (doseId > 0) {
                        android.content.SharedPreferences.Editor ed = c.getSharedPreferences("dawaya", 0).edit();
                        ed.putLong("snooze_" + doseId, when);
                        ed.putLong("notif_" + doseId, 0L);
                        ed.apply();
                    }
                    AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
                    if (am != null) {
                        Intent i = new Intent(c, Receiver.class);
                        PendingIntent pi = PendingIntent.getBroadcast(c, REQ + 1, i,
                                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                        if (Build.VERSION.SDK_INT >= 23) {
                            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
                        } else {
                            am.setExact(AlarmManager.RTC_WAKEUP, when, pi);
                        }
                    }
                } else if (ACT_SILENCE.equals(action)) {
                    // Silence this dose without recording it as taken: the reminder never
                    // comes back for it, and the dose keeps its real status.
                    if (doseId > 0) {
                        Notify.cancelDose(c, doseId);
                        String sat = intent.getStringExtra("at");
                        long sms = sat != null ? Sched.parse(sat) : System.currentTimeMillis();
                        c.getSharedPreferences("dawaya", 0).edit().putLong("notif_" + doseId, sms).apply();
                    }
                }
                Widget.refresh(c);
                schedule(c);
            } catch (Throwable ignored) {
            }
        }
    }
}
