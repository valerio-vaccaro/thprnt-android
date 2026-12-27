package io.github.valerio_vaccaro.thprnt;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Html;
import android.util.Base64;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

/**
 * A print request from another app, as described in README.md. Every entry point (share menu,
 * PRINT activity, broadcast, service, link) reads the same extras through this class.
 */
final class PrintRequest {
    static final String ACTION_PRINT = "io.github.valerio_vaccaro.thprnt.action.PRINT";
    static final String EXTRA_ERROR = "error";

    private static final String[] LINK_PARAMS = {
            "text", "align", "size", "bold", "underline", "qr", "barcode", "barcode_type",
            "document", "copies", "feed", "cut"};
    private static final int MAX_TEXT_BYTES = 1024 * 1024;

    private final Context context;
    private final Bundle extras;
    private final Uri data;
    private final Prefs prefs;
    private volatile int orientation;
    private volatile boolean canTurn;
    private volatile ImageStyle adjusted;

    PrintRequest(Context context, Bundle extras, Uri data) {
        this.context = context.getApplicationContext();
        this.extras = extras == null ? new Bundle() : extras;
        this.data = data;
        this.prefs = new Prefs(context);
        this.orientation = Prefs.parseOrientation(string("orientation"), prefs.orientation());
    }

    static PrintRequest from(Context c, Intent intent) {
        Uri uri = intent.getData();
        if (uri == null || !"thprnt".equals(uri.getScheme())) {
            return new PrintRequest(c, intent.getExtras(), uri);
        }
        // thprnt://print?text=Hello&qr=... Links may come from web pages, so they carry no file addresses.
        Bundle b = new Bundle();
        if (uri.isHierarchical()) {
            for (String key : LINK_PARAMS) {
                String value = uri.getQueryParameter(key);
                if (value != null) b.putString(key, value);
            }
        }
        return new PrintRequest(c, b, null);
    }

    int copies() {
        return Math.max(1, Math.min(99, integer("copies", 1)));
    }

    int orientation() {
        return orientation;
    }

    void setOrientation(int orientation) {
        this.orientation = orientation;
    }

    /** The user's changes in the preview, or else the settings with the wishes of the other app. */
    ImageStyle imageStyle() {
        ImageStyle s = adjusted;
        return s != null ? s : prefs.imageStyle().with(key -> {
            Object o = extras.get(key);
            return o instanceof Boolean ? o.toString() : string(key);
        });
    }

    /** Sets the look of images for this print; null goes back to the settings. */
    void setImageStyle(ImageStyle style) {
        adjusted = style;
    }

    /** Whether the content has images or pages that follow the orientation. Known after rendering. */
    boolean canTurn() {
        return canTurn;
    }

    /** Printer bytes for one copy. */
    byte[] toBytes() throws Exception {
        Sink.Printer sink = new Sink.Printer(prefs);
        render(sink);
        end(sink);
        if (bool("cut", prefs.cut())) sink.cut();
        return sink.out.bytes();
    }

    /** Blank paper after the content. Other apps give it in lines, the app's own setting is in millimetres. */
    private void end(Sink sink) {
        int lines = integer("feed", -1);
        if (lines >= 0) sink.feed(lines);
        else sink.end(prefs);
    }

    private TextStyle style() {
        return new TextStyle(TextStyle.parseAlign(string("align"), prefs.align()),
                integer("size", prefs.textSize()), bool("bold", prefs.bold()), bool("underline", false));
    }

    Sink.Preview toPreview() throws Exception {
        Sink.Preview sink = new Sink.Preview(prefs.dots());
        render(sink);
        end(sink);
        return sink;
    }

    private void render(Sink sink) throws Exception {
        boolean any = false;

        String document = string("document");
        if (document != null) {
            document(sink, document);
            any = true;
        }

        String text = string("text");
        if (text == null) text = string(Intent.EXTRA_TEXT);
        if (text != null && text.length() > 0) {
            sink.text(text, style());
            any = true;
        }

        if (data != null) {
            uri(sink, data);
            any = true;
        }
        any |= streams(sink, extras.get(Intent.EXTRA_STREAM), data);
        any |= streams(sink, extras.get("image"), null);

        String barcode = string("barcode");
        if (barcode != null) {
            code(sink, barcode, Codes.format(string("barcode_type")), 0, 0, true, TextStyle.CENTER, null);
            any = true;
        }
        String qr = string("qr");
        if (qr != null) {
            code(sink, qr, BarcodeFormat.QR_CODE, 0, 0, false, TextStyle.CENTER, null);
            any = true;
        }

        Object raw = extras.get("raw");
        if (raw instanceof byte[]) {
            sink.raw((byte[]) raw);
            any = true;
        } else if (string("raw_base64") != null) {
            sink.raw(Base64.decode(string("raw_base64"), Base64.DEFAULT));
            any = true;
        }

        if (!any) throw new IOException("There is nothing to print in this request");
    }

    /** @param already content that was printed from the intent's data and must not be repeated */
    private boolean streams(Sink sink, Object value, Uri already) throws Exception {
        if (value instanceof List) {
            boolean any = false;
            for (Object o : (List<?>) value) any |= streams(sink, o, already);
            return any;
        }
        if (value instanceof byte[]) {
            file(sink, Content.copy(context, new ByteArrayInputStream((byte[]) value)));
            return true;
        }
        Uri uri = value instanceof Uri ? (Uri) value
                : value instanceof String ? Uri.parse((String) value) : null;
        if (uri == null || uri.equals(already)) return false;
        uri(sink, uri);
        return true;
    }

    private void uri(Sink sink, Uri uri) throws Exception {
        if (!sink.full()) file(sink, Content.copy(context, uri));
    }

    private void file(Sink sink, File f) throws Exception {
        try {
            if (Content.isPdf(f)) {
                if (Build.VERSION.SDK_INT < 21) throw new IOException("Printing PDF files needs Android 5 or newer");
                canTurn = true;
                Pdf.render(f, sink, imageStyle(), orientation, prefs.page());
            } else if (Images.isImage(f)) {
                canTurn = true;
                ImageStyle style = imageStyle();
                int max = style.dots(sink.width);
                sink.bitmap(Images.load(f, prefs.enlarge() ? max : 0, max, orientation), style.position, style);
            } else if (Office.isZip(f)) {
                Office.render(f, sink, style());
            } else {
                byte[] bytes = Content.read(f, MAX_TEXT_BYTES);
                for (byte b : bytes) {
                    if (b == 0) throw new IOException(Office.UNSUPPORTED);
                }
                String text = new String(bytes, "UTF-8");
                if (text.startsWith("\ufeff")) text = text.substring(1);
                if (text.startsWith("{\\rtf")) throw new IOException(Office.UNSUPPORTED);
                sink.text(isHtml(text) ? fromHtml(text) : text, style());
            }
        } finally {
            f.delete();
        }
    }

    private static boolean isHtml(String text) {
        String start = text.substring(0, Math.min(200, text.length())).trim().toLowerCase(Locale.US);
        return start.startsWith("<!doctype html") || start.startsWith("<html");
    }

    @SuppressWarnings("deprecation") // the replacement needs Android 7
    private static String fromHtml(String html) {
        String body = html.replaceAll("(?is)<(head|script|style)\\b.*?</\\1\\s*>", "")
                // Html.fromHtml knows neither tables nor, before Android 7, lists.
                .replaceAll("(?i)</t[dh]\\s*>\\s*(?=<t[dh]\\b)", " | ")
                .replaceAll("(?i)</tr\\s*>", "<br>")
                .replaceAll("(?i)<li\\b[^>]*>", "<br>- ")
                .replaceAll("(?i)</?(ul|ol|li)\\b[^>]*>", "");
        return Html.fromHtml(body).toString().replace("\ufffc", "").replace('\u00a0', ' ')
                .replaceAll("\n{3,}", "\n\n").trim();
    }

    private static void code(Sink sink, String value, BarcodeFormat f, int width, int height,
                             boolean label, int align, String level) throws Exception {
        BitMatrix m = Codes.matrix(value, f, sink.width, level);
        sink.bitmap(Codes.draw(m, f, Codes.scale(m, f, width, sink.width), height), align, ImageStyle.SHARP);
        if (label && !Codes.is2d(f)) sink.text(value, new TextStyle(align, 1, false, false));
    }

    // JSON documents

    private void document(Sink sink, String json) throws Exception {
        JSONArray items;
        try {
            items = json.trim().startsWith("[") ? new JSONArray(json) : new JSONObject(json).getJSONArray("content");
        } catch (JSONException e) {
            throw new IOException("Invalid document: " + e.getMessage());
        }
        for (int i = 0; i < items.length() && !sink.full(); i++) {
            if (items.get(i) instanceof String) {
                sink.text(items.getString(i), new TextStyle(TextStyle.LEFT, 1, false, false));
            } else {
                item(sink, items.getJSONObject(i));
            }
        }
    }

    private void item(Sink sink, JSONObject o) throws Exception {
        String type = o.optString("type", "text");
        int size = Math.max(1, Math.min(8, o.optInt("size", 1)));
        boolean isText = type.equals("text") || type.equals("columns");
        TextStyle style = new TextStyle(
                TextStyle.parseAlign(o.optString("align"), isText ? TextStyle.LEFT : TextStyle.CENTER),
                size, o.optBoolean("bold"), o.optBoolean("underline"));
        if (type.equals("text")) {
            sink.text(o.getString("text"), style);
        } else if (type.equals("columns")) {
            sink.text(TextLayout.columns(o.optString("left"), o.optString("right"), sink.columns(size)), style);
        } else if (type.equals("line")) {
            String c = o.optString("char", "-");
            sink.text(TextLayout.repeat(c.length() == 0 ? '-' : c.charAt(0), sink.columns(1)),
                    new TextStyle(TextStyle.LEFT, 1, false, false));
        } else if (type.equals("image")) {
            File f = o.has("base64")
                    ? Content.copy(context, new ByteArrayInputStream(Base64.decode(o.getString("base64"), Base64.DEFAULT)))
                    : Content.copy(context, Uri.parse(o.getString("uri")));
            try {
                int turn = Prefs.parseOrientation(o.optString("orientation"), Prefs.PORTRAIT);
                sink.bitmap(Images.load(f, o.optInt("width"), sink.width, turn), style.align,
                        prefs.imageStyle().with(key -> o.has(key) ? o.optString(key) : null));
            } finally {
                f.delete();
            }
        } else if (type.equals("qr")) {
            code(sink, o.getString("data"), BarcodeFormat.QR_CODE, o.optInt("width"), 0, false, style.align,
                    o.optString("level"));
        } else if (type.equals("barcode")) {
            code(sink, o.getString("data"), Codes.format(o.optString("format")), o.optInt("width"),
                    o.optInt("height"), o.optBoolean("label", true), style.align,
                    o.optString("level"));
        } else if (type.equals("feed")) {
            sink.feed(o.optInt("lines", 1));
        } else if (type.equals("cut")) {
            sink.cut();
        } else if (type.equals("raw")) {
            sink.raw(Base64.decode(o.getString("base64"), Base64.DEFAULT));
        } else {
            throw new IOException("Unknown document item: " + type);
        }
    }

    // Extras are read leniently because tools like Tasker and adb often send everything as strings.

    private String string(String key) {
        Object o = extras.get(key);
        return o instanceof CharSequence || o instanceof Number ? o.toString() : null;
    }

    private int integer(String key, int fallback) {
        String s = string(key);
        if (s == null) return fallback;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    boolean bool(String key, boolean fallback) {
        Object o = extras.get(key);
        if (o instanceof Boolean) return (Boolean) o;
        String s = string(key);
        return s == null ? fallback : s.equals("1") || s.equalsIgnoreCase("true");
    }
}
