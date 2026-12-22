package com.eslam.dawaya.plus;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class TodayScreen extends LinearLayout {

    private final MainActivity host;
    private final TextView sub;
    private final TextView whoBtn;
    private final LinearLayout list;

    public TodayScreen(MainActivity host) {
        super(host);
        this.host = host;
        setOrientation(VERTICAL);
        setBackgroundColor(Ui.BG);
        int side = Ui.dp(host, 16);
        setPadding(side, Ui.dp(host, 16), side, 0);

        // The logo and the profile button sit in the corners and the title is centred between
        // them, so three things are not competing for one line of text.
        FrameLayout head = new FrameLayout(host);
        head.setMinimumHeight(Ui.dp(host, 54));

        LinearLayout col = new LinearLayout(host);
        col.setOrientation(VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView title = Ui.h1(host, "\u0627\u0644\u0646\u0647\u0627\u0631\u062f\u0647");
        title.setGravity(Gravity.CENTER);
        col.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sub = Ui.cap(host, "");
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, Ui.dp(host, 8), 0, 0);
        col.addView(sub, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        clp.setMargins(Ui.dp(host, 72), 0, Ui.dp(host, 56), 0);
        head.addView(col, clp);

        // The app's own icon mark, not the old clock-and-pill bitmap: a round green field with
        // the same glyph the launcher shows, inset so it stays inside the adaptive safe zone.
        FrameLayout mark = new FrameLayout(host);
        mark.setBackground(Ui.bg(Ui.ACCENT, 40, host));
        ImageView markGlyph = new ImageView(host);
        markGlyph.setImageResource(R.mipmap.ic_launcher_fg);
        markGlyph.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int inset = Ui.dp(host, 5);
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        glp.setMargins(inset, inset, inset, inset);
        mark.addView(markGlyph, glp);
        FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(
                Ui.dp(host, 36), Ui.dp(host, 36), Gravity.END | Gravity.CENTER_VERTICAL);
        head.addView(mark, mlp);

        // Whose cabinet is open. One tap switches; the name is on the button so it is never a guess.
        whoBtn = Ui.pill(host, "", Ui.CARD2, Ui.TEXT, 12);
        // A long profile name would otherwise run into the centred title: cap it and ellipsize.
        whoBtn.setMaxWidth(Ui.dp(host, 96));
        whoBtn.setEllipsize(android.text.TextUtils.TruncateAt.END);
        whoBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Profiles.open(host, null);
            }
        });
        head.addView(whoBtn, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.START | Gravity.CENTER_VERTICAL));
        addView(head, Ui.wideGap(host, 0, 16));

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
        // Belt and braces: a dose belonging to a medicine with no schedule is never shown here,
        // even if a row for it survived from before the rule.
        List<Model.Dose> raw = db.dosesOn(Sched.today());
        List<Model.Dose> doses = new ArrayList<Model.Dose>();
        for (Model.Dose d : raw) {
            Model.Med dm = db.med(d.medId);
            if (dm == null || dm.kind == 0) doses.add(d);
        }
        sub.setText(Sched.prettyDay(Sched.today()));
        whoBtn.setText(Profiles.currentName(host));
        whoBtn.setVisibility(View.VISIBLE);

        int taken = 0, pending = 0, missed = 0;
        for (Model.Dose d : doses) {
            if (d.status == 1) taken++;
            else if (d.status == 2 || d.status == 3) missed++;
            else if (d.status == 0) pending++;
        }

        if (doses.isEmpty()) {
            list.addView(emptyState());
            View renewal2 = renewalCard(db);
            if (renewal2 != null) list.addView(renewal2, Ui.wideGap(host, 16, 0));
            return;
        }

        // The order is the order he reads the day in: what is due now, daily progress & streak,
        // then the day's doses, then how the day is going, then what needs attention, then renewals.
        list.addView(nowCard(), Ui.wideGap(host, 0, 18));
        list.addView(progressAndStreakCard(db, taken, doses.size()), Ui.wideGap(host, 0, 18));
        list.addView(dosesCard(doses), Ui.wideGap(host, 0, 24));
        list.addView(tallyCard(taken, pending, missed), Ui.wideGap(host, 0, 24));
        View attention = attentionCard(db);
        if (attention != null) list.addView(attention, Ui.wideGap(host, 0, 16));
        View renewal = renewalCard(db);
        if (renewal != null) list.addView(renewal, Ui.wideGap(host, 0, 16));
    }

    /** Daily progress bar + consecutive adherence streak badge. */
    private View progressAndStreakCard(Db db, int taken, int total) {
        LinearLayout c = Ui.card(host);
        int pct = total == 0 ? 0 : (taken * 100 / total);

        LinearLayout top = Ui.row(host);
        TextView title = Ui.text(host, "تقدم النهارده", 14.5f, Ui.TEXT, true);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int streak = computeStreak(db);
        if (streak > 0) {
            String sText = streak == 1 ? "التزام يوم متتالي"
                    : (streak == 2 ? "التزام يومين متتاليين"
                    : (streak <= 10 ? "التزام " + streak + " أيام متتالية"
                    : "التزام " + streak + " يوم متتالي"));
            TextView badge = Ui.chip(host, sText, Ui.ACCENT_SOFT, Ui.ACCENT_INK);
            top.addView(badge, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        c.addView(top);

        LinearLayout subRow = Ui.row(host);
        TextView detail = Ui.text(host, "أخذت " + taken + " من " + total + " جرعات", 12.5f, Ui.MUTED, false);
        subRow.addView(detail, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView pctTv = Ui.text(host, pct + "%", 13.5f, pct == 100 ? Ui.ACCENT_INK : Ui.TEXT, true);
        subRow.addView(pctTv);
        c.addView(subRow, Ui.wide(host, 8));

        c.addView(Ui.bar(host, pct, pct >= 80 ? Ui.ACCENT : Ui.WARN), Ui.barLp(host, 10));
        return c;
    }

    /** Count consecutive days (up to 60) where all scheduled doses were taken. */
    private int computeStreak(Db db) {
        int streak = 0;
        String day = Sched.today();
        // If today has all scheduled doses taken, include today; otherwise start from yesterday.
        List<Model.Dose> todayDoses = db.dosesOn(day);
        boolean todayAllTaken = !todayDoses.isEmpty();
        for (Model.Dose d : todayDoses) {
            if (d.status != 1) { todayAllTaken = false; break; }
        }
        if (todayAllTaken) streak++;
        day = Sched.dayBefore(day);
        for (int i = 0; i < 60; i++) {
            List<Model.Dose> list = db.dosesOn(day);
            if (list.isEmpty()) break;
            boolean ok = true;
            for (Model.Dose d : list) {
                if (d.status != 1) { ok = false; break; }
            }
            if (!ok) break;
            streak++;
            day = Sched.dayBefore(day);
        }
        return streak;
    }

    /** Relative countdown label for the next due dose. */
    private String countdownText(String at) {
        long ms = Sched.parse(at);
        if (ms <= 0) return "";
        long diffMin = Math.round((ms - System.currentTimeMillis()) / 60000.0);
        if (Math.abs(diffMin) <= 1) return "الآن";
        if (diffMin > 0) {
            if (diffMin < 60) return "بعد " + diffMin + " دقيقة";
            long h = diffMin / 60;
            long m = diffMin % 60;
            return m == 0 ? "بعد " + h + " ساعة" : "بعد " + h + " س و" + m + " د";
        } else {
            long late = -diffMin;
            if (late < 60) return "متأخرة " + late + " دقيقة";
            long h = late / 60;
            long m = late % 60;
            return m == 0 ? "متأخرة " + h + " ساعة" : "متأخرة " + h + " س و" + m + " د";
        }
    }

    /** Snooze a dose for N minutes directly from the Today screen. */
    private void snoozeDose(Model.Dose d, int minutes) {
        try {
            Notify.cancelDose(host, d.id);
            long when = System.currentTimeMillis() + minutes * 60L * 1000L;
            android.content.SharedPreferences.Editor ed = host.getSharedPreferences("dawaya", 0).edit();
            ed.putLong("snooze_" + d.id, when);
            ed.putLong("notif_" + d.id, 0L);
            ed.apply();
            android.app.AlarmManager am = (android.app.AlarmManager) host.getSystemService(android.content.Context.ALARM_SERVICE);
            if (am != null) {
                android.content.Intent i = new android.content.Intent(host, Alarm.Receiver.class);
                android.app.PendingIntent pi = android.app.PendingIntent.getBroadcast(host, 4712, i,
                        android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE);
                if (android.os.Build.VERSION.SDK_INT >= 23) {
                    am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, when, pi);
                } else {
                    am.setExact(android.app.AlarmManager.RTC_WAKEUP, when, pi);
                }
            }
            host.toast("اتأجلت " + minutes + " دقيقة");
        } catch (Throwable ignored) {
        }
    }

    /** The dose due now, with live countdown, quick snooze, and clear action buttons. */
    private View nowCard() {
        Model.Dose next = Sched.nextDue(host);
        if (next == null) {
            LinearLayout c = Ui.card(host);
            c.addView(Ui.h2(host, "\u062e\u0644\u0635\u062a \u062c\u0631\u0639\u0627\u062a \u0627\u0644\u0646\u0647\u0627\u0631\u062f\u0647"));
            c.addView(Ui.cap(host, "\u0645\u0641\u064a\u0634 \u062d\u0627\u062c\u0629 \u0645\u062a\u0628\u0642\u064a\u0629 \u0639\u0644\u064a\u0643 \u062f\u0644\u0648\u0642\u062a\u064a."),
                    Ui.wide(host, 8));
            return c;
        }
        boolean today = next.at.startsWith(Sched.today());
        boolean dark = Theme.dark(host);
        int heroInk = 0xFFFFFFFF;
        int heroMuted = dark ? 0xCCBCE3DF : 0xDDFFFFFF;

        LinearLayout c = Ui.card(host, Ui.ACCENT, 20, 18);
        android.graphics.drawable.GradientDrawable grad = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                dark
                        ? new int[]{0xFF103F41, 0xFF0B2732}
                        : new int[]{0xFF0E7A6E, 0xFF0A5866});
        grad.setCornerRadius(Ui.dp(host, 20));
        if (dark) grad.setStroke(Math.max(1, Ui.dp(host, 1f)), 0xFF216466);
        c.setBackground(grad);

        LinearLayout headerRow = Ui.row(host);
        TextView hdr = Ui.text(host, "\u0627\u0644\u062c\u0631\u0639\u0629 \u0627\u0644\u062c\u0627\u064a\u0629", 12.5f, heroMuted, true);
        headerRow.addView(hdr, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String cd = countdownText(next.at);
        if (cd.length() > 0) {
            TextView cdView = Ui.text(host, cd, 12f, dark ? 0xFF5EEAD4 : 0xFFFFFFFF, true);
            cdView.setBackground(Ui.bg(dark ? 0x262DD4BF : 0x33FFFFFF, 12, host));
            cdView.setPadding(Ui.dp(host, 10), Ui.dp(host, 4), Ui.dp(host, 10), Ui.dp(host, 4));
            headerRow.addView(cdView);
        }
        c.addView(headerRow);

        TextView time = Ui.text(host, Sched.pretty(next.at), 27, heroInk, true);
        time.setPadding(0, Ui.dp(host, 8), 0, Ui.dp(host, 8));
        c.addView(time);

        String nameText = next.medName == null ? "" : next.medName;
        String doseText = next.medDose == null ? "" : next.medDose.trim();
        android.text.SpannableString block = new android.text.SpannableString(
                doseText.length() == 0 ? nameText : nameText + " " + doseText);
        block.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                0, nameText.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (doseText.length() > 0) {
            int at = nameText.length() + 1;
            block.setSpan(new android.text.style.ForegroundColorSpan(heroMuted),
                    at, block.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            block.setSpan(new android.text.style.RelativeSizeSpan(0.8f),
                    at, block.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        TextView medLine = Ui.text(host, "", 16, heroInk, false);
        medLine.setText(block);
        medLine.setGravity(Gravity.RIGHT);
        medLine.setTextDirection(TextView.TEXT_DIRECTION_RTL);
        medLine.setMaxLines(2);
        medLine.setEllipsize(android.text.TextUtils.TruncateAt.END);
        c.addView(medLine, Ui.wide(host, 10));

        if (today) {
            final Model.Dose d = next;
            LinearLayout acts = Ui.row(host);
            TextView take = Ui.text(host, "\u0623\u062e\u0630\u062a\u0647", 15f,
                    dark ? 0xFF042420 : Ui.ACCENT_INK, true);
            take.setGravity(Gravity.CENTER);
            take.setSingleLine(true);
            take.setBackground(Ui.bg(dark ? 0xFF2DD4BF : Ui.CARD, 14, host));
            take.setPadding(0, Ui.dp(host, 14), 0, Ui.dp(host, 14));
            take.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    mark(d, 1);
                }
            });
            acts.addView(take, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f));

            TextView snooze = Ui.text(host, "تأجيل 15 د", 13.5f, heroInk, true);
            snooze.setGravity(Gravity.CENTER);
            snooze.setSingleLine(true);
            snooze.setBackground(Ui.bg(dark ? 0x22FFFFFF : 0x33FFFFFF, 14, host));
            snooze.setPadding(0, Ui.dp(host, 14), 0, Ui.dp(host, 14));
            snooze.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    snoozeDose(d, 15);
                }
            });
            LinearLayout.LayoutParams snlp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f);
            snlp.setMarginStart(Ui.dp(host, 8));
            acts.addView(snooze, snlp);

            TextView skip = Ui.text(host, "\u0641\u0627\u062a\u062a\u0646\u064a", 13.5f, heroInk, true);
            skip.setGravity(Gravity.CENTER);
            skip.setSingleLine(true);
            skip.setBackground(Ui.bg(dark ? 0x18FFFFFF : 0x26FFFFFF, 14, host));
            skip.setPadding(0, Ui.dp(host, 14), 0, Ui.dp(host, 14));
            skip.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    mark(d, 2);
                }
            });
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0.95f);
            slp.setMarginStart(Ui.dp(host, 8));
            acts.addView(skip, slp);
            c.addView(acts, Ui.wide(host, 16));
        } else {
            c.addView(Ui.text(host, "\u0645\u0641\u064a\u0634 \u062c\u0631\u0639\u0627\u062a \u0645\u062a\u0628\u0642\u064a\u0629 \u0627\u0644\u0646\u0647\u0627\u0631\u062f\u0647.", 12, heroMuted, false),
                    Ui.wide(host, 8));
        }
        return c;
    }

    /** Every dose of the day in one card, so a five-dose day is one list and not five cards. */
    private View dosesCard(List<Model.Dose> doses) {
        LinearLayout c = Ui.card(host);
        c.addView(Ui.cardHead(host, "\u062c\u0631\u0639\u0627\u062a \u0627\u0644\u0646\u0647\u0627\u0631\u062f\u0647",
                String.valueOf(doses.size())));
        for (int i = 0; i < doses.size(); i++) {
            if (i > 0) c.addView(Ui.hairline(host, 0, 0));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i == 0) rlp.topMargin = Ui.dp(host, 8);
            View rowView = doseRow(doses.get(i));
            rowView.setMinimumHeight(Ui.dp(host, 64));
            c.addView(rowView, rlp);
        }
        return c;
    }

    private View doseRow(final Model.Dose d) {
        LinearLayout row = Ui.row(host);
        row.setPadding(0, Ui.dp(host, 5), 0, Ui.dp(host, 5));

        TextView time = Ui.text(host, Sched.pretty(d.at), 12.5f, Ui.ACCENT_INK, true);
        time.setGravity(Gravity.CENTER);
        time.setSingleLine(true);
        time.setBackground(Ui.bg(Ui.ACCENT_SOFT, 10, host));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(Ui.dp(host, 62), Ui.dp(host, 30));
        tlp.setMarginEnd(Ui.dp(host, 8));
        row.addView(time, tlp);

        String nameText = d.medName == null ? "" : d.medName;
        String doseText = d.medDose == null ? "" : d.medDose.trim();
        android.text.SpannableString block = new android.text.SpannableString(
                doseText.length() == 0 ? nameText : nameText + " " + doseText);
        block.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                0, nameText.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (doseText.length() > 0) {
            int at = nameText.length() + 1;
            block.setSpan(new android.text.style.ForegroundColorSpan(Ui.MUTED),
                    at, block.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            block.setSpan(new android.text.style.RelativeSizeSpan(0.82f),
                    at, block.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        TextView nameView = Ui.text(host, "", 15, Ui.TEXT, false);
        nameView.setText(block);
        nameView.setGravity(Gravity.RIGHT);
        nameView.setTextDirection(TextView.TEXT_DIRECTION_RTL);
        nameView.setMaxLines(2);
        nameView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(nameView, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // One-tap quick check for pending doses so taking a dose needs just 1 tap (with Undo).
        if (d.status == 0) {
            TextView quick = Ui.text(host, "✓", 15f, Ui.ON_ACCENT, true);
            quick.setGravity(Gravity.CENTER);
            quick.setBackground(Ui.bg(Ui.ACCENT, 16, host));
            quick.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    mark(d, 1);
                }
            });
            LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(Ui.dp(host, 32), Ui.dp(host, 32));
            qlp.setMarginStart(Ui.dp(host, 8));
            row.addView(quick, qlp);
        }

        TextView st = Ui.chip(host, statusText(d), statusBg(d), statusColor(d));
        st.setMinWidth(Ui.dp(host, 56));
        st.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                chooseStatus(host, d);
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMarginStart(Ui.dp(host, 8));
        row.addView(st, slp);
        return row;
    }

    /** The day's numbers as one card, under the list they summarise. */
    private View tallyCard(int taken, int pending, int missed) {
        LinearLayout c = Ui.card(host);
        c.addView(Ui.cardHead(host, "\u062d\u0635\u064a\u0644\u0629 \u0627\u0644\u0646\u0647\u0627\u0631\u062f\u0647", null));
        LinearLayout row = Ui.row(host);
        row.addView(Ui.statBox(host, String.valueOf(taken), "\u0627\u062a\u0623\u062e\u0630\u062a", Ui.ACCENT_INK),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.gap(host, 8));
        row.addView(Ui.statBox(host, String.valueOf(pending), "\u0645\u062a\u0628\u0642\u064a", Ui.WARN),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.gap(host, 8));
        row.addView(Ui.statBox(host, String.valueOf(missed), "\u0641\u0627\u062a\u062a", Ui.BAD),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c.addView(row, Ui.wide(host, 16));
        return c;
    }

    /**
     * Low stock and expiry, gathered in one place. It only repeats what the record says, and it
     * shows nothing at all when there is nothing to say.
     */
    private View attentionCard(Db db) {
        final List<Model.Med> meds = db.meds(0);
        final List<Model.Med> hits = new java.util.ArrayList<Model.Med>();
        final List<String> lines = new java.util.ArrayList<String>();
        final List<Integer> colors = new java.util.ArrayList<Integer>();
        for (Model.Med m : meds) {
            if (m.active != 1) continue;
            String unit = m.unit.length() == 0 ? "\u0642\u0631\u0635" : m.unit;
            boolean low = Stock.low(host, m);
            long days = -999;
            if (m.expiry.length() >= 10) {
                long ms = Sched.parse(m.expiry);
                if (ms > 0) days = Math.round((ms - Sched.parse(Sched.today())) / (24.0 * 3600 * 1000));
            }
            boolean expiring = days > -999 && days <= 30;
            if (!low && !expiring) continue;
            String line;
            int color;
            if (low) {
                line = m.inventoryLeft <= 0
                        ? "\u062e\u0644\u0635 \u0645\u0646 \u0627\u0644\u0645\u062e\u0632\u0646"
                        : "\u0642\u0631\u0628 \u064a\u062e\u0644\u0635\u060c \u0641\u0627\u0636\u0644 " + Ui.qty(m.inventoryLeft) + " " + unit;
                color = Ui.WARN;
            } else if (days < 0) {
                line = "\u0627\u0646\u062a\u0647\u062a \u0635\u0644\u0627\u062d\u064a\u062a\u0647 \u0641\u064a " + Sched.prettyDay(m.expiry);
                color = Ui.BAD;
            } else {
                line = "\u064a\u0646\u062a\u0647\u064a " + Sched.prettyDay(m.expiry) + " \u00b7 \u0641\u0627\u0636\u0644 "
                        + Stock.daysText((int) days);
                color = Ui.WARN;
            }
            hits.add(m);
            lines.add(line);
            colors.add(Integer.valueOf(color));
        }
        if (hits.isEmpty()) return null;

        LinearLayout c = Ui.card(host);
        c.addView(Ui.cardHead(host, "\u0645\u062d\u062a\u0627\u062c \u0627\u0646\u062a\u0628\u0627\u0647", null));
        int shown = Math.min(hits.size(), 4);
        for (int i = 0; i < shown; i++) {
            final Model.Med m = hits.get(i);
            LinearLayout r = new LinearLayout(host);
            r.setOrientation(VERTICAL);
            r.setPadding(0, Ui.dp(host, 8), 0, 0);
            TextView nm = Ui.text(host, m.name, 14.5f, Ui.TEXT, true);
            nm.setSingleLine(true);
            nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
            r.addView(nm);
            r.addView(Ui.text(host, lines.get(i), 12.5f, colors.get(i).intValue(), false), Ui.wide(host, 8));
            Ui.press(r);
            r.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    host.openMed(m);
                }
            });
            c.addView(r);
        }
        if (hits.size() > shown) {
            c.addView(Ui.cap(host, "\u0648\u0643\u0645\u0627\u0646 " + (hits.size() - shown)
                    + " \u0641\u064a \u0627\u0644\u0645\u062e\u0632\u0646."), Ui.wide(host, 8));
        }
        return c;
    }

    private View emptyState() {
        LinearLayout c = Ui.card(host);
        c.setPadding(Ui.dp(host, 16), Ui.dp(host, 24), Ui.dp(host, 16), Ui.dp(host, 24));
        c.addView(Ui.h2(host, "\u0645\u0641\u064a\u0634 \u062c\u0631\u0639\u0627\u062a \u0627\u0644\u0646\u0647\u0627\u0631\u062f\u0647"));
        c.addView(Ui.cap(host, "\u0636\u064a\u0641 \u0623\u0648\u0644 \u062f\u0648\u0627 \u0648\u0645\u0648\u0627\u0639\u064a\u062f\u0647\u060c \u0648\u062f\u0648\u0627\u064a\u0627 \u0647\u064a\u0641\u0643\u0631\u0643 \u0628\u0643\u0644 \u062c\u0631\u0639\u0629 \u0648\u064a\u062d\u0633\u0628 \u0627\u0644\u0631\u0635\u064a\u062f."),
                Ui.wide(host, 8));
        TextView add = Ui.button(host, "\u0625\u0636\u0627\u0641\u0629 \u062f\u0648\u0627");
        add.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                host.openMeds();
                new MedForm(host, null, new Runnable() {
                    @Override
                    public void run() {
                        host.refreshAll();
                    }
                }).show();
            }
        });
        c.addView(add, Ui.wide(host, 16));
        return c;
    }

    private void mark(Model.Dose d, int status) {
        changeStatus(host, d, status);
    }

    /** Any dose can be moved to any status from its chip, and the change is undoable. */
    static void chooseStatus(final MainActivity host, final Model.Dose d) {
        final String[] labels = new String[]{"أخذته", "فاتتني", "اتخطتها", "رجّعها للانتظار"};
        new android.app.AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle(d.medName + "  ·  " + Sched.pretty(d.at))
                .setItems(labels, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface di, int which) {
                        int st = which == 0 ? 1 : which == 1 ? 2 : which == 2 ? 3 : 0;
                        changeStatus(host, d, st);
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    static void changeStatus(final MainActivity host, final Model.Dose d, final int status) {
        final Db db = Db.get(host);
        final int prev = d.status;
        final String prevTaken = d.takenAt;
        // One place moves the dose and the stock together: taken takes a unit, leaving taken
        // gives it back, and a dose that never took one can never give one back.
        long changed = db.moveDose(d.id, status);
        if (changed > 0) {
            Model.Med m = db.med(changed);
            if (m != null && m.inventoryLeft <= m.threshold) Notify.stock(host, m);
        }
        Notify.cancelDose(host, d.id);
        host.refreshAll();
        if (status == 0) rearm(host, d.id);
        host.showUndo(d.medName + " → " + statusLabel(status), new Runnable() {
            @Override
            public void run() {
                db.moveDose(d.id, prev);
                // Only the original stamp is put back; the stock already moved with the status.
                db.restoreDose(d.id, prev, prevTaken);
                host.refreshAll();
                if (prev == 0) rearm(host, d.id);
            }
        });
    }

    /** Bring a dose's reminder back when it goes to pending again, so undo restores all three. */
    static void rearm(MainActivity host, long doseId) {
        try {
            Model.Dose d = Db.get(host).dose(doseId);
            if (d == null || d.status != 0) return;
            long ms = Sched.parse(d.at);
            long now = System.currentTimeMillis();
            if (ms <= now && ms > now - 2L * 3600L * 1000L) Notify.dose(host, d);
            Alarm.schedule(host);
        } catch (Throwable ignored) {
        }
    }

    static String statusLabel(int status) {
        if (status == 1) return "أخذته";
        if (status == 2) return "فاتتني";
        if (status == 3) return "اتخطتها";
        return "انتظار";
    }

    static String statusText(Model.Dose d) {
        if (d.status == 1) return "\u0623\u062e\u0630\u062a\u0647";
        if (d.status == 2) return "\u0641\u0627\u062a\u062a";
        if (d.status == 3) return "\u0627\u062a\u062e\u0637\u062a";
        if (d.status == 4) return "\u063a\u064a\u0631 \u0645\u062d\u0633\u0648\u0628\u0629";
        return "\u0645\u062a\u0628\u0642\u064a";
    }

    static int statusColor(Model.Dose d) {
        if (d.status == 1) return Ui.ACCENT_INK;
        if (d.status == 2 || d.status == 3) return Ui.BAD;
        if (d.status == 4) return Ui.MUTED;
        return Ui.WARN;
    }

    static int statusBg(Model.Dose d) {
        if (d.status == 1) return Ui.ACCENT_SOFT;
        if (d.status == 2 || d.status == 3) return Ui.BAD_SOFT;
        if (d.status == 4) return Ui.CARD2;
        return Ui.WARN_SOFT;
    }

    /**
     * A course that has just run out. It only says what the record says: the days he set are over,
     * so a renewal is his call, not the app's.
     */
    private View renewalCard(Db db) {
        List<Model.Med> meds = db.meds(0);
        final java.util.List<Model.Med> done = new java.util.ArrayList<Model.Med>();
        for (Model.Med m : meds) {
            if (m.active != 1 || m.endDate.length() < 10) continue;
            long end = Sched.parse(m.endDate);
            if (end <= 0) continue;
            long today = Sched.parse(Sched.today());
            long days = Math.round((today - end) / (24.0 * 3600 * 1000));
            if (days >= 0 && days <= 14) done.add(m);
        }
        if (done.isEmpty()) return null;

        LinearLayout c = Ui.card(host);
        c.addView(Ui.cardHead(host, "\u062e\u0644\u0635\u062a \u0645\u062f\u0629 \u0627\u0644\u0639\u0644\u0627\u062c", null));
        for (int i = 0; i < done.size(); i++) {
            final Model.Med m = done.get(i);
            LinearLayout r = Ui.row(host);
            r.setPadding(0, Ui.dp(host, 16), 0, 0);
            LinearLayout col = new LinearLayout(host);
            col.setOrientation(VERTICAL);
            TextView nm = Ui.text(host, m.name, 14.5f, Ui.TEXT, true);
            nm.setSingleLine(true);
            nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
            col.addView(nm);
            col.addView(Ui.cap(host, "\u0627\u0646\u062a\u0647\u062a \u0641\u064a " + Sched.prettyDay(m.endDate)),
                    Ui.wide(host, 8));
            r.addView(col, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            final Model.Doctor doc = m.doctorId > 0 ? db.doctor(m.doctorId) : null;
            TextView act;
            if (doc != null && doc.phone.length() > 0) {
                act = Ui.outline(host, "\u0643\u0644\u0651\u0645 " + doc.name, Ui.ACCENT_INK);
                act.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        try {
                            host.startActivity(new android.content.Intent(android.content.Intent.ACTION_DIAL,
                                    android.net.Uri.parse("tel:" + doc.phone)));
                        } catch (Throwable t) {
                            host.toast("\u0645\u0634 \u0642\u062f\u0631 \u0623\u0641\u062a\u062d \u0627\u0644\u062a\u0644\u064a\u0641\u0648\u0646");
                        }
                    }
                });
            } else {
                act = Ui.outline(host, "\u062a\u0645\u062f\u064a\u062f", Ui.ACCENT_INK);
                act.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        new MedForm(host, m, new Runnable() {
                            @Override
                            public void run() {
                                host.refreshAll();
                            }
                        }).show();
                    }
                });
            }
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.setMarginStart(Ui.dp(host, 8));
            r.addView(act, clp);
            c.addView(r);
        }
        c.addView(Ui.cap(host, "\u0627\u0644\u0645\u062f\u0629 \u062f\u064a \u0627\u0644\u0644\u064a \u0627\u0646\u062a \u062d\u062f\u062f\u062a\u0647\u0627. \u0644\u0648 \u0627\u0644\u062f\u0643\u062a\u0648\u0631 \u0642\u0627\u0644 \u062a\u0643\u0645\u0644\u060c \u0627\u062e\u062a\u0627\u0631 \u062a\u0645\u062f\u064a\u062f."),
                Ui.wide(host, 16));
        return c;
    }

    /** Entrance stagger for this screen, called on a real navigation. */
    void staggerIn() {
        Ui.stagger(host, list);
    }
}
