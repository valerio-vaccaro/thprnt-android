package io.github.valerio_vaccaro.thprnt;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** A page that exercises every kind of content, written in the public document format. */
final class TestPage {
    private TestPage() {}

    static String json(Prefs prefs) {
        try {
            return new JSONArray()
                    .put(new JSONObject().put("text", "thprnt").put("align", "center").put("size", 2).put("bold", true))
                    .put(new JSONObject().put("text", "Thermal printer").put("align", "center"))
                    .put(new JSONObject().put("text", prefs.paperMm() + " mm, " + prefs.dots() + " dots").put("align", "center"))
                    .put(new JSONObject().put("type", "line"))
                    .put(new JSONObject().put("type", "columns").put("left", "Left").put("right", "Right"))
                    .put(new JSONObject().put("text", "Bold").put("bold", true))
                    .put(new JSONObject().put("text", "Underline").put("underline", true))
                    .put("Any language: \u00e8 \u20ac \u4f60\u597d \u041f\u0440\u0438\u0432\u0435\u0442")
                    .put(new JSONObject().put("type", "line"))
                    .put(new JSONObject().put("type", "qr").put("data", "thprnt test"))
                    .put(new JSONObject().put("type", "barcode").put("data", "TEST-1234"))
                    .toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }
}
