package com.eslam.dawaya.plus;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.hardware.fingerprint.FingerprintManager;
import android.os.Build;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;

/**
 * App lock. The flag lives in memory: a fresh process counts as locked, and the app re-arms
 * whenever it leaves the foreground. Authentication is a system prompt (fingerprint where
 * available, device credential as the fallback), so nothing health related is drawn before unlock.
 */
public final class Lock {

    private static final String PREFS = "dawaya";
    private static final String KEY = "lock_on";
    private static final String LEFT_AT = "lock_left_at";
    private static final String SCREEN_OFF_SEEN = "lock_screen_off_seen";

    public static final int REQ_LOCK = 900;
    public static final int REQ_CREDENTIAL = 901;

    private static boolean locked = true;
    private static boolean gateConsumed = false;
    /** The gate has been decided once in this process. A restart alone must never mean "locked". */
    private static boolean decided = false;

    private Lock() { }

    public interface Done {
        void ok();
        void failed();
    }

    // ---------- state ----------

    public static boolean enabled(Context c) {
        return c.getSharedPreferences(PREFS, 0).getBoolean(KEY, false);
    }

    public static void set(Context c, boolean on) {
        c.getSharedPreferences(PREFS, 0).edit().putBoolean(KEY, on).apply();
        decided = true;
        if (on) lockNow(); else markUnlocked();
    }

    /**
     * Whether the app has to be covered before anything is drawn.
     *
     * A fresh process used to count as locked, so leaving the app long enough for Android to kill
     * it looked exactly like «كل مرة» whatever the user had picked. The first call in a process
     * now reads the stored mode and the stored leave time, and only that decides.
     */
    public static boolean needsGate(Context c) {
        if (!enabled(c)) return false;
        if (!decided) {
            decided = true;
            if (coldStartLock(c)) lockNow(); else markUnlocked();
            c.getSharedPreferences(PREFS, 0).edit().putBoolean(SCREEN_OFF_SEEN, false).apply();
        }
        return locked && !gateConsumed;
    }

    private static boolean coldStartLock(Context c) {
        int mode = relock(c);
        if (mode == RELOCK_EVERY) return true;
        android.content.SharedPreferences p = c.getSharedPreferences(PREFS, 0);
        if (mode == RELOCK_SCREEN_OFF) return p.getBoolean(SCREEN_OFF_SEEN, false);
        long wait = mode == RELOCK_1MIN ? 60000L : 300000L;
        long leftAt = p.getLong(LEFT_AT, 0);
        return leftAt > 0 && System.currentTimeMillis() - leftAt >= wait;
    }

    public static void consumeGate() {
        gateConsumed = true;
    }

    public static void markUnlocked() {
        locked = false;
        gateConsumed = true;
    }

    public static void lockNow() {
        locked = true;
        gateConsumed = false;
    }

    // ---------- when it re-locks ----------

    private static final String RELOCK = "relock";
    /** Every time the app leaves the foreground. */
    public static final int RELOCK_EVERY = 0;
    /** Only when the screen turns off. */
    public static final int RELOCK_SCREEN_OFF = 1;
    /** After a minute away. */
    public static final int RELOCK_1MIN = 2;
    /** After five minutes away. */
    public static final int RELOCK_5MIN = 3;

    public static int relock(Context c) {
        return c.getSharedPreferences(PREFS, 0).getInt(RELOCK, RELOCK_SCREEN_OFF);
    }

    public static void setRelock(Context c, int mode) {
        c.getSharedPreferences(PREFS, 0).edit().putInt(RELOCK, mode).apply();
    }

    public static String relockLabel(int mode) {
        if (mode == RELOCK_EVERY) return "كل مرة";
        if (mode == RELOCK_1MIN) return "بعد دقيقة";
        if (mode == RELOCK_5MIN) return "بعد 5 دقايق";
        return "لما الشاشة تطفي";
    }

    private static long leftAt = 0;

    /** The app left the foreground. */
    public static void onLeave(Context c) {
        if (!enabled(c)) return;
        leftAt = System.currentTimeMillis();
        // The time is stored as well: if the process dies while the app is away, the mode still
        // has to be able to tell a one minute absence from a five minute one on the way back.
        c.getSharedPreferences(PREFS, 0).edit().putLong(LEFT_AT, leftAt).apply();
        if (relock(c) == RELOCK_EVERY) lockNow();
    }

    /** The app is back: a delay mode that has run out locks before anything is shown. */
    public static void onReturn(Context c) {
        if (!enabled(c) || leftAt == 0) return;
        int mode = relock(c);
        long wait = mode == RELOCK_1MIN ? 60000L : mode == RELOCK_5MIN ? 300000L : 0;
        if (mode >= RELOCK_1MIN && System.currentTimeMillis() - leftAt >= wait) lockNow();
        leftAt = 0;
    }

    /**
     * The screen went off. The two immediate modes lock right here; the timed modes only start
     * their clock, because locking them now would make «بعد دقيقة» behave like «كل مرة».
     */
    public static void onScreenOff(Context c) {
        if (!enabled(c)) return;
        int mode = relock(c);
        android.content.SharedPreferences.Editor e = c.getSharedPreferences(PREFS, 0).edit();
        e.putBoolean(SCREEN_OFF_SEEN, true);
        if (mode == RELOCK_1MIN || mode == RELOCK_5MIN) {
            if (leftAt == 0) leftAt = System.currentTimeMillis();
            e.putLong(LEFT_AT, leftAt);
            e.apply();
            return;
        }
        e.apply();
        lockNow();
    }

    // ---------- capability ----------

    /** Something to authenticate with: a secure lock screen (PIN, pattern, password, or a print). */
    public static boolean canProtect(Context c) {
        try {
            KeyguardManager km = (KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE);
            return km != null && km.isDeviceSecure();
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean hasBiometrics(Context c) {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                BiometricManager bm = c.getSystemService(BiometricManager.class);
                if (bm != null) {
                    return bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                            == BiometricManager.BIOMETRIC_SUCCESS;
                }
            }
            if (Build.VERSION.SDK_INT >= 29) {
                BiometricManager bm = c.getSystemService(BiometricManager.class);
                if (bm != null) return bm.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS;
            }
            if (Build.VERSION.SDK_INT >= 23) {
                FingerprintManager fm = (FingerprintManager) c.getSystemService(Context.FINGERPRINT_SERVICE);
                return fm != null && fm.isHardwareDetected() && fm.hasEnrolledFingerprints();
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** One line for the setting, so the user knows what the switch will ask for. */
    public static String describe(Context c) {
        if (!canProtect(c)) return "سجّل قفل شاشة أو بصمة على الموبايل الأول";
        String when = "هيقفل " + relockLabel(relock(c));
        if (!hasBiometrics(c)) return when + " · ويفتح برقم قفل الشاشة";
        return when + " · ويفتح ببصمتك، أو رقم قفل الشاشة";
    }

    // ---------- authentication ----------

    public static void authenticate(Activity a, Done done) {
        if (!canProtect(a)) {
            done.ok();
            return;
        }
        if (!hasBiometrics(a)) {
            credential(a, done);
            return;
        }
        if (Build.VERSION.SDK_INT >= 29) {
            biometric(a, done, true);
        } else if (Build.VERSION.SDK_INT == 28) {
            biometric(a, done, false);
        } else if (Build.VERSION.SDK_INT >= 23) {
            fingerprint(a, done);
        } else {
            credential(a, done);
        }
    }

    private static void biometric(final Activity a, final Done done, boolean allowCredential) {
        try {
            BiometricPrompt.Builder b = new BiometricPrompt.Builder(a)
                    .setTitle("دوايا")
                    .setSubtitle("افتح ببصمتك");
            if (allowCredential && Build.VERSION.SDK_INT >= 30) {
                b.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG
                        | BiometricManager.Authenticators.DEVICE_CREDENTIAL);
            } else if (allowCredential) {
                b.setDeviceCredentialAllowed(true);
            } else {
                b.setNegativeButton("رقم قفل الشاشة", a.getMainExecutor(),
                        new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface d, int w) {
                                credential(a, done);
                            }
                        });
            }
            BiometricPrompt prompt = b.build();
            prompt.authenticate(new CancellationSignal(), a.getMainExecutor(),
                    new BiometricPrompt.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) {
                            done.ok();
                        }

                        @Override
                        public void onAuthenticationError(int code, CharSequence msg) {
                            done.failed();
                        }
                    });
        } catch (Throwable t) {
            credential(a, done);
        }
    }

    private static void fingerprint(final Activity a, final Done done) {
        try {
            FingerprintManager fm = (FingerprintManager) a.getSystemService(Context.FINGERPRINT_SERVICE);
            if (fm == null || !fm.isHardwareDetected() || !fm.hasEnrolledFingerprints()) {
                credential(a, done);
                return;
            }
            fm.authenticate(null, new CancellationSignal(), 0,
                    new FingerprintManager.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationSucceeded(FingerprintManager.AuthenticationResult r) {
                            done.ok();
                        }

                        @Override
                        public void onAuthenticationError(int code, CharSequence msg) {
                            done.failed();
                        }
                    }, new Handler(Looper.getMainLooper()));
        } catch (Throwable t) {
            credential(a, done);
        }
    }

    /** PIN, pattern or password of the phone itself. */
    public static void credential(Activity a, Done done) {
        try {
            KeyguardManager km = (KeyguardManager) a.getSystemService(Context.KEYGUARD_SERVICE);
            if (km == null) {
                done.ok();
                return;
            }
            Intent i = km.createConfirmDeviceCredentialIntent("دوايا", "افتح برقم قفل الشاشة");
            if (i == null) {
                done.ok();
                return;
            }
            a.startActivityForResult(i, REQ_CREDENTIAL);
        } catch (Throwable t) {
            done.ok();
        }
    }
}
