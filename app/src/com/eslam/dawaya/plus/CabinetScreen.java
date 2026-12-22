package com.eslam.dawaya.plus;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * «المخزن»: what he has at home. Same record as a scheduled medicine, only a different use type,
 * so the quantity here is the quantity there.
 */
public class CabinetScreen extends LinearLayout {

    static final int REQ_VOICE = 701;

    private final MainActivity host;
    private final LinearLayout list;
    private EditText search;
    private int sort = 0;          // 0 = name, 1 = lowest quantity, 2 = last used
    private String query = "";
    private TextView[] sortChips;

    public CabinetScreen(MainActivity host) {
        super(host);
        this.host = host;
        setOrientation(VERTICAL);
        setBackgroundColor(Ui.BG);
        int side = Ui.dp(host, 16);
        setPadding(side, Ui.dp(host, 16), side, 0);

        FrameLayout head = new FrameLayout(host);
        head.setMinimumHeight(Ui.dp(host, 54));
        // Nothing shares this row any more, so the title starts on the same line as the cards.
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.START | Gravity.CENTER_VERTICAL);
        head.addView(Ui.pageTitle(host, "المخزن", null), tlp);

        TextView add = Ui.headerAdd(host);
        add.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                new CabinetForm(host, null, new Runnable() {
                    @Override
                    public void run() {
                        host.refreshAll();
                    }
                }).show();
            }
        });
        FrameLayout.LayoutParams alp = new FrameLayout.LayoutParams(
                Ui.dp(host, 48), Ui.dp(host, 48), Gravity.END | Gravity.CENTER_VERTICAL);
        head.addView(add, alp);
        addView(head, Ui.wideGap(host, 0, 8));
        addView(Ui.pageNote(host, "اللي عندك في البيت، والكمية اللي فاضلة"), Ui.wideGap(host, 0, 8));

        search = new EditText(host);
        search.setHint("دوّر على دوا أو استخدام");
        search.setHintTextColor(Ui.MUTED);
        search.setTextColor(Ui.TEXT);
        search.setTextSize(14);
        search.setSingleLine(true);
        search.setBackground(Ui.bg(Ui.FIELD, 12, host));
        Ui.fieldAlign(search);
        int sp = Ui.dp(host, 16);
        search.setPadding(sp, Ui.dp(host, 8), sp, Ui.dp(host, 8));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
                query = s == null ? "" : s.toString().trim();
                fill();
            }

            public void afterTextChanged(Editable s) { }
        });
        LinearLayout searchRow = Ui.row(host);
        searchRow.addView(search, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView mic = Ui.pill(host, "\u0628\u0627\u0644\u0635\u0648\u062a", Ui.CARD2, Ui.TEXT, 12);
        mic.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                listen();
            }
        });
        LinearLayout.LayoutParams miclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        miclp.setMarginStart(Ui.dp(host, 8));
        searchRow.addView(mic, miclp);
        addView(searchRow, Ui.wide(host, 16));

        LinearLayout sorts = Ui.row(host);
        String[] labels = new String[]{"الاسم", "الأقل كمية", "آخر استخدام"};
        sortChips = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView chip = Ui.pill(host, labels[i], Ui.CARD2, Ui.TEXT, 12);
            chip.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    sort = idx;
                    refresh();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.setMarginStart(Ui.dp(host, 8));
            sortChips[i] = chip;
            sorts.addView(chip, lp);
        }
        addView(sorts, Ui.wide(host, 8));

        ScrollView sc = new ScrollView(host);
        sc.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(host);
        list.setOrientation(VERTICAL);
        list.setPadding(0, Ui.dp(host, 16), 0, Ui.dp(host, 96));
        sc.addView(list);
        addView(sc, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    /** Dictation for the search box. If the phone has no speech service, it says so and stops. */
    private void listen() {
        android.content.Intent i = new android.content.Intent(
                android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "ar-EG");
        i.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "\u0642\u0648\u0644 \u0627\u0633\u0645 \u0627\u0644\u062f\u0648\u0627");
        try {
            host.startActivityForResult(i, REQ_VOICE);
        } catch (Throwable t) {
            host.toast("\u0645\u0641\u064a\u0634 \u062a\u0639\u0631\u0641 \u0635\u0648\u062a \u0639\u0644\u0649 \u0627\u0644\u0645\u0648\u0628\u0627\u064a\u0644");
        }
    }

    void onResult(int req, int res, android.content.Intent data) {
        if (req != REQ_VOICE || res != android.app.Activity.RESULT_OK || data == null) return;
        java.util.ArrayList<String> said = data.getStringArrayListExtra(
                android.speech.RecognizerIntent.EXTRA_RESULTS);
        if (said == null || said.isEmpty()) return;
        search.setText(said.get(0));
        search.setSelection(search.getText().length());
    }

    void refresh() {
        if (sortChips != null) {
            for (int i = 0; i < sortChips.length; i++) {
                boolean on = i == sort;
                sortChips[i].setBackground(Ui.bg(on ? Ui.ACCENT : Ui.CARD2, 12, host));
                sortChips[i].setTextColor(on ? Ui.ON_ACCENT : Ui.TEXT);
            }
        }
        fill();
    }

    private void fill() {
        list.removeAllViews();
        Db db = Db.get(host);
        List<Model.Med> items = new ArrayList<Model.Med>();
        for (Model.Med m : db.meds()) {
            if (m.active != 1) continue;
            if (query.length() > 0) {
                String q = query.toLowerCase();
                String hay = (m.name + " " + m.useFor).toLowerCase();
                if (!hay.contains(q)) continue;
            }
            items.add(m);
        }

        if (items.size() > 1) {
            for (int i = 1; i < items.size(); i++) {
                Model.Med key = items.get(i);
                int j = i - 1;
                while (j >= 0 && after(items.get(j), key)) {
                    items.set(j + 1, items.get(j));
                    j--;
                }
                items.set(j + 1, key);
            }
        }

        if (items.isEmpty()) {
            list.addView(emptyState(query.length() > 0));
            return;
        }

        LinearLayout note = Ui.card(host, Ui.CARD2, 14, 16);
        note.addView(Ui.cap(host, "المخزن فيه كل اللي عندك: الأدوية اليومية واللي بتاخدها عند اللزوم. الكمية واحدة في الاتنين، واللي بتاخده من هنا بيتسجل في السجل ومش بيتحسب جرعة فايتة."));
        list.addView(note, Ui.wideGap(host, 0, 24));

        // Medicines whose dose text could not be read as a number: the stock cannot follow the
        // dose until the user confirms it once, so they are named instead of guessed at.
        java.util.List<Model.Med> unclear = db.unclearDoseMeds();
        if (!unclear.isEmpty()) {
            LinearLayout warn = Ui.card(host, Ui.WARN_SOFT, 16, 16);
            warn.addView(Ui.text(host, "محتاجين تأكيد كمية الجرعة", 14, Ui.WARN, true));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < unclear.size(); i++) {
                if (i > 0) sb.append(" \u00b7 ");
                sb.append(unclear.get(i).name);
            }
            warn.addView(Ui.cap(host, sb.toString()
                    + "\nكمية الجرعة مش واضحة من النص، فالمخزن لسه بينقص واحد لكل جرعة. اضغط عشان تأكدها."),
                    Ui.wide(host, 8));
            warn.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    edit(unclear.get(0));
                }
            });
            list.addView(warn, Ui.wideGap(host, 0, 24));
        }

        for (Model.Med m : items) list.addView(card(m), Ui.wideGap(host, 0, 16));
    }

    /** True when a should come after b in the current order. */
    private boolean after(Model.Med a, Model.Med b) {
        if (sort == 1) {
            // «الأقل كمية»: the one about to run out first, so fewer comes first.
            double qa = a.inventoryLeft, qb = b.inventoryLeft;
            if (qa != qb) return qa > qb;
        } else if (sort == 2) {
            // «آخر استخدام»: the one used most recently first. A medicine never taken has an
            // empty stamp, so it sorts to the end instead of jumping to the top.
            String la = Db.get(host).prnLastAt(a.id);
            String lb = Db.get(host).prnLastAt(b.id);
            if (!la.equals(lb)) return la.compareTo(lb) < 0;
        }
        return sortKey(a.name).compareToIgnoreCase(sortKey(b.name)) > 0;
    }

    /** A brand name without the «+» people put in front of it, for an A to Z order. */
    private static String sortKey(String name) {
        String s = name == null ? "" : name.trim();
        while (s.length() > 0 && (s.charAt(0) == '+' || s.charAt(0) == '\uFF0B')) {
            s = s.substring(1).trim();
        }
        return s;
    }

    /** Whole days from today to a yyyy-MM-dd date; negative when it already passed. */
    private static long daysUntil(String day) {
        long ms = Sched.parse(day);
        if (ms <= 0) return 0;
        long today = Sched.parse(Sched.today());
        return Math.round((ms - today) / (24.0 * 3600 * 1000));
    }

    private View card(final Model.Med m) {
        Db db = Db.get(host);
        boolean low = m.inventoryLeft <= m.threshold;
        String unit = m.unit.length() == 0 ? "قرص" : m.unit;

        LinearLayout card = Ui.card(host);
        Ui.press(card);
        card.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                edit(m);
            }
        });

        LinearLayout top = Ui.row(host);
        TextView name = Ui.text(host, m.name, 17, Ui.TEXT, true);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        top.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView qty = Ui.chip(host, Ui.qty(m.inventoryLeft) + " " + unit,
                low ? Ui.WARN_SOFT : Ui.CARD2, low ? Ui.WARN : Ui.TEXT);
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qlp.setMarginStart(Ui.dp(host, 16));
        top.addView(qty, qlp);
        card.addView(top);

        if (m.useFor.length() > 0) {
            TextView use = Ui.text(host, m.useFor, 13.5f, Ui.MUTED, false);
            use.setMaxLines(2);
            use.setEllipsize(android.text.TextUtils.TruncateAt.END);
            card.addView(use, Ui.wide(host, 8));
        }

        LinearLayout flags = Ui.row(host);
        if (m.kind == 0) {
            // A daily medicine lives here too: one record, one stock, two tabs.
            flags.addView(Ui.chip(host, "مجدول", Ui.ACCENT_SOFT, Ui.ACCENT_INK));
        }
        if (m.asNeeded == 1) {
            TextView need = Ui.chip(host, "بيتاخد عند اللزوم", Ui.ACCENT_SOFT, Ui.ACCENT_INK);
            if (flags.getChildCount() > 0) {
                LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                nlp.setMarginStart(Ui.dp(host, 8));
                flags.addView(need, nlp);
            } else {
                flags.addView(need);
            }
        }
        if (m.unitsPerDose > 0 && Math.abs(m.unitsPerDose - 1) > 0.001) {
            TextView per = Ui.chip(host, "الجرعة = " + Ui.qty(m.unitsPerDose), Ui.CARD2, Ui.MUTED);
            per.setMinWidth(0);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp.setMarginStart(Ui.dp(host, 8));
            flags.addView(per, plp);
        }
        if (m.maxPerDay > 0) {
            TextView cap = Ui.chip(host, "حد أقصى " + m.maxPerDay + " في اليوم", Ui.CARD2, Ui.MUTED);
            cap.setMinWidth(0);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.setMarginStart(Ui.dp(host, 8));
            flags.addView(cap, clp);
        }
        if (flags.getChildCount() > 0) card.addView(flags, Ui.wide(host, 8));

        // When it is expected to run out, at the rate he really takes it.
        if (m.kind == 0 && m.active == 1 && m.inventoryLeft > 0) {
            String run = Stock.runOutDay(host, m);
            if (run.length() >= 10) {
                double real = Stock.actualPerDay(host, m);
                card.addView(Ui.cap(host, "\u0647\u064a\u062e\u0644\u0635 \u062a\u0642\u0631\u064a\u0628\u064b\u0627 "
                        + Sched.prettyDay(run)
                        + (real > 0 ? " (\u062d\u0633\u0628 \u0627\u0644\u0644\u064a \u0628\u062a\u0627\u062e\u062f\u0647 \u0641\u0639\u0644\u064b\u0627)" : "")),
                        Ui.wide(host, 8));
            }
        }

        // An expiry he recorded, and a liquid that has been open too long.
        if (m.expiry.length() >= 10) {
            long days = daysUntil(m.expiry);
            boolean soon = days <= 30;
            card.addView(Ui.text(host, days < 0
                            ? "\u0627\u0646\u062a\u0647\u062a \u0635\u0644\u0627\u062d\u064a\u062a\u0647 \u0641\u064a " + Sched.prettyDay(m.expiry)
                            : "\u064a\u0646\u062a\u0647\u064a " + Sched.prettyDay(m.expiry)
                              + (soon ? " \u00b7 \u0641\u0627\u0636\u0644 " + days + " \u064a\u0648\u0645" : ""),
                            12.5f, days < 0 ? Ui.BAD : (soon ? Ui.WARN : Ui.MUTED), soon),
                    Ui.wide(host, 8));
        }
        if (m.openedAt.length() >= 10) {
            long days = daysUntil(m.openedAt);
            long opened = -days;
            card.addView(Ui.cap(host, "\u0627\u062a\u0641\u062a\u062d\u062a \u0645\u0646 " + opened + " \u064a\u0648\u0645"
                    + (opened >= 30 ? " \u00b7 \u0627\u0644\u0634\u0631\u0627\u0628 \u0627\u0644\u0645\u0641\u062a\u0648\u062d \u0645\u0627\u064a\u0646\u0641\u0639\u0634 \u064a\u0642\u0639\u062f \u0623\u0643\u062a\u0631 \u0645\u0646 \u0634\u0647\u0631" : "")),
                    Ui.wide(host, 8));
        }

        if (low) {
            card.addView(Ui.text(host, m.inventoryLeft == 0
                    ? "خلص من المخزن" : "قرب يخلص، فاضل " + Ui.qty(m.inventoryLeft) + " " + unit, 12.5f, Ui.WARN, true),
                    Ui.wide(host, 8));
        }

        String last = db.prnLastAt(m.id);
        if (m.kind == 0) {
            card.addView(Ui.cap(host, Sched.scheduleText(m, db.times(m.id))), Ui.wide(host, 8));
            if (last.length() > 0) {
                card.addView(Ui.cap(host, "آخر مرة عند اللزوم: " + Sched.pretty(last)),
                        Ui.wide(host, 8));
            }
        } else {
            card.addView(Ui.cap(host, last.length() == 0 ? "لسه ما استخدمتوش" : "آخر مرة: " + Sched.pretty(last)),
                    Ui.wide(host, 8));
        }

        LinearLayout actions = Ui.row(host);
        TextView took = Ui.buttonSmall(host, "خدت واحدة");
        took.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                take(m);
            }
        });
        actions.addView(took, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView editBtn = Ui.outline(host, "تعديل", Ui.ACCENT_INK);
        editBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                edit(m);
            }
        });
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        elp.setMarginStart(Ui.dp(host, 8));
        actions.addView(editBtn, elp);
        card.addView(actions, Ui.wide(host, 16));

        TextView restock = Ui.outline(host, "زودت المخزون", Ui.ACCENT_INK);
        restock.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                restockDialog(m);
            }
        });
        card.addView(restock, Ui.wide(host, 8));

        return card;
    }

    /**
     * «زودت المخزون»: he bought a box before the renewal date. The stock goes up by the box, and
     * the day and the price are kept for the expense file. Nothing already recorded changes.
     */
    private void restockDialog(final Model.Med m) {
        final Db db = Db.get(host);
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(host, 16);
        box.setPadding(p, Ui.dp(host, 8), p, 0);
        Ui.rtl(box);
        final android.widget.EditText boxesField = buyField(box, "عدد العلب", "1");
        final android.widget.EditText unitsField = buyField(box, "وحدة في العلبة",
                String.valueOf(Math.max(1, m.packStrips * m.packTabs)));
        final android.widget.EditText priceField = buyField(box, "سعر العلبة (جنيه)",
                m.priceBox > 0 ? Ui.qty(m.priceBox) : "");
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle("زودت المخزون")
                .setView(box)
                .setPositiveButton("زوّد", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        double boxes = Ui.numOf(boxesField.getText().toString().trim());
                        if (boxes <= 0) boxes = 1;
                        double units = Ui.numOf(unitsField.getText().toString().trim());
                        if (units <= 0) units = Math.max(1, m.packStrips * m.packTabs);
                        double price = Ui.numOf(priceField.getText().toString().trim());
                        if (price < 0) price = 0;
                        double add = boxes * units;
                        m.inventoryLeft = m.inventoryLeft + add;
                        m.stockTracked = 1;
                        if (price > 0) m.priceBox = price;
                        db.saveMed(m);
                        db.addPurchase(m.id, m.name, boxes, add, boxes * price);
                        host.toast("الرصيد زاد " + Ui.qty(add) + " · اتسجل شراء");
                        host.refreshAll();
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private android.widget.EditText buyField(LinearLayout parent, String label, String value) {
        TextView l = Ui.label(host, label);
        parent.addView(l, Ui.wide(host, 8));
        android.widget.EditText e = new android.widget.EditText(host);
        e.setText(value == null ? "" : value);
        Ui.fieldStyle(host, e, 48);
        e.setSingleLine(true);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        parent.addView(e, Ui.wide(host, 8));
        return e;
    }

    private void edit(Model.Med m) {
        new CabinetForm(host, m, new Runnable() {
            @Override
            public void run() {
                host.refreshAll();
            }
        }).show();
    }

    /** «خدت واحدة»: one dose out of the shared stock, recorded as taken when needed. */
    private void take(final Model.Med m) {
        final Db db = Db.get(host);
        int today = db.prnCountOn(m.id, Sched.today());
        if (m.maxPerDay > 0 && today >= m.maxPerDay) {
            new AlertDialog.Builder(host, Ui.dialogTheme(host))
                    .setTitle("وصلت للحد الأقصى النهاردة")
                    .setMessage("الحد اللي سجلته " + m.maxPerDay + " في اليوم، وأخدت " + today
                            + ". أسجلها برضه؟")
                    .setPositiveButton("سجّلها", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface d, int w) {
                            doTake(m);
                        }
                    })
                    .setNegativeButton("لأ", null)
                    .show();
            return;
        }
        if (m.minGapMin > 0) {
            java.util.List<Model.Dose> last = db.prnForMed(m.id, 1);
            long lastMs = last.isEmpty() ? 0 : Sched.parse(last.get(0).at);
            long gap = lastMs > 0 ? (System.currentTimeMillis() - lastMs) / 60000L : Long.MAX_VALUE;
            if (gap < m.minGapMin) {
                long left = m.minGapMin - gap;
                new AlertDialog.Builder(host, Ui.dialogTheme(host))
                        .setTitle("بدرى على الجرعة اللي بعدها")
                        .setMessage("آخر مرة " + Sched.pretty(last.get(0).at) + "، والحد الأدنى اللي سجلته "
                                + m.minGapMin + " دقيقة. فاضل " + left + " دقيقة. أسجلها برضه؟")
                        .setPositiveButton("سجّلها", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) {
                                doTake(m);
                            }
                        })
                        .setNegativeButton("لأ", null)
                        .show();
                return;
            }
        }
        doTake(m);
    }

    private void doTake(final Model.Med m) {
        final Db db = Db.get(host);
        final double before = m.inventoryLeft;
        final Model.Dose d = db.addAsNeeded(m.id, 1);
        // A cabinet dose takes the same amount a scheduled dose would: the medicine's own units.
        double per = Math.max(0, m.unitsPerDose);
        double take = Math.min(per, before);
        m.inventoryLeft = Math.max(0, before - take);
        db.saveMed(m);
        db.logBoxEmptyIfNeeded(m, before);
        // Only what really left the stock can ever come back.
        if (d != null && take > 0) db.markStocked(d.id, take);
        if (m.inventoryLeft <= m.threshold) Notify.stock(host, m);
        if (before == 0) host.toast("الرصيد كان خلص، الجرعة اتسجلت");
        host.refreshAll();
        if (d == null) return;
        host.showUndo("خدت واحدة من " + m.name, new Runnable() {
            @Override
            public void run() {
                // Same reversal the log uses, so the two can never credit the unit twice.
                db.removeAsNeeded(d.id);
                host.refreshAll();
            }
        });
    }

    private View emptyState(boolean searched) {
        LinearLayout c = Ui.card(host);
        c.setPadding(Ui.dp(host, 16), Ui.dp(host, 24), Ui.dp(host, 16), Ui.dp(host, 24));
        c.addView(Ui.h2(host, searched ? "مفيش حاجة بالاسم ده" : "المخزن فاضي"));
        c.addView(Ui.cap(host, searched
                ? "جرّب اسم تاني، أو امسح البحث عشان تشوف كل اللي عندك."
                : "سجّل اللي عندك في البيت: اسمه، بيتاخد في إيه، وكام واحد فاضل. ولو دوا عليه ميعاد، هو نفسه بيتحسب هنا."),
                Ui.wide(host, 8));
        if (!searched) {
            TextView add = Ui.button(host, "إضافة للمخزن");
            add.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    new CabinetForm(host, null, new Runnable() {
                        @Override
                        public void run() {
                            host.refreshAll();
                        }
                    }).show();
                }
            });
            c.addView(add, Ui.wide(host, 16));
        }
        return c;
    }

    /** Entrance stagger for this screen, called on a real navigation. */
    void staggerIn() {
        Ui.stagger(host, list);
    }
}
