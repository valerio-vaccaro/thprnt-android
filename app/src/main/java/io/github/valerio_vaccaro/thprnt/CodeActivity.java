package io.github.valerio_vaccaro.thprnt;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.TextView;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Makes QR codes, Data Matrix codes, barcodes and others, with a live preview. */
public class CodeActivity extends Activity {
    private static final BarcodeFormat[] SQUARE = {
            BarcodeFormat.QR_CODE, BarcodeFormat.DATA_MATRIX, BarcodeFormat.AZTEC, BarcodeFormat.PDF_417};
    private static final BarcodeFormat[] BARS = {
            BarcodeFormat.CODE_128, BarcodeFormat.EAN_13, BarcodeFormat.EAN_8, BarcodeFormat.UPC_A,
            BarcodeFormat.UPC_E, BarcodeFormat.CODE_39, BarcodeFormat.CODE_93, BarcodeFormat.ITF,
            BarcodeFormat.CODABAR};
    private static final int PLAIN = 0, WIFI = 1, CONTACT = 2, EMAIL = 3, PHONE = 4, SMS = 5;
    private static final int TEXT = InputType.TYPE_CLASS_TEXT;

    private final List<RadioButton> types = new ArrayList<RadioButton>();
    private final Handler handler = new Handler();
    private final Runnable update = this::update;
    private Prefs prefs;
    private BarcodeFormat format = BarcodeFormat.QR_CODE;
    private int kind = PLAIN;
    private EditText[] fields;
    private EditText title;
    private int size;       // percent of the paper width, 0 automatic
    private int height = 80;
    private boolean label = true;
    private String level = "M";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = new Prefs(this);
        setContentView(R.layout.codes);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        findViewById(R.id.print).setOnClickListener(v -> print());
        addTypes((LinearLayout) findViewById(R.id.square_types), SQUARE, R.array.square_types, 2);
        addTypes((LinearLayout) findViewById(R.id.bar_types), BARS, R.array.bar_types, 3);
        select(BarcodeFormat.QR_CODE);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(update);
    }

    private int px(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    private void addTypes(LinearLayout grid, BarcodeFormat[] formats, int names, int perRow) {
        String[] labels = getResources().getStringArray(names);
        LinearLayout row = null;
        for (int i = 0; i < formats.length; i++) {
            if (i % perRow == 0) {
                row = new LinearLayout(this);
                grid.addView(row);
            }
            RadioButton b = (RadioButton) getLayoutInflater().inflate(R.layout.code_type, row, false);
            b.setText(labels[i]);
            b.setTag(formats[i]);
            b.setSaveEnabled(false);
            b.setOnClickListener(v -> select((BarcodeFormat) v.getTag()));
            types.add(b);
            row.addView(b);
        }
    }

    private void select(BarcodeFormat f) {
        String old = kind == PLAIN && fields != null ? value(0) : "";
        String heading = title == null ? "" : title.getText().toString();
        format = f;
        if (!Codes.is2d(f)) kind = PLAIN;
        for (RadioButton b : types) b.setChecked(b.getTag() == f);
        build(old, heading);
    }

    private void build(String content, String heading) {
        LinearLayout form = (LinearLayout) findViewById(R.id.form);
        form.removeAllViews();
        switch (kind) {
            case WIFI:
                fields = new EditText[] {field(form, R.string.wifi_name, TEXT, ""),
                        field(form, R.string.wifi_password, TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, "")};
                break;
            case CONTACT:
                fields = new EditText[] {
                        field(form, R.string.contact_name, TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME, ""),
                        field(form, R.string.contact_phone, InputType.TYPE_CLASS_PHONE, ""),
                        field(form, R.string.contact_email, TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, ""),
                        field(form, R.string.contact_organization, TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS, "")};
                break;
            case EMAIL:
                fields = new EditText[] {
                        field(form, R.string.contact_email, TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, "")};
                break;
            case PHONE:
                fields = new EditText[] {field(form, R.string.contact_phone, InputType.TYPE_CLASS_PHONE, "")};
                break;
            case SMS:
                fields = new EditText[] {field(form, R.string.contact_phone, InputType.TYPE_CLASS_PHONE, ""),
                        field(form, R.string.message, TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, "")};
                break;
            default:
                boolean digits = Codes.digits(format) > 0 || format == BarcodeFormat.ITF;
                fields = new EditText[] {field(form, hint(), digits ? InputType.TYPE_CLASS_NUMBER
                        : Codes.is2d(format) ? TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                        : TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, content)}; // no autocorrection
        }
        title = field(form, R.string.code_title, TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, heading);

        LinearLayout options = (LinearLayout) findViewById(R.id.options);
        options.removeAllViews();
        Rows rows = new Rows(this, options);
        if (Codes.is2d(format)) {
            rows.choice(R.string.code_content, 0, rows.strings(R.array.code_content_values),
                    new int[] {PLAIN, WIFI, CONTACT, EMAIL, PHONE, SMS}, kind, v -> {
                        if (v == kind) return;
                        kind = v;
                        build("", title.getText().toString());
                    });
        }
        rows.choice(R.string.code_size, R.string.code_size_help, rows.strings(R.array.code_size_values),
                new int[] {0, 40, 60, 80, 100}, size, v -> { size = v; update(); });
        if (format == BarcodeFormat.QR_CODE) {
            final String levels = "LMQH";
            rows.choice(R.string.qr_level, R.string.qr_level_help, rows.strings(R.array.qr_level_values),
                    new int[] {0, 1, 2, 3}, levels.indexOf(level),
                    v -> { level = levels.substring(v, v + 1); update(); });
        }
        if (!Codes.is2d(format)) {
            rows.choice(R.string.code_height, 0, new String[] {getString(R.string.mm, 5), getString(R.string.mm, 10),
                            getString(R.string.mm, 15), getString(R.string.mm, 20), getString(R.string.mm, 30)},
                    new int[] {40, 80, 120, 160, 240}, height, v -> { height = v; update(); });
            rows.toggle(R.string.code_label, 0, label, v -> { label = v; update(); });
        }
        update();
    }

    private int hint() {
        switch (format) {
            case EAN_13: return R.string.hint_ean13;
            case EAN_8: return R.string.hint_ean8;
            case UPC_A: return R.string.hint_upca;
            case UPC_E: return R.string.hint_upce;
            case ITF: return R.string.hint_itf;
            case CODE_39:
            case CODE_93: return R.string.hint_code39;
            case CODABAR: return R.string.hint_codabar;
            case CODE_128: return R.string.hint_code128;
            default: return R.string.hint_text;
        }
    }

    private EditText field(LinearLayout form, int name, int inputType, String value) {
        TextView label = new TextView(this);
        label.setText(name);
        label.setTextColor(getResources().getColor(R.color.text_dim));
        label.setTextSize(14);
        form.addView(label);
        EditText e = new EditText(this);
        e.setInputType(inputType);
        e.setSaveEnabled(false);
        e.setText(value);
        e.setSelection(value.length());
        e.setTextSize(16);
        e.setTextColor(getResources().getColor(R.color.text));
        e.setBackgroundResource(R.drawable.field);
        e.setPadding(px(12), px(12), px(12), px(12));
        if (Build.VERSION.SDK_INT >= 17) { // for screen readers
            e.setId(View.generateViewId());
            label.setLabelFor(e.getId());
        }
        if ((inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0) e.setMaxLines(6);
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override public void afterTextChanged(Editable s) {
                handler.removeCallbacks(update);
                handler.postDelayed(update, 250);
            }
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = px(4);
        params.bottomMargin = px(12);
        form.addView(e, params);
        return e;
    }

    private String value(int field) {
        return fields[field].getText().toString();
    }

    /** What goes into the code, or an empty string while the first field is empty. */
    private String data() {
        String first = value(0);
        if (first.trim().length() == 0) return "";
        switch (kind) {
            case WIFI: return Codes.wifi(first, value(1));
            case CONTACT: return Codes.contact(first.trim(), value(1).trim(), value(2).trim(), value(3).trim());
            case EMAIL: return "mailto:" + first.trim();
            case PHONE: return "tel:" + first.trim();
            case SMS: return "smsto:" + first.trim() + ":" + value(1);
            default: return Codes.complete(first, format);
        }
    }

    private int target() {
        return prefs.dots() * size / 100;
    }

    private void update() {
        handler.removeCallbacks(update);
        String data = data();
        String message = null;
        boolean valid = false;
        ImageView preview = (ImageView) findViewById(R.id.preview);
        if (data.length() == 0) {
            message = getString(R.string.code_empty);
        } else {
            try {
                int paper = prefs.dots();
                BitMatrix m = Codes.matrix(data, format, paper, level);
                int scale = Codes.scale(m, format, target(), paper);
                preview.setImageBitmap(Codes.draw(m, format, scale, height));
                valid = true;
                if (scale < 2) message = getString(R.string.code_fine);
                else if (!Codes.is2d(format)) message = data;
            } catch (Exception e) {
                message = getString(Codes.TOO_WIDE.equals(e.getMessage()) ? R.string.code_too_wide
                        : Codes.digits(format) == 0 ? R.string.code_invalid
                        : data.length() == Codes.digits(format) + 1 ? R.string.code_check_digit
                        : R.string.code_digits);
            }
        }
        preview.setVisibility(valid ? View.VISIBLE : View.GONE);
        TextView text = (TextView) findViewById(R.id.message);
        text.setText(message);
        text.setVisibility(message == null ? View.GONE : View.VISIBLE);
        findViewById(R.id.print).setEnabled(valid);
    }

    private void print() {
        update(); // the last letters may still be waiting
        if (!findViewById(R.id.print).isEnabled()) return;
        try {
            JSONArray document = new JSONArray();
            String heading = title.getText().toString().trim();
            if (heading.length() > 0) {
                document.put(new JSONObject().put("text", heading).put("align", "center").put("bold", true));
            }
            document.put(new JSONObject().put("type", "barcode").put("format", format.name()).put("data", data())
                    .put("width", target()).put("height", height).put("label", label).put("level", level));
            startActivity(new Intent(this, PrintActivity.class).setAction(PrintRequest.ACTION_PRINT)
                    .putExtra("document", document.toString()).putExtra(PrintActivity.EXTRA_PREVIEW, true));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }
}
