package io.github.valerio_vaccaro.thprnt;

final class TextStyle {
    static final int LEFT = 0, CENTER = 1, RIGHT = 2;

    final int align;
    final int size;
    final boolean bold;
    final boolean underline;

    TextStyle(int align, int size, boolean bold, boolean underline) {
        this.align = align;
        this.size = Math.max(1, Math.min(8, size));
        this.bold = bold;
        this.underline = underline;
    }

    static int parseAlign(String s, int fallback) {
        if ("left".equalsIgnoreCase(s)) return LEFT;
        if ("center".equalsIgnoreCase(s) || "centre".equalsIgnoreCase(s)) return CENTER;
        if ("right".equalsIgnoreCase(s)) return RIGHT;
        return fallback;
    }
}
