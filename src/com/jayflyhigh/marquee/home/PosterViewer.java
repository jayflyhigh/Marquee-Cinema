package com.jayflyhigh.marquee.home;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;

/** Full-screen poster overlay, with an actual transition from the clicked thumbnail. */
final class PosterViewer {
 static void show(MainActivity activity,View origin,Movie movie,PosterImageLoader loader){
  Dialog dialog=new Dialog(activity,android.R.style.Theme_Material_NoActionBar);
  dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
  FrameLayout backdrop=new FrameLayout(activity);backdrop.setBackgroundColor(0xee08090b);
  ImageView image=new ImageView(activity);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
  image.setContentDescription(movie.title+" poster. Pinch to zoom, swipe down to close.");
  int size=activity.getResources().getDisplayMetrics().widthPixels;
  FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER);
  int margin=Math.round(20*activity.getResources().getDisplayMetrics().density);lp.setMargins(margin,margin,margin,margin);
  backdrop.addView(image,lp);dialog.setContentView(backdrop);
  loader.load(image,movie.poster,Math.max(size,1080),Math.max(size*3/2,1600));
  int[] from=new int[2];origin.getLocationOnScreen(from);
  final float[] start={0,0,1,1},zoom={1},down={0,0},last={0,0};final boolean[] closing={false};
  Runnable close=()->{if(closing[0])return;closing[0]=true;image.animate().scaleX(start[2]).scaleY(start[3]).translationX(start[0]).translationY(start[1]).alpha(.8f).setDuration(220).withEndAction(dialog::dismiss).start();backdrop.animate().alpha(0).setDuration(220).start();};
  dialog.setOnKeyListener((d,key,event)->{if(key==KeyEvent.KEYCODE_BACK&&event.getAction()==KeyEvent.ACTION_UP){close.run();return true;}return key==KeyEvent.KEYCODE_BACK;});
  backdrop.setOnClickListener(v->close.run());
  ScaleGestureDetector scale=new ScaleGestureDetector(activity,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
   @Override public boolean onScale(ScaleGestureDetector d){zoom[0]=Math.max(1,Math.min(4,zoom[0]*d.getScaleFactor()));image.setScaleX(zoom[0]);image.setScaleY(zoom[0]);if(zoom[0]==1){image.setTranslationX(0);image.setTranslationY(0);}return true;}
  });
  image.setOnTouchListener((v,e)->{
   scale.onTouchEvent(e);
   switch(e.getActionMasked()){
    case MotionEvent.ACTION_DOWN:down[0]=last[0]=e.getRawX();down[1]=last[1]=e.getRawY();return true;
    case MotionEvent.ACTION_MOVE:
     if(!scale.isInProgress()&&e.getPointerCount()==1){
      if(zoom[0]>1){float maxX=image.getWidth()*(zoom[0]-1)/2,maxY=image.getHeight()*(zoom[0]-1)/2;image.setTranslationX(Math.max(-maxX,Math.min(maxX,image.getTranslationX()+e.getRawX()-last[0])));image.setTranslationY(Math.max(-maxY,Math.min(maxY,image.getTranslationY()+e.getRawY()-last[1])));}
      else image.setTranslationY(Math.max(0,e.getRawY()-down[1]));
      last[0]=e.getRawX();last[1]=e.getRawY();
     }return true;
    case MotionEvent.ACTION_UP:
     if(zoom[0]==1){float dy=e.getRawY()-down[1],dx=e.getRawX()-down[0];if(dy>120){close.run();return true;}
      if(Math.abs(dy)<12&&Math.abs(dx)<12&&image.getDrawable()!=null){
       android.graphics.Rect bounds=image.getDrawable().getBounds();android.graphics.RectF r=new android.graphics.RectF(bounds);image.getImageMatrix().mapRect(r);if(!r.contains(e.getX(),e.getY()))close.run();
      }image.animate().translationY(0).setDuration(160).start();}
     return true;
    default:return true;
   }
  });
  dialog.show();dialog.getWindow().setLayout(-1,-1);
  image.post(()->{if(!dialog.isShowing())return;int[] to=new int[2];image.getLocationOnScreen(to);
   start[0]=from[0]+origin.getWidth()/2f-to[0]-image.getWidth()/2f;start[1]=from[1]+origin.getHeight()/2f-to[1]-image.getHeight()/2f;
   start[2]=Math.max(.05f,(float)origin.getWidth()/image.getWidth());start[3]=Math.max(.05f,(float)origin.getHeight()/image.getHeight());
   // Scale uniformly to avoid distortion during the transition.
   start[2]=start[3]=Math.min(start[2],start[3]);
   image.setTranslationX(start[0]);image.setTranslationY(start[1]);image.setScaleX(start[2]);image.setScaleY(start[3]);backdrop.setAlpha(0);
   backdrop.animate().alpha(1).setDuration(230).start();image.animate().translationX(0).translationY(0).scaleX(1).scaleY(1).setDuration(270).start();
  });
 }
}
