package io.github.valerio_vaccaro.thprnt;

import android.Manifest;
import android.annotation.TargetApi;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

/** Permissions and radios needed before printing. */
final class Access {
    static final int REQUEST = 71;

    private Access() {}

    static BluetoothAdapter bluetooth(Context c) {
        if (Build.VERSION.SDK_INT >= 18) return adapter18(c);
        return BluetoothAdapter.getDefaultAdapter();
    }

    @TargetApi(18)
    private static BluetoothAdapter adapter18(Context c) {
        BluetoothManager m = (BluetoothManager) c.getSystemService(Context.BLUETOOTH_SERVICE);
        return m == null ? null : m.getAdapter();
    }

    static boolean hasBluetoothPermission(Context c) {
        return Build.VERSION.SDK_INT < 31
                || c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    static void askBluetoothPermission(Activity a) {
        if (Build.VERSION.SDK_INT >= 31) {
            a.requestPermissions(new String[] {Manifest.permission.BLUETOOTH_CONNECT}, REQUEST);
        }
    }

    /** Asks to turn Bluetooth on. The answer arrives in onActivityResult with {@link #REQUEST}. */
    @android.annotation.SuppressLint("MissingPermission")
    static boolean askBluetoothOn(Activity a) {
        BluetoothAdapter adapter = bluetooth(a);
        if (adapter == null || adapter.isEnabled()) return false;
        a.startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), REQUEST);
        return true;
    }
}
