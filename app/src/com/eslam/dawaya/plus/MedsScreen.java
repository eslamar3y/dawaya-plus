package com.eslam.dawaya.plus;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MedsScreen extends LinearLayout {

    private final MainActivity host;
    private final LinearLayout list;
    private final EditText searchInput;
    private final LinearLayout filterBar;
    private String query = "";
    private int filterMode = 0; // 0=all, 1=scheduled, 2=prn, 3=low, 4=paused

    private static final String[] FILTER_LABELS = new String[]{
            "الكل", "مجدول", "عند اللزوم", "قرب يخلص", "متوقف"
    };

    public MedsScreen(MainActivity host) {
        super(host);
        this.host = host;
        setOrientation(VERTICAL);
        setBackgroundColor(Ui.BG);
        int side = Ui.dp(host, 16);
        setPadding(side, Ui.dp(host, 16), side, 0);

        FrameLayout head = new FrameLayout(host);
        head.setMinimumHeight(Ui.dp(host, 54));
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.START | Gravity.CENTER_VERTICAL);
        head.addView(Ui.pageTitle(host, "الأدوية", null), tlp);

        TextView add = Ui.headerAdd(host);
        add.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                new MedForm(host, null, new Runnable() {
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
        addView(Ui.pageNote(host, "كل دوا بجرعاته ورصيده ومواعيده"), Ui.wideGap(host, 0, 10));

        // Instant search box
        searchInput = new EditText(host);
        searchInput.setHint("ابحث عن دوا بالاسم أو الاستخدام...");
        Ui.fieldStyle(host, searchInput, 46);
        searchInput.setSingleLine(true);
        searchInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override
            public void afterTextChanged(android.text.Editable s) {
                query = s == null ? "" : s.toString().trim().toLowerCase(java.util.Locale.ROOT);
                refresh();
            }
        });
        LinearLayout.LayoutParams srchLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 46));
        srchLp.bottomMargin = Ui.dp(host, 10);
        addView(searchInput, srchLp);

        // Horizontal filter chips
        android.widget.HorizontalScrollView hsv = new android.widget.HorizontalScrollView(host);
        hsv.setHorizontalScrollBarEnabled(false);
        filterBar = new LinearLayout(host);
        filterBar.setOrientation(HORIZONTAL);
        hsv.addView(filterBar);
        addView(hsv, Ui.wideGap(host, 0, 8));
        rebuildFilters();

        ScrollView sc = new ScrollView(host);
        sc.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(host);
        list.setOrientation(VERTICAL);
        list.setPadding(0, Ui.dp(host, 12), 0, Ui.dp(host, 96));
        sc.addView(list);
        addView(sc, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private void rebuildFilters() {
        filterBar.removeAllViews();
        for (int i = 0; i < FILTER_LABELS.length; i++) {
            final int idx = i;
            boolean on = (filterMode == idx);
            TextView chip = Ui.chip(host, FILTER_LABELS[i],
                    on ? Ui.ACCENT : Ui.CARD2,
                    on ? Ui.ON_ACCENT : Ui.MUTED);
            chip.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    filterMode = idx;
                    rebuildFilters();
                    refresh();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.setMarginStart(Ui.dp(host, 8));
            filterBar.addView(chip, lp);
        }
    }

    void refresh() {
        list.removeAllViews();
        Db db = Db.get(host);
        List<Model.Med> meds = db.meds(0);
        if (meds.isEmpty()) {
            list.addView(emptyState());
            return;
        }

        String now = Sched.stamp(System.currentTimeMillis());
        Map<Long, String> nextAt = new HashMap<Long, String>();
        for (Model.Dose d : db.dosesSince(now, 400)) {
            if (d.status != 0) continue;
            if (d.at.compareTo(now) < 0) continue;
            String cur = nextAt.get(d.medId);
            if (cur == null || d.at.compareTo(cur) < 0) nextAt.put(d.medId, d.at);
        }

        int shownCount = 0;
        for (final Model.Med m : meds) {
            List<Model.Time> times = db.times(m.id);
            boolean paused = db.isPaused(m);
            int days = Stock.daysLeft(m, times);
            boolean low = days >= 0 && days <= m.threshold;

            if (query.length() > 0) {
                String hay = ((m.name == null ? "" : m.name) + " "
                        + (m.useFor == null ? "" : m.useFor) + " "
                        + (m.dose == null ? "" : m.dose)).toLowerCase(java.util.Locale.ROOT);
                if (!hay.contains(query)) continue;
            }
            if (filterMode == 1 && (m.kind != 0 || paused)) continue;
            if (filterMode == 2 && m.kind == 0) continue;
            if (filterMode == 3 && !low) continue;
            if (filterMode == 4 && !paused) continue;
            shownCount++;

            String floor = db.trackFloor(m);
            int[] ad = db.adherence(m, floor);
            int total = ad[0] + ad[1];
            int pct = total == 0 ? 0 : (ad[0] * 100 / total);
            String next = nextAt.get(m.id);

            final String unit = m.unit.length() == 0 ? "قرص" : m.unit;
            LinearLayout card = Ui.card(host);
            Ui.press(card);
            card.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    // The card itself travels: it is the thing that becomes the page.
                    host.openMed(m, card);
                }
            });

            LinearLayout top = Ui.row(host);
            TextView nameView = Ui.text(host, m.name, 17, Ui.TEXT, true);
            nameView.setMaxLines(2);
            nameView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            top.addView(nameView,
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (total > 0) {
                TextView pctChip = Ui.chip(host, pct + "%", pct >= 80 ? Ui.ACCENT_SOFT : Ui.WARN_SOFT,
                        pct >= 80 ? Ui.ACCENT_INK : Ui.WARN);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                clp.setMarginStart(Ui.dp(host, 16));
                top.addView(pctChip, clp);
            }
            card.addView(top);

            // One line of tags, and each tag's colour is the meaning: green is running to plan,
            // amber is going to stop, red is a problem he has to act on.
            LinearLayout tagRow = Ui.row(host);
            if (paused) {
                tagRow.addView(tag(m.pausedUntil.startsWith("9999") ? "متوقف" : "متوقف لحد " + Sched.prettyDay(m.pausedUntil),
                        Ui.CARD2, Ui.MUTED));
            } else if (m.stopWhenEmpty == 1 && m.stockTracked == 1 && m.inventoryLeft <= 0) {
                // Ended because the box finished, not because he paused it.
                tagRow.addView(tag("خلص الدوا — وقف لوحده", Ui.WARN_SOFT, Ui.WARN));
            } else if (m.kind != 0) {
                // No schedule, so it is not «مجدول»: say which of the two it is.
                tagRow.addView(tag(m.kind == 2 ? "مرة واحدة" : "عند اللزوم", Ui.CARD2, Ui.MUTED));
            } else {
                tagRow.addView(tag("مجدول", Ui.ACCENT_SOFT, Ui.ACCENT_INK));
                if (m.stopWhenEmpty == 1 && m.stockTracked == 1 && m.inventoryLeft > 0) {
                    // He chose to end the course with the box: show it before it happens.
                    tagRow.addView(tag("هيتوقف لما الكمية تخلص", Ui.WARN_SOFT, Ui.WARN));
                }
            }
            if (low) tagRow.addView(tag("قرب يخلص", Ui.BAD_SOFT, Ui.BAD));
            card.addView(tagRow, Ui.wide(host, 8));

            LinearLayout subRow = Ui.row(host);
            if (m.dose.length() > 0) {
                subRow.addView(Ui.text(host, m.dose, 13, Ui.MUTED, false));
                TextView dot = Ui.text(host, "·", 13, Ui.MUTED, false);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                dlp.setMarginStart(Ui.dp(host, 8));
                dlp.setMarginEnd(Ui.dp(host, 8));
                subRow.addView(dot, dlp);
            }
            subRow.addView(Ui.text(host, Sched.scheduleText(m, times), 13, Ui.MUTED, false));
            card.addView(subRow, Ui.wide(host, 8));

            // What the medicine is for, under its name, so a list of Latin names still reads.
            if (m.useFor != null && m.useFor.length() > 0) {
                TextView use = Ui.text(host, m.useFor, 12.5f, Ui.MUTED, false);
                use.setMaxLines(1);
                use.setEllipsize(android.text.TextUtils.TruncateAt.END);
                card.addView(use, Ui.wide(host, 4));
            }

            // Where the schedule last changed, so he can see the medicine is not what it was.
            List<Model.Version> versions = db.versions(m.id);
            Model.Version open = null;
            for (Model.Version v : versions) if (v.open()) open = v;
            if (versions.size() > 1 && open != null
                    && !open.startDay.equals(versions.get(0).startDay)) {
                TextView change = Ui.text(host, Sched.changeLine(open, m.everyDays), 12, Ui.ACCENT_INK, false);
                change.setMaxLines(2);
                change.setEllipsize(android.text.TextUtils.TruncateAt.END);
                card.addView(change, Ui.wide(host, 8));
            }

            card.addView(Ui.hairline(host, 16, 16));

            // The same three facts as one footer line, so a card reads as a summary: the
            // remaining amount and the days it lasts, then the next dose.
            StringBuilder foot = new StringBuilder();
            foot.append("الرصيد ").append(Ui.qty(m.inventoryLeft)).append(" ").append(unit);
            foot.append(" · يكفي ").append(Stock.daysText(days));
            foot.append(" · ").append(paused ? "متوقف" : (next == null ? "مفيش جرعة جاية" : "الجاية " + Sched.pretty(next)));
            TextView footView = Ui.text(host, foot.toString(), 12.5f, low ? Ui.WARN : Ui.MUTED, false);
            footView.setMaxLines(2);
            footView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            card.addView(footView, Ui.wide(host, 8));

            card.addView(Ui.cap(host, Sched.cadenceText(m)), Ui.wide(host, 8));

            LinearLayout trackRow = Ui.row(host);
            trackRow.setBackground(Ui.stroke(Ui.FIELD, 12, Ui.LINE, 1, host));
            int tpad = Ui.dp(host, 16);
            trackRow.setPadding(tpad, Ui.dp(host, 8), tpad, Ui.dp(host, 8));
            trackRow.addView(Ui.label(host, "بنحسب من"));
            TextView trackDay = Ui.text(host, Sched.prettyDay(floor), 13.5f, Ui.TEXT, true);
            LinearLayout.LayoutParams tdlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tdlp.setMarginStart(Ui.dp(host, 8));
            trackRow.addView(trackDay, tdlp);
            View trackSpacer = new View(host);
            trackRow.addView(trackSpacer, new LinearLayout.LayoutParams(0, 1, 1f));
            trackRow.addView(Ui.ghost(host, "تغيير", Ui.ACCENT_INK));
            trackRow.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    pickTrack(m);
                }
            });
            card.addView(trackRow, Ui.wide(host, 16));

            LinearLayout actions = Ui.row(host);
            TextView editBtn = Ui.buttonSmall(host, "تعديل");
            editBtn.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    edit(m);
                }
            });
            actions.addView(editBtn, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView stockBtn = Ui.outline(host, "إضافة", Ui.ACCENT_INK);
            stockBtn.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    addStock(m);
                }
            });
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            slp.setMarginStart(Ui.dp(host, 8));
            actions.addView(stockBtn, slp);

            TextView delBtn = Ui.outline(host, "حذف", Ui.BAD);
            delBtn.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    confirmDelete(m);
                }
            });
            LinearLayout.LayoutParams dlp2 = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            dlp2.setMarginStart(Ui.dp(host, 8));
            actions.addView(delBtn, dlp2);
            card.addView(actions, Ui.wide(host, 16));

            TextView pauseBtn = Ui.outline(host, paused ? "استئناف" : "إيقاف مؤقت",
                    paused ? Ui.ACCENT_INK : Ui.MUTED);
            pauseBtn.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (Db.get(host).isPaused(m)) resume(m);
                    else pause(m);
                }
            });
            card.addView(pauseBtn, Ui.wide(host, 8));

            list.addView(card, Ui.wideGap(host, 0, 24));
        }
        if (shownCount == 0) {
            LinearLayout c = Ui.card(host);
            c.addView(Ui.h2(host, "مفيش أدوية مطابقة"));
            c.addView(Ui.cap(host, "جرّب تمسح البحث أو تغيّر الفلتر."), Ui.wide(host, 8));
            list.addView(c);
        }
    }

    /** A tag whose colour is its meaning, sized to its text and never wider than the row. */
    private TextView tag(String text, int bg, int ink) {
        TextView t = Ui.chip(host, text, bg, ink);
        t.setMinWidth(0);
        t.setSingleLine(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(Ui.dp(host, 8));
        t.setLayoutParams(lp);
        return t;
    }

    private View fact(String label, String value, int color) {
        return fact(label, value, color, 1);
    }

    private View fact(String label, String value, int color, int maxLines) {
        LinearLayout col = new LinearLayout(host);
        col.setOrientation(VERTICAL);
        col.addView(Ui.label(host, label));
        TextView v = Ui.text(host, value, 14, color, true);
        v.setPadding(0, Ui.dp(host, 8), 0, 0);
        if (maxLines > 1) {
            // Wrap rather than cut: a balance like "11.25 قرص" must never lose a digit.
            v.setSingleLine(false);
            v.setMaxLines(maxLines);
            v.setEllipsize(null);
        } else {
            v.setSingleLine(true);
            v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        }
        col.addView(v);
        return col;
    }

    private View emptyState() {
        LinearLayout c = Ui.card(host);
        c.setPadding(Ui.dp(host, 16), Ui.dp(host, 24), Ui.dp(host, 16), Ui.dp(host, 24));
        c.addView(Ui.h2(host, "مفيش أدوية لسه"));
        c.addView(Ui.cap(host, "ضيف الدوا باسمه وجرعته ومواعيده، والرصيد لو عايز تتابع الكمية."),
                Ui.wide(host, 8));
        TextView add = Ui.button(host, "إضافة دوا");
        add.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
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

    private void edit(Model.Med m) {
        new MedForm(host, m, new Runnable() {
            @Override
            public void run() {
                host.refreshAll();
            }
        }).show();
    }

    // ---------- add stock ----------
    private void addStock(final Model.Med m) {
        final Dialog d = new Dialog(host);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(host);
        root.setOrientation(VERTICAL);
        root.setBackgroundColor(Ui.CARD);
        int p = Ui.dp(host, 16);
        root.setPadding(p, p, p, p);
        Ui.rtl(root);
        root.addView(Ui.text(host, "إضافة رصيد · " + m.name, 18, Ui.TEXT, true));
        root.addView(Ui.cap(host, "الرصيد الحالي " + m.inventoryLeft + " قرص"), Ui.wide(host, 8));

        final int perBox = m.packStrips * m.packTabs;
        final String[] names = new String[]{"علبة", "شريط", "أقراص"};
        final int[] per = new int[]{perBox, m.packTabs, 1};
        final int[] sel = new int[]{2};

        final TextView qtyLabel = Ui.label(host, "الكمية (أقراص)");
        final EditText qty = new EditText(host);
        qty.setTextSize(15);
        qty.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        qty.setBackground(Ui.stroke(Ui.FIELD, 12, Ui.LINE, 1, host));
        Ui.fieldAlign(qty);
        int pad = Ui.dp(host, 16);
        qty.setPadding(pad, pad, pad, pad);
        final TextView preview = Ui.text(host, "اكتب الكمية", 14, Ui.MUTED, true);
        final TextView[] pills = new TextView[3];

        final Runnable paint = new Runnable() {
            @Override
            public void run() {
                for (int i = 0; i < 3; i++) {
                    boolean on = i == sel[0];
                    boolean ok = per[i] > 0;
                    pills[i].setBackground(Ui.bg(on ? Ui.ACCENT : Ui.CARD2, 12, host));
                    pills[i].setTextColor(on ? Ui.ON_ACCENT : (ok ? Ui.TEXT : Ui.MUTED));
                }
                qtyLabel.setText("الكمية (" + names[sel[0]] + ")");
                int n = num(qty);
                if (n <= 0) {
                    preview.setTextColor(Ui.MUTED);
                    preview.setText("اكتب الكمية");
                } else {
                    int add = n * per[sel[0]];
                    preview.setTextColor(Ui.ACCENT_INK);
                    preview.setText("هيزود " + add + " قرص، الرصيد يبقى " + (m.inventoryLeft + add));
                }
            }
        };

        root.addView(Ui.label(host, "الوحدة"), Ui.wide(host, 16));
        LinearLayout seg = Ui.row(host);
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView t = Ui.pill(host, names[i], Ui.CARD2, Ui.TEXT, 13.5f);
            t.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (per[idx] <= 0) {
                        host.toast(idx == 0 ? "حجم العلبة مش متسجل للدوا ده" : "عدد الأقراص في الشريط مش متسجل");
                        return;
                    }
                    sel[0] = idx;
                    paint.run();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.setMarginStart(Ui.dp(host, 8));
            pills[i] = t;
            seg.addView(t, lp);
        }
        root.addView(seg, Ui.wide(host, 8));

        root.addView(qtyLabel, Ui.wide(host, 16));
        root.addView(qty, Ui.wide(host, 8));
        root.addView(preview, Ui.wide(host, 8));

        if (perBox <= 0) {
            root.addView(Ui.cap(host, "حجم العلبة والشريط مش متسجلين للدوا ده، فالإضافة بالأقراص بس. سجّلهم من التعديل عشان تضيف بالعلبة أو الشريط."), Ui.wide(host, 8));
            TextView setPack = Ui.ghost(host, "حدد حجم العلبة", Ui.ACCENT_INK);
            setPack.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    d.dismiss();
                    new MedForm(host, m, new Runnable() {
                        @Override
                        public void run() {
                            host.refreshAll();
                        }
                    });
                }
            });
            root.addView(setPack, Ui.wide(host, 8));
        }

        qty.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { paint.run(); }
            public void afterTextChanged(android.text.Editable s) { }
        });

        TextView save = Ui.button(host, "أضف للرصيد");
        save.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                int add = num(qty) * per[sel[0]];
                if (add <= 0) {
                    host.toast("اكتب كمية");
                    return;
                }
                m.inventoryLeft = m.inventoryLeft + add;
                Db.get(host).saveMed(m);
                Alarm.flag(host, "stock_low_" + m.id, false);
                Alarm.flag(host, "stock_zero_" + m.id, false);
                d.dismiss();
                host.toast("اتضاف " + add + " قرص · الرصيد " + m.inventoryLeft);
                host.refreshAll();
            }
        });
        root.addView(save, Ui.wide(host, 16));

        paint.run();
        ScrollView sc = new ScrollView(host);
        sc.addView(root);
        d.setContentView(sc);
        d.show();
        Ui.slideUp(d);
    }

    private int num(EditText e) {
        try {
            return Integer.parseInt(e.getText().toString().trim());
        } catch (Throwable t) {
            return 0;
        }
    }

    // ---------- pause / resume ----------
    private void pause(final Model.Med m) {
        final String[] labels = new String[]{"أسبوع", "أسبوعين", "شهر", "لحد ما أرجع"};
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle("إيقاف " + m.name + " مؤقتًا")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        String until;
                        if (which == 3) {
                            until = "9999-12-31";
                        } else {
                            int days = which == 0 ? 7 : which == 1 ? 14 : 30;
                            until = Sched.day(System.currentTimeMillis() + days * 24L * 3600L * 1000L);
                        }
                        Db.get(host).pauseMed(m.id, until);
                        host.toast("اتوقف · السجل محفوظ");
                        host.refreshAll();
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void resume(final Model.Med m) {
        Db.get(host).resumeMed(m.id);
        Sched.ensureDoses(host, m);
        host.toast("رجع شغال");
        host.refreshAll();
    }

    // ---------- tracking range ----------
    private void pickTrack(final Model.Med m) {
        Calendar c = Calendar.getInstance();
        long ms = Sched.parse(Db.get(host).trackFloor(m));
        if (ms > 0) c.setTimeInMillis(ms);
        new DatePickerDialog(host, Ui.dialogTheme(host), new DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(DatePicker v, int y, int mo, int day) {
                Calendar cc = Calendar.getInstance();
                cc.set(y, mo, day, 0, 0, 0);
                cc.set(Calendar.MILLISECOND, 0);
                confirmTrack(m, Sched.day(cc.getTimeInMillis()));
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void confirmTrack(final Model.Med m, final String from) {
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle(m.name + " من " + Sched.prettyDay(from))
                .setMessage("هتتعلم جرعات الدوا ده من اليوم ده لحد دلوقتي كأنها اتأخذت، والنسبة بتاعته هتتحسب من التاريخ ده بس. تقدر ترجعها في أي وقت.")
                .setPositiveButton("أيوة", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        m.trackFrom = from;
                        Db.get(host).saveMed(m);
                        final int n = Db.get(host).markTakenRangeForMed(m.id, from);
                        host.toast("اتعلمت " + n + " جرعة لـ " + m.name);
                        host.refreshAll();
                        // The undo lives in the undo bar for a moment, not on the card forever.
                        host.showUndo("اتعلمت " + n + " جرعة من " + m.name, new Runnable() {
                            @Override
                            public void run() {
                                Db.get(host).clearBulkMark(m.id);
                                m.trackFrom = "";
                                Db.get(host).saveMed(m);
                                host.refreshAll();
                            }
                        });
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void confirmClearBulk(final Model.Med m) {
        final int n = Db.get(host).bulkMarkedCount(m.id);
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle("تراجع عن التحديد الجماعي")
                .setMessage("هترجع " + n + " جرعة من " + m.name + " زي ما كانت قبل التحديد، والحساب هيرجع من تاريخ بداية الدوا. متأكد؟")
                .setPositiveButton("رجّعها", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        Db.get(host).clearBulkMark(m.id);
                        m.trackFrom = "";
                        Db.get(host).saveMed(m);
                        host.toast("رجعت " + n + " جرعة زي ما كانت");
                        host.refreshAll();
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void confirmDelete(final Model.Med m) {
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle("حذف " + m.name)
                .setMessage("هيتشال الدوا وكل سجله. متأكد؟")
                .setPositiveButton("احذف", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        Db.get(host).deleteMed(m.id);
                        host.refreshAll();
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    /** Entrance stagger for this screen, called on a real navigation. */
    void staggerIn() {
        Ui.stagger(host, list);
    }
}
