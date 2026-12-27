package io.github.valerio_vaccaro.thprnt;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** All options. Every change is saved at once. */
public class SettingsActivity extends Activity {
    private static final int[] END_MM = {0, 5, 10, 15, 20, 25, 30, 40, 50, 60, 80};

    private Prefs prefs;
    private LinearLayout sections;
    private Rows rows;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = new Prefs(this);
        setContentView(R.layout.settings);
        sections = (LinearLayout) findViewById(R.id.sections);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        build();
    }

    static String version(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    static void openSystemPrint(Activity a) {
        open(a, new Intent("android.settings.ACTION_PRINT_SETTINGS"));
    }

    static void open(Activity a, Intent intent) {
        try {
            a.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(a, R.string.no_settings, Toast.LENGTH_LONG).show();
        }
    }

    private void build() {
        sections.removeAllViews();

        section(R.string.section_paper, 0);
        rows.choice(R.string.paper_width, R.string.paper_width_help, rows.strings(R.array.paper_width_values),
                new int[] {384, 576, 512, 832}, prefs.dots(), prefs::setDots);
        String[] lengths = new String[END_MM.length];
        for (int i = 0; i < lengths.length; i++) lengths[i] = getString(R.string.mm, END_MM[i]);
        rows.choice(R.string.end, R.string.end_help, lengths, END_MM, prefs.endMm(), v -> prefs.set("end_mm", v));
        rows.choice(R.string.image_end, R.string.image_end_help, lengths, END_MM, prefs.imageEndMm(),
                v -> prefs.set("image_end_mm", v));
        rows.toggle(R.string.cut, R.string.cut_help, prefs.cut(), v -> prefs.set("cut", v));
        rows.choice(R.string.heat, R.string.heat_help, rows.strings(R.array.heat_values),
                new int[] {0, 1, 2, 3}, prefs.heat(), v -> prefs.set("heat", v));

        section(R.string.section_images, 0);
        rows.choice(R.string.orientation, R.string.orientation_help, rows.strings(R.array.orientation_values),
                new int[] {Prefs.PORTRAIT, Prefs.LANDSCAPE, Prefs.AUTO}, prefs.orientation(),
                v -> prefs.set("orientation", v));
        if (Build.VERSION.SDK_INT >= 21) {
            rows.choice(R.string.page, R.string.page_help, rows.strings(R.array.page_values),
                    new int[] {Prefs.PAGE_OWN, Prefs.PAGE_A4, Prefs.PAGE_LETTER, Prefs.PAGE_LEGAL, Prefs.PAGE_CONTENT},
                    prefs.page(), v -> prefs.set("page", v));
        }
        rows.toggle(R.string.enlarge, R.string.enlarge_help, prefs.enlarge(), v -> prefs.set("enlarge", v));

        LinearLayout quality = section(R.string.section_quality, R.string.quality_help);
        final ImageView sample = new ImageView(this);
        sample.setAdjustViewBounds(true);
        sample.setBackgroundColor(Color.WHITE);
        sample.setContentDescription(getString(R.string.sample));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(px(16), px(8), px(16), px(8));
        quality.addView(sample, params);
        final ImageStyle style = prefs.imageStyle();
        sample.setImageBitmap(sample(style));
        rows.imageStyle(style, () -> {
            prefs.setImageStyle(style);
            sample.setImageBitmap(sample(style));
        });

        section(R.string.section_text, R.string.text_help);
        rows.choice(R.string.text_size, 0, rows.strings(R.array.text_size_values),
                new int[] {1, 2, 3, 4}, prefs.textSize(), v -> prefs.set("text_size", v));
        rows.choice(R.string.align, 0, rows.strings(R.array.align_values),
                new int[] {TextStyle.LEFT, TextStyle.CENTER, TextStyle.RIGHT}, prefs.align(),
                v -> prefs.set("align", v));
        rows.toggle(R.string.bold, 0, prefs.bold(), v -> prefs.set("bold", v));

        section(R.string.section_apps, 0);
        rows.toggle(R.string.background, R.string.background_help, prefs.background(), v -> prefs.set("background", v));
        if (Build.VERSION.SDK_INT >= 21) {
            rows.row(R.string.system_print_setting, null, R.string.system_print_help)
                    .setOnClickListener(v -> openSystemPrint(this));
        }

        section(R.string.section_about, 0);
        rows.row(R.string.about_version, version(this), 0).setFocusable(false);
        rows.row(R.string.guide, getString(R.string.guide_url), 0).setOnClickListener(v ->
                open(this, new Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.guide_url)))));
        rows.row(R.string.reset, null, R.string.reset_help).setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage(R.string.reset_question)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.reset_button, (dialog, which) -> {
                    prefs.reset();
                    build();
                })
                .show());
    }

    /** Colours, a grey ramp and fine lines, as they come out of the printer. */
    private static Bitmap sample(ImageStyle style) {
        int w = 384;
        Bitmap b = Bitmap.createBitmap(style.dots(w), 144, Bitmap.Config.ARGB_8888);
        b.eraseColor(Color.WHITE);
        Canvas c = new Canvas(b);
        c.scale(style.dots(w) / (float) w, 1);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        int[] colors = {0xffd32f2f, 0xfff57c00, 0xfffbc02d, 0xff388e3c, 0xff1976d2, 0xff7b1fa2};
        for (int i = 0; i < colors.length; i++) {
            paint.setColor(colors[i]);
            c.drawRect(i * 64, 0, i * 64 + 64, 48, paint);
        }
        paint.setShader(new LinearGradient(0, 0, w, 0, Color.BLACK, Color.WHITE, Shader.TileMode.CLAMP));
        c.drawRect(0, 48, w, 104, paint);
        paint.setShader(null);
        paint.setColor(0xff606060);
        paint.setTextSize(28);
        c.drawText("Abc 123", 8, 134, paint);
        for (int i = 0; i < 12; i++) c.drawLine(160 + i * 18, 140, 176 + i * 18, 110, paint);
        Sink.Preview preview = new Sink.Preview(w);
        preview.bitmap(b, style.position, style);
        return preview.toBitmap();
    }

    private int px(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    private LinearLayout section(int title, int help) {
        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextColor(getResources().getColor(R.color.accent));
        heading.setTextSize(14);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        heading.setPadding(px(4), 0, px(4), px(help == 0 ? 6 : 0));
        sections.addView(heading);
        if (help != 0) {
            TextView text = new TextView(this);
            text.setText(help);
            text.setTextColor(getResources().getColor(R.color.text_dim));
            text.setTextSize(13);
            text.setPadding(px(4), 0, px(4), px(6));
            sections.addView(text);
        }
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.card);
        card.setPadding(px(1), px(8), px(1), px(8)); // keeps rows off the rounded corners
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = px(20);
        sections.addView(card, params);
        rows = new Rows(this, card);
        return card;
    }
}
