package io.github.valerio_vaccaro.thprnt;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.media.ExifInterface;

import java.io.File;
import java.io.IOException;

final class Images {
    private Images() {}

    static boolean isImage(File f) {
        BitmapFactory.Options o = bounds(f);
        return o.outWidth > 0 && o.outHeight > 0;
    }

    private static BitmapFactory.Options bounds(File f) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        return o;
    }

    /**
     * Loads an image upright on a white background, at most {@code max} dots wide.
     *
     * @param orientation one of the constants in {@link Prefs}
     * @param target wanted width in dots; 0 shrinks large images but keeps small ones as they are
     */
    static Bitmap load(File f, int target, int max, int orientation) throws IOException {
        int degrees = rotation(f);
        BitmapFactory.Options o = bounds(f);
        boolean wide = degrees % 180 != 0 ? o.outHeight > o.outWidth : o.outWidth > o.outHeight;
        if (turned(orientation, wide)) degrees += 90;
        boolean sideways = degrees % 180 != 0;
        int srcW = sideways ? o.outHeight : o.outWidth;
        if (srcW <= 0) throw new IOException("Cannot read image");
        int w = Math.min(max, target > 0 ? target : srcW);

        o.inJustDecodeBounds = false;
        o.inSampleSize = 1;
        while (srcW / (o.inSampleSize * 2) >= w) o.inSampleSize *= 2;
        Bitmap src = BitmapFactory.decodeFile(f.getPath(), o);
        if (src == null) throw new IOException("Cannot read image");

        Matrix m = new Matrix();
        m.postRotate(degrees);
        RectF r = new RectF(0, 0, src.getWidth(), src.getHeight());
        m.mapRect(r);
        m.postTranslate(-r.left, -r.top);
        float scale = w / r.width();
        m.postScale(scale, scale);
        Bitmap out = Bitmap.createBitmap(w, Math.max(1, Math.round(r.height() * scale)), Bitmap.Config.ARGB_8888);
        out.eraseColor(Color.WHITE);
        new Canvas(out).drawBitmap(src, m, new Paint(Paint.FILTER_BITMAP_FLAG));
        src.recycle();
        return out;
    }

    /** Whether content is turned by 90 degrees, so that its width runs along the paper roll. */
    static boolean turned(int orientation, boolean wide) {
        return orientation == Prefs.LANDSCAPE || (orientation == Prefs.AUTO && wide);
    }

    /** Turns a bitmap clockwise by 90 degrees and recycles the original. */
    static Bitmap turn(Bitmap b) {
        Bitmap out = Bitmap.createBitmap(b.getHeight(), b.getWidth(), Bitmap.Config.ARGB_8888);
        Matrix m = new Matrix();
        m.postRotate(90);
        m.postTranslate(b.getHeight(), 0);
        new Canvas(out).drawBitmap(b, m, null);
        b.recycle();
        return out;
    }

    private static int rotation(File f) {
        try {
            switch (new ExifInterface(f.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 0)) {
                case ExifInterface.ORIENTATION_ROTATE_90: return 90;
                case ExifInterface.ORIENTATION_ROTATE_180: return 180;
                case ExifInterface.ORIENTATION_ROTATE_270: return 270;
                default: return 0;
            }
        } catch (IOException e) {
            return 0; // not a JPEG
        }
    }

    /** Area that is not white as {left, top, right, bottom}, or null for a blank image. */
    static int[] inkBounds(Bitmap b) {
        int l = b.getWidth(), t = -1, r = 0, bottom = 0;
        int[] row = new int[b.getWidth()];
        for (int y = 0; y < b.getHeight(); y++) {
            b.getPixels(row, 0, row.length, 0, y, row.length, 1);
            for (int x = 0; x < row.length; x++) {
                if (Mono.luminance(row[x]) < 230) {
                    if (t < 0) t = y;
                    bottom = y + 1;
                    l = Math.min(l, x);
                    r = Math.max(r, x + 1);
                }
            }
        }
        return t < 0 ? null : new int[] {l, t, r, bottom};
    }
}
