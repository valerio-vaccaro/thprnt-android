package io.github.valerio_vaccaro.thprnt;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import java.util.ArrayList;
import java.util.List;

/** Receives the parts of a document in order. One sink makes printer bytes, the other a preview. */
abstract class Sink {
    /** Printable dots per line: 384 on 58 mm paper, 576 on 80 mm. */
    final int width;
    /** Whether the last content was an image or a page, and not text or a code. */
    boolean endsWithImage;

    Sink(int width) {
        this.width = width;
    }

    int columns(int size) {
        return Math.max(1, width / (12 * size));
    }

    abstract void text(String text, TextStyle style);

    /** Adds an image and recycles it. */
    final void bitmap(Bitmap b, int align, ImageStyle style) {
        endsWithImage = style != ImageStyle.SHARP;
        add(toMono(b, width, align, style));
        b.recycle();
    }

    abstract void add(Mono m);

    abstract void feed(int lines);

    abstract void feedDots(int dots);

    abstract void cut();

    abstract void raw(byte[] bytes);

    /** Blank paper after the content, so that it can be torn or cut below it. */
    final void end(Prefs prefs) {
        feedDots((prefs.endMm() + (endsWithImage ? prefs.imageEndMm() : 0)) * 8);
    }

    /** True once more content would be ignored. */
    boolean full() {
        return false;
    }

    /** Draws text with Android's fonts, which cover every language and emoji. */
    final void drawText(String text, TextStyle s) {
        TextPaint paint = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.BLACK);
        paint.setTypeface(Typeface.create(Typeface.MONOSPACE, s.bold ? Typeface.BOLD : Typeface.NORMAL));
        paint.setUnderlineText(s.underline);
        paint.setTextSize(20 * s.size);
        // Match the 12 dot advance of the built-in font so both wrap at the same column.
        paint.setTextScaleX(11.99f * s.size / (paint.measureText("MMMMMMMMMM") / 10));
        Layout.Alignment align = s.align == TextStyle.CENTER ? Layout.Alignment.ALIGN_CENTER
                : s.align == TextStyle.RIGHT ? Layout.Alignment.ALIGN_OPPOSITE
                : Layout.Alignment.ALIGN_NORMAL;
        StaticLayout layout = new StaticLayout(text, paint, width, align, 1f, 0f, false);
        // Slices keep long texts within the small heaps of old devices.
        for (int y = 0; y < layout.getHeight() && !full(); y += 512) {
            int h = Math.min(512, layout.getHeight() - y);
            Bitmap b = Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888);
            b.eraseColor(Color.WHITE);
            Canvas c = new Canvas(b);
            c.translate(0, -y);
            layout.draw(c);
            bitmap(b, TextStyle.LEFT, ImageStyle.SHARP);
        }
    }

    static Mono toMono(Bitmap b, int width, int align, ImageStyle style) {
        int w = Math.min(b.getWidth(), width), h = b.getHeight();
        int offset = align == TextStyle.CENTER ? (width - w) / 2 : align == TextStyle.RIGHT ? width - w : 0;
        int[] pixels = new int[w];
        int[] range = {0, 255};
        if (style.autoContrast) {
            int[] histogram = new int[256];
            for (int y = 0; y < h; y++) {
                b.getPixels(pixels, 0, w, 0, y, w, 1);
                for (int p : pixels) histogram[style.grey(p)]++;
            }
            range = ImageStyle.range(histogram);
        }
        int[] tones = style.tones(range[0], range[1]);

        Mono m = new Mono(width, style);
        int[] above = new int[w], row = new int[w], below = new int[w], out = new int[w];
        grey(b, 0, pixels, row, style);
        System.arraycopy(row, 0, above, 0, w);
        for (int y = 0; y < h; y++) {
            if (y + 1 < h) grey(b, y + 1, pixels, below, style);
            else System.arraycopy(row, 0, below, 0, w);
            if (style.sharpen > 0) ImageStyle.sharpen(above, row, below, out, w, style.sharpen);
            else System.arraycopy(row, 0, out, 0, w);
            for (int x = 0; x < w; x++) out[x] = tones[out[x]];
            m.addRow(out, w, offset);
            int[] t = above;
            above = row;
            row = below;
            below = t;
        }
        return m;
    }

    private static void grey(Bitmap b, int y, int[] pixels, int[] out, ImageStyle style) {
        int w = pixels.length;
        b.getPixels(pixels, 0, w, 0, y, w, 1);
        for (int x = 0; x < w; x++) out[style.mirror ? w - 1 - x : x] = style.grey(pixels[x]);
    }

    static final class Printer extends Sink {
        final EscPos out = new EscPos().init();

        Printer(Prefs prefs) {
            super(prefs.dots());
            out.heat(prefs.heat());
        }

        @Override void text(String text, TextStyle s) {
            if (!TextLayout.isPlainAscii(text)) {
                drawText(text, s);
                return;
            }
            endsWithImage = false;
            for (String line : TextLayout.wrap(text, columns(s.size))) out.line(line, s);
            out.resetStyle();
        }

        @Override void add(Mono m) {
            out.raster(m);
        }

        @Override void feed(int lines) {
            out.feed(lines);
        }

        @Override void feedDots(int dots) {
            out.feedDots(dots);
        }

        @Override void cut() {
            out.cut();
        }

        @Override void raw(byte[] bytes) {
            endsWithImage = false;
            out.raw(bytes);
        }
    }

    static final class Preview extends Sink {
        private static final int MAX_HEIGHT = 3000;
        private final List<Mono> parts = new ArrayList<Mono>();
        private int height;

        Preview(int width) {
            super(width);
        }

        @Override boolean full() {
            return height >= MAX_HEIGHT;
        }

        @Override void text(String text, TextStyle s) {
            if (TextLayout.isPlainAscii(text)) {
                StringBuilder sb = new StringBuilder();
                for (String line : TextLayout.wrap(text, columns(s.size))) {
                    if (sb.length() > 0) sb.append('\n');
                    sb.append(line.length() == 0 ? " " : line);
                }
                text = sb.toString();
            }
            drawText(text, s);
        }

        @Override void add(Mono m) {
            parts.add(m);
            height += m.height();
        }

        @Override void feed(int lines) {
            feedDots(Math.min(lines, 20) * 30);
        }

        @Override void feedDots(int dots) {
            Mono m = new Mono(width, ImageStyle.SHARP);
            for (int i = 0; i < dots; i++) m.addRow(new int[0], 0, 0);
            add(m);
        }

        @Override void cut() {
            feed(1);
        }

        @Override void raw(byte[] bytes) {
            drawText("[" + bytes.length + " bytes of raw printer data]",
                    new TextStyle(TextStyle.CENTER, 1, false, false));
        }

        /** Paper needed for one copy. Printer fonts differ slightly, so this is an estimate. */
        int millimetres() {
            return Math.round(height / 8f);
        }

        Bitmap toBitmap() {
            Bitmap b = Bitmap.createBitmap(width, Math.max(1, Math.min(height, MAX_HEIGHT)), Bitmap.Config.RGB_565);
            b.eraseColor(Color.WHITE);
            int[] row = new int[width];
            int y = 0;
            for (Mono m : parts) {
                byte[] d = m.bytes();
                for (int r = 0; r < m.height() && y < b.getHeight(); r++, y++) {
                    for (int x = 0; x < width; x++) {
                        boolean black = (d[r * m.stride + (x >> 3)] & (0x80 >> (x & 7))) != 0;
                        row[x] = black ? Color.BLACK : Color.WHITE;
                    }
                    b.setPixels(row, 0, width, 0, y, width, 1);
                }
            }
            return b;
        }
    }
}
