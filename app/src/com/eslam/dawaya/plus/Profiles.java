package com.eslam.dawaya.plus;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * More than one person on the same phone. Every medicine, doctor, note and photo belongs to one
 * profile, the screens show one profile at a time, and the reminders still fire for all of them.
 */
public final class Profiles {

    private Profiles() { }

    public static String currentName(android.content.Context c) {
        Db db = Db.get(c);
        Model.Profile p = db.profile(db.currentProfile());
        return p == null ? "" : p.name;
    }

    /** The switcher: one line per profile, the current one tagged, and the actions in one row. */
    public static void open(final MainActivity host, final Runnable after) {
        final Db db = Db.get(host);
        final List<Model.Profile> list = db.profiles();
        final android.app.Dialog d = new android.app.Dialog(host);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(host);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        Ui.rtl(root);
        int p = Ui.dp(host, 16);
        // A full-screen sheet has to keep clear of the system navigation bar, or the action row
        // at the bottom sits under it.
        root.setPadding(p, Ui.dp(host, 20), p, Ui.dp(host, 16) + Ui.navBar(host));

        root.addView(Ui.h1(host, "البروفايلات"));
        root.addView(Ui.cap(host, "كل واحد على الجهاز بيدير أدويته لوحده"), Ui.wide(host, 8));

        android.widget.ScrollView sc = new android.widget.ScrollView(host);
        LinearLayout rows = new LinearLayout(host);
        rows.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < list.size(); i++) {
            final Model.Profile pr = list.get(i);
            boolean current = pr.id == db.currentProfile();
            LinearLayout card = Ui.card(host);
            Ui.press(card);
            LinearLayout top = Ui.row(host);
            TextView nm = Ui.text(host, pr.name, 16, Ui.TEXT, true);
            nm.setMaxLines(1);
            nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
            top.addView(nm, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (current) {
                TextView tag = Ui.chip(host, "الحالي", Ui.ACCENT_SOFT, Ui.ACCENT_INK);
                tag.setMinWidth(0);
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                tlp.setMarginStart(Ui.dp(host, 8));
                top.addView(tag, tlp);
            }
            card.addView(top);
            int n = db.profileRows(pr.id);
            card.addView(Ui.cap(host, n == 0 ? "مفيش حاجة متسجلة" : n + " عنصر"), Ui.wide(host, 4));
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    db.setCurrentProfile(pr.id);
                    d.dismiss();
                    host.refreshAll();
                    if (after != null) after.run();
                }
            });
            rows.addView(card, Ui.wideGap(host, 0, 8));
        }
        sc.addView(rows);
        root.addView(sc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout btns = Ui.row(host);
        TextView add = Ui.button(host, "بروفايل جديد");
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
                askName(host, null, after);
            }
        });
        btns.addView(add, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f));

        TextView rename = Ui.outline(host, "تسمية", Ui.ACCENT_INK);
        rename.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Model.Profile cur = db.profile(db.currentProfile());
                d.dismiss();
                if (cur != null) askName(host, cur, after);
            }
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rlp.setMarginStart(Ui.dp(host, 8));
        btns.addView(rename, rlp);

        // Deleting is the one action here that cannot be undone, so it is red and set apart.
        TextView del = Ui.outline(host, "حذف الحالي", Ui.BAD);
        del.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
                confirmDelete(host, after);
            }
        });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1.1f);
        dlp.setMarginStart(Ui.dp(host, 8));
        btns.addView(del, dlp);
        root.addView(btns, Ui.wide(host, 16));

        d.setContentView(root);
        try {
            d.getWindow().setLayout(android.view.WindowManager.LayoutParams.MATCH_PARENT,
                    android.view.WindowManager.LayoutParams.MATCH_PARENT);
        } catch (Throwable ignored) {
        }
        d.show();
    }

    private static void askName(final MainActivity host, final Model.Profile editing, final Runnable after) {
        final Db db = Db.get(host);
        final EditText e = new EditText(host);
        e.setHint("الاسم (مثلًا: ماما)");
        e.setTextColor(Ui.TEXT);
        e.setHintTextColor(Ui.MUTED);
        e.setText(editing == null ? "" : editing.name);
        e.setBackground(Ui.bg(Ui.FIELD, 12, host));
        Ui.fieldAlign(e);
        e.setPadding(Ui.dp(host, 16), Ui.dp(host, 8), Ui.dp(host, 16), Ui.dp(host, 8));
        LinearLayout wrap = new LinearLayout(host);
        wrap.setPadding(Ui.dp(host, 16), Ui.dp(host, 8), Ui.dp(host, 16), 0);
        wrap.addView(e, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle(editing == null ? "بروفايل جديد" : "اسم البروفايل")
                .setView(wrap)
                .setPositiveButton("حفظ", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dlg, int which) {
                        String n = e.getText().toString().trim();
                        if (n.length() == 0) {
                            host.toast("اكتب اسم");
                            return;
                        }
                        if (editing == null) {
                            long id = db.addProfile(n);
                            if (id > 0) db.setCurrentProfile(id);
                        } else {
                            db.renameProfile(editing.id, n);
                        }
                        host.refreshAll();
                        if (after != null) after.run();
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private static void confirmDelete(final MainActivity host, final Runnable after) {
        final Db db = Db.get(host);
        final Model.Profile p = db.profile(db.currentProfile());
        if (p == null) return;
        if (p.id == 1) {
            host.toast("البروفايل الأول مش بيتحذف");
            return;
        }
        int rows = db.profileRows(p.id);
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle("حذف " + p.name + "؟")
                .setMessage("هيتحذف معاه " + rows + " عنصر: الأدوية والجرعات والدكاترة والملاحظات والصور."
                        + "\nمش ممكن نرجّعهم بعد كده.")
                .setPositiveButton("احذف", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dlg, int which) {
                        boolean ok = db.deleteProfile(p.id);
                        host.toast(ok ? "اتحذف" : "مش هينفع نحذف البروفايل الوحيد");
                        host.refreshAll();
                        if (after != null) after.run();
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    /**
     * Today's list in words, ready to send to whoever is looking after him. It only says what is
     * recorded in the app; nothing is added or interpreted.
     */
    public static String todayText(android.content.Context c) {
        Db db = Db.get(c);
        String who = currentName(c);
        StringBuilder b = new StringBuilder();
        b.append(who.length() > 0 ? who : "أنا").append(" · ").append(Sched.prettyDay(Sched.today())).append("\n");
        java.util.List<Model.Dose> doses = db.dosesOn(Sched.today());
        if (doses.isEmpty()) {
            b.append("مفيش جرعات متسجلة النهاردة.");
            return b.toString();
        }
        int taken = 0, missed = 0, pending = 0;
        for (Model.Dose d : doses) {
            if (d.status == 1) taken++;
            else if (d.status == 2 || d.status == 3) missed++;
            else pending++;
        }
        b.append("اتأخذت: ").append(taken).append(" · متبقي: ").append(pending)
                .append(" · فاتت: ").append(missed).append("\n\n");
        for (Model.Dose d : doses) {
            String mark = d.status == 1 ? "✅" : (d.status == 2 || d.status == 3 ? "❌" : "⏳");
            b.append(mark).append(" ").append(d.medName);
            if (d.medDose.length() > 0) b.append(" — ").append(d.medDose);
            b.append(" · ").append(Sched.h12(hourOf(d.at), minOf(d.at)));
            String food = Sched.foodText(d.food);
            if (food.length() > 0) b.append(" · ").append(food);
            b.append("\n");
        }
        return b.toString();
    }

    private static int hourOf(String at) {
        try {
            return Integer.parseInt(at.substring(11, 13));
        } catch (Throwable t) {
            return 0;
        }
    }

    private static int minOf(String at) {
        try {
            return Integer.parseInt(at.substring(14, 16));
        } catch (Throwable t) {
            return 0;
        }
    }

    /** Straight into WhatsApp when it is installed, otherwise whatever he picks. */
    public static void shareToday(MainActivity host) {
        String text = todayText(host);
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, text);
        send.setPackage("com.whatsapp");
        try {
            host.startActivity(send);
        } catch (Throwable t) {
            Intent any = new Intent(Intent.ACTION_SEND);
            any.setType("text/plain");
            any.putExtra(Intent.EXTRA_TEXT, text);
            host.startActivity(Intent.createChooser(any, "ابعت لمين؟"));
        }
    }
}
