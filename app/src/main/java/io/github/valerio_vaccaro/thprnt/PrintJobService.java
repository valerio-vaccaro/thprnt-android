package io.github.valerio_vaccaro.thprnt;

import android.annotation.TargetApi;
import android.app.job.JobParameters;
import android.app.job.JobService;
import android.app.job.JobWorkItem;

/** Runs broadcast print requests on Android 8 and newer. */
@TargetApi(26)
public class PrintJobService extends JobService {
    private JobParameters running;

    @Override
    public boolean onStartJob(JobParameters params) {
        running = params;
        return next(params);
    }

    /** The system ends the job by itself once every item is completed. */
    private boolean next(JobParameters params) {
        JobWorkItem item = params.dequeueWork();
        if (item == null) return false;
        PrintQueue.print(this, PrintRequest.from(this, item.getIntent()), error -> {
            PrintApiService.showError(this, error);
            if (running != params) return;
            params.completeWork(item);
            next(params);
        });
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        running = null;
        return true;
    }
}
