package io.github.valerio_vaccaro.thprnt;

import java.io.ByteArrayOutputStream;

/** Builds the ESC/POS byte stream understood by GOOJPRT and compatible printers. */
final class EscPos {
    /** Raster images are sent in short bands because portable printers have little memory. */
    static final int BAND_ROWS = 128;

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();

    EscPos init() {
        cmd(0x1b, '@');          // reset
        return cmd(0x1c, '.');   // leave Chinese character mode, the GOOJPRT default
    }

    /** One already wrapped line in the built-in 12x24 font. */
    EscPos line(String ascii, TextStyle s) {
        cmd(0x1b, 'a', s.align);
        cmd(0x1b, 'E', s.bold ? 1 : 0);
        cmd(0x1b, '-', s.underline ? 1 : 0);
        cmd(0x1d, '!', (s.size - 1) << 4 | (s.size - 1));
        for (int i = 0; i < ascii.length(); i++) out.write(ascii.charAt(i));
        out.write('\n');
        return this;
    }

    EscPos resetStyle() {
        cmd(0x1b, 'a', 0);
        cmd(0x1b, 'E', 0);
        cmd(0x1b, '-', 0);
        return cmd(0x1d, '!', 0);
    }

    EscPos raster(Mono m) {
        byte[] data = m.bytes();
        for (int y = 0; y < m.height(); y += BAND_ROWS) {
            int rows = Math.min(BAND_ROWS, m.height() - y);
            cmd(0x1d, 'v', '0', 0, m.stride & 255, m.stride >> 8, rows & 255, rows >> 8);
            out.write(data, y * m.stride, rows * m.stride);
        }
        return this;
    }

    EscPos feed(int lines) {
        return lines > 0 ? cmd(0x1b, 'd', Math.min(lines, 255)) : this;
    }

    /** Exact paper feed, 8 dots per millimetre. */
    EscPos feedDots(int dots) {
        for (; dots > 0; dots -= 255) cmd(0x1b, 'J', Math.min(dots, 255));
        return this;
    }

    /**
     * Heating time of the print head, understood by GOOJPRT and many similar printers.
     *
     * @param level 0 leaves the printer's own setting, 1 light, 2 dark, 3 very dark
     */
    EscPos heat(int level) {
        if (level <= 0) return this;
        return cmd(0x1b, '7', 7, level == 1 ? 50 : level == 2 ? 120 : 180, level == 3 ? 4 : 2);
    }

    EscPos cut() {
        return cmd(0x1d, 'V', 66, 0);
    }

    EscPos raw(byte[] bytes) {
        out.write(bytes, 0, bytes.length);
        return this;
    }

    byte[] bytes() {
        return out.toByteArray();
    }

    private EscPos cmd(int... bytes) {
        for (int b : bytes) out.write(b);
        return this;
    }
}
