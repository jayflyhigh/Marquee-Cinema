package com.jayflyhigh.marquee.home;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.util.Log;
import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Device-local, full text movie index. Only verified identities are persisted. */
final class OfflineMovieCatalog extends SQLiteOpenHelper {
 private static OfflineMovieCatalog instance;
 private volatile boolean ready;
 private volatile int size;
 private volatile long lastUpdate;
 private final java.util.concurrent.ThreadPoolExecutor writer=new java.util.concurrent.ThreadPoolExecutor(1,1,0,java.util.concurrent.TimeUnit.MILLISECONDS,new java.util.concurrent.ArrayBlockingQueue<>(8),r->{Thread t=new Thread(r,"movie-catalog-writer");t.setDaemon(true);return t;},new java.util.concurrent.ThreadPoolExecutor.DiscardOldestPolicy());
 private static final String[] COLS={"title","year","imdb","tmdb","link","poster","description","genre","rating","duration","release","priority","aliases","people","keywords","franchise","popularity"};
 static synchronized OfflineMovieCatalog get(Context c){
  if(instance==null)instance=new OfflineMovieCatalog(c.getApplicationContext());return instance;
 }
 private final Context context;
 private OfflineMovieCatalog(Context c){super(c,"movie_search.db",null,1);context=c;setWriteAheadLoggingEnabled(true);}
 @Override public void onCreate(SQLiteDatabase db){
  db.execSQL("CREATE TABLE movies (_id INTEGER PRIMARY KEY, identity TEXT UNIQUE NOT NULL, title TEXT, year TEXT, imdb TEXT, tmdb TEXT, link TEXT, poster TEXT, description TEXT, genre TEXT, rating TEXT, duration TEXT, release TEXT, priority INTEGER, aliases TEXT, people TEXT, keywords TEXT, franchise TEXT, popularity INTEGER)");
  db.execSQL("CREATE VIRTUAL TABLE movie_fts USING fts4(terms, tokenize=unicode61)");
  db.execSQL("CREATE TABLE catalog_meta (k TEXT PRIMARY KEY,v INTEGER)");
 }
 @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion){}
 synchronized void warm(){
  if(ready)return;
  try{
   SQLiteDatabase db=getWritableDatabase();
   if(meta(db,"seed")!=1){
    db.beginTransaction();
    try(BufferedReader r=new BufferedReader(new InputStreamReader(new GZIPInputStream(context.getResources().openRawResource(com.jayflyhigh.marquee.cinema.R.raw.movie_catalog_seed)),"UTF-8"))){
     String line;
     while((line=r.readLine())!=null){
      String[] f=line.split("\t",-1);if(f.length!=9||!f[0].matches("tt\\d+")||!f[2].matches("(18|19|20)\\d{2}"))continue;
      String imdb="https://www.imdb.com/title/"+f[0]+"/";
      String link=f[8].matches("(m|tv)/[A-Za-z0-9_-]+")?"https://www.rottentomatoes.com/"+f[8]:imdb;
      put(db,new MovieSuggestions.Option(f[1],f[2],imdb,"",link,"","",new MovieDetails("","","","",f[2]),1,split(f[4]),new SearchIntelligence.Data(f[5],f[7],f[6],Integer.parseInt(f[3]))));
     }
     setMeta(db,"seed",1);setMeta(db,"updated",System.currentTimeMillis());db.setTransactionSuccessful();
    }finally{db.endTransaction();}
   }
   size=count(db);lastUpdate=meta(db,"updated");ready=true;
  }catch(Exception e){Log.w("MarqueeSearch","Offline catalog unavailable",e);}
 }
 int size(){return size;}
 long lastUpdate(){return lastUpdate;}
 boolean ready(){return ready;}
 private static int count(SQLiteDatabase db){try(Cursor c=db.rawQuery("SELECT count(*) FROM movies",null)){return c.moveToFirst()?c.getInt(0):0;}}
 private static long meta(SQLiteDatabase db,String key){try(Cursor c=db.rawQuery("SELECT v FROM catalog_meta WHERE k=?",new String[]{key})){return c.moveToFirst()?c.getLong(0):0;}}
 private static void setMeta(SQLiteDatabase db,String key,long value){db.execSQL("INSERT OR REPLACE INTO catalog_meta(k,v) VALUES (?,?)",new Object[]{key,value});}
 private static List<String> split(String v){return v.isEmpty()?Collections.emptyList():Arrays.asList(v.split("\\|"));}
 private static String str(Cursor c,String k){String value=c.getString(c.getColumnIndexOrThrow(k));return value==null?"":value;}
 private static MovieSuggestions.Option option(Cursor c){
  return new MovieSuggestions.Option(str(c,"title"),str(c,"year"),str(c,"imdb"),str(c,"tmdb"),str(c,"link"),str(c,"poster"),"",new MovieDetails(str(c,"description"),str(c,"genre"),str(c,"rating"),str(c,"duration"),str(c,"release")),c.getInt(c.getColumnIndexOrThrow("priority")),split(str(c,"aliases")),new SearchIntelligence.Data(str(c,"people"),str(c,"keywords"),str(c,"franchise"),c.getInt(c.getColumnIndexOrThrow("popularity"))));
 }
 private static String identity(MovieSuggestions.Option o){return !o.imdbId.isEmpty()?o.imdbId:!o.tmdbId.isEmpty()?o.tmdbId:o.identityTitle+":"+o.year;}
 private static void put(SQLiteDatabase db,MovieSuggestions.Option o){
  if(!o.valid()||o.imdb.isEmpty()&&o.tmdb.isEmpty()&&o.link.isEmpty())return;
  String id=identity(o);
  long row=-1;
  try(Cursor c=db.query("movies",null,"identity=?",new String[]{id},null,null,null)){
   if(c.moveToFirst()){row=c.getLong(c.getColumnIndexOrThrow("_id"));MovieSuggestions.Option old=option(c);if(old.same(o))o=old.merge(o);if(old.sameRecord(o))return;}
  }
  ContentValues v=new ContentValues();v.put("identity",id);
  String[] values={o.title,o.year,o.imdb,o.tmdb,o.link,o.poster,o.details.description,o.details.genre,o.details.rating,o.details.duration,o.details.release,Integer.toString(o.priority),String.join("|",o.aliases),o.search.people,o.search.keywords,o.search.franchise,Integer.toString(o.search.popularity)};
  for(int i=0;i<COLS.length;i++)v.put(COLS[i],values[i]);
  if(row<0)row=db.insertOrThrow("movies",null,v);else db.update("movies",v,"_id=?",new String[]{Long.toString(row)});
  String titles=o.title+" "+String.join(" ",o.aliases);
  StringBuilder terms=new StringBuilder(SearchIntelligence.norm(titles+" "+o.year+" "+o.search.people+" "+o.search.franchise+" "+o.search.keywords+" "+o.details.description+" "+o.details.genre));
  for(String title:Arrays.asList(o.title,String.join(" ",o.aliases),o.search.people)){
   terms.append(' ').append(SearchIntelligence.phonetics(title)).append(' ').append(SearchIntelligence.initials(title));
  }
  for(String alias:o.aliases)terms.append(' ').append(SearchIntelligence.initials(alias));
  db.execSQL("DELETE FROM movie_fts WHERE docid=?",new Object[]{row});
  db.execSQL("INSERT INTO movie_fts(docid,terms) VALUES (?,?)",new Object[]{row,terms.toString()});
 }
 List<MovieSuggestions.Option> search(String input){
  if(!ready||Thread.currentThread().isInterrupted())return Collections.emptyList();
  String match=SearchIntelligence.ftsTerms(input);
  if(match.isEmpty())return Collections.emptyList();
  try{
   List<MovieSuggestions.Option> result=new ArrayList<>();
   SQLiteDatabase db=getReadableDatabase();
   // Exact title and phrase-prefix candidates bypass popularity-based sampling.
   String title=SearchIntelligence.parse(input).providerQuery().replace("%","").replace("_","");
   try(Cursor c=db.rawQuery("SELECT * FROM movies WHERE title LIKE ? OR title LIKE ? ORDER BY popularity DESC LIMIT 100",new String[]{title+"%","The "+title+"%"})){while(c.moveToNext()&&!Thread.currentThread().isInterrupted())result.add(option(c));}
   String strict=String.join(" AND ",SearchIntelligence.words(SearchIntelligence.parse(input).providerQuery()).stream().filter(w->w.matches("[\\p{L}\\p{N}]+")).map(w->w+"*").toArray(String[]::new));
   if(!strict.isEmpty()&&!strict.equals(match))try(Cursor c=db.rawQuery("SELECT m.* FROM movie_fts JOIN movies m ON m._id=movie_fts.docid WHERE movie_fts MATCH ? ORDER BY m.popularity DESC LIMIT 120",new String[]{strict})){while(c.moveToNext()&&!Thread.currentThread().isInterrupted())result.add(option(c));}
   try(Cursor c=db.rawQuery("SELECT m.* FROM movie_fts JOIN movies m ON m._id=movie_fts.docid WHERE movie_fts MATCH ? ORDER BY m.popularity DESC LIMIT 260",new String[]{match})){while(c.moveToNext()&&!Thread.currentThread().isInterrupted())result.add(option(c));}
   return MovieSuggestions.rank(input,result,100);
  }catch(Exception e){Log.w("MarqueeSearch","Offline lookup failed",e);return Collections.emptyList();}
 }
 void rememberLater(Collection<MovieSuggestions.Option> options){if(ready&&!options.isEmpty()){List<MovieSuggestions.Option> copy=new ArrayList<>(options);writer.execute(()->remember(copy));}}
 synchronized void remember(Collection<MovieSuggestions.Option> options){
  if(!ready||options.isEmpty()||Thread.currentThread().isInterrupted())return;
  try{
   SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
   try{for(MovieSuggestions.Option o:options){if(Thread.currentThread().isInterrupted())return;put(db,o);}db.setTransactionSuccessful();}finally{db.endTransaction();}
   size=count(db);
  }catch(Exception e){Log.w("MarqueeSearch","Offline record update failed",e);}
 }
 int refresh()throws Exception{
  warm();if(!ready)throw new IOException("Catalog not ready");
  List<MovieSuggestions.Option> recent=Importer.recentCatalogMovies();
  if(recent.isEmpty())throw new IOException("No catalog records received");
  remember(recent);lastUpdate=System.currentTimeMillis();setMeta(getWritableDatabase(),"updated",lastUpdate);return recent.size();
 }
}
