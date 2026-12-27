package io.github.valerio_vaccaro.thprnt;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** Fills a card with setting rows. Used by the settings screen and by the preview. */
final class Rows {
    interface IntChoice {
        void chosen(int value);
    }

    interface BoolChoice {
        void chosen(boolean value);
    }

    private final Activity a;
    private final LinearLayout card;

    Rows(Activity a, LinearLayout card) {
        this.a = a;
        this.card = card;
    }

    /** Rows for the look of images. The style is changed first, then changed is called. */
    void imageStyle(final ImageStyle s, final Runnable changed) {
        choice(R.string.dither, R.string.dither_help, strings(R.array.dither_values), new int[] {
                ImageStyle.FLOYD_STEINBERG, ImageStyle.ATKINSON, ImageStyle.STUCKI, ImageStyle.ORDERED,
                ImageStyle.HALFTONE, ImageStyle.NONE}, s.dither, v -> { s.dither = v; changed.run(); });
        slider(R.string.brightness, R.string.brightness_help, -100, 100, s.brightness, false,
                v -> { s.brightness = v; changed.run(); });
        slider(R.string.contrast, 0, -100, 100, s.contrast, false,
                v -> { s.contrast = v; changed.run(); });
        toggle(R.string.auto_contrast, R.string.auto_contrast_help, s.autoContrast,
                v -> { s.autoContrast = v; changed.run(); });
        choice(R.string.colors, R.string.colors_help, strings(R.array.colors_values), new int[] {
                ImageStyle.NATURAL, ImageStyle.AVERAGE, ImageStyle.DARK, ImageStyle.LIGHT, ImageStyle.RED,
                ImageStyle.GREEN, ImageStyle.BLUE}, s.colors, v -> { s.colors = v; changed.run(); });
        choice(R.string.sharpen, 0, strings(R.array.sharpen_values), new int[] {0, 1, 2, 3}, s.sharpen,
                v -> { s.sharpen = v; changed.run(); });
        slider(R.string.threshold, R.string.threshold_help, 5, 95, s.threshold, true,
                v -> { s.threshold = v; changed.run(); });
        choice(R.string.image_width, 0, strings(R.array.image_width_values), new int[] {100, 75, 50, 33, 25},
                s.width, v -> { s.width = v; changed.run(); });
        choice(R.string.image_position, R.string.image_position_help, strings(R.array.align_values),
                new int[] {TextStyle.LEFT, TextStyle.CENTER, TextStyle.RIGHT}, s.position,
                v -> { s.position = v; changed.run(); });
        toggle(R.string.invert, R.string.invert_help, s.invert, v -> { s.invert = v; changed.run(); });
        toggle(R.string.mirror, R.string.mirror_help, s.mirror, v -> { s.mirror = v; changed.run(); });
    }

    String[] strings(int id) {
        return a.getResources().getStringArray(id);
    }

    private int px(int dp) {
        return Math.round(dp * a.getResources().getDisplayMetrics().density);
    }

    private View add(int layout, int title, String value, int help) {
        if (card.getChildCount() > 0) {
            View line = new View(a);
            line.setBackgroundColor(a.getResources().getColor(R.color.line));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, px(1) / 2));
            params.leftMargin = params.rightMargin = px(16);
            card.addView(line, params);
        }
        View row = a.getLayoutInflater().inflate(layout, card, false);
        ((TextView) row.findViewById(R.id.title)).setText(title);
        text(row, R.id.value, value);
        text(row, R.id.summary, help == 0 ? null : a.getString(help));
        card.addView(row);
        return row;
    }

    View row(int title, String value, int help) {
        View row = add(R.layout.setting, title, value, help);
        row.findViewById(R.id.toggle).setVisibility(View.GONE);
        return row;
    }

    private static void text(View row, int id, String s) {
        TextView view = (TextView) row.findViewById(id);
        view.setText(s);
        view.setVisibility(s == null ? View.GONE : View.VISIBLE);
    }

    void toggle(int title, int help, boolean value, BoolChoice callback) {
        View row = row(title, null, help);
        CheckBox box = (CheckBox) row.findViewById(R.id.toggle);
        box.setSaveEnabled(false); // all rows share the same id
        box.setVisibility(View.VISIBLE);
        box.setChecked(value);
        row.setOnClickListener(v -> {
            box.toggle();
            callback.chosen(box.isChecked());
        });
    }

    void choice(int title, int help, String[] labels, int[] values, int current, IntChoice callback) {
        final int[] selected = {-1};
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) selected[0] = i;
        }
        View row = row(title, selected[0] < 0 ? String.valueOf(current) : labels[selected[0]], help);
        row.setOnClickListener(v -> new AlertDialog.Builder(a)
                .setTitle(title)
                .setSingleChoiceItems(labels, selected[0], (dialog, which) -> {
                    selected[0] = which;
                    text(row, R.id.value, labels[which]);
                    callback.chosen(values[which]);
                    dialog.dismiss();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show());
    }

    /** Moves in steps of 5. The callback runs when the finger is lifted, not at every step. */
    void slider(int title, int help, final int min, int max, int current, final boolean percent,
                final IntChoice callback) {
        final View row = add(R.layout.setting_slider, title, label(current, percent), help);
        SeekBar bar = (SeekBar) row.findViewById(R.id.slider);
        bar.setSaveEnabled(false); // all rows share the same id
        bar.setContentDescription(a.getString(title));
        bar.setMax((max - min) / 5);
        bar.setProgress(Math.round((current - min) / 5f));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            private boolean dragging;

            @Override public void onProgressChanged(SeekBar b, int progress, boolean fromUser) {
                if (!fromUser) return;
                text(row, R.id.value, label(min + progress * 5, percent));
                if (!dragging) callback.chosen(min + progress * 5); // keyboard or screen reader
            }

            @Override public void onStartTrackingTouch(SeekBar b) {
                dragging = true;
            }

            @Override public void onStopTrackingTouch(SeekBar b) {
                dragging = false;
                callback.chosen(min + b.getProgress() * 5);
            }
        });
    }

    private static String label(int value, boolean percent) {
        return percent ? value + " %" : value > 0 ? "+" + value : String.valueOf(value);
    }
}
