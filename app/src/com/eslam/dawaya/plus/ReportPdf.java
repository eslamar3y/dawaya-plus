package com.eslam.dawaya.plus;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * The doctor report as a real PDF.
 *
 * The page is drawn from a laid-out view rather than from text strings, so Arabic comes out
 * shaped and in the right direction: the same layout engine that draws the screen draws the file.
 */
public final class ReportPdf {

    private static final int W = 1000;          // pixels the page is laid out at
    private static final float PAGE_W = 595f;   // A4 in points
    private static final float PAGE_H = 842f;

    private ReportPdf() { }

    /** Lines of the report: a heading, a bullet, or a quiet note. */
    public static final class Line {
        final String text;
        final int kind;   // 0 title, 1 heading, 2 body, 3 note
        Line(String text, int kind) {
            this.text = text;
            this.kind = kind;
        }
    }

    public static List<Line> lines(Context c) {
        Db db = Db.get(c);
        List<Line> out = new ArrayList<Line>();
        String who = Profiles.currentName(c);
        out.add(new Line("تقرير متابعة دوايا", 0));
        out.add(new Line((who.length() > 0 ? who + " · " : "") + Sched.prettyDay(Sched.today()), 3));

        out.add(new Line("الأدوية", 1));
        List<Model.Med> meds = db.meds(0);
        if (meds.isEmpty()) out.add(new Line("مفيش أدوية مجدولة متسجلة.", 3));
        for (Model.Med m : meds) {
            int[] ad = db.adherence(m);
            int total = ad[0] + ad[1];
            int pct = total == 0 ? 0 : ad[0] * 100 / total;
            String line = "• " + m.name + (m.dose.length() > 0 ? " " + m.dose : "")
                    + " — الالتزام " + pct + "%، اتأخذت " + ad[0] + "، فاتت " + ad[1]
                    + "، الرصيد " + Ui.qty(m.inventoryLeft);
            if (m.food != 0) line += " · " + Sched.foodText(m.food);
            out.add(new Line(line, 2));
            if (m.expiry.length() >= 10) out.add(new Line("   ينتهي: " + Sched.prettyDay(m.expiry), 3));
        }

        List<Model.Med> cabinet = db.meds(1);
        if (!cabinet.isEmpty()) {
            out.add(new Line("في المخزن (من غير مواعيد)", 1));
            for (Model.Med m : cabinet) {
                String line = "• " + m.name;
                if (m.useFor.length() > 0) line += " — " + m.useFor;
                line += " — " + Ui.qty(m.inventoryLeft) + " " + (m.unit.length() == 0 ? "قرص" : m.unit);
                if (m.maxPerDay > 0) line += " · أقصى " + m.maxPerDay + " في اليوم";
                out.add(new Line(line, 2));
            }
        }

        List<Model.Symptom> syms = db.symptoms(15);
        if (!syms.isEmpty()) {
            out.add(new Line("الأعراض", 1));
            for (Model.Symptom s : syms) {
                String line = "• " + s.at + " " + s.text;
                if (s.severity > 0) line += " (شدة " + s.severity + "/5)";
                out.add(new Line(line, 2));
            }
        }

        List<Model.Doctor> docs = db.doctors();
        if (!docs.isEmpty()) {
            out.add(new Line("الدكاترة", 1));
            for (Model.Doctor d : docs) {
                String line = "• " + d.name;
                if (d.specialty.length() > 0) line += " (" + d.specialty + ")";
                if (d.nextVisit.length() >= 10) line += " — الموعد " + Sched.prettyDay(d.nextVisit);
                out.add(new Line(line, 2));
            }
        }
        out.add(new Line("الأرقام والجرعات دي مسجلة في التطبيق زي ما هو كتبها، ومش توصية طبية.", 3));
        return out;
    }

    /** Lays the report out at page width and returns the sheet it drew. */
    static Bitmap render(Context c, List<Line> lines) {
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        col.setBackgroundColor(Color.WHITE);
        int pad = 40;
        col.setPadding(pad, pad, pad, pad);

        for (int i = 0; i < lines.size(); i++) {
            Line l = lines.get(i);
            TextView t = new TextView(c);
            t.setText(l.text);
            t.setTextColor(l.kind == 3 ? 0xFF667085 : 0xFF111827);
            t.setTextSize(l.kind == 0 ? 22 : (l.kind == 1 ? 16 : 13.5f));
            t.setTypeface(t.getTypeface(), l.kind == 0 || l.kind == 1
                    ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            t.setGravity(android.view.Gravity.RIGHT);
            t.setLineSpacing(4f, 1f);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = l.kind == 0 ? 0 : (l.kind == 1 ? 22 : 8);
            col.addView(t, lp);
        }

        int wSpec = View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY);
        int hSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        col.measure(wSpec, hSpec);
        int h = Math.max(1, col.getMeasuredHeight());
        col.layout(0, 0, W, h);
        Bitmap bmp = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888);
        col.draw(new Canvas(bmp));
        return bmp;
    }

    /** One PDF page per slice of the sheet, so nothing is cut in half. */
    public static int write(Context c, Uri target) throws Exception {
        Bitmap sheet = render(c, lines(c));
        int sliceH = Math.round(PAGE_H / PAGE_W * W);
        int pages = (sheet.getHeight() + sliceH - 1) / sliceH;
        PdfDocument doc = new PdfDocument();
        int made = 0;
        try {
            for (int p = 0; p < pages; p++) {
                int y = p * sliceH;
                int h = Math.min(sliceH, sheet.getHeight() - y);
                if (h <= 0) break;
                Bitmap part = Bitmap.createBitmap(sheet, 0, y, W, h);
                PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(
                        Math.round(PAGE_W), Math.round(PAGE_H), p + 1).create();
                PdfDocument.Page page = doc.startPage(info);
                page.getCanvas().drawColor(Color.WHITE);
                android.graphics.Paint paint = new android.graphics.Paint(
                        android.graphics.Paint.FILTER_BITMAP_FLAG);
                page.getCanvas().drawBitmap(part, null,
                        new android.graphics.RectF(0, 0, PAGE_W, h * PAGE_W / W), paint);
                doc.finishPage(page);
                part.recycle();
                made++;
            }
            OutputStream out = c.getContentResolver().openOutputStream(target);
            if (out == null) throw new Exception("مش قادر أكتب الملف");
            try {
                doc.writeTo(out);
            } finally {
                out.close();
            }
        } finally {
            doc.close();
            sheet.recycle();
        }
        return made;
    }
}
