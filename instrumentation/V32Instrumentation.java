package com.jayflyhigh.marquee.cinema.test;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.lang.reflect.*;
import java.time.*;
import java.util.*;

/** Runs against an installed development build on a disposable API 35+ emulator. */
public final class V32Instrumentation extends Instrumentation {
 private Activity activity;private Context context;private int checks;
 @Override public void onCreate(Bundle args){super.onCreate(args);start();}
 @Override public void onStart(){
  Bundle result=new Bundle();
  try{
   context=getTargetContext();seed();android.accessibilityservice.AccessibilityServiceInfo info=getUiAutomation().getServiceInfo();info.flags|=android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS|android.accessibilityservice.AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS;getUiAutomation().setServiceInfo(info);
   Intent intent=new Intent(Intent.ACTION_MAIN).setClassName(context.getPackageName(),"com.jayflyhigh.marquee.home.MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
   activity=startActivitySync(intent);idle();
   check(stage().equals("home"),"launch Movies");
   main(()->{try{ViewGroup root=(ViewGroup)field(activity,"root");ViewGroup tabs=(ViewGroup)root.getChildAt(root.getChildCount()-1);String[] order={"Showtimes","Movies","Receipts","Add movie"};check(tabs.getChildCount()==order.length,"four bottom navigation tabs");for(int i=0;i<order.length;i++)check(order[i].contentEquals(tabs.getChildAt(i).getContentDescription()),"tab position "+i+": "+order[i]);}catch(Exception e){throw new RuntimeException(e);}});
   offlineCatalog();
   liveMovieSuggestions();
   printerVolumeSetting();
   posterGestures();
   posterLibrary();
   ListView list=(ListView)field(activity,"homeListView");check(list!=null&&list.getAdapter().getCount()==120&&list.getChildCount()<120,"home list virtualized");
   main(()->{
    View row=list.getChildAt(0);
    View receipt=find(row,"Open Fixture 0 receipt",true);
    View poster=find(row,"Expand Fixture 0 poster",true);
    check(receipt!=null&&receipt.getWidth()>0,"featured screening has dedicated receipt button");
    check(poster!=null&&poster.getWidth()>0,"featured screening has expandable poster");
    check(Math.abs(poster.getWidth()*1.5f-poster.getHeight())<=1.5f,"featured poster keeps 2:3 proportions");
    ImageView image=(ImageView)((ViewGroup)poster).getChildAt(1);
    check(image.getScaleType()==ImageView.ScaleType.FIT_CENTER,"poster fits without cropping");
    check(find(row,"3:00 PM",false)!=null,"featured showtime is visible");
    if(list.getChildCount()>1){
     View compact=list.getChildAt(1);
     View compactPoster=find(compact,"Expand Fixture 1 poster",true);
     check(compactPoster!=null&&Math.abs(compactPoster.getWidth()*1.5f-compactPoster.getHeight())<=1.5f,"compact row poster has 2:3 frame");
    }
   });
   clickDescription("Expand Fixture 0 poster");idle();check(stage().equals("home"),"poster does not open receipt");
   sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);Thread.sleep(400);idle();
   clickDescription("Open Fixture 0 receipt");idle();check(stage().equals("receipt"),"ticket opens receipt");
   check(textExists("Receipt"),"receipt title");
   receiptSafeArea();
   shareReceipt();
   sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);idle();check(stage().equals("home"),"receipt back returns home");check("Drama".equals(field(activity,"activeGenre")),"genre preserved");
   clickDescription("Open Fixture 0 receipt");idle();clickText("Change showtime");idle();check(stage().equals("showtimes"),"ticket editor");
   main(()->{try{TextView selector=(TextView)field(activity,"dateBtn");check(selector.getLayout()!=null&&selector.getLayout().getHeight()<=selector.getHeight()-selector.getPaddingTop()-selector.getPaddingBottom(),"full date selector text fits");}catch(Exception e){throw new RuntimeException(e);}});
   main(()->{try{invoke(activity,"customTime",new Class<?>[0]);}catch(Exception e){throw new RuntimeException(e);}});idle();
   clickAccessible("Enter time with keyboard");idle();
   AccessibilityNodeInfo hour=nodeByHint("Hour"),minute=nodeByHint("Minute");
   check(hour!=null&&minute!=null,"manual time fields visible");setText(hour,"9");setText(minute,"17");clickAccessible("PM");clickAccessible("Confirm");idle();
   check(stage().equals("tickets"),"custom time continues to tickets");check(((Integer)field(activity,"selectedMinute"))==1277,"exact custom time retained");
   sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);idle();check(stage().equals("showtimes")&&((Integer)field(activity,"selectedMinute"))==1277,"Back retains custom time");
   // Movie information can arrive while the user is choosing a showtime.
   main(()->{try{
    Object grid=field(activity,"timeContent"), date=field(activity,"day"), location=field(activity,"location");
    invoke(activity,"renderMetadataHeader",new Class<?>[0]);
    check(grid==field(activity,"timeContent"),"incremental details preserve the time grid");
    check(date.equals(field(activity,"day"))&&location.equals(field(activity,"location"))&&((Integer)field(activity,"selectedMinute"))==1277,"late details preserve selected date, room and time");
    invoke(activity,"renderMovieHeader",new Class<?>[0]);
    check(grid==field(activity,"timeContent"),"poster arrival preserves the time grid");
   }catch(Exception e){throw new RuntimeException(e);}});idle();
   // Start a genuine fresh import of the same movie, with a different screening ID.
   JSONObject original=movies().getJSONObject(0);
   String originalId=original.getString("id");
   int originalMinute=original.getInt("minute");
   main(()->{try{
    Class<?> movieType=activity.getClassLoader().loadClass("com.jayflyhigh.marquee.home.Movie");
    JSONObject copy=new JSONObject(original.toString()).put("id","another-fixture");
    Object imported=movieType.getConstructor(JSONObject.class).newInstance(copy);
    invoke(activity,"initDraft",new Class<?>[]{movieType},imported);
    Field dayField=activity.getClass().getDeclaredField("day");dayField.setAccessible(true);dayField.set(activity,LocalDate.now().plusDays(2));
    invoke(activity,"chooseTime",new Class<?>[]{int.class},1277);
   }catch(Exception e){throw new RuntimeException(e);}});idle();
   check(stage().equals("tickets"),"fresh import opens ticket selection");
   for(int i=0;i<6;i++)clickDescription("Add Adult ticket");
   idle();clickText("Purchase and print receipt");idle();
   awaitDuplicateChoices();
   clickAccessible("Cancel");idle();
   check(stage().equals("tickets")&&movies().length()==120,"cancel retains draft without saving duplicate");
   clickText("Purchase and print receipt");idle();awaitDuplicateChoices();
   verifyPrinting();
   JSONArray films=movies();check(films.length()==121,"duplicate creates independent screening");
   JSONObject originalSaved=null,additional=null;
   for(int i=0;i<films.length();i++){
    JSONObject item=films.getJSONObject(i);
    if(originalId.equals(item.getString("id")))originalSaved=item;
    if("another-fixture".equals(item.getString("id")))additional=item;
   }
   check(originalSaved!=null&&originalSaved.getInt("minute")==originalMinute,"original screening time preserved");
   check(additional!=null&&additional.getInt("minute")==1277,"second screening has independent ID and time");
   JSONArray history=new JSONArray(context.getSharedPreferences("marquee",0).getString("receiptHistory","[]"));
   check(history.length()==121,"purchase creates exactly one archived receipt; reprint and preview do not duplicate history");
   JSONObject last=history.getJSONObject(history.length()-1);check(last.getJSONObject("movie").getInt("minute")==1277&&last.getLong("issuedAt")>0,"new archive records original purchased showtime and issue date");
   main(()->{try{invoke(activity,"home",new Class<?>[0]);}catch(Exception e){throw new RuntimeException(e);}});idle();
   clickDescription("Movies");idle();check(((ListView)field(activity,"homeListView")).getCount()==120,"two screenings of same movie appear once in collection");
   clickDescription("Receipts");idle();check(((ListView)field(activity,"homeListView")).getCount()==121,"receipt history keeps both screenings");
   clickDescription("View receipt for Fixture 0");idle();check(stage().equals("receipt")&&find((View)field(activity,"root"),"Reprint receipt",false)!=null,"archived receipt can be opened and reprinted");
   check(find((View)field(activity,"root"),"Change showtime",false)==null,"archive is read-only, separate from screening editor");
   sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);idle();clickDescription("Showtimes");idle();

   // Exercise Android's actual JSONObject catalog parser with a movie-only
   // payload containing the correct film and an unrelated media result.
   ClassLoader catalogLoader=activity.getClassLoader();
   Class<?> importerType=catalogLoader.loadClass("com.jayflyhigh.marquee.home.Importer");
   java.lang.reflect.Method apple=importerType.getDeclaredMethod("appleEntries",String.class);apple.setAccessible(true);
   JSONObject appleFilm=new JSONObject().put("kind","feature-movie").put("trackId",101).put("trackName","Dr. Seuss' The Grinch")
      .put("releaseDate","2018-11-09T08:00:00Z").put("primaryGenreName","Animation").put("contentAdvisoryRating","PG")
      .put("trackTimeMillis",5160000).put("artworkUrl100","https://is1-ssl.mzstatic.com/image/thumb/fixture/100x100bb.jpg").put("longDescription","A fictional test synopsis for the catalog fixture.");
   JSONArray appleResults=new JSONArray().put(new JSONObject().put("kind","album")).put(appleFilm);
   java.util.List<?> records=(java.util.List<?>)apple.invoke(null,new JSONObject().put("results",appleResults).toString());
   check(records.size()==1,"movie-only JSON parser");
   check(((String)field(records.get(0),"poster")).endsWith("/600x900bb.jpg"),"Apple movie record supplies portrait artwork");
   java.lang.reflect.Method imdb=importerType.getDeclaredMethod("imdbEntries",String.class);imdb.setAccessible(true);
   String imageUrl="https://m.media-amazon.com/images/M/MV5Bfixture@._V1_.jpg";
   JSONObject imdbFilm=new JSONObject().put("id","tt0133093").put("l","The Matrix").put("y",1999).put("qid","movie")
     .put("i",new JSONObject().put("imageUrl",imageUrl).put("width",1000).put("height",1500));
   JSONObject imdbWide=new JSONObject().put("id","tt0234215").put("l","The Matrix Reloaded").put("y",2003).put("qid","movie")
     .put("i",new JSONObject().put("imageUrl",imageUrl).put("width",1500).put("height",1000));
   List<?> imdbFilms=(List<?>)imdb.invoke(null,new JSONObject().put("d",new JSONArray().put(imdbFilm).put(imdbWide)).toString());
   check(imdbFilms.size()==2&&imageUrl.equals(field(imdbFilms.get(0),"poster"))&&"".equals(field(imdbFilms.get(1),"poster")),"IMDb parser keeps only title-record portrait artwork");
   JSONObject videoFilm=new JSONObject().put("id","tt0318403").put("l","The Lion King 1½").put("y",2004).put("qid","video")
     .put("i",new JSONObject().put("imageUrl",imageUrl).put("width",580).put("height",892));
   JSONObject videoGame=new JSONObject().put("id","tt10713136").put("l","The Lion King 1½").put("y",2003).put("qid","videoGame");
   List<?> directVideo=(List<?>)imdb.invoke(null,new JSONObject().put("d",new JSONArray().put(videoFilm).put(videoGame)).toString());
   check(directVideo.size()==1&&"tt0318403".equals(field(directVideo.get(0),"id"))&&imageUrl.equals(field(directVideo.get(0),"poster")),"Direct-to-video films and their posters are included; games are excluded");
   Class<?> catalog=catalogLoader.loadClass("com.jayflyhigh.marquee.home.CatalogMetadata");
   Object record=catalog.getMethod("choose",java.util.List.class,String.class,String.class).invoke(null,records,"The Grinch","2018");
   check(record!=null,"2018 identity matches catalog prefix");
   Object details=record.getClass().getMethod("details").invoke(record);
   check(!(Boolean)details.getClass().getMethod("needsMore").invoke(details),"one catalog response completes all movie fields");
   // Validate portable archive round trip without leaving the test device.
   ClassLoader loader=activity.getClassLoader();
   Class<?> movieType=loader.loadClass("com.jayflyhigh.marquee.home.Movie");
   Object fixture=movieType.getConstructor(JSONObject.class).newInstance(original);
   Class<?> pictureType=loader.loadClass("com.jayflyhigh.marquee.home.TicketNotificationImage");
   Method render=pictureType.getDeclaredMethod("render",movieType,String.class);render.setAccessible(true);
   Bitmap ticket=(Bitmap)render.invoke(null,fixture,"3:00 PM");
   check(ticket!=null&&ticket.getWidth()==640&&ticket.getHeight()==360,"wide lock-screen ticket image");
   check(ticket.getPixel(210,52)==0xfff3e3c9&&ticket.getPixel(6,306)==0xff121014,"ticket paper and perforation");
   ticket.recycle();
   Class<?> backup=loader.loadClass("com.jayflyhigh.marquee.home.BackupArchive");
   ByteArrayOutputStream bytes=new ByteArrayOutputStream();SharedPreferences prefs=context.getSharedPreferences("marquee",0);
   Method export=backup.getDeclaredMethod("exportTo",Context.class,OutputStream.class,String.class,String.class,String.class,String.class);export.setAccessible(true);
   export.invoke(null,context,bytes,films.toString(),prefs.getString("genres","[]"),prefs.getString("locations","[]"),prefs.getString("receiptHistory","[]"));
   Method read=backup.getDeclaredMethod("read",Context.class,InputStream.class);read.setAccessible(true);
   Object restored=read.invoke(null,context,new ByteArrayInputStream(bytes.toByteArray()));
   check(((List<?>)field(restored,"movies")).size()==121,"backup restores all screenings");
   check(((List<?>)field(restored,"receipts")).size()==121,"backup restores archived receipts");
   // With permission revoked, a due notification must not be marked delivered.
   if(Build.VERSION.SDK_INT>=33&&context.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED){
    JSONObject first=films.getJSONObject(0);String id=first.getString("id");long due=System.currentTimeMillis()-60000;
    first.put("reminderEnabled",true).put("date",LocalDate.now().toString()).put("minute",LocalTime.now().getHour()*60+LocalTime.now().getMinute());
    prefs.edit().putString("movies",films.toString()).commit();
    SharedPreferences alarms=context.getSharedPreferences("marquee_reminders",0);alarms.edit().putLong("due:"+id,due).putString("signature:"+id,first.getString("date")+"|"+first.getInt("minute")).remove("last:"+id).commit();
    Class<?> reminders=loader.loadClass("com.jayflyhigh.marquee.home.MovieReminders");Method fire=reminders.getDeclaredMethod("fire",Context.class,String.class,long.class);fire.setAccessible(true);fire.invoke(null,context,id,due);
    check(!alarms.contains("last:"+id)&&"blocked".equals(alarms.getString("status:"+id,"")),"blocked permission not delivered");
   }
   result.putString("stream","\n"+checks+" Marquee Android device checks passed.\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable t){result.putString("stream","\nFAILED: "+android.util.Log.getStackTraceString(t)+"\n");finish(Activity.RESULT_CANCELED,result);}
 }
 private void swipeStrip(View paper,float from,float to){
  long start=SystemClock.uptimeMillis()-64;
  for(int i=0;i<=4;i++){
   int action=i==0?MotionEvent.ACTION_DOWN:i==4?MotionEvent.ACTION_UP:MotionEvent.ACTION_MOVE;
   MotionEvent event=MotionEvent.obtain(start,start+16*i,action,paper.getWidth()/2f,from+(to-from)*i/4,0);
   paper.dispatchTouchEvent(event);
   event.recycle();
  }
 }
 // Android CI disables all animations. Exercise the normal path only on
 // its disposable emulator and restore the original scales even on failure.
 private void verifyPrinting()throws Exception{
  ContentResolver resolver=context.getContentResolver();
  boolean enable=Build.VERSION.SDK_INT>=33 && Build.MODEL.toLowerCase(Locale.ROOT).contains("sdk")
    && android.provider.Settings.Global.getFloat(resolver,"animator_duration_scale",1)==0
    && android.provider.Settings.Global.getFloat(resolver,"transition_animation_scale",1)==0
    && android.provider.Settings.Global.getFloat(resolver,"window_animation_scale",1)==0;
  try{
   if(enable){
    getUiAutomation().setAnimationScale(1);
    // WindowManager applies the global setting and the app's animator scale asynchronously.
    long deadline=SystemClock.uptimeMillis()+5000;
    while((!android.animation.ValueAnimator.areAnimatorsEnabled() ||
           android.provider.Settings.Global.getFloat(resolver,"animator_duration_scale",0)<=0)
          && SystemClock.uptimeMillis()<deadline)Thread.sleep(50);
    check(android.animation.ValueAnimator.areAnimatorsEnabled() &&
      android.provider.Settings.Global.getFloat(resolver,"animator_duration_scale",0)>0,
      "emulator applied animator scale before purchase");
    idle();
   }
   clickAccessible("Create another screening");idle();
   check(stage().equals("receipt"),"new purchase has a receipt before collection");
   Object printer=field(activity,"printer");
   if(enable)check(printer!=null,"animation runs with motion enabled");
   if(printer==null)return;
   check(movies().length()==121,"purchase persisted before printing");
   for(int i=0;i<70 && !(Boolean)field(printer,"waiting");i++)Thread.sleep(100);
   check((Boolean)field(printer,"waiting"),"printer reaches collection");
   View paper=(View)field(printer,"paper");
   check(paper.getHeight()>0&&paper.getWidth()>0,"printer has a visible viewport");
   main(()->{try{
    float x=paper.getWidth()/2f,y=(Float)field(paper,"slot")+16;
    float threshold=(Float)invoke(paper,"threshold",new Class<?>[0]);
    swipeStrip(paper,y+3*threshold,y+threshold);
    check((Float)field(paper,"scroll")>0,"upward swipe scrolls the printed strip");
    check(!((OverScroller)field(paper,"fling")).isFinished(),"release starts a fling");
    swipeStrip(paper,y,y+6*threshold);
    check((Float)field(paper,"scroll")==0 && (Float)field(printer,"pull")==0,
      "scrolling back to the top cannot tear the strip");
    check((Boolean)field(printer,"waiting"),"viewing the strip leaves it attached");
    long now=SystemClock.uptimeMillis();
    for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_MOVE,MotionEvent.ACTION_UP}){
     MotionEvent event=MotionEvent.obtain(now,now+((action==MotionEvent.ACTION_UP)?24:action*6),action,x,
       action==MotionEvent.ACTION_DOWN?y:y+threshold*2.1f,0);
     paper.dispatchTouchEvent(event);
     event.recycle();
    }
   }catch(Exception e){throw new RuntimeException(e);}});
   for(int i=0;i<40 && field(activity,"printer")!=null;i++)Thread.sleep(100);
   idle();
   check(field(activity,"printer")==null&&stage().equals("receipt"),"drag releases printer and keeps receipt");
   check(movies().length()==121,"collection has no second save");
   // Reuse the same saved order to exercise interruption independently.
   main(()->{try{
    Object order=((List<?>)field(activity,"movies")).get(0);
    invoke(activity,"printTickets",new Class<?>[]{order.getClass(),boolean.class},order,false);
   }catch(Exception e){throw new RuntimeException(e);}});
   idle();clickAccessible("Skip");idle();
   check(field(activity,"printer")==null&&stage().equals("receipt"),"skip keeps the receipt");
   check(movies().length()==121,"skip has no second save");
  }finally{if(enable)getUiAutomation().setAnimationScale(0);}
 }
 /** Explicitly emulate a large camera cutout and keyboard inset on the receipt view. */
 private void receiptSafeArea()throws Exception{
  if(Build.VERSION.SDK_INT<30)return;
  main(()->{try{
   View content=(View)field(activity,"root");
   View container=(View)content.getParent();
   WindowInsets simulated=new WindowInsets.Builder()
     .setInsetsIgnoringVisibility(WindowInsets.Type.systemBars(),Insets.of(12,90,16,32))
     .setDisplayCutout(new DisplayCutout(new Rect(20,130,24,0),java.util.Collections.singletonList(new Rect(0,0,120,130))))
     .setInsets(WindowInsets.Type.ime(),Insets.of(0,0,0,300))
     .setVisible(WindowInsets.Type.ime(),true).build();
   container.dispatchApplyWindowInsets(simulated);
   check(content.getPaddingTop()>=130&&content.getPaddingLeft()>=20&&content.getPaddingRight()>=24,"receipt respects camera cutout on all screen edges");
   check(content.getPaddingBottom()>=300,"receipt respects keyboard and navigation safe area");
   WindowInsets real=container.getRootWindowInsets();
   if(real!=null)container.dispatchApplyWindowInsets(real);
   container.requestApplyInsets();
  }catch(Exception e){throw new RuntimeException(e);}});
  idle();
 }
 /** Intercept the system chooser and verify the actual shared receipt payload. */
 private void shareReceipt()throws Exception{
  final java.util.concurrent.atomic.AtomicReference<Intent> outgoing=new java.util.concurrent.atomic.AtomicReference<>();
  ActivityMonitor monitor=new ActivityMonitor(){
   @Override public ActivityResult onStartActivity(Intent intent){
    if(!Intent.ACTION_CHOOSER.equals(intent.getAction()))return null;
    outgoing.set(intent.getParcelableExtra(Intent.EXTRA_INTENT));
    return new ActivityResult(Activity.RESULT_CANCELED,null);
   }
  };
  addMonitor(monitor);
  try{
   main(()->{try{
    ScrollView receipt=(ScrollView)field(activity,"receiptView");
    receipt.fullScroll(View.FOCUS_DOWN);
   }catch(Exception e){throw new RuntimeException(e);}});
   clickDescription("Share receipt");
   for(int i=0;i<50&&outgoing.get()==null;i++)Thread.sleep(100);
   Intent send=outgoing.get();
   check(send!=null&&Intent.ACTION_SEND.equals(send.getAction())&&"image/png".equals(send.getType()),"Share opens Android chooser with PNG");
   check((send.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION)!=0&&send.getClipData()!=null,"share grants read-only image access");
   android.net.Uri uri=send.getParcelableExtra(Intent.EXTRA_STREAM);
   check(uri!=null&&"content".equals(uri.getScheme()),"receipt uses private content URI");
   String text=send.getStringExtra(Intent.EXTRA_TEXT);
   check(text!=null&&text.contains("Fixture 0")&&text.contains("3:00 PM")&&text.contains("Living Room")&&text.contains("1 × Adult"),"shared receipt has exact screening details");
   BitmapFactory.Options size=new BitmapFactory.Options();size.inJustDecodeBounds=true;
   try(InputStream stream=context.getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(stream,null,size);}
   check("image/png".equals(size.outMimeType)&&size.outWidth>0&&size.outHeight>0,"shared PNG is readable");
   check(size.outWidth==1440,"shared document uses a fixed high-resolution width");
   check(size.outHeight>size.outWidth&&(long)size.outWidth*size.outHeight<=7_000_000,"complete portrait receipt stays within bitmap memory budget");
   BitmapFactory.Options previewOptions=new BitmapFactory.Options();previewOptions.inSampleSize=4;
   try(InputStream stream=context.getContentResolver().openInputStream(uri)){
    Bitmap preview=BitmapFactory.decodeStream(stream,null,previewOptions);
    check(preview!=null,"actual attachment decodes as an image");
    int w=preview.getWidth(),h=preview.getHeight();
    int topSafe=Math.round(w*0.16f),sideSafe=Math.round(w*0.06f);
    boolean clean=true,hasPaper=false,hasPoster=false;
    for(int yy=0;yy<h;yy++)for(int xx=0;xx<w;xx++){
     int pixel=preview.getPixel(xx,yy);
     if(yy<topSafe||yy>=h-topSafe||xx<sideSafe||xx>=w-sideSafe)clean&=pixel==0xff121014;
     hasPaper|=pixel==0xfff3e3c9;
     hasPoster|=Color.green(pixel)>200&&Color.red(pixel)>140&&Color.red(pixel)<180&&Color.blue(pixel)>190;
    }
    check(clean,"entire exported PNG has unobstructed, generous top, bottom and side safe areas");
    check(hasPaper&&hasPoster,"receipt paper and saved poster are included in the actual attachment");
    preview.recycle();
   }
   String rich=send.getStringExtra(Intent.EXTRA_HTML_TEXT);
   check(rich!=null&&rich.contains("MARQUEE CINEMA")&&rich.contains("Fixture 0")&&rich.contains("3:00 PM")&&rich.contains("Living Room"),"styled email body preserves movie and screening details");
   check(send.getStringExtra(Intent.EXTRA_SUBJECT).contains("Fixture 0 | Marquee Cinema"),"polished email subject populated");
   boolean readOnly=false;try(android.os.ParcelFileDescriptor fd=context.getContentResolver().openFileDescriptor(uri,"w")){}catch(FileNotFoundException|SecurityException e){readOnly=true;}
   check(readOnly,"receipt provider rejects writes");
   check("receipt".equals(stage()),"sharing does not navigate away from receipt");
   // Share from a different scroll position with synthetic camera cutout insets.
   // The fresh attachment must be byte-for-byte identical to the first document.
   byte[] first=pngBytes(uri);
   main(()->{try{
    ScrollView receipt=(ScrollView)field(activity,"receiptView");receipt.scrollTo(0,0);
    if(Build.VERSION.SDK_INT>=30){
     View root=(View)field(activity,"root");
     ((View)root.getParent()).dispatchApplyWindowInsets(new WindowInsets.Builder()
       .setInsetsIgnoringVisibility(WindowInsets.Type.systemBars(),Insets.of(42,140,42,90))
       .setDisplayCutout(new DisplayCutout(new Rect(42,180,42,0),Collections.singletonList(new Rect(0,0,150,180))))
       .build());
    }
   }catch(Exception e){throw new RuntimeException(e);}});
   idle();outgoing.set(null);clickDescription("Share receipt");
   for(int i=0;i<80&&outgoing.get()==null;i++)Thread.sleep(100);
   Intent second=outgoing.get();
   check(second!=null&&second.getParcelableExtra(Intent.EXTRA_STREAM)!=null,"resharing with a large camera cutout still includes a PNG");
   android.net.Uri secondUri=second.getParcelableExtra(Intent.EXTRA_STREAM);
   check(!uri.equals(secondUri)&&Arrays.equals(first,pngBytes(secondUri)),"fresh receipt pixels are independent of camera insets and scroll position");
   main(()->{try{
    View parent=(View)((View)field(activity,"root")).getParent();
    WindowInsets real=parent.getRootWindowInsets();if(real!=null)parent.dispatchApplyWindowInsets(real);
    parent.requestApplyInsets();
   }catch(Exception e){throw new RuntimeException(e);}});idle();
  }finally{removeMonitor(monitor);}
 }
 private byte[] pngBytes(android.net.Uri uri)throws Exception{
  try(InputStream stream=context.getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){
   byte[] buffer=new byte[8192];int n;while((n=stream.read(buffer))!=-1)out.write(buffer,0,n);return out.toByteArray();
  }
 }
 private void seed()throws Exception{
  File art=new File(context.getFilesDir(),"art");art.mkdirs();File file=new File(art,"fixture.jpg");
  Bitmap image=Bitmap.createBitmap(150,225,Bitmap.Config.ARGB_8888);image.eraseColor(0xff9fe4d6);try(FileOutputStream out=new FileOutputStream(file)){image.compress(Bitmap.CompressFormat.JPEG,90,out);}image.recycle();
  JSONArray films=new JSONArray();for(int i=0;i<120;i++)films.put(new JSONObject().put("id","fixture-"+i).put("title","Fixture "+i).put("date",LocalDate.now().plusDays(1).toString()).put("minute",900).put("description","A fictional film created as a stable automated cinema test fixture.").put("duration","90 MIN").put("rating","PG").put("release","Jan 1, 2025").put("genre","Drama").put("location","Living Room").put("tickets",new JSONArray("[1,0,0]")).put("poster",file.getAbsolutePath()).put("cover",file.getAbsolutePath()).put("posterOrigin","manual").put("coverOrigin","manual").put("reminderEnabled",false));
  context.getSharedPreferences("marquee",0).edit().clear().putString("movies",films.toString()).putString("filter","Drama").putString("genres","[\"Drama\"]").putString("locations","[\"Living Room\"]").putBoolean("askedNotification",true).commit();
  context.getSharedPreferences("marquee_reminders",0).edit().clear().commit();
 }
 /** Exercise the real View with pointer IDs, including lifting the first finger. */
 private void offlineCatalog()throws Exception{
  Class<?> type=Class.forName("com.jayflyhigh.marquee.home.OfflineMovieCatalog");Method get=type.getDeclaredMethod("get",Context.class);get.setAccessible(true);Object catalog=get.invoke(null,context);
  invoke(catalog,"warm",new Class<?>[0]);check((Integer)invoke(catalog,"size",new Class<?>[0])>=5000,"bundled SQLite movie records");
  for(String query:new String[]{"lion king 1/2","king lion 1.5","lion king 3 hakuna matata","li on ki ng 1/2","thelionking1½","lionking1/2"}){
   List<?> rows=(List<?>)invoke(catalog,"search",new Class<?>[]{String.class},query);
   check(!rows.isEmpty()&&((String)field(rows.get(0),"imdb")).contains("tt0318403"),"offline correct canonical identity: "+query);
  }
  for(String query:new String[]{"back to the future","backtothefuture","back to thefu ture","backtothefut"}){
   List<?> rows=(List<?>)invoke(catalog,"search",new Class<?>[]{String.class},query);
   check(!rows.isEmpty()&&((String)field(rows.get(0),"imdb")).contains("tt0088763"),"offline classic movie identity: "+query);
  }
 }
 private void liveMovieSuggestions()throws Exception{
  main(()->{try{invoke(activity,"addMovieDialog",new Class<?>[0]);}catch(Exception e){throw new RuntimeException(e);}});
  idle();
  Object search=field(activity,"movieSearch");check(search!=null,"live movie search opens");
  EditText query=(EditText)field(search,"query");ListView list=(ListView)field(search,"list");
  // Rapid edits must not synchronously rank/rebuild every intermediate query.
  main(()->{
   for(String input:new String[]{"F","Fi","Fix","Fixt","Fixture","Fixture 1","Fixture 10","Fixture 9","Fixture 7"})query.setText(input);
  });idle();
  // Wait for the actual asynchronous local thumbnail decoder.
  ImageView preview=null;
  for(int i=0;i<15;i++){
   View child=list.getChildAt(0);
   if(child!=null){preview=(ImageView)field(child,"image");if(preview.getDrawable()!=null)break;}
   Thread.sleep(150);waitForIdleSync();
  }
  check(preview!=null&&preview.getDrawable()!=null,"saved movie poster displays in live suggestions");
  check(preview.getScaleType()==ImageView.ScaleType.FIT_CENTER&&Math.abs(preview.getWidth()*1.5f-preview.getHeight())<=1.5f,"suggestion poster has uncropped 2:3 frame");
  main(()->{
   check(list.getAdapter().getCount()>0,"saved movie matches appear after asynchronous local pass");
   View row=list.getChildAt(0);check(row!=null,"suggestion list is visible");
   check(find(row,"Fixture 7",false)!=null&&find(row,"2025",false)!=null,"result shows canonical title and release year");
   int[] results=new int[2],field=new int[2];list.getLocationOnScreen(results);query.getLocationOnScreen(field);
   check(list.getHeight()>0&&results[1]+list.getHeight()<=field[1],"scrolling suggestions stay above pinned search field");
   list.performItemClick(row,0,list.getAdapter().getItemId(0));
  });
  idle();check(stage().equals("showtimes"),"tapping a suggestion opens showtimes directly");
  Object movie=field(activity,"draft");
  check("Fixture 7".equals(field(movie,"title"))&&((String)field(movie,"release")).contains("2025"),"selected suggestion retains exact title and year");
  check(field(activity,"movieSearch")==null,"search closes and cancels pending results");
  main(()->{try{invoke(activity,"home",new Class<?>[0]);}catch(Exception e){throw new RuntimeException(e);}});idle();
  check(stage().equals("home"),"home restored after suggestion test");
 }
 private void printerVolumeSetting()throws Exception{
  SharedPreferences prefs=context.getSharedPreferences("marquee",0);
  main(()->{try{invoke(activity,"printingMenu",new Class<?>[0]);}catch(Exception e){throw new RuntimeException(e);}});idle();
  clickAccessible("Low printer volume");idle();
  check("LOW".equals(prefs.getString("print.volume","")),"low printer volume saved");
  clickAccessible("High printer volume");idle();
  check("HIGH".equals(prefs.getString("print.volume","")),"high printer volume saved");
  sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);idle();
  main(()->{try{invoke(activity,"printingMenu",new Class<?>[0]);}catch(Exception e){throw new RuntimeException(e);}});idle();
  AccessibilityNodeInfo selected=search(getUiAutomation().getRootInActiveWindow(),"High printer volume",false);
  check(selected!=null&&selected.isChecked(),"volume selection restored in settings");
  clickAccessible("Medium printer volume");idle();
  check("MEDIUM".equals(prefs.getString("print.volume","")),"medium volume saved");
  sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);idle();
 }
 private void posterLibrary()throws Exception{
  ListView list=(ListView)field(activity,"homeListView");
  check(list.getCount()==120&&list.getChildCount()<120,"showtime list recycles offscreen artwork");
  check(!movies().getJSONObject(0).has("cover"),"legacy cover references removed on migration");
  clickDescription("Movies");idle();
  check(field(activity,"homeListView") instanceof ListView,"Movies uses compact portrait list");
  check(((ListView)field(activity,"homeListView")).getCount()==120,"all saved movies remain accessible");
  check(((ListView)field(activity,"homeListView")).getChildAt(0).getClass().getSimpleName().equals("CollectionRow"),"Movies rows show movie library information");
  clickDescription("Receipts");idle();check(((ListView)field(activity,"homeListView")).getCount()==120,"all old saved receipts remain accessible");
  check(((ListView)field(activity,"homeListView")).getChildAt(0).getClass().getSimpleName().equals("ReceiptHistoryRow"),"Receipts use a separate receipt history layout");
  clickDescription("Showtimes");idle();check("Drama".equals(field(activity,"activeGenre")),"tabs retain the genre filter");
 }
 private void posterGestures(){
  main(()->{
   try{
    Class<?> type=activity.getClassLoader().loadClass("com.jayflyhigh.marquee.home.PosterViewer$ZoomPoster");
    Constructor<?> ctor=type.getDeclaredConstructor(Context.class,Dialog.class,android.graphics.drawable.ColorDrawable.class,RectF.class);
    ctor.setAccessible(true);
    ImageView poster=(ImageView)ctor.newInstance(activity,new Dialog(activity),new android.graphics.drawable.ColorDrawable(Color.BLACK),new RectF(20,20,100,180));
    poster.layout(0,0,400,800);
    Bitmap artwork=Bitmap.createBitmap(400,800,Bitmap.Config.ARGB_8888);
    artwork.setDensity(Bitmap.DENSITY_NONE);
    poster.setImageBitmap(artwork);
    long time=SystemClock.uptimeMillis();
    gesture(poster,time,MotionEvent.ACTION_DOWN,new int[]{4},new float[]{100,300});
    gesture(poster,time,MotionEvent.ACTION_POINTER_DOWN|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),new int[]{4,9},new float[]{100,300,200,300});
    gesture(poster,time,MotionEvent.ACTION_MOVE,new int[]{4,9},new float[]{50,300,250,300});
    float[] point={150,300};poster.getImageMatrix().mapPoints(point);
    check(Math.abs(point[0]-150)<1&&Math.abs(point[1]-300)<1,"pinch anchored to finger midpoint");
    float[] before=new float[9];poster.getImageMatrix().getValues(before);
    check(Math.abs(before[Matrix.MSCALE_X]-2)<.01f,"two-finger zoom reaches 2x");
    gesture(poster,time,MotionEvent.ACTION_POINTER_UP,new int[]{4,9},new float[]{50,300,250,300});
    gesture(poster,time,MotionEvent.ACTION_MOVE,new int[]{9},new float[]{260,310});
    float[] after=new float[9];poster.getImageMatrix().getValues(after);
    check(Math.abs(after[Matrix.MTRANS_X]-before[Matrix.MTRANS_X]-10)<1
      &&Math.abs(after[Matrix.MTRANS_Y]-before[Matrix.MTRANS_Y]-10)<1,"lifting first finger rebases single-finger pan");
    gesture(poster,time,MotionEvent.ACTION_UP,new int[]{9},new float[]{260,310});
    check(!(Boolean)field(poster,"closing"),"pinch never accidentally dismisses viewer");
    invoke(poster,"dispose",new Class<?>[0]);
   }catch(Exception e){throw new RuntimeException(e);}
  });
 }
 private static void gesture(View view,long time,int action,int[] ids,float[] positions){
  MotionEvent.PointerProperties[] properties=new MotionEvent.PointerProperties[ids.length];
  MotionEvent.PointerCoords[] coords=new MotionEvent.PointerCoords[ids.length];
  for(int i=0;i<ids.length;i++){
   properties[i]=new MotionEvent.PointerProperties();properties[i].id=ids[i];properties[i].toolType=MotionEvent.TOOL_TYPE_FINGER;
   coords[i]=new MotionEvent.PointerCoords();coords[i].x=positions[i*2];coords[i].y=positions[i*2+1];coords[i].pressure=1;coords[i].size=1;
  }
  MotionEvent event=MotionEvent.obtain(time,SystemClock.uptimeMillis(),action,ids.length,properties,coords,0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);
  try{view.onTouchEvent(event);}finally{event.recycle();}
 }
 private JSONArray movies()throws Exception{return new JSONArray(context.getSharedPreferences("marquee",0).getString("movies","[]"));}
 private void check(boolean condition,String label){if(!condition)throw new AssertionError(label);checks++;}
 private void main(Runnable runnable){runOnMainSync(runnable);}
 private void idle()throws Exception{waitForIdleSync();Thread.sleep(250);waitForIdleSync();}
 private String stage()throws Exception{return (String)field(activity,"stage");}
 private static Object field(Object object,String name)throws Exception{Field f=object.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(object);}
 private static Object invoke(Object object,String name,Class<?>[] types,Object... args)throws Exception{Method m=object.getClass().getDeclaredMethod(name,types);m.setAccessible(true);return m.invoke(object,args);}
 private View find(View view,String value,boolean desc){CharSequence text=desc?view.getContentDescription():view instanceof TextView?((TextView)view).getText():null;if(value.contentEquals(text==null?"":text))return view;if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++){View found=find(group.getChildAt(i),value,desc);if(found!=null)return found;}}return null;}
 private boolean textExists(String text){final boolean[] found={false};main(()->found[0]=find(activity.getWindow().getDecorView(),text,false)!=null);return found[0];}
 private void clickDescription(String value){main(()->{View view=find(activity.getWindow().getDecorView(),value,true);if(view==null)throw new AssertionError(value);view.performClick();});}
 private void clickText(String value){main(()->{View view=find(activity.getWindow().getDecorView(),value,false);if(view==null)throw new AssertionError(value);view.performClick();});}
 private AccessibilityNodeInfo search(AccessibilityNodeInfo node,String value,boolean hint){if(node==null)return null;CharSequence t=hint?node.getHintText():node.getText();if(value.equalsIgnoreCase(t==null?"":t.toString())||(!hint&&value.contentEquals(node.getContentDescription()==null?"":node.getContentDescription()))||(!hint&&value.equalsIgnoreCase("Confirm")&&"android:id/button1".equals(node.getViewIdResourceName())))return node;for(int i=0;i<node.getChildCount();i++){AccessibilityNodeInfo found=search(node.getChild(i),value,hint);if(found!=null)return found;}return null;}
 private AccessibilityNodeInfo nodeByHint(String value)throws Exception{for(int i=0;i<10;i++){AccessibilityNodeInfo n=search(getUiAutomation().getRootInActiveWindow(),value,true);if(n!=null)return n;Thread.sleep(200);}return null;}
 private void awaitDuplicateChoices()throws Exception{
  for(int i=0;i<25;i++){
   AccessibilityNodeInfo root=getUiAutomation().getRootInActiveWindow();
   if(search(root,"Movie already saved",false)!=null
     &&search(root,"Update existing screening",false)!=null
     &&search(root,"Create another screening",false)!=null
     &&search(root,"Cancel",false)!=null){check(true,"all duplicate screening choices visible");return;}
   Thread.sleep(200);
  }throw new AssertionError("Duplicate screening dialog does not expose all three choices");
 }
 private void clickAccessible(String text)throws Exception{
  for(int i=0;i<25;i++){
   AccessibilityNodeInfo node=search(getUiAutomation().getRootInActiveWindow(),text,false);
   if(node==null)for(android.view.accessibility.AccessibilityWindowInfo window:getUiAutomation().getWindows()){node=search(window.getRoot(),text,false);if(node!=null)break;}
   while(node!=null){if(node.performAction(AccessibilityNodeInfo.ACTION_CLICK))return;node=node.getParent();}
   Thread.sleep(200);
  }throw new AssertionError("Control not found: "+text);
 }
 private void setText(AccessibilityNodeInfo node,String value){Bundle args=new Bundle();args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value);check(node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args),"enter "+value);}
}
