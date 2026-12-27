package io.github.valerio_vaccaro.thprnt;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Prepares and sends jobs one after the other. Callbacks arrive on the main thread. */
final class PrintQueue {
    private static final int CHUNK = 1024;
    private static final long STALL_MS = 60000;

    /** Rendering is separate so a preview never waits for a slow printer. */
    static final ExecutorService RENDER = Executors.newSingleThreadExecutor();
    private static final ExecutorService SEND = Executors.newSingleThreadExecutor();
    static final Handler MAIN = new Handler(Looper.getMainLooper());

    interface Callback {
        /** @param error null when the job was sent */
        void done(String error);
    }

    interface Source {
        byte[] bytes() throws Exception;
    }

    private PrintQueue() {}

    static void print(Context c, final PrintRequest request, Callback callback) {
        print(c, request::toBytes, request.copies(), callback);
    }

    static void print(Context context, final Source source, final int copies, final Callback callback) {
        final Context c = context.getApplicationContext();
        RENDER.execute(() -> {
            try {
                byte[] data = source.bytes();
                SEND.execute(() -> {
                    String error = null;
                    try {
                        send(c, data, copies);
                    } catch (Throwable t) {
                        error = message(t);
                    }
                    report(callback, error);
                });
            } catch (Throwable t) { // includes OutOfMemoryError for huge images
                report(callback, message(t));
            }
        });
    }

    static String message(Throwable t) {
        android.util.Log.w("thprnt", t);
        if (t instanceof OutOfMemoryError) return "Not enough memory to print this";
        return t.getMessage() != null ? t.getMessage() : t.toString();
    }

    private static void report(Callback callback, String error) {
        MAIN.post(() -> callback.done(error));
    }

    private static void send(Context c, byte[] data, int copies) throws IOException {
        final Transport t = Transport.open(c, new Prefs(c));
        final long[] progress = {SystemClock.elapsedRealtime()};
        final boolean[] state = {false, false}; // finished, stalled
        // Bluetooth and network writes block forever if the printer runs out of paper.
        Thread watchdog = new Thread(() -> {
            synchronized (state) {
                while (!state[0]) {
                    long left = progress[0] + STALL_MS - SystemClock.elapsedRealtime();
                    if (left <= 0) {
                        state[1] = true;
                        t.close();
                        return;
                    }
                    try {
                        state.wait(left);
                    } catch (InterruptedException e) {
                        return;
                    }
                }
            }
        });
        watchdog.start();
        try {
            for (int i = 0; i < copies; i++) {
                for (int off = 0; off < data.length; off += CHUNK) {
                    t.write(data, off, Math.min(CHUNK, data.length - off));
                    synchronized (state) {
                        progress[0] = SystemClock.elapsedRealtime();
                    }
                }
            }
            t.finish(data.length * copies);
        } catch (IOException e) {
            synchronized (state) {
                throw state[1] ? new IOException("The printer stopped responding. Check paper and battery.") : e;
            }
        } finally {
            synchronized (state) {
                state[0] = true;
                state.notifyAll();
            }
            t.close();
        }
    }
}
