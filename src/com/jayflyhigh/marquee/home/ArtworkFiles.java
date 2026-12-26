package com.jayflyhigh.marquee.home;

import android.content.Context;
import org.json.*;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;

/** Content-addressed artwork; immutable files avoid cache invalidation races. */
final class ArtworkFiles {
 static synchronized File store(Context context,byte[] bytes)throws Exception{
  byte[] hash=MessageDigest.getInstance("SHA-256").digest(bytes);
  StringBuilder name=new StringBuilder();for(byte b:hash)name.append(String.format(Locale.ROOT,"%02x",b&255));
  File dir=new File(context.getFilesDir(),"art");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Artwork directory unavailable");
  File target=new File(dir,name+".jpg");if(target.isFile()){target.setLastModified(System.currentTimeMillis());return target;}
  File temp=File.createTempFile("art-", ".tmp",dir);
  try{try(FileOutputStream out=new FileOutputStream(temp)){out.write(bytes);out.getFD().sync();}
   if(!temp.renameTo(target))throw new IOException("Artwork save failed");return target;
  }finally{temp.delete();}
 }
 static boolean owned(Context c,File f){try{return f.getCanonicalFile().getParentFile().equals(new File(c.getFilesDir(),"art").getCanonicalFile());}catch(Exception e){return false;}}
 static synchronized void cleanup(Context c){
  // Age gate protects files currently being imported or returned by workers.
  long cutoff=System.currentTimeMillis()-24*60*60*1000L;
  try{
   android.content.SharedPreferences prefs=c.getSharedPreferences("marquee",Context.MODE_PRIVATE);
   Set<String> used=new HashSet<>();JSONArray films=new JSONArray(prefs.getString("movies","[]"));
   for(int i=0;i<films.length();i++)collect(used,films.getJSONObject(i));
   JSONArray history=new JSONArray(prefs.getString(ReceiptHistory.PREF,"[]"));for(int i=0;i<history.length();i++)collect(used,history.getJSONObject(i).getJSONObject("movie"));
   String draft=prefs.getString("draftState","");if(!draft.isEmpty())collect(used,new JSONObject(draft).getJSONObject("movie"));
   File[] files=new File(c.getFilesDir(),"art").listFiles();if(files==null)return;
   for(File f:files)if(f.isFile()&&owned(c,f)&&f.lastModified()<cutoff&&!used.contains(f.getCanonicalPath()))f.delete();
  }catch(Exception ignored){/* malformed records: do not delete anything */}
 }
 private static void collect(Set<String> used,JSONObject movie)throws IOException{
  String path=movie.optString("poster");if(!path.isEmpty())used.add(new File(path).getCanonicalPath());
 }
}
