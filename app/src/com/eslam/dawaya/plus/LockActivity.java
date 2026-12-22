package com.eslam.dawaya.plus;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The lock screen. It draws the app name and a lock only, never any medicine data. */
public class LockActivity extends Activity {

    private TextView caption;
    private boolean busy = false;
    private boolean autoStarted = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.apply(this);
        styleWindow();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(Ui.BG);
        root.setGravity(Gravity.CENTER);
        int p = Ui.dp(this, 32);
        root.setPadding(p, p, p, p);

        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(Ui.bg(Ui.ACCENT_SOFT, 44, this));
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_lock);
        badge.addView(icon, new FrameLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44), Gravity.CENTER));
        root.addView(badge, new LinearLayout.LayoutParams(Ui.dp(this, 96), Ui.dp(this, 96)));

        TextView name = Ui.text(this, "دوايا", 22, Ui.TEXT, true);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, Ui.dp(this, 16), 0, 0);
        root.addView(name);

        TextView sub = Ui.text(this, "التطبيق مقفول", 16, Ui.MUTED, true);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, Ui.dp(this, 8), 0, 0);
        root.addView(sub);

        caption = Ui.cap(this, Lock.hasBiometrics(this)
                ? "افتح ببصمتك، أو برقم قفل الشاشة"
                : "افتح برقم قفل الشاشة");
        caption.setGravity(Gravity.CENTER);
        // Reserved height, so the failure line replaces the hint without moving the button.
        caption.setMinHeight(Ui.dp(this, 44));
        caption.setPadding(0, Ui.dp(this, 16), 0, 0);
        root.addView(caption);

        // No keypad and no PIN of its own: the phone's own lock is the only way in, and the
        // primary button says which one it will use.
        TextView open = Ui.button(this, Lock.hasBiometrics(this) ? "افتح بالبصمة" : "افتح");
        open.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                start();
            }
        });
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.topMargin = Ui.dp(this, 24);
        root.addView(open, olp);

        TextView cred = Ui.ghost(this, "استخدم رقم قفل الشاشة", Ui.ACCENT_INK);
        cred.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Lock.credential(LockActivity.this, done);
            }
        });
        root.addView(cred, Ui.wide(this, 8));

        setContentView(root);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!autoStarted) {
            autoStarted = true;
            start();
        }
    }

    private void start() {
        if (busy) return;
        busy = true;
        Lock.authenticate(this, done);
    }

    private final Lock.Done done = new Lock.Done() {
        @Override
        public void ok() {
            busy = false;
            Lock.markUnlocked();
            setResult(RESULT_OK);
            finish();
        }

        @Override
        public void failed() {
            busy = false;
            if (caption != null) caption.setText("مقدرناش نتحقق · اضغط افتح وجرب تاني");
        }
    };

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == Lock.REQ_CREDENTIAL) {
            if (res == RESULT_OK) done.ok(); else done.failed();
        }
    }

    @Override
    public void onBackPressed() {
        moveTaskToBack(true);
    }

    private void styleWindow() {
        try {
            getWindow().setStatusBarColor(Ui.BG);
            getWindow().setNavigationBarColor(Ui.BG);
            int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Theme.dark(this)) flags = 0;
            if (android.os.Build.VERSION.SDK_INT >= 26 && !Theme.dark(this)) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            getWindow().getDecorView().setSystemUiVisibility(flags);
        } catch (Throwable ignored) {
        }
    }
}
