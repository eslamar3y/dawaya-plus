package com.eslam.dawaya.plus;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One medicine's own history: from the day it started counting up to today, day by day. */
public class MedHistoryScreen extends LinearLayout {

    private final MainActivity host;
    private final LinearLayout list;
    private Model.Med med;

    public MedHistoryScreen(MainActivity host) {
        super(host);
        this.host = host;
        setOrientation(VERTICAL);
        setBackgroundColor(Ui.BG);
        int side = Ui.dp(host, 16);
        setPadding(side, Ui.dp(host, 16), side, 0);

        LinearLayout top = Ui.row(host);
        TextView back = Ui.ghost(host, "→ رجوع للسجل", Ui.ACCENT_INK);
        back.setPadding(0, Ui.dp(host, 8), 0, Ui.dp(host, 8));
        back.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                MedHistoryScreen.this.host.closeDetail();
            }
        });
        top.addView(back);
        addView(top);

        ScrollView sc = new ScrollView(host);
        sc.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(host);
        list.setOrientation(VERTICAL);
        list.setPadding(0, Ui.dp(host, 8), 0, Ui.dp(host, 96));
        sc.addView(list);
        addView(sc, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    void bind(Model.Med m) {
        med = m;
        refresh();
    }


    /** The last three weeks as one cell per day, with the key under it: colour is the whole story. */
    private View gridCard(Map<String, int[]> stats) {
        LinearLayout c = Ui.card(host);
        c.addView(Ui.h2(host, "آخر 3 أسابيع"));
        String[] days = new String[21];
        String walk = Sched.today();
        for (int i = 20; i >= 0; i--) {
            days[i] = walk;
            walk = Sched.dayBefore(walk);
        }
        for (int r = 0; r < 3; r++) {
            LinearLayout row = Ui.row(host);
            for (int col = 0; col < 7; col++) {
                View cell = new View(host);
                cell.setBackground(Ui.bg(cellColor(stats.get(days[r * 7 + col])), 7, host));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(host, 30), 1f);
                int m = Ui.dp(host, 3);
                lp.setMargins(m, m, m, m);
                row.addView(cell, lp);
            }
            c.addView(row, Ui.wide(host, r == 0 ? 12 : 0));
        }

        LinearLayout key = Ui.row(host);
        key.addView(legend(Ui.ACCENT, "اتأخذت"));
        key.addView(legend(Ui.WARN, "ناقص"));
        key.addView(legend(Ui.BAD, "فاتت"));
        key.addView(legend(Ui.FIELD, "مفيش جرعات"));
        c.addView(key, Ui.wide(host, 12));
        return c;
    }

    /** One legend entry: the same square the grid draws, then its word. */
    private View legend(int color, String label) {
        LinearLayout item = Ui.row(host);
        item.setGravity(android.view.Gravity.CENTER_VERTICAL);
        View sq = new View(host);
        sq.setBackground(Ui.bg(color, 4, host));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(Ui.dp(host, 10), Ui.dp(host, 10));
        slp.setMarginEnd(Ui.dp(host, 6));
        item.addView(sq, slp);
        item.addView(Ui.text(host, label, 11, Ui.MUTED, false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        item.setLayoutParams(lp);
        return item;
    }

    /** A day with every dose taken is green, a partial day amber, a fully missed day red. */
    private int cellColor(int[] s) {
        if (s == null) return Ui.FIELD;
        int all = s[0] + s[1] + s[2];
        if (all == 0) return Ui.FIELD;
        if (s[1] > 0 && s[0] == 0) return Ui.BAD;
        if (s[1] > 0) return Ui.WARN;
        if (s[2] == all) return Ui.FIELD;
        return Ui.ACCENT;
    }

    private static String timeOf(String at) {
        try {
            String hm = at.length() >= 16 ? at.substring(11, 16) : "";
            String[] p = hm.split(":");
            return Sched.h12(Integer.parseInt(p[0]), Integer.parseInt(p[1]));
        } catch (Throwable t) {
            return at;
        }
    }

    private static String dayOf(String at) {
        return at.length() >= 10 ? at.substring(0, 10) : at;
    }

    void refresh() {
        list.removeAllViews();
        if (med == null) return;
        Db db = Db.get(host);
        Model.Med m = db.med(med.id);
        if (m == null) {
            list.addView(Ui.cap(host, "الدوا ده مش موجود."), Ui.wide(host, 8));
            return;
        }
        med = m;
        String floor = db.trackFloor(m);
        int[] ad = db.adherence(m, floor);
        int total = ad[0] + ad[1];
        int pct = total == 0 ? 0 : ad[0] * 100 / total;

        TextView name = Ui.h1(host, m.name);
        name.setGravity(android.view.Gravity.CENTER);
        name.setPadding(0, Ui.dp(host, 8), 0, 0);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        list.addView(name);
        String sub = (m.dose.length() > 0 ? m.dose + "  ·  " : "")
                + "من " + Sched.prettyDay(floor) + " لحد النهارده";
        list.addView(Ui.cap(host, sub), Ui.wide(host, 8));

        List<Model.Version> versions = db.versions(m.id);
        // Filled in further down, once it is known whether the change day is inside the list.
        final LinearLayout changeBox = new LinearLayout(host);
        changeBox.setOrientation(VERTICAL);
        list.addView(changeBox);

        LinearLayout hero = Ui.card(host);
        LinearLayout heroTop = Ui.row(host);
        TextView big = Ui.text(host, total == 0 ? "—" : pct + "%", 32,
                total == 0 ? Ui.MUTED : (pct >= 80 ? Ui.ACCENT_INK : Ui.WARN), true);
        big.setMinWidth(Ui.dp(host, 92));
        big.setSingleLine(true);
        heroTop.addView(big);
        LinearLayout col = new LinearLayout(host);
        col.setOrientation(VERTICAL);
        col.addView(Ui.text(host, "التزامك بالدوا ده", 13.5f, Ui.TEXT, true));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.setMarginStart(Ui.dp(host, 16));
        heroTop.addView(col, clp);
        hero.addView(heroTop);
        if (total > 0) hero.addView(Ui.bar(host, pct, pct >= 80 ? Ui.ACCENT : Ui.WARN), Ui.barLp(host, 14));
        list.addView(hero, Ui.wideGap(host, 0, 16));

        // History ends today: doses scheduled for later days belong to النهارده and the widget.
        String today = Sched.today();
        List<Model.Dose> all = db.dosesForMed(m.id, floor);
        List<Model.Dose> doses = new ArrayList<Model.Dose>();
        for (int i = 0; i < all.size(); i++) {
            if (dayOf(all.get(i).at).compareTo(today) <= 0) doses.add(all.get(i));
        }
        // When the latest change is older than anything listed, say it above the list instead.
        Model.Version open = null;
        for (Model.Version v : versions) if (v.open()) open = v;
        boolean changeShown = false;
        if (open != null && versions.size() > 1) {
            for (int i = 0; i < doses.size(); i++) {
                if (dayOf(doses.get(i).at).equals(open.startDay)) {
                    changeShown = true;
                    break;
                }
            }
            if (!changeShown) {
                TextView change = Ui.text(host, Sched.changeLine(open, m.everyDays), 12, Ui.ACCENT_INK, false);
                change.setMaxLines(2);
                change.setEllipsize(android.text.TextUtils.TruncateAt.END);
                change.setPadding(0, Ui.dp(host, 8), 0, 0);
                changeBox.addView(change);
            }
        }

        LinearLayout days = Ui.card(host);
        days.addView(Ui.h2(host, "يوم بيوم"));
        if (doses.isEmpty()) {
            days.addView(Ui.cap(host, "مفيش جرعات من يوم ما بدأت لحد النهارده."), Ui.wide(host, 8));
            list.addView(days);
            return;
        }

        // Version starts, keyed by day, so the day list can mark exactly where the schedule changed.
        Map<String, Model.Version> startOn = new HashMap<String, Model.Version>();
        for (int i = 1; i < versions.size(); i++) {
            Model.Version v = versions.get(i);
            if (v.startDay != null && v.startDay.length() >= 10) startOn.put(v.startDay, v);
        }

        Map<String, int[]> stats = new HashMap<String, int[]>();
        List<String> order = new ArrayList<String>();
        for (int i = 0; i < doses.size(); i++) {
            Model.Dose d = doses.get(i);
            String day = dayOf(d.at);
            int[] s = stats.get(day);
            if (s == null) {
                s = new int[3];
                stats.put(day, s);
                order.add(day);
            }
            if (d.status == 1) s[0]++;
            else if (d.status == 2) s[1]++;
            else if (d.status == 0) s[2]++;
        }

        String lastDay = "";
        for (int i = 0; i < doses.size(); i++) {
            final Model.Dose d = doses.get(i);
            String day = dayOf(d.at);
            if (!day.equals(lastDay)) {
                if (lastDay.length() > 0) days.addView(Ui.hairline(host, 16, 0));
                // The day a new schedule version took over, marked where it happened.
                Model.Version startHere = startOn.get(day);
                if (startHere != null) {
                    TextView change = Ui.text(host, Sched.changeLine(startHere, m.everyDays), 12, Ui.ACCENT_INK, true);
                    change.setMaxLines(2);
                    change.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    change.setPadding(0, Ui.dp(host, 8), 0, 0);
                    days.addView(change);
                }
                LinearLayout head = Ui.row(host);
                head.setPadding(0, Ui.dp(host, 16), 0, 0);
                head.addView(Ui.text(host, Sched.prettyDay(day), 13.5f, Ui.TEXT, true),
                        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                int[] s = stats.get(day);
                int decided = s == null ? 0 : s[0] + s[1];
                if (decided > 0 && s[1] > 0) {
                    // A day where everything was taken needs no badge. The badge is only here to
                    // say what went missing, in words instead of an unexplained "1/1".
                    head.addView(Ui.chip(host, s[0] + " \u0645\u0646 " + decided, Ui.WARN_SOFT, Ui.WARN));
                }
                days.addView(head);
                lastDay = day;
            }
            LinearLayout r = Ui.row(host);
            r.setPadding(0, Ui.dp(host, 8), 0, 0);
            r.addView(Ui.text(host, timeOf(d.at), 12.5f, Ui.MUTED, false),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            // A dose taken from the cabinet reads as what it is, not as a scheduled dose.
            boolean prn = d.kind == 1;
            TextView chip = Ui.chip(host, prn ? "\u0639\u0646\u062f \u0627\u0644\u0644\u0632\u0648\u0645"
                            : TodayScreen.statusText(d),
                    prn ? Ui.ACCENT_SOFT : TodayScreen.statusBg(d),
                    prn ? Ui.ACCENT_INK : TodayScreen.statusColor(d));
            chip.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    TodayScreen.chooseStatus(host, d);
                }
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.setMarginStart(Ui.dp(host, 16));
            r.addView(chip, rlp);
            if (prn) {
                r.setOnLongClickListener(new OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        HistoryScreen.confirmRemove(host, d);
                        return true;
                    }
                });
            }
            days.addView(r);
        }
        days.addView(Ui.cap(host, "اضغط على حالة أي جرعة لتغييرها."), Ui.wide(host, 16));
        list.addView(gridCard(stats));
        list.addView(days);
    }
}
