package io.github.valerio_vaccaro.thprnt;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;

/** Turns rows of greys into packed 1-bit rows (1 = black), as the printer's raster command wants. */
final class Mono {
    // Error diffusion: the divisor, then right, down and share of each neighbour that gets a part of the error.
    private static final int[] FLOYD_STEINBERG = {16, 1, 0, 7, -1, 1, 3, 0, 1, 5, 1, 1, 1};
    private static final int[] ATKINSON = {8, 1, 0, 1, 2, 0, 1, -1, 1, 1, 0, 1, 1, 1, 1, 1, 0, 2, 1};
    private static final int[] STUCKI = {42, 1, 0, 8, 2, 0, 4,
            -2, 1, 2, -1, 1, 4, 0, 1, 8, 1, 1, 4, 2, 1, 2,
            -2, 2, 1, -1, 2, 2, 0, 2, 4, 1, 2, 2, 2, 2, 1};

    final int width;
    final int stride;
    private final int threshold;
    private final int[] diffusion;
    private final int[] pattern;
    private final ByteArrayOutputStream data = new ByteArrayOutputStream();
    private int rows;
    /** Errors for this row and the next two, shifted by two so that x - 2 is always valid. */
    private final int[][] errors;

    Mono(int width, ImageStyle style) {
        this.width = width;
        this.stride = (width + 7) / 8;
        int method = style.dither;
        diffusion = method == ImageStyle.FLOYD_STEINBERG ? FLOYD_STEINBERG
                : method == ImageStyle.ATKINSON ? ATKINSON
                : method == ImageStyle.STUCKI ? STUCKI : null;
        pattern = method == ImageStyle.ORDERED ? ordered() : method == ImageStyle.HALFTONE ? halftone() : null;
        threshold = method == ImageStyle.NONE ? Math.round(style.threshold * 2.56f) : 128;
        errors = diffusion == null ? null : new int[3][width + 4];
    }

    static int luminance(int argb) {
        int a = argb >>> 24;
        int l = (299 * ((argb >> 16) & 255) + 587 * ((argb >> 8) & 255) + 114 * (argb & 255)) / 1000;
        return (l * a + 255 * (255 - a)) / 255; // transparent prints as white paper
    }

    /** Thresholds of an 8x8 Bayer matrix: an even, regular texture. */
    private static int[] ordered() {
        int[] t = new int[64];
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                int rank = 0;
                for (int bit = 0; bit < 3; bit++) {
                    int a = (x >> bit) & 1, b = (y >> bit) & 1;
                    rank = rank << 2 | (a ^ b) << 1 | b;
                }
                t[y * 8 + x] = rank * 4 + 2;
            }
        }
        return t;
    }

    /** Thresholds that grow round dots on a diagonal grid, as in newspapers. */
    private static int[] halftone() {
        final double[] height = new double[64];
        Integer[] order = new Integer[64];
        for (int i = 0; i < 64; i++) {
            int x = i % 8, y = i / 8;
            height[i] = Math.cos(Math.PI * (x + y) / 4) + Math.cos(Math.PI * (x - y) / 4);
            order[i] = i;
        }
        Arrays.sort(order, (a, b) -> Double.compare(height[a], height[b]));
        int[] t = new int[64];
        for (int rank = 0; rank < 64; rank++) t[order[rank]] = rank * 4 + 2;
        return t;
    }

    /** Adds one row of greys from 0 (black) to 255, placed offset dots from the left edge. */
    void addRow(int[] grey, int count, int offset) {
        byte[] row = new byte[stride];
        for (int x = 0; x < count && x + offset < width; x++) {
            int value = grey[x];
            boolean black;
            if (diffusion != null) {
                value += errors[0][x + 2] / diffusion[0];
                black = value < threshold;
                int e = value - (black ? 0 : 255);
                for (int i = 1; i < diffusion.length; i += 3) {
                    errors[diffusion[i + 1]][x + 2 + diffusion[i]] += e * diffusion[i + 2];
                }
            } else {
                black = value < (pattern == null ? threshold : pattern[(rows & 7) * 8 + (x & 7)]);
            }
            if (black) row[(x + offset) >> 3] |= 0x80 >> ((x + offset) & 7);
        }
        if (errors != null) {
            int[] done = errors[0];
            errors[0] = errors[1];
            errors[1] = errors[2];
            errors[2] = done;
            Arrays.fill(done, 0);
        }
        data.write(row, 0, row.length);
        rows++;
    }

    int height() {
        return rows;
    }

    byte[] bytes() {
        return data.toByteArray();
    }
}
