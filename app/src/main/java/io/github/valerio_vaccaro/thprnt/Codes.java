package io.github.valerio_vaccaro.thprnt;

import android.graphics.Bitmap;
import android.graphics.Color;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.datamatrix.encoder.SymbolShapeHint;
import com.google.zxing.oned.UPCEReader;
import com.google.zxing.pdf417.encoder.Dimensions;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** Barcodes are drawn by the app, because support in printer firmware varies. */
final class Codes {
    static final String TOO_WIDE = "Barcode content is too long for this paper width";
    private static final int PDF_MARGIN = 2;

    private Codes() {}

    static BarcodeFormat format(String name) {
        if (name == null || name.length() == 0) return BarcodeFormat.CODE_128;
        String n = name.toUpperCase(Locale.US).replaceAll("[-_ ]", "");
        if (n.equals("QR")) return BarcodeFormat.QR_CODE;
        for (BarcodeFormat f : BarcodeFormat.values()) {
            if (f.name().replace("_", "").equals(n)) return f;
        }
        throw new IllegalArgumentException("Unknown barcode type: " + name);
    }

    static boolean is2d(BarcodeFormat f) {
        return f == BarcodeFormat.QR_CODE || f == BarcodeFormat.PDF_417
                || f == BarcodeFormat.DATA_MATRIX || f == BarcodeFormat.AZTEC;
    }

    /** Digits without the check digit, or 0 for codes of any length. */
    static int digits(BarcodeFormat f) {
        switch (f) {
            case EAN_13: return 12;
            case UPC_A: return 11;
            case EAN_8:
            case UPC_E: return 7;
            default: return 0;
        }
    }

    /** What people type, made valid: missing check digit added, an even number of digits, capital letters. */
    static String complete(String data, BarcodeFormat f) {
        if (is2d(f) || f == BarcodeFormat.CODE_128) return data;
        String s = data.trim();
        if (digits(f) > 0 && s.length() == digits(f) && s.matches("[0-9]+")) {
            if (f == BarcodeFormat.UPC_E && s.charAt(0) > '1') return s; // not possible, the writer says so
            return s + checkDigit(f == BarcodeFormat.UPC_E ? UPCEReader.convertUPCEtoUPCA(s) : s);
        }
        if (f == BarcodeFormat.ITF) return s.length() % 2 == 1 ? "0" + s : s;
        return s.toUpperCase(Locale.US);
    }

    private static int checkDigit(String digits) {
        int sum = 0;
        for (int i = digits.length() - 1, weight = 3; i >= 0; i--, weight = 4 - weight) {
            sum += (digits.charAt(i) - '0') * weight;
        }
        return (10 - sum % 10) % 10;
    }

    /** @param level error correction of QR codes: L, M, Q or H; anything else means L */
    static BitMatrix matrix(String data, BarcodeFormat f, int paper, String level) throws WriterException {
        Map<EncodeHintType, Object> hints = new EnumMap<EncodeHintType, Object>(EncodeHintType.class);
        if (is2d(f)) hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        if (f == BarcodeFormat.DATA_MATRIX) hints.put(EncodeHintType.DATA_MATRIX_SHAPE, SymbolShapeHint.FORCE_SQUARE);
        if (f == BarcodeFormat.QR_CODE) {
            hints.put(EncodeHintType.MARGIN, 2);
            hints.put(EncodeHintType.ERROR_CORRECTION, "M".equalsIgnoreCase(level) ? ErrorCorrectionLevel.M
                    : "Q".equalsIgnoreCase(level) ? ErrorCorrectionLevel.Q
                    : "H".equalsIgnoreCase(level) ? ErrorCorrectionLevel.H : ErrorCorrectionLevel.L);
        }
        if (f != BarcodeFormat.PDF_417) return new MultiFormatWriter().encode(data, f, 1, 1, hints);

        // Few enough columns to print every module at least two dots wide, if the content allows it.
        hints.put(EncodeHintType.MARGIN, PDF_MARGIN);
        for (int dots = 2; ; dots--) {
            int columns = Math.max(1, Math.min(30, (paper / dots - 69 - 2 * PDF_MARGIN) / 17));
            hints.put(EncodeHintType.PDF417_DIMENSIONS, new Dimensions(1, columns, 3, 90));
            try {
                BitMatrix m = new MultiFormatWriter().encode(data, f, 1, 1, hints);
                // The library turns codes that are higher than wide; asking for a high one turns them back.
                return upright(m) ? m : new MultiFormatWriter().encode(data, f, 1, 2, hints);
            } catch (WriterException e) {
                if (dots == 1) throw e;
            }
        }
    }

    /** Whether a PDF417 code has its start bar, eight modules wide, along the left side. */
    private static boolean upright(BitMatrix m) {
        for (int y = PDF_MARGIN; y < m.getHeight() - PDF_MARGIN; y++) {
            for (int x = PDF_MARGIN; x < PDF_MARGIN + 8; x++) {
                if (!m.get(x, y)) return false;
            }
        }
        return true;
    }

    /**
     * Dots per module. Only whole multiples scan reliably.
     *
     * @param target wanted width in dots, 0 for a sensible default
     */
    static int scale(BitMatrix m, BarcodeFormat f, int target, int paper) {
        boolean square = is2d(f) && f != BarcodeFormat.PDF_417;
        int wanted = target > 0 ? Math.min(target, paper) : square ? paper * 5 / 8 : paper;
        int scale = Math.max(1, wanted / m.getWidth());
        if (target <= 0 && !square) scale = Math.min(scale, 3);
        if (m.getWidth() * scale > paper) throw new IllegalArgumentException(TOO_WIDE);
        return scale;
    }

    static Bitmap draw(BitMatrix m, BarcodeFormat f, int scale, int height) {
        int w = m.getWidth() * scale;
        int h = is2d(f) ? m.getHeight() * scale : (height > 0 ? Math.min(height, 1000) : 80);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        int[] row = new int[w];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                row[x] = m.get(x / scale, is2d(f) ? y / scale : 0) ? Color.BLACK : Color.WHITE;
            }
            b.setPixels(row, 0, w, 0, y, w, 1);
        }
        return b;
    }

    // Contents that phones understand when they scan a code

    static String wifi(String name, String password) {
        return "WIFI:T:" + (password.length() == 0 ? "nopass" : "WPA") + ";S:" + escape(name, "\\;,:\"")
                + (password.length() == 0 ? "" : ";P:" + escape(password, "\\;,:\"")) + ";;";
    }

    static String contact(String name, String phone, String email, String organization) {
        String n = escape(name, "\\;,");
        StringBuilder sb = new StringBuilder("BEGIN:VCARD\nVERSION:3.0\nN:").append(n).append("\nFN:").append(n);
        if (organization.length() > 0) sb.append("\nORG:").append(escape(organization, "\\;,"));
        if (phone.length() > 0) sb.append("\nTEL:").append(phone);
        if (email.length() > 0) sb.append("\nEMAIL:").append(email);
        return sb.append("\nEND:VCARD").toString();
    }

    private static String escape(String s, String special) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (special.indexOf(c) >= 0) sb.append('\\');
            sb.append(c);
        }
        return sb.toString();
    }
}
