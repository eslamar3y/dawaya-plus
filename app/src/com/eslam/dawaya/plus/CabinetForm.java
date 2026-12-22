package com.eslam.dawaya.plus;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Add or edit one thing he keeps at home: name, what it is for, how much, and how it is taken.
 *
 * One form serves both «إضافة للمخزن» and «تعديل», in the same order, so the edit screen cannot
 * drift from the add screen again. The form is four titled cards — بيانات الدوا، الجرعة، طريقة
 * الاستخدام، الصلاحية والفتح — and every field in them is the same 52dp box with 16dp over its
 * label and 8dp under it, so the eye can run down one column.
 */
public class CabinetForm {

    /** The same list the medicine form and the stock card use: one vocabulary, not two. */
    private static final String[] UNITS = Units.ALL;

    /** The height of every box, chip row and picker in the form. */
    private static final int ROW = 52;

    private final MainActivity host;
    private final Model.Med med;
    private final Runnable onDone;
    private final Dialog d;
    /** The sheet's own surface, so its top corners can be rounded. */
    private final LinearLayout rootView;

    private final EditText name;
    private final EditText useFor;
    private final EditText qty;
    private final EditText perDose;
    private final EditText threshold;
    private final EditText maxPerDay;
    private TextView expiryBtn;
    private TextView openedBtn;
    private String expiry = "";
    private String openedAt = "";
    /** Two rows of three, so the six units read as one group and no word is ever cut. */
    private final TextView[][] unitChips = new TextView[2][3];
    private TextView asNeededChip;
    private TextView favChip;
    private final LinearLayout maxBox;

    private String unit;
    /** Set once he has answered the unit question, so the save can go through on the second pass. */
    private boolean unitConfirmed = false;
    private int asNeeded;
    private int fav;

    public CabinetForm(MainActivity host, Model.Med existing, Runnable onDone) {
        this.host = host;
        this.med = existing;
        this.onDone = onDone;

        d = new Dialog(host);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        // The sheet fills the screen: the title scrolls with the form and the two buttons stay
        // pinned at the bottom, exactly as in the medicine form.
        try {
            d.getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT);
        } catch (Throwable ignored) {
        }

        LinearLayout root = new LinearLayout(host);
        Ui.rtl(root);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        int p = Ui.dp(host, 16);
        root.setPadding(p, Ui.dp(host, 16), p, Ui.dp(host, 16) + Ui.navBar(host));

        ScrollView sc = new ScrollView(host);
        sc.setVerticalScrollBarEnabled(false);
        LinearLayout form = new LinearLayout(host);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(0, Ui.dp(host, 8), 0, Ui.dp(host, 16));
        sc.addView(form);

        form.addView(Ui.pageTitle(host,
                        existing == null ? "إضافة للمخزن" : "تعديل " + existing.name,
                        "نفس الترتيب في الإضافة والتعديل: بيانات الدوا، الجرعة، طريقة الاستخدام، الصلاحية"),
                Ui.wideGap(host, 0, 16));

        // ---------- 1 · بيانات الدوا ----------
        LinearLayout card1 = card(form, "بيانات الدوا", null, true);

        name = field(card1, "اسم الدوا", "اكتب اسم الدوا", existing == null ? "" : existing.name, false);

        // Suggestions come from his own medicines only: picking one repeats a name and a use he
        // typed before. There is no drug reference behind this, and nothing is filled from outside.
        // The row scrolls sideways, so six long names cannot squeeze each other into two letters.
        final HorizontalScrollView suggestScroll = new HorizontalScrollView(host);
        suggestScroll.setHorizontalScrollBarEnabled(false);
        suggestScroll.setVisibility(View.GONE);
        final LinearLayout suggest = Ui.row(host);
        suggestScroll.addView(suggest, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card1.addView(suggestScroll, Ui.wide(host, 8));
        name.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable e) {
                paintSuggest(suggestScroll, suggest, e == null ? "" : e.toString());
            }
        });

        useFor = field(card1, "الدوا ده بتاع إيه؟", "مثلًا للسخونة أو للمغص",
                existing == null ? "" : existing.useFor, false);

        // ---------- 2 · الجرعة ----------
        LinearLayout card2 = card(form, "الجرعة", "الوحدة اللي بتعدّ بيها الدوا، والكمية اللي عندك",
                false);

        card2.addView(label("الوحدة"));
        for (int row = 0; row < 2; row++) {
            LinearLayout unitRow = Ui.row(host);
            for (int i = 0; i < 3; i++) {
                final int idx = row * 3 + i;
                TextView b = chipText(UNITS[idx], false);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        unit = UNITS[idx];
                        paintUnits();
                    }
                });
                unitChips[row][i] = b;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(host, ROW), 1f);
                if (i > 0) lp.setMarginStart(Ui.dp(host, 8));
                unitRow.addView(b, lp);
            }
            card2.addView(unitRow, Ui.wide(host, row == 0 ? 8 : 8));
        }

        qty = field(card2, "الكمية الموجودة دلوقتي", "0",
                existing == null ? "0" : Ui.qty(existing.inventoryLeft), true);
        // How much of the stock one dose takes. Read from the dose text when it can be read, and
        // asked here when it cannot, because a wrong number here moves the user's stock wrongly.
        double per = existing == null ? 1 : existing.unitsPerDose;
        perDose = field(card2, "الجرعة الواحدة بتاخد كام من الرصيد؟", "نص = 0.5",
                Ui.qty(per <= 0 ? 1 : per), true);
        if (existing != null && existing.doseUnclear == 1) {
            card2.addView(Ui.cap(host, "كمية الجرعة مش واضحة من النص اللي مكتوب، فأكدها هنا مرة واحدة."),
                    Ui.wide(host, 8));
        }
        threshold = field(card2, "نبّهني لما يفضل كام", "3",
                existing == null ? "3" : Ui.qty(existing.threshold), true);

        // ---------- 3 · طريقة الاستخدام ----------
        LinearLayout card3 = card(form, "طريقة الاستخدام", null, false);

        card3.addView(label("بمواعيد ولا عند اللزوم؟"));
        LinearLayout useRow = Ui.row(host);
        asNeededChip = chipText("", false);
        asNeededChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                asNeeded = asNeeded == 1 ? 0 : 1;
                paintAsNeeded();
            }
        });
        useRow.addView(asNeededChip, new LinearLayout.LayoutParams(0, Ui.dp(host, ROW), 1f));
        favChip = chipText("", false);
        favChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fav = fav == 1 ? 0 : 1;
                paintFav();
            }
        });
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(0, Ui.dp(host, ROW), 1f);
        flp.setMarginStart(Ui.dp(host, 8));
        useRow.addView(favChip, flp);
        card3.addView(useRow, Ui.wide(host, 8));

        maxBox = new LinearLayout(host);
        maxBox.setOrientation(LinearLayout.VERTICAL);
        card3.addView(maxBox);
        maxPerDay = field(maxBox, "أقصى عدد في اليوم", "0 يعني بدون حد",
                existing == null ? "0" : String.valueOf(existing.maxPerDay), true);

        // ---------- 4 · الصلاحية والفتح ----------
        LinearLayout card4 = card(form, "الصلاحية والفتح", "دوسة تختار، ودوسة طويلة تمسح", false);

        expiry = existing == null ? "" : existing.expiry;
        openedAt = existing == null ? "" : existing.openedAt;
        expiryBtn = pickRow(card4, "تاريخ الانتهاء");
        openedBtn = pickRow(card4, "تاريخ فتح العلبة (للشراب)");
        paintDates();

        unit = existing == null || existing.unit.length() == 0 ? "قرص" : existing.unit;
        asNeeded = existing == null ? 1 : existing.asNeeded;
        fav = existing == null ? 0 : existing.favourite;
        paintFav();
        paintUnits();
        paintAsNeeded();
        paintSuggest(suggestScroll, suggest, existing == null ? "" : existing.name);

        root.addView(sc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        if (existing != null && existing.kind == 0) {
            // It is on a schedule: the schedule and the dose belong to the medicine's own form.
            TextView toSched = Ui.outline(host, "تعديل المواعيد والجرعة", Ui.ACCENT_INK);
            toSched.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    d.dismiss();
                    new MedForm(host, med, onDone).show();
                }
            });
            root.addView(toSched, Ui.wide(host, 8));
        } else if (existing != null) {
            TextView toSched = Ui.outline(host, "حوّله لدوا مجدول", Ui.ACCENT_INK);
            toSched.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    toScheduled();
                }
            });
            root.addView(toSched, Ui.wide(host, 8));
        }
        if (existing != null) {
            TextView del = Ui.outline(host, "حذف الدوا", Ui.BAD);
            del.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    confirmDelete();
                }
            });
            root.addView(del, Ui.wide(host, 8));
        }

        // Only the save is filled: everything else on this screen is a choice, not a commitment.
        LinearLayout btns = Ui.row(host);
        TextView cancel = Ui.outline(host, "إلغاء", Ui.MUTED);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
            }
        });
        TextView save = Ui.text(host, "حفظ في المخزن", 15.5f, Ui.ON_ACCENT, true);
        save.setGravity(Gravity.CENTER);
        save.setSingleLine(false);
        save.setMaxLines(2);
        save.setBackground(Ui.bg(Ui.ACCENT, 14, host));
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
            }
        });
        Ui.press(save);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, Ui.dp(host, 56), 0.8f);
        btns.addView(cancel, clp);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, Ui.dp(host, 56), 1.6f);
        slp.setMarginStart(Ui.dp(host, 8));
        btns.addView(save, slp);
        root.addView(btns, Ui.wide(host, 8));

        Ui.rtl(root);
        rootView = root;
        d.setContentView(root);
    }

    public void show() {
        d.show();
        Ui.sheet(d, rootView);
        Ui.slideUp(d);
    }

    // ---------- the pieces every section is built from ----------

    /** One titled card. The first card carries no top margin: the page title already has one. */
    private LinearLayout card(LinearLayout form, String title, String note, boolean first) {
        LinearLayout c = Ui.card(host);
        TextView head = Ui.text(host, title, 13.5f, Ui.TEXT, true);
        c.addView(head);
        if (note != null && note.length() > 0) {
            c.addView(Ui.cap(host, note), Ui.wide(host, 8));
        }
        form.addView(c, Ui.wide(host, first ? 0 : 16));
        return c;
    }

    /** 16dp over the label, 8dp under it, then a 52dp box: the one rhythm in the form. */
    private TextView label(String s) {
        TextView t = Ui.text(host, s, 12, Ui.MUTED, true);
        t.setPadding(0, Ui.dp(host, 16), 0, Ui.dp(host, 8));
        return t;
    }

    private EditText field(LinearLayout parent, String lab, String hint, String value, boolean number) {
        parent.addView(label(lab));
        EditText e = new EditText(host);
        e.setHint(hint);
        e.setText(value == null ? "" : value);
        Ui.fieldStyle(host, e, ROW);
        e.setSingleLine(true);
        if (number) e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        parent.addView(e, Ui.fieldLp(host, ROW));
        return e;
    }

    /** A 52dp row that opens a picker. Returns the value view; the row is its parent. */
    private TextView pickRow(LinearLayout parent, String lab) {
        parent.addView(label(lab));
        LinearLayout r = Ui.pickRow(host, "", ROW);
        r.setMinimumHeight(0);
        parent.addView(r, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, ROW)));
        final TextView value = (TextView) r.getChildAt(0);
        r.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickDate(value == expiryBtn);
            }
        });
        r.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (value == expiryBtn) expiry = "";
                else openedAt = "";
                paintDates();
                return true;
            }
        });
        return value;
    }

    /**
     * A choice chip. Selected reads as a soft tint with an accent edge, never as a filled green
     * button: the only filled button on this screen is the save.
     */
    private TextView chipText(String label, boolean selected) {
        TextView t = Ui.text(host, label, 13.5f, selected ? Ui.ACCENT_INK : Ui.TEXT, true);
        t.setGravity(Gravity.CENTER);
        // A unit name is short but «كبسولة» must not break in half: one line, no ellipsis.
        t.setSingleLine(true);
        t.setEllipsize(null);
        t.setBackground(selected
                ? Ui.stroke(Ui.ACCENT_SOFT, 12, Ui.ACCENT, 1.5f, host)
                : Ui.bg(Ui.CARD2, 12, host));
        Ui.press(t);
        return t;
    }

    /** Repaints one chip in place without rebuilding it. */
    private void setChip(TextView t, boolean selected) {
        if (t == null) return;
        t.setBackground(selected
                ? Ui.stroke(Ui.ACCENT_SOFT, 12, Ui.ACCENT, 1.5f, host)
                : Ui.bg(Ui.CARD2, 12, host));
        t.setTextColor(selected ? Ui.ACCENT_INK : Ui.TEXT);
    }

    // ---------- state ----------

    /** Up to six names he has used before that match what he is typing. */
    private void paintSuggest(HorizontalScrollView scroll, LinearLayout row, String typed) {
        row.removeAllViews();
        java.util.List<Model.Med> hits = Db.get(host).nameSuggestions(typed,
                med == null ? 0 : med.id, 6);
        if (hits.isEmpty()) {
            scroll.setVisibility(View.GONE);
            return;
        }
        scroll.setVisibility(View.VISIBLE);
        for (int i = 0; i < hits.size(); i++) {
            final Model.Med h = hits.get(i);
            TextView b = Ui.pill(host, h.name, Ui.CARD2, Ui.TEXT, 11.5f);
            b.setSingleLine(true);
            b.setEllipsize(null);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    name.setText(h.name);
                    name.setSelection(h.name.length());
                    if (useFor.getText().toString().trim().length() == 0 && h.useFor.length() > 0) {
                        useFor.setText(h.useFor);
                    }
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.setMarginStart(Ui.dp(host, 8));
            row.addView(b, lp);
        }
    }

    private void paintUnits() {
        for (int row = 0; row < 2; row++) {
            for (int i = 0; i < 3; i++) {
                setChip(unitChips[row][i], UNITS[row * 3 + i].equals(unit));
            }
        }
    }

    private void paintFav() {
        if (favChip == null) return;
        favChip.setText(fav == 1 ? "في المفضلة" : "المفضلة");
        setChip(favChip, fav == 1);
    }

    private void paintAsNeeded() {
        if (asNeededChip == null) return;
        asNeededChip.setText(asNeeded == 1 ? "بيتاخد عند اللزوم" : "بيتاخد بمواعيد");
        setChip(asNeededChip, asNeeded == 1);
        if (maxBox != null) maxBox.setVisibility(asNeeded == 1 ? View.VISIBLE : View.GONE);
    }

    private static int num(EditText e) {
        try {
            return Integer.parseInt(e.getText().toString().trim());
        } catch (Throwable t) {
            return 0;
        }
    }

    private void paintDates() {
        expiryBtn.setText(expiry.length() >= 10
                ? "ينتهي: " + Sched.prettyDay(expiry)
                : "تاريخ الانتهاء (دوسة طويلة تمسح)");
        openedBtn.setText(openedAt.length() >= 10
                ? "اتفتحت: " + Sched.prettyDay(openedAt)
                : "تاريخ فتح العلبة (للشراب)");
    }

    private void pickDate(final boolean isExpiry) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        long ms = Sched.parse(isExpiry ? expiry : openedAt);
        if (ms > 0) c.setTimeInMillis(ms);
        new android.app.DatePickerDialog(host, Ui.dialogTheme(host), new android.app.DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(android.widget.DatePicker v, int y, int m, int day) {
                java.util.Calendar cc = java.util.Calendar.getInstance();
                cc.set(y, m, day, 0, 0, 0);
                cc.set(java.util.Calendar.MILLISECOND, 0);
                if (isExpiry) expiry = Sched.day(cc.getTimeInMillis());
                else openedAt = Sched.day(cc.getTimeInMillis());
                paintDates();
            }
        }, c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH),
                c.get(java.util.Calendar.DAY_OF_MONTH)).show();
    }

    /** One question, and nothing is written until he answers it. */
    private void askUnitChange(final Model.Med existing, final String from, final String to) {
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle("الوحدة اتغيرت")
                .setMessage("الرصيد دلوقتي " + Ui.qty(existing.inventoryLeft) + " " + from
                        + ".\nتحب الرقم يفضل " + Ui.qty(existing.inventoryLeft) + " " + to
                        + " زي ما هو، ولا تحدد الكمية من جديد؟")
                .setPositiveButton("سيب الرقم زي ما هو", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dlg, int which) {
                        unitConfirmed = true;
                        save();
                    }
                })
                .setNegativeButton("هحدد الكمية من جديد", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dlg, int which) {
                        if (qty != null) {
                            qty.requestFocus();
                            qty.selectAll();
                        }
                    }
                })
                .show();
    }

    private void save() {
        String n = name.getText().toString().trim();
        if (n.length() == 0) {
            host.toast("اكتب اسم الدوا");
            return;
        }
        // The same rule as the medicine form: a unit change over a balance that is not zero is
        // never written silently.
        if (med != null && !unitConfirmed && med.inventoryLeft > 0
                && !Units.base(med.unit).equals(unit)) {
            askUnitChange(med, Units.base(med.unit), unit);
            return;
        }
        Model.Med m = med == null ? new Model.Med() : med;
        m.name = n;
        m.useFor = useFor.getText().toString().trim();
        m.unit = unit;
        // An empty box, or a number this build cannot read, keeps the balance the record
        // already has: only a number he actually typed can change it.
        double was = med == null ? 0 : med.inventoryLeft;
        String rawQty = qty.getText().toString().trim();
        double stockNow = rawQty.length() == 0 ? was : Ui.numOf(rawQty);
        m.inventoryLeft = stockNow < 0 ? was : stockNow;
        double perDoseV = Ui.numOf(perDose.getText().toString());
        m.unitsPerDose = perDoseV <= 0 ? 1 : perDoseV;
        m.doseUnclear = 0;
        m.favourite = fav;
        m.threshold = Math.max(0, num(threshold));
        m.asNeeded = asNeeded;
        m.maxPerDay = asNeeded == 1 ? Math.max(0, num(maxPerDay)) : 0;
        m.expiry = expiry;
        m.openedAt = openedAt;
        // A new entry made here has no schedule; editing an existing one keeps its type.
        if (med == null) m.kind = 1;
        m.active = 1;
        if (m.id == 0) m.profileId = Db.get(host).currentProfile();
        if (m.id == 0) {
            m.startDate = Sched.today();
            m.weekdays = 127;
            m.mode = 0;
            m.everyHours = 8;
        }
        Db.get(host).saveMed(m);
        unitConfirmed = false; // a later save on this form asks again
        d.dismiss();
        host.toast("اتحفظ: " + m.name);
        host.refreshAll();
        if (onDone != null) onDone.run();
    }

    /** Same record, different use type: the quantity and the history come with it. */
    private void toScheduled() {
        Model.Med m = med;
        if (m == null) return;
        m.kind = 0;
        m.asNeeded = 0;
        Db.get(host).saveMed(m);
        d.dismiss();
        host.refreshAll();
        host.toast("بقى دوا مجدول، حدد مواعيده");
        new MedForm(host, m, new Runnable() {
            @Override
            public void run() {
                host.refreshAll();
            }
        }).show();
    }

    private void confirmDelete() {
        if (med == null) return;
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle("حذف " + med.name)
                .setMessage("هيتشال الدوا هو وكل سجله، ومن التابين الاتنين. متأكد؟")
                .setPositiveButton("احذف", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dlg, int w) {
                        Db.get(host).deleteMed(med.id);
                        d.dismiss();
                        host.refreshAll();
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }
}
