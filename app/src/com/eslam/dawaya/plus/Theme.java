package com.eslam.dawaya.plus;

import android.content.Context;
import android.content.res.Configuration;

/** Light / dark / follow-system setting. */
public final class Theme {
    public static final int SYSTEM = 0;
    public static final int LIGHT = 1;
    public static final int DARK = 2;

    private Theme() {}

    public static int mode(Context c) {
        return c.getSharedPreferences("dawaya", 0).getInt("theme", SYSTEM);
    }

    public static void set(Context c, int m) {
        c.getSharedPreferences("dawaya", 0).edit().putInt("theme", m).apply();
    }

    public static boolean dark(Context c) {
        int m = mode(c);
        if (m == LIGHT) return false;
        if (m == DARK) return true;
        int ui = c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return ui == Configuration.UI_MODE_NIGHT_YES;
    }

    public static String name(Context c, int m) {
        if (m == LIGHT) return "\u0641\u0627\u062a\u062d";
        if (m == DARK) return "\u063a\u0627\u0645\u0642";
        return "\u0632\u064a \u0627\u0644\u0645\u0648\u0628\u0627\u064a\u0644";
    }
}
