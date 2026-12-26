package com.jayflyhigh.marquee.home;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;

/** Independent, interruptible source requests. Only the coordinator merges
 * results; a provider can publish its search card before fetching details. */
public final class ParallelLookup {
 private ParallelLookup(){}
 @FunctionalInterface public interface Source<T> { void read(Consumer<T> publish) throws Exception; }
 private static final class Event<T> {
  final T value;final boolean done;
  Event(T value,boolean done){this.value=value;this.done=done;}
 }
 public static <T> void collect(List<Source<T>> sources,long budgetMs,Predicate<T> accept){
  collect(sources,budgetMs,0,accept);
 }
 /** Optional quiet window after the first result, useful for checking
  * competing fuzzy identities without waiting on stalled providers. */
 public static <T> void collect(List<Source<T>> sources,long budgetMs,long settleMs,Predicate<T> accept){
  if(sources.isEmpty()||Thread.currentThread().isInterrupted())return;
  ExecutorService workers=Executors.newFixedThreadPool(Math.min(6,sources.size()),r->{Thread t=new Thread(r,"marquee-source");t.setDaemon(true);return t;});
  try{collectOn(workers,sources,budgetMs,settleMs,accept);}finally{workers.shutdownNow();}
 }
 /** A shared bounded executor for autocomplete. Cancellation removes queued
  * requests immediately and caps sockets even during very fast typing. */
 public static <T> boolean collectOn(ExecutorService workers,List<Source<T>> sources,long budgetMs,long settleMs,Predicate<T> accept){
  if(sources.isEmpty())return true;
  if(Thread.currentThread().isInterrupted())return false;
  BlockingQueue<Event<T>> events=new LinkedBlockingQueue<>();
  List<Future<?>> jobs=new ArrayList<>();
  long deadline=System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(budgetMs);
  int done=0,submitted=0;
  try{
   for(Source<T> source:sources){
    if(Thread.currentThread().isInterrupted())return false;
    try{
     jobs.add(workers.submit(()->{
      try{source.read(value->{if(value!=null&&!Thread.currentThread().isInterrupted())events.offer(new Event<>(value,false));});}
      catch(Exception ignored){}finally{events.offer(new Event<>(null,true));}
     }));submitted++;
    }catch(RejectedExecutionException busy){break;}
   }
   while(done<submitted){
    long remaining=deadline-System.nanoTime();if(remaining<=0)break;
    Event<T> event=events.poll(remaining,TimeUnit.NANOSECONDS);
    if(event==null)break;
    if(event.done)done++;
    else{
     if(accept.test(event.value))break;
     if(settleMs>0)deadline=Math.min(deadline,System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(settleMs));
    }
   }
   return submitted==sources.size()&&done==submitted;
  }catch(InterruptedException cancelled){Thread.currentThread().interrupt();return false;}
  finally{
   for(int i=jobs.size()-1;i>=0;i--)jobs.get(i).cancel(true);
   if(workers instanceof ThreadPoolExecutor)((ThreadPoolExecutor)workers).purge();
  }
 }
}
