package io.github.valerio_vaccaro.thprnt;

import android.annotation.TargetApi;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.SystemClock;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** USB printer class over an OTG cable. */
@TargetApi(12)
final class UsbTransport extends Transport {
    private final UsbDeviceConnection connection;
    private final UsbInterface iface;
    private final UsbEndpoint out;

    UsbTransport(Context c, String address) throws IOException {
        UsbManager usb = (UsbManager) c.getSystemService(Context.USB_SERVICE);
        UsbDevice device = null;
        for (UsbDevice d : printers(c)) {
            if (address(d).equals(address)) device = d;
        }
        if (device == null) throw new IOException("The USB printer is not connected");
        askPermission(c, usb, device);

        iface = findInterface(device);
        out = findOut(iface);
        connection = usb.openDevice(device);
        if (connection == null) throw new IOException("Cannot open the USB printer");
        if (!connection.claimInterface(iface, true)) {
            connection.close();
            throw new IOException("The USB printer is used by another app");
        }
    }

    static List<UsbDevice> printers(Context c) {
        List<UsbDevice> found = new ArrayList<UsbDevice>();
        UsbManager usb = (UsbManager) c.getSystemService(Context.USB_SERVICE);
        if (usb == null) return found;
        for (UsbDevice d : usb.getDeviceList().values()) {
            if (findInterface(d) != null) found.add(d);
        }
        return found;
    }

    static String address(UsbDevice d) {
        return d.getVendorId() + ":" + d.getProductId();
    }

    private static void askPermission(Context c, UsbManager usb, UsbDevice device) throws IOException {
        if (usb.hasPermission(device)) return;
        Intent intent = new Intent("io.github.valerio_vaccaro.thprnt.USB_PERMISSION").setPackage(c.getPackageName());
        usb.requestPermission(device, PendingIntent.getBroadcast(c, 0, intent,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        long deadline = SystemClock.elapsedRealtime() + 30000;
        while (!usb.hasPermission(device)) {
            if (SystemClock.elapsedRealtime() > deadline) throw new IOException("USB access was not allowed");
            SystemClock.sleep(250);
        }
    }

    private static UsbInterface findInterface(UsbDevice d) {
        for (int i = 0; i < d.getInterfaceCount(); i++) {
            UsbInterface f = d.getInterface(i);
            if (f.getInterfaceClass() == UsbConstants.USB_CLASS_PRINTER && findOut(f) != null) return f;
        }
        return null;
    }

    private static UsbEndpoint findOut(UsbInterface f) {
        for (int i = 0; i < f.getEndpointCount(); i++) {
            UsbEndpoint e = f.getEndpoint(i);
            if (e.getType() == UsbConstants.USB_ENDPOINT_XFER_BULK && e.getDirection() == UsbConstants.USB_DIR_OUT) {
                return e;
            }
        }
        return null;
    }

    @Override void write(byte[] data, int offset, int length) throws IOException {
        while (length > 0) {
            byte[] chunk = new byte[length];
            System.arraycopy(data, offset, chunk, 0, length);
            int n = connection.bulkTransfer(out, chunk, length, 20000);
            if (n <= 0) throw new IOException("The USB printer stopped responding. Check the paper.");
            offset += n;
            length -= n;
        }
    }

    @Override void close() {
        connection.releaseInterface(iface);
        connection.close();
    }
}
