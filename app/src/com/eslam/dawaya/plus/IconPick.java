package com.eslam.dawaya.plus;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

/**
 * Which launcher icon the app shows. Each icon is its own activity-alias in the manifest and the
 * app keeps exactly one of them enabled, so the drawer always holds one entry and never two.
 */
public final class IconPick {

    private IconPick() {}

    public static final String[] ALIASES = {
            "com.eslam.dawaya.plus.IconGreen",
            "com.eslam.dawaya.plus.IconRamadan",
            "com.eslam.dawaya.plus.IconEid",
    };

    public static final int[] PREVIEW = {
            R.mipmap.ic_launcher,
            R.mipmap.ic_launcher_ramadan,
            R.mipmap.ic_launcher_eid,
    };

    public static final String[] NAMES = {"الأخضر", "رمضان", "العيد"};

    public static int current(Context c) {
        SharedPreferences p = c.getSharedPreferences("dawaya", 0);
        int v = p.getInt("icon_variant", 0);
        return v < 0 || v >= ALIASES.length ? 0 : v;
    }

    /** Turns the chosen alias on and every other one off, then starts the app again. */
    public static void choose(Activity a, int idx) {
        if (a == null || idx < 0 || idx >= ALIASES.length) return;
        try {
            PackageManager pm = a.getPackageManager();
            for (int i = 0; i < ALIASES.length; i++) {
                pm.setComponentEnabledSetting(new ComponentName(a.getPackageName(), ALIASES[i]),
                        i == idx ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                                 : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP);
            }
            a.getSharedPreferences("dawaya", 0).edit().putInt("icon_variant", idx).apply();
        } catch (Throwable ignored) {
        }
        // The launcher reads the icon when the app starts, so close and open once. The component
        // is named explicitly: the launcher intent may still point at the alias just turned off.
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            i.setComponent(new ComponentName(a.getPackageName(), ALIASES[idx]));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            a.startActivity(i);
            a.finishAffinity();
        } catch (Throwable t) {
            a.finish();
        }
    }
}
