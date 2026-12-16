package org.morpheflow.manager;

import android.app.job.JobParameters;
import android.app.job.JobService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class PatchReviewJob extends JobService {
    private ExecutorService worker;

    @Override public boolean onStartJob(JobParameters params) {
        ExecutorService task = Executors.newSingleThreadExecutor();
        worker = task;
        task.execute(() -> {
            try {
                PatchReviewStore.refresh(this);
            } catch (Exception unavailable) {
                // Keep the offline inbox. A later check can retry with the user's private access.
            } finally {
                if (!Thread.currentThread().isInterrupted()) jobFinished(params,false);
                task.shutdown();
            }
        });
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) {
        if (worker != null) worker.shutdownNow();
        return true;
    }
}
