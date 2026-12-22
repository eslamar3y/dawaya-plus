package com.eslam.dawaya.plus;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

public class HistoryScreen extends LinearLayout {

    private static final String[] MONTHS = new String[]{"\u064a\u0646\u0627\u064a\u0631",
            "\u0641\u0628\u0631\u0627\u064a\u0631", "\u0645\u0627\u0631\u0633", "\u0623\u0628\u0631\u064a\u0644",
            "\u0645\u0627\u064a\u0648", "\u064a\u0648\u0646\u064a\u0648", "\u064a\u0648\u0644\u064a\u0648",
            "\u0623\u063a\u0633\u0637\u0633", "\u0633\u0628\u062a\u0645\u0628\u0631", "\u0623\u0643\u062a\u0648\u0628\u0631",
            "\u0646\u0648\u0641\u0645\u0628\u0631", "\u062f\u064a\u0633\u0645\u0628\u0631"};

    private final MainActivity host;
    private final LinearLayout list;
    private int calYear;
    private int calMonth;

    public HistoryScreen(MainActivity host) {
        super(host);
        this.host = host;
        java.util.Calendar now = java.util.Calendar.getInstance();
        calYear = now.get(java.util.Calendar.YEAR);
        calMonth = now.get(java.util.Calendar.MONTH);
        setOrientation(VERTICAL);
        setBackgroundColor(Ui.BG);
        int side = Ui.dp(host, 16);
        setPadding(side, Ui.dp(host, 16), side, 0);

        addView(Ui.pageTitle(host, "السجل", "التزامك بالجرعات من يوم ما بدأت تسجل"),
                Ui.wideGap(host, 0, 16));

        ScrollView sc = new ScrollView(host);
        sc.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(host);
        list.setOrientation(VERTICAL);
        list.setPadding(0, 0, 0, Ui.dp(host, 96));
        sc.addView(list);
        addView(sc, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    void refresh() {
        list.removeAllViews();
        Db db = Db.get(host);
        List<Model.Med> meds = db.meds(0);

        int allTaken = 0, allMissed = 0;
        for (Model.Med m : meds) {
            int[] ad = db.adherence(m);
            allTaken += ad[0];
            allMissed += ad[1];
        }
        int totalCounted = allTaken + allMissed;
        int pct = totalCounted == 0 ? 0 : allTaken * 100 / totalCounted;

        LinearLayout hero = Ui.card(host);
        LinearLayout heroTop = Ui.row(host);
        TextView big = Ui.text(host, totalCounted == 0 ? "—" : pct + "%", 34,
                totalCounted == 0 ? Ui.MUTED : (pct >= 80 ? Ui.ACCENT_INK : Ui.WARN), true);
        big.setMinWidth(Ui.dp(host, 96));
        big.setSingleLine(true);
        heroTop.addView(big, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout heroCol = new LinearLayout(host);
        heroCol.setOrientation(VERTICAL);
        heroCol.addView(Ui.text(host, "الالتزام العام", 13.5f, Ui.TEXT, true));
        heroCol.addView(Ui.text(host, allTaken + " اتأخذت  ·  " + allMissed + " فاتت",
                12.5f, Ui.MUTED, false));
        LinearLayout.LayoutParams hclp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        hclp.setMarginStart(Ui.dp(host, 16));
        heroTop.addView(heroCol, hclp);
        hero.addView(heroTop);

        // The three numbers the paragraph used to carry, each as its own figure, so the shape
        // of the week is readable without reading a sentence.
        int pending = 0;
        for (Model.Dose d : db.dosesOn(Sched.today())) if (d.status == 0) pending++;
        LinearLayout nums = Ui.row(host);
        nums.addView(number("اتأخذت", String.valueOf(allTaken), Ui.ACCENT_INK));
        nums.addView(number("فاتت", String.valueOf(allMissed), allMissed > 0 ? Ui.WARN : Ui.TEXT));
        nums.addView(number("انتظار", String.valueOf(pending), Ui.TEXT));
        hero.addView(nums, Ui.wide(host, 16));

        // The last seven days as one square per dose, so a single slipped dose is visible
        // instead of being averaged away by a bar.
        LinearLayout strip = Ui.row(host);
        int squares = 0;
        String[] week = new String[7];
        String walk = Sched.today();
        for (int i = 6; i >= 0; i--) {
            week[i] = walk;
            walk = Sched.dayBefore(walk);
        }
        for (int i = 0; i < 7; i++) {
            for (Model.Dose d : db.dosesOn(week[i])) {
                if (squares >= 28) break;
                View sq = new View(host);
                sq.setBackground(Ui.bg(d.status == 1 ? Ui.ACCENT
                        : (d.status == 2 ? Ui.BAD : Ui.LINE), 5, host));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(host, 16), 1f);
                int m = Ui.dp(host, 2);
                lp.setMargins(m, m, m, m);
                strip.addView(sq, lp);
                squares++;
            }
        }
        if (squares > 0) {
            hero.addView(strip, Ui.wide(host, 16));
            hero.addView(Ui.cap(host, "آخر 7 أيام · مربع لكل جرعة"), Ui.wide(host, 8));
        } else if (totalCounted > 0) {
            hero.addView(Ui.bar(host, pct, pct >= 80 ? Ui.ACCENT : Ui.WARN), Ui.barLp(host, 14));
        }
        hero.addView(Ui.cap(host, "كل دوا بيتحسب لوحده من تاريخ بدايته، والنسبة اللي فوق مجموع الأدوية كلها."),
                Ui.wide(host, 16));
        list.addView(hero, Ui.wideGap(host, 0, 24));

        // The month, one cell per day, so he can see the shape of it at a glance.
        list.addView(calendarCard(db), Ui.wideGap(host, 0, 24));

        int[] forgottenN = new int[1];
        Model.Med forgotten = Stock.mostForgotten(host, forgottenN);
        if (forgotten != null && forgottenN[0] > 0) {
            LinearLayout forget = Ui.card(host);
            forget.addView(Ui.h2(host, "أكتر دوا بتنساه"));
            LinearLayout fr = Ui.row(host);
            fr.setPadding(0, Ui.dp(host, 8), 0, 0);
            TextView fname = Ui.text(host, forgotten.name, 15, Ui.TEXT, true);
            fname.setMaxLines(2);
            fname.setEllipsize(android.text.TextUtils.TruncateAt.END);
            fr.addView(fname, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView fchip = Ui.chip(host, "فاتت " + forgottenN[0], Ui.BAD_SOFT, Ui.BAD);
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.setMarginStart(Ui.dp(host, 16));
            fr.addView(fchip, flp);
            forget.addView(fr);
            forget.addView(Ui.cap(host, "ده الدوا اللي فاتتك منه جرعات أكتر من غيره."), Ui.wide(host, 8));
            list.addView(forget, Ui.wideGap(host, 0, 24));
        }

        if (meds.isEmpty()) {
            LinearLayout c = Ui.card(host);
            c.addView(Ui.h2(host, "مفيش بيانات لسه"));
            c.addView(Ui.cap(host, "ضيف دوا وابدأ المتابعة، وهنا هتشوف نسبة الالتزام والجرعات اللي فاتت."),
                    Ui.wide(host, 8));
            list.addView(c);
            return;
        }

        LinearLayout perMed = Ui.card(host);
        perMed.addView(Ui.h2(host, "بحسب الدوا"));
        for (int i = 0; i < meds.size(); i++) {
            Model.Med m = meds.get(i);
            String floor = db.trackFloor(m);
            int[] ad = db.adherence(m, floor);
            int total = ad[0] + ad[1];
            int p2 = total == 0 ? 0 : ad[0] * 100 / total;

            if (i > 0) perMed.addView(Ui.hairline(host, 16, 0));
            final Model.Med rowMed = m;
            LinearLayout rowWrap = new LinearLayout(host);
            rowWrap.setOrientation(VERTICAL);
            rowWrap.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    host.openMed(rowMed);
                }
            });
            LinearLayout top = Ui.row(host);
            top.setPadding(0, Ui.dp(host, 16), 0, 0);
            TextView nameView = Ui.text(host, m.name, 15, Ui.TEXT, true);
            nameView.setMaxLines(2);
            nameView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            top.addView(nameView,
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (total > 0) {
                TextView pctChip = Ui.chip(host, p2 + "%", p2 >= 80 ? Ui.ACCENT_SOFT : Ui.WARN_SOFT,
                        p2 >= 80 ? Ui.ACCENT_INK : Ui.WARN);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                clp.setMarginStart(Ui.dp(host, 16));
                top.addView(pctChip, clp);
            }
            rowWrap.addView(top);
            String line = total == 0
                    ? "\u0645\u0646 " + Sched.prettyDay(floor) + "  \u00b7  \u0644\u0633\u0647 \u0645\u0641\u064a\u0634 \u062c\u0631\u0639\u0627\u062a \u0645\u062d\u0633\u0648\u0628\u0629"
                    : "\u0645\u0646 " + Sched.prettyDay(floor);
            rowWrap.addView(Ui.text(host, line, 12, Ui.MUTED, false), Ui.wide(host, 8));
            if (total > 0) rowWrap.addView(Ui.bar(host, p2, p2 >= 80 ? Ui.ACCENT : Ui.WARN), Ui.barLp(host, 10));
            perMed.addView(rowWrap);
        }
        list.addView(perMed, Ui.wideGap(host, 0, 24));

        // Doses taken from the cabinet: real records in the log, but never a missed scheduled dose.
        List<Model.Dose> prn = db.prnRecent(12);
        if (!prn.isEmpty()) {
            LinearLayout prnCard = Ui.card(host);
            prnCard.addView(Ui.h2(host, "\u062c\u0631\u0639\u0627\u062a \u0639\u0646\u062f \u0627\u0644\u0644\u0632\u0648\u0645"));
            for (int i = 0; i < prn.size(); i++) {
                Model.Dose d = prn.get(i);
                if (i > 0) prnCard.addView(Ui.hairline(host, 16, 0));
                LinearLayout r = Ui.row(host);
                r.setPadding(0, Ui.dp(host, 8), 0, 0);
                TextView nm = Ui.text(host, d.medName, 14, Ui.TEXT, true);
                nm.setMaxLines(1);
                nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
                r.addView(nm, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView when = Ui.text(host, Sched.pretty(d.at), 12, Ui.MUTED, false);
                LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                wlp.setMarginStart(Ui.dp(host, 16));
                r.addView(when, wlp);
                r.setOnLongClickListener(new OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        confirmRemove(host, d);
                        return true;
                    }
                });
                prnCard.addView(r);
            }
            prnCard.addView(Ui.cap(host, "\u0627\u0644\u062c\u0631\u0639\u0627\u062a \u062f\u064a \u0645\u0634 \u0645\u0646 \u0645\u0648\u0627\u0639\u064a\u062f\u060c \u0641\u0645\u0634 \u0628\u062a\u062a\u062d\u0633\u0628 \u062c\u0631\u0639\u0629 \u0641\u0627\u064a\u062a\u0629. \u0636\u063a\u0637 \u0645\u0637\u0648\u0644 \u0639\u0644\u0649 \u0623\u064a \u062c\u0631\u0639\u0629 \u0639\u0634\u0627\u0646 \u062a\u0634\u064a\u0644\u0647\u0627 \u0648\u062a\u0631\u062c\u0639 \u0644\u0644\u0645\u062e\u0632\u0646."),
                    Ui.wide(host, 16));
            list.addView(prnCard, Ui.wideGap(host, 0, 24));
        }


    }

    /** Long-press on a cabinet dose anywhere in the log: take it back, at any time. */
    static void confirmRemove(final MainActivity host, final Model.Dose d) {
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle("أشيل الجرعة دي من السجل؟")
                .setMessage(d.medName + " · " + Sched.pretty(d.at)
                        + "\nهتتشال من السجل وترجع وحدة واحدة للمخزن.")
                .setPositiveButton("اشيلها", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        boolean ok = Db.get(host).removeAsNeeded(d.id);
                        host.refreshAll();
                        host.toast(ok ? "الجرعة اتشالت من السجل" : "مش لاقي الجرعة");
                    }
                })
                .setNegativeButton("لأ", null)
                .show();
    }

    /** One figure with its label, a third of the row. */
    private View number(String label, String value, int color) {
        LinearLayout col = Ui.panel(host, 8);
        col.setGravity(android.view.Gravity.CENTER);
        col.addView(Ui.text(host, value, 20, color, true));
        col.addView(Ui.text(host, label, 12, Ui.MUTED, false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginEnd(Ui.dp(host, 8));
        col.setLayoutParams(lp);
        return col;
    }

    /** Month grid: green when the day's plan was fully taken, amber when part, red when missed. */
    private View calendarCard(Db db) {
        LinearLayout c = Ui.card(host);
        LinearLayout head = Ui.row(host);
        TextView prev = Ui.pill(host, "\u2039", Ui.CARD2, Ui.TEXT, 15);
        prev.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                calMonth--;
                if (calMonth < 0) {
                    calMonth = 11;
                    calYear--;
                }
                refresh();
            }
        });
        TextView next = Ui.pill(host, "\u203a", Ui.CARD2, Ui.TEXT, 15);
        next.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                calMonth++;
                if (calMonth > 11) {
                    calMonth = 0;
                    calYear++;
                }
                refresh();
            }
        });
        TextView title = Ui.text(host, MONTHS[calMonth] + " " + calYear, 15, Ui.TEXT, true);
        title.setGravity(android.view.Gravity.CENTER);
        head.addView(next);
        head.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(prev);
        c.addView(head);

        // What happened on each day of the month.
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.set(calYear, calMonth, 1, 0, 0, 0);
        cal.set(java.util.Calendar.MILLISECOND, 0);
        int daysInMonth = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH);
        int firstDow = cal.get(java.util.Calendar.DAY_OF_WEEK) - 1;   // 0 = Sunday

        String from = String.format("%04d-%02d-01 00:00", Integer.valueOf(calYear),
                Integer.valueOf(calMonth + 1));
        String to = String.format("%04d-%02d-%02d 23:59", Integer.valueOf(calYear),
                Integer.valueOf(calMonth + 1), Integer.valueOf(daysInMonth));
        java.util.HashMap<String, int[]> byDay = new java.util.HashMap<String, int[]>();
        for (Model.Dose d : db.dosesSinceMine(from, 4000)) {
            if (d.at.length() < 10) continue;
            String day = d.at.substring(0, 10);
            if (day.compareTo(from.substring(0, 10)) < 0 || day.compareTo(to.substring(0, 10)) > 0) continue;
            if (d.kind == 1) continue;
            int[] cnt = byDay.get(day);
            if (cnt == null) {
                cnt = new int[]{0, 0, 0};
                byDay.put(day, cnt);
            }
            if (d.status == 1) cnt[0]++;
            else if (d.status == 2 || d.status == 3) cnt[1]++;
            else cnt[2]++;
        }

        LinearLayout week = null;
        String[] dn = new String[]{"\u062d", "\u0646", "\u062b", "\u0631", "\u062e", "\u062c", "\u0633"};
        LinearLayout names = Ui.row(host);
        for (int i = 0; i < 7; i++) {
            TextView t = Ui.text(host, dn[i], 11, Ui.MUTED, true);
            t.setGravity(android.view.Gravity.CENTER);
            names.addView(t, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        c.addView(names, Ui.wide(host, 16));

        for (int i = 0; i < firstDow; i++) {
            if (week == null) {
                week = Ui.row(host);
                c.addView(week, Ui.wide(host, 8));
            }
            week.addView(blankCell(), new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        for (int day = 1; day <= daysInMonth; day++) {
            if (week == null) {
                week = Ui.row(host);
                c.addView(week, Ui.wide(host, 8));
            }
            String stamp = String.format("%04d-%02d-%02d", Integer.valueOf(calYear),
                    Integer.valueOf(calMonth + 1), Integer.valueOf(day));
            LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            cellLp.setMarginStart(Ui.dp(host, 8));
            cellLp.setMarginEnd(Ui.dp(host, 8));
            week.addView(dayCell(stamp, day, byDay.get(stamp)), cellLp);
            if ((firstDow + day) % 7 == 0) week = null;
        }

        LinearLayout legend = Ui.row(host);
        legend.setGravity(android.view.Gravity.CENTER_VERTICAL);
        legend.setPadding(0, Ui.dp(host, 16), 0, 0);
        legend.addView(key(host, Ui.ACCENT, "\u0643\u0644 \u0627\u0644\u062c\u0631\u0639\u0627\u062a"));
        legend.addView(key(host, Ui.WARN, "\u0628\u0639\u0636\u0647\u0627"));
        legend.addView(key(host, Ui.BAD, "\u0641\u0627\u062a\u062a"));
        legend.addView(key(host, Ui.CARD2, "\u0645\u0641\u064a\u0634 \u062a\u0633\u062c\u064a\u0644"));
        c.addView(legend);
        return c;
    }

    /** One legend entry: a small coloured square with its word right next to it. */
    private View key(android.content.Context c, int color, String label) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        View square = new View(c);
        square.setBackground(Ui.bg(color, 4, c));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(Ui.dp(c, 10), Ui.dp(c, 10));
        slp.setMarginEnd(Ui.dp(c, 8));
        row.addView(square, slp);
        TextView t = Ui.cap(c, label);
        row.addView(t);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMarginEnd(Ui.dp(c, 16));
        row.setLayoutParams(rlp);
        return row;
    }

    private View blankCell() {
        return Ui.text(host, "", 12, Ui.MUTED, false);
    }

    private View dot(android.content.Context c, int color) {
        View v = new View(c);
        v.setBackground(Ui.bg(color, 6, c));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(c, 9), Ui.dp(c, 9));
        lp.setMarginStart(Ui.dp(c, 8));
        lp.topMargin = Ui.dp(c, 8);
        v.setLayoutParams(lp);
        return v;
    }

    private View dayCell(final String stamp, final int day, final int[] cnt) {
        LinearLayout cell = new LinearLayout(host);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(android.view.Gravity.CENTER);
        cell.setPadding(0, Ui.dp(host, 8), 0, Ui.dp(host, 8));
        boolean today = stamp.equals(Sched.today());
        int color = Ui.CARD2;
        int textColor = Ui.TEXT;
        if (cnt != null && (cnt[0] + cnt[1]) > 0) {
            if (cnt[1] == 0) {
                color = Ui.ACCENT_SOFT;
                textColor = Ui.ACCENT_INK;
            } else if (cnt[0] > 0) {
                color = Ui.WARN_SOFT;
                textColor = Ui.WARN;
            } else {
                color = Ui.BAD_SOFT;
                textColor = Ui.BAD;
            }
        }
        cell.setBackground(Ui.bg(color, 10, host));
        TextView t = Ui.text(host, String.valueOf(day), 12.5f, textColor, today);
        t.setGravity(android.view.Gravity.CENTER);
        cell.addView(t);
        cell.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                showDay(stamp);
            }
        });
        return cell;
    }

    /** One day's detail: every dose with the state it ended in. */
    private void showDay(String day) {
        Db db = Db.get(host);
        List<Model.Dose> doses = db.dosesOn(day);
        StringBuilder b = new StringBuilder();
        if (doses.isEmpty()) {
            b.append("\u0645\u0641\u064a\u0634 \u062c\u0631\u0639\u0627\u062a \u0645\u0633\u062c\u0644\u0629 \u0627\u0644\u064a\u0648\u0645 \u062f\u0647.");
        }
        for (Model.Dose d : doses) {
            String mark = d.status == 1 ? "\u2713" : (d.status == 2 || d.status == 3 ? "\u2715"
                    : (d.status == 4 ? "\u2014" : "\u23f3"));
            b.append(mark).append(" ").append(Sched.pretty(d.at)).append("  ").append(d.medName);
            if (d.medDose.length() > 0) b.append(" \u2014 ").append(d.medDose);
            b.append("\n");
        }
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle(Sched.prettyDay(day))
                .setMessage(b.toString())
                .setPositiveButton("\u062a\u0645\u0627\u0645", null)
                .show();
    }

    /** Entrance stagger for this screen, called on a real navigation. */
    void staggerIn() {
        Ui.stagger(host, list);
    }
}
