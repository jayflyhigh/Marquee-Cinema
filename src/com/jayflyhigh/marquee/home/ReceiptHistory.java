package com.jayflyhigh.marquee.home;

import org.json.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

/** One immutable screening snapshot per purchase, not per reprint. Legacy
 * receipts have unknown issue dates; display the original screening date. */
final class ReceiptHistory {
 static final String PREF="receiptHistory";
 static final class Entry {
  final String sourceId;
  final long issuedAt;
  final Movie movie;
  Entry(String sourceId,long issuedAt,Movie movie){this.sourceId=sourceId;this.issuedAt=issuedAt;this.movie=movie;}
  JSONObject json()throws JSONException{return new JSONObject().put("sourceId",sourceId).put("issuedAt",issuedAt).put("movie",movie.json());}
  static Entry read(JSONObject json)throws JSONException{
   Movie movie=new Movie(json.getJSONObject("movie"));
   if(!movie.id.startsWith("receipt-")||movie.id.length()>160||movie.title.trim().isEmpty()||movie.count()<=0||movie.minute<0||movie.minute>=1440)throw new JSONException("Invalid receipt");
   java.time.LocalDate.parse(movie.date);
   return new Entry(json.optString("sourceId"),Math.max(0,json.optLong("issuedAt")),movie);
  }
 }
 private final List<Entry> entries=new ArrayList<>();
 static ReceiptHistory restore(String json){
  ReceiptHistory history=new ReceiptHistory();
  try{JSONArray rows=new JSONArray(json);for(int i=0;i<rows.length();i++)try{history.add(Entry.read(rows.getJSONObject(i)));}catch(Exception ignored){}}catch(Exception ignored){}
  return history;
 }
 void add(Entry entry){if(find(entry.movie.id)==null)entries.add(entry);}
 Entry record(Movie source,long issuedAt){
  Movie snapshot=new Movie(source.json());snapshot.id="receipt-"+UUID.randomUUID();Entry e=new Entry(source.id,issuedAt,snapshot);add(e);return e;
 }
 void migrate(Collection<Movie> movies){
  for(Movie source:movies){
   if(source.count()<=0||source.minute<0||source.minute>=1440)continue;
   try{java.time.LocalDate.parse(source.date);}catch(Exception bad){continue;}
   if(entries.stream().anyMatch(e->e.sourceId.equals(source.id)))continue;
   Movie snapshot=new Movie(source.json());snapshot.id="receipt-"+UUID.nameUUIDFromBytes(("legacy|"+source.id+"|"+source.date+"|"+source.minute).getBytes(StandardCharsets.UTF_8));
   add(new Entry(source.id,0,snapshot));
  }
 }
 void enrich(Collection<Movie> movies){
  Map<String,Movie> byId=new HashMap<>();for(Movie m:movies)byId.put(m.id,m);
  for(Entry e:entries){Movie source=byId.get(e.sourceId);if(source==null||!CinemaCollection.same(e.movie,source))continue;
   Importer.fillDetails(e.movie,Importer.detailsOf(source));if(e.movie.poster.isEmpty()&&!source.poster.isEmpty())e.movie.poster=source.poster;
  }
 }
 Entry find(String id){for(Entry e:entries)if(e.movie.id.equals(id))return e;return null;}
 List<Entry> ordered(){
  List<Entry> sorted=new ArrayList<>(entries);sorted.sort(Comparator.comparingLong((Entry e)->e.issuedAt).reversed().thenComparing((Entry e)->e.movie.date,Comparator.reverseOrder()).thenComparing(Comparator.comparingInt((Entry e)->e.movie.minute).reversed()));return sorted;
 }
 List<Entry> all(){return new ArrayList<>(entries);}
 String json(){JSONArray out=new JSONArray();for(Entry e:entries)try{out.put(e.json());}catch(JSONException ignored){}return out.toString();}
}
