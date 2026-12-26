package com.jayflyhigh.marquee.home;

import android.graphics.*;
import android.os.*;
import android.util.LruCache;
import android.widget.ImageView;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.*;

/** Small, independent in-memory thumbnail cache. Requests are keyed by the
 * actual poster URL and bound to the view's current identity, so scrolling
 * and rapidly changing search text cannot show a previous movie's image. */
final class SuggestionPosterLoader {
 private final Handler main=new Handler(Looper.getMainLooper());
 private final ThreadPoolExecutor workers=new ThreadPoolExecutor(3,3,0L,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(24));
 private final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(8*1024*1024){
  @Override protected int sizeOf(String key,Bitmap value){return value.getAllocationByteCount();}
 };
 private final Map<String,Request> pending=new HashMap<>();
 private final LinkedHashMap<String,Long> failed=new LinkedHashMap<String,Long>(){
  @Override protected boolean removeEldestEntry(Map.Entry<String,Long> entry){return size()>64;}
 };
 private boolean closed;
 private static final class Target {
  final WeakReference<ImageView> view;final Object token;
  Target(ImageView view,Object token){this.view=new WeakReference<>(view);this.token=token;}
 }
 private static final class Request {
  final List<Target> targets=new ArrayList<>();
  Future<?> job;
 }
 // All request bookkeeping and ImageView updates run on the main thread.
 void load(ImageView view,String poster){
  view.setImageDrawable(null);
  Object token=new Object();view.setTag(token);
  String url=SuggestionPoster.thumbnail(poster);
  if(closed||url.isEmpty())return;
  Bitmap cached=cache.get(url);
  if(cached!=null){view.setImageBitmap(cached);return;}
  Long until=failed.get(url);if(until!=null&&until>System.currentTimeMillis())return;
  Request existing=pending.get(url);
  if(existing!=null){
   // Do not accumulate multiple callbacks for recycled or collected rows.
   existing.targets.removeIf(t->t.view.get()==null||t.view.get()==view);
   existing.targets.add(new Target(view,token));return;
  }
  Request request=new Request();request.targets.add(new Target(view,token));pending.put(url,request);
  try{
   request.job=workers.submit(()->{
    Bitmap result=null;
    try{
     if(!Thread.currentThread().isInterrupted()){
      byte[] bytes=NetworkSafety.download(url,Importer.UA,"image/avif,image/webp,image/png,image/jpeg,image/*;q=0.8",3*1024*1024,2500);
      BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
      BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
      if(SuggestionPoster.portrait(bounds.outWidth,bounds.outHeight)){
       bounds.inJustDecodeBounds=false;bounds.inSampleSize=1;
       while(Math.max(bounds.outWidth,bounds.outHeight)/bounds.inSampleSize>480)bounds.inSampleSize*=2;
       if(!Thread.currentThread().isInterrupted())result=BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
      }
     }
    }catch(Exception ignored){}
    final Bitmap image=result;
    main.post(()->finish(url,request,image));
   });
  }catch(RejectedExecutionException busy){pending.remove(url);}
 }
 private void finish(String url,Request request,Bitmap image){
  if(closed||pending.get(url)!=request)return;
  pending.remove(url);
  if(image==null){failed.put(url,System.currentTimeMillis()+30000);return;}
  cache.put(url,image);failed.remove(url);
  for(Target target:request.targets){
   ImageView view=target.view.get();
   if(view!=null&&view.getTag()==target.token)view.setImageBitmap(image);
  }
 }
 /** Cancel downloads that no longer belong to the current suggestion list. */
 void retain(Collection<MovieSuggestions.Option> options){
  Set<String> urls=new HashSet<>();
  for(MovieSuggestions.Option option:options)urls.add(SuggestionPoster.thumbnail(option.poster));
  Iterator<Map.Entry<String,Request>> iterator=pending.entrySet().iterator();
  while(iterator.hasNext()){
   Map.Entry<String,Request> entry=iterator.next();if(urls.contains(entry.getKey()))continue;
   Request request=entry.getValue();if(request.job!=null)request.job.cancel(true);iterator.remove();
  }
  workers.purge();
 }
 void close(){closed=true;retain(Collections.emptyList());workers.shutdownNow();cache.evictAll();failed.clear();main.removeCallbacksAndMessages(null);}
}
