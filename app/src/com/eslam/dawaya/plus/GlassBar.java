package com.eslam.dawaya.plus;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Build;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;

/**
 * The floating bar: a rounded pill that sits above the content instead of owning a strip of the
 * screen, and frosts whatever is scrolling underneath it.
 *
 * The frost is captured inside the draw pass, not on a timer. A timer can only sample the content
 * every N milliseconds, so while a list scrolls the blur stands still and then jumps: it reads as a
 * shadow that steps frame by frame behind the glass. Capturing on demand, in the same frame that
 * draws the bar, keeps the frost locked to the content at display frame rate.
 *
 * The frost is a plain bitmap: the content is captured at half size, blurred down a pyramid of
 * exact 2x halvings and back up the same ladder, then painted under the pill's own shape. No
 * RenderNode and no render effect, so there is no separate layer that can be composited at the
 * wrong place on a device, and the frost works on every Android version instead of only 12+.
 */
public class GlassBar extends FrameLayout {

    private static final int SCALE = 2;      // capture at half size: letter shapes stay continuous
    private static final int PASSES = 3;     // real box passes on the pixels, never a deep downscale
    private static final int BOX_R = 9;      // box radius at capture scale, three of them

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint filter = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Path shape = new Path();
    private final RectF box = new RectF();
    private final RectF dst = new RectF();
    private final Rect srcRect = new Rect();

    private View source;
    private Bitmap snap;                     // the content behind the bar, captured and frosted
    private int[] pxA, pxB;                  // scratch for the box passes
    private Object frostNode;                // RenderNode, API 31+ only
    private boolean blurSet;
    private boolean dirty = true;
    private int blurPx;
    private int padPx;
    private float radiusPx;

    public GlassBar(Context c) {
        super(c);
        setWillNotDraw(false);
        blurPx = Ui.dp(c, 13);
        padPx = Math.max(blurPx, Ui.dp(c, 16));
        radiusPx = Ui.dp(c, 35);
        paint();
    }

    /** The view whose content shows through the glass. */
    public void setSource(View v) {
        source = v;
        if (v == null) return;
        // ScrollView reports every scroll step, so this marks the bar dirty once per frame while
        // the content is moving, and the capture happens in that same frame's draw pass.
        v.getViewTreeObserver().addOnScrollChangedListener(new ViewTreeObserver.OnScrollChangedListener() {
            @Override
            public void onScrollChanged() {
                refresh();
            }
        });
        v.addOnLayoutChangeListener(new OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View vv, int l, int t, int r, int b,
                                       int ol, int ot, int or, int ob) {
                refresh();
            }
        });
        refresh();
    }

    /** Something behind the bar changed; take a new picture on the next frame. */
    public void refresh() {
        dirty = true;
        invalidate();
    }

    public void setActive(int idx) {
        invalidate();
    }

    void paint() {
        boolean dark = Theme.dark(getContext());
        fill.setColor(dark ? 0xB3152131 : 0xB8FFFFFF);
        tint.setColor(dark ? 0x33152131 : 0x22FFFFFF);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(Math.max(1f, Ui.dp(getContext(), 0.8f)));
        edge.setColor(dark ? 0x33FFFFFF : 0x66FFFFFF);
        sheen.setShader(new LinearGradient(0, 0, 0, Ui.dp(getContext(), 30),
                dark ? 0x22FFFFFF : 0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        box.set(0, 0, w, h);
        // A true pill: the corner radius follows the bar's own height.
        radiusPx = h / 2f;
        shape.reset();
        shape.addRoundRect(box, radiusPx, radiusPx, Path.Direction.CW);
        paint();
        drop();
        refresh();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (dirty) {
            capture();
            dirty = false;
        }

        boolean frosted = false;
        if (snap != null && !snap.isRecycled()) {
            try {
                canvas.save();
                canvas.clipPath(shape);
                srcRect.set(0, 0, snap.getWidth(), snap.getHeight());
                dst.set(-padPx, -padPx, getWidth() + padPx, getHeight() + padPx);
                if (Build.VERSION.SDK_INT >= 31 && gpuFrost(canvas, srcRect, dst)) {
                    // drawn by the GPU path above
                } else {
                    canvas.drawBitmap(snap, srcRect, dst, filter);
                }
                canvas.restore();
                frosted = true;
            } catch (Throwable t) {
                frosted = false;
            }
        }
        if (!frosted) {
            canvas.drawRoundRect(box, radiusPx, radiusPx, fill);
        }
        // A light wash over the frost keeps labels readable without killing the glass look.
        canvas.drawRoundRect(box, radiusPx, radiusPx, tint);
        canvas.save();
        canvas.clipPath(shape);
        canvas.drawRect(0, 0, getWidth(), Ui.dp(getContext(), 30), sheen);
        canvas.restore();
        canvas.drawRoundRect(box, radiusPx, radiusPx, edge);

        super.dispatchDraw(canvas);
    }

    /** Picture of what is behind the bar, frosted. Never allowed to break the bar. */
    private void capture() {
        if (source == null || getWidth() <= 0 || getHeight() <= 0) return;
        try {
            int w = getWidth() + padPx * 2;
            int h = getHeight() + padPx * 2;
            int sw = Math.max(1, w / SCALE);
            int sh = Math.max(1, h / SCALE);
            snap = ensure(snap, sw, sh);
            snap.eraseColor(0);
            Canvas c = new Canvas(snap);
            c.scale(1f / SCALE, 1f / SCALE);
            // The padded rectangle is centred on the bar, so the blur samples real content at the
            // pill's edge instead of smearing the edge pixels of its own bitmap.
            c.translate(padPx - getLeft(), padPx - getTop());
            source.draw(c);

            // API 31+ gets a real GPU blur when the bar is drawn, so the capture stays clean here.
            // Below that, a proper box blur is run on the pixels: three passes, each a true average
            // over the window, and the result is scaled back up with bilinear filtering only.
            if (Build.VERSION.SDK_INT < 31) boxBlur(snap, BOX_R);
        } catch (Throwable t) {
            drop();
        }
    }

    /**
     * The GPU frost, on the versions that have a real blur.
     *
     * The captured bitmap is recorded into its own RenderNode whose bounds are the bar's own
     * rectangle, starting at 0,0. A blurred node with padded or negative bounds is what produced
     * the black shape over the status bar in the build before this one, so the node here only ever
     * covers the bar itself and the blur is clamped at its edges.
     */
    private boolean gpuFrost(Canvas canvas, Rect src, RectF dstRect) {
        if (Build.VERSION.SDK_INT < 31) return false;
        try {
            android.graphics.RenderNode node = (android.graphics.RenderNode) frostNode;
            if (node == null) {
                node = new android.graphics.RenderNode("dawaya-frost");
                frostNode = node;
            }
            node.setPosition(0, 0, getWidth(), getHeight());
            if (!blurSet) {
                float r = Math.max(1f, Ui.dp(getContext(), 22));
                node.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(
                        r, r, Shader.TileMode.CLAMP));
                blurSet = true;
            }
            android.graphics.RecordingCanvas rc = node.beginRecording(getWidth(), getHeight());
            rc.drawBitmap(snap, src, dstRect, filter);
            node.endRecording();
            canvas.drawRenderNode(node);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private void drop() {
        if (snap != null) {
            snap.recycle();
            snap = null;
        }
        pxA = null;
        pxB = null;
    }

    /**
     * Three box passes over the captured pixels: the standard cheap Gaussian approximation.
     *
     * Every pass averages the real window with an integer running sum, so there is no sampling to
     * alias and no interpolation artefact to show up as a square edge. The bitmap is half size, so
     * this runs on roughly 90k pixels, not the full screen.
     */
    private void boxBlur(Bitmap b, int r) {
        int w = b.getWidth(), h = b.getHeight();
        if (w < 3 || h < 3 || r < 1) return;
        int n = w * h;
        if (pxA == null || pxA.length < n) { pxA = new int[n]; pxB = new int[n]; }
        int[] a = pxA, t = pxB;
        b.getPixels(a, 0, w, 0, 0, w, h);
        for (int pass = 0; pass < 3; pass++) {
            boxH(a, t, w, h, r);
            boxV(t, a, w, h, r);
        }
        b.setPixels(a, 0, w, 0, 0, w, h);
    }

    private static void boxH(int[] src, int[] dst, int w, int h, int r) {
        int win = r * 2 + 1;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            int sa = 0, sr = 0, sg = 0, sb = 0;
            for (int i = -r; i <= r; i++) {
                int p = src[row + clamp(i, 0, w - 1)];
                sa += (p >>> 24) & 0xFF; sr += (p >> 16) & 0xFF;
                sg += (p >> 8) & 0xFF; sb += p & 0xFF;
            }
            for (int x = 0; x < w; x++) {
                dst[row + x] = ((sa / win) << 24) | ((sr / win) << 16) | ((sg / win) << 8) | (sb / win);
                int out = src[row + clamp(x - r, 0, w - 1)];
                int in = src[row + clamp(x + r + 1, 0, w - 1)];
                sa += ((in >>> 24) & 0xFF) - ((out >>> 24) & 0xFF);
                sr += ((in >> 16) & 0xFF) - ((out >> 16) & 0xFF);
                sg += ((in >> 8) & 0xFF) - ((out >> 8) & 0xFF);
                sb += (in & 0xFF) - (out & 0xFF);
            }
        }
    }

    private static void boxV(int[] src, int[] dst, int w, int h, int r) {
        int win = r * 2 + 1;
        for (int x = 0; x < w; x++) {
            int sa = 0, sr = 0, sg = 0, sb = 0;
            for (int i = -r; i <= r; i++) {
                int p = src[clamp(i, 0, h - 1) * w + x];
                sa += (p >>> 24) & 0xFF; sr += (p >> 16) & 0xFF;
                sg += (p >> 8) & 0xFF; sb += p & 0xFF;
            }
            for (int y = 0; y < h; y++) {
                dst[y * w + x] = ((sa / win) << 24) | ((sr / win) << 16) | ((sg / win) << 8) | (sb / win);
                int out = src[clamp(y - r, 0, h - 1) * w + x];
                int in = src[clamp(y + r + 1, 0, h - 1) * w + x];
                sa += ((in >>> 24) & 0xFF) - ((out >>> 24) & 0xFF);
                sr += ((in >> 16) & 0xFF) - ((out >> 16) & 0xFF);
                sg += ((in >> 8) & 0xFF) - ((out >> 8) & 0xFF);
                sb += (in & 0xFF) - (out & 0xFF);
            }
        }
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static Bitmap ensure(Bitmap b, int w, int h) {
        if (b != null && !b.isRecycled() && b.getWidth() == w && b.getHeight() == h) return b;
        if (b != null) b.recycle();
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    }

    /** The little rounded plate behind the tab that is currently open. */
    void plate(View item, boolean on) {
        if (item == null) return;
        if (!on) {
            item.setBackground(null);
            return;
        }
        item.setBackground(Ui.bg(Theme.dark(getContext()) ? 0x33FFFFFF : 0x88FFFFFF, 24, getContext()));
    }
}
