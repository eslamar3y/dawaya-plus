package com.eslam.dawaya.plus;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * «رسالة للدكتور»: the message is composed from the app's own data, he edits it, and then he
 * copies or shares it. Nothing is ever sent from here.
 */
public final class DoctorMsg {

    private final MainActivity host;
    private final Dialog d;
    private final EditText generalField, sideField, preview;
    private final TextView[] periodBtns = new TextView[3];
    private final TextView periodNote;
    private int period = 0;          // 0 = since last saved consultation, 1 = last 30 days, 2 = from a date
    private String customFrom = "";

    public DoctorMsg(MainActivity host) {
        this.host = host;
        d = new Dialog(host);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(host);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        Ui.rtl(root);

        LinearLayout head = Ui.row(host);
        head.setPadding(Ui.dp(host, 16), Ui.dp(host, 16), Ui.dp(host, 16), Ui.dp(host, 8));
        TextView close = Ui.text(host, "×", 22, Ui.MUTED, true);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        head.addView(close);
        TextView title = Ui.h2(host, "رسالة للدكتور");
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginStart(Ui.dp(host, 8));
        head.addView(title, tlp);
        root.addView(head);

        ScrollView sc = new ScrollView(host);
        sc.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(host);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(Ui.dp(host, 16), Ui.dp(host, 8), Ui.dp(host, 16), Ui.dp(host, 24));
        sc.addView(body);
        root.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout pCard = Ui.card(host);
        pCard.addView(Ui.label(host, "الفترة"));
        LinearLayout pRow = Ui.row(host);
        String[] names = {"من آخر استشارة", "آخر 30 يوم", "من تاريخ"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView b = Ui.pill(host, names[i], Ui.CARD2, Ui.MUTED, 12.5f);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (idx == 2) { pickFrom(); return; }
                    period = idx; paintPeriod(); rebuild();
                }
            });
            periodBtns[i] = b;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMarginEnd(Ui.dp(host, 8));
            pRow.addView(b, lp);
        }
        pCard.addView(pRow, Ui.wide(host, 8));
        periodNote = Ui.cap(host, "");
        pCard.addView(periodNote, Ui.wide(host, 8));
        body.addView(pCard, Ui.wide(host, 0));

        LinearLayout fCard = Ui.card(host);
        fCard.addView(Ui.h2(host, "اللي تكتبه انت"));
        fCard.addView(Ui.cap(host, "الباقي بيتجهز من بياناتك. دول الحاجتين اللي التطبيق ميعرفهمش."), Ui.wide(host, 8));
        fCard.addView(Ui.label(host, "الحالة العامة"));
        generalField = new EditText(host);
        Ui.fieldStyle(host, generalField, 56);
        generalField.setHint("الحمد لله اتحسنت");
        fCard.addView(generalField, Ui.wide(host, 8));
        fCard.addView(Ui.label(host, "الأعراض الجانبية"));
        sideField = new EditText(host);
        Ui.fieldStyle(host, sideField, 56);
        sideField.setHint("مفيش أعراض جديدة");
        fCard.addView(sideField, Ui.wide(host, 8));
        body.addView(fCard, Ui.wide(host, 8));

        LinearLayout vCard = Ui.card(host);
        vCard.addView(Ui.h2(host, "الرسالة"));
        vCard.addView(Ui.cap(host, "تقدر تعدل فيها قبل ما تبعتها."), Ui.wide(host, 8));
        preview = new EditText(host);
        preview.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        preview.setTextSize(13.5f);
        preview.setTextColor(Ui.TEXT);
        preview.setGravity(Gravity.TOP | Gravity.RIGHT);
        preview.setTextDirection(TextView.TEXT_DIRECTION_FIRST_STRONG_RTL);
        preview.setBackground(Ui.bg(Ui.FIELD, 12, host));
        preview.setPadding(Ui.dp(host, 16), Ui.dp(host, 8), Ui.dp(host, 16), Ui.dp(host, 8));
        preview.setMinLines(14);
        vCard.addView(preview, Ui.wide(host, 8));
        body.addView(vCard, Ui.wide(host, 8));

        LinearLayout actions = Ui.row(host);
        TextView copy = Ui.outline(host, "نسخ", Ui.ACCENT_INK);
        copy.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { copyText(); }
        });
        actions.addView(copy, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView share = Ui.button(host, "مشاركة");
        share.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { shareText(); }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        slp.setMarginStart(Ui.dp(host, 8));
        actions.addView(share, slp);
        body.addView(actions, Ui.wide(host, 16));

        LinearLayout saveRow = Ui.row(host);
        TextView save = Ui.outline(host, "حفظ في الاستشارات", Ui.ACCENT_INK);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { save(); }
        });
        saveRow.addView(save, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView list = Ui.ghost(host, "الاستشارات المحفوظة", Ui.ACCENT_INK);
        list.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { new Consults(host).show(); }
        });
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        llp.setMarginStart(Ui.dp(host, 8));
        saveRow.addView(list, llp);
        body.addView(saveRow, Ui.wide(host, 8));

        TextWatcher w = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { rebuild(); }
        };
        generalField.addTextChangedListener(w);
        sideField.addTextChangedListener(w);

        // Prefilled with what he wrote last time, so he only edits what changed.
        Model.Consultation last = Db.get(host).lastConsultation();
        if (last != null) {
            generalField.setText(last.general);
            sideField.setText(last.side);
        }
        paintPeriod();
        rebuild();

        d.setContentView(root);
        Window win = d.getWindow();
        if (win != null) {
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            win.setBackgroundDrawableResource(android.R.color.transparent);
            win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
    }

    public void show() {
        try { d.show(); } catch (Throwable ignored) { }
        Ui.slideUp(d);
    }

    private void paintPeriod() {
        for (int i = 0; i < periodBtns.length; i++) {
            boolean on = i == period;
            periodBtns[i].setBackground(Ui.bg(on ? Ui.ACCENT : Ui.CARD2, 11, host));
            periodBtns[i].setTextColor(on ? Ui.ON_ACCENT : Ui.MUTED);
        }
        if (periodNote != null) periodNote.setText("من " + Sched.prettyDay(fromDay()) + " لحد النهارده");
    }

    private void pickFrom() {
        Calendar c = Calendar.getInstance();
        DatePickerDialog dlg = new DatePickerDialog(host, Ui.dialogTheme(host), new DatePickerDialog.OnDateSetListener() {
            @Override public void onDateSet(DatePicker v, int y, int mo, int day) {
                Calendar cc = Calendar.getInstance();
                cc.set(y, mo, day, 0, 0, 0);
                cc.set(Calendar.MILLISECOND, 0);
                customFrom = Sched.day(cc.getTimeInMillis());
                period = 2;
                paintPeriod();
                rebuild();
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        dlg.getDatePicker().setMaxDate(System.currentTimeMillis());
        dlg.show();
    }

    private String fromDay() {
        if (period == 1) return Sched.day(System.currentTimeMillis() - 30L * 24 * 3600 * 1000);
        if (period == 2 && customFrom.length() >= 10) return customFrom;
        Model.Consultation last = Db.get(host).lastConsultation();
        if (last != null && last.at.length() >= 10) return last.at;
        return Sched.day(System.currentTimeMillis() - 30L * 24 * 3600 * 1000);
    }

    private void rebuild() {
        if (preview == null) return;
        String text = compose();
        preview.setText(text);
    }

    /** The whole message, in the shape he writes to his doctor. */
    private String compose() {
        Db db = Db.get(host);
        String from = fromDay();
        StringBuilder sb = new StringBuilder();
        sb.append("مساء الخير دكتور،\n\nحبيت أقولك على حالتي باختصار.\n\n");

        sb.append("الأدوية اللي باخدها دلوقتي:\n");
        int n = 0;
        for (Model.Med m : db.meds(0)) {
            if (m.kind != 0) continue;
            if (db.isPaused(m)) continue;
            if (m.endDate != null && m.endDate.length() >= 10 && m.endDate.compareTo(Sched.today()) < 0) continue;
            List<Model.Time> ts = db.times(m.id);
            if (ts.isEmpty()) continue;
            n++;
            StringBuilder line = new StringBuilder();
            line.append(n).append(". ").append(m.name);
            if (m.dose.length() > 0) line.append(" — ").append(m.dose);
            for (int i = 0; i < ts.size(); i++) {
                line.append(i == 0 ? " الساعة " : "، و").append(Sched.h12(ts.get(i).hour, ts.get(i).minute));
            }
            String food = Sched.foodText(m.food);
            if (food.length() > 0) line.append(" ").append(food);
            line.append(" (").append(cadence(m)).append(")");
            if (m.startDate.length() >= 10) line.append(" (من ").append(Sched.dayMonth(m.startDate)).append(")");
            sb.append(line).append("\n");
        }
        if (n == 0) sb.append("مفيش أدوية مجدولة دلوقتي.\n");

        List<String> changes = changes(db, from);
        if (!changes.isEmpty()) {
            sb.append("\nاللي اتغير في الفترة دي:\n");
            for (int i = 0; i < changes.size(); i++) sb.append("• ").append(changes.get(i)).append("\n");
        }

        int[] ad = db.adherenceBetween(from, Sched.today());
        int due = ad[0] + ad[1];
        if (due > 0) {
            sb.append("\nالالتزام: ").append(ad[0]).append(" من ").append(due).append(" جرعة");
            if (ad[1] > 0) sb.append("، وفاتت ").append(ad[1]);
            sb.append(".\n");
        }

        List<Model.Symptom> syms = db.symptomsBetween(from, Sched.today());
        if (!syms.isEmpty()) {
            sb.append("\nملاحظات سجلتها:\n");
            for (int i = 0; i < syms.size(); i++) {
                Model.Symptom s = syms.get(i);
                sb.append("• ").append(Sched.prettyDay(s.at)).append(": ").append(s.text).append("\n");
            }
        }

        String g = generalField == null ? "" : generalField.getText().toString().trim();
        String side = sideField == null ? "" : sideField.getText().toString().trim();
        if (g.length() > 0) sb.append("\nالحالة: ").append(g).append("\n");
        if (side.length() > 0) sb.append("\nالأعراض الجانبية: ").append(side).append("\n");
        sb.append("\nحابب أعرف رأيك في اللي فوق، ولو ينفع نعدل الجرعات.\n");
        return sb.toString();
    }

    /** How often he takes it, in the words he would use: كل يوم / يوم ويوم / كل 3 أيام. */
    private String cadence(Model.Med m) {
        int d = m.everyDays < 1 ? 1 : m.everyDays;
        if (d == 2) return "يوم ويوم";
        if (d == 3) return "كل 3 أيام";
        if (d > 3) return "كل " + d + " يوم";
        if (m.weekdays == 127 || m.weekdays == 0) return "كل يوم";
        return Sched.weekdayNames(m.weekdays);
    }

    /** What changed inside the period, from the schedule versions and the recorded events. */
    private List<String> changes(Db db, String from) {
        List<String> out = new ArrayList<String>();
        for (Model.Med m : db.meds(0)) {
            List<Model.Version> vs = db.versions(m.id);
            for (int i = 0; i < vs.size(); i++) {
                Model.Version v = vs.get(i);
                if (v.startDay == null || v.startDay.length() < 10) continue;
                if (v.startDay.compareTo(from) < 0) continue;
                if (i == 0) {
                    out.add("بدأ دوا " + m.name + " يوم " + Sched.prettyDay(v.startDay));
                } else {
                    out.addAll(diff(m, vs.get(i - 1), v));
                }
            }
        }
        for (Model.Event e : db.events(from)) {
            String name = e.name.length() > 0 ? e.name : "دوا";
            String day = Sched.prettyDay(e.at);
            if ("pause".equals(e.kind)) out.add("وقفت " + name + " يوم " + day);
            else if ("resume".equals(e.kind)) out.add("رجعت " + name + " يوم " + day);
            else if ("stop".equals(e.kind)) out.add("بطلت " + name + " يوم " + day);
            else if ("cadence".equals(e.kind)) out.add(name + ": " + e.note + " يوم " + day);
            else if ("dose".equals(e.kind)) out.add(name + ": " + e.note + " يوم " + day);
            else if ("empty".equals(e.kind)) out.add(name + " خلص يوم " + day);
        }
        return out;
    }

    private List<String> diff(Model.Med m, Model.Version a, Model.Version b) {
        List<String> out = new ArrayList<String>();
        String day = Sched.prettyDay(b.startDay);
        List<Model.Time> ta = a.times == null ? new ArrayList<Model.Time>() : a.times;
        List<Model.Time> tb = b.times == null ? new ArrayList<Model.Time>() : b.times;
        List<Model.Time> added = new ArrayList<Model.Time>();
        List<Model.Time> removed = new ArrayList<Model.Time>();
        for (int i = 0; i < tb.size(); i++) if (!has(ta, tb.get(i))) added.add(tb.get(i));
        for (int i = 0; i < ta.size(); i++) if (!has(tb, ta.get(i))) removed.add(ta.get(i));
        if (added.size() == removed.size() && added.size() > 0) {
            // A time that moved reads as one change, not as an add and a remove on the same day.
            for (int i = 0; i < added.size(); i++) {
                Model.Time gone = removed.get(i);
                Model.Time now = added.get(i);
                out.add("غيرت ميعاد " + m.name + " يوم " + day + " من " + Sched.h12(gone.hour, gone.minute)
                        + " لـ " + Sched.h12(now.hour, now.minute));
            }
        } else {
            for (int i = 0; i < added.size(); i++) {
                Model.Time t = added.get(i);
                out.add("ضفت ميعاد " + Sched.h12(t.hour, t.minute) + " لـ " + m.name + " يوم " + day);
            }
            for (int i = 0; i < removed.size(); i++) {
                Model.Time t = removed.get(i);
                out.add("شلت ميعاد " + Sched.h12(t.hour, t.minute) + " من " + m.name + " يوم " + day);
            }
        }
        String da = a.doseText == null ? "" : a.doseText;
        String dbx = b.doseText == null ? "" : b.doseText;
        if (!da.equals(dbx)) {
            out.add("جرعة " + m.name + " بقت " + (dbx.length() == 0 ? "—" : dbx) + " يوم " + day);
        }
        if (a.mode != b.mode) out.add("جدول " + m.name + " اتغير يوم " + day);
        return out;
    }

    private boolean has(List<Model.Time> list, Model.Time t) {
        for (int i = 0; i < list.size(); i++) {
            Model.Time o = list.get(i);
            if (o.hour == t.hour && o.minute == t.minute) return true;
        }
        return false;
    }

    private void copyText() {
        try {
            ClipboardManager cm = (ClipboardManager) host.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("رسالة للدكتور", preview.getText().toString()));
            host.toast("الرسالة اتنسخت");
        } catch (Throwable ignored) {
        }
    }

    private void shareText() {
        try {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, preview.getText().toString());
            host.startActivity(Intent.createChooser(i, "ابعت الرسالة"));
        } catch (Throwable ignored) {
        }
    }

    private void save() {
        try {
            Model.Consultation c = new Model.Consultation();
            c.at = Sched.today();
            c.general = generalField.getText().toString().trim();
            c.side = sideField.getText().toString().trim();
            c.body = preview.getText().toString();
            Db.get(host).saveConsultation(c);
            host.toast("اتحفظت في الاستشارات");
            paintPeriod();
        } catch (Throwable ignored) {
        }
    }
}
