package io.github.valerio_vaccaro.thprnt;

import java.util.Arrays;
import java.util.List;

/** How colours become black dots: grey conversion, tones and dithering, plus size and place on the paper. */
final class ImageStyle implements Cloneable {
    /** Ways to show greys. Values are saved in the settings. */
    static final int NONE = 0, FLOYD_STEINBERG = 1, ATKINSON = 2, STUCKI = 3, ORDERED = 4, HALFTONE = 5;

    /** Ways to turn colours into greys. DARK uses the darkest and LIGHT the lightest colour channel. */
    static final int NATURAL = 0, AVERAGE = 1, RED = 2, GREEN = 3, BLUE = 4, DARK = 5, LIGHT = 6;

    private static final List<String> DITHER_NAMES =
            Arrays.asList("none", "floyd", "atkinson", "stucki", "ordered", "halftone");
    private static final List<String> COLOR_NAMES =
            Arrays.asList("natural", "average", "red", "green", "blue", "dark", "light");

    /** Text, codes and other content that is already black and white. */
    static final ImageStyle SHARP = new ImageStyle();

    int dither = NONE;
    int colors = NATURAL;
    /** -100 to 100. Moves the middle greys and leaves pure black and white alone. */
    int brightness;
    /** -100 to 100. */
    int contrast;
    /** Stretches the greys so that the darkest become black and the lightest white. */
    boolean autoContrast;
    /** 0 off to 3 strong. */
    int sharpen;
    /** Greys darker than this percentage of white print black. Only used without dithering. */
    int threshold = 50;
    boolean invert;
    boolean mirror;
    /** Percentage of the paper width. */
    int width = 100;
    int position = TextStyle.CENTER;

    ImageStyle copy() {
        try {
            return (ImageStyle) clone();
        } catch (CloneNotSupportedException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Where other apps' wishes come from. */
    interface Source {
        /** The value as text, or null. */
        String get(String key);
    }

    /** A copy with everything the source asks for. Unknown values are ignored. */
    ImageStyle with(Source s) {
        ImageStyle x = copy();
        String d = s.get("dither");
        if (d != null) {
            if (d.equalsIgnoreCase("true") || d.equals("1")) {
                if (dither == NONE) x.dither = FLOYD_STEINBERG;
            } else if (d.equalsIgnoreCase("false") || d.equals("0")) {
                x.dither = NONE;
            } else {
                x.dither = name(DITHER_NAMES, d, dither);
            }
        }
        x.colors = name(COLOR_NAMES, s.get("colors"), colors);
        x.brightness = number(s.get("brightness"), -100, 100, brightness);
        x.contrast = number(s.get("contrast"), -100, 100, contrast);
        x.autoContrast = bool(s.get("auto_contrast"), autoContrast);
        x.sharpen = number(s.get("sharpen"), 0, 3, sharpen);
        x.threshold = number(s.get("threshold"), 5, 95, threshold);
        x.invert = bool(s.get("invert"), invert);
        x.mirror = bool(s.get("mirror"), mirror);
        x.width = number(s.get("image_width"), 10, 100, width);
        return x;
    }

    private static int name(List<String> names, String s, int fallback) {
        int i = s == null ? -1 : names.indexOf(s.trim().toLowerCase(java.util.Locale.US));
        return i < 0 ? fallback : i;
    }

    private static int number(String s, int min, int max, int fallback) {
        if (s == null) return fallback;
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(s.trim())));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static boolean bool(String s, boolean fallback) {
        return s == null ? fallback : s.equals("1") || s.equalsIgnoreCase("true");
    }

    /** Dots available for images on paper with this many dots. */
    int dots(int paper) {
        return Math.max(1, paper * width / 100);
    }

    /** Grey value from 0 (black) to 255. */
    int grey(int argb) {
        int r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255, l;
        switch (colors) {
            case AVERAGE: l = (r + g + b) / 3; break;
            case RED: l = r; break;
            case GREEN: l = g; break;
            case BLUE: l = b; break;
            case DARK: l = Math.min(r, Math.min(g, b)); break;
            case LIGHT: l = Math.max(r, Math.max(g, b)); break;
            default: return Mono.luminance(argb);
        }
        int a = argb >>> 24;
        return (l * a + 255 * (255 - a)) / 255; // transparent prints as white paper
    }

    /** New value for each grey, when the image has greys from lo to hi. */
    int[] tones(int lo, int hi) {
        double gamma = Math.pow(2, -brightness / 50.0);
        double slope = Math.pow(2, contrast / 40.0);
        int[] t = new int[256];
        for (int i = 0; i < 256; i++) {
            double v = Math.max(0, Math.min(1, (i - lo) / (double) (hi - lo)));
            v = (Math.pow(v, gamma) - 0.5) * slope + 0.5;
            int value = (int) Math.round(255 * Math.max(0, Math.min(1, v)));
            t[i] = invert ? 255 - value : value;
        }
        return t;
    }

    /** Darkest and lightest grey without the outermost percent, or the full range for flat images. */
    static int[] range(int[] histogram) {
        long total = 0;
        for (int n : histogram) total += n;
        int lo = 0, hi = 255;
        for (long n = histogram[0]; lo < 255 && n * 100 <= total; ) n += histogram[++lo];
        for (long n = histogram[255]; hi > 0 && n * 100 <= total; ) n += histogram[--hi];
        return hi - lo < 32 ? new int[] {0, 255} : new int[] {lo, hi};
    }

    /** One row made crisper with the rows above and below it. */
    static void sharpen(int[] above, int[] row, int[] below, int[] out, int count, int level) {
        int strength = level >= 3 ? 4 : level; // halves
        for (int x = 0; x < count; x++) {
            int l = Math.max(0, x - 1), r = Math.min(count - 1, x + 1);
            int sum = above[l] + above[x] + above[r] + row[l] + row[x] + row[r] + below[l] + below[x] + below[r];
            out[x] = Math.max(0, Math.min(255, row[x] + (9 * row[x] - sum) * strength / 18));
        }
    }
}
