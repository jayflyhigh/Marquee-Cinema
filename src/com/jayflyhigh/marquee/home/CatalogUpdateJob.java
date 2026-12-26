package com.jayflyhigh.marquee.home;
import android.app.job.*;
import android.content.*;
public final class CatalogUpdateJob extends JobService {
 private static final int JOB=32106;
 private Thread task;
 static void schedule(Context c){
  JobScheduler jobs=(JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
  if(jobs==null||jobs.getPendingJob(JOB)!=null)return;
  jobs.schedule(new JobInfo.Builder(JOB,new ComponentName(c,CatalogUpdateJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED).setRequiresBatteryNotLow(true).setPersisted(true).setPeriodic(7L*24*60*60*1000).build());
 }
 @Override public boolean onStartJob(JobParameters p){
  task=new Thread(()->{boolean retry=false;try{OfflineMovieCatalog.get(this).refresh();}catch(Exception e){retry=true;}if(!Thread.currentThread().isInterrupted())jobFinished(p,retry);},"catalog-refresh");task.start();return true;
 }
 @Override public boolean onStopJob(JobParameters p){if(task!=null)task.interrupt();return true;}
}
