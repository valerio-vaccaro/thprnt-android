package io.github.valerio_vaccaro.thprnt;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** Target of the share menu, "open with", thprnt:// links and the PRINT action. */
public class PrintActivity extends Activity {
    static final String EXTRA_PREVIEW = "preview";

    private PrintRequest request;
    private int copies;
    private boolean printing;
    private boolean previewed;
    private volatile int previews;
    private boolean adjusting;
    private boolean askedPermission;
    private boolean askedRadio;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Intent intent = getIntent();
        if ((intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) {
            finish(); // reopening the app must not print an old job again
            return;
        }
        setContentView(R.layout.print);
        getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        setResult(RESULT_CANCELED);

        request = PrintRequest.from(this, intent);
        copies = request.copies();
        findViewById(R.id.print).setOnClickListener(v -> print());
        findViewById(R.id.cancel).setOnClickListener(v -> finish());
        findViewById(R.id.settings).setOnClickListener(v -> startActivity(new Intent(this, MainActivity.class)));
        findViewById(R.id.fewer).setOnClickListener(v -> setCopies(copies - 1));
        findViewById(R.id.more).setOnClickListener(v -> setCopies(copies + 1));
        setCopies(copies);
        findViewById(R.id.printer).setOnClickListener(v -> switchPrinter());
        showPrinter();
        RadioGroup orientation = (RadioGroup) findViewById(R.id.orientation);
        orientation.check(request.orientation() == Prefs.LANDSCAPE ? R.id.landscape
                : request.orientation() == Prefs.AUTO ? R.id.auto : R.id.portrait);
        orientation.setOnCheckedChangeListener((group, id) -> {
            request.setOrientation(id == R.id.landscape ? Prefs.LANDSCAPE
                    : id == R.id.auto ? Prefs.AUTO : Prefs.PORTRAIT);
            loadPreview();
        });
        findViewById(R.id.adjust).setOnClickListener(v -> {
            adjusting = !adjusting;
            if (adjusting) buildAdjustments();
            ready(null);
        });
        findViewById(R.id.adjust_reset).setOnClickListener(v -> {
            request.setImageStyle(null);
            buildAdjustments();
            refreshPreview();
        });
        findViewById(R.id.adjust_save).setOnClickListener(v -> {
            new Prefs(this).setImageStyle(request.imageStyle());
            Toast.makeText(this, R.string.adjust_saved, Toast.LENGTH_SHORT).show();
        });

        boolean direct = PrintRequest.ACTION_PRINT.equals(intent.getAction())
                && !request.bool(EXTRA_PREVIEW, false) && state == null;
        if (direct) {
            print();
        } else {
            loadPreview();
        }
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        if (request == null) return;
        showPrinter();
        if (previewed && !printing) loadPreview(); // the settings may have changed
    }

    /** Controls for the look of images. They change this print only, unless the user saves them. */
    private void buildAdjustments() {
        LinearLayout list = (LinearLayout) findViewById(R.id.adjust_rows);
        list.removeAllViews();
        final ImageStyle style = request.imageStyle().copy();
        new Rows(this, list).imageStyle(style, () -> {
            request.setImageStyle(style.copy()); // the preview is made on another thread
            refreshPreview();
        });
        View scroll = findViewById(R.id.adjust_scroll);
        scroll.getLayoutParams().height = getResources().getDisplayMetrics().heightPixels * 3 / 10;
        scroll.scrollTo(0, 0);
    }

    private void showPrinter() {
        Prefs prefs = new Prefs(this);
        ((TextView) findViewById(R.id.printer)).setText(prefs.type() == null
                ? getString(R.string.no_printer)
                : prefs.name() + " · " + MainActivity.details(this, prefs.type(), prefs.paperMm()));
    }

    private void switchPrinter() {
        final Prefs prefs = new Prefs(this);
        final List<Prefs.Printer> printers = prefs.printers();
        if (printers.isEmpty()) {
            startActivity(new Intent(this, MainActivity.class));
            return;
        }
        String[] labels = new String[printers.size()];
        int used = -1;
        for (int i = 0; i < labels.length; i++) {
            Prefs.Printer p = printers.get(i);
            labels[i] = MainActivity.label(this, p);
            if (p.is(prefs.type(), prefs.address())) used = i;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.saved_printers)
                .setSingleChoiceItems(labels, used, (dialog, which) -> {
                    dialog.dismiss();
                    if (printing) return;
                    Prefs.Printer p = printers.get(which);
                    prefs.setPrinter(p.type, p.address, p.name);
                    showPrinter();
                    if (previewed) loadPreview(); // the paper width may differ
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void setCopies(int n) {
        copies = Math.max(1, Math.min(99, n));
        ((TextView) findViewById(R.id.copies)).setText(getString(R.string.copies, copies));
    }

    private void loadPreview() {
        busy(getString(R.string.preparing));
        refreshPreview();
    }

    /** Makes a new preview and leaves the old one on screen until it is ready. */
    private void refreshPreview() {
        final int id = ++previews;
        PrintQueue.RENDER.execute(() -> {
            if (id != previews) return; // changed again in the meantime
            Bitmap preview = null;
            String length = null;
            String error = null;
            try {
                Sink.Preview p = request.toPreview();
                preview = p.toBitmap();
                length = p.full() ? getString(R.string.length_more)
                        : getString(R.string.length, Math.max(1, Math.round(p.millimetres() / 10f)));
            } catch (Throwable t) {
                error = PrintQueue.message(t);
            }
            final Bitmap b = preview;
            final String l = length;
            final String e = error;
            runOnUiThread(() -> {
                if (isFinishing() || id != previews || printing) return;
                if (e != null) {
                    failed(e);
                    return;
                }
                previewed = true;
                ((ImageView) findViewById(R.id.preview)).setImageBitmap(b);
                ((TextView) findViewById(R.id.length)).setText(l);
                show(R.id.preview_scroll, true);
                show(R.id.length, true);
                ready(null);
            });
        });
    }

    private void print() {
        if (printing) return;
        Prefs prefs = new Prefs(this);
        if (prefs.type() == null) {
            failed(getString(R.string.choose_first));
            return;
        }
        if (Prefs.BLUETOOTH.equals(prefs.type())) {
            if (!Access.hasBluetoothPermission(this)) {
                if (!askedPermission) {
                    askedPermission = true;
                    Access.askBluetoothPermission(this);
                    return;
                }
            } else if (!askedRadio) {
                askedRadio = true;
                if (Access.askBluetoothOn(this)) return;
            }
        }
        printing = true;
        busy(getString(R.string.printing));
        PrintQueue.print(this, request::toBytes, copies, error -> {
            printing = false;
            if (error == null) {
                setResult(RESULT_OK);
                finish();
            } else if (!isFinishing()) {
                failed(error);
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        print();
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        if (code == Access.REQUEST) print();
    }

    private void busy(String message) {
        message(message);
        show(R.id.progress, true);
        show(R.id.copies_row, false);
        show(R.id.orientation, false);
        show(R.id.adjust, false);
        show(R.id.adjust_panel, false);
        findViewById(R.id.print).setEnabled(false);
        findViewById(R.id.printer).setEnabled(false);
    }

    private void ready(String message) {
        message(message);
        show(R.id.progress, false);
        boolean image = request.canTurn(), panel = image && adjusting;
        show(R.id.printer, !panel);
        show(R.id.copies_row, !panel);
        show(R.id.orientation, image && !panel);
        show(R.id.adjust, image);
        ((TextView) findViewById(R.id.adjust)).setText(panel ? R.string.adjust_done : R.string.adjust);
        show(R.id.adjust_panel, panel);
        findViewById(R.id.print).setEnabled(true);
        findViewById(R.id.printer).setEnabled(true);
    }

    private void failed(String error) {
        setResult(RESULT_CANCELED, new Intent().putExtra(PrintRequest.EXTRA_ERROR, error));
        askedPermission = false; // the next try may ask again
        askedRadio = false;
        ready(error);
    }

    private void message(String s) {
        ((TextView) findViewById(R.id.message)).setText(s);
        show(R.id.message, s != null);
    }

    private void show(int id, boolean visible) {
        findViewById(id).setVisibility(visible ? View.VISIBLE : View.GONE);
    }
}
