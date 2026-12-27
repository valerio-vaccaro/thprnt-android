package io.github.valerio_vaccaro.thprnt;

import java.util.ArrayList;
import java.util.List;

/** Fixed-width text layout for the printer's built-in font. */
final class TextLayout {
    private TextLayout() {}

    /** True if the built-in font can print the text whatever code page the printer uses. */
    static boolean isPlainAscii(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c < 0x20 || c > 0x7e) && c != '\n' && c != '\r' && c != '\t') return false;
        }
        return true;
    }

    static List<String> wrap(String text, int cols) {
        List<String> out = new ArrayList<String>();
        String clean = text.replace("\r\n", "\n").replace('\r', '\n').replace("\t", "    ");
        for (String line : clean.split("\n", -1)) {
            while (line.length() > cols) {
                int cut = line.lastIndexOf(' ', cols);
                if (cut <= 0 || line.substring(0, cut).trim().length() == 0) {
                    out.add(line.substring(0, cols));
                    line = line.substring(cols);
                } else {
                    out.add(line.substring(0, cut));
                    line = line.substring(cut + 1);
                }
            }
            out.add(line);
        }
        return out;
    }

    /** Left text and right text on one line, e.g. "Coffee ........ 1.20". */
    static String columns(String left, String right, int cols) {
        List<String> lines = wrap(left, cols);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size() - 1; i++) sb.append(lines.get(i)).append('\n');
        String last = lines.get(lines.size() - 1);
        sb.append(last);
        int gap = cols - last.length() - right.length();
        if (gap < 1) {
            sb.append('\n');
            gap = Math.max(0, cols - right.length());
        }
        return sb.append(repeat(' ', gap)).append(right).toString();
    }

    static String repeat(char c, int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append(c);
        return sb.toString();
    }
}
