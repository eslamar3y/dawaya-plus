package com.eslam.dawaya.plus;

/**
 * The one list of units in the app. The medicine form, the stock card and the cabinet all read
 * this, so the same medicine cannot be counted in one set of units in one place and a different
 * set in another.
 */
public final class Units {

    private Units() { }

    /** Tablets and their packages first, then the two liquid measures. */
    public static final String[] ALL = {"قرص", "كبسولة", "شريط", "علبة", "مل", "نقطة"};

    /** A bottle has no strips and no tablets per strip: these two are counted as they are. */
    public static boolean isLiquid(String u) {
        return "مل".equals(u) || "نقطة".equals(u);
    }

    /** The unit a medicine is counted in, with the old default when nothing is recorded. */
    public static String base(String u) {
        return u == null || u.length() == 0 ? "قرص" : u;
    }
}
