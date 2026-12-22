package com.eslam.dawaya.plus;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.TimePicker;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * «دوا جديد» and «تعديل»: one form in three cards — the medicine's own data, its balance, and the
 * schedule — so the schedule is not mixed in with the name and the stock.
 */
public class MedForm {

    /** The week in the order he reads it, with the bit each day owns in the medicine's mask. */
    private static final String[] DAY_NAMES = {"سبت", "حد", "اتنين", "تلات", "أربع", "خميس", "جمعة"};
    private static final int[] DAY_BITS = {6, 0, 1, 2, 3, 4, 5};

    private final MainActivity host;
    private final Model.Med med;
    private final Runnable onDone;
    private final Dialog d;
    /** The sheet's own surface, so its top corners can be rounded. */
    private final LinearLayout rootView;

    private final EditText name;
    private final EditText dose;
    private final EditText hours;
    private final EditText duration;
    private final EditText threshold;
    private final EditText notes;
    private EditText useForField;
    private EditText addAmount;
    private TextView[] unitBtns = new TextView[3];
    /** The two package fields, which only mean something for something that comes in strips. */
    private LinearLayout packBox;
    /** What this medicine is counted in: tablets, or millilitres for a liquid. */
    private String medUnit = "قرص";
    /** Set once he has answered the unit question, so the save can go through on the second pass. */
    private boolean unitConfirmed = false;
    private TextView balUnitView;
    private TextView[][] unitChipBtns = new TextView[2][3];
    private TextView addHint;
    /** 0 = a whole box, 1 = a strip, 2 = a single tablet. */
    private int addUnit = 0;
    private final CheckBox stopEmpty;
    private final EditText strips;
    private final EditText tabs;
    private final EditText price;
    private int buyBoxes = 0;
    private double buyUnits = 0;
    private double buyAmount = 0;
    private final EditText balance;
    private final LinearLayout timesBox;
    private final LinearLayout hoursWrap;
    private final TextView startBtn;
    private final TextView expiryBtn;
    private final TextView openedBtn;
    private EditText everyDaysField;
    private EditText missedWinField;
    private EditText minGapField;
    private EditText taperField;
    private int food;
    private String expiry = "";
    private String openedAt = "";
    private final TextView doctorBtn;
    private final TextView[] dayBtns = new TextView[7];
    private TextView dayLabel;
    private LinearLayout dayRow1, dayRow2;
    private TextView[] modeBtns = new TextView[2];
    private TextView[] kindBtns = new TextView[3];
    /** Everything that only makes sense with a schedule, so a dose taken as needed can hide it all. */
    private LinearLayout schedBox;
    private TextView onceNote;
    private TextView[] foodBtns = new TextView[3];

    private final List<Model.Time> times = new ArrayList<Model.Time>();
    private int weekdays;
    private int kind;
    private String startDate;
    private int mode;
    private long doctorId;
    // What the record said before this save, so a plan change can be told from no change.
    private int savedEveryDays = -1;
    private String savedTaper = "";
    private String savedDose = "";
    private final List<Model.Doctor> doctors;

    public MedForm(MainActivity host, Model.Med existing, Runnable onDone) {
        this.host = host;
        this.med = existing;
        this.onDone = onDone;
        this.doctors = Db.get(host).doctors();

        d = new Dialog(host);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        // The sheet fills the screen, so it has to be told that before it is shown: set after
        // show() some devices keep the wrapped height and the action row falls off the bottom.
        try {
            d.getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT);
        } catch (Throwable ignored) {
        }

        LinearLayout root = new LinearLayout(host);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        // A dialog is its own window: without this the whole form laid out left to right.
        Ui.rtl(root);
        int p = Ui.dp(host, 16);
        root.setPadding(p, Ui.dp(host, 16), p, Ui.dp(host, 16) + Ui.navBar(host));

        ScrollView sc = new ScrollView(host);
        LinearLayout form = new LinearLayout(host);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(0, Ui.dp(host, 8), 0, Ui.dp(host, 16));
        // The title scrolls with the form instead of sitting in a fixed bar above the viewport,
        // so no line of it can be cut by the scroll edge, and it is centred like every page title.
        form.addView(Ui.pageTitle(host, existing == null ? "دوا جديد" : "تعديل " + existing.name,
                "املأ اللي تعرفه، والباقي سيبه فاضي"), Ui.wideGap(host, 0, 16));
        sc.addView(form);

        // ---------- card 1: the medicine itself ----------
        LinearLayout card1 = Ui.card(host);
        form.addView(card1);
        card1.addView(section("بيانات الدوا"));

        name = field(card1, "اسم الدوا", "مثال: باروكستين 12.5 مجم", existing == null ? "" : existing.name, false);
        TextView read = Ui.pill(host, "اقرا الاسم من صورة العلبة", Ui.CARD2, Ui.ACCENT_INK, 12);
        read.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                readFromPhoto();
            }
        });
        card1.addView(read, Ui.wide(host, 8));

        // Names he already uses: one tap instead of retyping, and no dictionary is needed.
        final LinearLayout suggest = Ui.row(host);
        suggest.setVisibility(View.GONE);
        card1.addView(suggest, Ui.wide(host, 8));
        name.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) { }

            public void onTextChanged(CharSequence c, int a, int b, int d) {
                paintSuggest(suggest, c == null ? "" : c.toString().trim());
            }

            public void afterTextChanged(android.text.Editable e) { }
        });
        dose = field(card1, "الجرعة", "مثال: 500 mg أو قرص", existing == null ? "" : existing.dose, false);
        // What it is for, so he recognises it later. Optional: saving never waits on it.
        useForField = field(card1, "الدوا ده بتاع إيه؟ (اختياري)", "مثلًا للسخونة أو للضغط",
                existing == null ? "" : existing.useFor, false);

        // The unit the medicine is counted in, from the same list the cabinet uses.
        card1.addView(label("الوحدة"));
        for (int row = 0; row < 2; row++) {
            final int base = row * 3;
            LinearLayout unitSeg = seg(card1, new String[]{Units.ALL[base], Units.ALL[base + 1],
                    Units.ALL[base + 2]}, 3);
            unitChipBtns[row] = new TextView[]{(TextView) unitSeg.getChildAt(0),
                    (TextView) unitSeg.getChildAt(1), (TextView) unitSeg.getChildAt(2)};
            for (int i = 0; i < 3; i++) {
                final int idx = base + i;
                unitChipBtns[row][i].setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        medUnit = Units.ALL[idx];
                        paintUnitChips();
                    }
                });
            }
        }

        card1.addView(label("نوع الاستخدام"));
        LinearLayout kindRow = seg(card1, new String[]{"دوا مجدول", "عند اللزوم بس", "مرة واحدة"}, 3);
        kindBtns = new TextView[]{ (TextView) kindRow.getChildAt(0), (TextView) kindRow.getChildAt(1),
                (TextView) kindRow.getChildAt(2) };
        for (int i = 0; i < 3; i++) {
            final int k = i;
            kindBtns[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    kind = k;
                    paintKind();
                }
            });
        }
        final TextView kindHint = Ui.cap(host, "");
        card1.addView(kindHint, Ui.wide(host, 8));

        card1.addView(label("مع الأكل؟"));
        LinearLayout foodRow = seg(card1, new String[]{"مش مهم", "قبل الأكل", "بعد الأكل"}, 3);
        foodBtns = new TextView[]{(TextView) foodRow.getChildAt(0), (TextView) foodRow.getChildAt(1),
                (TextView) foodRow.getChildAt(2)};
        for (int i = 0; i < 3; i++) {
            final int v = i;
            foodBtns[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    food = v;
                    paintFood();
                }
            });
        }

        card1.addView(label("الصلاحية والفتح"));
        LinearLayout expiryRow = Ui.pickRow(host, "", 52);
        expiryBtn = (TextView) expiryRow.getChildAt(0);
        expiryRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { pickExpiry(); }
        });
        expiryRow.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                expiry = "";
                paintExpiry();
                return true;
            }
        });
        card1.addView(expiryRow, rowLp(52, 2));

        LinearLayout openedRow = Ui.pickRow(host, "", 52);
        openedBtn = (TextView) openedRow.getChildAt(0);
        openedRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { pickOpened(); }
        });
        openedRow.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                openedAt = "";
                paintExpiry();
                return true;
            }
        });
        card1.addView(openedRow, rowLp(52, 8));

        threshold = field(card1, "نبهني قبل كام يوم", "7", existing == null ? "7" : String.valueOf(existing.threshold), true);

        card1.addView(label("الدكتور"));
        LinearLayout docRow = Ui.pickRow(host, "", 52);
        doctorBtn = (TextView) docRow.getChildAt(0);
        docRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickDoctor();
            }
        });
        card1.addView(docRow, rowLp(52, 2));

        notes = field(card1, "ملاحظات", "", existing == null ? "" : existing.notes, false);
        notes.setSingleLine(false);
        notes.setMinLines(2);
        notes.setGravity(Gravity.TOP | Gravity.START);
        notes.setPadding(Ui.dp(host, 16), Ui.dp(host, 16), Ui.dp(host, 16), Ui.dp(host, 16));
        notes.setLayoutParams(Ui.fieldLp(host, 88));

        // ---------- card 2: the balance ----------
        LinearLayout card2 = Ui.card(host);
        form.addView(card2, Ui.wide(host, 16));
        card2.addView(section("الرصيد"));
        card2.addView(Ui.cap(host, "الرصيد بيتغيّر بالجرعات اللي بتتسجل. تعديل بيانات الدوا مش بيلمسه."),
                Ui.wide(host, 8));

        packBox = new LinearLayout(host);
        packBox.setOrientation(LinearLayout.VERTICAL);
        card2.addView(packBox);
        strips = field(packBox, "شرايط في العلبة", "0",
                existing == null ? "0" : String.valueOf(existing.packStrips), true);
        tabs = field(packBox, "أقراص في الشريط", "0",
                existing == null ? "0" : String.valueOf(existing.packTabs), true);
        // One place for the amount, with the unit beside it: a whole box, a strip, or loose
        // tablets. Everything is converted to tablets, because that is what a dose takes.
        card2.addView(label("الكمية اللي بتتضاف للرصيد"));
        LinearLayout addRow = Ui.row(host);
        addAmount = new EditText(host);
        addAmount.setHint("0");
        addAmount.setText("0");
        Ui.fieldStyle(host, addAmount, 48);
        addAmount.setSingleLine(true);
        addAmount.setInputType(InputType.TYPE_CLASS_NUMBER);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0,
                Ui.dp(host, 52), 1f);
        addRow.addView(addAmount, alp);

        LinearLayout unitRow = Ui.row(host);
        for (int i = 0; i < 3; i++) {
            final int u = i;
            TextView t = Ui.text(host, "", 13.5f, Ui.TEXT, true);
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setMinHeight(Ui.dp(host, 52));
            t.setBackground(Ui.bg(Ui.CARD2, 12, host));
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    addUnit = u;
                    paintAddUnit();
                }
            });
            unitBtns[i] = t;
            LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(0,
                    Ui.dp(host, 52), 1f);
            if (i > 0) ulp.setMarginStart(Ui.dp(host, 6));
            unitRow.addView(t, ulp);
        }
        LinearLayout.LayoutParams urlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1.6f);
        urlp.setMarginStart(Ui.dp(host, 8));
        addRow.addView(unitRow, urlp);
        card2.addView(addRow, rowLp(52, 2));

        // The one thing that can be missing: how many tablets a strip holds. It is asked for
        // here, in place, instead of refusing the amount.
        addHint = Ui.cap(host, "");
        addHint.setVisibility(View.GONE);
        card2.addView(addHint, Ui.wide(host, 6));
        price = field(card2, "سعر العلبة (جنيه)", "0",
                existing == null || existing.priceBox <= 0 ? "" : Ui.qty(existing.priceBox), true);
        price.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        card2.addView(label("الرصيد الحالي"));
        LinearLayout balBox = Ui.row(host);
        balBox.setBackground(Ui.bg(Ui.ACCENT_SOFT, 12, host));
        int bp = Ui.dp(host, 16);
        balBox.setPadding(bp, Ui.dp(host, 8), bp, Ui.dp(host, 8));
        balance = new EditText(host);
        balance.setText(existing == null ? "0" : Ui.qty(existing.inventoryLeft));
        balance.setTextColor(Ui.ACCENT);
        balance.setTextSize(22);
        balance.setTypeface(android.graphics.Typeface.create("sans-serif-medium",
                android.graphics.Typeface.BOLD));
        balance.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        balance.setBackground(null);
        balance.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        balance.setTextDirection(android.widget.TextView.TEXT_DIRECTION_FIRST_STRONG_RTL);
        balance.setIncludeFontPadding(false);
        balance.setPadding(0, 0, 0, 0);
        balance.setMinWidth(Ui.dp(host, 72));
        balance.setMinHeight(Ui.dp(host, 52));
        balBox.addView(balance, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        balUnitView = Ui.text(host, "قرص", 13.5f, Ui.ACCENT, true);
        LinearLayout.LayoutParams bulp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        bulp.setMarginStart(Ui.dp(host, 8));
        balBox.addView(balUnitView, bulp);
        card2.addView(balBox, rowLp(72, 2));
        card2.addView(Ui.cap(host, "لو سيبت الرقم فاضي، الرصيد يفضل زي ما هو."), Ui.wide(host, 8));

        stopEmpty = new CheckBox(host);
        stopEmpty.setText("هوقفه بعد الكمية الحالية");
        stopEmpty.setTextSize(14f);
        stopEmpty.setTextColor(Ui.TEXT);
        stopEmpty.setTextDirection(TextView.TEXT_DIRECTION_FIRST_STRONG_RTL);
        stopEmpty.setChecked(existing != null && existing.stopWhenEmpty == 1);
        card2.addView(stopEmpty, Ui.wide(host, 8));
        card2.addView(Ui.cap(host, "لما الرصيد يوصل صفر، تنبيهات الدوا ده توقف لوحدها من غير ما تلغيه، ومش هيجيلك تنبيه تشتري تاني. رصيدك وسجلك بيفضلوا زي ما هما."), Ui.wide(host, 8));

        // ---------- card 3: the schedule ----------
        LinearLayout card3 = Ui.card(host);
        form.addView(card3, Ui.wide(host, 16));
        card3.addView(section("المواعيد والجدول"));

        // Shown instead of the whole schedule for «عند اللزوم بس» and «مرة واحدة».
        onceNote = Ui.cap(host, "");
        card3.addView(onceNote, Ui.wide(host, 4));

        schedBox = new LinearLayout(host);
        schedBox.setOrientation(LinearLayout.VERTICAL);
        card3.addView(schedBox);

        schedBox.addView(label("المواعيد"));
        LinearLayout modeRow = seg(schedBox, new String[]{"مواعيد محددة", "كل عدد ساعات"}, 2);
        modeBtns = new TextView[]{(TextView) modeRow.getChildAt(0), (TextView) modeRow.getChildAt(1)};
        modeBtns[0].setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mode = 0;
                paintMode();
            }
        });
        modeBtns[1].setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mode = 1;
                paintMode();
            }
        });

        // The hours field travels with its own label, so hiding it never leaves a label alone.
        hoursWrap = new LinearLayout(host);
        hoursWrap.setOrientation(LinearLayout.VERTICAL);
        hours = field(hoursWrap, "كل كام ساعة", "8",
                existing == null ? "8" : String.valueOf(existing.everyHours), true);
        schedBox.addView(hoursWrap);

        schedBox.addView(label("أوقات الجرعات"));
        timesBox = new LinearLayout(host);
        timesBox.setOrientation(LinearLayout.VERTICAL);
        schedBox.addView(timesBox);

        LinearLayout addTime = Ui.row(host);
        addTime.setBackground(Ui.bg(Ui.CARD2, 12, host));
        addTime.setMinimumHeight(Ui.dp(host, 44));
        TextView addTimeText = Ui.text(host, "+ وقت جديد", 13.5f, Ui.ACCENT, true);
        addTimeText.setGravity(Gravity.CENTER_VERTICAL);
        addTime.setPadding(Ui.dp(host, 16), 0, Ui.dp(host, 16), 0);
        addTime.addView(addTimeText, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        addTime.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickTime();
            }
        });
        schedBox.addView(addTime, rowLp(48, 2));

        dayLabel = label("أيام الأسبوع");
        schedBox.addView(dayLabel);
        dayRow1 = dayRow(0, 4, false);
        dayRow2 = dayRow(4, 7, true);
        schedBox.addView(dayRow1);
        schedBox.addView(dayRow2, Ui.wide(host, 8));

        schedBox.addView(label("بداية العلاج"));
        LinearLayout startRow = Ui.pickRow(host, "", 52);
        startBtn = (TextView) startRow.getChildAt(0);
        startRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickStart();
            }
        });
        schedBox.addView(startRow, rowLp(52, 2));

        duration = field(schedBox, "مدة العلاج بالأيام", "0 يعني مستمر",
                existing == null ? "0" : String.valueOf(existing.durationDays), true);
        everyDaysField = field(schedBox, "كل كام يوم؟", "1 يعني كل يوم",
                existing == null ? "1" : String.valueOf(existing.everyDays), true);
        everyDaysField.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s2, int a, int b, int c2) {}
            @Override public void onTextChanged(CharSequence s2, int a, int b, int c2) {}
            @Override public void afterTextChanged(android.text.Editable s2) { cadenceVisibility(); }
        });
        cadenceVisibility();
        missedWinField = field(schedBox, "لو ماخدتوش، يتحسب فايت بعد كام دقيقة", "120",
                existing == null ? "120" : String.valueOf(existing.missedWindowMin), true);
        minGapField = field(schedBox, "أقل مدة بين جرعتين (دقايق، 0 = بدون)", "0",
                existing == null ? "0" : String.valueOf(existing.minGapMin), true);
        taperField = field(schedBox, "خطة تنقيص الجرعة، اختياري", "مثال: 3:1 ثم 3:0.5 ثم 7:0.25",
                existing == null ? "" : existing.taperPlan, false);

        root.addView(sc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout btns = Ui.row(host);
        TextView cancel = Ui.text(host, "إلغاء", 15.5f, Ui.MUTED, true);
        cancel.setGravity(Gravity.CENTER);
        cancel.setSingleLine(true);
        cancel.setBackground(Ui.bg(Ui.CARD2, 14, host));
        cancel.setPadding(0, Ui.dp(host, 16), 0, Ui.dp(host, 16));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
            }
        });
        btns.addView(cancel, new LinearLayout.LayoutParams(0, Ui.dp(host, 56), 0.8f));

        TextView save = Ui.text(host, "حفظ الدوا", 15.5f, Ui.ON_ACCENT, true);
        save.setGravity(Gravity.CENTER);
        save.setSingleLine(true);
        save.setBackground(Ui.bg(Ui.ACCENT, 14, host));
        save.setPadding(0, Ui.dp(host, 16), 0, Ui.dp(host, 16));
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, Ui.dp(host, 56), 1.6f);
        slp.setMarginStart(Ui.dp(host, 8));
        btns.addView(save, slp);
        root.addView(btns, Ui.wide(host, 8));

        rootView = root;
        d.setContentView(root);

        // initial state
        if (existing == null) {
            kind = 0;
            mode = 0;
            food = 0;
            weekdays = 127;
            startDate = Sched.today();
            Model.Time t1 = new Model.Time();
            t1.hour = 9;
            times.add(t1);
            Model.Time t2 = new Model.Time();
            t2.hour = 21;
            times.add(t2);
        } else {
            kind = existing.kind;
            mode = existing.mode;
            food = existing.food;
            weekdays = existing.weekdays;
            startDate = existing.startDate.length() >= 10 ? existing.startDate : Sched.today();
            doctorId = existing.doctorId;
            expiry = existing.expiry == null ? "" : existing.expiry;
            openedAt = existing.openedAt == null ? "" : existing.openedAt;
            times.addAll(Db.get(host).times(existing.id));
            if (times.isEmpty()) {
                Model.Time t1 = new Model.Time();
                t1.hour = 9;
                times.add(t1);
            }
        }
        paintKind(kindHint);
        paintFood();
        paintMode();
        addUnit = 0;
        medUnit = Units.base(existing == null ? null : existing.unit);
        paintAddUnit();
        paintDays();
        paintTimes();
        paintStart();
        paintDoctor();
        paintExpiry();
    }

    public void show() {
        d.show();
        Ui.sheet(d, rootView);
        Ui.slideUp(d);
    }

    /** A card's own heading: the form's three sections read as three answers, not one long list. */
    private TextView section(String s) {
        return Ui.text(host, s, 13.5f, Ui.TEXT, true);
    }

    /** A row whose height is set here, not left to a minimum the parent may ignore. */
    private LinearLayout.LayoutParams rowLp(int heightDp, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, heightDp));
        lp.topMargin = Ui.dp(host, topDp);
        return lp;
    }

    private TextView label(String s) {
        TextView t = Ui.text(host, s, 12, Ui.MUTED, true);
        t.setPadding(0, Ui.dp(host, 16), 0, Ui.dp(host, 8));
        return t;
    }

    private EditText field(LinearLayout parent, String hint, String value, boolean number) {
        return field(parent, hint, hint, value, number);
    }

    /** A field whose label and whose placeholder are two different things. */
    private EditText field(LinearLayout parent, String lab, String hint, String value, boolean number) {
        parent.addView(label(lab));
        EditText e = new EditText(host);
        e.setHint(hint);
        e.setText(value == null ? "" : value);
        Ui.fieldStyle(host, e, 48);
        e.setSingleLine(true);
        if (number) e.setInputType(InputType.TYPE_CLASS_NUMBER);
        LinearLayout.LayoutParams elp = Ui.fieldLp(host, 52);
        elp.topMargin = Ui.dp(host, 8);
        parent.addView(e, elp);
        return e;
    }

    /** Equal-width pills, one of them lit. Returns the row; the caller wires the taps. */
    private LinearLayout seg(LinearLayout parent, String[] labels, int weightCount) {
        LinearLayout row = Ui.row(host);
        for (int i = 0; i < labels.length; i++) {
            TextView t = Ui.text(host, labels[i], 13.5f, Ui.TEXT, true);
            t.setGravity(Gravity.CENTER);
            // «عند اللزوم بس» does not fit a third of the row on one line, so the chip grows to
            // two lines instead of cutting the label.
            t.setSingleLine(false);
            t.setMaxLines(2);
            t.setEllipsize(null);
            t.setBackground(Ui.bg(Ui.CARD2, 12, host));
            t.setPadding(Ui.dp(host, 8), Ui.dp(host, 8), Ui.dp(host, 8), Ui.dp(host, 8));
            t.setMinHeight(Ui.dp(host, 48));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.setMarginStart(Ui.dp(host, 8));
            row.addView(t, lp);
        }
        parent.addView(row, Ui.wide(host, 8));
        return row;
    }

    /**
     * Weekday ticks and an every-N-days cadence cannot both be true, so the picker disappears
     * while a cadence is set. The ticks are kept in the record, so turning it back to 1 brings
     * the picker back exactly as he left it.
     */
    private void cadenceVisibility() {
        int d = 1;
        try {
            String t = everyDaysField == null ? "" : everyDaysField.getText().toString().trim();
            if (t.length() > 0) d = Integer.parseInt(t);
        } catch (Throwable ignored) {
        }
        boolean daily = d <= 1;
        int v = daily ? View.VISIBLE : View.GONE;
        if (dayLabel != null) dayLabel.setVisibility(v);
        if (dayRow1 != null) dayRow1.setVisibility(v);
        if (dayRow2 != null) dayRow2.setVisibility(v);
    }

    /** One row of weekday pills; a short row keeps an empty slot so both rows line up. */
    private LinearLayout dayRow(int from, int to, boolean padSlot) {
        LinearLayout row = Ui.row(host);
        for (int i = from; i < to; i++) {
            final int bit = DAY_BITS[i];
            // 11.5sp, not 12.5: «خميس» at 12.5sp is 38.8dp and the slot is 37.1dp wide.
            TextView b = Ui.text(host, DAY_NAMES[i], 11.5f, Ui.MUTED, true);
            b.setGravity(Gravity.CENTER);
            b.setSingleLine(true);
            b.setBackground(Ui.bg(Ui.CARD2, 11, host));
            // The chip's height comes from its own line box (min 48dp) instead of a fixed 44dp.
            // 32dp of vertical padding inside that box left 12dp for the glyphs, which cut the
            // tails of س and ي — «خميس» read as «خمس,» and «أتنين» as «اتن:».
            b.setPadding(0, Ui.dp(host, 12), 0, Ui.dp(host, 12));
            b.setMinHeight(Ui.dp(host, 48));
            b.setIncludeFontPadding(true);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    weekdays ^= (1 << bit);
                    paintDays();
                }
            });
            dayBtns[i] = b;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMarginStart(Ui.dp(host, 8));
            lp.setMarginEnd(Ui.dp(host, 8));
            row.addView(b, lp);
        }
        if (padSlot) {
            View pad = new View(host);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 1, 1f);
            lp.setMarginStart(Ui.dp(host, 8));
            lp.setMarginEnd(Ui.dp(host, 8));
            row.addView(pad, lp);
        }
        return row;
    }

    /**
     * The one question a unit change deserves. Nothing is written until he answers: staying with
     * the same number under the new unit is a real choice, and so is setting it again.
     */
    private void askUnitChange(final Model.Med existing, final String from, final double bal,
                               final String to) {
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle("الوحدة اتغيرت")
                .setMessage("الرصيد دلوقتي " + Ui.qty(bal) + " " + from
                        + ".\nتحب الرقم يفضل " + Ui.qty(bal) + " " + to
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
                        // Nothing is saved: the balance box is waiting for the new number.
                        if (balance != null) {
                            balance.requestFocus();
                            balance.selectAll();
                        }
                        if (addHint != null) {
                            addHint.setText("الوحدة بقت " + to + ". اكتب الرصيد بالوحدة الجديدة.");
                            addHint.setVisibility(View.VISIBLE);
                        }
                    }
                })
                .show();
    }

    /** The strip size is the one number the conversion needs, so it is asked for here. */
    private void askStripSize() {
        host.toast("اكتب الأول كام قرص في الشريط");
        if (tabs != null) {
            tabs.requestFocus();
            tabs.setBackground(Ui.stroke(Ui.FIELD, 12, Ui.WARN, 2, host));
        }
        if (addHint != null) {
            addHint.setText("محتاج أعرف كام قرص في الشريط عشان أحوّل الكمية.");
            addHint.setVisibility(View.VISIBLE);
        }
    }

    private void paintAddUnit() {
        if (unitBtns == null || unitBtns[0] == null) return;
        boolean liquid = Units.isLiquid(medUnit);
        String[] names = {medUnit, "علبة", "شريط"};
        for (int i = 0; i < 3; i++) {
            TextView t = unitBtns[i];
            t.setText(names[i]);
            // A bottle has no box and no strip: for a liquid only the medicine's own unit is left.
            t.setVisibility(i > 0 && liquid ? View.GONE : View.VISIBLE);
            boolean on = i == addUnit;
            t.setBackground(Ui.bg(on ? Ui.ACCENT : Ui.CARD2, 12, host));
            t.setTextColor(on ? Ui.ON_ACCENT : Ui.TEXT);
        }
        if (addUnit > 0 && liquid) addUnit = 0;
        if (balUnitView != null) balUnitView.setText(medUnit);
        if (packBox != null) packBox.setVisibility(liquid ? View.GONE : View.VISIBLE);
        paintUnitChips();
    }

    /** The medicine's unit chips, with the chosen one filled. */
    private void paintUnitChips() {
        for (int row = 0; row < 2; row++) {
            if (unitChipBtns[row] == null || unitChipBtns[row][0] == null) continue;
            for (int i = 0; i < 3; i++) {
                String name = Units.ALL[row * 3 + i];
                boolean on = name.equals(medUnit);
                unitChipBtns[row][i].setBackground(Ui.bg(on ? Ui.ACCENT : Ui.CARD2, 12, host));
                unitChipBtns[row][i].setTextColor(on ? Ui.ON_ACCENT : Ui.TEXT);
            }
        }
    }

    /** Says what to do instead of quietly converting the wrong thing. */
    private void askLiquid() {
        host.toast("الدوا ده بالسوائل، اكتب الكمية بوحدته");
        if (addHint != null) {
            addHint.setText("السوائل بتتسجل بالمل أو بالنقطة. اختار وحدة الدوا واكتب الكمية.");
            addHint.setVisibility(View.VISIBLE);
        }
    }

    private void paintKind() {
        paintKind(null);
    }

    private void paintKind(TextView hintView) {
        if (kindBtns[0] == null) return;
        for (int i = 0; i < 3; i++) {
            boolean on = i == kind;
            kindBtns[i].setBackground(Ui.bg(on ? Ui.ACCENT : Ui.CARD2, 12, host));
            kindBtns[i].setTextColor(on ? Ui.ON_ACCENT : Ui.TEXT);
        }
        boolean scheduled = kind == 0;
        // A dose taken as needed, or once, has no repeating anything: the interval, the hours
        // and the reminder times are not hidden one by one, the whole block goes.
        if (schedBox != null) schedBox.setVisibility(scheduled ? View.VISIBLE : View.GONE);
        if (onceNote != null) {
            onceNote.setVisibility(scheduled ? View.GONE : View.VISIBLE);
            onceNote.setText(kind == 2
                    ? "دوا بيتاخد مرة واحدة. اكتب الاسم والكمية وخلاص: مفيش مواعيد ومفيش تنبيه."
                    : "دوا بيتاخد عند اللزوم. اكتب الاسم والكمية وخلاص: مفيش مواعيد ومفيش تنبيه.");
        }
        if (hintView != null) {
            hintView.setText(kind == 0
                    ? "بمواعيد وتنبيهات، وبيظهر في جرعات النهارده وفي المخزن كمان."
                    : "من غير مواعيد: بيتسجل في المخزن والسجل ومش بيتحسب جرعة فايتة.");
        }
    }

    private void paintFood() {
        if (foodBtns[0] == null) return;
        for (int i = 0; i < 3; i++) {
            boolean on = i == food;
            foodBtns[i].setBackground(Ui.bg(on ? Ui.ACCENT : Ui.CARD2, 12, host));
            foodBtns[i].setTextColor(on ? Ui.ON_ACCENT : Ui.TEXT);
        }
    }

    private void paintMode() {
        if (modeBtns[0] == null) return;
        for (int i = 0; i < 2; i++) {
            boolean on = i == mode;
            modeBtns[i].setBackground(Ui.bg(on ? Ui.ACCENT : Ui.CARD2, 12, host));
            modeBtns[i].setTextColor(on ? Ui.ON_ACCENT : Ui.TEXT);
        }
        hoursWrap.setVisibility(mode == 1 ? View.VISIBLE : View.GONE);
    }

    private void paintDays() {
        for (int i = 0; i < 7; i++) {
            if (dayBtns[i] == null) continue;
            boolean on = (weekdays & (1 << DAY_BITS[i])) != 0;
            dayBtns[i].setBackground(Ui.bg(on ? Ui.ACCENT : Ui.CARD2, 11, host));
            dayBtns[i].setTextColor(on ? Ui.ON_ACCENT : Ui.MUTED);
        }
    }

    private void paintExpiry() {
        expiryBtn.setText(expiry.length() >= 10
                ? "تاريخ الانتهاء: " + Sched.prettyDay(expiry)
                : "تاريخ الانتهاء (دوس تختار، دوسة طويلة تمسح)");
        openedBtn.setText(openedAt.length() >= 10
                ? "اتفتحت: " + Sched.prettyDay(openedAt)
                : "تاريخ فتح العلبة (للشراب)");
    }

    private void pickExpiry() {
        Calendar c = Calendar.getInstance();
        long ms = Sched.parse(expiry);
        if (ms > 0) c.setTimeInMillis(ms);
        new DatePickerDialog(host, Ui.dialogTheme(host), new DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(DatePicker v, int y, int m, int day) {
                Calendar cc = Calendar.getInstance();
                cc.set(y, m, day, 0, 0, 0);
                cc.set(Calendar.MILLISECOND, 0);
                expiry = Sched.day(cc.getTimeInMillis());
                paintExpiry();
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void pickOpened() {
        Calendar c = Calendar.getInstance();
        long ms = Sched.parse(openedAt);
        if (ms > 0) c.setTimeInMillis(ms);
        new DatePickerDialog(host, Ui.dialogTheme(host), new DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(DatePicker v, int y, int m, int day) {
                Calendar cc = Calendar.getInstance();
                cc.set(y, m, day, 0, 0, 0);
                cc.set(Calendar.MILLISECOND, 0);
                openedAt = Sched.day(cc.getTimeInMillis());
                paintExpiry();
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void paintStart() {
        startBtn.setText(Sched.prettyDay(startDate));
    }

    private void paintDoctor() {
        if (doctorId == 0) {
            doctorBtn.setText("بدون دكتور");
            return;
        }
        for (Model.Doctor doc : doctors) {
            if (doc.id == doctorId) {
                doctorBtn.setText(doc.name + (doc.specialty.length() > 0 ? " · " + doc.specialty : ""));
                return;
            }
        }
        doctorBtn.setText("بدون دكتور");
    }

    private void pickDoctor() {
        final List<String> names = new ArrayList<String>();
        names.add("بدون دكتور");
        for (Model.Doctor doc : doctors) names.add(doc.name);
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle("الدكتور")
                .setItems(names.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dlg, int which) {
                        doctorId = which == 0 ? 0 : doctors.get(which - 1).id;
                        paintDoctor();
                    }
                })
                .show();
    }

    private void pickStart() {
        Calendar c = Calendar.getInstance();
        long ms = Sched.parse(startDate);
        if (ms > 0) c.setTimeInMillis(ms);
        new DatePickerDialog(host, Ui.dialogTheme(host), new DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(DatePicker v, int y, int m, int day) {
                Calendar cc = Calendar.getInstance();
                cc.set(y, m, day, 0, 0, 0);
                cc.set(Calendar.MILLISECOND, 0);
                startDate = Sched.day(cc.getTimeInMillis());
                paintStart();
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void pickTime() {
        Calendar c = Calendar.getInstance();
        new TimePickerDialog(host, Ui.dialogTheme(host), new TimePickerDialog.OnTimeSetListener() {
            @Override
            public void onTimeSet(TimePicker v, int h, int m) {
                Model.Time t = new Model.Time();
                t.hour = h;
                t.minute = m;
                times.add(t);
                paintTimes();
            }
        }, c.get(Calendar.HOUR_OF_DAY), 0, true).show();
    }

    /** Each time owns a row: the time on one side, «حذف» on the other, never on top of each other. */
    private void paintTimes() {
        timesBox.removeAllViews();
        for (int i = 0; i < times.size(); i++) {
            final int idx = i;
            Model.Time t = times.get(i);
            LinearLayout row = Ui.row(host);
            row.setBackground(Ui.bg(Ui.FIELD, 12, host));
            row.setPadding(Ui.dp(host, 16), 0, Ui.dp(host, 16), 0);
            // The time owns the whole middle of the row and is pinned to the right edge of it;
            // «حذف» gets its own fixed slot on the far side with a margin between them, so the
            // two can never touch however the row is measured.
            TextView tv = Ui.text(host, Sched.h12(t.hour, t.minute), 15.5f, Ui.TEXT, true);
            tv.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
            row.addView(tv, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            TextView del = Ui.text(host, "حذف", 13, Ui.BAD, true);
            del.setGravity(Gravity.CENTER_VERTICAL);
            del.setSingleLine(true);
            del.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (idx < times.size()) times.remove(idx);
                    paintTimes();
                }
            });
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT);
            dlp.setMarginStart(Ui.dp(host, 16));
            row.addView(del, dlp);
            timesBox.addView(row, rowLp(56, 8));
        }
    }

    private static boolean equal(String a, String b) {
        return (a == null ? "" : a).equals(b == null ? "" : b);
    }

    private static int num(EditText e) {
        try {
            return Integer.parseInt(e.getText().toString().trim());
        } catch (Throwable t) {
            return 0;
        }
    }

    /**
     * A number field's value. An empty or unreadable box keeps what the record already had:
     * clearing a field is never a way to set a number to zero by accident.
     */
    private static int numKeep(EditText e, int fallback) {
        String raw = e.getText().toString().trim();
        if (raw.length() == 0) return fallback;
        try {
            return Integer.parseInt(raw);
        } catch (Throwable t) {
            return fallback;
        }
    }

    private void save() {
        String n = name.getText().toString().trim();
        if (n.length() == 0) {
            host.toast("اكتب اسم الدوا");
            return;
        }
        // What the record says now, read before anything on it is overwritten.
        final double wasBalance = med == null ? 0 : med.inventoryLeft;
        final String wasUnit = med == null ? "" : Units.base(med.unit);
        final int wasStrips = med == null ? 0 : med.packStrips;
        final int wasTabs = med == null ? 0 : med.packTabs;
        final int wasThreshold = med == null ? 7 : med.threshold;
        final int wasDuration = med == null ? 0 : med.durationDays;
        final int wasEveryDays = med == null ? 1 : med.everyDays;
        final int wasEveryHours = med == null ? 8 : med.everyHours;
        final int wasMissedWin = med == null ? 120 : med.missedWindowMin;
        final int wasMinGap = med == null ? 0 : med.minGapMin;
        savedEveryDays = med == null ? -1 : med.everyDays;
        savedTaper = med == null ? "" : med.taperPlan;
        savedDose = med == null ? "" : med.dose;

        Model.Med m = med == null ? new Model.Med() : med;
        m.name = n;
        m.unit = medUnit;
        m.dose = dose.getText().toString().trim();
        m.useFor = useForField == null ? "" : useForField.getText().toString().trim();
        m.mode = mode;
        int hrs = numKeep(hours, wasEveryHours);
        m.everyHours = Math.max(1, hrs == 0 ? 8 : hrs);
        m.weekdays = weekdays == 0 ? 127 : weekdays;
        m.startDate = startDate;
        m.durationDays = Math.max(0, numKeep(duration, wasDuration));
        m.endDate = "";
        if (m.durationDays > 0) {
            long s = Sched.parse(m.startDate);
            if (s > 0) {
                m.endDate = Sched.day(s + (m.durationDays - 1L) * 24L * 3600L * 1000L);
            }
        }
        m.packStrips = Math.max(0, numKeep(strips, wasStrips));
        m.packTabs = Math.max(0, numKeep(tabs, wasTabs));
        int perBox = m.packStrips * m.packTabs;
        int perStrip = m.packTabs;
        int typedAmount = Math.max(0, num(addAmount));
        boolean liquid = Units.isLiquid(medUnit);
        int add = 0;
        if (typedAmount > 0) {
            if (addUnit == 0) {
                // In the medicine's own unit: nothing to convert, whether that is a tablet,
                // a capsule or a millilitre.
                add = typedAmount;
            } else if (addUnit == 2) {
                // A strip only means something for tablets, and only once its size is known.
                if (liquid) {
                    askLiquid();
                    return;
                }
                if (perStrip <= 0) {
                    askStripSize();
                    return;
                }
                add = typedAmount * perStrip;
            } else if (addUnit == 1) {
                // A whole box: strips x tablets for tablets. A liquid would need the bottle size,
                // which this form does not have, so it is asked for in words instead of guessed.
                if (liquid) {
                    askLiquid();
                    return;
                }
                if (perBox <= 0) {
                    askStripSize();
                    return;
                }
                add = typedAmount * perBox;
            }
        }
        double typedPrice = Ui.numOf(price.getText().toString().trim());
        m.priceBox = typedPrice < 0 ? 0 : typedPrice;
        // A purchase row is logged only when whole boxes were added, because the row is priced
        // per box and the app will not invent a price for part of one. Loose tablets and strips
        // still move the balance; they just do not add a money line.
        buyBoxes = (addUnit == 0 && perBox > 0) ? typedAmount : 0;
        buyUnits = add;
        buyAmount = buyBoxes * m.priceBox;
        // The balance field is the record's own number, not a fresh one: a blank box, or a
        // number this build cannot read, keeps the balance exactly as it is. Only whole boxes
        // added above move it.
        String rawBal = balance.getText().toString().trim();
        double typed = rawBal.length() == 0 ? wasBalance : Ui.numOf(rawBal);
        if (typed < 0) typed = wasBalance;
        m.inventoryLeft = Math.max(0, typed + add);
        m.threshold = Math.max(0, numKeep(threshold, wasThreshold));
        m.stopWhenEmpty = stopEmpty.isChecked() ? 1 : 0;
        if (m.stopWhenEmpty == 1 || m.inventoryLeft > 0 || m.packStrips > 0 || m.packTabs > 0) {
            m.stockTracked = 1;
        }
        m.doctorId = doctorId;
        m.notes = notes.getText().toString().trim();
        m.active = 1;
        if (m.id == 0) m.profileId = Db.get(host).currentProfile();
        int ed = numKeep(everyDaysField, wasEveryDays);
        m.everyDays = ed < 1 ? 1 : (ed > 60 ? 60 : ed);
        m.food = food;
        int mw = numKeep(missedWinField, wasMissedWin);
        m.missedWindowMin = mw <= 0 ? 120 : mw;
        m.minGapMin = Math.max(0, numKeep(minGapField, wasMinGap));
        m.taperPlan = taperField.getText().toString().trim().replace(" ", "");
        if (m.taperPlan.length() > 0 && Sched.taperUnits(m, Sched.parse(m.startDate)) <= 0) {
            host.toast("اكتب الخطة بالشكل: أيام:وحدات;أيام:وحدات");
            return;
        }
        m.expiry = expiry;
        m.openedAt = openedAt;

        m.kind = kind;
        // Without a schedule the only way to record it is «خدت واحدة».
        if (m.kind == 1) m.asNeeded = 1;
        if (m.kind != 0) {
            // Nothing repeating is written, so nothing is planned and nothing is armed: no
            // times means Sched.ensureDoses plans no doses, and a med with no doses has no alarm.
            times.clear();
            m.mode = 0;
            m.everyHours = 0;
            m.weekdays = 0;
            m.everyDays = 1;
            m.durationDays = 0;
            m.endDate = "";
            m.missedWindowMin = 0;
            m.minGapMin = 0;
            m.taperPlan = "";
        }
        // Changing the unit under a balance that is not zero would quietly turn 8 tablets into
        // 8 millilitres. He is asked once, and only his answer lets the save through.
        if (med != null && !unitConfirmed && wasBalance > 0 && !wasUnit.equals(medUnit)) {
            askUnitChange(med, wasUnit, wasBalance, medUnit);
            return;
        }
        Db db = Db.get(host);
        Model.Version open = (m.id == 0 || m.kind == 1) ? null : db.openVersion(m.id);
        if (open != null && !Sched.sameSchedule(open, m.mode, m.everyHours, m.weekdays, times)) {
            askChangeDay(m, open);
            return;
        }
        commit(m, null);
    }

    /** The schedule itself changed: history stays, the new schedule starts on a day he picks. */
    private void askChangeDay(final Model.Med m, final Model.Version open) {
        Model.Version next = new Model.Version();
        next.mode = m.mode;
        next.everyHours = m.everyHours;
        next.weekdays = m.weekdays;
        next.times = times;
        String msg = "قبل: " + Sched.versionSummary(open, m.everyDays)
                + "\nبعد: " + Sched.versionSummary(next, m.everyDays)
                + "\n\nالجرعات اللي فاتت بتفضل زي ما هي في السجل، والجديد بيبدأ من اليوم اللي تختاره.";
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle("التغيير من النهاردة ولا من تاريخ تاني؟")
                .setMessage(msg)
                .setPositiveButton("من النهاردة", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dlg, int which) {
                        commit(m, Sched.today());
                    }
                })
                .setNeutralButton("من تاريخ تاني", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dlg, int which) {
                        pickChangeDay(m);
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void pickChangeDay(final Model.Med m) {
        Calendar c = Calendar.getInstance();
        final DatePickerDialog dlg = new DatePickerDialog(host, Ui.dialogTheme(host), new DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(DatePicker v, int y, int mo, int day) {
                Calendar cc = Calendar.getInstance();
                cc.set(y, mo, day, 0, 0, 0);
                cc.set(Calendar.MILLISECOND, 0);
                String picked = Sched.day(cc.getTimeInMillis());
                // History is never rewritten, so a schedule change can only start today or later.
                if (picked.compareTo(Sched.today()) < 0) picked = Sched.today();
                commit(m, picked);
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        dlg.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
        dlg.show();
    }

    private void commit(Model.Med m, String changeDay) {
        unitConfirmed = false; // a later save on this form asks again
        Db db = Db.get(host);
        db.saveMed(m);
        if (buyBoxes > 0) {
            db.addPurchase(m.id, m.name, buyBoxes, buyUnits, buyAmount);
            buyBoxes = 0;
        }
        if (times.isEmpty()) {
            Model.Time t = new Model.Time();
            t.hour = 9;
            times.add(t);
        }
        db.saveTimes(m.id, times);
        if (med != null) {
            // The doctor message lists what changed inside the period, with the day it changed.
            if (savedEveryDays > 0 && savedEveryDays != m.everyDays) {
                db.addEvent(m.id, m.name, "cadence", "بقى " + Sched.cadenceText(m));
            }
            if (!savedDose.equals(m.dose)) {
                db.addEvent(m.id, m.name, "dose", "من " + (savedDose.length() == 0 ? "—" : savedDose)
                        + " لـ " + (m.dose.length() == 0 ? "—" : m.dose));
            }
        }
        if (m.kind == 1) {
            // Stock only: stop the schedule, keep every recorded dose and the quantity.
            db.deletePendingFrom(m.id, Sched.today());
        } else if (changeDay != null) {
            db.applyScheduleChange(m.id, changeDay, m.mode, m.everyHours, m.weekdays, m.dose, times);
        } else if (db.openVersion(m.id) == null) {
            db.insertVersion(m.id, m.startDate.length() >= 10 ? m.startDate : Sched.today(), "",
                    m.mode, m.everyHours, m.weekdays, m.dose, times);
        } else {
            // Name, units, stock or the amount written on the dose: the schedule is untouched.
            db.setVersionDoseText(db.openVersion(m.id).id, m.dose);
        }
        if (savedEveryDays >= 0 && (savedEveryDays != m.everyDays || !equal(savedTaper, m.taperPlan))) {
            // Only future plans are rewritten: every dose already taken, missed or skipped stays.
            db.deletePendingFrom(m.id, Sched.today());
        }
        Sched.ensureDoses(host, m);
        if (changeDay != null) db.dropPastPending(m.id, changeDay);
        Alarm.schedule(host);
        Widget.refresh(host);
        d.dismiss();
        host.toast("اتحفظ: " + m.name);
        if (onDone != null) onDone.run();
    }

    /**
     * Text off a photo of the box. The app only reads the letters; which line is the name is his
     * call, and the field stays editable afterwards.
     */
    private void readFromPhoto() {
        if (!Ocr.available(host)) {
            host.toast("التعرف على النص مش متاح على الجهاز ده، اكتب الاسم بنفسك");
            return;
        }
        try {
            android.content.ContentValues v = new android.content.ContentValues();
            v.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "dawaya_ocr.jpg");
            v.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            android.net.Uri target = host.getContentResolver()
                    .insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            if (target == null) {
                host.toast("مش قدر يجهز صورة");
                return;
            }
            host.askPhoto(new MainActivity.PhotoSink() {
                @Override
                public void onPhoto(android.net.Uri uri) {
                    try {
                        java.io.File out = new java.io.File(host.getCacheDir(), "ocr.jpg");
                        java.io.InputStream in = host.getContentResolver().openInputStream(uri);
                        java.io.FileOutputStream os = new java.io.FileOutputStream(out);
                        byte[] buf = new byte[64 * 1024];
                        int n;
                        while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                        in.close();
                        os.close();
                        showRead(out.getAbsolutePath());
                    } catch (Throwable t) {
                        host.toast("مش قدر يقرا الصورة");
                    }
                }
            }, target);
        } catch (Throwable t) {
            host.toast("مش قدر يفتح الكاميرا");
        }
    }

    private void showRead(String path) {
        final List<String> lines = Ocr.lines(host, path);
        if (lines.isEmpty()) {
            host.toast("مقدرتش أقرا حاجة من الصورة، اكتب الاسم بنفسك");
            return;
        }
        final String[] items = lines.toArray(new String[0]);
        new AlertDialog.Builder(host, Ui.dialogTheme(host))
                .setTitle("اللي اتقرا من الصورة")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dlg, int which) {
                        name.setText(items[which]);
                        name.setSelection(name.getText().length());
                        host.toast("راجع الاسم والجرعة قبل الحفظ");
                    }
                })
                .setNegativeButton("أكتبها بنفسي", null)
                .show();
    }

    /** Up to six names he has used before that match what he is typing. */
    private void paintSuggest(LinearLayout row, String typed) {
        row.removeAllViews();
        if (typed.length() < 2) {
            row.setVisibility(View.GONE);
            return;
        }
        java.util.List<Model.Med> hits = Db.get(host).nameSuggestions(typed,
                med == null ? 0 : med.id, 6);
        if (hits.isEmpty()) {
            row.setVisibility(View.GONE);
            return;
        }
        row.setVisibility(View.VISIBLE);
        for (int i = 0; i < hits.size(); i++) {
            final Model.Med h = hits.get(i);
            TextView b = Ui.pill(host, h.name, Ui.CARD2, Ui.TEXT, 11.5f);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    name.setText(h.name);
                    name.setSelection(h.name.length());
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.setMarginStart(Ui.dp(host, 8));
            row.addView(b, lp);
        }
    }
}
