package com.eslam.dawaya.plus;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.CompoundButton;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Calendar;
import java.util.List;

public class MoreScreen extends LinearLayout {

    private static final int REQ_CAMERA = 501;
    private static final int REQ_GALLERY = 502;
    private static final int REQ_BACKUP_SAVE = 601;
    private static final int REQ_BACKUP_OPEN = 602;
    private static final int REQ_PDF = 603;
    private static final int REQ_EXPORT = 604;

    private final MainActivity host;
    private final LinearLayout body;
    private Uri pendingCameraUri;
    private String pendingPassword = "";
    private int symptomSeverity = 0;

    public MoreScreen(MainActivity host) {
        super(host);
        this.host = host;
        setOrientation(VERTICAL);
        setBackgroundColor(Ui.BG);
        int side = Ui.dp(host, 16);
        setPadding(side, Ui.dp(host, 16), side, 0);
        addView(Ui.pageTitle(host, "\u0627\u0644\u0645\u0632\u064a\u062f", null), Ui.wideGap(host, 0, 8));

        ScrollView sc = new ScrollView(host);
        sc.setVerticalScrollBarEnabled(false);
        body = new LinearLayout(host);
        body.setOrientation(VERTICAL);
        body.setPadding(0, Ui.dp(host, 16), 0, Ui.dp(host, 96));
        sc.addView(body);
        addView(sc, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    void refresh() {
        body.removeAllViews();
        Db db = Db.get(host);

        // ---- whose cabinet this is
        LinearLayout whoCard = Ui.card(host);
        whoCard.addView(Ui.h2(host, "\u0627\u0644\u0628\u0631\u0648\u0641\u0627\u064a\u0644"));
        whoCard.addView(Ui.cap(host, "\u0643\u0644 \u062d\u0627\u062c\u0629 \u062a\u062d\u062a \u062f\u064a \u0628\u062a\u0627\u0639\u0629 "
                + Profiles.currentName(host) + ". \u0644\u0648 \u0628\u062a\u062f\u064a\u0631 \u062f\u0648\u0627 \u062d\u062f \u062a\u0627\u0646\u064a "
                + "\u0645\u0646 \u0646\u0641\u0633 \u0627\u0644\u0645\u0648\u0628\u0627\u064a\u0644\u060c \u0627\u0639\u0645\u0644 \u0644\u0647 \u0628\u0631\u0648\u0641\u0627\u064a\u0644 \u0644\u0648\u062d\u062f\u0647."),
                Ui.wide(host, 8));
        int[] cnt = db.counts();
        whoCard.addView(Ui.cap(host, "\u0627\u0644\u0645\u0648\u062c\u0648\u062f \u0641\u064a \u0627\u0644\u0645\u0644\u0641: "
                + cnt[0] + " \u062f\u0648\u0627 \u00b7 " + cnt[1] + " \u062c\u0631\u0639\u0629 \u00b7 "
                + cnt[2] + " \u0628\u0631\u0648\u0641\u0627\u064a\u0644"), Ui.wide(host, 8));
        addFullButton(whoCard, "\u062a\u0628\u062f\u064a\u0644 \u0623\u0648 \u0625\u0636\u0627\u0641\u0629 \u0628\u0631\u0648\u0641\u0627\u064a\u0644", new OnClickListener() {
            @Override
            public void onClick(View v) {
                Profiles.open(host, new Runnable() {
                    @Override
                    public void run() {
                        refresh();
                    }
                });
            }
        });
        addFullButton(whoCard, "\u0627\u0628\u0639\u062a \u062c\u0631\u0639\u0627\u062a \u0627\u0644\u0646\u0647\u0627\u0631\u062f\u0629 \u0639\u0644\u0649 \u0648\u0627\u062a\u0633\u0627\u0628", new OnClickListener() {
            @Override
            public void onClick(View v) {
                Profiles.shareToday(host);
            }
        });
        body.addView(whoCard, Ui.wide(host, 24));

        // ---- doctors
        LinearLayout docCard = Ui.card(host);
        docCard.addView(Ui.h2(host, "\u0627\u0644\u062f\u0643\u062a\u0648\u0631"));
        List<Model.Doctor> docs = db.doctors();
        if (docs.isEmpty()) {
            docCard.addView(Ui.cap(host, "\u0636\u064a\u0641 \u062f\u0643\u062a\u0648\u0631\u0643 \u0648\u0645\u064a\u0639\u0627\u062f\u0643 \u0627\u0644\u062c\u0627\u064a \u0639\u0634\u0627\u0646 \u064a\u0641\u0643\u0631\u0643."),
                    Ui.wide(host, 8));
        }
        for (final Model.Doctor doc : docs) {
            StringBuilder sb = new StringBuilder();
            if (doc.specialty.length() > 0) sb.append(doc.specialty);
            if (doc.phone.length() > 0) {
                if (sb.length() > 0) sb.append("  \u00b7  ");
                sb.append(doc.phone);
            }
            if (doc.nextVisit.length() >= 10) {
                if (sb.length() > 0) sb.append("\n");
                sb.append("\u0627\u0644\u0645\u0648\u0639\u062f \u0627\u0644\u062c\u0627\u064a ").append(Sched.prettyDay(doc.nextVisit));
            }
            item(docCard, doc.name, sb.toString(), "\u062a\u0639\u062f\u064a\u0644", Ui.ACCENT_INK,
                    new OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            doctorForm(doc);
                        }
                    });
        }
        addFullButton(docCard, "رسالة للدكتور", new OnClickListener() {
            @Override
            public void onClick(View v) {
                new DoctorMsg(host).show();
            }
        });
        item(docCard, "الاستشارات", "الرسائل اللي حفظتها للدكتور، الأحدث الأول", "فتح", Ui.ACCENT_INK,
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        new Consults(host).show();
                    }
                });
        addFullButton(docCard, "+ \u0625\u0636\u0627\u0641\u0629 \u062f\u0643\u062a\u0648\u0631", new OnClickListener() {
            @Override
            public void onClick(View v) {
                doctorForm(null);
            }
        });
        body.addView(docCard, Ui.wide(host, 24));

        // ---- prescription photos
        LinearLayout photoCard = Ui.card(host);
        photoCard.addView(Ui.h2(host, "\u0635\u0648\u0631 \u0627\u0644\u0631\u0648\u0634\u062a\u0629 \u0648\u0627\u0644\u062a\u062d\u0627\u0644\u064a\u0644"));
        List<Model.Photo> photos = db.photos();
        if (photos.isEmpty()) {
            photoCard.addView(Ui.cap(host, "\u0635\u0648\u0631 \u0627\u0644\u0631\u0648\u0634\u062a\u0629 \u0623\u0648 \u0627\u0644\u062a\u062d\u0627\u0644\u064a\u0644 \u0648\u0627\u062d\u0641\u0638\u0647\u0627 \u0647\u0646\u0627."),
                    Ui.wide(host, 8));
        }
        for (final Model.Photo p : photos) {
            photoCard.addView(Ui.hairline(host, 16, 0));
            LinearLayout r = Ui.row(host);
            r.setPadding(0, Ui.dp(host, 16), 0, 0);
            ImageView iv = new ImageView(host);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundColor(Ui.CARD2);
            iv.setImageBitmap(thumb(p.path));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.dp(host, 56), Ui.dp(host, 56));
            ilp.setMarginEnd(Ui.dp(host, 16));
            r.addView(iv, ilp);
            LinearLayout col = new LinearLayout(host);
            col.setOrientation(VERTICAL);
            col.addView(Ui.text(host, p.label.length() > 0 ? p.label : "\u0635\u0648\u0631\u0629", 14, Ui.TEXT, true));
            col.addView(Ui.cap(host, p.at));
            r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView del = Ui.outline(host, "\u062d\u0630\u0641", Ui.BAD);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.setMarginStart(Ui.dp(host, 16));
            r.addView(del, dlp);
            del.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    Db.get(host).deletePhoto(p);
                    refresh();
                }
            });
            photoCard.addView(r);
        }
        addFullButton(photoCard, "+ \u0625\u0636\u0627\u0641\u0629 \u0635\u0648\u0631\u0629", new OnClickListener() {
            @Override
            public void onClick(View v) {
                photoSource();
            }
        });
        body.addView(photoCard, Ui.wide(host, 24));

        // ---- symptoms
        LinearLayout symCard = Ui.card(host);
        symCard.addView(Ui.h2(host, "\u0645\u0644\u0627\u062d\u0637\u0627\u062a \u0627\u0644\u0623\u0639\u0631\u0627\u0636"));
        final EditText in = new EditText(host);
        in.setHint("\u0627\u0643\u062a\u0628 \u0639\u0631\u0636 \u0623\u0648 \u0645\u0644\u0627\u062d\u0638\u0629");
        in.setHintTextColor(Ui.MUTED);
        in.setTextColor(Ui.TEXT);
        in.setTextSize(14);
        in.setBackground(Ui.bg(Ui.FIELD, 12, host));
        in.setPadding(Ui.dp(host, 16), Ui.dp(host, 8), Ui.dp(host, 16), Ui.dp(host, 8));
        Ui.fieldAlign(in);
        symCard.addView(in, Ui.wide(host, 16));

        // How bad it was, from 1 to 5. Nothing is inferred: an unrated note stays unrated.
        symCard.addView(Ui.label(host, "\u0627\u0644\u0634\u062f\u0629 (\u0627\u062e\u062a\u064a\u0627\u0631\u064a)"), Ui.wide(host, 8));
        LinearLayout sevRow = Ui.row(host);
        final TextView[] sev = new TextView[5];
        for (int i = 0; i < 5; i++) {
            final int v = i + 1;
            sev[i] = Ui.text(host, String.valueOf(v), 13, Ui.MUTED, true);
            sev[i].setGravity(Gravity.CENTER);
            sev[i].setMinWidth(Ui.dp(host, 40));
            sev[i].setPadding(Ui.dp(host, 8), Ui.dp(host, 8), Ui.dp(host, 8), Ui.dp(host, 8));
            sev[i].setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View view) {
                    symptomSeverity = symptomSeverity == v ? 0 : v;
                    paintSeverity(sev, symptomSeverity);
                }
            });
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) slp.setMarginStart(Ui.dp(host, 8));
            sevRow.addView(sev[i], slp);
        }
        symCard.addView(sevRow, Ui.wide(host, 8));
        paintSeverity(sev, symptomSeverity);

        addFullButton(symCard, "\u0625\u0636\u0627\u0641\u0629 \u0645\u0644\u0627\u062d\u0638\u0629", new OnClickListener() {
            @Override
            public void onClick(View v) {
                String s = in.getText().toString().trim();
                if (s.length() == 0) return;
                Db.get(host).addSymptom(s, symptomSeverity);
                in.setText("");
                symptomSeverity = 0;
                refresh();
            }
        });
        for (final Model.Symptom s : db.symptoms(20)) {
            symCard.addView(Ui.hairline(host, 16, 0));
            LinearLayout r = Ui.row(host);
            r.setPadding(0, Ui.dp(host, 16), 0, 0);
            LinearLayout col = new LinearLayout(host);
            col.setOrientation(VERTICAL);
            col.addView(Ui.text(host, s.text + (s.severity > 0 ? "  \u00b7  " + s.severity + "/5" : ""),
                    13.5f, Ui.TEXT, false));
            col.addView(Ui.cap(host, s.at));
            r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView del = Ui.outline(host, "\u062d\u0630\u0641", Ui.BAD);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.setMarginStart(Ui.dp(host, 16));
            r.addView(del, dlp);
            del.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    Db.get(host).deleteSymptom(s.id);
                    refresh();
                }
            });
            symCard.addView(r);
        }
        List<Model.Symptom> rated = db.symptoms(60);
        boolean anyRated = false;
        for (Model.Symptom s : rated) if (s.severity > 0) anyRated = true;
        if (anyRated) {
            symCard.addView(Ui.hairline(host, 16, 0));
            symCard.addView(Ui.label(host, "\u0627\u0644\u0634\u062f\u0629 \u0639\u0644\u0649 \u0645\u062f\u0627\u0631 \u0627\u0644\u0623\u064a\u0627\u0645"), Ui.wide(host, 16));
            symCard.addView(severityChart(rated), Ui.wide(host, 8));
        }
        body.addView(symCard, Ui.wide(host, 24));

        // ---- report
        LinearLayout rep = Ui.card(host);
        rep.addView(Ui.h2(host, "\u062a\u0642\u0631\u064a\u0631 \u0644\u0644\u062f\u0643\u062a\u0648\u0631"));
        rep.addView(Ui.cap(host, "\u0645\u0644\u062e\u0635 \u0628\u0627\u0644\u0627\u0644\u062a\u0632\u0627\u0645 \u0648\u0627\u0644\u062c\u0631\u0639\u0627\u062a \u0627\u0644\u0644\u064a \u0641\u0627\u062a\u062a \u0648\u0627\u0644\u0623\u0639\u0631\u0627\u0636\u060c \u062a\u0628\u0639\u062a\u0647 \u0644\u0644\u062f\u0643\u062a\u0648\u0631 \u0628\u0646\u0641\u0633\u0643."),
                Ui.wide(host, 8));
        TextView share = Ui.button(host, "\u0625\u0646\u0634\u0627\u0621 \u0648\u0645\u0634\u0627\u0631\u0643\u0629 \u0627\u0644\u062a\u0642\u0631\u064a\u0631");
        share.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                shareReport();
            }
        });
        rep.addView(share, Ui.wide(host, 16));
        TextView pdf = Ui.outline(host, "\u062d\u0641\u0638 \u0627\u0644\u062a\u0642\u0631\u064a\u0631 PDF", Ui.ACCENT_INK);
        pdf.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                savePdf();
            }
        });
        rep.addView(pdf, Ui.wide(host, 8));
        body.addView(rep, Ui.wide(host, 24));

        // ---- what the medicines cost, for the wallet app
        LinearLayout money = Ui.card(host);
        money.addView(Ui.h2(host, "مصروفات الأدوية"));
        money.addView(Ui.cap(host, "ملف فيه الأدوية اللي بتاخدها والرصيد وسعر العلبة، وكل شراء بتاريخه وسعره. "
                + "بيتحفظ على الموبايل من منتقي الملفات، ومش بيتبعت لأي مكان."), Ui.wide(host, 8));
        TextView exp = Ui.button(host, "تصدير مصروفات");
        exp.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                saveExport();
            }
        });
        money.addView(exp, Ui.wide(host, 16));
        body.addView(money, Ui.wide(host, 24));

        // ---- how the last weeks went, without scoring him
        body.addView(achievementsCard(db), Ui.wide(host, 24));

        // ---- shopping list for the pharmacy
        body.addView(shoppingCard(db), Ui.wide(host, 24));

        // ---- travel
        body.addView(travelCard(db), Ui.wide(host, 24));

        // ---- emergency
        body.addView(emergencyCard(db), Ui.wide(host, 24));

        // ---- settings
        LinearLayout set = Ui.card(host);
        set.addView(Ui.h2(host, "\u0627\u0644\u0625\u0639\u062f\u0627\u062f\u0627\u062a"));

        set.addView(Ui.hairline(host, 16, 0));
        TextView themeLabel = Ui.text(host, "\u0634\u0643\u0644 \u0627\u0644\u062a\u0637\u0628\u064a\u0642", 14, Ui.TEXT, true);
        themeLabel.setPadding(0, Ui.dp(host, 16), 0, 0);
        set.addView(themeLabel);
        LinearLayout themeRow = Ui.row(host);
        final int[] modes = new int[]{Theme.SYSTEM, Theme.LIGHT, Theme.DARK};
        final int cur = Theme.mode(host);
        for (int i = 0; i < modes.length; i++) {
            final int m = modes[i];
            boolean on = m == cur;
            TextView chip = Ui.text(host, Theme.name(host, m), 12.5f,
                    on ? Ui.ON_ACCENT : Ui.TEXT, true);
            chip.setGravity(Gravity.CENTER);
            chip.setBackground(Ui.bg(on ? Ui.ACCENT : Ui.CARD2, 12, host));
            chip.setPadding(Ui.dp(host, 8), Ui.dp(host, 8), Ui.dp(host, 8), Ui.dp(host, 8));
            chip.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (Theme.mode(host) == m) return;
                    Theme.set(host, m);
                    host.applyTheme();
                }
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) clp.setMarginStart(Ui.dp(host, 8));
            themeRow.addView(chip, clp);
        }
        set.addView(themeRow, Ui.wide(host, 8));

        set.addView(Ui.hairline(host, 16, 0));
        LinearLayout lockRow = Ui.row(host);
        lockRow.setPadding(0, Ui.dp(host, 16), 0, 0);
        LinearLayout lockCol = new LinearLayout(host);
        lockCol.setOrientation(VERTICAL);
        lockCol.addView(Ui.text(host, "قفل التطبيق", 14, Ui.TEXT, true));
        lockCol.addView(Ui.cap(host, Lock.describe(host)));
        lockRow.addView(lockCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final LinearLayout relockRow = Ui.row(host);
        relockRow.setPadding(0, Ui.dp(host, 8), 0, 0);
        final int[] relockModes = new int[]{Lock.RELOCK_SCREEN_OFF, Lock.RELOCK_EVERY,
                Lock.RELOCK_1MIN, Lock.RELOCK_5MIN};
        final TextView[] relockChips = new TextView[relockModes.length];
        for (int i = 0; i < relockModes.length; i++) {
            final int mode = relockModes[i];
            TextView chip = Ui.pill(host, Lock.relockLabel(mode), Ui.CARD2, Ui.TEXT, 12);
            chip.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    Lock.setRelock(host, mode);
                    paintRelock(relockChips, relockModes, host);
                    host.toast("هيقفل " + Lock.relockLabel(mode));
                }
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) rlp.setMarginStart(Ui.dp(host, 8));
            relockChips[i] = chip;
            relockRow.addView(chip, rlp);
        }
        paintRelock(relockChips, relockModes, host);

        Switch sw = new Switch(host);
        sw.setChecked(Lock.enabled(host));
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                if (checked && !Lock.canProtect(host)) {
                    b.setChecked(false);
                    host.toast("سجّل قفل شاشة أو بصمة على الموبايل الأول");
                    return;
                }
                Lock.set(host, checked);
                relockRow.setVisibility(checked ? View.VISIBLE : View.GONE);
                host.toast(checked
                        ? "القفل اتفعل · هيقفل " + Lock.relockLabel(Lock.relock(host))
                        : "القفل اتقفل");
            }
        });
        lockRow.addView(sw);
        set.addView(lockRow);
        relockRow.setVisibility(Lock.enabled(host) ? View.VISIBLE : View.GONE);
        set.addView(relockRow);

        set.addView(Ui.hairline(host, 16, 0));
        TextView resched = Ui.outline(host, "\u0625\u0639\u0627\u062f\u0629 \u062c\u062f\u0648\u0644\u0629 \u0627\u0644\u062a\u0646\u0628\u064a\u0647\u0627\u062a", Ui.ACCENT_INK);
        resched.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Sched.ensureAll(host);
                Alarm.schedule(host);
                Alarm.checkDue(host);
                host.toast("\u0627\u062a\u0623\u062c\u062f\u0644\u062a");
            }
        });
        set.addView(resched, Ui.wide(host, 16));

        set.addView(Ui.hairline(host, 16, 0));
        set.addView(Ui.text(host, "نسخة احتياطية", 14, Ui.TEXT, true));
        TextView backupState = Ui.cap(host, Backup.dueText(host)
                + (Backup.due(host) ? " · محتاج تعمل نسخة" : ""));
        if (Backup.due(host)) backupState.setTextColor(Ui.WARN);
        set.addView(backupState, Ui.wide(host, 8));
        set.addView(Ui.cap(host, "ملف واحد متشفّر بكلمة سر انت تختارها، فيه الأدوية والمواعيد والسجل والدكاترة والأعراض وصور الروشتة. "
                + "لو ضيّعت كلمة السر، الملف مش هيتفتح."), Ui.wide(host, 8));

        LinearLayout backupRow = Ui.row(host);
        backupRow.setPadding(0, Ui.dp(host, 8), 0, 0);
        TextView makeBackup = Ui.buttonSmall(host, "إنشاء نسخة");
        makeBackup.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                askPassword(true);
            }
        });
        backupRow.addView(makeBackup, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView restore = Ui.outline(host, "استرجاع من ملف", Ui.ACCENT_INK);
        restore.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                askPassword(false);
            }
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rlp.setMarginStart(Ui.dp(host, 8));
        backupRow.addView(restore, rlp);
        set.addView(backupRow, Ui.wide(host, 8));

        TextView ver = Ui.cap(host, "\u062f\u0648\u0627\u064a\u0627 " + versionName() + "  \u00b7  \u0627\u0644\u0628\u064a\u0627\u0646\u0627\u062a \u0645\u062d\u0641\u0648\u0637\u0629 \u0639\u0644\u0649 \u0627\u0644\u0645\u0648\u0628\u0627\u064a\u0644 \u0628\u0633");
        ver.setPadding(0, Ui.dp(host, 16), 0, 0);
        set.addView(ver);
        body.addView(set, Ui.wide(host, 24));

        // ---- which icon the launcher shows
        LinearLayout iconCard = Ui.card(host);
        iconCard.addView(Ui.h2(host, "أيقونة التطبيق"));
        iconCard.addView(Ui.cap(host, "اختار الشكل اللي يعجبك. التطبيق هيتقفل ويفتح تاني عشان "
                + "اللانشر ياخد باله، وبعض اللانشرات بتاخد ثانية."), Ui.wide(host, 8));
        final int chosen = IconPick.current(host);
        LinearLayout iconRow = Ui.row(host);
        for (int i = 0; i < IconPick.ALIASES.length; i++) {
            final int idx = i;
            LinearLayout cell = new LinearLayout(host);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding(Ui.dp(host, 8), Ui.dp(host, 8), Ui.dp(host, 8), Ui.dp(host, 8));
            cell.setBackground(idx == chosen
                    ? Ui.stroke(Ui.CARD, 16, Ui.ACCENT, 2, host)
                    : Ui.bg(Ui.CARD, 16, host));
            ImageView iv = new ImageView(host);
            iv.setImageResource(IconPick.PREVIEW[i]);
            cell.addView(iv, new LinearLayout.LayoutParams(Ui.dp(host, 56), Ui.dp(host, 56)));
            TextView nm = Ui.cap(host, IconPick.NAMES[i]);
            nm.setGravity(Gravity.CENTER);
            nm.setTextColor(idx == chosen ? Ui.ACCENT_INK : Ui.MUTED);
            cell.addView(nm, Ui.wide(host, 8));
            Ui.press(cell);
            cell.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (idx == IconPick.current(host)) return;
                    IconPick.choose(host, idx);
                }
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) clp.setMarginStart(Ui.dp(host, 8));
            iconRow.addView(cell, clp);
        }
        iconCard.addView(iconRow, Ui.wide(host, 16));
        body.addView(iconCard, Ui.wide(host, 24));

        body.addView(widgetStyleCard(), Ui.wide(host, 24));
        body.addView(prayerCard(), Ui.wide(host, 24));
    }

    /** «شكل الويدجت»: colour, shape and where the weekday name sits, all on one screen. */
    private View widgetStyleCard() {
        LinearLayout c = Ui.card(host);
        c.addView(Ui.h2(host, "شكل الويدجت"));
        c.addView(Ui.cap(host, "لون الكارت، وشكل كارت المواقيت، ومكان اسم اليوم. "
                + "التغيير بيبان على الويدجتس اللي على الشاشة الرئيسية على طول."), Ui.wide(host, 8));
        LinearLayout previewRow = Ui.row(host);
        previewRow.addView(new PrayerCard(host), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c.addView(previewRow, Ui.wide(host, 12));
        addFullButton(c, "افتح شكل الويدجت", new OnClickListener() {
            @Override
            public void onClick(View v) {
                WidgetStyle.open(host);
            }
        });
        return c;
    }

    /** Prayer times: the method, the Asr rule, and the place they are worked out for. */
    private View prayerCard() {
        LinearLayout c = Ui.card(host);
        c.addView(Ui.h2(host, "مواقيت الصلاة"));
        c.addView(Ui.cap(host, "بتتحسب على الموبايل من غير إنترنت. المواقيت الحالية: "
                + Prayer.placeName(host) + " · " + Prayer.METHOD_NAMES[Prayer.method(host)]),
                Ui.wide(host, 8));

        c.addView(Ui.hairline(host, 16, 0));
        c.addView(Ui.text(host, "طريقة الحساب", 14, Ui.TEXT, true), Ui.wide(host, 16));
        c.addView(methodRow(), Ui.wide(host, 8));

        c.addView(Ui.hairline(host, 16, 0));
        c.addView(Ui.text(host, "العصر", 14, Ui.TEXT, true), Ui.wide(host, 16));
        c.addView(asrRow(), Ui.wide(host, 8));

        c.addView(Ui.hairline(host, 16, 0));
        item(c, "المكان", Prayer.placeName(host)
                + (Prayer.useLocation(host) ? " · بيتحسب من موقع الموبايل" : ""), "اختار", Ui.ACCENT_INK,
                new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pickCity();
                    }
                });
        Switch loc = new Switch(host);
        loc.setText("استخدم موقع الموبايل");
        loc.setTextSize(13.5f);
        loc.setTextColor(Ui.TEXT);
        loc.setChecked(Prayer.useLocation(host));
        loc.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton b, boolean checked) {
                Prayer.setUseLocation(host, checked);
                PrayerWidget.refresh(host);
                refresh();
                host.toast(checked ? "هيتحسب من موقعك لو الإذن متاح" : "هيتحسب من المدينة المختارة");
            }
        });
        c.addView(loc, Ui.wide(host, 8));
        return c;
    }

    private View methodRow() {
        final String[] names = Prayer.METHOD_NAMES;
        LinearLayout col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        final TextView[] chips = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            TextView t = Ui.pill(host, names[i], Ui.CARD2, Ui.TEXT, 12);
            t.setSingleLine(false);
            t.setMaxLines(2);
            t.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    Prayer.setMethod(host, idx);
                    PrayerWidget.refresh(host);
                    paintChips(chips, idx);
                    refresh();
                }
            });
            chips[i] = t;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.topMargin = Ui.dp(host, 8);
            col.addView(t, lp);
        }
        paintChips(chips, Prayer.method(host));
        return col;
    }

    private View asrRow() {
        LinearLayout row = Ui.row(host);
        final TextView[] chips = new TextView[2];
        for (int i = 0; i < 2; i++) {
            final int idx = i;
            TextView t = Ui.pill(host, Prayer.ASR_NAMES[i], Ui.CARD2, Ui.TEXT, 12);
            t.setSingleLine(false);
            t.setMaxLines(2);
            t.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    Prayer.setAsr(host, idx);
                    PrayerWidget.refresh(host);
                    paintChips(chips, idx);
                    refresh();
                }
            });
            chips[i] = t;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.setMarginStart(Ui.dp(host, 8));
            row.addView(t, lp);
        }
        paintChips(chips, Prayer.asr(host));
        return row;
    }

    private void paintChips(TextView[] chips, int on) {
        for (int i = 0; i < chips.length; i++) {
            boolean sel = i == on;
            chips[i].setBackground(Ui.bg(sel ? Ui.ACCENT : Ui.CARD2, 12, host));
            chips[i].setTextColor(sel ? Ui.ON_ACCENT : Ui.TEXT);
        }
    }

    private void pickCity() {
        final String[] names = Prayer.CITY_NAMES;
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle("المكان")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dlg, int which) {
                        Prayer.setCity(host, which);
                        Prayer.setUseLocation(host, false);
                        PrayerWidget.refresh(host);
                        refresh();
                    }
                })
                .show();
    }

    private String versionName() {
        try {
            return host.getPackageManager().getPackageInfo(host.getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "";
        }
    }

    /** One list row: text on the start side, a proper outline button on the end side. */
    private void item(LinearLayout parent, String title, String sub, String action, int actionColor,
                      OnClickListener onClick) {
        parent.addView(Ui.hairline(host, 16, 0));
        LinearLayout r = Ui.row(host);
        r.setPadding(0, Ui.dp(host, 16), 0, 0);
        LinearLayout col = new LinearLayout(host);
        col.setOrientation(VERTICAL);
        col.addView(Ui.text(host, title, 14, Ui.TEXT, true));
        if (sub != null && sub.length() > 0) {
            TextView s = Ui.cap(host, sub);
            s.setPadding(0, Ui.dp(host, 8), 0, 0);
            col.addView(s);
        }
        r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (action != null) {
            TextView b = Ui.outline(host, action, actionColor);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.setMarginStart(Ui.dp(host, 16));
            r.addView(b, blp);
            b.setOnClickListener(onClick);
        }
        parent.addView(r);
    }

    /** Full-width button placed under the rows, so nothing sticks to the text next to it. */
    private void addFullButton(LinearLayout parent, String label, OnClickListener onClick) {
        TextView b = Ui.outline(host, label, Ui.ACCENT_INK);
        // A wide label (or a bigger font size on his phone) does not fit on one line: let it
        // take a second line instead of being squeezed against both edges.
        b.setSingleLine(false);
        b.setMaxLines(2);
        b.setOnClickListener(onClick);
        parent.addView(b, Ui.wide(host, 8));
    }

    // ---------- doctor form ----------
    private void doctorForm(final Model.Doctor existing) {
        final Dialog d = new Dialog(host);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(host);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.CARD);
        int p = Ui.dp(host, 16);
        Ui.rtl(root);
        root.setPadding(p, p, p, p);
        root.addView(Ui.text(host, existing == null ? "\u062f\u0643\u062a\u0648\u0631 \u062c\u062f\u064a\u062f" : "\u062a\u0639\u062f\u064a\u0644 \u0627\u0644\u062f\u0643\u062a\u0648\u0631",
                20, Ui.TEXT, true));

        final EditText nm = simpleField(root, "\u0627\u0644\u0627\u0633\u0645", existing == null ? "" : existing.name);
        final EditText sp = simpleField(root, "\u0627\u0644\u062a\u062e\u0635\u0635", existing == null ? "" : existing.specialty);
        final EditText ph = simpleField(root, "\u0631\u0642\u0645 \u0627\u0644\u062a\u0644\u064a\u0641\u0648\u0646", existing == null ? "" : existing.phone);
        final String[] last = new String[]{existing == null ? "" : existing.lastVisit};
        final String[] next = new String[]{existing == null ? "" : existing.nextVisit};

        final TextView lastBtn = Ui.outline(host,
                last[0].length() >= 10 ? Sched.prettyDay(last[0]) : "\u0627\u062e\u062a\u0627\u0631 \u0622\u062e\u0631 \u0632\u064a\u0627\u0631\u0629",
                Ui.ACCENT_INK);
        lastBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                pickDate(last[0], new DateSink() {
                    @Override
                    public void set(String iso) {
                        last[0] = iso;
                        lastBtn.setText(Sched.prettyDay(iso));
                    }
                });
            }
        });
        root.addView(lastBtn, Ui.wide(host, 16));

        final TextView nextBtn = Ui.outline(host,
                next[0].length() >= 10 ? Sched.prettyDay(next[0]) : "\u0627\u062e\u062a\u0627\u0631 \u0627\u0644\u0645\u0648\u0639\u062f \u0627\u0644\u062c\u0627\u064a",
                Ui.ACCENT_INK);
        nextBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                pickDate(next[0], new DateSink() {
                    @Override
                    public void set(String iso) {
                        next[0] = iso;
                        nextBtn.setText(Sched.prettyDay(iso));
                    }
                });
            }
        });
        root.addView(nextBtn, Ui.wide(host, 8));

        LinearLayout btns = Ui.row(host);
        TextView save = Ui.button(host, "\u062d\u0641\u0638");
        save.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Model.Doctor doc = existing == null ? new Model.Doctor() : existing;
                if (nm.getText().toString().trim().length() == 0) {
                    host.toast("\u0627\u0643\u062a\u0628 \u0627\u0633\u0645 \u0627\u0644\u062f\u0643\u062a\u0648\u0631");
                    return;
                }
                doc.name = nm.getText().toString().trim();
                doc.specialty = sp.getText().toString().trim();
                doc.phone = ph.getText().toString().trim();
                doc.lastVisit = last[0];
                doc.nextVisit = next[0];
                Db.get(host).saveDoctor(doc);
                d.dismiss();
                refresh();
                host.toast("\u0627\u062a\u062d\u0641\u0638");
            }
        });
        TextView cancel = Ui.outline(host, "\u0625\u0644\u063a\u0627\u0621", Ui.MUTED);
        cancel.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
            }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        blp.setMarginEnd(Ui.dp(host, 8));
        btns.addView(cancel, blp);
        btns.addView(save, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(btns, Ui.wide(host, 16));

        Ui.rtl(root);
        d.setContentView(root);
        d.show();
        Ui.slideUp(d);
        Window w = d.getWindow();
        if (w != null) w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
    }

    private interface DateSink {
        void set(String iso);
    }

    private void pickDate(String current, final DateSink sink) {
        Calendar c = Calendar.getInstance();
        long ms = Sched.parse(current);
        if (ms > 0) c.setTimeInMillis(ms);
        new DatePickerDialog(host, Ui.dialogTheme(host), new DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(DatePicker v, int y, int m, int day) {
                Calendar cc = Calendar.getInstance();
                cc.set(y, m, day, 9, 0, 0);
                cc.set(Calendar.MILLISECOND, 0);
                sink.set(Sched.day(cc.getTimeInMillis()));
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private static Bitmap thumb(String path) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, o);
            int sample = 1;
            while (o.outWidth / (sample * 2) >= 200) sample *= 2;
            BitmapFactory.Options d = new BitmapFactory.Options();
            d.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, d);
        } catch (Throwable t) {
            return null;
        }
    }

    private EditText simpleField(LinearLayout parent, String hint, String value) {
        TextView l = Ui.text(host, hint, 12, Ui.MUTED, true);
        l.setPadding(0, Ui.dp(host, 16), 0, Ui.dp(host, 8));
        parent.addView(l);
        EditText e = new EditText(host);
        e.setHint(hint);
        e.setHintTextColor(Ui.MUTED);
        e.setTextColor(Ui.TEXT);
        e.setTextSize(14);
        e.setText(value == null ? "" : value);
        e.setBackground(Ui.bg(Ui.FIELD, 12, host));
        e.setPadding(Ui.dp(host, 16), Ui.dp(host, 8), Ui.dp(host, 16), Ui.dp(host, 8));
        Ui.fieldAlign(e);
        parent.addView(e, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return e;
    }

    // ---------- photos ----------
    private void photoSource() {
        final String[] opts = Build.VERSION.SDK_INT >= 29
                ? new String[]{"\u0643\u0627\u0645\u064a\u0631\u0627", "\u0645\u0646 \u0627\u0644\u0645\u0639\u0631\u0636"}
                : new String[]{"\u0645\u0646 \u0627\u0644\u0645\u0639\u0631\u0636"};
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle("\u0625\u0636\u0627\u0641\u0629 \u0635\u0648\u0631\u0629")
                .setItems(opts, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dlg, int which) {
                        boolean camera = Build.VERSION.SDK_INT >= 29 && which == 0;
                        if (camera) {
                            takePhoto();
                        } else {
                            pickPhoto();
                        }
                    }
                })
                .show();
    }

    private void takePhoto() {
        try {
            android.content.ContentValues v = new android.content.ContentValues();
            v.put(MediaStore.Images.Media.DISPLAY_NAME, "dawaya_" + System.currentTimeMillis() + ".jpg");
            v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            pendingCameraUri = host.getContentResolver()
                    .insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            i.putExtra(MediaStore.EXTRA_OUTPUT, pendingCameraUri);
            host.startActivityForResult(i, REQ_CAMERA);
        } catch (Throwable t) {
            host.toast("\u0645\u0634 \u0642\u062f\u0631 \u064a\u0641\u062a\u062d \u0627\u0644\u0643\u0627\u0645\u064a\u0631\u0627");
        }
    }

    private void pickPhoto() {
        try {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("image/*");
            host.startActivityForResult(i, REQ_GALLERY);
        } catch (Throwable t) {
            host.toast("\u0645\u0634 \u0642\u062f\u0631 \u064a\u0641\u062a\u062d \u0627\u0644\u0645\u0639\u0631\u0636");
        }
    }

    /** The password is asked before the file picker, so the file never exists in the clear. */
    private void askPassword(final boolean save) {
        final EditText in = new EditText(host);
        in.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        in.setHint("كلمة سر النسخة");
        in.setTextDirection(View.TEXT_DIRECTION_RTL);
        int pad = Ui.dp(host, 16);
        in.setPadding(pad, pad, pad, pad);
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle(save ? "كلمة سر النسخة" : "كلمة سر الملف")
                .setMessage(save ? "هتتطلبها تاني وقت الاسترجاع. مفيش طريقة لاسترجاعها لو نسيتها."
                        : "اكتب نفس كلمة السر اللي عملت بيها الملف.")
                .setView(in)
                .setPositiveButton(save ? "كمّل" : "افتح الملف", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        String pw = in.getText().toString();
                        if (pw.length() < 6) {
                            host.toast("كلمة السر لازم 6 حروف على الأقل");
                            return;
                        }
                        pendingPassword = pw;
                        if (save) startSave(); else startOpen();
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void startSave() {
        try {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/octet-stream");
            i.putExtra(Intent.EXTRA_TITLE, "dawaya-backup-" + Sched.today() + ".dwy");
            host.startActivityForResult(i, REQ_BACKUP_SAVE);
        } catch (Throwable t) {
            host.toast("مش لاقي مكان أحفظ فيه");
        }
    }

    private void startOpen() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            host.startActivityForResult(i, REQ_BACKUP_OPEN);
        } catch (Throwable t) {
            host.toast("مش لاقي ملفات أفتحها");
        }
    }

    private byte[] readAll(Uri u) throws Exception {
        InputStream in = host.getContentResolver().openInputStream(u);
        if (in == null) throw new Exception("مش قادر أفتح الملف");
        try {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    private void doSave(Uri target) {
        try {
            String json = Backup.exportJson(host);
            byte[] blob = Backup.seal(json, pendingPassword);
            java.io.OutputStream out = host.getContentResolver().openOutputStream(target);
            if (out == null) throw new Exception("مش قادر أكتب الملف");
            try {
                out.write(blob);
            } finally {
                out.close();
            }
            Backup.markExported(host);
            host.toast("النسخة اتعملت");
            host.refreshAll();
        } catch (Throwable t) {
            host.toast("مش قدرنا نعمل النسخة");
        } finally {
            pendingPassword = "";
        }
    }

    private void doRestore(final Uri source) {
        try {
            byte[] blob = readAll(source);
            final String json = Backup.open(blob, pendingPassword);
            new AlertDialog.Builder(host, Ui.dialogTheme(host))
                    .setTitle("هيتم استبدال كل حاجة")
                    .setMessage("كل الأدوية والمواعيد والسجل اللي على الموبايل هيتشالوا، ويحل مكانهم اللي في الملف. "
                            + "ده ما ينفعش يترجع بعد كده. متأكد؟")
                    .setPositiveButton("استرجع", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface d, int w) {
                            try {
                                int n = Backup.importJson(host, json);
                                Sched.ensureAll(host);
                                Alarm.schedule(host);
                                host.refreshAll();
                                host.toast("اتسترجع · " + n + " جرعة");
                            } catch (Throwable t) {
                                host.toast("الملف مش سليم، ما اتغيّرش حاجة");
                            }
                        }
                    })
                    .setNegativeButton("لأ", null)
                    .show();
        } catch (Throwable t) {
            host.toast("كلمة السر غلط أو الملف مش سليم");
        } finally {
            pendingPassword = "";
        }
    }

    void onResult(int req, int res, Intent data) {
        if (req == REQ_EXPORT) {
            if (res != android.app.Activity.RESULT_OK || data == null || data.getData() == null) return;
            try {
                String body = Export.json(host);
                java.io.OutputStream os = host.getContentResolver().openOutputStream(data.getData());
                os.write(body.getBytes("UTF-8"));
                os.flush();
                os.close();
                host.toast("ملف المصروفات اتحفظ");
            } catch (Throwable t) {
                host.toast("مش قدر يحفظ الملف");
            }
            return;
        }
        if (req == REQ_PDF) {
            if (res != android.app.Activity.RESULT_OK || data == null || data.getData() == null) return;
            try {
                int pages = ReportPdf.write(host, data.getData());
                host.toast("\u0627\u062a\u062d\u0641\u0638 \u0627\u0644\u062a\u0642\u0631\u064a\u0631 \u00b7 " + pages + " \u0635\u0641\u062d\u0629");
            } catch (Throwable t) {
                host.toast("\u0645\u0634 \u0642\u062f\u0631 \u0623\u062d\u0641\u0638 \u0627\u0644\u0645\u0644\u0641");
            }
            return;
        }
        if (req == REQ_BACKUP_SAVE || req == REQ_BACKUP_OPEN) {
            if (res != android.app.Activity.RESULT_OK || data == null || data.getData() == null) {
                pendingPassword = "";
                return;
            }
            if (req == REQ_BACKUP_SAVE) doSave(data.getData()); else doRestore(data.getData());
            return;
        }
        if (req != REQ_CAMERA && req != REQ_GALLERY) return;
        if (res != android.app.Activity.RESULT_OK) return;
        Uri src = req == REQ_CAMERA ? pendingCameraUri : (data == null ? null : data.getData());
        if (src == null) return;
        try {
            File dir = new File(host.getFilesDir(), "photos");
            if (!dir.exists()) dir.mkdirs();
            File out = new File(dir, "rx_" + System.currentTimeMillis() + ".jpg");
            InputStream in = host.getContentResolver().openInputStream(src);
            FileOutputStream os = new FileOutputStream(out);
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            in.close();
            os.close();
            Db.get(host).addPhoto(out.getAbsolutePath(),
                    req == REQ_CAMERA ? "\u0635\u0648\u0631\u0629 \u0645\u0646 \u0627\u0644\u0643\u0627\u0645\u064a\u0631\u0627" : "\u0635\u0648\u0631\u0629 \u0645\u0646 \u0627\u0644\u0645\u0639\u0631\u0636");
            refresh();
            host.toast("\u0627\u062a\u0636\u0627\u0641\u062a");
        } catch (Throwable t) {
            host.toast("\u0645\u0634 \u0642\u062f\u0631 \u064a\u062d\u0641\u0638 \u0627\u0644\u0635\u0648\u0631\u0629");
        }
    }

    private void paintRelock(TextView[] chips, int[] modes, android.content.Context c) {
        int cur = Lock.relock(c);
        for (int i = 0; i < modes.length; i++) {
            boolean on = modes[i] == cur;
            chips[i].setBackground(Ui.bg(on ? Ui.ACCENT : Ui.CARD2, 12, c));
            chips[i].setTextColor(on ? Ui.ON_ACCENT : Ui.TEXT);
        }
    }

    // ---------- report ----------
    private void shareReport() {
        Db db = Db.get(host);
        StringBuilder sb = new StringBuilder();
        sb.append("\u062a\u0642\u0631\u064a\u0631 \u0645\u062a\u0627\u0628\u0639\u0629 \u062f\u0648\u0627\u064a\u0627\n");
        sb.append(Sched.prettyDay(Sched.today())).append("\n\n");
        for (Model.Med m : db.meds(0)) {
            int[] ad = db.adherence(m);
            int total = ad[0] + ad[1];
            int pct = total == 0 ? 0 : ad[0] * 100 / total;
            sb.append("\u2022 ").append(m.name).append(" ").append(m.dose)
                    .append(" \u2014 \u0627\u0644\u0627\u0644\u062a\u0632\u0627\u0645 ").append(pct).append("%")
                    .append("\u060c \u0627\u062a\u0623\u062e\u0630\u062a ").append(ad[0])
                    .append("\u060c \u0641\u0627\u062a\u062a ").append(ad[1])
                    .append("\u060c \u0627\u0644\u0631\u0635\u064a\u062f ").append(Ui.qty(m.inventoryLeft)).append("\n");
        }
        // What he keeps at home and what he took from it when needed.
        List<Model.Med> cabinet = db.meds(1);
        if (!cabinet.isEmpty()) {
            sb.append("\n\u0628\u064a\u062a\u0627\u062e\u062f \u0639\u0646\u062f \u0627\u0644\u0644\u0632\u0648\u0645 (\u0645\u0646 \u063a\u064a\u0631 \u0645\u0648\u0627\u0639\u064a\u062f):\n");
            for (Model.Med m : cabinet) {
                sb.append("\u2022 ").append(m.name);
                if (m.useFor.length() > 0) sb.append(" \u2014 ").append(m.useFor);
                sb.append(" \u2014 ").append(Ui.qty(m.inventoryLeft)).append(" ")
                        .append(m.unit.length() == 0 ? "\u0642\u0631\u0635" : m.unit);
                if (m.asNeeded == 1) sb.append(" \u00b7 \u0639\u0646\u062f \u0627\u0644\u0644\u0632\u0648\u0645");
                sb.append("\n");
            }
        }
        List<Model.Dose> prn = db.prnRecent(20);
        if (!prn.isEmpty()) {
            sb.append("\n\u062c\u0631\u0639\u0627\u062a \u0639\u0646\u062f \u0627\u0644\u0644\u0632\u0648\u0645:\n");
            for (Model.Dose d : prn) sb.append("\u2022 ").append(d.at).append(" ").append(d.medName).append("\n");
        }

        // What the doctor changed, and when: every version after the first, in date order.
        StringBuilder changes = new StringBuilder();
        for (Model.Med m : db.meds(0)) {
            List<Model.Version> vs = db.versions(m.id);
            if (vs.size() < 2) continue;
            changes.append("\n\u2022 \u062a\u063a\u064a\u064a\u0631\u0627\u062a \u062c\u0631\u0639\u0629 ").append(m.name).append(":\n");
            for (int i = 1; i < vs.size(); i++) {
                Model.Version v = vs.get(i);
                changes.append("   - ").append(v.startDay).append(" \u2192 ").append(Sched.versionSummary(v));
                if (v.endDay != null && v.endDay.length() >= 10) {
                    changes.append(" (").append(v.endDay).append(")");
                }
                changes.append("\n");
            }
        }
        if (changes.length() > 0) {
            sb.append("\n\u062a\u063a\u064a\u064a\u0631\u0627\u062a \u0627\u0644\u062c\u0631\u0639\u0629:\n").append(changes);
        }

        List<Model.Symptom> syms = db.symptoms(15);
        if (!syms.isEmpty()) {
            sb.append("\n\u0627\u0644\u0623\u0639\u0631\u0627\u0636:\n");
            for (Model.Symptom s : syms) sb.append("\u2022 ").append(s.at).append(" ").append(s.text).append("\n");
        }
        List<Model.Doctor> docs = db.doctors();
        if (!docs.isEmpty()) {
            sb.append("\n\u0627\u0644\u062f\u0643\u062a\u0648\u0631: ");
            for (Model.Doctor doc : docs) {
                sb.append(doc.name);
                if (doc.specialty.length() > 0) sb.append(" (").append(doc.specialty).append(")");
                if (doc.nextVisit.length() >= 10) sb.append(" \u2014 \u0627\u0644\u0645\u0648\u0639\u062f ").append(doc.nextVisit);
                sb.append(" ");
            }
            sb.append("\n");
        }
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, "\u062a\u0642\u0631\u064a\u0631 \u062f\u0648\u0627\u064a\u0627");
        i.putExtra(Intent.EXTRA_TEXT, sb.toString());
        host.startActivity(Intent.createChooser(i, "\u0627\u0628\u0639\u062a \u0627\u0644\u062a\u0642\u0631\u064a\u0631"));
    }

    // ---------- severity ----------
    private void paintSeverity(TextView[] sev, int v) {
        for (int i = 0; i < sev.length; i++) {
            int level = i + 1;
            boolean on = v == level;
            int color = level <= 2 ? Ui.ACCENT : (level == 3 ? Ui.WARN : Ui.BAD);
            sev[i].setBackground(Ui.bg(on ? color : Ui.CARD2, 12, host));
            sev[i].setTextColor(on ? Ui.ON_ACCENT : Ui.MUTED);
        }
    }

    /** One bar per day, as tall as the worst note that day. Empty days stay empty. */
    private View severityChart(List<Model.Symptom> rated) {
        LinearLayout wrap = new LinearLayout(host);
        wrap.setOrientation(LinearLayout.HORIZONTAL);
        wrap.setGravity(Gravity.BOTTOM);
        wrap.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

        int[] worst = new int[14];
        String[] days = new String[14];
        for (int i = 0; i < 14; i++) {
            days[i] = Sched.day(System.currentTimeMillis() - (13L - i) * 24L * 3600 * 1000);
        }
        for (Model.Symptom s : rated) {
            if (s.severity <= 0 || s.at.length() < 10) continue;
            String d = s.at.substring(0, 10);
            for (int i = 0; i < 14; i++) {
                if (days[i].equals(d) && s.severity > worst[i]) worst[i] = s.severity;
            }
        }
        for (int i = 0; i < 14; i++) {
            LinearLayout col = new LinearLayout(host);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            View bar = new View(host);
            int h = worst[i] == 0 ? Ui.dp(host, 3) : Ui.dp(host, 6 + worst[i] * 11);
            bar.setBackground(Ui.bg(worst[i] == 0 ? Ui.CARD2 : (worst[i] <= 2 ? Ui.ACCENT : (worst[i] == 3 ? Ui.WARN : Ui.BAD)), 6, host));
            col.addView(bar, new LinearLayout.LayoutParams(Ui.dp(host, 10), h));
            TextView d = Ui.text(host, days[i].substring(8), 9, Ui.MUTED, false);
            d.setGravity(Gravity.CENTER);
            col.addView(d);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            clp.setMarginStart(Ui.dp(host, 8));
            wrap.addView(col, clp);
        }
        return wrap;
    }

    // ---------- expenses ----------
    private void saveExport() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, Export.fileName());
        try {
            host.startActivityForResult(i, REQ_EXPORT);
        } catch (Throwable t) {
            host.toast("مفيش تطبيق يحفظ الملف");
        }
    }

    // ---------- pdf ----------
    private void savePdf() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/pdf");
        i.putExtra(Intent.EXTRA_TITLE, "dawaya-" + Sched.today() + ".pdf");
        try {
            host.startActivityForResult(i, REQ_PDF);
        } catch (Throwable t) {
            host.toast("\u0645\u0641\u064a\u0634 \u062a\u0637\u0628\u064a\u0642 \u064a\u062d\u0641\u0638 \u0627\u0644\u0645\u0644\u0641");
        }
    }

    // ---------- achievements ----------
    /** Days in a row where the day's plan was fully recorded as taken. Past days only. */
    private int streak(Db db) {
        String from = Sched.day(System.currentTimeMillis() - 90L * 24 * 3600 * 1000) + " 00:00";
        List<Model.Dose> ds = db.dosesSinceMine(from, 4000);
        java.util.HashMap<String, int[]> byDay = new java.util.HashMap<String, int[]>();
        for (Model.Dose d : ds) {
            if (d.at.length() < 10) continue;
            String day = d.at.substring(0, 10);
            if (day.compareTo(Sched.today()) >= 0) continue;
            int[] c = byDay.get(day);
            if (c == null) {
                c = new int[]{0, 0};
                byDay.put(day, c);
            }
            if (d.status == 1) c[0]++;
            else if (d.status == 2 || d.status == 3) c[1]++;
        }
        int run = 0;
        for (int i = 1; i <= 90; i++) {
            String day = Sched.day(System.currentTimeMillis() - i * 24L * 3600 * 1000);
            int[] c = byDay.get(day);
            if (c == null || c[0] == 0) break;
            if (c[1] > 0) break;
            run++;
        }
        return run;
    }

    private View achievementsCard(Db db) {
        LinearLayout c = Ui.card(host);
        c.addView(Ui.h2(host, "\u0627\u0644\u0627\u0646\u062a\u0638\u0627\u0645"));
        int run = streak(db);
        c.addView(Ui.cap(host, run == 0
                ? "\u0623\u0648\u0644 \u064a\u0648\u0645 \u064a\u062e\u0644\u0635 \u0641\u064a\u0647 \u0627\u0644\u062c\u062f\u0648\u0644 \u0643\u0644\u0647\u060c \u0627\u0644\u0639\u062f \u0647\u064a\u0628\u062f\u0623 \u0645\u0646 \u063a\u062f\u0631\u0647."
                : run + " \u064a\u0648\u0645 \u0648\u0631\u0627 \u0628\u0639\u0636 \u062e\u0644\u0635\u062a \u0641\u064a\u0647\u0645 \u0627\u0644\u062c\u0631\u0639\u0627\u062a \u0643\u0644\u0647\u0627."), Ui.wide(host, 8));
        LinearLayout badges = Ui.row(host);
        int[] goals = new int[]{7, 30};
        for (int i = 0; i < goals.length; i++) {
            boolean done = run >= goals[i];
            TextView b = Ui.text(host, (done ? "\u2713 " : "") + goals[i] + " \u064a\u0648\u0645",
                    12.5f, done ? Ui.ON_ACCENT : Ui.MUTED, true);
            b.setGravity(Gravity.CENTER);
            b.setPadding(Ui.dp(host, 16), Ui.dp(host, 8), Ui.dp(host, 16), Ui.dp(host, 8));
            b.setBackground(Ui.bg(done ? Ui.ACCENT : Ui.CARD2, 12, host));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) blp.setMarginStart(Ui.dp(host, 8));
            badges.addView(b, blp);
        }
        c.addView(badges, Ui.wide(host, 16));
        c.addView(Ui.cap(host, "\u0644\u0648 \u0641\u0627\u062a\u0643 \u064a\u0648\u0645\u060c \u0627\u0644\u0639\u062f \u064a\u0628\u062f\u0623 \u0645\u0646 \u062c\u062f\u064a\u062f. \u0645\u0641\u064a\u0634 \u0639\u0642\u0627\u0628 \u0648\u0644\u0627 \u062e\u0635\u0645 \u062f\u0631\u062c\u0627\u062a."),
                Ui.wide(host, 8));
        return c;
    }

    // ---------- shopping ----------
    private View shoppingCard(Db db) {
        final List<Model.Med> basket = Stock.basket(host);
        LinearLayout c = Ui.card(host);
        c.addView(Ui.h2(host, "\u0642\u0627\u0626\u0645\u0629 \u0627\u0644\u0634\u0631\u0627"));
        if (basket.isEmpty()) {
            c.addView(Ui.cap(host, "\u0643\u0644 \u0627\u0644\u0623\u062f\u0648\u064a\u0629 \u0645\u0639\u0647\u0627 \u0631\u0635\u064a\u062f \u0643\u0641\u0627\u064a\u0629."), Ui.wide(host, 8));
            return c;
        }
        for (Model.Med m : basket) {
            int days = Stock.daysLeftReal(host, m);
            String run = Stock.runOutDay(host, m);
            LinearLayout r = Ui.row(host);
            r.setPadding(0, Ui.dp(host, 8), 0, 0);
            r.addView(Ui.text(host, m.name, 13.5f, Ui.TEXT, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            r.addView(Ui.cap(host, Stock.daysText(days) + (run.length() >= 10 ? " \u00b7 \u062d\u062a\u0649 " + Sched.prettyDay(run) : "")));
            c.addView(r);
        }
        TextView share = Ui.outline(host, "\u0627\u0628\u0639\u062a \u0627\u0644\u0642\u0627\u0626\u0645\u0629 \u0644\u0644\u0635\u064a\u062f\u0644\u064a\u0629", Ui.ACCENT_INK);
        share.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                StringBuilder b = new StringBuilder("\u0645\u062d\u062a\u0627\u062c \u0623\u0634\u062a\u0631\u064a:\n");
                for (Model.Med m : basket) {
                    b.append("\u2022 ").append(m.name);
                    if (m.dose.length() > 0) b.append(" ").append(m.dose);
                    b.append(" \u2014 \u0628\u0627\u0642\u064a ").append(Ui.qty(m.inventoryLeft))
                            .append(" ").append(m.unit.length() == 0 ? "\u0642\u0631\u0635" : m.unit);
                    String run = Stock.runOutDay(host, m);
                    if (run.length() >= 10) b.append("\u060c \u062d\u062a\u0649 ").append(Sched.prettyDay(run));
                    b.append("\n");
                }
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TEXT, b.toString());
                i.setPackage("com.whatsapp");
                try {
                    host.startActivity(i);
                } catch (Throwable t) {
                    Intent any = new Intent(Intent.ACTION_SEND);
                    any.setType("text/plain");
                    any.putExtra(Intent.EXTRA_TEXT, b.toString());
                    host.startActivity(Intent.createChooser(any, "\u0627\u0628\u0639\u062a \u0644\u0645\u064a\u0646\u061f"));
                }
            }
        });
        c.addView(share, Ui.wide(host, 16));
        return c;
    }

    // ---------- travel ----------
    private View travelCard(final Db db) {
        LinearLayout c = Ui.card(host);
        c.addView(Ui.h2(host, "\u0627\u0644\u0633\u0641\u0631"));
        c.addView(Ui.cap(host, "\u0627\u062d\u0633\u0628 \u0643\u0627\u0645 \u0642\u0631\u0635 \u062a\u0627\u062e\u062f \u0645\u0639\u0627\u0643\u060c \u0648\u0627\u0646\u0642\u0644 \u0645\u0648\u0627\u0639\u064a\u062f \u0627\u0644\u0646\u0647\u0627\u0631 \u0644\u0648 \u0627\u0644\u062a\u0648\u0642\u064a\u062a \u0627\u062a\u063a\u064a\u0631."),
                Ui.wide(host, 8));

        final EditText days = new EditText(host);
        days.setHint("\u0639\u062f\u062f \u0627\u0644\u0623\u064a\u0627\u0645");
        days.setHintTextColor(Ui.MUTED);
        days.setTextColor(Ui.TEXT);
        days.setTextSize(14);
        days.setText("7");
        days.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        days.setBackground(Ui.bg(Ui.FIELD, 12, host));
        days.setPadding(Ui.dp(host, 16), Ui.dp(host, 8), Ui.dp(host, 16), Ui.dp(host, 8));
        Ui.fieldAlign(days);
        c.addView(days, Ui.wide(host, 16));

        TextView calc = Ui.outline(host, "\u0627\u062d\u0633\u0628 \u0627\u0644\u0643\u0645\u064a\u0629", Ui.ACCENT_INK);
        calc.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                int n = 0;
                try {
                    n = Integer.parseInt(days.getText().toString().trim());
                } catch (Throwable ignored) {
                }
                if (n <= 0) n = 7;
                showKit(n);
            }
        });
        c.addView(calc, Ui.wide(host, 8));

        TextView shift = Ui.outline(host, "\u0648\u0636\u0639 \u0627\u0644\u0633\u0641\u0631: \u0627\u0646\u0642\u0644 \u0627\u0644\u0645\u0648\u0627\u0639\u064a\u062f", Ui.ACCENT_INK);
        shift.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                travelMode();
            }
        });
        c.addView(shift, Ui.wide(host, 8));
        return c;
    }

    private void showKit(int days) {
        Db db = Db.get(host);
        StringBuilder b = new StringBuilder();
        b.append("\u0643\u0645\u064a\u0629 ").append(days).append(" \u064a\u0648\u0645 \u0645\u0646 ").append(Profiles.currentName(host)).append(":\n");
        List<Model.Med> meds = db.meds(0);
        boolean any = false;
        for (Model.Med m : meds) {
            if (m.active != 1) continue;
            List<Model.Time> times = db.times(m.id);
            double perDay = Stock.dosesPerDay(m, times);
            if (perDay <= 0) continue;
            double per = m.unitsPerDose <= 0 ? 1 : m.unitsPerDose;
            int need = (int) Math.ceil(perDay * days * per);
            b.append("\u2022 ").append(m.name).append(": ").append(need).append(" ")
                    .append(m.unit.length() == 0 ? "\u0642\u0631\u0635" : m.unit)
                    .append(" (\u0645\u0639\u0627\u0643 ").append(Ui.qty(m.inventoryLeft)).append(")\n");
            any = true;
        }
        for (Model.Med m : db.meds(1)) {
            if (m.asNeeded != 1) continue;
            b.append("\u2022 ").append(m.name).append(" (\u0639\u0646\u062f \u0627\u0644\u0644\u0632\u0648\u0645): \u062e\u062f \u0627\u0644\u0639\u0644\u0628\u0629 \u0645\u0639\u0627\u0643\n");
            any = true;
        }
        if (!any) b.append("\u0645\u0641\u064a\u0634 \u0623\u062f\u0648\u064a\u0629 \u0645\u062c\u062f\u0648\u0644\u0629.");
        final String text = b.toString();
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle("\u0634\u0646\u0637\u0629 \u0627\u0644\u0633\u0641\u0631")
                .setMessage(text)
                .setPositiveButton("\u0627\u0628\u0639\u062a\u0647\u0627", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dlg, int w) {
                        Intent i = new Intent(Intent.ACTION_SEND);
                        i.setType("text/plain");
                        i.putExtra(Intent.EXTRA_TEXT, text);
                        host.startActivity(Intent.createChooser(i, "\u0627\u0628\u0639\u062a \u0644\u0645\u064a\u0646\u061f"));
                    }
                })
                .setNegativeButton("\u062a\u0645\u0627\u0645", null)
                .show();
    }

    /** Moves every scheduled medicine's times by a number of hours, as a new version from today. */
    private void travelMode() {
        final String[] opts = new String[]{"-3 \u0633\u0627\u0639\u0629", "-2 \u0633\u0627\u0639\u0629",
                "-1 \u0633\u0627\u0639\u0629", "+1 \u0633\u0627\u0639\u0629", "+2 \u0633\u0627\u0639\u0629",
                "+3 \u0633\u0627\u0639\u0629"};
        final int[] shifts = new int[]{-3, -2, -1, 1, 2, 3};
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle("\u0627\u0646\u0642\u0644 \u0645\u0648\u0627\u0639\u064a\u062f \u0627\u0644\u0646\u0647\u0627\u0631\u062f\u0629 \u0628\u0643\u0627\u0645\u061f")
                .setItems(opts, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dlg, int which) {
                        shiftAll(shifts[which]);
                    }
                })
                .show();
    }

    private void shiftAll(int hours) {
        final Db db = Db.get(host);
        int n = 0;
        for (Model.Med m : db.meds(0)) {
            if (m.active != 1 || db.isPaused(m)) continue;
            List<Model.Time> times = db.times(m.id);
            if (times.isEmpty()) continue;
            List<Model.Time> moved = new java.util.ArrayList<Model.Time>();
            for (Model.Time t : times) {
                Model.Time x = new Model.Time();
                int total = ((t.hour + hours) % 24 + 24) % 24;
                x.hour = total;
                x.minute = t.minute;
                moved.add(x);
            }
            db.applyScheduleChange(m.id, Sched.today(), m.mode, m.everyHours, m.weekdays, m.dose, moved);
            db.deletePendingFrom(m.id, Sched.today());
            Sched.ensureDoses(host, m);
            n++;
        }
        Alarm.schedule(host);
        host.refreshAll();
        host.toast(n == 0 ? "\u0645\u0641\u064a\u0634 \u0623\u062f\u0648\u064a\u0629 \u0645\u062c\u062f\u0648\u0644\u0629"
                : "\u0627\u062a\u0646\u0642\u0644\u062a \u0645\u0648\u0627\u0639\u064a\u062f " + n + " \u062f\u0648\u0627");
        refresh();
    }

    // ---------- emergency ----------
    private View emergencyCard(final Db db) {
        LinearLayout c = Ui.card(host);
        c.addView(Ui.h2(host, "\u0641\u064a \u062d\u0627\u0644\u0629 \u0637\u0627\u0631\u0626\u0629"));
        c.addView(Ui.cap(host, "\u0634\u0627\u0634\u0629 \u0628\u062e\u0637 \u0643\u0628\u064a\u0631 \u0628\u0627\u0644\u0623\u062f\u0648\u064a\u0629 \u0627\u0644\u0644\u064a \u0628\u062a\u0627\u062e\u062f\u0647\u0627 \u062f\u0644\u0648\u0642\u062a\u064a\u060c \u0639\u0634\u0627\u0646 \u0623\u064a \u062d\u062f \u064a\u0634\u0648\u0641\u0647\u0627 \u0628\u0633\u0631\u0639\u0629."),
                Ui.wide(host, 8));
        addFullButton(c, "\u0627\u0641\u062a\u062d \u0634\u0627\u0634\u0629 \u0627\u0644\u0637\u0648\u0627\u0631\u0626", new OnClickListener() {
            @Override
            public void onClick(View v) {
                emergency();
            }
        });
        return c;
    }

    private void emergency() {
        Db db = Db.get(host);
        final Dialog d = new Dialog(host);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(host);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        int p = Ui.dp(host, 16);
        root.setPadding(p, p, p, p);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        root.addView(Ui.h1(host, "\u0623\u062f\u0648\u064a\u0629 " + Profiles.currentName(host)));
        root.addView(Ui.cap(host, "\u062f\u0644\u0648\u0642\u062a\u064a \u00b7 " + Sched.prettyDay(Sched.today())), Ui.wide(host, 8));

        ScrollView sc = new ScrollView(host);
        LinearLayout list = new LinearLayout(host);
        list.setOrientation(LinearLayout.VERTICAL);
        sc.addView(list);
        List<Model.Med> meds = db.meds(0);
        for (Model.Med m : meds) {
            if (m.active != 1) continue;
            LinearLayout card = Ui.card(host);
            card.addView(Ui.text(host, m.name, 22, Ui.TEXT, true));
            String sub = (m.dose.length() > 0 ? m.dose : "");
            String food = Sched.foodText(m.food);
            if (food.length() > 0) sub += (sub.length() > 0 ? " \u00b7 " : "") + food;
            if (m.useFor.length() > 0) sub += (sub.length() > 0 ? " \u00b7 " : "") + m.useFor;
            if (sub.length() > 0) card.addView(Ui.text(host, sub, 15, Ui.MUTED, false), Ui.wide(host, 8));
            list.addView(card, Ui.wide(host, 24));
        }
        if (meds.isEmpty()) {
            list.addView(Ui.cap(host, "\u0645\u0641\u064a\u0634 \u0623\u062f\u0648\u064a\u0629 \u0645\u062c\u062f\u0648\u0644\u0629 \u0645\u062a\u0633\u062c\u0644\u0629."), Ui.wide(host, 24));
        }
        root.addView(sc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView call = Ui.button(host, "\u0627\u062a\u0635\u0644 \u0628\u0627\u0644\u0625\u0633\u0639\u0627\u0641 123");
        call.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    host.startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:123")));
                } catch (Throwable t) {
                    host.toast("\u0645\u0634 \u0642\u062f\u0631 \u0623\u0641\u062a\u062d \u0627\u0644\u062a\u0644\u064a\u0641\u0648\u0646");
                }
            }
        });
        root.addView(call, Ui.wide(host, 16));
        TextView close = Ui.outline(host, "\u0625\u063a\u0644\u0627\u0642", Ui.MUTED);
        close.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
            }
        });
        root.addView(close, Ui.wide(host, 8));

        Ui.rtl(root);
        d.setContentView(root);
        d.show();
        Ui.slideUp(d);
        Window w = d.getWindow();
        if (w != null) w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
    }

    /** Entrance stagger for this screen, called on a real navigation. */
    void staggerIn() {
        Ui.stagger(host, body);
    }
}
