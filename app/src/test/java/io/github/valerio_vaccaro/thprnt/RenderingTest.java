package io.github.valerio_vaccaro.thprnt;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.List;

public class RenderingTest {
    private static final int BLACK = 0, WHITE = 255;

    @Test public void wrapsAtWordsAndBreaksLongOnes() {
        assertEquals(Arrays.asList("hello", "world"), TextLayout.wrap("hello world", 8));
        assertEquals(Arrays.asList("abcd", "efgh", "i"), TextLayout.wrap("abcdefghi", 4));
        assertEquals(Arrays.asList("exact fi", "t"), TextLayout.wrap("exact fi t", 8));
        assertEquals(Arrays.asList("a", "", "b"), TextLayout.wrap("a\r\n\r\nb", 8));
        assertEquals(Arrays.asList("    ", "  ab"), TextLayout.wrap("      ab", 4));
    }

    @Test public void columnsFillTheLine() {
        assertEquals("Tea   1.20", TextLayout.columns("Tea", "1.20", 10));
        assertEquals("Long name\n      1.20", TextLayout.columns("Long name", "1.20", 10));
    }

    @Test public void detectsPrinterSafeText() {
        assertTrue(TextLayout.isPlainAscii("Total: 5\n"));
        assertFalse(TextLayout.isPlainAscii("5 \u20ac"));
        assertFalse(TextLayout.isPlainAscii("\u001b@"));
    }

    @Test public void packsPixelsMostSignificantBitFirst() {
        Mono m = new Mono(16, ImageStyle.SHARP);
        m.addRow(new int[] {BLACK, WHITE, WHITE, BLACK}, 4, 0);
        m.addRow(new int[] {BLACK, BLACK}, 2, 7);
        assertArrayEquals(new byte[] {(byte) 0x90, 0, 0x01, (byte) 0x80}, m.bytes());
    }

    private static double black(int method, int grey) {
        ImageStyle style = new ImageStyle();
        style.dither = method;
        Mono m = new Mono(64, style);
        int[] row = new int[64];
        Arrays.fill(row, grey);
        for (int y = 0; y < 64; y++) m.addRow(row, 64, 0);
        int black = 0;
        for (byte b : m.bytes()) black += Integer.bitCount(b & 255);
        return black / 4096.0;
    }

    @Test public void ditheringKeepsAverageBrightness() {
        for (int method = ImageStyle.FLOYD_STEINBERG; method <= ImageStyle.HALFTONE; method++) {
            // Atkinson drops a quarter of the error on purpose, which makes light greys lighter.
            if (method != ImageStyle.ATKINSON) assertEquals("method " + method, 0.25, black(method, 192), 0.03);
            assertEquals("method " + method, 0.5, black(method, 128), 0.03);
            assertEquals(1, black(method, 0), 0);
            assertEquals(0, black(method, 255), 0);
        }
        assertEquals(0, black(ImageStyle.NONE, 128), 0);
        assertEquals(1, black(ImageStyle.NONE, 127), 0);
    }

    @Test public void convertsColors() {
        ImageStyle s = new ImageStyle();
        int red = 0xffff0000;
        assertEquals(76, s.grey(red));
        s.colors = ImageStyle.AVERAGE;
        assertEquals(85, s.grey(red));
        s.colors = ImageStyle.RED;
        assertEquals(255, s.grey(red));
        s.colors = ImageStyle.BLUE;
        assertEquals(0, s.grey(red));
        s.colors = ImageStyle.DARK;
        assertEquals(0, s.grey(red));
        s.colors = ImageStyle.LIGHT;
        assertEquals(255, s.grey(red));
        for (s.colors = 0; s.colors <= ImageStyle.LIGHT; s.colors++) assertEquals(255, s.grey(0)); // transparent
    }

    @Test public void readsStyleFromOtherApps() {
        java.util.Map<String, String> m = new java.util.HashMap<String, String>();
        ImageStyle s = new ImageStyle();
        assertEquals(ImageStyle.NONE, s.with(m::get).dither);
        m.put("dither", "true");
        assertEquals(ImageStyle.FLOYD_STEINBERG, s.with(m::get).dither);
        m.put("dither", "Halftone");
        m.put("colors", "blue");
        m.put("contrast", "500");
        m.put("brightness", "x");
        s = s.with(m::get);
        assertEquals(ImageStyle.HALFTONE, s.dither);
        assertEquals(ImageStyle.BLUE, s.colors);
        assertEquals(100, s.contrast);
        assertEquals(0, s.brightness);
        m.clear();
        m.put("dither", "false");
        assertEquals(ImageStyle.NONE, s.with(m::get).dither);
    }

    @Test public void sharpeningKeepsFlatAreasAndRaisesEdges() {
        int[] row = {100, 100, 100, 200, 200, 200}, out = new int[6];
        ImageStyle.sharpen(row, row, row, out, 6, 2);
        assertEquals(100, out[0]);
        assertTrue(out[2] < 100);
        assertTrue(out[3] > 200);
        assertEquals(200, out[5]);
    }

    @Test public void splitsRasterIntoBands() {
        Mono m = new Mono(384, ImageStyle.SHARP);
        for (int y = 0; y < 130; y++) m.addRow(new int[0], 0, 0);
        byte[] b = new EscPos().raster(m).bytes();
        assertEquals(2 * 8 + 130 * 48, b.length);
        assertArrayEquals(new byte[] {0x1d, 'v', '0', 0, 48, 0, (byte) 128, 0}, Arrays.copyOf(b, 8));
        assertArrayEquals(new byte[] {0x1d, 'v', '0', 0, 48, 0, 2, 0},
                Arrays.copyOfRange(b, 8 + 128 * 48, 16 + 128 * 48));
    }

    @Test public void tonesFollowTheSliders() {
        ImageStyle s = new ImageStyle();
        for (int i = 0; i < 256; i++) assertEquals(i, s.tones(0, 255)[i]);
        s.brightness = -50;
        assertTrue(s.tones(0, 255)[128] < 128);
        assertEquals(0, s.tones(0, 255)[0]);
        assertEquals(255, s.tones(0, 255)[255]);
        s.brightness = 0;
        s.contrast = 50;
        assertTrue(s.tones(0, 255)[64] < 64);
        assertTrue(s.tones(0, 255)[192] > 192);
        s.contrast = 0;
        assertEquals(0, s.tones(100, 200)[100]);
        assertEquals(255, s.tones(100, 200)[200]);
        s.invert = true;
        assertEquals(255, s.tones(0, 255)[0]);
    }

    @Test public void automaticContrastFindsTheUsedGreys() {
        int[] h = new int[256];
        h[90] = h[180] = 500;
        h[0] = h[255] = 5; // specks do not count
        assertArrayEquals(new int[] {90, 180}, ImageStyle.range(h));
        assertArrayEquals(new int[] {0, 255}, ImageStyle.range(new int[256]));
        int[] flat = new int[256];
        flat[200] = 1000;
        assertArrayEquals(new int[] {0, 255}, ImageStyle.range(flat));
    }

    @Test public void feedsLongDistancesInSteps() {
        assertArrayEquals(new byte[] {0x1b, 'J', (byte) 160}, new EscPos().feedDots(20 * 8).bytes());
        assertArrayEquals(new byte[] {0x1b, 'J', (byte) 255, 0x1b, 'J', 65}, new EscPos().feedDots(320).bytes());
        assertEquals(0, new EscPos().feedDots(0).bytes().length);
        assertEquals(0, new EscPos().heat(0).bytes().length);
    }

    @Test public void landscapeAndAutomaticTurnContent() {
        assertFalse(Images.turned(Prefs.PORTRAIT, true));
        assertTrue(Images.turned(Prefs.LANDSCAPE, false));
        assertTrue(Images.turned(Prefs.AUTO, true));
        assertFalse(Images.turned(Prefs.AUTO, false));
    }

    @Test public void sheetsKeepStandardProportions() {
        float[] a4 = Pdf.sheetSize(300, 400, Prefs.PAGE_A4);
        assertEquals(Math.sqrt(2), a4[1] / a4[0], 0.001);
        float[] wide = Pdf.sheetSize(400, 300, Prefs.PAGE_LEGAL);
        assertEquals(14 / 8.5, wide[0] / wide[1], 0.001);
        assertArrayEquals(new float[] {300, 400}, Pdf.sheetSize(300, 400, Prefs.PAGE_OWN), 0);
    }

    private static List<Office.Paragraph> read(String xml) throws Exception {
        return Office.read(new ByteArrayInputStream(xml.getBytes("UTF-8")));
    }

    @Test public void readsWordText() throws Exception {
        List<Office.Paragraph> p = read("<w:document xmlns:w='w'><w:body>"
                + "<w:p><w:pPr><w:pStyle w:val='Heading1'/><w:jc w:val='center'/></w:pPr><w:r><w:t>Title</w:t></w:r></w:p>"
                + "<w:p/>"
                + "<w:p><w:r><w:rPr><w:b/></w:rPr><w:t>all bold</w:t></w:r></w:p>"
                + "<w:p><w:r><w:rPr><w:b/></w:rPr><w:t xml:space='preserve'>some </w:t></w:r><w:r><w:t>bold</w:t></w:r>"
                + "<w:r><w:instrText>PAGE</w:instrText></w:r></w:p>"
                + "<w:p><w:pPr><w:numPr/></w:pPr><w:r><w:t>point</w:t></w:r></w:p>"
                + "<w:tbl><w:tr><w:tc><w:p><w:r><w:t>Tea</w:t></w:r></w:p></w:tc>"
                + "<w:tc><w:p><w:r><w:t>1.20</w:t></w:r></w:p></w:tc></w:tr></w:tbl>"
                + "</w:body></w:document>");
        assertEquals(6, p.size());
        assertEquals("Title", p.get(0).text);
        assertTrue(p.get(0).heading);
        assertEquals(TextStyle.CENTER, p.get(0).align);
        assertEquals("", p.get(1).text);
        assertTrue(p.get(2).bold);
        assertEquals("some bold", p.get(3).text);
        assertFalse(p.get(3).bold);
        assertEquals("- point", p.get(4).text);
        assertEquals("Tea   1.20", Office.row(p.get(5).cells, 10));
    }

    @Test public void readsOpenDocumentText() throws Exception {
        List<Office.Paragraph> p = read("<office:document-content xmlns:office='o' xmlns:text='t'>"
                + "<office:body><text:h>Head</text:h><text:p>a<text:s text:c='2'/>b <text:span>c\n  d</text:span>"
                + "<text:line-break/>e</text:p><text:list><text:list-item><text:p>x</text:p></text:list-item></text:list>"
                + "</office:body></office:document-content>");
        assertEquals(3, p.size());
        assertTrue(p.get(0).heading);
        assertEquals("a  b c d\ne", p.get(1).text);
        assertEquals("- x", p.get(2).text);
    }

    @Test public void ignoresExternalEntities() throws Exception {
        List<Office.Paragraph> p = read("<!DOCTYPE d [<!ENTITY x SYSTEM 'file:///etc/passwd'>]>"
                + "<w:document xmlns:w='w'><w:p><w:r><w:t>a&x;b</w:t></w:r></w:p></w:document>");
        assertEquals("ab", p.get(0).text);
    }

    /** Scans a code as it would be printed. */
    private static String scan(String data, com.google.zxing.BarcodeFormat f, int paper) throws Exception {
        com.google.zxing.common.BitMatrix m = Codes.matrix(data, f, paper, "M");
        int scale = Codes.scale(m, f, 0, paper), margin = 40;
        int w = m.getWidth() * scale + 2 * margin, h = (Codes.is2d(f) ? m.getHeight() * scale : 80) + 2 * margin;
        int[] pixels = new int[w * h];
        Arrays.fill(pixels, 0xffffffff);
        for (int y = margin; y < h - margin; y++) {
            for (int x = margin; x < w - margin; x++) {
                if (m.get((x - margin) / scale, Codes.is2d(f) ? (y - margin) / scale : 0)) pixels[y * w + x] = 0xff000000;
            }
        }
        java.util.Map<com.google.zxing.DecodeHintType, Object> hints =
                new java.util.EnumMap<com.google.zxing.DecodeHintType, Object>(com.google.zxing.DecodeHintType.class);
        hints.put(com.google.zxing.DecodeHintType.POSSIBLE_FORMATS, java.util.Collections.singletonList(f));
        return new com.google.zxing.MultiFormatReader().decode(new com.google.zxing.BinaryBitmap(
                new com.google.zxing.common.HybridBinarizer(new com.google.zxing.RGBLuminanceSource(w, h, pixels))),
                hints).getText();
    }

    @Test public void everyCodeTypeScans() throws Exception {
        String[][] codes = {{"QR_CODE", "https://example.com/\u00e8"}, {"DATA_MATRIX", "Part 1234-AB"},
                {"AZTEC", "Ticket 42"}, {"PDF_417", "Shipping label 42"}, {"CODE_128", "Box-17a"},
                {"EAN_13", "590123412345"}, {"EAN_8", "9638507"}, {"UPC_A", "03600029145"}, {"UPC_E", "0123456"},
                {"CODE_39", "abc-12"}, {"CODE_93", "abc-12"}, {"ITF", "12345678901"}, {"CODABAR", "12345"}};
        for (String[] c : codes) {
            com.google.zxing.BarcodeFormat f = Codes.format(c[0]);
            String data = Codes.complete(c[1], f);
            assertEquals(c[0], data, scan(data, f, 384));
        }
        assertEquals("5901234123457", Codes.complete("590123412345", Codes.format("EAN_13")));
        assertEquals("036000291452", Codes.complete("03600029145", Codes.format("UPC_A")));
    }

    @Test public void longPdf417StaysUprightAndReadable() throws Exception {
        String data = TextLayout.repeat('x', 300) + " end";
        com.google.zxing.BarcodeFormat f = com.google.zxing.BarcodeFormat.PDF_417;
        assertTrue(Codes.scale(Codes.matrix(data, f, 384, null), f, 0, 384) >= 2);
        assertEquals(data, scan(data, f, 384));
    }

    @Test public void escapesWifiAndContacts() {
        assertEquals("WIFI:T:WPA;S:My\\;net;P:a\\:b;;", Codes.wifi("My;net", "a:b"));
        assertEquals("WIFI:T:nopass;S:Free;;", Codes.wifi("Free", ""));
        assertTrue(Codes.contact("Ann, Lee", "1", "", "").contains("\nFN:Ann\\, Lee\nTEL:1\nEND"));
    }
}
