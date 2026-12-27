package io.github.valerio_vaccaro.thprnt;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.os.Build;

import java.io.IOException;
import java.util.UUID;

/** Classic Bluetooth serial port, supported by all GOOJPRT portables. */
@SuppressLint("MissingPermission") // a missing permission is reported through SecurityException
final class BluetoothTransport extends Transport {
    private static final UUID SPP = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    private final BluetoothSocket socket;

    BluetoothTransport(Context c, String address) throws IOException {
        BluetoothAdapter adapter = Access.bluetooth(c);
        if (adapter == null) throw new IOException("This device has no Bluetooth");
        try {
            if (!adapter.isEnabled()) throw new IOException("Bluetooth is turned off");
            try {
                adapter.cancelDiscovery(); // discovery slows connections down
            } catch (SecurityException ignored) {
                // Android 12+ wants the scan permission for this; the app never starts a scan
            }
            socket = connect(adapter.getRemoteDevice(address));
        } catch (SecurityException e) {
            throw new IOException("Allow thprnt to use nearby devices (Bluetooth) first");
        }
    }

    private static BluetoothSocket connect(BluetoothDevice d) throws IOException {
        // Cheap printers differ in which of these they accept.
        for (int attempt = 0; attempt < 3; attempt++) {
            BluetoothSocket s = null;
            try {
                if (attempt == 0) {
                    s = d.createRfcommSocketToServiceRecord(SPP);
                } else if (attempt == 1 && Build.VERSION.SDK_INT >= 10) {
                    s = d.createInsecureRfcommSocketToServiceRecord(SPP);
                } else {
                    s = (BluetoothSocket) d.getClass().getMethod("createRfcommSocket", int.class).invoke(d, 1);
                }
                s.connect();
                return s;
            } catch (SecurityException e) {
                throw e;
            } catch (Exception e) {
                if (s != null) {
                    try {
                        s.close();
                    } catch (IOException ignored) {
                    }
                }
            }
        }
        throw new IOException("Cannot connect to the printer. Check that it is on, paired and in range.");
    }

    @Override void write(byte[] data, int offset, int length) throws IOException {
        socket.getOutputStream().write(data, offset, length);
    }

    @Override void finish(int totalBytes) throws IOException {
        socket.getOutputStream().flush();
        try {
            // Closing the socket drops whatever Android still has buffered, so give it time to drain.
            Thread.sleep(1000 + Math.min(totalBytes / 20, 4000));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override void close() {
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }
}
