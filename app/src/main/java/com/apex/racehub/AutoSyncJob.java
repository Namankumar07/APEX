package com.apex.racehub;
import android.app.job.*;
import android.content.*;
import android.os.*;
import java.util.concurrent.*;

/** Android-managed periodic background data updates, including after reboot. */
public class AutoSyncJob extends JobService {
    static final int LIVE=17425,ARCHIVE=17426,INITIAL=17427;
    static void schedule(Context c){
        JobScheduler js=(JobScheduler)c.getSystemService(JOB_SCHEDULER_SERVICE);if(js==null)return;
        for(int id:new int[]{LIVE,ARCHIVE,INITIAL})if(js.getPendingJob(id)==null)try{
            JobInfo.Builder builder=new JobInfo.Builder(id,new ComponentName(c,AutoSyncJob.class)).setPersisted(true).setRequiresBatteryNotLow(true)
                .setRequiredNetworkType(id==LIVE?JobInfo.NETWORK_TYPE_ANY:JobInfo.NETWORK_TYPE_UNMETERED);
            if(id==INITIAL){if(System.currentTimeMillis()-c.getSharedPreferences("apex_archive",0).getLong("checked",0)<20L*3600000)continue;builder.setMinimumLatency(30000);}else builder.setPeriodic((id==ARCHIVE?24L:6L)*3600000);
            js.schedule(builder.build());
        }catch(Exception ignored){}
    }
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final java.util.Map<Integer,Future<?>> tasks=new java.util.HashMap<>();
    @Override public boolean onStartJob(JobParameters params){
        tasks.put(params.getJobId(),worker.submit(()->{
            try{ArchiveDb.prepare(this);if(params.getJobId()!=LIVE){ArchiveDb.update(this,false);MediaAssets.of(this).prefetchRoster();}else{
                DataStore data=new DataStore(this);int y=DataStore.year();for(String ep:new String[]{y+"/races",(y+1)+"/races",y+"/driverstandings",y+"/constructorstandings",y+"/last/results",y+"/drivers",y+"/constructors"}){if(Thread.currentThread().isInterrupted())return;data.fetchDetailed(ep,false);}data.refreshTeamContributions(y,false);
            }
            if(!Thread.currentThread().isInterrupted())new Handler(Looper.getMainLooper()).post(()->{if(!tasks.containsKey(params.getJobId()))return;ApexWidget.update(this);StandingsWidget.update(this);ClockWidget.updateAll(this);ReminderReceiver.schedule(this);tasks.remove(params.getJobId());jobFinished(params,false);});
            }catch(Exception e){new Handler(Looper.getMainLooper()).post(()->{if(tasks.remove(params.getJobId())!=null)jobFinished(params,false);});}
        }));return true;
    }
    @Override public boolean onStopJob(JobParameters p){Future<?> f=tasks.remove(p.getJobId());if(f!=null)f.cancel(true);return true;}
    @Override public void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
