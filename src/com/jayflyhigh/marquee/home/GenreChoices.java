package com.jayflyhigh.marquee.home;

import java.util.*;

/** Shared filter and count rules: a saved movie contributes once to every
 * genre it belongs to, and the menu total always equals the filtered list. */
public final class GenreChoices {
 public static final String ALL="All Movies";
 public static String[] split(String value){
  return (value==null?"":value).split("\\s*[,/;|]\\s*");
 }
 public static String key(String name){
  String normalized=name==null?"":name.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+"," ");
  if(normalized.equals("sci-fi")||normalized.equals("sci fi")||normalized.equals("science-fiction"))return "science fiction";
  return normalized;
 }
 public static boolean same(String a,String b){return key(a).equals(key(b));}
 private static Set<String> keys(String genres){
  Set<String> result=new LinkedHashSet<>();
  for(String genre:split(genres)){
   String k=key(genre);if(!k.isEmpty()&&!k.equals(key(ALL)))result.add(k);
  }
  return result;
 }
 public static boolean matches(String genres,String filter){
  String k=key(filter);return k.equals(key(ALL))||(!k.isEmpty()&&keys(genres).contains(k));
 }
 public static Map<String,Integer> counts(Collection<String> movieGenres){
  Map<String,Integer> result=new HashMap<>();
  int total=0;
  if(movieGenres!=null)for(String genres:movieGenres){
   total++;
   for(String k:keys(genres))result.put(k,result.getOrDefault(k,0)+1);
  }
  result.put(key(ALL),total);return result;
 }
 public static String displayName(String name){
  if(name==null)return "";
  String k=key(name);
  if(k.equals(key(ALL)))return ALL;
  if(k.equals("science fiction"))return "Science Fiction";
  return name.trim();
 }
 public static List<String> choices(Collection<String> genres,String query){
  Map<String,String> names=new LinkedHashMap<>();names.put(key(ALL),ALL);
  if(genres!=null)for(String genre:genres){
   String name=displayName(genre),k=key(name);
   if(!k.isEmpty())names.putIfAbsent(k,name);
  }
  List<String> result=new ArrayList<>(names.values());
  result.remove(ALL);result.sort(String.CASE_INSENSITIVE_ORDER);result.add(0,ALL);
  String q=key(query);
  if(!q.isEmpty())result.removeIf(name->!key(name).contains(q)&&!(key(name).equals("science fiction")&&("sci-fi".contains(q)||"sci fi".contains(q))));
  return result;
 }
 /** Resolve a stored or custom spelling to the displayed menu name. */
 public static String canonical(Collection<String> genres,String name){
  String display=displayName(name);
  for(String existing:choices(genres,""))if(same(existing,display))return existing;
  return display;
 }
 public static final class Row {
  public final String name;
  public final int count;
  public final boolean selected;
  Row(String name,int count,boolean selected){this.name=name;this.count=count;this.selected=selected;}
  public boolean showCount(){return count>0;}
 }
 public static List<Row> rows(Collection<String> genres,Collection<String> movieGenres,String query,String active){
  Map<String,Integer> counts=counts(movieGenres);
  List<Row> result=new ArrayList<>();
  for(String name:choices(genres,query))result.add(new Row(name,counts.getOrDefault(key(name),0),same(name,active)));
  return result;
 }
}
