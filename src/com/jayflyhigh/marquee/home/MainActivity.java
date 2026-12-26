package com.jayflyhigh.marquee.home;
import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.media.RingtoneManager;
import android.provider.Settings;
import android.os.Build;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.*;
import android.text.style.ForegroundColorSpan;
import android.view.*;
import android.widget.*;
import android.webkit.*;
import android.os.Message;
import org.json.*;
import java.io.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
 private static final int BG=0xff121014,PANEL=0xff201d22,PANEL2=0xff292127,WHITE=0xfffff4e9,MUTED=0xffc5b3b7,ACCENT=0xffefb47c,LINE=0xff42343d;
 private static final String ALL=GenreChoices.ALL; private static final int PICK_IMAGE=801,PICK_ALARM=802,ALLOW_NOTIFICATIONS=803,EXPORT_BACKUP=804,IMPORT_BACKUP=805;
 private LinearLayout root,timeContent,dateRail; private ScrollView showView,receiptView;private AbsListView homeListView;private int homePosition=0,homeOffset=0;private String homeGenre="";private final PosterImageLoader imageLoader=new PosterImageLoader();private TextView dateBtn,locBtn,locHeader,savedScreening;
 private android.content.SharedPreferences prefs;private final ArrayList<Movie> movies=new ArrayList<>();private ReceiptHistory receiptHistory=new ReceiptHistory();private final ArrayList<String> genres=new ArrayList<>(),locations=new ArrayList<>();
 private String activeGenre=ALL,stage="home";private Movie draft;private LocalDate day;private String location="Living Room";private int selectedMinute=-1;private boolean showPm=false;private int[] counts={0,0,0};
 private int importToken=0,showScroll=0;private Future<?> importJob;private String pendingImage="poster",pendingReminderId="",receiptId="",returnReceiptId="";private int receiptScroll=0;
 private boolean lastExactPermission,notificationPromptActive=false,backupBusy=false;
 private Dialog genreMenu;private GenreAdapter genreAdapter;
 private MovieSearchSheet movieSearch;
 private final ThreadPoolExecutor suggestionPool=new ThreadPoolExecutor(1,1,0,TimeUnit.MILLISECONDS,new LinkedBlockingQueue<>());
 private final SuggestionPosterLoader suggestionPosters=new SuggestionPosterLoader();
 private final ExecutorService pool=Executors.newFixedThreadPool(3);
 private final ExecutorService artPool=Executors.newFixedThreadPool(3);
 
 private final ExecutorService metadataPool=Executors.newFixedThreadPool(2);
 private final MetadataRetry metadataRetry=new MetadataRetry();private final Map<String,Object> metadataTokens=new HashMap<>();private boolean foreground=false;private String metadataFollowId="";
 private final ArrayDeque<BrowserPosterJob> posterQueue=new ArrayDeque<>();private BrowserPosterJob browserPoster;private WebView posterWeb;
 private final HashSet<String> activeArtwork=new HashSet<>(),attemptedArtwork=new HashSet<>();private final Map<String,Future<?>> lookupJobs=new HashMap<>();
 private WebView artworkView; private boolean artworkPickBusy=false;private final android.os.Handler clockHandler=new android.os.Handler(android.os.Looper.getMainLooper());private long clockMinute=-1;
 private final Runnable clockRefresh=new Runnable(){public void run(){long slot=System.currentTimeMillis()/60000L;if("showtimes".equals(stage)&&slot!=clockMinute&&draft!=null&&day!=null){LocalDate today=LocalDate.now();if(day.isBefore(today))day=today;refreshTimes(true);}clockHandler.postDelayed(this,15000);}};
 /** A foreground tick replaces manual Retry buttons. A completed pass
  * schedules the next attempt in MetadataRetry, so repeated receipt
  * redraws never launch duplicate requests. Other network work remains
  * independent, and the tick is stopped while the app is paused. */
 private final Runnable metadataRetryTick=new Runnable(){public void run(){
  if(!foreground||isFinishing()||isDestroyed())return;
  Movie target=null;
  if("receipt".equals(stage))target=savedById(receiptId);
  else if(draft!=null&&("showtimes".equals(stage)||"tickets".equals(stage)||"artwork".equals(stage)))target=draft;
  else if("home".equals(stage)&&!metadataFollowId.isEmpty())target=savedById(metadataFollowId);
  boolean needs=target!=null&&!target.title.trim().isEmpty()&&Importer.detailsOf(target).needsMore();
  if(needs&&!metadataRetry.exhausted(metadataKey(target)))requestMetadata(target,false);
  clockHandler.postDelayed(this,needs&&!metadataRetry.exhausted(metadataKey(target))?1000:10000);
 }};
 @Override public void onCreate(Bundle state){
  super.onCreate(state);SafeArea.configure(getWindow());getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);prefs=getSharedPreferences("marquee",MODE_PRIVATE);load();pool.submit(()->{new Importer(MainActivity.this).warmSearchCatalog();runOnUiThread(()->{if(!isDestroyed()&&movieSearch!=null)movieSearch.refresh();});});CatalogUpdateJob.schedule(this);homePosition=prefs.getInt("homePosition",0);homeOffset=prefs.getInt("homeOffset",0);homeGenre=activeGenre;if(state==null)state=restoreDraft();
  pendingReminderId=state==null?"":state.getString("pendingReminderId","");metadataFollowId=state==null?"":state.getString("metadataFollowId","");lastExactPermission=MovieReminders.exactAllowed(this);scheduleCleanup();
  if(state!=null)homeMode=state.getString("homeMode",homeMode);
  if(state!=null&&state.containsKey("receiptId")){Movie saved=receiptMovie(state.getString("receiptId",""));if(saved!=null){receiptScroll=state.getInt("receiptScroll",0);renderReceipt(saved);return;}}
  if(state!=null&&state.containsKey("draft"))try{returnReceiptId=state.getString("returnReceiptId","");draft=new Movie(new JSONObject(state.getString("draft")));day=LocalDate.parse(state.getString("day"));if(day.isBefore(LocalDate.now()))day=LocalDate.now();location=state.getString("location",LocationChoices.first(locations));selectedMinute=state.getInt("minute",-1);showPm=state.getBoolean("showPm",Schedule.preferredPeriod(day,selectedMinute,LocalDateTime.now()));counts=state.getIntArray("counts");if(counts==null)counts=new int[]{0,0,0};showScroll=state.getInt("scroll",0);pendingImage="poster";requestArtwork(draft,false);if("tickets".equals(state.getString("stage"))&&selectedMinute>=0)tickets();else showtimes();handleIntent(getIntent());return;}catch(Exception ignored){}
  String pending=prefs.getString("pendingImport","");if(!pending.isEmpty()&&!Intent.ACTION_SEND.equals(getIntent().getAction())&&!Intent.ACTION_SEND_MULTIPLE.equals(getIntent().getAction())){importMovie(pending);return;}home();handleIntent(getIntent());
 }
 @Override protected void onResume(){super.onResume();foreground=true;if(movieSearch!=null){movieSearch.adapter.notifyDataSetChanged();movieSearch.refresh();}clockHandler.removeCallbacks(metadataRetryTick);clockHandler.post(metadataRetryTick);clockHandler.removeCallbacks(clockRefresh);clockHandler.postDelayed(clockRefresh,1000);
  boolean exact=MovieReminders.exactAllowed(this);boolean unchanged=exact==lastExactPermission;lastExactPermission=exact;pool.submit(()->MovieReminders.rebuild(getApplicationContext(),unchanged));
  clockHandler.postDelayed(()->{if("home".equals(stage)&&pendingReminderId.isEmpty())maybePromptReminderAccess();},350);
 }
 @Override protected void onPause(){foreground=false;if(movieSearch!=null){movieSearch.cancelPending();suggestionPosters.retain(Collections.emptyList());}if(printer!=null)printer.finish();rememberHome();persistDraft();clockHandler.removeCallbacks(metadataRetryTick);clockHandler.removeCallbacks(clockRefresh);super.onPause();}
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);if(printer!=null)printer.finish();setIntent(i);handleIntent(i);}
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("homeMode",homeMode);b.putString("pendingReminderId",pendingReminderId);b.putString("metadataFollowId",metadataFollowId);if("receipt".equals(stage)&&!receiptId.isEmpty()){b.putString("receiptId",receiptId);b.putInt("receiptScroll",receiptView==null?receiptScroll:receiptView.getScrollY());}if(draft!=null&&!"home".equals(stage)&&day!=null){b.putString("draft",draft.json().toString());b.putString("returnReceiptId",returnReceiptId);b.putString("day",day.toString());b.putString("location",location);b.putInt("minute",selectedMinute);b.putBoolean("showPm",showPm);b.putIntArray("counts",counts);b.putString("stage",stage);b.putString("pendingImage",pendingImage);b.putInt("scroll",showView!=null?showView.getScrollY():showScroll);}}
 private void cancelAbandonedDraft(){
  if(draft==null||savedById(draft.id)!=null)return;String prefix=draft.id+"|";
  Iterator<Map.Entry<String,Future<?>>> iterator=lookupJobs.entrySet().iterator();
  while(iterator.hasNext()){Map.Entry<String,Future<?>> job=iterator.next();if(job.getKey().startsWith(prefix)){job.getValue().cancel(true);activeArtwork.remove(job.getKey());metadataRetry.cancel(job.getKey());metadataTokens.remove(job.getKey());iterator.remove();}}
  posterQueue.removeIf(job->job.id.equals(draft.id));if(browserPoster!=null&&browserPoster.id.equals(draft.id)){activeArtwork.remove(browserPoster.key);browserPoster=null;destroyPosterBrowser();}
 }
 private void clearDraft(){if(prefs!=null)prefs.edit().remove("draftState").remove("pendingImport").apply();}
 private void persistDraft(){
  if(prefs==null||draft==null||day==null||"home".equals(stage)||"receipt".equals(stage))return;
  try{JSONObject j=new JSONObject();j.put("movie",draft.json()).put("day",day.toString()).put("location",location).put("minute",selectedMinute).put("pm",showPm).put("stage",stage).put("scroll",showView==null?showScroll:showView.getScrollY()).put("returnReceiptId",returnReceiptId).put("pendingImage",pendingImage);JSONArray tickets=new JSONArray();for(int count:counts)tickets.put(count);j.put("counts",tickets);prefs.edit().putString("draftState",j.toString()).apply();}catch(Exception ignored){}
 }
 private Bundle restoreDraft(){
  try{String raw=prefs.getString("draftState","");if(raw.isEmpty())return null;JSONObject j=new JSONObject(raw);Bundle b=new Bundle();b.putString("draft",j.getJSONObject("movie").toString());b.putString("day",j.getString("day"));b.putString("location",j.getString("location"));b.putString("stage",j.getString("stage"));b.putString("returnReceiptId",j.optString("returnReceiptId"));b.putString("pendingImage",j.optString("pendingImage","poster"));b.putInt("minute",j.getInt("minute"));b.putBoolean("showPm",j.getBoolean("pm"));b.putInt("scroll",j.optInt("scroll"));JSONArray a=j.getJSONArray("counts");b.putIntArray("counts",new int[]{a.getInt(0),a.getInt(1),a.getInt(2)});return b;}catch(Exception e){return null;}
 }
 private TicketPrinter printer;
 private View outgoingCheckout;
 private void printingMenu(){
  LinearLayout box=vertical();final Dialog[] menu={null};
  add(box,text("Receipt Printing",23,WHITE,true));space(box,10);
  printSwitch(box,"enabled","Receipt printing animation","Print after saving a new screening",true);
  printSwitch(box,"sound","Printer sound effects","Use device sound settings",true);
  add(box,text("Volume",16,WHITE,true));space(box,8);
  RadioGroup volume=new RadioGroup(this);volume.setOrientation(RadioGroup.HORIZONTAL);
  PrinterVolume selected=PrinterVolume.from(prefs.getString(PrinterVolume.KEY,PrinterVolume.MEDIUM.name()));
  for(PrinterVolume level:PrinterVolume.values()){
   RadioButton choice=periodChoice(level.label);
   choice.setContentDescription(level.label+" printer volume");
   RadioGroup.LayoutParams params=new RadioGroup.LayoutParams(0,-2,1);
   if(level!=PrinterVolume.LOW)params.setMarginStart(dp(7));
   volume.addView(choice,params);
   if(level==selected)volume.check(choice.getId());
   choice.setTag(level.name());
  }
  volume.setOnCheckedChangeListener((group,checkedId)->{
   View choice=group.findViewById(checkedId);
   if(choice!=null&&choice.getTag() instanceof String)
    prefs.edit().putString(PrinterVolume.KEY,(String)choice.getTag()).apply();
  });
  add(box,volume);space(box,5);
  add(box,text("Adjust printer sounds without changing device volume.",12,MUTED,false));space(box,12);
  printSwitch(box,"haptic","Haptic feedback","Feel the rollers and paper release",true);
  Switch swipe=printSwitch(box,"swipe","Swipe to collect","Pull or tap the instruction to collect",true);
  Switch auto=printSwitch(box,"auto","Automatic collection","Collect shortly after printing",false);
  auto.setOnCheckedChangeListener((v,on)->{
   prefs.edit().putBoolean("print.auto",on).apply();
   swipe.setEnabled(!on);
  });
  swipe.setEnabled(!auto.isChecked());
  add(box,text("Printing speed",16,WHITE,true));space(box,8);
  LinearLayout speed=horizontal();
  for(String name:new String[]{"Normal","Fast"}){
   boolean fast=name.equals("Fast");
   TextView choice=button(name,prefs.getBoolean("print.fast",false)==fast,()->{
    prefs.edit().putBoolean("print.fast",fast).apply();menu[0].dismiss();printingMenu();
   });
   speed.addView(choice,new LinearLayout.LayoutParams(0,-2,1));
  }
  add(box,speed);
  menu[0]=sheet(box,button("Preview animation",true,()->{
   if(!TicketPrinter.motionAllowed(this)){toast("Animations are disabled in Android settings");return;}
   menu[0].dismiss();
   Movie sample=new Movie();
   if(!movies.isEmpty())sample=movies.get(0);
   else{
    sample.id="preview";sample.title="Marquee After Dark";sample.date=LocalDate.now().toString();
    sample.location="Home Cinema";sample.minute=1200;sample.tickets=new int[]{1,1,0};
    sample.rating="PG";sample.duration="105";
   }
   printTickets(sample,true);
  }));
 }
 private Switch printSwitch(LinearLayout box,String key,String title,String summary,boolean initial){
  Switch control=switchRow(box,title,summary,prefs.getBoolean("print."+key,initial));
  control.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean("print."+key,on).apply());
  return control;
 }
 private void printTickets(Movie movie,boolean preview){
  if(printer!=null)return;
  printer=new TicketPrinter(this,movie,prefs,imageLoader,receiptPrintBitmap(movie),preview,()->{
   printer=null;
   if(outgoingCheckout!=null){
    outgoingCheckout.animate().cancel();
    if(outgoingCheckout.getParent() instanceof ViewGroup)((ViewGroup)outgoingCheckout.getParent()).removeView(outgoingCheckout);
    outgoingCheckout=null;
   }
   if(!foreground||isFinishing()||isDestroyed())return;
   if(preview)printingMenu();else maybePromptReminderAccess();
  });
  printer.show();
 }
 private void backupMenu(){
  LinearLayout box=vertical();
  add(box,text("Cinema options",22,WHITE,true));space(box,14);
  final Dialog[] menu={null};
  menuItem(box,"calendar","Receipt Printing","Animation, sound and collection",ACCENT,()->{menu[0].dismiss();printingMenu();});
  menuItem(box,"export","Export backup","Save your cinema as a ZIP file",ACCENT,()->{menu[0].dismiss();openBackupFile(true);});
  menuItem(box,"restore","Restore backup","Import screenings from a saved backup",WHITE,()->{menu[0].dismiss();openBackupFile(false);});
  menu[0]=sheet(box,button("Cancel",false,()->menu[0].dismiss()));
 }
 private void openBackupFile(boolean exporting){
   if(backupBusy){toast("A backup operation is already running");return;}
   try{Intent intent=new Intent(exporting?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT);intent.addCategory(Intent.CATEGORY_OPENABLE);intent.setType(exporting?"application/zip":"*/*");if(exporting)intent.putExtra(Intent.EXTRA_TITLE,"Marquee-Cinema-backup-"+LocalDate.now()+".zip");startActivityForResult(intent,exporting?EXPORT_BACKUP:IMPORT_BACKUP);}catch(Exception e){toast("File picker unavailable");}

 }
 private void backupResult(int request,Uri uri){
  if(uri==null||backupBusy)return;backupBusy=true;
  if(request==EXPORT_BACKUP){
   String history=receiptHistory.json();String films=prefs.getString("movies","[]"),g=prefs.getString("genres","[]"),l=prefs.getString("locations","[]");
   pool.submit(()->{boolean success=false;try(OutputStream output=getContentResolver().openOutputStream(uri,"wt")){if(output==null)throw new IOException("Cannot open backup");BackupArchive.exportTo(this,output,films,g,l,history);success=true;}catch(Exception ignored){}final boolean ok=success;runOnUiThread(()->{backupBusy=false;if(!isDestroyed())toast(ok?"Cinema backup exported":"Backup failed. Check available space and delete incomplete file.");});});
  }else{
   pool.submit(()->{BackupArchive.Restored result=null;try(InputStream input=getContentResolver().openInputStream(uri)){if(input==null)throw new IOException("Missing backup");result=BackupArchive.read(this,input);}catch(Exception ignored){}
    final BackupArchive.Restored backup=result;runOnUiThread(()->{backupBusy=false;if(isDestroyed())return;if(backup==null){toast("Invalid or incomplete backup. Nothing was restored.");return;}
     new AlertDialog.Builder(this).setTitle("Restore cinema backup?").setMessage(backup.movies.size()+" screenings and "+backup.receipts.size()+" archived receipts found. Existing entries will be kept; unchanged IDs will be skipped.").setNegativeButton("Cancel",null).setPositiveButton("Restore",(d,w)->mergeBackup(backup)).show();
    });
   });
  }
 }
 private void mergeBackup(BackupArchive.Restored backup){
  int added=0;for(Movie incoming:backup.movies){
   Movie existing=savedById(incoming.id);
   if(existing!=null){
    boolean same=false;for(Movie saved:movies)if(ScreeningIdentity.same(incoming.title,incoming.release,incoming.link,incoming.imdbUrl,saved.title,saved.release,saved.link,saved.imdbUrl)&&incoming.date.equals(saved.date)&&incoming.minute==saved.minute&&incoming.location.equals(saved.location)&&Arrays.equals(incoming.tickets,saved.tickets)){same=true;break;}
    if(same)continue;
    incoming.id=UUID.nameUUIDFromBytes((incoming.id+"|"+incoming.date+"|"+incoming.minute+"|"+incoming.location+"|"+Arrays.toString(incoming.tickets)).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
    if(savedById(incoming.id)!=null)continue;
   }
   movies.add(incoming);added++;
  }
  for(ReceiptHistory.Entry entry:backup.receipts)receiptHistory.add(entry);
  if(!backup.hasReceiptHistory)receiptHistory.migrate(backup.movies);
  for(String g:backup.genres)addUnique(genres,g);for(String l:backup.locations)addUnique(locations,l);sortGenres();persist();MovieReminders.rebuild(this,false);home();toast(added+" screenings restored");maybePromptReminderAccess();
 }
 private void load(){boolean cleaned=false;try{JSONArray a=new JSONArray(prefs.getString("movies","[]"));for(int i=0;i<a.length();i++){JSONObject record=a.getJSONObject(i);Movie m=new Movie(record);if(record.has("cover")||record.has("coverOrigin")||record.has("coverPolicy")||!m.title.equals(record.optString("title"))||!m.release.equals(record.optString("release")))cleaned=true;movies.add(m);}}catch(Exception ignored){}
  receiptHistory=ReceiptHistory.restore(prefs.getString(ReceiptHistory.PREF,"[]"));
  if(!prefs.getBoolean("receiptHistoryMigrated",false)){receiptHistory.migrate(movies);cleaned=true;}
  genres.addAll(Arrays.asList(Importer.GENRES));addStored(genres,"genres");loadLocations();for(Movie m:movies)for(String g:splitGenres(m.genre))addUnique(genres,g);sortGenres();activeGenre=GenreChoices.canonical(genres,prefs.getString("filter",ALL));if(!GenreChoices.choices(genres,"").contains(activeGenre))activeGenre=ALL;if(cleaned)persist();}
 private void loadLocations(){
  ArrayList<String> stored=null;
  if(prefs.contains("locations"))try{
   JSONArray a=new JSONArray(prefs.getString("locations","[]"));stored=new ArrayList<>();
   for(int i=0;i<a.length();i++)addUnique(stored,a.getString(i));
  }catch(Exception ignored){stored=null;}
  locations.addAll(LocationChoices.restore(stored));
 }
 private long lastCleanup=0;private void scheduleCleanup(){long now=System.currentTimeMillis();if(!pool.isShutdown()&&now-lastCleanup>60000){lastCleanup=now;pool.submit(()->ArtworkFiles.cleanup(getApplicationContext()));}}
 private void addStored(ArrayList<String> list,String key){try{JSONArray a=new JSONArray(prefs.getString(key,"[]"));for(int i=0;i<a.length();i++)addUnique(list,a.getString(i));}catch(Exception ignored){}}
 private void addUnique(ArrayList<String> list,String s){s=s.trim();if(s.isEmpty())return;for(String a:list)if(a.equalsIgnoreCase(s))return;list.add(s);}
 private void sortGenres(){genres.sort(String.CASE_INSENSITIVE_ORDER);}
 private void persist(){receiptHistory.enrich(movies);JSONArray a=new JSONArray();for(Movie m:movies)a.put(m.json());prefs.edit().putString("movies",a.toString()).putString(ReceiptHistory.PREF,receiptHistory.json()).putBoolean("receiptHistoryMigrated",true).putString("genres",new JSONArray(genres).toString()).putString("locations",new JSONArray(locations).toString()).putString("filter",activeGenre).apply();if(genreMenu!=null&&genreMenu.isShowing()&&genreAdapter!=null)genreAdapter.refresh();scheduleCleanup();}
 private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private LinearLayout vertical(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
 private LinearLayout horizontal(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.HORIZONTAL);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
 private TextView text(CharSequence s,float size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));t.setIncludeFontPadding(true);return t;}
 private GradientDrawable shape(int color,int radius,int border){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(border!=0)d.setStroke(dp(1),border);return d;}
 private void pad(View v,int a,int b,int c,int d){v.setPadding(dp(a),dp(b),dp(c),dp(d));}
 private void add(LinearLayout p,View v){p.addView(v,new LinearLayout.LayoutParams(-1,-2));}
 private void space(LinearLayout p,int height){p.addView(new View(this),new LinearLayout.LayoutParams(1,dp(height)));}
 private void divider(LinearLayout p){View v=new View(this);v.setBackgroundColor(LINE);p.addView(v,new LinearLayout.LayoutParams(-1,dp(1)));}
 private TextView button(String s,boolean filled,Runnable action){TextView t=text(s,15,filled?BG:WHITE,true);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(48));pad(t,12,8,12,8);t.setBackground(shape(filled?ACCENT:PANEL,13,filled?0:LINE));t.setClickable(true);t.setFocusable(true);t.setOnClickListener(v->action.run());return t;}
 private TextView iconButton(String s,String desc,Runnable a){TextView t=text(s,26,WHITE,false);t.setGravity(Gravity.CENTER);t.setMinWidth(dp(44));t.setMinHeight(dp(44));t.setContentDescription(desc);t.setOnClickListener(v->a.run());t.setFocusable(true);return t;}
 private void refreshHomeRows(){if(homeListView!=null&&homeListView.getAdapter() instanceof BaseAdapter)((BaseAdapter)homeListView.getAdapter()).notifyDataSetChanged();}
 private void rememberHome(){if(homeListView!=null){homePosition=homeListView.getFirstVisiblePosition();View first=homeListView.getChildAt(0);homeOffset=first==null?0:first.getTop()-homeListView.getPaddingTop();prefs.edit().putInt("homePosition",homePosition).putInt("homeOffset",homeOffset).apply();}}
 private void start(String state){closeMovieSearch();closePanelReader();if("home".equals(stage)&&homeListView!=null)rememberHome();if(!"home".equals(state)&&genreMenu!=null)genreMenu.dismiss();if(!"artwork".equals(state)&&artworkView!=null){artworkView.stopLoading();if(artworkView.getParent() instanceof ViewGroup)((ViewGroup)artworkView.getParent()).removeView(artworkView);artworkView.destroy();artworkView=null;}stage=state;persistDraft();root=vertical();root.setBackgroundColor(BG);FrameLayout container=new FrameLayout(this);if(posterWeb!=null){if(posterWeb.getParent() instanceof ViewGroup)((ViewGroup)posterWeb.getParent()).removeView(posterWeb);container.addView(posterWeb,new FrameLayout.LayoutParams(-1,-1));}container.addView(root,new FrameLayout.LayoutParams(-1,-1));SafeArea.attach(container,root);setContentView(container);
  container.requestApplyInsets();if(!"showtimes".equals(state)){showView=null;timeContent=null;}if(!"receipt".equals(state))receiptView=null;if(!"home".equals(state))homeListView=null;}
 private ScrollView scroller(LinearLayout content){ScrollView s=new ScrollView(this);s.setClipToPadding(false);s.setVerticalScrollBarEnabled(false);s.setFillViewport(false);s.addView(content,new ScrollView.LayoutParams(-1,-2));return s;}
 private void titleBar(String title,Runnable back){LinearLayout row=horizontal();pad(row,12,8,16,8);if(back!=null)row.addView(iconButton("‹","Back",back),new LinearLayout.LayoutParams(dp(44),dp(48)));row.addView(text(title,28,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));add(root,row);}
 private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 private void openLink(String url){if(!NetworkSafety.syntax(url)){toast("Unsupported or missing link");return;}try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){toast("No browser available");}}
 private String[] splitGenres(String value){return GenreChoices.split(value);}
 private boolean visible(Movie m){return GenreChoices.matches(m.genre,activeGenre);}
 private View ticketIcon(int color){return new View(this){Paint p=new Paint(3);@Override protected void onDraw(Canvas canvas){super.onDraw(canvas);canvas.save();canvas.scale(getWidth()/40f,getHeight()/32f);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setStrokeJoin(Paint.Join.ROUND);Path path=new Path();path.moveTo(5,5);path.lineTo(35,5);path.lineTo(35,12);path.quadTo(26,16,35,20);path.lineTo(35,27);path.lineTo(5,27);path.lineTo(5,20);path.quadTo(14,16,5,12);path.close();canvas.drawPath(path,p);p.setStrokeWidth(1.5f);for(int y=9;y<27;y+=6)canvas.drawLine(25,y,25,y+3,p);canvas.restore();}};}
 private String homeMode="showtimes";
 private void selectHomeMode(String mode){
  if(!homeMode.equals(mode)){rememberHome();homeListView=null;homePosition=0;homeOffset=0;homeMode=mode;}
  home();
 }
 private boolean upcoming(Movie m){
  try{return !LocalDateTime.of(LocalDate.parse(m.date),LocalTime.of(m.minute/60,m.minute%60)).isBefore(LocalDateTime.now().withSecond(0).withNano(0));}
  catch(Exception ex){return false;}
 }
 private Comparator<Movie> screeningOrder(){
  return Comparator.comparing((Movie m)->m.date).thenComparingInt(m->m.minute);
 }
 private String shortDay(Movie m){
  try{LocalDate d=LocalDate.parse(m.date);String value=d.format(DateTimeFormatter.ofPattern("EEE, MMM d",Locale.US));return d.equals(LocalDate.now())?"Today · "+value:value;}
  catch(Exception ignored){return "Date not set";}
 }
 private String movieMeta(Movie m){
  ArrayList<String> pieces=new ArrayList<>();String year=PosterSearch.releaseYear(m.title,m.release),duration=MovieFormat.duration(m.duration);
  if(!year.isEmpty())pieces.add(year);if(!duration.isEmpty())pieces.add(duration);if(!m.rating.isEmpty())pieces.add(m.rating);
  return String.join(" · ",pieces);
 }
 private TextView wordmark(){
  SpannableString brand=new SpannableString("marquee.");
  brand.setSpan(new ForegroundColorSpan(ACCENT),7,8,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  TextView t=text(brand,29,WHITE,true);t.setLetterSpacing(-.065f);t.setIncludeFontPadding(false);return t;
 }
 private void addMovieDialog(){addMovieDialog("",false);}
 private void addMovieDialog(String initial,boolean failed){
  closeMovieSearch();
  movieSearch=new MovieSearchSheet(initial,failed);
  movieSearch.open();
 }
 private void closeMovieSearch(){if(movieSearch!=null)movieSearch.dismiss();}
 private void selectMovieSuggestion(MovieSuggestions.Option option){
  // The selected record is already verified. Do not run automatic title
  // identification again or let a search page replace the selected version.
  importToken++;if(importJob!=null)importJob.cancel(true);
  cancelAbandonedDraft();clearDraft();
  initDraft(Importer.suggestionDraft(option));
 }

 /** A keyboard-first search dialog: only the results area scrolls, while the
  * field and Find action remain pinned above the IME on all screen sizes. */
 private final class MovieSearchSheet {
  final Dialog dialog;
  final EditText query;
  final ListView list;
  final TextView status;
  final SuggestionAdapter adapter;
  final boolean failed;
  Runnable pending;Future<?> localJob,job;int generation,visibleGeneration=-1;
  SearchRun activeRun;
  // Snapshot only cheap field references on the UI thread. Construct and rank
  // the option records in the search worker, not in the TextWatcher.
  final class SavedSearchRecord {
   final String title,release,imdb,tmdb,link,poster;
   SavedSearchRecord(Movie movie){title=movie.title;release=movie.release;imdb=movie.imdbUrl;tmdb=movie.tmdbUrl;link=movie.link;poster=movie.poster;}
  }
  final List<SavedSearchRecord> savedSnapshot=new ArrayList<>();
  List<MovieSuggestions.Option> savedOptions;
  private final class SearchRun {
   final int version;final String input;
   List<MovieSuggestions.Option> local=Collections.emptyList();
   private List<MovieSuggestions.Option> latest;
   private boolean loading,scheduled,cancelled,published;
   final Runnable deliver=this::deliverLatest;
   private void deliverLatest(){
    List<MovieSuggestions.Option> rows;boolean busy;
    synchronized(this){scheduled=false;if(cancelled)return;rows=latest;busy=loading;}
    if(current(version))render(input,rows,busy,version);
   }
   SearchRun(int version,String input){this.version=version;this.input=input;}
   synchronized void publish(List<MovieSuggestions.Option> options,boolean busy){
    if(cancelled||Thread.currentThread().isInterrupted())return;
    latest=options;loading=busy;
    if(!scheduled){scheduled=true;clockHandler.postDelayed(deliver,published?MovieSuggestions.UI_BATCH_MS:0);published=true;}
   }
   synchronized void cancel(){cancelled=true;latest=null;clockHandler.removeCallbacks(deliver);}
  }
  MovieSearchSheet(String initial,boolean failed){
   this.failed=failed;
   for(Movie movie:movies)savedSnapshot.add(new SavedSearchRecord(movie));
   dialog=new Dialog(MainActivity.this,com.jayflyhigh.marquee.cinema.R.style.AppTheme);
   dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
   FrameLayout container=new FrameLayout(MainActivity.this);container.setBackgroundColor(BG);
   LinearLayout safe=vertical();container.addView(safe,new FrameLayout.LayoutParams(-1,-1));
   LinearLayout screen=vertical();screen.setBackgroundColor(BG);safe.addView(screen,new LinearLayout.LayoutParams(-1,-1));
   LinearLayout header=horizontal();header.setGravity(Gravity.CENTER_VERTICAL);pad(header,16,8,8,6);
   header.addView(text("Add a movie",23,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
   TextView catalog=text("Catalog",13,ACCENT,true);pad(catalog,8,10,8,10);catalog.setMinHeight(dp(44));catalog.setGravity(Gravity.CENTER);catalog.setOnClickListener(v->catalogDialog());header.addView(catalog);
   TextView google=text("Google",13,ACCENT,true);pad(google,12,10,12,10);google.setMinHeight(dp(44));google.setGravity(Gravity.CENTER);
   google.setContentDescription("Search Google instead");google.setFocusable(true);google.setOnClickListener(v->{dismiss();openLink("https://www.google.com/");});header.addView(google);
   header.addView(iconButton("×","Close movie search",this::dismiss));add(screen,header);divider(screen);
   FrameLayout results=new FrameLayout(MainActivity.this);screen.addView(results,new LinearLayout.LayoutParams(-1,0,1));
   list=new ListView(MainActivity.this);list.setContentDescription("Movie suggestions");list.setDivider(new ColorDrawable(LINE));list.setDividerHeight(dp(1));list.setCacheColorHint(Color.TRANSPARENT);list.setVerticalScrollBarEnabled(true);
   list.setPadding(dp(14),0,dp(14),0);list.setClipToPadding(false);
   results.addView(list,new FrameLayout.LayoutParams(-1,-1));
   status=text("Search by title, actor, director or plot.",15,MUTED,false);status.setGravity(Gravity.CENTER);pad(status,28,12,28,12);results.addView(status,new FrameLayout.LayoutParams(-1,-1));
   adapter=new SuggestionAdapter();list.setAdapter(adapter);list.setEmptyView(status);
   divider(screen);
   LinearLayout footer=horizontal();footer.setGravity(Gravity.CENTER_VERTICAL);footer.setBackgroundColor(PANEL);pad(footer,14,10,14,10);
   query=editField("Title, actor, plot or link",initial,false);
   query.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
   query.setSingleLine(true);query.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH|android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
   query.setContentDescription("Search movie title or link");
   footer.addView(query,new LinearLayout.LayoutParams(0,-2,1));
   TextView find=button("Find",true,this::submit);find.setMinHeight(dp(50));
   LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(dp(74),-2);fp.leftMargin=dp(9);footer.addView(find,fp);
   add(screen,footer);
   list.setOnItemClickListener((parent,view,position,id)->{
    // Adapter data may have received metadata-only enrichment without a
    // redraw. Only rows belonging to the current input can be selected.
    if(visibleGeneration==generation&&position>=0&&position<adapter.getCount()){
     MovieSuggestions.Option option=adapter.getItem(position);dismiss();selectMovieSuggestion(option);
    }
   });
   dialog.setContentView(container);dialog.setCanceledOnTouchOutside(false);
   Window w=dialog.getWindow();
   if(w!=null){
    w.setBackgroundDrawable(new ColorDrawable(BG));w.setStatusBarColor(BG);w.setNavigationBarColor(BG);
    w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
    SafeArea.configure(w);SafeArea.attach(container,safe);
   }
   query.addTextChangedListener(new TextWatcher(){
    public void beforeTextChanged(CharSequence text,int start,int count,int after){}
    public void onTextChanged(CharSequence text,int start,int before,int count){refresh();}
    public void afterTextChanged(Editable value){}
   });
   query.setOnEditorActionListener((v,action,event)->{
    if(action==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH||(event!=null&&event.getKeyCode()==KeyEvent.KEYCODE_ENTER&&event.getAction()==KeyEvent.ACTION_UP)){submit();return true;}
    return false;
   });
   dialog.setOnDismissListener(d->{cancelPending();if(movieSearch==this){movieSearch=null;suggestionPosters.retain(Collections.emptyList());}});
  }
  void catalogDialog(){
   OfflineMovieCatalog catalog=OfflineMovieCatalog.get(MainActivity.this);
   String message=catalog.ready()?String.format(Locale.US,"%,d movies available offline.",catalog.size()):"Preparing the offline movie catalog…";
   if(catalog.lastUpdate()>0)message+="\nLast refreshed: "+new java.text.SimpleDateFormat("MMM d, yyyy",Locale.US).format(new Date(catalog.lastUpdate()));
   message+="\nTitles and alternate names are available offline. Posters and full details are added as you search. Weekly updates run on Wi-Fi.";
   new AlertDialog.Builder(MainActivity.this).setTitle("Movie catalog").setMessage(message).setNegativeButton("Close",null).setPositiveButton("Refresh catalog",(d,w)->{
    Toast.makeText(MainActivity.this,"Updating movie catalog…",Toast.LENGTH_SHORT).show();
    pool.submit(()->{try{int n=catalog.refresh();runOnUiThread(()->{if(isDestroyed())return;Toast.makeText(MainActivity.this,n+" movie records checked",Toast.LENGTH_SHORT).show();if(movieSearch==this)refresh();});}catch(Exception e){runOnUiThread(()->Toast.makeText(MainActivity.this,"Update unavailable. Your offline catalog is unchanged.",Toast.LENGTH_LONG).show());}});
   }).show();
  }
  void open(){
   dialog.show();Window w=dialog.getWindow();if(w!=null)w.setLayout(-1,-1);
   query.requestFocus();query.setSelection(query.length());
   query.post(()->{if(movieSearch==this&&dialog.isShowing()){
    query.requestApplyInsets();
    ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(query,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
   }});
   refresh();
  }
  void dismiss(){
   if(movieSearch==this){movieSearch=null;suggestionPosters.retain(Collections.emptyList());}
   cancelPending();if(dialog.isShowing()){
    ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(query.getWindowToken(),0);
    dialog.dismiss();
   }
  }
  void cancelPending(){
   generation++;
   if(pending!=null){clockHandler.removeCallbacks(pending);pending=null;}
   if(activeRun!=null){activeRun.cancel();activeRun=null;}
   if(localJob!=null){localJob.cancel(true);localJob=null;}
   if(job!=null){job.cancel(true);job=null;}
   suggestionPool.purge();
  }
  boolean current(int version){return movieSearch==this&&dialog.isShowing()&&!isDestroyed()&&!isFinishing()&&version==generation;}
  void submit(){
   String value=query.getText().toString().trim();
   if(value.isEmpty()){query.setError("Enter a movie title or link");return;}
   if(Importer.findUrl(value).isEmpty()&&visibleGeneration==generation&&adapter.getCount()>0){
    MovieSuggestions.Option first=adapter.getItem(0);
    if(MovieSuggestions.score(value,first)>=280){dismiss();selectMovieSuggestion(first);return;}
    if(SearchIntelligence.parse(value).descriptive()){status.setText("Choose a matching film from the results.");return;}
   }
   dismiss();importMovie(Importer.findUrl(value).isEmpty()?ShareImport.typedSearch(value):value);
  }
  // Worker-confined; rebuild once per opened sheet instead of per character.
  List<MovieSuggestions.Option> savedCatalog(){
   if(savedOptions!=null)return savedOptions;
   List<MovieSuggestions.Option> candidates=new ArrayList<>();
   for(SavedSearchRecord saved:savedSnapshot){
    if(Thread.currentThread().isInterrupted())return Collections.emptyList();
    String year=PosterSearch.releaseYear(saved.title,saved.release);
    if(year.isEmpty())continue;
    candidates.add(new MovieSuggestions.Option(saved.title,year,saved.imdb,saved.tmdb,saved.link,"",hasImage(saved.poster)?saved.poster:"",new MovieDetails("","","","",year),1));
   }
   savedOptions=candidates;return savedOptions;
  }
  void render(String input,List<MovieSuggestions.Option> ranked,boolean loading,int version){
   visibleGeneration=version;
   adapter.replace(ranked);
   String message;
   if(input.isEmpty())message=failed?"Try another word or add the release year.":"Search by title, actor, director or plot.";
   else if(!Importer.findUrl(input).isEmpty())message="Tap Find to import this link.";
   else if(!MovieSuggestions.online(input))message="Tap Find to search for this movie.";
   else message=loading?"Finding movies…":"No suggestions. Tap Find to search anyway.";
   if(!message.contentEquals(status.getText()))status.setText(message);
  }
  void refresh(){
   cancelPending();final int version=generation;
   final String input=query.getText().toString().trim();
   final boolean online=MovieSuggestions.online(input);
   if(!online){render(input,Collections.emptyList(),false,version);return;}
   if(!current(version))return;
   // Keep the existing rows until the quick local pass arrives. No expensive
   // ranking, file I/O, image cancellation or adapter rebuild per keystroke.
   if(adapter.getCount()==0&&!status.getText().toString().equals("Finding movies…"))status.setText("Finding movies…");
   final SearchRun run=new SearchRun(version,input);activeRun=run;
   final Importer importer=new Importer(MainActivity.this);
   localJob=suggestionPool.submit(()->{
    try{
     run.local=importer.localSuggestions(input,savedCatalog());
     if(!Thread.currentThread().isInterrupted())run.publish(run.local,true);
    }catch(Exception | LinkageError ignored){}
   });
   pending=()->{
    pending=null;if(!current(version))return;
    job=suggestionPool.submit(()->{
     List<MovieSuggestions.Option> found=run.local;
     try{found=importer.suggest(input,run.local,partial->run.publish(partial,true));}
     catch(Exception | LinkageError ignored){}
     run.publish(found,false);
    });
   };
   clockHandler.postDelayed(pending,input.length()==1?450:MovieSuggestions.DEBOUNCE_MS);
  }
  private final class SuggestionAdapter extends BaseAdapter{
   private final List<MovieSuggestions.Option> options=new ArrayList<>();
   void replace(List<MovieSuggestions.Option> next){
    // A provider may add a synopsis or ID while titles/posters are unchanged.
    // Swap the backing records but skip layout, image rebind and list jumps.
    if(MovieSuggestions.sameVisuals(options,next)){options.clear();options.addAll(next);return;}
    suggestionPosters.retain(next);
    options.clear();options.addAll(next);notifyDataSetChanged();
   }
   public int getCount(){return options.size();}
   public MovieSuggestions.Option getItem(int position){return options.get(position);}
   public long getItemId(int position){return position;}
   public View getView(int position,View convert,ViewGroup parent){
    SuggestionRow row=convert instanceof SuggestionRow?(SuggestionRow)convert:new SuggestionRow();
    MovieSuggestions.Option option=getItem(position);String label="";
    if(position==0&&MovieSuggestions.score(query.getText().toString(),option)>=280)label="BEST MATCH";
    else if(position==1){MovieSuggestions.Option best=getItem(0);label=!best.search.franchise.isEmpty()&&best.search.franchise.equals(option.search.franchise)?"RELATED MOVIES":"MORE RESULTS";}
    row.bind(option,label);return row;
   }
  }
  private final class SuggestionRow extends LinearLayout{
   final ImageView image;final TextView title,year,matchLabel;
   String boundSource="";
   SuggestionRow(){
    super(MainActivity.this);setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);setMinimumHeight(dp(82));pad(this,9,7,9,7);
    FrameLayout poster=new FrameLayout(MainActivity.this);poster.setBackground(shape(PANEL2,6,0));poster.setClipToOutline(true);
    poster.addView(menuIcon("tickets",MUTED),new FrameLayout.LayoutParams(dp(21),dp(21),Gravity.CENTER));
    image=new ImageView(MainActivity.this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
    image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    poster.addView(image,new FrameLayout.LayoutParams(-1,-1));
    addView(poster,new LinearLayout.LayoutParams(dp(46),dp(69)));
    LinearLayout titles=vertical();pad(titles,13,0,0,0);matchLabel=text("",10,ACCENT,true);matchLabel.setVisibility(View.GONE);add(titles,matchLabel);
    title=text("",16,WHITE,true);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);add(titles,title);
    addView(titles,new LinearLayout.LayoutParams(0,-2,1));
    year=text("",14,ACCENT,true);pad(year,12,0,6,0);addView(year,new LinearLayout.LayoutParams(-2,-2));
    addView(text("›",23,MUTED,false),new LinearLayout.LayoutParams(-2,-2));
   }
   void bind(MovieSuggestions.Option option,String label){
    matchLabel.setText(label);matchLabel.setVisibility(label.isEmpty()?View.GONE:View.VISIBLE);
    if(!option.title.contentEquals(title.getText()))title.setText(option.title);
    if(!option.year.contentEquals(year.getText()))year.setText(option.year);
    setTag(option);setContentDescription(option.title+", "+option.year);
    String local=option.localPoster,source=local.isEmpty()?option.poster:local;
    // Rebind only when the source changes. Repeated provider updates must not
    // clear an image that's still downloading.
    if(!source.equals(boundSource)){
     boundSource=source;
     suggestionPosters.release(image);
     if(!local.isEmpty())imageLoader.load(image,local,dp(46),dp(69));
     else suggestionPosters.load(image,option.poster);
    }else if(local.isEmpty()&&image.getDrawable()==null&&!source.isEmpty())suggestionPosters.load(image,option.poster);
   }
  }
 }

 private View homeTab(String label,String glyph,boolean selected,boolean add,Runnable action){
  LinearLayout tab=vertical();tab.setGravity(Gravity.CENTER);tab.setMinimumHeight(dp(61));pad(tab,2,4,2,4);
  int color=selected||add?ACCENT:MUTED;
  View icon;
  if(add){FrameLayout badge=new FrameLayout(this);badge.setBackground(shape(ACCENT,12,0));badge.addView(menuIcon(glyph,BG),new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER));icon=badge;}
  else icon=menuIcon(glyph,color);
  tab.addView(icon,new LinearLayout.LayoutParams(dp(add?39:23),dp(add?32:23)));
  space(tab,5);TextView t=text(label,11,color,selected);t.setGravity(Gravity.CENTER);t.setIncludeFontPadding(false);add(tab,t);
  tab.setContentDescription(label);tab.setSelected(selected);tab.setFocusable(true);tab.setOnClickListener(v->action.run());return tab;
 }
 private void home(){
  rememberHome();
  if(!activeGenre.equals(homeGenre)){homePosition=0;homeOffset=0;homeGenre=activeGenre;}
  cancelAbandonedDraft();draft=null;receiptId="";returnReceiptId="";receiptScroll=0;homeListView=null;clearDraft();start("home");
  LinearLayout header=horizontal();pad(header,20,12,16,10);
  LinearLayout brand=vertical();add(brand,wordmark());TextView cinema=text("C I N E M A",10,ACCENT,true);cinema.setIncludeFontPadding(false);pad(cinema,2,4,0,0);add(brand,cinema);
  header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
  FrameLayout filter=new FrameLayout(this);filter.addView(menuIcon("filter",MUTED),new FrameLayout.LayoutParams(dp(23),dp(23),Gravity.CENTER));filter.setContentDescription("Genre filter");filter.setFocusable(true);filter.setOnClickListener(v->genreDialog());header.addView(filter,new LinearLayout.LayoutParams(dp(44),dp(44)));
  View settings=iconButton("⚙","Cinema options",this::backupMenu);settings.setBackground(shape(PANEL,24,LINE));header.addView(settings,new LinearLayout.LayoutParams(dp(44),dp(44)));add(root,header);
  LinearLayout intro=horizontal();pad(intro,20,3,20,13);LinearLayout title=vertical();
  LocalDate now=LocalDate.now();String caption=now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d",Locale.US)).toUpperCase(Locale.US);
  TextView small=text(caption,11,MUTED,true);small.setLetterSpacing(.055f);add(title,small);
  String heading=homeMode.equals("showtimes")?"Movie night.":homeMode.equals("receipts")?"Receipts":"Movies";
  TextView h=text(heading,25,WHITE,true);h.setLetterSpacing(-.035f);add(title,h);
  if(!activeGenre.equals(ALL)){TextView genre=text(activeGenre+"  ›",12,ACCENT,true);genre.setOnClickListener(v->genreDialog());add(title,genre);}
  intro.addView(title,new LinearLayout.LayoutParams(0,-2,1));
  if(homeMode.equals("showtimes")){
   LinearLayout date=vertical();date.setGravity(Gravity.CENTER);date.setBackground(shape(PANEL2,13,0));pad(date,12,6,12,6);
   TextView month=text(now.format(DateTimeFormatter.ofPattern("MMM",Locale.US)).toUpperCase(Locale.US),11,ACCENT,true);month.setGravity(Gravity.CENTER);month.setIncludeFontPadding(false);add(date,month);
   TextView num=text(String.valueOf(now.getDayOfMonth()),23,WHITE,true);num.setGravity(Gravity.CENTER);num.setIncludeFontPadding(false);add(date,num);intro.addView(date);
  }add(root,intro);
  FrameLayout frame=new FrameLayout(this);root.addView(frame,new LinearLayout.LayoutParams(-1,0,1));
  final boolean library=homeMode.equals("movies"),history=homeMode.equals("receipts");
  ArrayList<Movie> filtered=new ArrayList<>();
  for(Movie m:movies)if(visible(m)&&(!homeMode.equals("showtimes")||upcoming(m)))filtered.add(m);
  filtered.sort(screeningOrder());
  List<CinemaCollection.Film> films=library?CinemaCollection.group(filtered):Collections.emptyList();
  List<ReceiptHistory.Entry> receipts=new ArrayList<>();
  if(history)for(ReceiptHistory.Entry entry:receiptHistory.ordered())if(visible(entry.movie))receipts.add(entry);
  int itemCount=history?receipts.size():library?films.size():filtered.size();
  if(itemCount==0){
   LinearLayout empty=vertical();empty.setGravity(Gravity.CENTER);pad(empty,24,20,24,30);ScrollView guide=scroller(empty);guide.setFillViewport(true);frame.addView(guide,new FrameLayout.LayoutParams(-1,-1));
   String emptyHeading=history?"No receipts":library?"No movies":"No upcoming showtimes";
   TextView emptyTitle=text(emptyHeading,23,WHITE,true);emptyTitle.setGravity(Gravity.CENTER);add(empty,emptyTitle);space(empty,10);
   String help=history?"Your purchased screening receipts will appear here.":library?"Add movies to build your collection.":"Schedule a movie to see your next showtime.";
   if(!activeGenre.equals(ALL))help="No results for "+activeGenre+". Choose another genre.";
   TextView detail=text(help,15,MUTED,false);detail.setGravity(Gravity.CENTER);add(empty,detail);space(empty,18);
   add(empty,button(!activeGenre.equals(ALL)?"Clear genre filter":movies.isEmpty()||library?"Add a movie":"Browse movies",true,()->{if(!activeGenre.equals(ALL)){activeGenre=ALL;persist();home();}else if(movies.isEmpty()||library)addMovieDialog();else selectHomeMode("movies");}));
  }else{
   ListView list=new ListView(this);list.setDivider(null);list.setDividerHeight(0);pad(list,17,0,17,12);list.setClipToPadding(false);list.setCacheColorHint(Color.TRANSPARENT);list.setSelector(new ColorDrawable(Color.TRANSPARENT));
   list.setAdapter(new BaseAdapter(){
    public int getCount(){return itemCount;}
    public Object getItem(int position){return history?receipts.get(position):library?films.get(position):filtered.get(position);}
    public long getItemId(int position){return position;}
    public int getViewTypeCount(){return 5;}
    public int getItemViewType(int position){return library?3:history?4:position==0?0:position==1?1:2;}
    public View getView(int position,View convert,ViewGroup parent){
     if(history){ReceiptHistoryRow row=convert instanceof ReceiptHistoryRow?(ReceiptHistoryRow)convert:new ReceiptHistoryRow();row.bind(receipts.get(position));return row;}
     if(library){CollectionRow row=convert instanceof CollectionRow?(CollectionRow)convert:new CollectionRow();CinemaCollection.Film film=films.get(position);if(!hasImage(film.representative.poster))requestPoster(film.representative,false,false);row.bind(film);return row;}
     Movie movie=filtered.get(position);if(!hasImage(movie.poster))requestPoster(movie,false,false);
     if(position==0){FeaturedScreening featured=convert instanceof FeaturedScreening?(FeaturedScreening)convert:new FeaturedScreening();featured.bind(movie);return featured;}
     MovieRow row=convert instanceof MovieRow?(MovieRow)convert:new MovieRow(position==1);row.bind(movie);return row;
    }
   });
   homeListView=list;frame.addView(list,new FrameLayout.LayoutParams(-1,-1));list.setSelectionFromTop(Math.min(homePosition,itemCount-1),homeOffset);
  }
  View rule=new View(this);rule.setBackgroundColor(LINE);root.addView(rule,new LinearLayout.LayoutParams(-1,dp(1)));
  LinearLayout nav=horizontal();nav.setBackgroundColor(PANEL);pad(nav,5,1,5,1);
  nav.addView(homeTab("Showtimes","calendar",homeMode.equals("showtimes"),false,()->selectHomeMode("showtimes")),new LinearLayout.LayoutParams(0,-2,1));
  nav.addView(homeTab("Movies","poster",homeMode.equals("movies"),false,()->selectHomeMode("movies")),new LinearLayout.LayoutParams(0,-2,1));
  nav.addView(homeTab("Receipts","receipt",homeMode.equals("receipts"),false,()->selectHomeMode("receipts")),new LinearLayout.LayoutParams(0,-2,1));
  nav.addView(homeTab("Add movie","add",false,true,this::addMovieDialog),new LinearLayout.LayoutParams(0,-2,1));add(root,nav);
 }
 private FrameLayout homePoster(){
  FrameLayout poster=new FrameLayout(this);poster.setBackground(shape(PANEL2,6,0));poster.setClipToOutline(true);
  poster.addView(ticketIcon(MUTED),new FrameLayout.LayoutParams(dp(27),dp(23),Gravity.CENTER));
  ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);poster.addView(image,new FrameLayout.LayoutParams(-1,-1));return poster;
 }
 private void bindHomePoster(FrameLayout poster,Movie m,int w,int h){
  ImageView image=(ImageView)poster.getChildAt(1);
  if(!Objects.equals(poster.getTag(),m.poster)){poster.setTag(m.poster);imageLoader.load(image,m.poster,w,h);}
  wireMovieHold(poster,m);poster.setContentDescription("Expand "+m.title+" poster");
  poster.setOnClickListener(v->{if(hasImage(m.poster))PosterViewer.show(this,poster,m,imageLoader);else toast("No poster available");});
 }
 private View receiptSeam(int color){
  return new View(this){final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);@Override protected void onDraw(Canvas c){paint.setColor(color);paint.setStrokeWidth(dp(1));float x=getWidth()/2f;for(int y=dp(7);y<getHeight()-dp(4);y+=dp(7))c.drawLine(x,y,x,y+dp(4),paint);}};
 }
 private final class FeaturedScreening extends LinearLayout{
  final FrameLayout poster;final LinearLayout shell,copy,ticket,receipt;final TextView status,title,meta,date,time,notice;
  FeaturedScreening(){
   super(MainActivity.this);setOrientation(VERTICAL);pad(this,0,0,0,12);setLayoutParams(new AbsListView.LayoutParams(-1,-2));
   shell=vertical();shell.setBackground(shape(0xff251a24,17,0xff51333d));shell.setClipToOutline(true);add(this,shell);
   LinearLayout hero=horizontal();hero.setGravity(Gravity.CENTER_VERTICAL);pad(hero,15,13,13,13);
   copy=vertical();pad(copy,0,1,11,1);hero.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
   status=text("",11,ACCENT,true);status.setBackground(shape(0xff4c2d29,12,0));pad(status,9,5,9,5);copy.addView(status,new LinearLayout.LayoutParams(-2,-2));space(copy,10);
   title=text("",28,WHITE,true);title.setLetterSpacing(-.045f);title.setMaxLines(4);title.setEllipsize(TextUtils.TruncateAt.END);add(copy,title);space(copy,5);
   meta=text("",12,MUTED,false);add(copy,meta);
   poster=homePoster();hero.addView(poster,new LinearLayout.LayoutParams(dp(112),dp(168)));add(shell,hero);
   ticket=horizontal();ticket.setBackgroundColor(RECEIPT_PAPER);pad(ticket,15,12,12,12);
   LinearLayout details=vertical();ticket.addView(details,new LinearLayout.LayoutParams(0,-2,1));
   date=text("",11,RECEIPT_MUTED,true);date.setLetterSpacing(.045f);add(details,date);
   time=text("",23,RECEIPT_INK,true);time.setLetterSpacing(-.035f);add(details,time);
   notice=text("",11,RECEIPT_MUTED,false);add(details,notice);
   ticket.addView(receiptSeam(RECEIPT_RULE),new LinearLayout.LayoutParams(dp(12),-1));
   receipt=vertical();receipt.setGravity(Gravity.CENTER);pad(receipt,8,5,6,5);receipt.setMinimumHeight(dp(54));
   receipt.addView(menuIcon("receipt",RECEIPT_WINE),new LinearLayout.LayoutParams(dp(24),dp(24)));space(receipt,4);TextView r=text("Receipt",11,RECEIPT_INK,true);r.setGravity(Gravity.CENTER);add(receipt,r);
   ticket.addView(receipt,new LinearLayout.LayoutParams(dp(70),-2));add(shell,ticket);
  }
  void bind(Movie m){
   boolean today=LocalDate.now().toString().equals(m.date);status.setText(today?"●  TODAY":"●  NEXT SHOWTIME");title.setText(m.title);meta.setText(movieMeta(m));date.setText(shortDay(m).toUpperCase(Locale.US));time.setText(ReceiptFormat.time(m.minute));notice.setText(LocationChoices.label(m.location)+" · "+(m.reminderEnabled?"Reminder on":"Reminder off"));
   bindHomePoster(poster,m,dp(160),dp(240));wireMovieHold(ticket,m);wireMovieHold(receipt,m);receipt.setContentDescription("Open "+m.title+" receipt");wireMovieHold(copy,m);copy.setOnClickListener(v->openSaved(m));
  }
 }
 private final class MovieRow extends LinearLayout{
  final FrameLayout poster;final LinearLayout stub,admission,body;final TextView title,when,showtime,loc,meta;
  MovieRow(boolean section){
   super(MainActivity.this);setOrientation(VERTICAL);pad(this,0,0,0,9);setLayoutParams(new AbsListView.LayoutParams(-1,-2));
   if(section){LinearLayout line=horizontal();pad(line,2,8,2,10);line.addView(text("Coming up",19,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));TextView add=text("+ Add movie",12,ACCENT,true);pad(add,8,8,0,8);add.setOnClickListener(v->addMovieDialog());line.addView(add);add(this,line);}
   stub=horizontal();stub.setBackground(shape(PANEL,13,LINE));pad(stub,8,8,7,8);add(this,stub);
   poster=homePoster();stub.addView(poster,new LinearLayout.LayoutParams(dp(52),dp(78)));
   body=vertical();pad(body,11,0,6,0);stub.addView(body,new LinearLayout.LayoutParams(0,-2,1));
   when=text("",11,ACCENT,true);add(body,when);space(body,3);
   title=text("",15,WHITE,true);title.setMaxLines(3);title.setEllipsize(TextUtils.TruncateAt.END);add(body,title);space(body,3);
   meta=text("",11,MUTED,false);meta.setMaxLines(2);add(body,meta);loc=text("",11,MUTED,false);loc.setMaxLines(2);add(body,loc);
   stub.addView(receiptSeam(LINE),new LinearLayout.LayoutParams(dp(10),-1));
   admission=vertical();admission.setGravity(Gravity.CENTER);admission.setMinimumHeight(dp(70));pad(admission,3,5,2,5);
   showtime=text("",12,WHITE,true);showtime.setGravity(Gravity.CENTER);add(admission,showtime);space(admission,4);
   admission.addView(menuIcon("receipt",ACCENT),new LinearLayout.LayoutParams(dp(19),dp(19)));space(admission,3);
   TextView r=text("Receipt",10,MUTED,false);r.setGravity(Gravity.CENTER);add(admission,r);
   stub.addView(admission,new LinearLayout.LayoutParams(dp(69),-2));
  }
  @Override protected void onMeasure(int w,int h){
   int width=MeasureSpec.getSize(w);int size=2*Math.round(Math.min(dp(56),width*.16f)/2f);poster.getLayoutParams().width=size;poster.getLayoutParams().height=size*3/2;super.onMeasure(w,h);
  }
  void bind(Movie m){
   title.setText(m.title.isEmpty()?"Movie":m.title);when.setText(shortDay(m));showtime.setText(ReceiptFormat.time(m.minute));meta.setText(movieMeta(m));loc.setText(LocationChoices.label(m.location));
   bindHomePoster(poster,m,dp(100),dp(150));wireMovieHold(stub,m);wireMovieHold(admission,m);stub.setContentDescription("Open "+m.title+" receipt");admission.setContentDescription("Receipt for "+m.title);wireMovieHold(body,m);body.setOnClickListener(v->openSaved(m));
  }
 }
 private final class CollectionRow extends LinearLayout {
  final FrameLayout poster;final TextView title,meta,genre,description,count;final LinearLayout body,card;
  CollectionRow(){
   super(MainActivity.this);setOrientation(VERTICAL);pad(this,0,0,0,10);setLayoutParams(new AbsListView.LayoutParams(-1,-2));
   card=horizontal();card.setGravity(Gravity.CENTER_VERTICAL);card.setBackground(shape(PANEL,13,LINE));pad(card,10,10,10,10);add(this,card);
   poster=homePoster();card.addView(poster,new LinearLayout.LayoutParams(dp(76),dp(114)));
   body=vertical();pad(body,12,0,6,0);card.addView(body,new LinearLayout.LayoutParams(0,-2,1));
   title=text("",17,WHITE,true);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);add(body,title);
   meta=text("",12,ACCENT,false);add(body,meta);genre=text("",11,MUTED,false);genre.setMaxLines(1);genre.setEllipsize(TextUtils.TruncateAt.END);add(body,genre);
   description=text("",12,MUTED,false);description.setMaxLines(2);description.setEllipsize(TextUtils.TruncateAt.END);add(body,description);
   count=text("",11,ACCENT,true);add(body,count);card.addView(text("›",23,MUTED,false));
  }
  void bind(CinemaCollection.Film film){
   Movie movie=film.representative;title.setText(movie.title);meta.setText(movieMeta(movie));genre.setText(movie.genre);genre.setVisibility(movie.genre.isEmpty()?View.GONE:View.VISIBLE);
   description.setText(movie.description);description.setVisibility(movie.description.isEmpty()?View.GONE:View.VISIBLE);int n=film.screenings.size();count.setText(n+" saved "+(n==1?"screening":"screenings"));
   bindHomePoster(poster,movie,dp(152),dp(228));poster.setOnLongClickListener(v->{movieCollectionDetails(film);return true;});
   card.setContentDescription("Movie details for "+movie.title);card.setOnClickListener(v->movieCollectionDetails(film));body.setOnClickListener(v->movieCollectionDetails(film));card.setFocusable(true);
  }
 }
 private void movieCollectionDetails(CinemaCollection.Film film){
  Movie m=film.representative;LinearLayout content=vertical();final Dialog[] dialog={null};
  LinearLayout header=horizontal();header.setGravity(Gravity.TOP);FrameLayout image=art(m.poster,m.title);header.addView(image,new LinearLayout.LayoutParams(dp(95),dp(143)));image.setOnClickListener(v->{if(hasImage(m.poster))PosterViewer.show(this,image,m,imageLoader);});
  LinearLayout labels=vertical();pad(labels,12,0,0,0);add(labels,text(m.title,22,WHITE,true));add(labels,text(movieMeta(m),13,ACCENT,true));if(!m.genre.isEmpty())add(labels,text(m.genre,13,MUTED,false));header.addView(labels,new LinearLayout.LayoutParams(0,-2,1));add(content,header);space(content,12);
  if(!m.description.isEmpty())add(content,text(m.description,15,WHITE,false));space(content,16);
  add(content,button("Schedule another showtime",true,()->{dialog[0].dismiss();Movie next=new Movie(m.json());next.id=UUID.randomUUID().toString();next.date="";next.minute=-1;next.tickets=new int[]{0,0,0};initDraft(next);}));space(content,14);
  add(content,text("Saved screenings",17,WHITE,true));space(content,8);
  List<Movie> screenings=new ArrayList<>(film.screenings);screenings.sort(screeningOrder().reversed());
  for(Movie screening:screenings)menuItem(content,"calendar",shortDay(screening)+" · "+ReceiptFormat.time(screening.minute),LocationChoices.label(screening.location),WHITE,()->{dialog[0].dismiss();openSaved(screening);});
  dialog[0]=sheet(content,button("Close",false,()->dialog[0].dismiss()));
 }
 private String receiptHistoryDate(ReceiptHistory.Entry entry){
  if(entry.issuedAt<=0)return "SCREENING · "+LocalDate.parse(entry.movie.date).format(DateTimeFormatter.ofPattern("MMM d, uuuu",Locale.US)).toUpperCase(Locale.US);
  return "ISSUED · "+Instant.ofEpochMilli(entry.issuedAt).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MMM d, uuuu",Locale.US)).toUpperCase(Locale.US);
 }
 private final class ReceiptHistoryRow extends LinearLayout {
  final TextView issued,title,showtime,guests;final LinearLayout paper;
  ReceiptHistoryRow(){
   super(MainActivity.this);setOrientation(VERTICAL);pad(this,0,0,0,10);setLayoutParams(new AbsListView.LayoutParams(-1,-2));
   paper=horizontal();paper.setBackground(shape(RECEIPT_PAPER,9,0));pad(paper,14,12,14,12);add(this,paper);
   paper.addView(menuIcon("receipt",RECEIPT_WINE),new LinearLayout.LayoutParams(dp(28),dp(28)));
   LinearLayout details=vertical();pad(details,12,0,10,0);paper.addView(details,new LinearLayout.LayoutParams(0,-2,1));
   issued=text("",10,RECEIPT_MUTED,true);add(details,issued);title=text("",17,RECEIPT_INK,true);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);add(details,title);
   showtime=text("",12,RECEIPT_MUTED,false);add(details,showtime);guests=text("",12,RECEIPT_WINE,true);add(details,guests);
   paper.addView(text("›",24,RECEIPT_WINE,true));paper.setFocusable(true);
  }
  void bind(ReceiptHistory.Entry entry){Movie m=entry.movie;issued.setText(receiptHistoryDate(entry));title.setText(m.title);showtime.setText(screeningLabel(m));guests.setText(m.count()+" "+(m.count()==1?"guest":"guests"));paper.setContentDescription("View receipt for "+m.title);paper.setOnClickListener(v->{receiptScroll=0;renderReceipt(receiptMovie(m.id));});}
 }
 private FrameLayout art(String file,String title){FrameLayout frame=new FrameLayout(this);bindArt(frame,file,title,ImageView.ScaleType.FIT_CENTER);return frame;}
 private void bindArt(FrameLayout f,String file,String title,ImageView.ScaleType scale){
  f.removeAllViews();GradientDrawable artBackground=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff50332d,0xff241923,0xff121014});artBackground.setCornerRadius(dp(8));f.setBackground(artBackground);
  LinearLayout placeholder=vertical();placeholder.setGravity(Gravity.CENTER);pad(placeholder,12,12,12,12);placeholder.addView(ticketIcon(MUTED),new LinearLayout.LayoutParams(dp(48),dp(36)));space(placeholder,12);TextView t=text(title.isEmpty()?"Movie":title,18,WHITE,true);t.setGravity(Gravity.CENTER);t.setMaxLines(4);add(placeholder,t);f.addView(placeholder,new FrameLayout.LayoutParams(-1,-1));
  if(file!=null&&!file.isEmpty()){ImageView iv=new ImageView(this);iv.setScaleType(scale);f.addView(iv,new FrameLayout.LayoutParams(-1,-1));iv.post(()->{if(iv.getParent()==f)imageLoader.load(iv,file,Math.max(dp(80),iv.getWidth()),Math.max(dp(80),iv.getHeight()));});}
 }
 /** A full-height, keyboard-resizable genre sheet keeps search and Add
  * genre visible while the alphabetized list scrolls independently. */
 private void genreDialog(){
  if(genreMenu!=null&&genreMenu.isShowing())return;
  Dialog dialog=new Dialog(this);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
  LinearLayout surface=vertical();surface.setBackground(shape(PANEL,24,LINE));pad(surface,16,10,16,16);
  surface.setFocusableInTouchMode(true);
  View handle=new View(this);handle.setBackground(shape(0xff6a747e,4,0));
  LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(dp(36),dp(4));hp.gravity=Gravity.CENTER_HORIZONTAL;surface.addView(handle,hp);space(surface,9);
  LinearLayout header=horizontal();pad(header,4,0,0,6);
  header.addView(text("Genre",25,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
  header.addView(iconButton("×","Close genre menu",dialog::dismiss),new LinearLayout.LayoutParams(dp(42),dp(42)));add(surface,header);
  LinearLayout searchBox=horizontal();searchBox.setBackground(shape(BG,14,LINE));pad(searchBox,13,0,8,0);
  searchBox.addView(menuIcon("search",MUTED),new LinearLayout.LayoutParams(dp(22),dp(22)));
  EditText search=editField("Search genres","",false);search.setBackgroundColor(Color.TRANSPARENT);pad(search,12,10,8,10);
  search.setMinHeight(dp(48));search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);searchBox.addView(search,new LinearLayout.LayoutParams(0,-2,1));
  TextView clear=iconButton("×","Clear search",()->search.setText(""));clear.setTextSize(22);clear.setMinWidth(0);clear.setMinHeight(0);clear.setVisibility(View.GONE);searchBox.addView(clear,new LinearLayout.LayoutParams(dp(34),dp(40)));
  add(surface,searchBox);space(surface,12);

  FrameLayout listArea=new FrameLayout(this);surface.addView(listArea,new LinearLayout.LayoutParams(-1,0,1));
  ListView list=new ListView(this);list.setDivider(null);list.setDividerHeight(0);list.setCacheColorHint(Color.TRANSPARENT);list.setSelector(new ColorDrawable(Color.TRANSPARENT));list.setVerticalScrollBarEnabled(false);
  listArea.addView(list,new FrameLayout.LayoutParams(-1,-1));
  TextView empty=text("No matching genres",15,MUTED,false);empty.setGravity(Gravity.CENTER);pad(empty,10,12,10,12);listArea.addView(empty,new FrameLayout.LayoutParams(-1,-1));list.setEmptyView(empty);
  GenreAdapter adapter=new GenreAdapter();list.setAdapter(adapter);
  list.setOnItemClickListener((p,v,position,id)->{
   GenreChoices.Row row=adapter.getItem(position);if(row==null)return;
   activeGenre=row.name;dialog.dismiss();persist();home();
  });
  search.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int c,int f){}
   public void onTextChanged(CharSequence s,int a,int before,int c){clear.setVisibility(s.length()==0?View.GONE:View.VISIBLE);adapter.query=s.toString();adapter.refresh();list.setSelection(0);}
   public void afterTextChanged(Editable e){}
  });
  search.setOnEditorActionListener((view,action,event)->{
   if(action==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(search.getWindowToken(),0);search.clearFocus();return true;}return false;
  });

  space(surface,10);LinearLayout footer=horizontal();pad(footer,14,10,14,10);footer.setMinimumHeight(dp(54));
  footer.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),shape(ACCENT,15,0),null));footer.setGravity(Gravity.CENTER_VERTICAL);
  footer.addView(menuIcon("add",BG),new LinearLayout.LayoutParams(dp(25),dp(25)));
  TextView addGenre=text("Add genre",16,BG,true);pad(addGenre,10,0,0,0);footer.addView(addGenre,new LinearLayout.LayoutParams(0,-2,1));
  footer.setFocusable(true);footer.setClickable(true);footer.setContentDescription("Add a custom genre");
  footer.setOnClickListener(v->{String candidate=search.getText().toString().trim();dialog.dismiss();addGenreSheet(candidate);});add(surface,footer);

  genreMenu=dialog;genreAdapter=adapter;
  dialog.setOnDismissListener(d->{if(genreMenu==dialog){genreMenu=null;genreAdapter=null;}});
  dialog.setContentView(surface);surface.requestFocus();
  Window window=dialog.getWindow();
  if(window!=null){
   window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));window.setGravity(Gravity.BOTTOM);window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
   WindowManager.LayoutParams p=window.getAttributes();p.dimAmount=.65f;window.setAttributes(p);window.setNavigationBarColor(BG);
   window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
  }
  dialog.setCanceledOnTouchOutside(true);dialog.show();if(window!=null)window.setLayout(-1,Math.round(getResources().getDisplayMetrics().heightPixels*.84f));
 }
 private final class GenreAdapter extends BaseAdapter {
  private List<GenreChoices.Row> rows=Collections.emptyList();String query="";
  GenreAdapter(){refresh();}
  void refresh(){
   List<String> movieGenres=new ArrayList<>();for(Movie movie:movies)movieGenres.add(movie.genre);
   rows=GenreChoices.rows(genres,movieGenres,query,activeGenre);notifyDataSetChanged();
  }
  @Override public int getCount(){return rows.size();}
  @Override public GenreChoices.Row getItem(int position){return position>=0&&position<rows.size()?rows.get(position):null;}
  @Override public long getItemId(int position){return position;}
  @Override public View getView(int position,View convert,ViewGroup parent){
   GenreRowView cell;
   if(convert instanceof GenreRowView)cell=(GenreRowView)convert;else cell=new GenreRowView();
   cell.bind(getItem(position));return cell;
  }
 }
 private final class GenreRowView extends LinearLayout{
  private final LinearLayout row;private final FrameLayout marker;private final TextView name,count;
  GenreRowView(){
   super(MainActivity.this);setOrientation(LinearLayout.VERTICAL);setLayoutParams(new AbsListView.LayoutParams(-1,-2));pad(this,0,0,0,6);
   row=horizontal();pad(row,14,10,14,10);row.setMinimumHeight(dp(53));
   marker=new FrameLayout(MainActivity.this);row.addView(marker,new LinearLayout.LayoutParams(dp(24),dp(24)));
   name=text("",16,WHITE,true);pad(name,12,0,10,0);row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
   count=text("",14,ACCENT,true);count.setGravity(Gravity.CENTER);count.setMinWidth(dp(33));pad(count,10,2,10,2);row.addView(count,new LinearLayout.LayoutParams(-2,-2));
   add(this,row);
  }
  void bind(GenreChoices.Row entry){
   if(entry==null)return;
   boolean chosen=entry.selected;
   row.setBackground(shape(chosen?0xff4a3028:PANEL2,13,chosen?ACCENT:0));marker.removeAllViews();
   View icon;
   if(chosen)icon=menuIcon("check",ACCENT);
   else{icon=new View(MainActivity.this);icon.setBackground(shape(Color.TRANSPARENT,20,0xff606a75));}
   int size=dp(chosen?24:16);marker.addView(icon,new FrameLayout.LayoutParams(size,size,Gravity.CENTER));
   name.setText(entry.name);name.setTextColor(chosen?ACCENT:WHITE);
   count.setText(Integer.toString(entry.count));count.setTextColor(chosen?BG:ACCENT);count.setBackground(shape(chosen?ACCENT:0xff304543,14,0));count.setVisibility(entry.showCount()?View.VISIBLE:View.GONE);
   setContentDescription(entry.name+(entry.showCount()?", "+entry.count+" saved "+(entry.count==1?"movie":"movies"):"")+(chosen?", selected":""));
  }
 }
 private void addGenreSheet(String candidate){
  final Dialog[] dlg={null};
  LinearLayout box=vertical();LinearLayout header=horizontal();pad(header,3,0,0,8);
  header.addView(text("Add genre",23,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
  header.addView(iconButton("×","Close add genre",()->{if(dlg[0]!=null)dlg[0].dismiss();}),new LinearLayout.LayoutParams(dp(42),dp(42)));add(box,header);
  EditText name=editField("Genre name",candidate,false);name.setBackground(shape(PANEL2,14,LINE));pad(name,15,12,15,12);name.setMinHeight(dp(56));name.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);name.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);add(box,name);space(box,12);
  Runnable submit=()->{
   String value=GenreChoices.canonical(genres,name.getText().toString());
   if(value.isEmpty()){name.setError("Enter a genre name");return;}
   if(!ALL.equals(value))addUnique(genres,value);sortGenres();activeGenre=value;dlg[0].dismiss();persist();home();
  };
  add(box,button("Add genre",true,submit));
  name.setOnEditorActionListener((v,action,event)->{if(action==android.view.inputmethod.EditorInfo.IME_ACTION_DONE){submit.run();return true;}return false;});
  dlg[0]=sheet(box);Window w=dlg[0].getWindow();if(w!=null)w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
  name.requestFocus();name.setSelection(name.length());name.post(()->{if(dlg[0].isShowing())((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(name,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);});
 }
 private void wireMovieHold(View v,Movie m){v.setFocusable(true);v.setClickable(true);v.setOnClickListener(w->openReceipt(m));v.setOnLongClickListener(w->{savedMenu(m);return true;});}
 // Digital screening receipt: separate from the editable showtime draft.
 private static final int RECEIPT_PAPER=0xfff3e3c9,RECEIPT_INK=0xff30201b,RECEIPT_MUTED=0xff76594b,RECEIPT_WINE=0xff8a4937,RECEIPT_RULE=0xffc0a995;
 private void openReceipt(Movie movie){
  Movie saved=savedById(movie.id);if(saved==null){home();return;}
  receiptScroll=0;renderReceipt(saved);if(foreground){clockHandler.removeCallbacks(metadataRetryTick);clockHandler.post(metadataRetryTick);}
 }
 private boolean receiptShareBusy=false;
 private final ExecutorService receiptSharePool=Executors.newSingleThreadExecutor();
 private Movie receiptMovie(String id){
  ReceiptHistory.Entry entry=receiptHistory.find(id);if(entry==null)return savedById(id);
  Movie snapshot=new Movie(entry.movie.json());snapshot.receiptCodeId=entry.sourceId;Movie source=savedById(entry.sourceId);
  if(source!=null&&CinemaCollection.same(snapshot,source)){Importer.fillDetails(snapshot,Importer.detailsOf(source));if(!hasImage(snapshot.poster))snapshot.poster=source.poster;}
  return snapshot;
 }
 private void renderReceipt(Movie m){
  if(m==null){home();return;}boolean archived=receiptHistory.find(m.id)!=null;
  cancelAbandonedDraft();draft=null;clearDraft();receiptId=m.id;metadataFollowId=archived?"":m.id;returnReceiptId="";start("receipt");if(!archived)requestMetadata(m,false);
  LinearLayout bar=horizontal();pad(bar,12,8,14,8);
  bar.addView(iconButton("‹",archived?"Back to Receipts":"Back to Movies",()->home()),new LinearLayout.LayoutParams(dp(44),dp(48)));
  bar.addView(text("Receipt",27,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
  TextView share=button("Share",false,()->{});share.setContentDescription("Share receipt");
  share.setTextColor(ACCENT);share.setEnabled(!receiptShareBusy);
  LinearLayout.LayoutParams shareParams=new LinearLayout.LayoutParams(-2,dp(44));shareParams.setMargins(dp(4),0,dp(4),0);bar.addView(share,shareParams);
  if(!archived)bar.addView(iconButton("⋯","Movie options",()->{Movie current=savedById(receiptId);if(current!=null)savedMenu(current);}),new LinearLayout.LayoutParams(dp(48),dp(48)));add(root,bar);
  LinearLayout outer=vertical();outer.setGravity(Gravity.CENTER_HORIZONTAL);pad(outer,16,8,16,30);
  receiptView=scroller(outer);root.addView(receiptView,new LinearLayout.LayoutParams(-1,0,1));
  int width=Math.max(1,Math.min(dp(520),SafeArea.contentWidth(this)-dp(32)));
  LinearLayout paper=buildReceiptPaper(m,width);
  View slot=new View(this);slot.setBackground(shape(PANEL2,6,LINE));outer.addView(slot,new LinearLayout.LayoutParams(width,dp(12)));
  outer.addView(paper,new LinearLayout.LayoutParams(width,-2));
  share.setOnClickListener(v->{
   if(receiptShareBusy)return;
   Movie current=receiptMovie(m.id);if(current==null||!"receipt".equals(stage)||!m.id.equals(receiptId))return;
   receiptShareBusy=true;share.setEnabled(false);
   String plain=ReceiptFormat.shareText(current.title,current.date,current.minute,current.location,current.tickets);
   String styled=ReceiptFormat.shareHtml(current.title,current.date,current.minute,current.location,current.tickets);
   String subject=ReceiptFormat.shareSubject(current.title,current.date,current.minute);
   String alarm=current.reminderEnabled?MovieReminders.soundName(this,current.reminderSound)+" · "+(current.reminderLoop?"Repeat sound":"Play once"):"Off";
   ReceiptImage.Data export=new ReceiptImage.Data(current,alarm);
   ReceiptSharing.share(this,export,subject,plain,styled,receiptSharePool,()->"receipt".equals(stage)&&m.id.equals(receiptId),()->{
    receiptShareBusy=false;share.setEnabled(true);
    // Metadata can refresh the receipt while the PNG is being written.
    View latest=root.findViewWithTag("receipt-share-button");if(latest!=null)latest.setEnabled(true);
   });
  });
  share.setTag("receipt-share-button");
  space(outer,16);
  outer.addView(button("Reprint receipt",false,()->{Movie current=receiptMovie(receiptId);if(current!=null){if(TicketPrinter.motionAllowed(this))printTickets(current,false);else toast("Animations are disabled in Android settings");}}),new LinearLayout.LayoutParams(width,-2));space(outer,8);
  if(!archived){TextView change=button("Change showtime",true,()->{Movie current=savedById(receiptId);if(current!=null)openSaved(current);});outer.addView(change,new LinearLayout.LayoutParams(width,-2));}
  final ScrollView shown=receiptView;int restore=receiptScroll;shown.post(()->shown.scrollTo(0,restore));
  if(!archived)requestArtwork(m,false);
 }
 private LinearLayout buildReceiptPaper(Movie m,int width){
  boolean archived=receiptHistory.find(m.id)!=null;
  LinearLayout paper=vertical();paper.setBackground(shape(RECEIPT_PAPER,12,0));paper.setElevation(dp(3));paper.setClipChildren(false);
  LinearLayout body=vertical();pad(body,19,20,19,8);add(paper,body);

  // Cinema mark, ink-on-paper hierarchy and an actual perforated divider.
  LinearLayout brand=horizontal();brand.setGravity(Gravity.CENTER);
  brand.addView(ticketIcon(RECEIPT_WINE),new LinearLayout.LayoutParams(dp(29),dp(23)));
  TextView wordmark=text("marquee.",27,RECEIPT_INK,true);wordmark.setLetterSpacing(-.065f);pad(wordmark,7,0,0,0);brand.addView(wordmark);add(body,brand);TextView brandSub=text("C I N E M A",10,RECEIPT_WINE,true);brandSub.setGravity(Gravity.CENTER);add(body,brandSub);
  space(body,13);
  // Give the movie name the entire receipt width. The old title column
  // had unused vertical space; the larger poster now shares its row with
  // the date, time and location instead of a sparse title-only column.
  TextView filmTitle=text(ReceiptFormat.value(m.title),24,RECEIPT_INK,true);filmTitle.setIncludeFontPadding(false);add(body,filmTitle);
  String compact=ReceiptFormat.compactMovieInfo(m.rating,m.duration);
  if(!compact.isEmpty()){space(body,5);TextView meta=text(compact,13,RECEIPT_MUTED,true);meta.setIncludeFontPadding(false);add(body,meta);}
  String release=MovieFormat.release(m.release);
  space(body,5);TextView genreLine=text("Genre: "+(m.genre.trim().isEmpty()?(archived?"Not available":"Finding genre…"):ReceiptFormat.value(m.genre)),13,RECEIPT_MUTED,true);genreLine.setIncludeFontPadding(false);add(body,genreLine);
  if(!release.isEmpty()){space(body,4);TextView details=text("Released "+release,13,RECEIPT_MUTED,false);details.setIncludeFontPadding(false);add(body,details);}
  space(body,12);receiptRule(body);space(body,12);

  LinearLayout film=horizontal();film.setGravity(Gravity.CENTER_VERTICAL);
  FrameLayout poster=art(m.poster,m.title);poster.setBackgroundColor(Color.TRANSPARENT);poster.setClipToOutline(false);
  // Preserve the complete artwork, including lettering near its edges.
  if(poster.getChildCount()>0&&poster.getChildAt(poster.getChildCount()-1) instanceof ImageView)((ImageView)poster.getChildAt(poster.getChildCount()-1)).setScaleType(ImageView.ScaleType.FIT_CENTER);
  int posterW=ReceiptFormat.posterWidth(width-dp(38),dp(12),dp(115));
  film.addView(poster,new LinearLayout.LayoutParams(posterW,Math.round(posterW*posterAspect(m.poster))));
  LinearLayout screening=vertical();screening.setGravity(Gravity.CENTER_VERTICAL);pad(screening,12,0,0,0);
  TextView section=text("SHOWTIME",12,RECEIPT_WINE,true);section.setLetterSpacing(.08f);section.setIncludeFontPadding(false);add(screening,section);
  space(screening,5);TextView date=text(ReceiptFormat.date(m.date),16,RECEIPT_INK,true);date.setIncludeFontPadding(false);add(screening,date);
  space(screening,4);TextView time=text(ReceiptFormat.time(m.minute),27,RECEIPT_INK,true);time.setIncludeFontPadding(false);add(screening,time);
  space(screening,12);TextView locLabel=text("LOCATION",11,RECEIPT_WINE,true);locLabel.setLetterSpacing(.08f);locLabel.setIncludeFontPadding(false);add(screening,locLabel);
  space(screening,4);TextView loc=text(LocationChoices.label(m.location),16,RECEIPT_INK,true);loc.setIncludeFontPadding(false);add(screening,loc);
  film.addView(screening,new LinearLayout.LayoutParams(0,-2,1));add(body,film);
  space(body,12);receiptRule(body);space(body,12);

  receiptPair(body,"Guests",String.valueOf(m.count()),true);space(body,8);
  receiptPair(body,"Adults",String.valueOf(m.tickets[0]),false);space(body,5);
  receiptPair(body,"Children",String.valueOf(m.tickets[1]),false);space(body,5);
  receiptPair(body,"Seniors",String.valueOf(m.tickets[2]),false);space(body,14);

  receiptRule(body);space(body,13);
  View barcode=new View(this){final Paint paint=new Paint();@Override protected void onDraw(Canvas canvas){TicketArt.drawBars(canvas,paint,new PrintStrip(m.receiptIdentity(),m.tickets).prefix,0,0,getWidth(),getHeight());}};LinearLayout.LayoutParams barcodeParams=new LinearLayout.LayoutParams(Math.min(dp(190),width-dp(50)),dp(34));barcodeParams.gravity=Gravity.CENTER;body.addView(barcode,barcodeParams);space(body,6);TextView footer=text("YOUR HOME CINEMA EXPERIENCE",10,RECEIPT_MUTED,true);footer.setGravity(Gravity.CENTER);add(body,footer);space(body,13);receiptRule(body);space(body,12);

  TextView about=text("ABOUT THE MOVIE",12,RECEIPT_WINE,true);about.setLetterSpacing(.08f);add(body,about);space(body,5);
  boolean hasDescription=MovieDetails.hasDescription(m.description);
  TextView description=text(hasDescription?m.description.trim():(metadataRunning(m)?"Finding movie description…":"Description not available yet."),15,hasDescription?RECEIPT_INK:RECEIPT_MUTED,false);description.setLineSpacing(dp(3),1);add(body,description);
  if(!hasDescription&&!archived){
   TextView enter=text("Add description",14,RECEIPT_WINE,true);pad(enter,0,10,0,10);enter.setOnClickListener(v->promptDescription(m,false));add(body,enter);
  }
  if(Importer.detailsOf(m).needsMore()){
   boolean searching=metadataRunning(m);
   TextView rest=text(searching?"Finding movie details…":"Some movie details are unavailable.",13,RECEIPT_MUTED,false);
   pad(rest,0,10,0,5);add(body,rest);
   if(!searching&&!archived){TextView retry=text("Retry movie details",14,RECEIPT_WINE,true);pad(retry,0,8,0,8);retry.setOnClickListener(v->requestMetadata(m,true));add(body,retry);}
  }
  space(body,12);
  // A physical receipt-inspired scalloped edge, created at the actual width.
  View edge=new View(this){private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   @Override protected void onDraw(Canvas c){p.setColor(BG);float step=dp(13),r=dp(4);for(float x=step/2;x<getWidth();x+=step)c.drawCircle(x,getHeight(),r,p);}
  };paper.addView(edge,new LinearLayout.LayoutParams(-1,dp(9)));
  return paper;
 }
 private Bitmap receiptPrintBitmap(Movie movie){
  int width=Math.max(1,Math.min(dp(520),SafeArea.contentWidth(this)-dp(32)));
  LinearLayout paper=buildReceiptPaper(movie,width);
  // Detached print layouts never execute the posted asynchronous image load.
  // Decode the saved poster before capturing the receipt.
  if(hasImage(movie.poster)){
   BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
   BitmapFactory.decodeFile(movie.poster,bounds);
   BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=1;
   while(Math.max(bounds.outWidth,bounds.outHeight)/opts.inSampleSize>Math.max(512,width*2))opts.inSampleSize*=2;
   Bitmap posterBitmap=BitmapFactory.decodeFile(movie.poster,opts);
   if(posterBitmap!=null)fillPrintPoster(paper,posterBitmap);
  }
  paper.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
  int height=Math.max(1,paper.getMeasuredHeight());paper.layout(0,0,width,height);
  Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);paper.draw(new Canvas(bitmap));return bitmap;
 }
 private boolean fillPrintPoster(View view,Bitmap bitmap){
  if(view instanceof ImageView){((ImageView)view).setImageBitmap(bitmap);return true;}
  if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)if(fillPrintPoster(group.getChildAt(i),bitmap))return true;}
  return false;
 }
 private void receiptPair(LinearLayout box,String label,String value,boolean bold){
  LinearLayout row=horizontal();row.setGravity(Gravity.TOP);
  TextView left=text(label,14,RECEIPT_INK,bold);left.setIncludeFontPadding(false);row.addView(left,new LinearLayout.LayoutParams(0,-2,1));
  if(!value.isEmpty()){
   TextView right=text(value,14,bold?RECEIPT_WINE:RECEIPT_INK,bold||"FREE".equals(value));right.setGravity(Gravity.END);right.setIncludeFontPadding(false);pad(right,10,0,0,0);row.addView(right,new LinearLayout.LayoutParams(0,-2,1.35f));
  }add(box,row);
 }
 private void receiptRule(LinearLayout box){
  View rule=new View(this){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);@Override protected void onDraw(Canvas c){p.setColor(RECEIPT_RULE);p.setStrokeWidth(dp(1));p.setStyle(Paint.Style.STROKE);p.setPathEffect(new DashPathEffect(new float[]{dp(4),dp(4)},0));c.drawLine(0,getHeight()/2f,getWidth(),getHeight()/2f,p);}};
  box.addView(rule,new LinearLayout.LayoutParams(-1,dp(2)));
 }
 private void refreshReceipt(String movieId){
  if(!"receipt".equals(stage)||!receiptId.equals(movieId))return;Movie current=receiptMovie(receiptId);
  if(current==null){home();return;}
  receiptScroll=receiptView==null?receiptScroll:receiptView.getScrollY();renderReceipt(current);
 }
 private void backFromShowtimes(){
  new AlertDialog.Builder(this).setTitle("Leave showtimes?").setMessage("Discard the unfinished screening?").setNegativeButton("Keep editing",null).setPositiveButton("Discard",(d,w)->{Movie previous=savedById(returnReceiptId);if(previous!=null)openReceipt(previous);else home();}).show();
 }
 private Movie savedById(String id){for(Movie m:movies)if(m.id.equals(id))return m;return null;}
 private String screeningLabel(Movie m){
  try{return LocalDate.parse(m.date).format(DateTimeFormatter.ofPattern("EEE, MMM d, uuuu",Locale.US))+" · "+Schedule.time(m.minute)+(m.location.isEmpty()?"":" · "+m.location);}catch(Exception ex){return m.location;}
 }
 private Dialog sheet(LinearLayout content){return sheet(content,null);}
 private Dialog sheet(LinearLayout content,View footer){
  Dialog d=new Dialog(this);d.requestWindowFeature(Window.FEATURE_NO_TITLE);
  LinearLayout surface=vertical();surface.setBackground(shape(PANEL,24,LINE));pad(surface,16,10,16,16);
  View handle=new View(this);handle.setBackground(shape(0xff6a747e,4,0));LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(dp(36),dp(4));hp.gravity=Gravity.CENTER_HORIZONTAL;surface.addView(handle,hp);space(surface,12);
  ScrollView sc=new ScrollView(this){@Override protected void onMeasure(int w,int h){int limit=(int)(getResources().getDisplayMetrics().heightPixels*(footer==null?.79f:.66f));if(MeasureSpec.getMode(h)!=MeasureSpec.UNSPECIFIED)limit=Math.min(limit,MeasureSpec.getSize(h));super.onMeasure(w,MeasureSpec.makeMeasureSpec(limit,MeasureSpec.AT_MOST));}};
  sc.setVerticalScrollBarEnabled(false);sc.setClipToPadding(false);sc.addView(content,new ScrollView.LayoutParams(-1,-2));surface.addView(sc,new LinearLayout.LayoutParams(-1,-2));
  if(footer!=null){space(surface,12);surface.addView(footer,new LinearLayout.LayoutParams(-1,-2));}
  d.setContentView(surface);Window window=d.getWindow();
  if(window!=null){window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));window.setGravity(Gravity.BOTTOM);window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);WindowManager.LayoutParams p=window.getAttributes();p.dimAmount=.65f;window.setAttributes(p);window.setNavigationBarColor(BG);}
  d.setCanceledOnTouchOutside(true);d.show();if(window!=null)window.setLayout(-1,-2);return d;
 }
 private void movieSheetHeader(LinearLayout box,Movie movie,String heading){
  if(!heading.isEmpty()){TextView h=text(heading,21,WHITE,true);pad(h,3,0,0,12);add(box,h);}
  LinearLayout header=horizontal();pad(header,5,3,4,12);
  FrameLayout image=art(movie.poster,movie.title);image.setBackground(shape(PANEL2,8,0));image.setClipToOutline(true);header.addView(image,new LinearLayout.LayoutParams(dp(54),dp(81)));
  LinearLayout labels=vertical();pad(labels,13,0,0,0);TextView name=text(movie.title,21,WHITE,true);name.setMaxLines(3);name.setEllipsize(TextUtils.TruncateAt.END);add(labels,name);space(labels,4);add(labels,text(screeningLabel(movie),13,MUTED,false));
  header.addView(labels,new LinearLayout.LayoutParams(0,-2,1));add(box,header);space(box,4);
 }
 private View menuIcon(String type,int color){
  return new View(this){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   @Override protected void onDraw(Canvas c){c.save();float scale=Math.min(getWidth(),getHeight())/24f;c.translate((getWidth()-24*scale)/2,(getHeight()-24*scale)/2);c.scale(scale,scale);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.65f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
    if(type.equals("filter")){c.drawLine(3,5,21,5,p);c.drawLine(3,5,10,13,p);c.drawLine(21,5,14,13,p);c.drawLine(10,13,10,18,p);c.drawLine(14,13,14,20,p);c.drawLine(10,18,14,20,p);}
    else if(type.equals("receipt")){c.drawRoundRect(5,3,19,22,1,1,p);c.drawLine(8,8,16,8,p);c.drawLine(8,12,16,12,p);c.drawLine(8,16,14,16,p);}
    else if(type.equals("tickets")){c.drawRoundRect(2,5,22,19,2,2,p);c.drawLine(16,6,16,9,p);c.drawLine(16,11,16,13,p);c.drawLine(16,15,16,18,p);}
    else if(type.equals("alarm")){c.drawCircle(12,13,7,p);c.drawLine(12,13,12,9,p);c.drawLine(12,13,15,14.5f,p);c.drawLine(4,5,7,2.5f,p);c.drawLine(17,2.5f,20,5,p);c.drawLine(7,19,5,21,p);c.drawLine(17,19,19,21,p);}
    else if(type.equals("export")||type.equals("restore")){
     boolean up=type.equals("export");float tip=up?3:15,wing=up?8:10;
     c.drawLine(12,3,12,15,p);c.drawLine(7,wing,12,tip,p);c.drawLine(17,wing,12,tip,p);
     c.drawLine(4,15,4,20,p);c.drawLine(4,20,20,20,p);c.drawLine(20,15,20,20,p);
    }
    else if(type.equals("calendar")){c.drawRoundRect(3,5,21,21,2,2,p);c.drawLine(3,10,21,10,p);c.drawLine(8,3,8,7,p);c.drawLine(16,3,16,7,p);c.drawCircle(12,15,1,p);}
    else if(type.equals("poster")){float l=type.equals("poster")?6:3,r=type.equals("poster")?18:21,t=type.equals("poster")?3:5,b=type.equals("poster")?21:19;c.drawRoundRect(l,t,r,b,2,2,p);c.drawCircle(l+4,t+4,1.5f,p);Path path=new Path();path.moveTo(l+1,b-3);path.lineTo(l+6,b-9);path.lineTo(r-5,b-4);path.lineTo(r-2,b-7);c.drawPath(path,p);}
    else if(type.equals("link")){c.drawRoundRect(4,7,16,19,2,2,p);c.drawLine(12,12,21,3,p);c.drawLine(21,3,21,10,p);c.drawLine(21,3,14,3,p);}
    else if(type.equals("delete")){c.drawLine(4,6,20,6,p);c.drawLine(9,6,9,3,p);c.drawLine(9,3,15,3,p);c.drawLine(15,3,15,6,p);c.drawRoundRect(6,6,18,21,2,2,p);c.drawLine(10,10,10,17,p);c.drawLine(14,10,14,17,p);}
    else if(type.equals("sound")){Path path=new Path();path.moveTo(3,9);path.lineTo(7,9);path.lineTo(12,5);path.lineTo(12,19);path.lineTo(7,15);path.lineTo(3,15);path.close();c.drawPath(path,p);c.drawArc(10,5,20,19,-45,90,false,p);c.drawArc(8,2,24,22,-42,84,false,p);}
    else if(type.equals("sofa")){c.drawRoundRect(5,4,19,14,3,3,p);c.drawRoundRect(2,10,7,18,2,2,p);c.drawRoundRect(17,10,22,18,2,2,p);c.drawRoundRect(7,12,17,18,2,2,p);c.drawLine(5,18,5,21,p);c.drawLine(19,18,19,21,p);}
    else if(type.equals("bed")){c.drawLine(3,5,3,21,p);c.drawLine(21,13,21,21,p);c.drawRoundRect(3,13,21,18,1.5f,1.5f,p);c.drawRoundRect(5,9,11,13,1.5f,1.5f,p);c.drawRoundRect(12,10,21,13,1.5f,1.5f,p);c.drawLine(3,18,21,18,p);}
    else if(type.equals("dining")){c.drawRoundRect(3,8,21,11,1.5f,1.5f,p);c.drawLine(6,11,6,21,p);c.drawLine(18,11,18,21,p);c.drawLine(9,11,9,18,p);c.drawLine(15,11,15,18,p);c.drawLine(9,18,15,18,p);c.drawLine(8,4,16,4,p);}
    else if(type.equals("screen")){c.drawRoundRect(2.5f,4,21.5f,17,2,2,p);c.drawLine(12,17,12,21,p);c.drawLine(7,21,17,21,p);Path play=new Path();play.moveTo(10,8);play.lineTo(15,10.5f);play.lineTo(10,13);play.close();c.drawPath(play,p);}
    else if(type.equals("outdoor")){c.drawCircle(16.5f,6,2.7f,p);c.drawLine(16.5f,1,16.5f,2,p);c.drawLine(21,6,23,6,p);c.drawLine(12,6,10.5f,6,p);Path hill=new Path();hill.moveTo(2,19);hill.lineTo(8,10);hill.lineTo(12,15);hill.lineTo(15,11);hill.lineTo(22,19);hill.close();c.drawPath(hill,p);}
    else if(type.equals("room")){Path house=new Path();house.moveTo(2.7f,10.5f);house.lineTo(12,3);house.lineTo(21.3f,10.5f);house.moveTo(5,9.5f);house.lineTo(5,21);house.lineTo(19,21);house.lineTo(19,9.5f);c.drawPath(house,p);c.drawRoundRect(9,14,15,21,1,1,p);}
    else if(type.equals("search")){c.drawCircle(10,10,6.5f,p);c.drawLine(15,15,21,21,p);}
    else if(type.equals("add")){c.drawLine(12,5,12,19,p);c.drawLine(5,12,19,12,p);}
    else if(type.equals("check")){c.drawCircle(12,12,9,p);Path check=new Path();check.moveTo(7.5f,12);check.lineTo(10.8f,15.2f);check.lineTo(16.5f,9);c.drawPath(check,p);}
    else{c.drawCircle(12,12,9,p);c.drawLine(12,7,12,12,p);p.setStyle(Paint.Style.FILL);c.drawCircle(12,16,1,p);}
    c.restore();}
  };
 }
 private View menuRow(String icon,String title,String sub,int color,Runnable action){
  LinearLayout row=horizontal();pad(row,12,10,12,10);row.setMinimumHeight(dp(56));
  row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),shape(PANEL2,13,0),null));
  FrameLayout badge=new FrameLayout(this);badge.setBackground(shape(color==ACCENT?0xff4a3028:color==0xffffa2ac?0xff482832:0xff362b33,11,0));
  FrameLayout.LayoutParams glyph=new FrameLayout.LayoutParams(dp(23),dp(23),Gravity.CENTER);badge.addView(menuIcon(icon,color),glyph);row.addView(badge,new LinearLayout.LayoutParams(dp(39),dp(39)));
  LinearLayout labels=vertical();pad(labels,12,0,7,0);add(labels,text(title,15,color==0xffffa2ac?color:WHITE,true));if(!sub.isEmpty())add(labels,text(sub,12,MUTED,false));row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
  TextView arrow=text("›",25,MUTED,false);arrow.setGravity(Gravity.CENTER);row.addView(arrow,new LinearLayout.LayoutParams(dp(18),-2));
  row.setFocusable(true);row.setClickable(true);row.setOnClickListener(v->action.run());return row;
 }
 private void menuItem(LinearLayout box,String icon,String label,String sub,int color,Runnable action){add(box,menuRow(icon,label,sub,color,action));space(box,6);}
 private String reminderSummary(Movie m){
  return MovieReminders.summary(this,m)+" · "+MovieReminders.soundName(this,m.reminderSound);
 }
 private void savedMenu(Movie movie){
  LinearLayout box=vertical();movieSheetHeader(box,movie,"");
  final Dialog[] d={null};
  menuItem(box,"calendar","Showtimes","Change date or time",WHITE,()->{d[0].dismiss();openSaved(movie);});
  menuItem(box,"room","Change location",LocationChoices.label(movie.location),WHITE,()->{d[0].dismiss();selectLocation(movie.id,false);});
  menuItem(box,"alarm","Showtime reminder",reminderSummary(movie),ACCENT,()->{d[0].dismiss();reminderMenu(movie);});
  space(box,5);
  menuItem(box,"poster","Refresh official poster","Find new movie artwork",WHITE,()->{d[0].dismiss();requestPoster(movie,true,true);toast("Looking for the official poster…");});
  menuItem(box,"link","Open Google search","",WHITE,()->{d[0].dismiss();openLink(movie.link);});
  space(box,5);
  menuItem(box,"delete","Remove movie","",0xffffa2ac,()->{d[0].dismiss();new AlertDialog.Builder(this).setTitle("Remove movie?").setMessage(movie.title).setNegativeButton("Cancel",null).setPositiveButton("Remove",(a,b)->{MovieReminders.remove(this,movie.id);movies.remove(movie);persist();home();}).show();});
  d[0]=sheet(box);
 }
 private void reminderChanged(Movie m){persist();if(!m.reminderEnabled)MovieReminders.dismiss(this,m.id);MovieReminders.schedule(this,m);refreshReceipt(m.id);}
 private void reminderMenu(Movie m){
  if(savedById(m.id)==null)return;
  LinearLayout box=vertical();movieSheetHeader(box,m,"Showtime reminder");
  final Dialog[] d={null};
  long upcoming=MovieReminders.next(m,System.currentTimeMillis());
  String next=MovieReminders.summary(this,m)+(upcoming>0?" · ":"")+(upcoming>0?"Next: "+Instant.ofEpochMilli(upcoming).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("EEE, MMM d · h:mm a",Locale.US)):"");
  TextView nextLabel=text(next,14,m.reminderEnabled&&upcoming>0?ACCENT:MUTED,true);pad(nextLabel,4,3,4,12);add(box,nextLabel);
  Switch enabled=switchRow(box,"Showtime alarm","Notify at the saved date and time",m.reminderEnabled);
  enabled.setOnCheckedChangeListener((v,on)->{m.reminderEnabled=on;reminderChanged(m);d[0].dismiss();reminderMenu(m);if(on)maybePromptReminderAccess();});
  menuItem(box,"sound","Alarm sound",MovieReminders.soundName(this,m.reminderSound),ACCENT,()->{d[0].dismiss();pickAlarmSound(m);});
  Switch loop=switchRow(box,"Repeat alarm sound","Loop the sound until the notification is opened or dismissed",m.reminderLoop);
  loop.setOnCheckedChangeListener((v,on)->{m.reminderLoop=on;reminderChanged(m);});
  if(m.reminderEnabled&&!MovieReminders.notificationsAllowed(this)){
   menuItem(box,"info","Allow notifications","Reminders need notification permission",ACCENT,()->{d[0].dismiss();openNotificationSettings();});
  }else if(m.reminderEnabled&&!MovieReminders.exactAllowed(this)){
   menuItem(box,"info","Enable precise alarms","Without this, reminders may arrive late",ACCENT,()->{d[0].dismiss();openExactSettings();});
  }
  space(box,5);add(box,button("Done",true,()->d[0].dismiss()));d[0]=sheet(box);
 }
 private Switch switchRow(LinearLayout box,String title,String summary,boolean on){
  LinearLayout row=horizontal();row.setBackground(shape(PANEL2,13,0));pad(row,13,12,13,12);
  LinearLayout labels=vertical();add(labels,text(title,15,WHITE,true));add(labels,text(summary,12,MUTED,false));row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
  Switch control=new Switch(this);control.setChecked(on);control.setContentDescription(title);control.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{ACCENT,0xffa0a9b2}));control.setTrackTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{0xff99664c,0xff42343d}));row.addView(control);row.setOnClickListener(v->{if(control.isEnabled())control.setChecked(!control.isChecked());});add(box,row);space(box,6);return control;
 }
 private void pickAlarmSound(Movie m){
  pendingReminderId=m.id;Intent intent=new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
  intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE,RingtoneManager.TYPE_ALARM);intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE,"Movie alarm sound");intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT,true);intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT,true);intent.putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI,Settings.System.DEFAULT_ALARM_ALERT_URI);intent.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,MovieReminders.soundUri(m.reminderSound));
  try{startActivityForResult(intent,PICK_ALARM);}catch(Exception e){pendingReminderId="";toast("No alarm sound picker available");reminderMenu(m);}
 }
 private void openNotificationSettings(){
  try{if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!prefs.getBoolean("askedNotification",false)){requestNotificationAccess();return;}startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));}catch(Exception e){toast("Allow Marquee notifications in Android settings");}
 }
 private void openExactSettings(){
  if(Build.VERSION.SDK_INT<31)return;try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception e){toast("Allow Alarms & reminders in Android settings");}
 }
 private void requestNotificationAccess(){
  if(Build.VERSION.SDK_INT<33)return;notificationPromptActive=true;prefs.edit().putBoolean("askedNotification",true).apply();requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},ALLOW_NOTIFICATIONS);
 }
 private void maybePromptReminderAccess(){
  if(isFinishing()||isDestroyed()||notificationPromptActive)return;boolean future=false;
  for(Movie m:movies)if(MovieReminders.next(m,System.currentTimeMillis())>0){future=true;break;}
  if(!future)return;
  if(!MovieReminders.notificationsAllowed(this)){
   if(Build.VERSION.SDK_INT>=33&&!prefs.getBoolean("askedNotification",false))requestNotificationAccess();
   return;
  }
  if(!MovieReminders.exactAllowed(this)&&!prefs.getBoolean("askedExactAlarm",false)){
   prefs.edit().putBoolean("askedExactAlarm",true).apply();
   new AlertDialog.Builder(this).setTitle("Enable precise showtime alarms").setMessage("Allow Alarms & reminders so your movie notification can arrive at the selected time. Without this permission, reminders may arrive late.").setNegativeButton("Later",null).setPositiveButton("Enable",(d,b)->openExactSettings()).show();
  }
 }
 @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==ALLOW_NOTIFICATIONS){notificationPromptActive=false;MovieReminders.rebuild(this,false);if(MovieReminders.notificationsAllowed(this))maybePromptReminderAccess();else toast("Showtime alarms need notification permission");}}
 private void openSaved(Movie movie){returnReceiptId="receipt".equals(stage)?movie.id:"";draft=new Movie(movie.json());day=LocalDate.now();try{LocalDate old=LocalDate.parse(draft.date);if(!old.isBefore(day))day=old;}catch(Exception ignored){}location=draft.location;selectedMinute=draft.minute;showPm=Schedule.preferredPeriod(day,selectedMinute,LocalDateTime.now());counts=draft.tickets.clone();showScroll=0;requestArtwork(draft,false);showtimes();}
 private void handleIntent(Intent intent){if(intent==null)return;if(MovieReminders.OPEN.equals(intent.getAction())){Movie m=savedById(intent.getStringExtra("id"));intent.setAction(null);if(m!=null){MovieReminders.dismiss(this,m.id);if(draft!=null){new AlertDialog.Builder(this).setTitle("Unfinished screening").setMessage("Discard the unfinished screening to open the reminder?").setNegativeButton("Keep editing",null).setPositiveButton("Open receipt",(d,w)->openReceipt(m)).show();}else openReceipt(m);}return;}if(!Intent.ACTION_SEND.equals(intent.getAction())&&!Intent.ACTION_SEND_MULTIPLE.equals(intent.getAction()))return;String raw=sharedText(intent);if(raw==null||raw.trim().isEmpty()){toast("No movie link was shared");return;}final String shared=raw.length()>16384?raw.substring(0,16384):raw;intent.setAction(null);setIntent(intent);if(draft!=null||"import".equals(stage)){new AlertDialog.Builder(this).setTitle("Unfinished screening").setMessage("Replace the current unfinished import?").setNegativeButton("Keep current",null).setPositiveButton("Start new import",(d,w)->importMovie(shared)).show();}else importMovie(shared);}
 private void initDraft(Movie m){prefs.edit().remove("pendingImport").apply();returnReceiptId="";draft=m;
  for(Movie saved:movies)if(Importer.sameFilm(m,saved)){
   Importer.fillDetails(m,Importer.detailsOf(saved));if(m.poster.isEmpty()&&hasImage(saved.poster)){m.poster=saved.poster;m.posterOrigin=saved.posterOrigin;m.posterPolicy=saved.posterPolicy;}if(m.imdbUrl.isEmpty())m.imdbUrl=saved.imdbUrl;if(m.tmdbUrl.isEmpty())m.tmdbUrl=saved.tmdbUrl;
  }
  day=LocalDate.now();location=LocationChoices.first(locations);counts=new int[]{0,0,0};selectedMinute=-1;showPm=Schedule.preferredPeriod(day,selectedMinute,LocalDateTime.now());showScroll=0;requestArtwork(draft,false);showtimes();if(foreground){clockHandler.removeCallbacks(metadataRetryTick);clockHandler.post(metadataRetryTick);}}
 private String sharedText(Intent intent){
  StringBuilder value=new StringBuilder();CharSequence text=Intent.ACTION_SEND_MULTIPLE.equals(intent.getAction())?null:intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
  if(text!=null)value.append(text);
  if(intent.getData()!=null&&NetworkSafety.syntax(intent.getData().toString())&&value.indexOf(intent.getData().toString())<0)value.append("\n").append(intent.getData());
  if(Intent.ACTION_SEND_MULTIPLE.equals(intent.getAction())){try{java.util.ArrayList<CharSequence> items=intent.getCharSequenceArrayListExtra(Intent.EXTRA_TEXT);if(items!=null)for(CharSequence item:items)if(item!=null&&value.indexOf(item.toString())<0)value.append("\n").append(item);}catch(RuntimeException ignored){}}
  ClipData clip=intent.getClipData();if(clip!=null)for(int i=0;i<Math.min(clip.getItemCount(),8);i++){ClipData.Item item=clip.getItemAt(i);CharSequence t=item.getText();String u=item.getUri()==null?"":item.getUri().toString();if(t!=null&&value.indexOf(t.toString())<0)value.append("\n").append(t);if(NetworkSafety.syntax(u)&&value.indexOf(u)<0)value.append("\n").append(u);}
  String html=intent.getStringExtra(Intent.EXTRA_HTML_TEXT);if(Importer.findUrl(value.toString()).isEmpty()&&html!=null&&!html.isEmpty()){org.jsoup.nodes.Document d=org.jsoup.Jsoup.parse(html.substring(0,Math.min(html.length(),32768)));if(value.length()==0)value.append(d.text());for(org.jsoup.nodes.Element a:d.select("a[href]")){String url=a.attr("href");if(NetworkSafety.syntax(url)){value.append("\n").append(url);break;}}}
  CharSequence subject=intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT);if(subject==null)subject=intent.getCharSequenceExtra(Intent.EXTRA_TITLE);
  return ShareImport.combine(value.toString(),subject==null?"":subject.toString());
 }
 // The rendered panel enriches the resolved catalog film; it is not a competing identity.
 private PanelReader reader;
 private void closePanelReader(){
  PanelReader current=reader;reader=null;
  if(current!=null)current.close();
 }
 private final class PanelReader {
  final int token;final String raw;final Movie local;
  WebView web;Runnable fallback;int samples;Movie panelCandidate,catalogResult;
  final Runnable deadline=()->complete(null);
  final Runnable poll=this::probe;
  PanelReader(int token,String raw,Movie local){this.token=token;this.raw=raw;this.local=local;}
  boolean current(){return reader==this&&token==importToken&&"import".equals(stage)&&!isFinishing()&&!isDestroyed();}
  void open(String url){
   try{
    web=new WebView(MainActivity.this);
    web.setFocusable(false);web.setFocusableInTouchMode(false);web.setClickable(false);
    web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    web.setOnTouchListener((v,event)->true);
    WebSettings settings=web.getSettings();
    settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);
    settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
    settings.setJavaScriptEnabled(true);settings.setGeolocationEnabled(false);
    settings.setMediaPlaybackRequiresUserGesture(true);
    CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
    web.setWebViewClient(new WebViewClient(){
     @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest request){
      return !GooglePanel.allowed(request.getUrl().toString(),true);
     }
     @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest request){
      if(request.isForMainFrame()&&!GooglePanel.allowed(request.getUrl().toString(),true))
       return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));
      return blockedWebResource(request);
     }
     @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){
      clockHandler.post(()->complete(null));return true;
     }
    });
    ((FrameLayout)root.getParent()).addView(web,0,new FrameLayout.LayoutParams(-1,-1));
    clockHandler.postDelayed(deadline,7500);
    web.loadUrl(url);clockHandler.postDelayed(poll,650);
   }catch(RuntimeException | LinkageError e){complete(null);}
  }
  void probe(){
   if(!current())return;
   try{
    String url=web.getUrl();
    if(!GooglePanel.allowed(url,false)){clockHandler.postDelayed(poll,500);return;}
    web.evaluateJavascript(GooglePanel.script(),value->{
     if(!current())return;
     try{
      Object decoded=new JSONTokener(value).nextValue();
      if(decoded instanceof String&&url.equals(web.getUrl())){
       GooglePanel panel=GooglePanel.read((String)decoded,url,local.release);
       if(panel!=null&&ShareImport.compatibleRelease(ShareImport.title(local.link,raw),panel.title,panel.details.release)&&ShareImport.panelMatches(ShareImport.fallback(local.link,raw),panel.title,panel.details.release)){
        // Give lazy facts and artwork one more render pass before proceeding.
        if(++samples>=2||(!panel.poster.isEmpty()&&!panel.details.needsMore())){
         Movie result=Importer.sharedDraft(raw);result.title=panel.title;
         Importer.fillDetails(result,panel.details);result.panelPoster=panel.poster;
         panelCandidate=result;
         if(catalogResult!=null){complete(null);return;}
        }
       }
      }
     }catch(Exception ignored){}
     clockHandler.postDelayed(poll,500);
    });
   }catch(RuntimeException error){complete(null);}
  }
  void complete(Movie result){
   if(!current())return;
   Runnable next=fallback;Movie panel=result!=null?result:panelCandidate;
   Movie canonical=catalogResult;
   closePanelReader();
   if(canonical!=null&&!canonical.title.isEmpty()){
    if(panel!=null)Importer.mergeFilm(canonical,panel);
    finishImport(token,canonical);
   }else if(panel!=null)finishImport(token,panel);
   else if(next!=null)next.run();
  }
  void close(){
   clockHandler.removeCallbacks(deadline);clockHandler.removeCallbacks(poll);fallback=null;
   WebView view=web;web=null;
   if(view==null)return;
   if(view.getParent() instanceof ViewGroup)((ViewGroup)view.getParent()).removeView(view);
   try{view.destroy();}catch(RuntimeException ignored){}
  }
 }
 private void importMovie(String raw){
  if(importJob!=null)importJob.cancel(true);cancelAbandonedDraft();clearDraft();int token=++importToken;draft=null;returnReceiptId="";prefs.edit().putString("pendingImport",raw).apply();start("import");titleBar("Import movie",()->{importToken++;if(importJob!=null)importJob.cancel(true);home();});
  LinearLayout middle=vertical();middle.setGravity(Gravity.CENTER);pad(middle,24,24,24,24);root.addView(middle,new LinearLayout.LayoutParams(-1,0,1));ProgressBar pb=new ProgressBar(this);pb.setIndeterminateTintList(ColorStateList.valueOf(ACCENT));middle.addView(pb,new LinearLayout.LayoutParams(dp(44),dp(44)));space(middle,24);
  String guess=Importer.queryTitle(Importer.findUrl(raw),raw);TextView t=text(guess.isEmpty()?"Finding movie information…":guess,25,WHITE,true);t.setGravity(Gravity.CENTER);add(middle,t);space(middle,8);TextView detail=text("Finding the movie and its details…",15,MUTED,false);detail.setGravity(Gravity.CENTER);add(middle,detail);space(middle,22);
  Movie local=Importer.sharedDraft(raw);
  add(middle,button("Enter movie information manually",false,()->{
   importToken++;if(importJob!=null)importJob.cancel(true);initDraft(local);editMovie();
  }));
  String page=GooglePanel.page(raw);
  if(!page.isEmpty()){
   reader=new PanelReader(token,raw,local);
   reader.open(page);
  }
  importJob=pool.submit(()->{
   Importer importer=new Importer(this);
   Movie fetched;
   try{fetched=importer.run(raw);}catch(Exception | LinkageError e){fetched=local;}
   Movie result=fetched;
   runOnUiThread(()->{
    if(token!=importToken||isFinishing()||isDestroyed()||!"import".equals(stage))return;
    Runnable deliver=()->{
     if(result.title.isEmpty()){
      importToken++;clearDraft();home();
      String original=ShareImport.searchQuery(Importer.findUrl(raw));
      if(!original.isEmpty())addMovieDialog(original,true);
      else toast("Couldn’t confidently identify this movie. Try a few more words or its release year.");
      return;
     }
     finishImport(token,result);
    };
    if(reader!=null&&reader.current()){
     reader.fallback=deliver;reader.catalogResult=result;
     if(reader.panelCandidate!=null){reader.complete(null);return;}
     // A verified catalog result is ready. Give the rendered Google panel
     // a short chance to supply its richer result, never its full timeout.
     if(!result.title.isEmpty())clockHandler.postDelayed(()->{
      if(token==importToken&&reader!=null&&reader.current())reader.complete(null);
     },350);
    }else deliver.run();
   });
  });
  // Only a direct movie caption can bypass a slow page. Never race a query against its result.
  if(page.isEmpty()&&!local.searchOrigin&&!local.title.isEmpty())clockHandler.postDelayed(()->finishImport(token,local),3500);
 }
 private void finishImport(int token,Movie result){
  if(token!=importToken||isFinishing()||isDestroyed()||!"import".equals(stage))return;
  importToken++;
  if(importJob!=null)importJob.cancel(true);
  if(!result.title.isEmpty())Importer.reuseFacts(result);
  initDraft(result);
  if(result.title.isEmpty())editMovie();
 }
 private String selectorDateLabel(LocalDate d){return (d.equals(LocalDate.now())?"Today":d.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT,Locale.US))+"\n"+d.format(DateTimeFormatter.ofPattern("MMM d, uuuu",Locale.US));}
 private String dayLabel(LocalDate d){return (d.equals(LocalDate.now())?"Today, ":d.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT,Locale.US)+", ")+d.format(DateTimeFormatter.ofPattern("MMM d, uuuu",Locale.US));}
 private void changeDate(){
  LocalDate today=LocalDate.now();if(day.isBefore(today))day=today;
  DatePickerDialog picker=new DatePickerDialog(this,(view,y,m,d)->{day=LocalDate.of(y,m+1,d);showPm=Schedule.availablePeriod(day,showPm,LocalDateTime.now());refreshTimes(true);},day.getYear(),day.getMonthValue()-1,day.getDayOfMonth());
  picker.getDatePicker().setMinDate(today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());picker.getDatePicker().setMaxDate(today.plusDays(730).atTime(23,59).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());picker.show();
 }
 /** Room chooser follows the same rounded bottom-sheet styling as the
  * movie options. The add-room action stays visible below the scrolling
  * list and the selected room is emphasized without changing its name. */
 private void selectLocation(){if(draft!=null)selectLocation(draft.id,true);}
 private boolean locationContext(String movieId,boolean editingDraft){
  return editingDraft?draft!=null&&draft.id.equals(movieId)&&"showtimes".equals(stage):savedById(movieId)!=null&&("home".equals(stage)||("receipt".equals(stage)&&receiptId.equals(movieId)));
 }
 private void selectLocation(String movieId,boolean editingDraft){
  if(!locationContext(movieId,editingDraft))return;
  String current=editingDraft?location:savedById(movieId).location;
  final Dialog[] dlg={null};
  LinearLayout content=vertical();
  LinearLayout header=horizontal();pad(header,3,0,0,12);
  TextView title=text("Choose location",24,WHITE,true);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
  TextView close=iconButton("×","Close location chooser",()->{if(dlg[0]!=null)dlg[0].dismiss();});header.addView(close,new LinearLayout.LayoutParams(dp(42),dp(42)));add(content,header);
  List<String> choices=LocationChoices.display(locations,current);
  if(choices.isEmpty()){TextView empty=text("No locations yet. Add a room to get started.",15,MUTED,false);pad(empty,4,8,4,14);add(content,empty);}
  else{TextView hint=text("Hold a location to delete it.",13,MUTED,false);pad(hint,4,0,4,12);add(content,hint);}
  for(String room:choices){
   boolean chosen=LocationChoices.selected(room,current);
   LinearLayout row=horizontal();pad(row,12,12,12,12);row.setMinimumHeight(dp(70));row.setGravity(Gravity.CENTER_VERTICAL);
   row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x339fe4d6),shape(chosen?0xff4a3028:PANEL2,16,chosen?ACCENT:LINE),null));
   FrameLayout tile=new FrameLayout(this);tile.setBackground(shape(chosen?0xff365451:0xff303740,12,0));
   tile.addView(menuIcon(LocationChoices.icon(room),chosen?ACCENT:MUTED),new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.CENTER));
   row.addView(tile,new LinearLayout.LayoutParams(dp(46),dp(46)));
   TextView name=text(room,17,chosen?ACCENT:WHITE,true);pad(name,13,0,10,0);row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
   if(chosen){row.addView(menuIcon("check",ACCENT),new LinearLayout.LayoutParams(dp(24),dp(24)));}
   else{TextView arrow=text("›",24,MUTED,false);arrow.setGravity(Gravity.CENTER);row.addView(arrow,new LinearLayout.LayoutParams(dp(24),dp(30)));}
   row.setSelected(chosen);row.setClickable(true);row.setFocusable(true);row.setContentDescription(room+(chosen?", selected":""));
   row.setOnClickListener(v->{dlg[0].dismiss();applyLocation(movieId,editingDraft,room);});
   row.setOnLongClickListener(v->{confirmDeleteLocation(room,movieId,editingDraft,dlg[0]);return true;});
   add(content,row);space(content,8);
  }
  LinearLayout footer=horizontal();pad(footer,12,10,12,10);footer.setGravity(Gravity.CENTER_VERTICAL);footer.setMinimumHeight(dp(58));footer.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),shape(ACCENT,15,0),null));
  footer.addView(menuIcon("add",BG),new LinearLayout.LayoutParams(dp(25),dp(25)));
  TextView addRoom=text("Add location",16,BG,true);pad(addRoom,10,0,0,0);footer.addView(addRoom,new LinearLayout.LayoutParams(0,-2,1));
  footer.setClickable(true);footer.setFocusable(true);footer.setContentDescription("Add a custom location");
  footer.setOnClickListener(v->{dlg[0].dismiss();addLocationSheet(movieId,editingDraft);});
  dlg[0]=sheet(content,footer);
 }
 /** Persist only the location field of an already saved screening. Date,
  * time, ticket quantity and alarm settings remain the saved values, even
  * if the user is simultaneously exploring a different date in the editor. */
 private void applyLocation(String movieId,boolean editingDraft,String room){
  if(!locationContext(movieId,editingDraft))return;
  String value=LocationChoices.canonical(locations,room);
  if(value.isEmpty())return;
  addUnique(locations,value);
  Movie saved=savedById(movieId);
  if(editingDraft){location=value;draft.location=value;}
  if(saved!=null&&!editingDraft)saved.location=value;
  persist();refreshLocationViews();
 }
 private void refreshLocationViews(){
  if("showtimes".equals(stage)){refreshTimes(true);}
  else if("receipt".equals(stage)){refreshReceipt(receiptId);}
  else if("home".equals(stage)){
   home();
  }
 }
 private void confirmDeleteLocation(String room,String movieId,boolean editingDraft,Dialog chooser){
  if(!locationContext(movieId,editingDraft))return;
  int affected=0;for(Movie m:movies)if(LocationChoices.selected(room,m.location))affected++;
  String message="Remove "+room+" from your locations?";
  if(affected>0)message+="\n\n"+affected+" saved "+(affected==1?"movie uses":"movies use")+" this location. "+(affected==1?"Its location will":"Their locations will")+" be cleared. Dates, times, tickets and reminders will stay the same.";
  AlertDialog prompt=new AlertDialog.Builder(this).setTitle("Delete location?").setMessage(message)
    .setNegativeButton("Cancel",null).setPositiveButton("Delete",(dialog,which)->{
     if(!locationContext(movieId,editingDraft))return;
     LocationChoices.remove(locations,room);
     for(Movie m:movies)m.location=LocationChoices.afterRemoval(m.location,room);
     if(draft!=null){draft.location=LocationChoices.afterRemoval(draft.location,room);location=LocationChoices.afterRemoval(location,room);}
     persist();chooser.dismiss();refreshLocationViews();selectLocation(movieId,editingDraft);
    }).create();
  prompt.show();prompt.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(0xffffa2ac);
 }
 private void addLocationSheet(String movieId,boolean editingDraft){
  final Dialog[] dlg={null};
  LinearLayout content=vertical();LinearLayout header=horizontal();pad(header,3,0,0,8);
  header.addView(text("Add location",23,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
  header.addView(iconButton("×","Close add location",()->{if(dlg[0]!=null)dlg[0].dismiss();}),new LinearLayout.LayoutParams(dp(42),dp(42)));add(content,header);
  EditText name=editField("Location name","",false);name.setBackground(shape(PANEL2,14,LINE));pad(name,15,12,15,12);name.setMinHeight(dp(56));name.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);name.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);add(content,name);space(content,12);
  Runnable submit=()->{
   String value=LocationChoices.canonical(locations,name.getText().toString());
   if(value.isEmpty()){name.setError("Enter a location name");return;}
   dlg[0].dismiss();applyLocation(movieId,editingDraft,value);
  };
  TextView confirm=button("Add location",true,submit);add(content,confirm);
  name.setOnEditorActionListener((view,action,event)->{if(action==android.view.inputmethod.EditorInfo.IME_ACTION_DONE){submit.run();return true;}return false;});
  dlg[0]=sheet(content);Window w=dlg[0].getWindow();if(w!=null)w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
  name.requestFocus();name.post(()->{if(dlg[0].isShowing())((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(name,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);});
 }
 private CharSequence info(){
  ArrayList<String> list=new ArrayList<>();String duration=MovieFormat.duration(draft.duration);if(!duration.isEmpty())list.add(duration+" ⓘ");
  String rating=MovieFormat.rating(draft.rating),genres=MovieFormat.genres(draft.genre);if(!rating.isEmpty())list.add(rating);if(!genres.isEmpty())list.add(genres);
  SpannableString line=new SpannableString(String.join("   |   ",list));int pos=line.toString().indexOf("ⓘ");if(pos>=0)line.setSpan(new ForegroundColorSpan(ACCENT),pos,pos+1,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);return line;
 }
 private LinearLayout movieHeader,detailSummary,detailText;
 private boolean missing(){return draft.title.isEmpty()||!MovieDetails.hasDescription(draft.description)||draft.poster.isEmpty()||draft.rating.isEmpty()||draft.duration.isEmpty()||draft.genre.isEmpty();}
 private void showtimes(){
  if(draft==null){home();return;}start("showtimes");requestMetadata(draft,false);
  LinearLayout bar=horizontal();pad(bar,10,4,14,4);bar.addView(iconButton("‹","Back",()->backFromShowtimes()),new LinearLayout.LayoutParams(dp(48),dp(48)));bar.addView(text("Movie showtimes",19,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));TextView edit=text("Edit",15,ACCENT,true);pad(edit,12,12,12,12);edit.setOnClickListener(v->editMovie());bar.addView(edit);add(root,bar);
  LinearLayout content=vertical();showView=scroller(content);root.addView(showView,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout body=vertical();pad(body,18,8,18,48);add(content,body);
  movieHeader=vertical();add(body,movieHeader);renderMovieHeader();
  savedScreening=null;
  if(!draft.date.isEmpty()&&draft.minute>=0)try{space(body,12);savedScreening=text(savedScreeningLabel(),14,WHITE,true);add(body,savedScreening);}catch(Exception ignored){}
  space(body,19);add(body,text("Choose a date",20,WHITE,true));space(body,10);dateRail=horizontal();add(body,dateRail);space(body,12);
  LinearLayout selectors=horizontal();selectors.setGravity(Gravity.TOP);selectors.setBaselineAligned(false);selectors.setClipChildren(false);selectors.setClipToPadding(false);dateBtn=button("Date\n"+selectorDateLabel(day),false,()->changeDate());locBtn=button("Location\n"+(location.isEmpty()?"Choose location":location),false,()->selectLocation());for(TextView selector:new TextView[]{dateBtn,locBtn}){selector.setMinHeight(dp(74));selector.setIncludeFontPadding(true);selector.setSingleLine(false);selector.setMaxLines(Integer.MAX_VALUE);pad(selector,8,12,8,12);}LinearLayout.LayoutParams a=new LinearLayout.LayoutParams(0,-2,1);a.setMargins(0,0,dp(6),0);selectors.addView(dateBtn,a);LinearLayout.LayoutParams b=new LinearLayout.LayoutParams(0,-2,1);b.setMargins(dp(6),0,0,0);selectors.addView(locBtn,b);add(body,selectors);space(body,18);locHeader=text("Showtimes · "+LocationChoices.label(location),20,WHITE,true);add(body,locHeader);space(body,8);
  timeContent=vertical();timeContent.setClipChildren(false);timeContent.setClipToPadding(false);pad(timeContent,0,0,0,36);add(body,timeContent);refreshTimes(false);
  final ScrollView view=showView;int y=showScroll;view.post(()->view.scrollTo(0,y));
 }
 private void renderMovieHeader(){
  if(!"showtimes".equals(stage)||movieHeader==null||draft==null)return;
  LinearLayout body=movieHeader;body.removeAllViews();
  LinearLayout hero=horizontal();hero.setGravity(Gravity.CENTER_VERTICAL);hero.setBackground(shape(PANEL,15,LINE));pad(hero,12,12,12,12);
  FrameLayout moviePoster=art(draft.poster,draft.title);moviePoster.setClipToOutline(true);
  if(moviePoster.getChildCount()>1)((ImageView)moviePoster.getChildAt(moviePoster.getChildCount()-1)).setScaleType(ImageView.ScaleType.FIT_CENTER);
  int posterW=Math.min(dp(106),Math.max(dp(70),(SafeArea.contentWidth(this)-dp(60))/3));hero.addView(moviePoster,new LinearLayout.LayoutParams(posterW,posterW*3/2));
  moviePoster.setContentDescription("Expand "+draft.title+" poster");moviePoster.setOnClickListener(v->{if(hasImage(draft.poster))PosterViewer.show(this,moviePoster,draft,imageLoader);else openArtworkBrowser("poster");});
  LinearLayout summary=vertical();pad(summary,13,0,0,0);hero.addView(summary,new LinearLayout.LayoutParams(0,-2,1));
  TextView name=text(draft.title.isEmpty()?"Untitled movie":draft.title,23,WHITE,true);name.setLetterSpacing(-.035f);add(summary,name);
  detailSummary=vertical();add(summary,detailSummary);
  add(body,hero);space(body,13);
  detailText=vertical();add(body,detailText);renderMetadataHeader();
  if(!hasImage(draft.poster)){
   space(body,12);
   if(artworkPending(draft,"poster"))add(body,text("Finding movie poster…",13,ACCENT,false));
   else add(body,button("Retry poster search",false,()->{rememberScroll();requestArtwork(draft,true);showtimes();}));
   space(body,8);add(body,button("Find poster online",false,()->openArtworkBrowser("poster")));
  }
  if(!draft.link.isEmpty()){space(body,9);TextView link=text("Open Google search ↗",14,ACCENT,true);link.setOnClickListener(v->openLink(draft.link));add(body,link);}
 }
 private void renderMetadataHeader(){
  if(!"showtimes".equals(stage)||draft==null||detailSummary==null||detailText==null)return;
  detailSummary.removeAllViews();detailText.removeAllViews();
  CharSequence metadata=info();if(metadata.length()>0){space(detailSummary,6);add(detailSummary,text(metadata,13,MUTED,false));}
  String release=MovieFormat.release(draft.release);if(!release.isEmpty()){space(detailSummary,5);add(detailSummary,text("Released "+release,12,MUTED,false));}
  if(MovieDetails.hasDescription(draft.description)){TextView desc=text(draft.description,14,MUTED,false);desc.setLineSpacing(dp(3),1);add(detailText,desc);}
  else{add(detailText,text(metadataRunning(draft)?"Finding movie description…":"Description not available yet.",14,MUTED,false));space(detailText,8);add(detailText,button("Add description",false,()->promptDescription(draft,false)));}
  if(Importer.detailsOf(draft).needsMore()){
   space(detailText,8);boolean searching=metadataRunning(draft);
   add(detailText,text(searching?"Finding movie details…":"Some movie details are unavailable.",13,ACCENT,false));
   if(!searching){space(detailText,6);add(detailText,button("Retry movie details",false,()->requestMetadata(draft,true)));}
  }
 }
 private void renderDateRail(){
  dateRail.removeAllViews();LocalDate today=LocalDate.now();LocalDate start=day.isAfter(today.plusDays(3))?day:today;if(start.isAfter(today.plusDays(727)))start=today.plusDays(727);
  for(int index=0;index<4;index++){LocalDate candidate=start.plusDays(index);boolean selected=candidate.equals(day);
   LinearLayout tile=vertical();tile.setGravity(Gravity.CENTER);tile.setMinimumHeight(dp(59));tile.setBackground(shape(selected?0xff4a3028:PANEL,11,selected?ACCENT:LINE));pad(tile,3,7,3,7);
   TextView label=text(candidate.equals(today)?"Today":candidate.format(DateTimeFormatter.ofPattern("EEE",Locale.US)),11,selected?ACCENT:MUTED,true);label.setGravity(Gravity.CENTER);add(tile,label);
   TextView number=text(String.valueOf(candidate.getDayOfMonth()),20,WHITE,true);number.setGravity(Gravity.CENTER);add(tile,number);
   LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,-2,1);params.setMargins(0,0,dp(index==3?0:6),0);dateRail.addView(tile,params);tile.setContentDescription(candidate.format(DateTimeFormatter.ofPattern("EEEE, MMMM d",Locale.US)));tile.setSelected(selected);tile.setFocusable(true);
   tile.setOnClickListener(v->{day=candidate;if(!Schedule.available(day,selectedMinute,LocalDateTime.now()))selectedMinute=-1;showPm=Schedule.preferredPeriod(day,selectedMinute,LocalDateTime.now());refreshTimes(true);});
  }
 }
 private String savedScreeningLabel(){
  return "Saved: "+dayLabel(LocalDate.parse(draft.date))+" · "+Schedule.time(draft.minute)+" · "+LocationChoices.label(draft.location);
 }
 private void rememberScroll(){if(showView!=null)showScroll=showView.getScrollY();}
 // Date/clock/location changes modify only the existing time grid, not the
 // ScrollView or its movie details. Restore its old y if the layout requests focus.
 private void refreshTimes(boolean keepPosition){
  if(!"showtimes".equals(stage)||showView==null||timeContent==null)return;
  final ScrollView existing=showView;int oldY=existing.getScrollY();clockMinute=System.currentTimeMillis()/60000L;
  dateBtn.setText("Date\n"+selectorDateLabel(day));locBtn.setText("Location\n"+(location.isEmpty()?"Choose location":location));locHeader.setText("Showtimes · "+LocationChoices.label(location));if(dateRail!=null)renderDateRail();if(savedScreening!=null)try{savedScreening.setText(savedScreeningLabel());}catch(Exception ignored){}
  timeContent.removeAllViews();LocalDateTime now=LocalDateTime.now();
  LinearLayout controls=horizontal();controls.setGravity(Gravity.CENTER_VERTICAL);
  LinearLayout periods=horizontal();periods.setBackground(shape(PANEL,14,LINE));pad(periods,4,4,4,4);
  for(int index=0;index<2;index++){
   final boolean pm=index==1;boolean active=showPm==pm;
   TextView tab=text(pm?"PM":"AM",16,active?BG:WHITE,true);tab.setGravity(Gravity.CENTER);tab.setBackground(shape(active?ACCENT:PANEL,11,0));tab.setSelected(active);tab.setFocusable(true);tab.setClickable(true);
   tab.setContentDescription((pm?"PM":"AM")+" showtimes"+(active?", selected":""));
   tab.setOnClickListener(v->{if(showPm!=pm){showPm=pm;refreshTimes(true);}});
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);tab.setMinHeight(dp(48));lp.setMarginStart(dp(index==0?0:4));periods.addView(tab,lp);
  }
  controls.addView(periods,new LinearLayout.LayoutParams(0,-2,2));
  TextView custom=button("Custom",false,this::customTime);
  custom.setMinHeight(dp(56));custom.setTextColor(ACCENT);pad(custom,6,8,6,8);
  LinearLayout.LayoutParams customParams=new LinearLayout.LayoutParams(0,-2,1.15f);
  customParams.setMarginStart(dp(12));controls.addView(custom,customParams);
  add(timeContent,controls);if(selectedMinute>=0&&Schedule.available(day,selectedMinute,now)){space(timeContent,8);add(timeContent,button("Selected · "+Schedule.time(selectedMinute),false,()->chooseTime(selectedMinute)));}space(timeContent,14);
  List<int[]> hours=Schedule.hourRows(day,showPm,now);
  if(hours.isEmpty()){
   boolean any=!Schedule.period(day,!showPm,now).isEmpty();
   String message=any?"No "+(showPm?"PM":"AM")+" showtimes remain today. Choose "+(showPm?"AM":"PM")+".":"No showtimes remain today. Choose another date.";
   add(timeContent,text(message,15,MUTED,false));
  }
  for(int[] slots:hours){
   LinearLayout row=horizontal();row.setGravity(Gravity.CENTER_VERTICAL);row.setClipChildren(false);row.setClipToPadding(false);pad(row,0,2,0,2);
   for(int j=0;j<2;j++){
    LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(54),1);p.setMargins(dp(j==0?0:5),dp(1),dp(j==1?0:5),dp(7));
    final int minute=slots[j];if(minute<0){row.addView(new View(this),p);continue;}
    TextView t=text(Schedule.time(minute),14,WHITE,true);t.setGravity(Gravity.CENTER);t.setSingleLine(true);t.setMinHeight(0);t.setPadding(dp(3),0,dp(3),0);t.setTextColor(minute==selectedMinute?ACCENT:WHITE);t.setBackground(shape(minute==selectedMinute?0xff4a3028:PANEL,11,minute==selectedMinute?ACCENT:LINE));t.setClickable(true);t.setFocusable(false);t.setContentDescription("Showtime "+Schedule.time(minute));
    t.setOnClickListener(v->chooseTime(minute));row.addView(t,p);
   }add(timeContent,row);
  }
  persistDraft();if(keepPosition){existing.post(()->{if(showView==existing){existing.scrollTo(0,oldY);showScroll=existing.getScrollY();}});}
 }
 private void chooseTime(int minute){
  if(!Schedule.available(day,minute,ZonedDateTime.now())){toast("Choose a future, valid local time");refreshTimes(true);return;}
  if(draft.title.trim().isEmpty()){toast("Enter the movie title first");editMovie();return;}
  if(location.isEmpty()){toast("Choose a location first");selectLocation();return;}
  selectedMinute=minute;showPm=Schedule.isPm(minute);rememberScroll();tickets();
 }
 private RadioButton periodChoice(String label){
  RadioButton choice=new RadioButton(this);
  choice.setId(View.generateViewId());choice.setButtonDrawable((Drawable)null);
  choice.setGravity(Gravity.CENTER);choice.setText(label);choice.setTextSize(16);
  choice.setTypeface(Typeface.DEFAULT_BOLD);choice.setMinHeight(dp(48));pad(choice,6,8,6,8);
  int[] checked={android.R.attr.state_checked},normal={};
  StateListDrawable bg=new StateListDrawable();
  bg.addState(checked,shape(ACCENT,12,0));bg.addState(normal,shape(PANEL2,12,LINE));
  choice.setBackground(bg);choice.setTextColor(new ColorStateList(new int[][]{checked,normal},new int[]{BG,WHITE}));
  return choice;
 }
 private void customTime(){
  LocalTime current=LocalTime.now().plusMinutes(1);int initial=selectedMinute>=0?selectedMinute:current.getHour()*60+current.getMinute();
  Dialog dialog=new Dialog(this);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
  LinearLayout box=vertical();pad(box,0,4,0,8);
  TimePicker clock=new TimePicker(this,null,android.R.attr.timePickerStyle);clock.setIs24HourView(false);clock.setHour(initial/60);clock.setMinute(initial%60);add(box,clock);
  LinearLayout manual=vertical();manual.setVisibility(View.GONE);
  LinearLayout fields=horizontal();EditText hour=editField("Hour","",false),minute=editField("Minute","",false);hour.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);minute.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
  hour.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2)});minute.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2)});fields.addView(hour,new LinearLayout.LayoutParams(0,-2,1));fields.addView(text(":",24,WHITE,true));fields.addView(minute,new LinearLayout.LayoutParams(0,-2,1));add(manual,fields);
  hour.setGravity(Gravity.CENTER);minute.setGravity(Gravity.CENTER);
  hour.setTextSize(23);minute.setTextSize(23);pad(fields.getChildAt(1),10,0,10,0);
  space(manual,14);
  RadioGroup periods=new RadioGroup(this);periods.setOrientation(RadioGroup.HORIZONTAL);
  RadioButton am=periodChoice("AM"),pm=periodChoice("PM");
  periods.addView(am,new RadioGroup.LayoutParams(0,-2,1));
  RadioGroup.LayoutParams pmParams=new RadioGroup.LayoutParams(0,-2,1);pmParams.setMarginStart(dp(10));
  periods.addView(pm,pmParams);add(manual,periods);add(box,manual);
  final boolean[] keyboard={false};
  java.util.function.IntSupplier manualValue=()->{try{int h=Integer.parseInt(hour.getText().toString()),m=Integer.parseInt(minute.getText().toString());if(h<1||h>12||m<0||m>59)return -1;return ((h%12)+(periods.getCheckedRadioButtonId()==pm.getId()?12:0))*60+m;}catch(Exception ex){return -1;}};
  TextView toggle=button("Enter time with keyboard",false,null);toggle.setOnClickListener(v->{
   if(!keyboard[0]){
    int h=clock.getHour();hour.setText(Integer.toString(h%12==0?12:h%12));minute.setText(String.format(Locale.US,"%02d",clock.getMinute()));periods.check(h>=12?pm.getId():am.getId());clock.setVisibility(View.GONE);manual.setVisibility(View.VISIBLE);toggle.setText("Use clock");keyboard[0]=true;if(dialog.getWindow()!=null)dialog.getWindow().setLayout(Math.min(dp(420),getResources().getDisplayMetrics().widthPixels-dp(16)),dp(290));
   }else{int time=manualValue.getAsInt();if(time<0){toast("Enter a valid hour and minute");return;}clock.setHour(time/60);clock.setMinute(time%60);manual.setVisibility(View.GONE);clock.setVisibility(View.VISIBLE);toggle.setText("Enter time with keyboard");keyboard[0]=false;if(dialog.getWindow()!=null)dialog.getWindow().setLayout(Math.min(dp(420),getResources().getDisplayMetrics().widthPixels-dp(16)),Math.min(dp(590),getResources().getDisplayMetrics().heightPixels-dp(30)));}
  });add(box,toggle);
  LinearLayout surface=vertical();surface.setBackground(shape(PANEL,22,LINE));pad(surface,16,12,16,14);
  add(surface,text("Custom showtime",22,WHITE,true));space(surface,8);
  ScrollView scroll=scroller(box);surface.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout footer=horizontal();TextView cancel=button("Cancel",false,dialog::dismiss),confirm=button("Confirm",true,()->{
   clock.clearFocus();int time=keyboard[0]?manualValue.getAsInt():clock.getHour()*60+clock.getMinute();
   if(time<0||!Schedule.available(day,time,ZonedDateTime.now())){toast("Choose a future, valid local time");return;}
   dialog.dismiss();chooseTime(time);
  });
  confirm.setContentDescription("Confirm");cancel.setContentDescription("Cancel");
  LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,dp(48),1);left.setMargins(0,0,dp(6),0);footer.addView(cancel,left);LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(0,dp(48),1);right.setMargins(dp(6),0,0,0);footer.addView(confirm,right);add(surface,footer);
  periods.setOnCheckedChangeListener((group,id)->{if(keyboard[0]){((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(hour.getWindowToken(),0);hour.clearFocus();minute.clearFocus();}});
  dialog.setContentView(surface);dialog.setCanceledOnTouchOutside(true);Window window=dialog.getWindow();if(window!=null){window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);window.setDimAmount(.7f);window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);}
  dialog.show();if(window!=null)window.setLayout(Math.min(dp(420),getResources().getDisplayMetrics().widthPixels-dp(16)),Math.min(dp(590),getResources().getDisplayMetrics().heightPixels-dp(30)));

 }
 private EditText editField(String label,String value,boolean multiline){EditText e=new EditText(this);e.setTextColor(WHITE);e.setHintTextColor(MUTED);e.setTextSize(16);e.setHint(label);e.setText(value);e.setSingleLine(!multiline);
  StateListDrawable bg=new StateListDrawable();
  bg.addState(new int[]{android.R.attr.state_focused},shape(PANEL2,13,ACCENT));
  bg.addState(new int[]{},shape(PANEL2,13,LINE));
  e.setBackground(bg);pad(e,14,12,14,12);e.setMinHeight(dp(50));
  if(multiline){e.setMinLines(3);e.setGravity(Gravity.TOP);}return e;}
 private void editMovie(){
  if(draft==null)return;rememberScroll();LinearLayout box=vertical();pad(box,20,6,20,12);String[] labels={"Title","Description","Content rating (e.g. PG-13)","Duration (e.g. 2 hr 15 min)","Genre (separate with commas)","Release date"};
  String[] values={draft.title,draft.description,draft.rating,draft.duration,draft.genre,draft.release};EditText[] ed=new EditText[labels.length];
  for(int i=0;i<labels.length;i++){add(box,text(labels[i],13,MUTED,false));ed[i]=editField(labels[i],values[i],i==1);space(box,5);add(box,ed[i]);space(box,14);}
  AlertDialog d=new AlertDialog.Builder(this).setTitle("Edit movie").setView(scroller(box)).setNegativeButton("Cancel",null).setPositiveButton("Done",null).create();
  Runnable commit=()->{String rawTitle=ed[0].getText().toString();draft.title=MovieTitle.clean(rawTitle,draft.link);String entered=ed[1].getText().toString().trim();if(!entered.equals(values[1])||!MovieDetails.hasDescription(draft.description))draft.description=entered;String enteredRating=ed[2].getText().toString().trim();if(!enteredRating.equals(values[2])||draft.rating.isEmpty())draft.rating=enteredRating;String enteredDuration=ed[3].getText().toString().trim();if(!enteredDuration.equals(values[3])||draft.duration.isEmpty())draft.duration=MovieFormat.duration(enteredDuration);String enteredGenre=ed[4].getText().toString().trim();if(!enteredGenre.equals(values[4])||draft.genre.isEmpty())draft.genre=enteredGenre;String enteredRelease=ed[5].getText().toString().trim();if(!enteredRelease.equals(values[5])||draft.release.isEmpty())draft.release=MovieFormat.release(enteredRelease);};
  TextView section=text("Movie poster",18,WHITE,true);pad(section,0,8,0,10);add(box,section);
  menuItem(box,"poster","Refresh official poster","",ACCENT,()->{commit.run();d.dismiss();requestPoster(draft,true,true);toast("Looking for the official poster…");showtimes();});
  menuItem(box,"search","Find poster online","",WHITE,()->{commit.run();d.dismiss();openArtworkBrowser("poster");});
  menuItem(box,"restore","Choose poster from phone","",WHITE,()->{commit.run();d.dismiss();pickImage("poster");});
  d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->{if(MovieTitle.clean(ed[0].getText().toString(),draft.link).isEmpty()){ed[0].setError("Enter a movie name");return;}commit.run();d.dismiss();if(!ScreeningIdentity.normalize(values[0]).equals(ScreeningIdentity.normalize(draft.title))||!ScreeningIdentity.year(values[5]).equals(ScreeningIdentity.year(draft.release))){
    new AlertDialog.Builder(this).setTitle("Movie identity changed").setMessage("Refresh automatically retrieved movie details and artwork? Manually chosen artwork will be kept.").setNegativeButton("Keep existing",(a,b)->showtimes()).setPositiveButton("Refresh",(a,b)->{
     if(draft==null)return;draft.link="";draft.imdbUrl="";draft.tmdbUrl="";if(values[1].equals(ed[1].getText().toString().trim()))draft.description="";if(values[2].equals(ed[2].getText().toString().trim()))draft.rating="";if(values[3].equals(ed[3].getText().toString().trim()))draft.duration="";if(values[4].equals(ed[4].getText().toString().trim()))draft.genre="";
     if(!manualPoster(draft)){draft.poster="";draft.posterPolicy=0;draft.posterOrigin="";}requestArtwork(draft,true);showtimes();
    }).show();
   }else{requestArtwork(draft,false);showtimes();}}));d.show();
 }
 private void pickImage(String kind){pendingImage="poster";try{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("image/*");startActivityForResult(i,PICK_IMAGE);}catch(Exception e){toast("No image picker available");showtimes();}}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==EXPORT_BACKUP||request==IMPORT_BACKUP){if(result==RESULT_OK&&data!=null)backupResult(request,data.getData());return;}if(request==PICK_ALARM){Movie m=savedById(pendingReminderId);pendingReminderId="";if(m!=null){if(result==RESULT_OK&&data!=null){Uri uri=data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);m.reminderSound=MovieReminders.selectedSound(uri);reminderChanged(m);}reminderMenu(m);}return;}if(request==PICK_IMAGE&&result==RESULT_OK&&data!=null&&draft!=null){
   Uri uri=data.getData();String id=draft.id,title=draft.title,kind="poster";pool.submit(()->{
    String path="";try(InputStream input=getContentResolver().openInputStream(uri)){path=new Importer(this).saveBitmap(Importer.readLimited(input,15*1024*1024),id+"_"+kind+"_selected_"+UUID.randomUUID(),false);}catch(Exception ignored){}
    final String file=path;runOnUiThread(()->{if(isDestroyed()||draft==null||!draft.id.equals(id)||!draft.title.equals(title))return;if(file.isEmpty())toast("Choose a vertical movie poster");else applyArtwork(id,title,kind,file,true);showtimes();});
   });
  }
 }

 private float posterAspect(String file){
  if(hasImage(file)){BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;BitmapFactory.decodeFile(file,opts);if(opts.outWidth>0&&opts.outHeight>0)return (float)opts.outHeight/opts.outWidth;}
  return 1.5f;
 }
 private boolean hasImage(String file){return file!=null&&!file.isEmpty()&&new File(file).isFile();}
 private String artworkKey(Movie movie,String kind){return movie.id+"|"+movie.title+"|"+PosterSearch.releaseYear(movie.title,movie.release)+"|"+kind;}
 private boolean artworkPending(Movie movie,String kind){return movie!=null&&activeArtwork.contains(artworkKey(movie,kind));}
 private String metadataKey(Movie m){return m.id+"|"+m.title+"|"+PosterSearch.releaseYear(m.title,m.release);}
 private boolean metadataRunning(Movie m){
  if(m==null)return false;String prefix=m.id+"|"+m.title+"|";
  for(String active:metadataTokens.keySet())if(active.startsWith(prefix))return true;
  return false;
 }
 private boolean metadataPending(Movie m){return metadataRunning(m);}
 private boolean metadataCurrent(Movie movie,String id,String title,String release,String link){
  if(movie==null||!movie.id.equals(id)||!movie.title.equals(title)||!movie.link.equals(link))return false;
  String oldYear=PosterSearch.releaseYear(title,release),year=PosterSearch.releaseYear(title,movie.release);
  return oldYear.isEmpty()||oldYear.equals(year);
 }
 private void requestMetadata(Movie movie,boolean force){
  if(!foreground||movie==null||movie.title.trim().isEmpty()||movie.id.isEmpty())return;
  MovieDetails existing=Importer.detailsOf(movie);
  if(!existing.needsMore())return;
  String prefix=movie.id+"|"+movie.title+"|";
  for(String active:metadataTokens.keySet())if(active.startsWith(prefix))return;
  String key=metadataKey(movie);if(!metadataRetry.begin(key,android.os.SystemClock.elapsedRealtime(),force))return;
  String id=movie.id,title=movie.title,release=movie.release,link=movie.link,imdb=movie.imdbUrl,tmdb=movie.tmdbUrl;
  Object token=new Object();metadataTokens.put(key,token);
  if(force)Importer.clearAppleCache(movie.title);
  if("showtimes".equals(stage)&&detailText!=null&&detailText.isAttachedToWindow())renderMetadataHeader();
  else if("receipt".equals(stage)&&receiptView!=null&&receiptView.isAttachedToWindow()&&movie.id.equals(receiptId))refreshReceipt(movie.id);
  boolean[] changed={false}; // read/written only on the UI thread
  lookupJobs.put(key,metadataPool.submit(()->{
   MovieDetails details=existing;
   try{details=new Importer(this).findMetadata(title,release,link,imdb,tmdb,existing,partial->runOnUiThread(()->
    acceptMetadata(key,token,id,title,release,link,partial,false,changed)));}catch(Exception | LinkageError ignored){}
   final MovieDetails result=details;
   runOnUiThread(()->acceptMetadata(key,token,id,title,release,link,result,true,changed));
  }));
 }
 private void acceptMetadata(String key,Object token,String id,String title,String release,String link,MovieDetails result,boolean finished,boolean[] progress){
  if(isFinishing()||isDestroyed()||metadataTokens.get(key)!=token||!metadataRetry.active(key))return;
  Movie saved=savedById(id),updated=null;
  boolean savedChanged=false,draftChanged=false,genreChanged=false;
  if(metadataCurrent(saved,id,title,release,link)){
   String oldGenre=saved.genre;savedChanged=applyMetadata(saved,result);genreChanged=!oldGenre.equals(saved.genre);updated=saved;
   if(savedChanged){for(String g:splitGenres(saved.genre))addUnique(genres,g);sortGenres();persist();}
  }
  if(metadataCurrent(draft,id,title,release,link)){
   draftChanged=applyMetadata(draft,result);updated=draft;
   if(draftChanged)persistDraft();
  }
  progress[0]|=savedChanged||draftChanged;
  if(finished){
   metadataTokens.remove(key);lookupJobs.remove(key);
   String nextKey=updated==null?key:metadataKey(updated);
   metadataRetry.finish(key,nextKey,updated!=null&&Importer.detailsOf(updated).needsMore(),progress[0],android.os.SystemClock.elapsedRealtime());
  }
  if(savedChanged)requestArtwork(saved,false);
  if(draftChanged)requestArtwork(draft,false);
  if(draftChanged||(finished&&metadataCurrent(draft,id,title,release,link)))renderMetadataHeader();
  if("receipt".equals(stage)&&(savedChanged||(finished&&metadataCurrent(saved,id,title,release,link))))refreshReceipt(id);
  else if("home".equals(stage)&&savedChanged){if(genreChanged)home();else refreshHomeRows();}
 }
 private boolean applyMetadata(Movie m,MovieDetails result){
  MovieDetails existing=Importer.detailsOf(m);
  return Importer.fillDetails(m,existing.fillVerified(result));
 }
 private void promptDescription(Movie movie,boolean saveAfter){
  if(movie==null)return;
  String key=movie.id+"|"+movie.title;boolean isDraft=movie==draft;
  LinearLayout box=vertical();pad(box,20,8,20,12);
  add(box,text(metadataPending(movie)?"Description is optional. Enter one now, or cancel to let the online search finish.":"Description is optional. Enter the movie's synopsis below.",14,MUTED,false));
  space(box,8);EditText entry=editField("Movie description",MovieDetails.hasDescription(movie.description)?movie.description:"",true);add(box,entry);
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Add movie description").setView(box).setNegativeButton("Cancel",null).setPositiveButton(saveAfter?"Save movie":"Save description",null).create();
  dialog.setOnShowListener(v->dialog.getButton(-1).setOnClickListener(w->{
   Movie current=isDraft?draft:savedById(movie.id);
   if(current==null||!(current.id+"|"+current.title).equals(key)){dialog.dismiss();return;}
   String value=entry.getText().toString().trim();
   if(!MovieDetails.hasDescription(value)){
    if(MovieDetails.hasDescription(current.description)&&value.isEmpty())value=current.description;
    else{entry.setError("Enter the movie description");return;}
   }
   current.description=value;dialog.dismiss();
   if(isDraft){if(saveAfter)saveMovie();else{rememberScroll();showtimes();}}
   else{persist();refreshReceipt(current.id);}
  }));dialog.show();
 }
 private void requestArtwork(Movie movie,boolean force){
  if(movie==null||movie.title.trim().isEmpty()||movie.id.isEmpty())return;
  requestPoster(movie,force,false);

 }
 private static final class BrowserPosterJob{
  final String id,title,release,initial,key;final boolean explicit;
  int probes=0;boolean plain=true;final Set<String> tried=new HashSet<>();
  BrowserPosterJob(String id,String title,String release,String initial,String key,boolean explicit){this.id=id;this.title=title;this.release=release;this.initial=initial;this.key=key;this.explicit=explicit;}
 }
 private boolean posterJobCurrent(BrowserPosterJob job){
  if(draft!=null&&draft.id.equals(job.id)&&draft.title.equals(job.title)&&PosterSearch.releaseYear(draft.title,draft.release).equals(PosterSearch.releaseYear(job.title,job.release)))return true;
  for(Movie m:movies)if(m.id.equals(job.id)&&m.title.equals(job.title)&&PosterSearch.releaseYear(m.title,m.release).equals(PosterSearch.releaseYear(job.title,job.release)))return true;
  return false;
 }
 /** Raw Google HTML is sometimes only a JavaScript document. Load a
  * standard Google image search in a browser view and read its visible
  * result DOM after it finishes. No challenge solving or credentials. */
 private void startNextBrowserPoster(){
  if(browserPoster!=null||isFinishing()||isDestroyed())return;
  while(!posterQueue.isEmpty()){
   BrowserPosterJob next=posterQueue.removeFirst();
   if(!posterJobCurrent(next)){activeArtwork.remove(next.key);continue;}
   browserPoster=next;break;
  }
  if(browserPoster==null)return;
  BrowserPosterJob job=browserPoster;
  try{
   posterWeb=new WebView(this);WebView web=posterWeb;
   // Keep the browser underneath the opaque app content at a full viewport
   // size, so normal page rendering/lazy image loading works without taking
   // over the user's currently selected date or showtime.
   if(root.getParent() instanceof FrameLayout)((FrameLayout)root.getParent()).addView(web,0,new FrameLayout.LayoutParams(-1,-1));
   web.setFocusable(false);web.setFocusableInTouchMode(false);web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
   WebSettings ws=web.getSettings();ws.setJavaScriptEnabled(true);ws.setDomStorageEnabled(true);ws.setAllowFileAccess(false);ws.setAllowContentAccess(false);ws.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
   web.setWebViewClient(new WebViewClient(){
    @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
     Uri u=r.getUrl();String h=u.getHost();return !"https".equalsIgnoreCase(u.getScheme())||h==null||!(h.equals("google.com")||h.endsWith(".google.com"));
    }
    @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){return blockedWebResource(r);}
    @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){if(browserPoster==job)finishBrowserPoster(job,new Importer.PosterResult("",0));return true;}
   });
   web.loadUrl(browserArtworkUrl(job,true));
   clockHandler.postDelayed(()->probeBrowserPoster(job),3500);
  }catch(Exception e){finishBrowserPoster(job,new Importer.PosterResult("",0));}
 }
 private String browserArtworkUrl(BrowserPosterJob job,boolean first){return PosterSearch.searchUrl(false,PosterSearch.broadQuery(job.title,job.release,first));}
 private void probeBrowserPoster(BrowserPosterJob job){
  if(browserPoster!=job||posterWeb==null||isFinishing()||isDestroyed())return;
  if(!posterJobCurrent(job)){finishBrowserPoster(job,new Importer.PosterResult("",0));return;}
  if(job.probes++>=5){
   if(job.plain){job.plain=false;job.probes=0;posterWeb.loadUrl(browserArtworkUrl(job,false));clockHandler.postDelayed(()->probeBrowserPoster(job),3500);}
   else finishBrowserPoster(job,new Importer.PosterResult("",0));
   return;
  }
  String url=posterWeb.getUrl();
  if(!GoogleCoverSearch.resultPage(url)){clockHandler.postDelayed(()->probeBrowserPoster(job),2000);return;}
  try{posterWeb.evaluateJavascript(GoogleCoverSearch.snapshotScript(),value->{
   if(browserPoster!=job||posterWeb==null)return;
   String html="";try{Object parsed=new JSONTokener(value).nextValue();if(parsed instanceof String)html=(String)parsed;}catch(Exception ignored){}
   if(html.isEmpty()){clockHandler.postDelayed(()->probeBrowserPoster(job),2000);return;}
    List<PosterSearch.Candidate> posters=new ArrayList<>();
    try{for(PosterSearch.Candidate candidate:PosterSearch.broadCandidates(org.jsoup.Jsoup.parse(html,url),job.title,job.release))if(!job.tried.contains(candidate.url))posters.add(candidate);}catch(Exception ignored){}
    if(posters.isEmpty()){clockHandler.postDelayed(()->probeBrowserPoster(job),2000);return;}
    List<PosterSearch.Candidate> batch=new ArrayList<>(posters.subList(0,Math.min(6,posters.size())));for(PosterSearch.Candidate c:batch)job.tried.add(c.url);
    pool.submit(()->{
     Importer.PosterResult found;try{found=new Importer(this).tryRenderedPosters(batch,job.id,System.currentTimeMillis()+10000L);}catch(Exception ignored){found=new Importer.PosterResult("",0);}
     final Importer.PosterResult result=found;runOnUiThread(()->{if(browserPoster!=job)return;if(!result.path.isEmpty())finishBrowserPoster(job,result);else clockHandler.postDelayed(()->probeBrowserPoster(job),1200);});
    });
  });}catch(Exception e){clockHandler.postDelayed(()->probeBrowserPoster(job),2000);}
 }
 private void finishBrowserPoster(BrowserPosterJob job,Importer.PosterResult result){
  if(browserPoster!=job)return;browserPoster=null;destroyPosterBrowser();completePoster(job,result);startNextBrowserPoster();
 }
 private void destroyPosterBrowser(){
  if(posterWeb==null)return;WebView web=posterWeb;posterWeb=null;
  try{web.stopLoading();if(web.getParent() instanceof ViewGroup)((ViewGroup)web.getParent()).removeView(web);web.destroy();}catch(Exception ignored){}
 }
 private boolean manualPoster(Movie m){return "manual".equals(m.posterOrigin)||(m.poster!=null&&m.poster.contains("_poster_selected_"));}
 private void requestPoster(Movie movie,boolean retry,boolean explicit){
  if(movie==null||movie.title.trim().isEmpty()||movie.id.isEmpty())return;
  boolean has=hasImage(movie.poster);
  if(!explicit&&has&&(manualPoster(movie)||movie.posterPolicy>=PosterSearch.POLICY||("official".equals(movie.posterOrigin)&&movie.posterPolicy>=2)))return;
  String key=artworkKey(movie,"poster"),attemptKey=key;
  if(activeArtwork.contains(key)||(!explicit&&activeArtwork.size()>=12)||(!retry&&!explicit&&attemptedArtwork.contains(attemptKey)))return;
  activeArtwork.add(key);attemptedArtwork.add(attemptKey);
  BrowserPosterJob job=new BrowserPosterJob(movie.id,movie.title,movie.release,movie.poster,key,explicit);
  String link=movie.link,knownImdb=movie.imdbUrl;
  String panelPoster=explicit?"":movie.panelPoster;movie.panelPoster="";
  lookupJobs.put(job.key,artPool.submit(()->{
   Importer.PosterResult found;try{
    Importer loader=new Importer(this);
    String path=panelPoster.isEmpty()?"":loader.saveAutoImage(panelPoster,"https://www.google.com/",job.id+"_panel",ArtworkSearch.Kind.POSTER);
    found=path.isEmpty()?loader.findPoster(job.title,job.release,job.id,link,knownImdb):new Importer.PosterResult(path,PosterSearch.LIKELY_OFFICIAL);
   }catch(Exception e){found=new Importer.PosterResult("",0);}
   final Importer.PosterResult result=found;
   runOnUiThread(()->{
    lookupJobs.remove(job.key);
    if(isFinishing()||isDestroyed())return;
    if(!posterJobCurrent(job)){activeArtwork.remove(job.key);return;}
    if(!result.path.isEmpty()||(!job.explicit&&hasImage(job.initial)))completePoster(job,result);
    else{posterQueue.addFirst(job);startNextBrowserPoster();}
   });
  }));
 }
 private void completePoster(BrowserPosterJob job,Importer.PosterResult result){
  activeArtwork.remove(job.key);if(isFinishing()||isDestroyed())return;
  boolean changed=false;
  for(Movie saved:movies)if(saved.id.equals(job.id)&&saved.title.equals(job.title)&&PosterSearch.releaseYear(saved.title,saved.release).equals(PosterSearch.releaseYear(job.title,job.release)))changed|=updatePoster(saved,result,job.explicit,job.initial);
  if(draft!=null&&draft.id.equals(job.id)&&draft.title.equals(job.title)&&PosterSearch.releaseYear(draft.title,draft.release).equals(PosterSearch.releaseYear(job.title,job.release)))updatePoster(draft,result,job.explicit,job.initial);
  if(changed)persist();
  if("showtimes".equals(stage)&&draft!=null&&draft.id.equals(job.id))renderMovieHeader();
  else if("home".equals(stage))refreshHomeRows();else if("receipt".equals(stage))refreshReceipt(job.id);
  if(job.explicit){if(result.path.isEmpty())toast("No matching poster found. Try Find poster online.");else if(result.tier>=PosterSearch.LIKELY_OFFICIAL)toast("Movie poster updated");else toast("Official poster unavailable. Used a movie-related image.");}
 }
 private boolean updatePoster(Movie m,Importer.PosterResult result,boolean explicit,String initial){
  boolean has=hasImage(m.poster),manual=manualPoster(m);
  // Do not overwrite a newer manual choice made while a search was running.
  if(manual&&!Objects.equals(initial,m.poster))return false;
  if(PosterSearch.canReplaceExisting(has,manual,explicit,result.tier)&&!result.path.isEmpty()){
   m.poster=result.path;m.posterOrigin=result.tier>=PosterSearch.LIKELY_OFFICIAL?"official":"fallback";m.posterPolicy=PosterSearch.POLICY;return true;
  }
  // Check each legacy poster once after upgrade; if official artwork was
  // unavailable, keep the old picture rather than swapping it for another guess.
  if(has&&!manual&&m.posterPolicy<PosterSearch.POLICY){m.posterPolicy=PosterSearch.POLICY;if(m.posterOrigin.isEmpty())m.posterOrigin="legacy";return true;}
  return false;
 }
 private void applyArtwork(String id,String title,String kind,String file,boolean replace){
  if(file==null||file.isEmpty())return;boolean changed=false;
  for(Movie m:movies)if((draft==null||!draft.id.equals(id))&&m.id.equals(id)&&m.title.equals(title)){
   if((replace||!hasImage(m.poster))){m.poster=file;m.posterOrigin="manual";m.posterPolicy=PosterSearch.POLICY;changed=true;}
  }
  if(draft!=null&&draft.id.equals(id)&&draft.title.equals(title)){
   if((replace||!hasImage(draft.poster))){draft.poster=file;draft.posterOrigin="manual";draft.posterPolicy=PosterSearch.POLICY;}
  }
  if(changed)persist();persistDraft();
 }
 /** Visible browser fallback. Works with the normal image search page and lets
  * the user choose an exact poster/still, without exposing a JS bridge. */
 private void openArtworkBrowser(String kind){
  if(draft==null)return;if(draft.title.trim().isEmpty()){toast("Enter the movie title first");editMovie();return;}
  rememberScroll();pendingImage=kind;start("artwork");artworkPickBusy=false;
  titleBar("Find poster",()->showtimes());
  String queryTitle=draft.title,release=draft.release;
  LinearLayout controls=horizontal();pad(controls,12,0,12,8);
  TextView google=button("Google",false,()->{if(artworkView!=null)artworkView.loadUrl(PosterSearch.searchUrl(false,PosterSearch.officialQuery(queryTitle,release)));});TextView bing=button("Bing",false,()->{if(artworkView!=null)artworkView.loadUrl(PosterSearch.searchUrl(true,PosterSearch.officialQuery(queryTitle,release)));});
  LinearLayout.LayoutParams gp=new LinearLayout.LayoutParams(0,dp(50),1);gp.setMargins(0,0,dp(5),0);controls.addView(google,gp);
  LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,dp(50),1);bp.setMargins(dp(5),0,0,0);controls.addView(bing,bp);add(root,controls);
  TextView instructions=text("Press and hold a vertical movie poster to use it.",13,MUTED,false);pad(instructions,16,0,16,9);add(root,instructions);
  WebView web=new WebView(this);artworkView=web;web.setBackgroundColor(BG);WebSettings settings=web.getSettings();settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
  web.setWebViewClient(new WebViewClient(){@Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){return !NetworkSafety.syntax(request.getUrl().toString());}@Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){return blockedWebResource(r);}});
  web.setOnLongClickListener(v->{
   WebView.HitTestResult hit=web.getHitTestResult();
   if(hit==null)return false;int type=hit.getType();
   if(type==WebView.HitTestResult.IMAGE_TYPE||type==WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE){
    String found=hit.getExtra();
    if(type==WebView.HitTestResult.IMAGE_TYPE&&ArtworkSearch.isImageUrl(found)){confirmArtwork(found,web.getUrl(),kind);return true;}
    android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper()){
     @Override public void handleMessage(Message msg){Bundle b=msg.getData();String src=b.getString("src");if(src==null||src.isEmpty())src=b.getString("url");if(ArtworkSearch.isImageUrl(src))confirmArtwork(src,web.getUrl(),kind);else toast("Open the image first, then press and hold it.");}
    };web.requestFocusNodeHref(handler.obtainMessage());return true;
   }return false;
  });
  root.addView(web,new LinearLayout.LayoutParams(-1,0,1));LinearLayout bottom=horizontal();pad(bottom,12,8,12,8);bottom.addView(button("From phone",false,()->{showtimes();pickImage(kind);}),new LinearLayout.LayoutParams(0,dp(48),1));TextView pasted=button("Image link",false,()->pasteArtworkLink(kind));LinearLayout.LayoutParams pl=new LinearLayout.LayoutParams(0,dp(48),1);pl.setMargins(dp(8),0,0,0);bottom.addView(pasted,pl);add(root,bottom);
  web.loadUrl(PosterSearch.searchUrl(false,PosterSearch.officialQuery(queryTitle,release)));
 }
 private WebResourceResponse blockedWebResource(WebResourceRequest request){
  String url=request.getUrl().toString();if(url.startsWith("data:image/"))return null;
  try{NetworkSafety.check(url);return null;}catch(Exception e){return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));}
 }
 private void pasteArtworkLink(String kind){LinearLayout box=vertical();pad(box,20,12,20,8);EditText e=editField("https://…","",false);e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);add(box,e);new AlertDialog.Builder(this).setTitle("Image link").setView(box).setNegativeButton("Cancel",null).setPositiveButton("Use image",(d,i)->{String url=e.getText().toString().trim();if(ArtworkSearch.isImageUrl(url))downloadSelectedArtwork(url,"",kind);else toast("Enter a direct HTTPS image link.");}).show();}
 private void confirmArtwork(String url,String referer,String kind){if(artworkPickBusy)return;new AlertDialog.Builder(this).setTitle("Use this poster?").setNegativeButton("Cancel",null).setPositiveButton("Use image",(d,i)->downloadSelectedArtwork(url,referer,kind)).show();}
 private void downloadSelectedArtwork(String url,String referer,String kind){
  if(draft==null||artworkPickBusy)return;artworkPickBusy=true;String id=draft.id,title=draft.title;toast("Saving image…");
  pool.submit(()->{String path=new Importer(this).saveSelectedImage(url,referer,id+"_"+kind+"_selected_"+UUID.randomUUID(),false);runOnUiThread(()->{
   artworkPickBusy=false;if(isFinishing()||isDestroyed())return;if(path.isEmpty()){toast("Choose a valid vertical movie poster.");return;}
   applyArtwork(id,title,kind,path,true);if(draft!=null&&draft.id.equals(id)&&"artwork".equals(stage))showtimes();else if(draft!=null&&draft.id.equals(id)&&"showtimes".equals(stage)){rememberScroll();showtimes();}else if("home".equals(stage))home();
  });});
 }
 private void tickets(){
  if(draft==null){home();return;}
  start("tickets");
  LinearLayout body=vertical();pad(body,22,24,22,24);root.addView(scroller(body),new LinearLayout.LayoutParams(-1,0,1));
  add(body,text("Choose guests",25,WHITE,true));space(body,15);
  LinearLayout hero=horizontal();hero.setBackground(shape(PANEL,14,LINE));pad(hero,12,12,12,12);
  FrameLayout picture=art(draft.poster,draft.title);if(picture.getChildCount()>1)((ImageView)picture.getChildAt(picture.getChildCount()-1)).setScaleType(ImageView.ScaleType.FIT_CENTER);hero.addView(picture,new LinearLayout.LayoutParams(dp(68),dp(102)));
  LinearLayout summary=vertical();pad(summary,12,0,0,0);add(summary,text(draft.title,22,WHITE,true));space(summary,5);add(summary,text(dayLabel(day)+" · "+Schedule.time(selectedMinute),14,ACCENT,true));add(summary,text(location,13,MUTED,false));hero.addView(summary,new LinearLayout.LayoutParams(0,-2,1));add(body,hero);space(body,20);
  String[] guestLabels={"Adults","Children","Seniors"};
  for(int i=0;i<guestLabels.length;i++){
   final int index=i;
   LinearLayout row=horizontal();pad(row,14,10,14,10);row.setBackground(shape(PANEL,14,LINE));
   row.addView(text(guestLabels[i],18,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
   TextView quantity=text(String.valueOf(counts[i]),20,WHITE,true);quantity.setGravity(Gravity.CENTER);
   TextView minus=button("−",false,()->{if(counts[index]>0){counts[index]--;quantity.setText(String.valueOf(counts[index]));persistDraft();}});minus.setContentDescription("Remove "+new String[]{"Adult","Child","Senior"}[i]+" ticket");row.addView(minus,new LinearLayout.LayoutParams(dp(48),dp(48)));
   row.addView(quantity,new LinearLayout.LayoutParams(dp(44),-2));
   TextView plus=button("+",false,()->{if(counts[index]<99){counts[index]++;quantity.setText(String.valueOf(counts[index]));persistDraft();}});plus.setContentDescription("Add "+new String[]{"Adult","Child","Senior"}[i]+" ticket");row.addView(plus,new LinearLayout.LayoutParams(dp(48),dp(48)));
   add(body,row);space(body,12);
  }
  Switch reminder=switchRow(body,"Showtime reminder","Notify at the saved time",draft.reminderEnabled);reminder.setOnCheckedChangeListener((v,on)->{draft.reminderEnabled=on;persistDraft();});
  space(body,12);add(body,button("Purchase and print receipt",true,()->saveMovie()));
  space(body,16);add(body,button("Back to showtimes",false,()->showtimes()));
 }
 private void saveMovie(){
  if(draft==null||draft.title.trim().isEmpty())return;
  if(counts[0]+counts[1]+counts[2]==0){toast("Choose at least one guest");return;}
  if(location.isEmpty()){toast("Choose a location first");showtimes();selectLocation();return;}
  if(!Schedule.available(day,selectedMinute,ZonedDateTime.now())){toast("That showtime has passed. Choose another time.");showPm=Schedule.availablePeriod(day,showPm,LocalDateTime.now());showtimes();return;}

  ArrayList<Movie> matches=new ArrayList<>();
  for(Movie candidate:movies){if(candidate.id.equals(draft.id)){commitScreening(candidate);return;}if(ScreeningIdentity.same(draft.title,draft.release,draft.link,draft.imdbUrl,candidate.title,candidate.release,candidate.link,candidate.imdbUrl))matches.add(candidate);}
  if(matches.isEmpty()){commitScreening(null);return;}
  LinearLayout box=vertical();final Dialog[] menu={null};
  add(box,text("Movie already saved",22,WHITE,true));space(box,6);
  add(box,text(draft.title,15,MUTED,false));space(box,14);
  menuItem(box,"calendar","Update existing screening",matches.size()==1?screeningLabel(matches.get(0)):"Choose which screening to replace",WHITE,()->{
   menu[0].dismiss();
   if(matches.size()==1)commitScreening(matches.get(0));else chooseScreening(matches);
  });
  menuItem(box,"add","Create another screening","Keep your existing screenings",ACCENT,()->{menu[0].dismiss();commitScreening(null);});
  menu[0]=sheet(box,button("Cancel",false,()->menu[0].dismiss()));
 }
 private void chooseScreening(List<Movie> matches){
  LinearLayout box=vertical();final Dialog[] menu={null};
  add(box,text("Choose screening to update",21,WHITE,true));space(box,12);
  for(Movie movie:matches)menuItem(box,"calendar",movie.title,screeningLabel(movie),WHITE,()->{
   menu[0].dismiss();commitScreening(movie);
  });
  menu[0]=sheet(box,button("Cancel",false,()->menu[0].dismiss()));
 }
 private void commitScreening(Movie existing){
  if(draft==null)return;
  if(!Schedule.available(day,selectedMinute,ZonedDateTime.now())){toast("Choose a future showtime");showtimes();return;}
  draft.date=day.toString();draft.location=location;draft.minute=selectedMinute;draft.tickets=counts.clone();
  for(String genre:splitGenres(draft.genre))addUnique(genres,genre);sortGenres();
  if(existing!=null){
   if(!draft.id.equals(existing.id)){Importer.fillDetails(draft,Importer.detailsOf(existing));if(draft.poster.isEmpty()||manualPoster(existing)){draft.poster=existing.poster;draft.posterOrigin=existing.posterOrigin;draft.posterPolicy=existing.posterPolicy;}}
   draft.id=existing.id;draft.reminderSound=existing.reminderSound;draft.reminderLoop=existing.reminderLoop;movies.set(movies.indexOf(existing),draft);}else movies.add(0,draft);
  Movie saved=draft;receiptHistory.record(saved,System.currentTimeMillis());metadataFollowId=saved.id;persist();MovieReminders.dismiss(this,saved.id);MovieReminders.schedule(this,saved);
  {
   View previous=root;
   openReceipt(saved);
   if(prefs.getBoolean("print.enabled",true)&&TicketPrinter.motionAllowed(this)){
    // Cross-fade the outgoing checkout over the live receipt as the slot enters.
    ViewGroup parent=(ViewGroup)previous.getParent();
    if(parent!=null)parent.removeView(previous);
    FrameLayout host=(FrameLayout)root.getParent();
    previous.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    host.addView(previous,new FrameLayout.LayoutParams(-1,-1));
    outgoingCheckout=previous;
    previous.animate().alpha(0).setDuration(350).withEndAction(()->{host.removeView(previous);outgoingCheckout=null;}).start();
    printTickets(saved,false);
   }else maybePromptReminderAccess();
  }
 }
 @Override public void onBackPressed(){
  switch(BackNavigation.resolve(stage,activeGenre)){
   case SHOWTIMES:showtimes();return;
   case LEAVE_SHOWTIMES:backFromShowtimes();return;
   case MOVIES:importToken++;if(importJob!=null)importJob.cancel(true);home();return;
   case ALL_MOVIES:activeGenre=ALL;persist();home();return;
   default:super.onBackPressed();
  }
 }
 @Override protected void onDestroy(){closeMovieSearch();suggestionPool.shutdownNow();suggestionPosters.close();closePanelReader();if(genreMenu!=null)genreMenu.dismiss();foreground=false;importToken++;clockHandler.removeCallbacks(metadataRetryTick);clockHandler.removeCallbacks(clockRefresh);imageLoader.close();receiptSharePool.shutdown();pool.shutdownNow();artPool.shutdownNow();metadataPool.shutdownNow();posterQueue.clear();browserPoster=null;destroyPosterBrowser();clockHandler.removeCallbacksAndMessages(null);if(artworkView!=null){artworkView.stopLoading();if(artworkView.getParent() instanceof ViewGroup)((ViewGroup)artworkView.getParent()).removeView(artworkView);artworkView.destroy();artworkView=null;}super.onDestroy();}
}
