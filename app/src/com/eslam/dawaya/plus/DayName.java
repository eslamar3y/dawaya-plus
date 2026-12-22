package com.eslam.dawaya.plus;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;

/**
 * The weekday name on the prayer card: the Arabic display face, filled with a gradient, drawn at
 * a size that fits «الخميس» and at a height he can move himself.
 *
 * It is drawn into a bitmap rather than set as text because a home-screen widget cannot carry a
 * gradient on a TextView, and because the exact baseline over the clock's digits has to be a
 * number this code owns. The same call draws the live preview inside «شكل الويدجت», so what he
 * moves there is what the home screen shows.
 */
public final class DayName {

    private DayName() { }

    private static Typeface face;

    static Typeface face(Context c) {
        if (face == null) {
            try {
                face = Typeface.createFromAsset(c.getAssets(), "fonts/day.ttf");
            } catch (Throwable t) {
                face = Typeface.create("sans-serif-black", Typeface.BOLD);
            }
        }
        return face;
    }

    /** Where the name sits when he has not moved it: on the digits' baseline of a 44sp clock. */
    public static final float BASE_FRACTION = 0.66f;

    /**
     * @param w      width of the head box in pixels
     * @param h      height of the head box in pixels
     * @param offsetDp how far down (or up, when negative) he moved the name
     * @param top    gradient colour at the top of the letters
     * @param bottom gradient colour at the bottom
     */
    public static Bitmap render(Context c, String text, int w, int h, float offsetDp,
                                int top, int bottom) {
        if (w <= 0 || h <= 0) w = h = 1;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(face(c));
        p.setTextAlign(Paint.Align.CENTER);
        p.setSubpixelText(true);

        float size = h * 0.44f;
        float avail = w * 0.94f;
        p.setTextSize(size);
        float measured = p.measureText(text);
        // «الخميس» is the widest day. On a full-width card it needs nothing; on a narrow one it
        // comes down as far as it must. It is never cut, and it never spills over the edge: the
        // width of the name decides the size, not a fixed percentage.
        if (measured > avail) {
            size = size * avail / measured;
            p.setTextSize(size);
        }

        Paint.FontMetrics fm = p.getFontMetrics();
        float base = h * BASE_FRACTION + dp(c, offsetDp);
        // Never let the glyphs leave the box, whatever the slider says and whatever day it is.
        float top1 = base + fm.ascent;
        float bottom1 = base + fm.descent;
        if (top1 < 0) base -= top1;
        if (bottom1 > h) base -= (bottom1 - h);

        p.setShader(new LinearGradient(0, base + fm.ascent, 0, base + fm.descent,
                new int[]{top, bottom}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawText(text, w / 2f, base, p);
        return b;
    }

    /** The lowest offset that still keeps this name inside the box. */
    public static float maxOffset(Context c, String text, int w, int h) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(face(c));
        p.setTextAlign(Paint.Align.CENTER);
        float size = h * 0.44f;
        p.setTextSize(size);
        float measured = p.measureText(text);
        float avail = w * 0.94f;
        if (measured > avail) {
            size = size * avail / measured;
            p.setTextSize(size);
        }
        Paint.FontMetrics fm = p.getFontMetrics();
        float base = h * BASE_FRACTION;
        float room = h - (base + fm.descent);
        return room / (float) density(c) - 1f;
    }

    private static float density(Context c) {
        return c.getResources().getDisplayMetrics().density;
    }

    private static float dp(Context c, float v) {
        return v * density(c);
    }
}
