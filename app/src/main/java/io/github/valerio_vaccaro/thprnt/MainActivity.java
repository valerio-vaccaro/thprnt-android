package io.github.valerio_vaccaro.thprnt;

import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.hardware.usb.UsbDevice;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private static final int PICK_FILE = 1;
    private static final String[] DOCUMENTS = {
            "application/pdf", "text/*",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.oasis.opendocument.text"};

    private Prefs prefs;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = new Prefs(this);
        setContentView(R.layout.main);

        findViewById(R.id.choose).setOnClickListener(v -> choosePrinter());
        findViewById(R.id.test).setOnClickListener(v -> print(new Intent().putExtra("document", TestPage.json(prefs))));
        findViewById(R.id.print_text).setOnClickListener(v -> {
            String text = ((EditText) findViewById(R.id.text)).getText().toString();
            if (text.length() > 0) print(new Intent().putExtra("text", text).putExtra(PrintActivity.EXTRA_PREVIEW, true));
        });
        findViewById(R.id.print_image).setOnClickListener(v -> pick("image/*"));
        findViewById(R.id.print_file).setOnClickListener(v -> pick("*/*", DOCUMENTS));
        findViewById(R.id.print_code).setOnClickListener(v -> startActivity(new Intent(this, CodeActivity.class)));
        findViewById(R.id.settings).setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        ((TextView) findViewById(R.id.version)).setText(getString(R.string.version, SettingsActivity.version(this)));

        View system = findViewById(R.id.system_print);
        system.setVisibility(Build.VERSION.SDK_INT >= 21 ? View.VISIBLE : View.GONE);
        system.setOnClickListener(v -> SettingsActivity.openSystemPrint(this));
    }

    @Override
    protected void onResume() {
        super.onResume();
        showPrinter(); // the paper width may have changed in the settings
    }

    private void showPrinter() {
        String type = prefs.type();
        ((TextView) findViewById(R.id.printer)).setText(type == null ? getString(R.string.no_printer) : prefs.name());
        ((TextView) findViewById(R.id.printer_details)).setText(type == null
                ? getString(R.string.no_printer_help)
                : prefs.address() + "\n" + details(this, type, prefs.paperMm()));

        List<Prefs.Printer> printers = prefs.printers();
        LinearLayout list = (LinearLayout) findViewById(R.id.printers);
        list.removeAllViews();
        for (Prefs.Printer p : printers) {
            View row = getLayoutInflater().inflate(R.layout.printer, list, false);
            boolean used = p.is(type, prefs.address());
            RadioButton name = (RadioButton) row.findViewById(R.id.use);
            name.setSaveEnabled(false); // all rows share the same id
            name.setText(label(this, p));
            name.setChecked(used);
            name.setOnClickListener(v -> select(p.type, p.address, p.name));
            View edit = row.findViewById(R.id.edit);
            edit.setContentDescription(getString(R.string.edit_printer, p.name));
            edit.setOnClickListener(v -> editPrinter(p));
            list.addView(row);
        }
        findViewById(R.id.printers_card).setVisibility(printers.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /** Name and details for lists. Network printers show their address, since they have no name of their own. */
    static String label(Context c, Prefs.Printer p) {
        return p.name + "\n" + (Prefs.TCP.equals(p.type) ? p.address + " · " : "")
                + details(c, p.type, Prefs.paperMm(p.dots));
    }

    static String details(Context c, String type, int paperMm) {
        return c.getString(R.string.printer_details, c.getString(Prefs.BLUETOOTH.equals(type) ? R.string.bluetooth
                : Prefs.USB.equals(type) ? R.string.usb : R.string.network_short), paperMm);
    }

    private void editPrinter(Prefs.Printer p) {
        final EditText input = new EditText(this);
        input.setSingleLine();
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.append(p.name);
        new AlertDialog.Builder(this)
                .setTitle(R.string.printer_name)
                .setMessage(p.address)
                .setView(padded(input))
                .setNeutralButton(R.string.remove, (dialog, which) -> {
                    prefs.forget(p);
                    showPrinter();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (name.length() > 0) prefs.rename(p, name);
                    showPrinter();
                })
                .show();
    }

    private void print(Intent intent) {
        startActivity(intent.setClass(this, PrintActivity.class).setAction(PrintRequest.ACTION_PRINT));
    }

    private void pick(String type, String... types) {
        Intent pick = new Intent(Intent.ACTION_GET_CONTENT).setType(type).addCategory(Intent.CATEGORY_OPENABLE);
        if (Build.VERSION.SDK_INT >= 19 && types.length > 0) pick.putExtra("android.intent.extra.MIME_TYPES", types);
        try {
            startActivityForResult(pick, PICK_FILE);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.no_picker, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        if (code == PICK_FILE && result == RESULT_OK && data != null && data.getData() != null) {
            print(new Intent().setData(data.getData()).putExtra(PrintActivity.EXTRA_PREVIEW, true)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        } else if (code == Access.REQUEST && result == RESULT_OK) {
            choosePrinter();
        }
    }

    // Choosing a printer

    private void choosePrinter() {
        final List<String> labels = new ArrayList<String>();
        final List<Runnable> actions = new ArrayList<Runnable>();
        addBluetooth(labels, actions);
        if (Build.VERSION.SDK_INT >= 12) addUsb(labels, actions);
        labels.add(getString(R.string.network));
        actions.add(this::enterNetwork);
        labels.add(getString(R.string.pair));
        actions.add(() -> SettingsActivity.open(this, new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        new AlertDialog.Builder(this)
                .setTitle(R.string.choose_printer)
                .setItems(labels.toArray(new String[0]), (dialog, which) -> actions.get(which).run())
                .show();
    }

    @SuppressLint("MissingPermission")
    private void addBluetooth(List<String> labels, List<Runnable> actions) {
        BluetoothAdapter adapter = Access.bluetooth(this);
        if (adapter == null) return;
        if (!Access.hasBluetoothPermission(this)) {
            labels.add(getString(R.string.allow_bluetooth));
            actions.add(() -> Access.askBluetoothPermission(this));
            return;
        }
        if (!adapter.isEnabled()) {
            labels.add(getString(R.string.turn_on_bluetooth));
            actions.add(() -> Access.askBluetoothOn(this));
            return;
        }
        for (BluetoothDevice d : adapter.getBondedDevices()) {
            final String name = d.getName() == null ? d.getAddress() : d.getName();
            final String address = d.getAddress();
            labels.add(name + "  (Bluetooth)");
            actions.add(() -> select(Prefs.BLUETOOTH, address, name));
        }
    }

    @TargetApi(12)
    private void addUsb(List<String> labels, List<Runnable> actions) {
        for (UsbDevice d : UsbTransport.printers(this)) {
            final String address = UsbTransport.address(d);
            labels.add("USB printer  " + address);
            actions.add(() -> select(Prefs.USB, address, "USB printer"));
        }
    }

    private void enterNetwork() {
        final EditText input = new EditText(this);
        input.setSingleLine();
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setHint("192.168.1.50:" + Transport.DEFAULT_PORT);
        if (Prefs.TCP.equals(prefs.type())) input.append(prefs.address()); // keeps the cursor at the end
        new AlertDialog.Builder(this)
                .setTitle(R.string.network_title)
                .setView(padded(input))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    String address = input.getText().toString().trim();
                    if (address.matches("[^:\\s]+")) address += ":" + Transport.DEFAULT_PORT;
                    if (address.matches("[^:\\s]+:\\d{1,5}")) {
                        select(Prefs.TCP, address, "Network printer");
                    } else {
                        Toast.makeText(this, R.string.bad_address, Toast.LENGTH_LONG).show();
                    }
                })
                .show();
    }

    private View padded(View view) {
        FrameLayout frame = new FrameLayout(this);
        int side = Math.round(20 * getResources().getDisplayMetrics().density);
        frame.setPadding(side, side / 2, side, 0);
        frame.addView(view);
        return frame;
    }

    private void select(String type, String address, String name) {
        prefs.setPrinter(type, address, name);
        showPrinter();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (Access.hasBluetoothPermission(this)) {
            choosePrinter();
        } else {
            Toast.makeText(this, R.string.bluetooth_denied, Toast.LENGTH_LONG).show();
        }
    }
}
