package org.morpheflow.manager;

import android.app.job.*;
import java.util.concurrent.*;

/** Reads the local backup and follows only selections with explicit per-app standing consent. */
public final class MorpheBridgeJob extends JobService {
    private ExecutorService worker;
    @Override public boolean onStartJob(JobParameters params){final ExecutorService task=Executors.newSingleThreadExecutor();worker=task;task.execute(()->{try{MorpheBridge.scan(this);MorpheFollow.sync(this);AutomaticChecks.check(this);SourceCatalog.refreshBlocking(this,false);}finally{jobFinished(params,false);task.shutdown();}});return true;}
    @Override public boolean onStopJob(JobParameters params){if(worker!=null)worker.shutdownNow();return true;}
}
