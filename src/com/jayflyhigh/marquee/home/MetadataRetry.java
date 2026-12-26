package com.jayflyhigh.marquee.home;

import java.util.*;

/** Foreground metadata retry gate. No duplicate concurrent requests;
 * incomplete results are retried with bounded exponential backoff.
 * The clock is monotonic (elapsedRealtime on Android). */
public final class MetadataRetry {
 private static final long[] DELAYS={2000,5000};
 private static final int MAX_MISSES=3;
 private static final int MAX_ACTIVE=2;
 private static final class Entry {
  boolean running;
  int consecutiveMisses;
  long next;
 }
 private final Map<String,Entry> entries=new HashMap<>();
 public boolean begin(String key,long now){return begin(key,now,false);}
 public boolean begin(String key,long now,boolean force){
  Entry e=entries.get(key);
  if(e!=null&&(e.running||(!force&&(e.consecutiveMisses>=MAX_MISSES||now<e.next))))return false;
  if(activeCount()>=MAX_ACTIVE)return false;
  if(e==null){e=new Entry();entries.put(key,e);}if(force){e.consecutiveMisses=0;e.next=0;}e.running=true;return true;
 }
 public void cancel(String key){entries.remove(key);}
 public int activeCount(){int count=0;for(Entry e:entries.values())if(e.running)count++;return count;}
 public boolean active(String key){Entry e=entries.get(key);return e!=null&&e.running;}
 public boolean exhausted(String key){Entry e=entries.get(key);return e!=null&&!e.running&&e.consecutiveMisses>=MAX_MISSES;}
 public long next(String key){Entry e=entries.get(key);return e==null?0:e.next;}
 /** Move retry state if precise release metadata changes the identity key.
  * Never overwrite a newer request already running for the updated key. */
 public void finish(String key,String updatedKey,boolean incomplete,boolean progress,long now){
  Entry e=entries.get(key);if(e==null||!e.running)return;
  e.running=false;
  if(!incomplete){entries.remove(key);return;}
  if(progress)e.consecutiveMisses=0;
  if(!progress)e.consecutiveMisses++;
  e.next=e.consecutiveMisses>=MAX_MISSES?Long.MAX_VALUE:now+DELAYS[Math.max(0,Math.min(e.consecutiveMisses-1,DELAYS.length-1))];
  if(!key.equals(updatedKey)){
   entries.remove(key);
   Entry newer=entries.get(updatedKey);
   if(newer==null||!newer.running)entries.put(updatedKey,e);
  }
 }
}
