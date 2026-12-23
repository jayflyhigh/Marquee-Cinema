package com.jayflyhigh.marquee.home;

import android.graphics.*;
import android.os.*;
import android.util.LruCache;
import android.widget.ImageView;
import java.io.File;
import java.lang.ref.WeakReference;
import java.util.concurrent.*;

/** Decodes only requested display sizes; original files remain the disk cache. */
final class PosterImageLoader {
 private final ExecutorService workers=new ThreadPoolExecutor(2,2,0L,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(64),new ThreadPoolExecutor.DiscardOldestPolicy());
 private final Handler main=new Handler(Looper.getMainLooper());
 private final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>((int)Math.min(24*1024*1024,Runtime.getRuntime().maxMemory()/8)){
  @Override protected int sizeOf(String key,Bitmap value){return value.getAllocationByteCount();}
 };
 void load(ImageView view,String path,int width,int height){
  view.setImageDrawable(null);
  Object token=new Object();view.setTag(token);
  if(path==null||path.isEmpty()||workers.isShutdown())return;
  WeakReference<ImageView> ref=new WeakReference<>(view);
  workers.execute(()->{
   if(ref.get()==null||Thread.currentThread().isInterrupted())return;File file=new File(path);String key=path+"|"+file.lastModified()+"|"+width+"x"+height;
   Bitmap bitmap=cache.get(key);
   if(bitmap==null)try{
    BitmapFactory.Options options=new BitmapFactory.Options();options.inJustDecodeBounds=true;BitmapFactory.decodeFile(path,options);
    if(options.outWidth<=0||options.outHeight<=0)return;
    options.inJustDecodeBounds=false;options.inSampleSize=1;
    while(options.outWidth/(options.inSampleSize*2)>=width&&options.outHeight/(options.inSampleSize*2)>=height)options.inSampleSize*=2;
    bitmap=BitmapFactory.decodeFile(path,options);
    if(bitmap!=null)cache.put(key,bitmap);
   }catch(RuntimeException ignored){}
   final Bitmap result=bitmap;main.post(()->{ImageView image=ref.get();if(image!=null&&image.getTag()==token&&result!=null)image.setImageBitmap(result);});
  });
 }
 void close(){workers.shutdownNow();cache.evictAll();main.removeCallbacksAndMessages(null);}
}
