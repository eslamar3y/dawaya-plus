package com.eslam.dawaya.plus;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** The saved doctor messages, newest first: open one to read it, delete with one confirmation. */
public final class Consults {

    private final MainActivity host;
    private final Dialog d;
    private final LinearLayout list;

    public Consults(MainActivity host) {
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
        TextView title = Ui.h2(host, "الاستشارات");
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginStart(Ui.dp(host, 8));
        head.addView(title, tlp);
        root.addView(head);

        ScrollView sc = new ScrollView(host);
        sc.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(host);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(Ui.dp(host, 16), Ui.dp(host, 8), Ui.dp(host, 16), Ui.dp(host, 24));
        sc.addView(list);
        root.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        fill();

        d.setContentView(root);
        Window win = d.getWindow();
        if (win != null) {
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            win.setBackgroundDrawableResource(android.R.color.transparent);
        }
    }

    public void show() {
        try { d.show(); } catch (Throwable ignored) { }
        Ui.slideUp(d);
    }

    private void fill() {
        list.removeAllViews();
        List<Model.Consultation> all = Db.get(host).consultations();
        if (all.isEmpty()) {
            list.addView(Ui.cap(host, "مفيش رسائل محفوظة لسه. اكتب رسالة للدكتور واحفظها وهتلاقيها هنا."),
                    Ui.wide(host, 16));
            return;
        }
        for (int i = 0; i < all.size(); i++) {
            final Model.Consultation c = all.get(i);
            LinearLayout card = Ui.card(host);
            LinearLayout row = Ui.row(host);
            LinearLayout col = new LinearLayout(host);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(Ui.text(host, Sched.prettyDay(c.at), 14.5f, Ui.TEXT, true));
            String first = c.body == null ? "" : c.body.replace("\n", " ").trim();
            if (first.length() > 90) first = first.substring(0, 90) + "…";
            col.addView(Ui.cap(host, first), Ui.wide(host, 8));
            row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView del = Ui.ghost(host, "حذف", Ui.BAD);
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { confirmDelete(c); }
            });
            row.addView(del);
            card.addView(row);
            Ui.press(card);
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { open(c); }
            });
            list.addView(card, Ui.wide(host, 16));
        }
    }

    private void open(final Model.Consultation c) {
        ScrollView sc = new ScrollView(host);
        TextView tv = Ui.text(host, c.body == null ? "" : c.body, 13.5f, Ui.TEXT, false);
        tv.setTextDirection(TextView.TEXT_DIRECTION_FIRST_STRONG_RTL);
        int p = Ui.dp(host, 16);
        tv.setPadding(p, p, p, p);
        sc.addView(tv);
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle(Sched.prettyDay(c.at))
                .setView(sc)
                .setPositiveButton("نسخ", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dlg, int which) {
                        try {
                            ClipboardManager cm = (ClipboardManager) host.getSystemService(Context.CLIPBOARD_SERVICE);
                            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("رسالة للدكتور", c.body));
                            host.toast("اتنسخت");
                        } catch (Throwable ignored) {
                        }
                    }
                })
                .setNegativeButton("إغلاق", null)
                .show();
    }

    private void confirmDelete(final Model.Consultation c) {
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle("تمسح الاستشارة؟")
                .setMessage("الرسالة اللي محفوظة يوم " + Sched.prettyDay(c.at) + " هتتشال، ومش هينفع ترجعها.")
                .setPositiveButton("امسح", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dlg, int which) {
                        Db.get(host).deleteConsultation(c.id);
                        fill();
                        host.toast("اتمسحت");
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }
}
