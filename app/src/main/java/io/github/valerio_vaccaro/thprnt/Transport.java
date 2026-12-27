package io.github.valerio_vaccaro.thprnt;

import android.content.Context;
import android.os.Build;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

/** An open connection to a printer. */
abstract class Transport {
    static final int DEFAULT_PORT = 9100;

    abstract void write(byte[] data, int offset, int length) throws IOException;

    /** Waits until everything written has reached the printer. */
    void finish(int totalBytes) throws IOException {}

    abstract void close();

    static Transport open(Context c, Prefs p) throws IOException {
        String type = p.type();
        if (Prefs.BLUETOOTH.equals(type)) return new BluetoothTransport(c, p.address());
        if (Prefs.USB.equals(type) && Build.VERSION.SDK_INT >= 12) return new UsbTransport(c, p.address());
        if (Prefs.TCP.equals(type)) return new Tcp(p.address());
        throw new IOException("No printer selected. Open thprnt and choose one.");
    }

    private static final class Tcp extends Transport {
        private final Socket socket = new Socket();

        Tcp(String address) throws IOException {
            int colon = address.lastIndexOf(':');
            String host = colon < 0 ? address : address.substring(0, colon);
            int port = colon < 0 ? DEFAULT_PORT : Integer.parseInt(address.substring(colon + 1));
            try {
                socket.connect(new InetSocketAddress(host, port), 7000);
            } catch (IOException e) {
                close();
                throw new IOException("Cannot reach the printer at " + address);
            }
        }

        @Override void write(byte[] data, int offset, int length) throws IOException {
            socket.getOutputStream().write(data, offset, length);
        }

        @Override void close() {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
    }
}
