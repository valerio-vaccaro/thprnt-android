package io.github.valerio_vaccaro.thprnt;

import android.annotation.TargetApi;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.IOException;

/** Kept separate so that older devices never load the class. */
@TargetApi(21)
final class Pdf {
    private Pdf() {}

    /**
     * @param orientation one of the constants in {@link Prefs}
     * @param format one of the PAGE constants in {@link Prefs}
     */
    static void render(File f, Sink sink, ImageStyle style, int orientation, int format) throws IOException {
        PdfRenderer pdf = new PdfRenderer(ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY));
        try {
            for (int i = 0; i < pdf.getPageCount() && !sink.full(); i++) {
                PdfRenderer.Page page = pdf.openPage(i);
                try {
                    boolean turn = Images.turned(orientation, page.getWidth() > page.getHeight());
                    Bitmap b = page(page, style.dots(sink.width), turn, format);
                    if (b == null) continue;
                    sink.bitmap(turn ? Images.turn(b) : b, style.position, style);
                } finally {
                    page.close();
                }
            }
        } finally {
            pdf.close();
        }
    }

    /**
     * The page, not yet turned, or null if it is empty.
     *
     * @param paper paper width in dots; a page that will be turned gets this height instead of this width
     */
    private static Bitmap page(PdfRenderer.Page page, int paper, boolean turn, int format) {
        if (format != Prefs.PAGE_CONTENT) return sheet(page, paper, turn, format);
        int across = turn ? page.getHeight() : page.getWidth();
        float scale = (float) paper / across;
        int w = turn ? Math.max(1, Math.round(page.getWidth() * scale)) : paper;
        int h = turn ? paper : Math.max(1, Math.round(page.getHeight() * scale));
        Bitmap b = draw(page, scale, 0, 0, w, h);
        int[] ink = Images.inkBounds(b);
        if (ink == null) {
            b.recycle();
            return null;
        }
        int inkW = ink[2] - ink[0], inkH = ink[3] - ink[1];
        int inkAcross = turn ? inkH : inkW;
        // Pages meant for A4 and similar lose their side margins too, so the text stays readable.
        if (across > 300 && inkAcross > paper / 2) {
            b.recycle();
            float zoom = (float) paper / inkAcross;
            return draw(page, scale * zoom, ink[0] * zoom, ink[1] * zoom,
                    turn ? Math.max(1, Math.round(inkW * zoom)) : paper,
                    turn ? paper : Math.max(1, Math.round(inkH * zoom)));
        }
        Bitmap cropped = turn ? Bitmap.createBitmap(b, ink[0], 0, inkW, h) : Bitmap.createBitmap(b, 0, ink[1], w, inkH);
        if (cropped != b) b.recycle();
        return cropped;
    }

    /** The whole page, margins included, fitted onto a sheet with the proportions of the format. */
    private static Bitmap sheet(PdfRenderer.Page page, int paper, boolean turn, int format) {
        float[] size = sheetSize(page.getWidth(), page.getHeight(), format);
        float dots = paper / (turn ? size[1] : size[0]);
        int w = turn ? Math.max(1, Math.round(size[0] * dots)) : paper;
        int h = turn ? paper : Math.max(1, Math.round(size[1] * dots));
        float scale = Math.min(size[0] / page.getWidth(), size[1] / page.getHeight()) * dots;
        Bitmap b = draw(page, scale, (page.getWidth() * scale - w) / 2, (page.getHeight() * scale - h) / 2, w, h);
        if (Images.inkBounds(b) != null) return b;
        b.recycle();
        return null;
    }

    /** Width and height of the sheet for a page, in points. It lies the same way as the page. */
    static float[] sheetSize(int width, int height, int format) {
        float w, h;
        switch (format) {
            case Prefs.PAGE_A4: w = 595.28f; h = 841.89f; break;
            case Prefs.PAGE_LETTER: w = 612; h = 792; break;
            case Prefs.PAGE_LEGAL: w = 612; h = 1008; break;
            default: return new float[] {width, height};
        }
        return width > height ? new float[] {h, w} : new float[] {w, h};
    }

    private static Bitmap draw(PdfRenderer.Page page, float scale, float dx, float dy, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        b.eraseColor(Color.WHITE);
        Matrix m = new Matrix();
        m.postScale(scale, scale);
        m.postTranslate(-dx, -dy);
        page.render(b, null, m, PdfRenderer.Page.RENDER_MODE_FOR_PRINT);
        return b;
    }
}
