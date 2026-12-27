package io.github.valerio_vaccaro.thprnt;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.RemoteException;
import android.widget.Toast;

/**
 * Background printing for other apps. Bind to it and send a {@link Message} with the print extras
 * as data to get an answer, or start it with the PRINT action to just print.
 */
public class PrintApiService extends Service {
    static final int MSG_PRINT = 1;
    static final int MSG_RESULT = 2;

    private final Messenger messenger = new Messenger(new Handler(Looper.getMainLooper()) {
        @Override
        public void handleMessage(Message msg) {
            if (msg.what != MSG_PRINT) return;
            final Messenger replyTo = msg.replyTo;
            final int id = msg.arg1;
            Bundle data = msg.getData();
            if (!new Prefs(PrintApiService.this).background()) {
                reply(replyTo, id, "Background printing is turned off in thprnt");
                return;
            }
            PrintQueue.print(PrintApiService.this, new PrintRequest(PrintApiService.this, data, null),
                    error -> reply(replyTo, id, error));
        }
    });

    private static void reply(Messenger to, int id, String error) {
        if (to == null) return;
        Message m = Message.obtain(null, MSG_RESULT, id, error == null ? 0 : 1);
        Bundle b = new Bundle();
        b.putString(PrintRequest.EXTRA_ERROR, error);
        m.setData(b);
        try {
            to.send(m);
        } catch (RemoteException ignored) {
            // the client is gone
        }
    }

    static void showError(Context c, String error) {
        if (error != null) Toast.makeText(c.getApplicationContext(), "Printing failed: " + error, Toast.LENGTH_LONG).show();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return messenger.getBinder();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, final int startId) {
        if (intent == null || !PrintRequest.ACTION_PRINT.equals(intent.getAction()) || !new Prefs(this).background()) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        PrintQueue.print(this, PrintRequest.from(this, intent), error -> {
            showError(this, error);
            stopSelf(startId);
        });
        return START_NOT_STICKY;
    }
}
