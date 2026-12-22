package com.eslam.dawaya.plus;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.SparseArray;

import com.google.android.gms.vision.Frame;
import com.google.android.gms.vision.text.Text;
import com.google.android.gms.vision.text.TextBlock;
import com.google.android.gms.vision.text.TextRecognizer;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads the text printed on a box or a prescription.
 *
 * It only lifts the words off the picture: nothing here decides what a medicine is, what it is
 * for, or how much to take. Whatever it reads is offered to the user to confirm line by line, and
 * the app keeps his words, not the machine's.
 */
public final class Ocr {

    private Ocr() { }

    /** False when this phone has no text-recognition service installed. */
    public static boolean available(Context c) {
        TextRecognizer r = null;
        try {
            r = new TextRecognizer.Builder(c.getApplicationContext()).build();
            return r.isOperational();
        } catch (Throwable t) {
            return false;
        } finally {
            try {
                if (r != null) r.release();
            } catch (Throwable ignored) {
            }
        }
    }

    /** Every line the picture contains, in reading order, blanks dropped. */
    public static List<String> lines(Context c, String path) {
        List<String> out = new ArrayList<String>();
        Bitmap bmp = load(path);
        if (bmp == null) return out;
        TextRecognizer r = null;
        try {
            r = new TextRecognizer.Builder(c.getApplicationContext()).build();
            if (!r.isOperational()) return out;
            Frame frame = new Frame.Builder().setBitmap(bmp).build();
            SparseArray<TextBlock> blocks = r.detect(frame);
            for (int i = 0; i < blocks.size(); i++) {
                TextBlock b = blocks.valueAt(i);
                for (Text line : b.getComponents()) {
                    String t = line.getValue() == null ? "" : line.getValue().trim();
                    if (t.length() > 1) out.add(t);
                }
            }
        } catch (Throwable t) {
            // Nothing readable: the caller falls back to typing it in.
        } finally {
            try {
                if (r != null) r.release();
            } catch (Throwable ignored) {
            }
            try {
                bmp.recycle();
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    /** Big enough to read, small enough for the detector. */
    private static Bitmap load(String path) {
        try {
            if (path == null || !new File(path).exists()) return null;
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= 1200) sample *= 2;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, o);
        } catch (Throwable t) {
            return null;
        }
    }
}
