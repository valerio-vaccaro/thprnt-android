package io.github.valerio_vaccaro.thprnt;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class Prefs {
    static final String BLUETOOTH = "bluetooth", USB = "usb", TCP = "tcp";

    /** Content as it is, turned so that its width runs along the roll, or turned only if it is wide. */
    static final int PORTRAIT = 0, LANDSCAPE = 1, AUTO = 2;

    /** Whole page in its own proportions, on a sheet of a fixed format, or only the printed area. */
    static final int PAGE_OWN = 0, PAGE_A4 = 1, PAGE_LETTER = 2, PAGE_LEGAL = 3, PAGE_CONTENT = 4;

    private final SharedPreferences p;

    Prefs(Context c) {
        p = c.getSharedPreferences("printer", Context.MODE_PRIVATE);
    }

    /** One of the constants above, or null when no printer was chosen yet. */
    String type() {
        return p.getString("type", null);
    }

    /** Bluetooth MAC, USB "vendor:product" or "host:port". */
    String address() {
        return p.getString("address", "");
    }

    String name() {
        return p.getString("name", "");
    }

    /** A printer the user chose before, with its own name and paper width. */
    static final class Printer {
        final String type;
        final String address;
        final String name;
        final int dots;

        Printer(String type, String address, String name, int dots) {
            this.type = type;
            this.address = address;
            this.name = name;
            this.dots = dots;
        }

        boolean is(String type, String address) {
            return this.type.equals(type) && this.address.equals(address);
        }
    }

    List<Printer> printers() {
        List<Printer> list = parse(p.getString("printers", "[]"));
        if (type() != null && find(list, type(), address()) < 0) { // chosen before the list existed
            list.add(new Printer(type(), address(), name(), dots()));
        }
        return list;
    }

    /** Uses this printer from now on and remembers it. A known printer keeps its name and paper width. */
    void setPrinter(String type, String address, String name) {
        List<Printer> list = printers();
        int i = find(list, type, address);
        if (i < 0) {
            list.add(new Printer(type, address, name, dots()));
            i = list.size() - 1;
        }
        Printer chosen = list.get(i);
        p.edit().putString("printers", format(list)).putString("type", type).putString("address", address)
                .putString("name", chosen.name).putInt("dots", chosen.dots).commit();
    }

    void rename(Printer printer, String name) {
        replace(printer, new Printer(printer.type, printer.address, name, printer.dots));
    }

    void forget(Printer printer) {
        replace(printer, null);
    }

    /** Printable dots per line, for the printer in use. */
    void setDots(int dots) {
        p.edit().putInt("dots", dots).commit();
        if (type() != null) {
            Printer now = new Printer(type(), address(), name(), dots);
            replace(now, now);
        }
    }

    private void replace(Printer old, Printer with) {
        List<Printer> list = printers();
        int i = find(list, old.type, old.address);
        if (i < 0) return;
        if (with == null) list.remove(i);
        else list.set(i, with);
        SharedPreferences.Editor edit = p.edit().putString("printers", format(list));
        if (old.is(type(), address())) {
            if (with == null) edit.remove("type").remove("address").remove("name");
            else edit.putString("name", with.name);
        }
        edit.commit();
    }

    private static int find(List<Printer> list, String type, String address) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).is(type, address)) return i;
        }
        return -1;
    }

    private static List<Printer> parse(String json) {
        List<Printer> list = new ArrayList<Printer>();
        try {
            JSONArray a = new JSONArray(json);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                list.add(new Printer(o.getString("type"), o.getString("address"), o.getString("name"), o.getInt("dots")));
            }
            return list;
        } catch (JSONException e) {
            throw new IllegalStateException(e); // only this class writes it
        }
    }

    private static String format(List<Printer> list) {
        try {
            JSONArray a = new JSONArray();
            for (Printer x : list) {
                a.put(new JSONObject().put("type", x.type).put("address", x.address)
                        .put("name", x.name).put("dots", x.dots));
            }
            return a.toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Printable dots per line. */
    int dots() {
        return p.getInt("dots", p.getInt("paper", 58) == 80 ? 576 : 384); // "paper" was used by early builds
    }

    int paperMm() {
        return paperMm(dots());
    }

    static int paperMm(int dots) {
        return dots <= 384 ? 58 : dots <= 576 ? 80 : 110;
    }

    /** Blank paper after each copy, so that the tear bar or cutter does not hit the content. */
    int endMm() {
        return p.getInt("end_mm", 20);
    }

    boolean cut() {
        return p.getBoolean("cut", false);
    }

    /** Heating time of the print head, see {@link EscPos#heat}. */
    int heat() {
        return p.getInt("heat", 0);
    }

    // Defaults for text that does not come with its own style

    int textSize() {
        return p.getInt("text_size", 1);
    }

    int align() {
        return p.getInt("align", TextStyle.LEFT);
    }

    boolean bold() {
        return p.getBoolean("bold", false);
    }

    // Images and documents

    int orientation() {
        return p.getInt("orientation", PORTRAIT);
    }

    ImageStyle imageStyle() {
        ImageStyle s = new ImageStyle();
        // Early builds had only an on/off switch and four levels of darkness.
        s.dither = p.getInt("dithering", p.getBoolean("dither", true) ? ImageStyle.FLOYD_STEINBERG : ImageStyle.NONE);
        int darkness = p.getInt("darkness", 0);
        s.brightness = p.getInt("brightness", darkness < 0 ? 30 : darkness == 0 ? 0 : darkness == 1 ? -30 : -55);
        s.contrast = p.getInt("contrast", s.contrast);
        s.autoContrast = p.getBoolean("auto_contrast", s.autoContrast);
        s.colors = p.getInt("colors", s.colors);
        s.sharpen = p.getInt("sharpen", s.sharpen);
        s.threshold = p.getInt("threshold", s.threshold);
        s.invert = p.getBoolean("invert", s.invert);
        s.mirror = p.getBoolean("mirror", s.mirror);
        s.width = p.getInt("image_width", s.width);
        s.position = p.getInt("image_position", s.position);
        return s;
    }

    void setImageStyle(ImageStyle s) {
        p.edit().putInt("dithering", s.dither).putInt("brightness", s.brightness).putInt("contrast", s.contrast)
                .putBoolean("auto_contrast", s.autoContrast).putInt("colors", s.colors).putInt("sharpen", s.sharpen)
                .putInt("threshold", s.threshold).putBoolean("invert", s.invert).putBoolean("mirror", s.mirror)
                .putInt("image_width", s.width).putInt("image_position", s.position).commit();
    }

    /** Blank paper added to {@link #endMm} when the last thing printed is an image or a PDF page. */
    int imageEndMm() {
        return p.getInt("image_end_mm", 15);
    }

    /** Whether images smaller than the paper are enlarged to its full width. */
    boolean enlarge() {
        return p.getBoolean("enlarge", false);
    }

    /** Format of PDF pages, one of the PAGE constants. */
    int page() {
        return p.getInt("page", PAGE_OWN);
    }

    /** Whether other apps may print without showing anything on screen. */
    boolean background() {
        return p.getBoolean("background", true);
    }

    void set(String key, boolean value) {
        p.edit().putBoolean(key, value).commit();
    }

    void set(String key, int value) {
        p.edit().putInt(key, value).commit();
    }

    /** Everything back to its default except the printers with their names and paper widths. */
    void reset() {
        String type = type(), address = address(), name = name(), printers = format(printers());
        p.edit().clear().putString("printers", printers).commit();
        if (type != null) setPrinter(type, address, name);
    }

    static int parseOrientation(String s, int fallback) {
        if ("portrait".equalsIgnoreCase(s)) return PORTRAIT;
        if ("landscape".equalsIgnoreCase(s)) return LANDSCAPE;
        if ("auto".equalsIgnoreCase(s)) return AUTO;
        return fallback;
    }
}
