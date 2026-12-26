package com.jayflyhigh.marquee.home;

import android.content.Context;
import android.graphics.BitmapFactory;
import org.json.*;
import java.io.*;
import java.time.LocalDate;
import java.util.*;
import java.util.zip.*;

/** Portable ZIP backup. No original device paths or credentials are exported. */
final class BackupArchive {
 static final int MAX_ART=12*1024*1024,MAX_MANIFEST=8*1024*1024,MAX_TOTAL=256*1024*1024;
 static void exportTo(Context c,OutputStream stream,String films,String genres,String locations,String history)throws Exception{
  JSONObject manifest=new JSONObject();manifest.put("format",1);manifest.put("genres",new JSONArray(genres));manifest.put("locations",new JSONArray(locations));
  JSONArray movies=new JSONArray(films),receipts=new JSONArray(history);Map<String,String> art=new LinkedHashMap<>();long total=0;
  List<JSONObject> records=new ArrayList<>();for(int i=0;i<movies.length();i++)records.add(movies.getJSONObject(i));for(int i=0;i<receipts.length();i++)records.add(receipts.getJSONObject(i).getJSONObject("movie"));
  for(JSONObject movie:records){
   String key="poster";
   movie.remove("cover");movie.remove("coverOrigin");movie.remove("coverPolicy");String path=movie.optString(key);File f=new File(path);
   if(path.isEmpty()||!f.isFile()||!ArtworkFiles.owned(c,f)){movie.put(key,"");continue;}
   if(f.length()>MAX_ART)throw new IOException("Artwork exceeds backup size limit");
   if(!art.containsKey(path)){total+=f.length();if(total>MAX_TOTAL)throw new IOException("Backup is too large");art.put(path,"art/"+art.size()+".jpg");}movie.put(key,art.get(path));
  }
  manifest.put("movies",movies);manifest.put("receipts",receipts);
  try(ZipOutputStream zip=new ZipOutputStream(stream)){
   byte[] metadata=manifest.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);if(metadata.length>MAX_MANIFEST)throw new IOException("Backup metadata too large");
   zip.putNextEntry(new ZipEntry("manifest.json"));zip.write(metadata);zip.closeEntry();
   byte[] buffer=new byte[8192];for(Map.Entry<String,String> e:art.entrySet()){zip.putNextEntry(new ZipEntry(e.getValue()));try(InputStream in=new FileInputStream(e.getKey())){int n;while((n=in.read(buffer))!=-1)zip.write(buffer,0,n);}zip.closeEntry();}
  }
 }
 static final class Restored{
  final List<Movie> movies=new ArrayList<>();final List<ReceiptHistory.Entry> receipts=new ArrayList<>();boolean hasReceiptHistory;final List<String> genres=new ArrayList<>(),locations=new ArrayList<>();
 }
 static Restored read(Context c,InputStream stream)throws Exception{
  File stage=new File(c.getCacheDir(),"restore-"+UUID.randomUUID());if(!stage.mkdir())throw new IOException("Cannot stage backup");
  try{
   Map<String,File> art=new HashMap<>();JSONObject manifest=null;long total=0;Set<String> names=new HashSet<>();
   try(ZipInputStream zip=new ZipInputStream(stream)){
    ZipEntry entry;while((entry=zip.getNextEntry())!=null){
     String name=entry.getName();
     if(!names.add(name)||names.size()>10001||entry.isDirectory())throw new IOException("Invalid backup entry");
     if(name.equals("manifest.json")){byte[] bytes=Importer.readLimited(zip,MAX_MANIFEST);manifest=new JSONObject(new String(bytes,java.nio.charset.StandardCharsets.UTF_8));}
     else if(name.matches("art/[0-9]{1,5}\\.jpg")){
      byte[] bytes=Importer.readLimited(zip,MAX_ART);total+=bytes.length;if(total>MAX_TOTAL)throw new IOException("Backup is too large");
      File file=new File(stage,name.substring(4));try(FileOutputStream out=new FileOutputStream(file)){out.write(bytes);}
      BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;BitmapFactory.decodeFile(file.getAbsolutePath(),opts);
      if(opts.outWidth<1||opts.outHeight<1||(long)opts.outWidth*opts.outHeight>100000000L)throw new IOException("Invalid backup artwork");art.put(name,file);
     }else throw new IOException("Unknown backup entry");
     zip.closeEntry();
    }
   }
   if(manifest==null||manifest.optInt("format")!=1)throw new IOException("Unsupported backup");
   Restored result=new Restored();JSONArray films=manifest.getJSONArray("movies");if(films.length()>5000)throw new IOException("Too many screenings");
   Set<String> ids=new HashSet<>();
   for(int i=0;i<films.length();i++){
    JSONObject record=films.getJSONObject(i);Movie movie=new Movie(record);
    if(movie.id.isEmpty()||movie.id.length()>160||!ids.add(movie.id)||movie.title.trim().isEmpty()||movie.minute<0||movie.minute>=1440)throw new IOException("Invalid screening");
    LocalDate.parse(movie.date);JSONArray tickets=record.getJSONArray("tickets");if(tickets.length()!=3)throw new IOException("Invalid tickets");
    for(int j=0;j<3;j++)if(tickets.getInt(j)<0||tickets.getInt(j)>99)throw new IOException("Invalid ticket count");
    if(movie.count()==0)throw new IOException("Empty screening");
    if(!movie.poster.isEmpty()&&!art.containsKey(movie.poster))throw new IOException("Missing artwork");
    if(!movie.link.isEmpty()&&!NetworkSafety.syntax(movie.link))movie.link="";
    if(!movie.imdbUrl.isEmpty()&&!NetworkSafety.syntax(movie.imdbUrl))movie.imdbUrl="";
    if(!movie.tmdbUrl.isEmpty()&&!ScreeningIdentity.mediaId(movie.tmdbUrl).startsWith("tmdb:"))movie.tmdbUrl="";
    result.movies.add(movie);
   }
   JSONArray receiptRows=manifest.optJSONArray("receipts");result.hasReceiptHistory=receiptRows!=null;
   if(receiptRows!=null){
    if(receiptRows.length()>10000)throw new IOException("Too many receipts");
    Set<String> receiptIds=new HashSet<>();
    for(int i=0;i<receiptRows.length();i++){
     ReceiptHistory.Entry receipt=ReceiptHistory.Entry.read(receiptRows.getJSONObject(i));Movie movie=receipt.movie;
     if(!receiptIds.add(movie.id)||!movie.poster.isEmpty()&&!art.containsKey(movie.poster))throw new IOException("Invalid receipt");
     for(int count:movie.tickets)if(count<0||count>99)throw new IOException("Invalid receipt tickets");
     result.receipts.add(receipt);
    }
   }
   readLabels(manifest.getJSONArray("genres"),result.genres);readLabels(manifest.getJSONArray("locations"),result.locations);
   // Commit images only after all records are validated, using immutable content hashes.
   Map<String,String> paths=new HashMap<>();
   for(Movie movie:result.movies){movie.poster=restoreArt(c,movie.poster,art,paths);}
   for(ReceiptHistory.Entry receipt:result.receipts)receipt.movie.poster=restoreArt(c,receipt.movie.poster,art,paths);
   return result;
  }finally{File[] files=stage.listFiles();if(files!=null)for(File file:files)file.delete();stage.delete();}
 }
 private static void readLabels(JSONArray json,List<String> out)throws Exception{if(json.length()>5000)throw new IOException("Too many labels");for(int i=0;i<json.length();i++){String label=json.getString(i).trim();if(label.length()>250)throw new IOException("Invalid label");if(!label.isEmpty())out.add(label);}}
 private static String restoreArt(Context c,String entry,Map<String,File> art,Map<String,String> paths)throws Exception{
  if(entry.isEmpty())return "";if(paths.containsKey(entry))return paths.get(entry);
  String path;try(InputStream input=new FileInputStream(art.get(entry))){path=ArtworkFiles.store(c,Importer.readLimited(input,MAX_ART)).getAbsolutePath();}paths.put(entry,path);return path;
 }
}
