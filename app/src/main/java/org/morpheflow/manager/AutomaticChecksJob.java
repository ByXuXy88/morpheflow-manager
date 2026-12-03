package org.morpheflow.manager;
import android.app.job.*;
import java.util.concurrent.*;

/** Initial opt-in check; subsequent recovery uses the existing periodic bridge job. */
public final class AutomaticChecksJob extends JobService {
 private ExecutorService worker;
 public boolean onStartJob(JobParameters params){ExecutorService task=Executors.newSingleThreadExecutor();worker=task;task.execute(()->{try{AutomaticChecks.check(this);}finally{jobFinished(params,false);task.shutdown();}});return true;}
 public boolean onStopJob(JobParameters params){if(worker!=null)worker.shutdownNow();return true;}
}
