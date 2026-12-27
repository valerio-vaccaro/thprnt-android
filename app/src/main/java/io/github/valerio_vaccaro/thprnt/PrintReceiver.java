package io.github.valerio_vaccaro.thprnt;

import android.annotation.TargetApi;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.app.job.JobWorkItem;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Prints in the background for apps that send the PRINT action as a broadcast. */
public class PrintReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        if (!PrintRequest.ACTION_PRINT.equals(intent.getAction()) || !new Prefs(c).background()) return;
        Intent work = new Intent(intent).setComponent(new ComponentName(c, PrintApiService.class));
        work.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            dispatch(c, work);
        } catch (SecurityException e) {
            // The sender did not grant access to its content, so it cannot be passed on either.
            work.setFlags(0);
            dispatch(c, work);
        }
    }

    private static void dispatch(Context c, Intent work) {
        if (Build.VERSION.SDK_INT >= 26) {
            enqueue(c, work);
        } else {
            c.startService(work);
        }
    }

    /** Services cannot be started from the background any more, jobs can. */
    @TargetApi(26)
    private static void enqueue(Context c, Intent work) {
        JobInfo job = new JobInfo.Builder(1, new ComponentName(c, PrintJobService.class))
                .setOverrideDeadline(0)
                .build();
        ((JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE)).enqueue(job, new JobWorkItem(work));
    }
}
