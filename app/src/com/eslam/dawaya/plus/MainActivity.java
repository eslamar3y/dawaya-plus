package com.eslam.dawaya.plus;

import android.app.Activity;
import android.app.AlarmManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {

    private static final String[] NAMES = new String[]{
            "\u0627\u0644\u0646\u0647\u0627\u0631\u062f\u0647", "\u0627\u0644\u0623\u062f\u0648\u064a\u0629",
            "\u0627\u0644\u0645\u062e\u0632\u0646", "\u0627\u0644\u0633\u062c\u0644",
            "\u0627\u0644\u0645\u0632\u064a\u062f"};

    private static final int[] ICONS = new int[]{
            R.drawable.nav_today, R.drawable.nav_meds, R.drawable.nav_box,
            R.drawable.nav_hist, R.drawable.nav_more};

    private GlassBar navGlass;
    private LinearLayout navBar;
    /** The one thing that moves when a tab changes: a rounded plate under the open tab. */
    private View navPill;
    private LinearLayout[] items;
    private FrameLayout content;
    private TodayScreen today;
    private MedsScreen meds;
    private CabinetScreen cabinet;
    private HistoryScreen history;
    private MoreScreen more;
    private MedHistoryScreen medHistory;
    private boolean detail = false;
    /** The tab the detail page was opened from, so back lands where he came from. */
    private int detailFrom = 1;
    /** The two views a shared-element transition puts over the screens, kept so they can be cleared. */
    private View ghostView;
    private View scrimView;
    private TextView[] tabs;
    private ImageView[] icons;
    private View splash;
    private FrameLayout shell;
    private LinearLayout undoBar;
    private final Handler undoHandler = new Handler(Looper.getMainLooper());
    private android.content.BroadcastReceiver screenRx;
    private boolean gateShowing = false;

    // ---- fast resume: the screens in memory stay as they are until something really changes
    /** The screens were built for this process and nothing has invalidated them since. */
    private boolean built = false;
    /** Something changed behind our back (a dose became due, an alarm fired). */
    private volatile boolean dirty = true;
    /** When the app last went to the background, so a short hop back skips the rebuild. */
    private long leftAt = 0;
    /** The day the screens were built for; a new day means new doses to plan. */
    private String builtDay = "";
    /** Away longer than this and we re-read: doses move on and days turn over without us. */
    private static final long WARM_WINDOW_MS = 60L * 1000L;

    /** The visible instance, so a background alarm can mark the cached screens stale. */
    static volatile MainActivity live = null;

    /** Called from the alarm receiver when the data behind the screens has moved. */
    static void dataChanged() {
        MainActivity a = live;
        if (a != null) a.dirty = true;
    }

    /** A form that wants one photo back (the box, to read its name off). */
    static final int REQ_PHOTO = 702;
    interface PhotoSink {
        void onPhoto(android.net.Uri uri);
    }
    private PhotoSink photoSink;
    private android.net.Uri photoTarget;

    private static final int REQ_PHOTO_PERM = 703;

    void askPhoto(PhotoSink sink, android.net.Uri target) {
        // Before Android 10 the camera app needs the storage permission to write the picture.
        if (Build.VERSION.SDK_INT < 29
                && checkSelfPermission("android.permission.WRITE_EXTERNAL_STORAGE")
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            photoSink = sink;
            photoTarget = target;
            requestPermissions(new String[]{"android.permission.WRITE_EXTERNAL_STORAGE"}, REQ_PHOTO_PERM);
            return;
        }
        photoSink = sink;
        photoTarget = target;
        try {
            android.content.Intent i = new android.content.Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
            i.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, target);
            startActivityForResult(i, REQ_PHOTO);
        } catch (Throwable t) {
            photoSink = null;
            toast("مش قدر يفتح الكاميرا");
        }
    }
    private int current = 0;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.apply(this);
        Notify.channels(this);
        Sched.ensureAll(this);
        styleWindow();

        // The screen going off counts as leaving. The return is watched too: on many devices the
        // screen going off does not stop the activity, so nothing re-arms the gate unless the
        // screen-on event is caught here as well.
        try {
            android.content.IntentFilter sf = new android.content.IntentFilter();
            sf.addAction(Intent.ACTION_SCREEN_OFF);
            sf.addAction(Intent.ACTION_USER_PRESENT);
            screenRx = new android.content.BroadcastReceiver() {
                @Override
                public void onReceive(android.content.Context c, Intent i) {
                    if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                        Lock.onScreenOff(MainActivity.this);
                    } else {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                guardLock();
                            }
                        });
                    }
                }
            };
            registerReceiver(screenRx, sf);
        } catch (Throwable ignored) {
        }

        shell = new FrameLayout(this);
        shell.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        shell.setBackgroundColor(Ui.BG);

        content = new FrameLayout(this);
        shell.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // The bar floats over the content in a rounded pill instead of owning a strip of the screen.
        GlassBar glass = new GlassBar(this);
        // The plate that marks the open tab is a view of its own: a background on the item itself
        // cannot be animated, and a tab change is meant to move one thing, not redraw five.
        navPill = new View(this);
        navPill.setBackground(Ui.bg(Theme.dark(this) ? 0x33FFFFFF : 0x88FFFFFF, 24, this));
        FrameLayout.LayoutParams pillLp = new FrameLayout.LayoutParams(0, 0);
        glass.addView(navPill, pillLp);
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        glass.addView(bar, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        tabs = new TextView[NAMES.length];
        icons = new ImageView[NAMES.length];
        items = new LinearLayout[NAMES.length];
        for (int i = 0; i < NAMES.length; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));

            ImageView ic = Ui.icon(this, ICONS[i], Ui.MUTED, 21);
            item.addView(ic);
            TextView t = Ui.text(this, NAMES[i], 10.5f, Ui.MUTED, true);
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setPadding(0, Ui.dp(this, 8), 0, 0);
            item.addView(t);

            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    show(idx);
                }
            });
            icons[i] = ic;
            tabs[i] = t;
            items[i] = item;
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) ilp.setMarginStart(Ui.dp(this, 8));
            bar.addView(item, ilp);
        }
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 70));
        glp.gravity = Gravity.BOTTOM;
        glp.setMargins(Ui.dp(this, 14), 0, Ui.dp(this, 14), Ui.dp(this, 14));
        shell.addView(glass, glp);
        glass.setSource(content);
        navGlass = glass;
        navBar = bar;


        today = new TodayScreen(this);
        meds = new MedsScreen(this);
        cabinet = new CabinetScreen(this);
        history = new HistoryScreen(this);
        more = new MoreScreen(this);
        medHistory = new MedHistoryScreen(this);
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        content.addView(today, new FrameLayout.LayoutParams(flp));
        content.addView(meds, new FrameLayout.LayoutParams(flp));
        content.addView(cabinet, new FrameLayout.LayoutParams(flp));
        content.addView(history, new FrameLayout.LayoutParams(flp));
        content.addView(more, new FrameLayout.LayoutParams(flp));
        content.addView(medHistory, new FrameLayout.LayoutParams(flp));
        medHistory.setVisibility(View.GONE);
        show(0);

        if (b == null) shell.addView(splashView(), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(shell);
        live = this;

        if (Lock.needsGate(this)) content.setVisibility(View.INVISIBLE);

        if (Build.VERSION.SDK_INT >= 33) {
            try {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 21);
            } catch (Throwable ignored) {
            }
        }
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
                if (am != null && !am.canScheduleExactAlarms()) {
                    boolean asked = getSharedPreferences("dawaya", 0).getBoolean("exact_asked", false);
                    if (!asked) {
                        getSharedPreferences("dawaya", 0).edit().putBoolean("exact_asked", true).apply();
                        startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:" + getPackageName())));
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        Alarm.schedule(this);
        Widget.refresh(this);

        // A tap on a day in the week widget lands on the log, which is the only screen that shows
        // more than one day. There is no single-day screen to open yet.
        String fromWidget = getIntent() == null ? null : getIntent().getStringExtra("day");
        if (fromWidget != null && fromWidget.length() >= 10) show(3);
    }

    private View splashView() {
        FrameLayout f = new FrameLayout(this);
        f.setBackgroundColor(Ui.BG);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher_fg);
        col.addView(logo, new LinearLayout.LayoutParams(Ui.dp(this, 190), Ui.dp(this, 190)));

        TextView tag = Ui.text(this, "\u0645\u0648\u0627\u0639\u064a\u062f \u0623\u062f\u0648\u064a\u062a\u0643 .. \u0641\u064a \u0648\u0642\u062a\u0647\u0627",
                15, Ui.MUTED, true);
        tag.setGravity(Gravity.CENTER);
        tag.setPadding(0, Ui.dp(this, 16), 0, 0);
        col.addView(tag);

        f.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));
        splash = f;
        f.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (splash == null) return;
                splash.animate().alpha(0f).setDuration(260)
                        .setInterpolator(Ui.ease()).withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        if (splash != null && splash.getParent() instanceof ViewGroup) {
                            ((ViewGroup) splash.getParent()).removeView(splash);
                        }
                        splash = null;
                    }
                });
            }
        }, 600);
        return f;
    }

    private void styleWindow() {
        try {
            getWindow().setStatusBarColor(Ui.BG);
            getWindow().setNavigationBarColor(Ui.CARD);
            int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Theme.dark(this)) flags = 0;
            if (Build.VERSION.SDK_INT >= 26) {
                if (!Theme.dark(this)) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            getWindow().getDecorView().setSystemUiVisibility(flags);
        } catch (Throwable ignored) {
        }
    }

    void applyTheme() {
        Ui.apply(this);
        recreate();
    }

    @Override
    protected void onStart() {
        super.onStart();
        // A delay mode that has run out locks here, before anything is drawn.
        Lock.onReturn(this);
        guardLock();
    }

    /**
     * Cover the app and show the lock screen, before any content is drawn.
     *
     * Checked on every start and every resume, and again when the phone wakes up, so the gate
     * cannot be missed just because the screen going off never stopped the activity.
     */
    void guardLock() {
        if (gateShowing) return;
        if (!Lock.needsGate(this)) return;
        Lock.consumeGate();
        gateShowing = true;
        if (content != null) content.setVisibility(View.INVISIBLE);
        startActivityForResult(new Intent(this, LockActivity.class), Lock.REQ_LOCK);
    }

    @Override
    protected void onStop() {
        super.onStop();
        Lock.onLeave(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        guardLock();
        if (content != null && content.getVisibility() == View.VISIBLE) {
            long away = leftAt == 0 ? Long.MAX_VALUE : System.currentTimeMillis() - leftAt;
            leftAt = 0;
            boolean stale = !built || dirty || away > WARM_WINDOW_MS
                    || !Sched.today().equals(builtDay);
            if (stale) {
                refreshAll();
            } else {
                // He came back after a few seconds: the screens on screen are the screens he
                // left, with their scroll position and any open sheet untouched.
                android.util.Log.d("dawaya", "warm resume after " + away + " ms: nothing re-read");
            }
        }
        if (navGlass != null) navGlass.refresh();
    }

    @Override
    protected void onPause() {
        super.onPause();
        leftAt = System.currentTimeMillis();
    }

    @Override
    protected void onDestroy() {
        if (live == this) live = null;
        try {
            if (screenRx != null) unregisterReceiver(screenRx);
        } catch (Throwable ignored) {
        }
        screenRx = null;
        super.onDestroy();
    }

    void refreshAll() {
        long t0 = SystemClock.uptimeMillis();
        int v0 = Ui.viewCount();
        Sched.ensureAll(this);
        today.refresh();
        meds.refresh();
        cabinet.refresh();
        history.refresh();
        more.refresh();
        if (detail && medHistory != null) medHistory.refresh();
        Alarm.schedule(this);
        Widget.refresh(this);
        built = true;
        dirty = false;
        builtDay = Sched.today();
        android.util.Log.d("dawaya", "refreshAll: " + (Ui.viewCount() - v0) + " views, "
                + (SystemClock.uptimeMillis() - t0) + " ms");
    }

    /** A tab change never slides: the content fades in and only the plate moves. */
    private void show(int idx) {
        show(idx, idx > current);
    }

    private void show(int idx, boolean forward) {
        final int was = current;
        current = idx;
        detail = false;
        hideUndoBar();

        View in = screenAt(idx);
        View out = screenAt(was);
        boolean animate = out != null && in != null && out != in && out.getVisibility() == View.VISIBLE;
        resetScreens();
        clearTransition();

        if (medHistory != null) medHistory.setVisibility(View.GONE);
        today.setVisibility(idx == 0 ? View.VISIBLE : View.GONE);
        meds.setVisibility(idx == 1 ? View.VISIBLE : View.GONE);
        cabinet.setVisibility(idx == 2 ? View.VISIBLE : View.GONE);
        history.setVisibility(idx == 3 ? View.VISIBLE : View.GONE);
        more.setVisibility(idx == 4 ? View.VISIBLE : View.GONE);

        if (animate) {
            // Both pages are on screen for one short beat: the old one fades out where it stands
            // and the new one fades in on top of it. Nothing slides sideways.
            out.setVisibility(View.VISIBLE);
            out.animate().alpha(0f).setDuration(120).setInterpolator(Ui.ease())
                    .withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            out.setAlpha(1f);
                            out.setVisibility(View.GONE);
                        }
                    }).start();
            in.setAlpha(0f);
            in.animate().alpha(1f).setDuration(200).setInterpolator(Ui.ease()).start();
        }

        for (int i = 0; i < tabs.length; i++) {
            boolean on = i == idx;
            tabs[i].setTextColor(on ? Ui.ACCENT_INK : Ui.MUTED);
            icons[i].setColorFilter(on ? Ui.ACCENT : Ui.MUTED);
        }
        movePill(idx);
        // The screen behind the glass just changed; take a fresh picture of it.
        if (navGlass != null) navGlass.refresh();
        refreshAll();
    }

    /** Any fade still running is stopped and every page goes back to plain, opaque and in place. */
    private void resetScreens() {
        View[] all = {today, meds, cabinet, history, more};
        for (View v : all) {
            if (v == null) continue;
            v.animate().cancel();
            v.setAlpha(1f);
            v.setTranslationX(0f);
        }
    }

    /** A transition that was interrupted must not leave a ghost card or a grey film behind. */
    private void clearTransition() {
        if (ghostView != null) {
            remove(ghostView);
            ghostView = null;
        }
        if (scrimView != null) {
            remove(scrimView);
            scrimView = null;
        }
    }

    private View screenAt(int idx) {
        if (idx == 0) return today;
        if (idx == 1) return meds;
        if (idx == 2) return cabinet;
        if (idx == 3) return history;
        if (idx == 4) return more;
        return null;
    }

    private boolean pillPlaced = false;

    /** Slide the plate under the open tab; nothing else in the bar moves. */
    private void movePill(final int idx) {
        if (navPill == null || navBar == null || items == null || items[idx] == null) return;
        final View item = items[idx];
        if (item.getWidth() == 0) {
            // The bar has not been measured yet (first draw): ask again once it has.
            item.post(new Runnable() {
                @Override
                public void run() {
                    movePill(idx);
                }
            });
            return;
        }
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) navPill.getLayoutParams();
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.width = item.getWidth();
        lp.height = item.getHeight();
        lp.leftMargin = 0;
        lp.rightMargin = 0;
        lp.topMargin = navBar.getTop() + item.getTop();
        navPill.setLayoutParams(lp);
        float target = navBar.getLeft() + item.getLeft();
        if (!pillPlaced) {
            pillPlaced = true;
            navPill.setTranslationX(target);
        } else {
            navPill.animate().translationX(target).setDuration(200)
                    .setInterpolator(Ui.ease()).start();
        }
    }

    void openMeds() {
        show(1, true);
    }

    void openCabinet() {
        show(2, true);
    }

    /** One medicine's own history, opened from its card or from a row in the log. */
    void openMed(Model.Med m) {
        openMed(m, null);
    }

    /**
     * The card he tapped becomes the page: a ghost of the card grows into the full page while the
     * list behind it drifts back and dims. The tap is answered on the first frame, and the page
     * itself is bound before the ghost lands, so nothing waits on the animation to be usable.
     */
    void openMed(Model.Med m, View card) {
        detail = true;
        detailFrom = current;
        hideUndoBar();
        final View from = meds;
        boolean canAnimate = card != null && content != null
                && content.getWidth() > 0 && card.getWidth() > 0
                && from.getVisibility() == View.VISIBLE;

        medHistory.bind(m);
        if (!canAnimate) {
            today.setVisibility(View.GONE);
            meds.setVisibility(View.GONE);
            cabinet.setVisibility(View.GONE);
            history.setVisibility(View.GONE);
            more.setVisibility(View.GONE);
            medHistory.setVisibility(View.VISIBLE);
            medHistory.setAlpha(0f);
            medHistory.animate().alpha(1f).setDuration(200).setInterpolator(Ui.ease()).start();
            return;
        }

        int[] loc = new int[2];
        card.getLocationInWindow(loc);
        int[] base = new int[2];
        content.getLocationInWindow(base);
        final int x = loc[0] - base[0];
        final int y = loc[1] - base[1];
        final int w = card.getWidth();
        final int h = card.getHeight();
        final int fullW = content.getWidth();
        final int fullH = content.getHeight();

        // The film goes on first so the growing card sits above it, not under it.
        final View scrim = new View(this);
        scrim.setBackgroundColor(0xFF000000);
        scrim.setAlpha(0f);
        content.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        scrimView = scrim;

        final View ghost = new View(this);
        ghost.setBackground(Ui.bg(Ui.CARD, 18, this));
        ghost.setElevation(Ui.dp(this, 6));
        final FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(w, h);
        glp.leftMargin = x;
        glp.topMargin = y;
        content.addView(ghost, glp);
        ghostView = ghost;

        // The card that was tapped is the ghost now; leaving a copy under it would show two.
        card.setAlpha(0f);
        // The outgoing page drifts back a little and dims: it is still there, just behind.
        final int drift = Ui.dp(this, 26);
        from.animate().translationX(drift).alpha(0.55f).setDuration(240)
                .setInterpolator(Ui.ease()).start();
        scrim.animate().alpha(0.35f).setDuration(240).start();

        android.animation.ValueAnimator va = android.animation.ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(280);
        va.setInterpolator(Ui.ease());
        va.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(android.animation.ValueAnimator a) {
                float t = (Float) a.getAnimatedValue();
                glp.leftMargin = Math.round(x * (1 - t));
                glp.topMargin = Math.round(y * (1 - t));
                glp.width = Math.round(w + (fullW - w) * t);
                glp.height = Math.round(h + (fullH - h) * t);
                ghost.setLayoutParams(glp);
            }
        });
        va.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator a) {
                today.setVisibility(View.GONE);
                cabinet.setVisibility(View.GONE);
                history.setVisibility(View.GONE);
                more.setVisibility(View.GONE);
                medHistory.setVisibility(View.VISIBLE);
                medHistory.setAlpha(0f);
                medHistory.setTranslationX(-Ui.dp(MainActivity.this, 26));
                medHistory.animate().alpha(1f).translationX(0f).setDuration(200)
                        .setInterpolator(Ui.ease()).start();
                ghost.animate().alpha(0f).setDuration(160).withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        remove(ghost);
                        remove(scrim);
                        ghostView = null;
                        scrimView = null;
                        from.setVisibility(View.GONE);
                        from.setAlpha(1f);
                        from.setTranslationX(0f);
                        card.setAlpha(1f);
                    }
                }).start();
            }
        });
        va.start();
        if (navGlass != null) navGlass.refresh();
    }

    /** Back to the full log. */
    void closeDetail() {
        final View to = screenAt(detailFrom);
        if (!detail || medHistory.getVisibility() != View.VISIBLE || to == null) {
            show(detailFrom);
            return;
        }
        detail = false;
        final int drift = Ui.dp(this, 26);
        medHistory.animate().alpha(0f).translationX(-drift).setDuration(180)
                .setInterpolator(Ui.ease()).withEndAction(new Runnable() {
                    @Override
                    public void run() {
                        medHistory.setVisibility(View.GONE);
                        medHistory.setAlpha(1f);
                        medHistory.setTranslationX(0f);
                        to.setVisibility(View.VISIBLE);
                        to.setAlpha(0f);
                        to.setTranslationX(drift);
                        to.animate().alpha(1f).translationX(0f).setDuration(220)
                                .setInterpolator(Ui.ease()).start();
                    }
                }).start();
        if (navGlass != null) navGlass.refresh();
    }

    private void remove(View v) {
        try {
            if (v != null && v.getParent() instanceof ViewGroup) {
                ((ViewGroup) v.getParent()).removeView(v);
            }
        } catch (Throwable ignored) {
        }
    }

    /** Short-lived bar with an undo action, so a wrong tap is one tap away from being reverted. */
    void showUndo(String text, final Runnable action) {
        try {
            hideUndoBar();
            final LinearLayout bar = new LinearLayout(this);
            bar.setOrientation(LinearLayout.HORIZONTAL);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            bar.setBackground(Ui.bg(0xFF0B2545, 14, this));
            int p = Ui.dp(this, 16);
            bar.setPadding(p, Ui.dp(this, 8), p, Ui.dp(this, 8));
            bar.setElevation(Ui.dp(this, 8));
            TextView label = Ui.text(this, text, 13.5f, 0xFFFFFFFF, false);
            label.setMaxLines(2);
            bar.addView(label, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView undo = Ui.text(this, "تراجع", 13.5f, 0xFF7FE3D6, true);
            undo.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
            bar.addView(undo);
            undo.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    hideUndoBar();
                    try {
                        action.run();
                    } catch (Throwable ignored) {
                    }
                }
            });
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.gravity = Gravity.BOTTOM;
            lp.setMargins(Ui.dp(this, 14), 0, Ui.dp(this, 14), Ui.dp(this, 100));
            shell.addView(bar, lp);
            undoBar = bar;
            undoHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (undoBar == bar) hideUndoBar();
                }
            }, 7000);
        } catch (Throwable ignored) {
        }
    }

    private void hideUndoBar() {
        try {
            undoHandler.removeCallbacksAndMessages(null);
            if (undoBar != null) {
                if (undoBar.getParent() != null) ((ViewGroup) undoBar.getParent()).removeView(undoBar);
                undoBar = null;
            }
        } catch (Throwable ignored) {
        }
    }

    void toast(String s) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] granted) {
        super.onRequestPermissionsResult(req, perms, granted);
        if (req != REQ_PHOTO_PERM) return;
        PhotoSink sink = photoSink;
        android.net.Uri target = photoTarget;
        photoSink = null;
        if (sink == null || target == null) return;
        if (granted.length > 0 && granted[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            askPhoto(sink, target);
        } else {
            toast("من غير إذن التخزين مش هينفع يفتح الكاميرا");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == Lock.REQ_LOCK) {
            gateShowing = false;
            if (res == RESULT_OK) {
                if (content != null) content.setVisibility(View.VISIBLE);
                refreshAll();
            } else {
                moveTaskToBack(true);
            }
            return;
        }
        if (req == REQ_PHOTO) {
            PhotoSink sink = photoSink;
            photoSink = null;
            if (sink != null && res == RESULT_OK) sink.onPhoto(photoTarget);
            return;
        }
        cabinet.onResult(req, res, data);
        more.onResult(req, res, data);
    }
}
