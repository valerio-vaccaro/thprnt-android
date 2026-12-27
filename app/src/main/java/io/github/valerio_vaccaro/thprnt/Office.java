package io.github.valerio_vaccaro.thprnt;

import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

import java.io.File;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;

/** Reads the text of Word (.docx) and OpenDocument (.odt) files. Pictures and page layout are left out. */
final class Office {
    static final String UNSUPPORTED = "This type of file cannot be printed. Save it as PDF and print that.";
    private static final int MAX_CHARS = 1024 * 1024;
    private static final long MAX_XML_BYTES = 64L * 1024 * 1024;

    static final class Paragraph {
        final String text;
        final boolean heading;
        final boolean bold;
        /** -1 when the document does not say. */
        final int align;
        /** Set for a table row, null otherwise. */
        final List<String> cells;

        Paragraph(String text, boolean heading, boolean bold, int align, List<String> cells) {
            this.text = text;
            this.heading = heading;
            this.bold = bold;
            this.align = align;
            this.cells = cells;
        }
    }

    private Office() {}

    static boolean isZip(File f) throws IOException {
        byte[] head = Content.read(f, 4);
        return head.length == 4 && head[0] == 'P' && head[1] == 'K' && head[2] == 3 && head[3] == 4;
    }

    static void render(File f, Sink sink, TextStyle base) throws IOException {
        List<Paragraph> paragraphs;
        ZipFile zip = new ZipFile(f);
        try {
            ZipEntry xml = zip.getEntry("word/document.xml");
            if (xml == null) xml = zip.getEntry("content.xml");
            if (xml == null) throw new IOException(UNSUPPORTED);
            paragraphs = read(zip.getInputStream(xml));
        } finally {
            zip.close();
        }
        for (Paragraph p : paragraphs) {
            if (sink.full()) return;
            TextStyle style = new TextStyle(p.align < 0 ? base.align : p.align,
                    p.heading ? base.size + 1 : base.size, base.bold || p.bold || p.heading, base.underline);
            sink.text(p.cells == null ? p.text : row(p.cells, sink.columns(style.size)), style);
        }
    }

    /** Two cells go to the two edges of the paper, like on a receipt. */
    static String row(List<String> cells, int columns) {
        if (cells.size() == 2) return TextLayout.columns(cells.get(0), cells.get(1), columns);
        StringBuilder sb = new StringBuilder();
        for (String cell : cells) {
            if (sb.length() > 0) sb.append(" | ");
            sb.append(cell);
        }
        return sb.toString();
    }

    static List<Paragraph> read(InputStream xml) throws IOException {
        Reader reader = new Reader();
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(false); // both formats always use the same prefixes
            factory.newSAXParser().parse(new Limited(xml), reader);
        } catch (SAXException e) {
            throw new IOException("Cannot read this document: " + e.getMessage());
        } catch (ParserConfigurationException e) {
            throw new IOException("Cannot read this document: " + e.getMessage());
        } finally {
            xml.close();
        }
        return reader.out;
    }

    /** Small files can unpack to enormous ones. */
    private static final class Limited extends FilterInputStream {
        private long left = MAX_XML_BYTES;

        Limited(InputStream in) {
            super(in);
        }

        @Override public int read() throws IOException {
            int b = super.read();
            if (b >= 0) count(1);
            return b;
        }

        @Override public int read(byte[] b, int off, int len) throws IOException {
            int n = super.read(b, off, len);
            if (n > 0) count(n);
            return n;
        }

        private void count(int n) throws IOException {
            left -= n;
            if (left < 0) throw new IOException("Document is too large to print");
        }
    }

    private static final class Reader extends DefaultHandler {
        final List<Paragraph> out = new ArrayList<Paragraph>();
        private final StringBuilder text = new StringBuilder();
        private int total;
        private int skip; // depth inside an element whose content is not printed

        private boolean openDocument;
        private int paragraphs; // depth, text boxes nest them
        private boolean inText;
        private boolean heading;
        private boolean listItem;
        private int align = -1;
        private boolean inRun;
        private boolean runBold;
        private boolean boldText;
        private boolean plainText;

        private int tables; // depth, a table inside a cell becomes part of the cell
        private List<String> cells;
        private StringBuilder cell;

        @Override public InputSource resolveEntity(String publicId, String systemId) {
            return new InputSource(new StringReader("")); // never fetch anything a document refers to
        }

        private static boolean skipped(String name) {
            return name.equals("mc:Fallback") || name.equals("text:note") || name.equals("office:annotation")
                    || name.equals("text:tracked-changes");
        }

        @Override public void startElement(String uri, String local, String name, Attributes a) {
            if (skip > 0 || skipped(name)) {
                skip++;
                return;
            }
            if (name.equals("office:document-content")) openDocument = true;
            String val = a.getValue("w:val");
            if (name.equals("w:p") || name.equals("text:p") || name.equals("text:h")) {
                if (text.length() > 0) flush();
                paragraphs++;
                heading = name.equals("text:h");
            } else if (name.equals("w:pStyle")) {
                heading = val != null && (val.startsWith("Heading") || val.equals("Title"));
            } else if (name.equals("w:jc")) {
                if (paragraphs > 0) align = "end".equals(val) ? TextStyle.RIGHT : TextStyle.parseAlign(val, -1);
            } else if (name.equals("w:numPr") || name.equals("text:list-item")) {
                listItem = true;
            } else if (name.equals("w:r")) {
                inRun = true;
                runBold = false;
            } else if (name.equals("w:b")) {
                if (inRun) runBold = val == null || !(val.equals("0") || val.equals("false") || val.equals("off"));
            } else if (name.equals("w:t")) {
                inText = true;
            } else if (name.equals("w:br") || name.equals("w:cr") || name.equals("text:line-break")) {
                text.append('\n');
            } else if (name.equals("text:tab") || (name.equals("w:tab") && inRun)) {
                text.append('\t');
            } else if (name.equals("text:s")) {
                text.append(TextLayout.repeat(' ', spaces(a.getValue("text:c"))));
            } else if (name.equals("w:tbl") || name.equals("table:table")) {
                tables++;
            } else if (tables == 1 && (name.equals("w:tr") || name.equals("table:table-row"))) {
                cells = new ArrayList<String>();
            } else if (tables == 1 && cells != null && (name.equals("w:tc") || name.equals("table:table-cell"))) {
                cell = new StringBuilder();
            }
        }

        private static int spaces(String count) {
            try {
                return count == null ? 1 : Math.min(200, Integer.parseInt(count));
            } catch (NumberFormatException e) {
                return 1;
            }
        }

        @Override public void characters(char[] ch, int start, int length) throws SAXException {
            total += length;
            if (total > MAX_CHARS) throw new SAXException("too much text");
            if (skip > 0 || paragraphs == 0) return;
            if (inText) {
                text.append(ch, start, length);
                for (int i = start; i < start + length; i++) {
                    if (ch[i] > ' ') {
                        if (runBold) boldText = true;
                        else plainText = true;
                        break;
                    }
                }
            } else if (openDocument) {
                // Line breaks and indents in the file itself only count as one space.
                for (int i = start; i < start + length; i++) {
                    boolean space = ch[i] <= ' ';
                    if (!space) text.append(ch[i]);
                    else if (text.length() > 0 && text.charAt(text.length() - 1) > ' ') text.append(' ');
                }
            }
        }

        @Override public void endElement(String uri, String local, String name) {
            if (skip > 0) {
                skip--;
                return;
            }
            if (name.equals("w:p") || name.equals("text:p") || name.equals("text:h")) {
                flush();
                paragraphs--;
            } else if (name.equals("w:t")) {
                inText = false;
            } else if (name.equals("w:r")) {
                inRun = false;
            } else if (name.equals("text:list-item")) {
                listItem = false;
            } else if (name.equals("w:tbl") || name.equals("table:table")) {
                tables--;
            } else if (tables == 1 && cell != null && (name.equals("w:tc") || name.equals("table:table-cell"))) {
                cells.add(cell.toString().trim());
                cell = null;
            } else if (tables == 1 && cells != null && (name.equals("w:tr") || name.equals("table:table-row"))) {
                StringBuilder all = new StringBuilder();
                for (String c : cells) all.append(c);
                if (all.length() > 0) out.add(new Paragraph("", false, false, -1, cells));
                cells = null;
            }
        }

        private void flush() {
            String s = text.toString();
            if (cell != null) {
                if (cell.length() > 0) cell.append(' ');
                cell.append(s.replace('\n', ' '));
            } else {
                if (listItem && s.length() > 0) s = "- " + s;
                out.add(new Paragraph(s, heading, boldText && !plainText, align, null));
            }
            text.setLength(0);
            heading = false;
            listItem = false;
            boldText = false;
            plainText = false;
            align = -1;
        }
    }
}
