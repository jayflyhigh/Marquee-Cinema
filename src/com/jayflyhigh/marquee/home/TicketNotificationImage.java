package com.jayflyhigh.marquee.home;

import android.graphics.*;
import android.text.*;

/** A short, single-piece picture sized for Android's expanded notification.
 * It deliberately uses Marquee's existing paper, ink, wine and perforation
 * instead of shrinking an entire tall receipt down to an unreadable image. */
final class TicketNotificationImage {
 private static final int FRAME=0xff121014,PAPER=0xfff3e3c9,INK=0xff30201b,WINE=0xff8a4937,MUTED=0xff76594b,RULE=0xffc0a995;
 private static final int W=640,H=360;
 private TicketNotificationImage(){}
 static Bitmap render(Movie movie,String time){
  Bitmap image=null,poster=null;
  try{
   image=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);
   image.setDensity(Bitmap.DENSITY_NONE);
   Canvas c=new Canvas(image);c.drawColor(FRAME);
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
   p.setColor(PAPER);c.drawRoundRect(6,6,634,354,16,16,p);
   text(c,"MARQUEE CINEMA",320,40,24,WINE,true,Paint.Align.CENTER);
   RectF art=new RectF(25,57,181,291);
   poster=poster(movie.poster);
   p.setColor(INK);c.drawRoundRect(art,8,8,p);
   if(poster!=null){
    Path clip=new Path();clip.addRoundRect(art,8,8,Path.Direction.CW);
    c.save();c.clipPath(clip);
    float scale=Math.min(art.width()/poster.getWidth(),art.height()/poster.getHeight());
    float w=poster.getWidth()*scale,h=poster.getHeight()*scale;
    c.drawBitmap(poster,null,new RectF(art.centerX()-w/2,art.centerY()-h/2,art.centerX()+w/2,art.centerY()+h/2),p);c.restore();
   }else{
    text(c,"MARQUEE",art.centerX(),166,19,PAPER,true,Paint.Align.CENTER);
    text(c,"CINEMA",art.centerX(),192,19,PAPER,true,Paint.Align.CENTER);
   }
   final int x=203,width=406;
   multiline(c,movie.title.isEmpty()?"Movie":movie.title,x,59,width,31,INK,true,2);
   text(c,"SHOWTIME",x,155,17,WINE,true,Paint.Align.LEFT);
   text(c,time,x,197,41,INK,true,Paint.Align.LEFT);
   multiline(c,ReceiptFormat.date(movie.date),x,207,width,20,MUTED,true,1);
   text(c,"LOCATION",x,257,16,WINE,true,Paint.Align.LEFT);
   multiline(c,LocationChoices.label(movie.location),x,263,width,22,INK,true,1);
   p.setColor(RULE);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setPathEffect(new DashPathEffect(new float[]{7,6},0));c.drawLine(22,306,618,306,p);
   p.setPathEffect(null);p.setStyle(Paint.Style.FILL);p.setColor(FRAME);c.drawCircle(6,306,10,p);c.drawCircle(634,306,10,p);
   text(c,movie.count()+" "+(movie.count()==1?"GUEST":"GUESTS"),25,337,22,MUTED,true,Paint.Align.LEFT);
   text(c,"SHOWTIME",614,338,20,WINE,true,Paint.Align.RIGHT);
   return image;
  }catch(RuntimeException|OutOfMemoryError e){if(image!=null)image.recycle();return null;}
  finally{if(poster!=null)poster.recycle();}
 }
 private static void text(Canvas c,String value,float x,float y,float size,int color,boolean bold,Paint.Align align){
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
  p.setColor(color);p.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));p.setTextSize(size);p.setTextAlign(align);c.drawText(value,x,y,p);
 }
 private static void multiline(Canvas c,String value,int x,int y,int width,int size,int color,boolean bold,int lines){
  String safe=value==null?"":value.replaceAll("[\\r\\n]+"," ").trim();if(safe.length()>2048)safe=safe.substring(0,2048);
  TextPaint p=new TextPaint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
  p.setColor(color);p.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));p.setTextSize(size);
  StaticLayout layout=StaticLayout.Builder.obtain(safe,0,safe.length(),p,width).setIncludePad(false).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).setEllipsizedWidth(width).build();
  c.save();c.translate(x,y);layout.draw(c);c.restore();
 }
 private static Bitmap poster(String path){
  if(path==null||path.isEmpty())return null;
  try{
   BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;BitmapFactory.decodeFile(path,opts);
   if(opts.outWidth<=0||opts.outHeight<=0)return null;
   int sample=1;while(sample<1<<20&&(opts.outWidth/(long)sample>640||opts.outHeight/(long)sample>960))sample*=2;
   opts.inJustDecodeBounds=false;opts.inSampleSize=sample;return BitmapFactory.decodeFile(path,opts);
  }catch(RuntimeException|OutOfMemoryError e){return null;}
 }
}
