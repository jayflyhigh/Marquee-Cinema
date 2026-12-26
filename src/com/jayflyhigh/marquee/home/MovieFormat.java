package com.jayflyhigh.marquee.home;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.regex.*;
public final class MovieFormat {
 private static final DateTimeFormatter RELEASE=DateTimeFormatter.ofPattern("MMM d, uuuu",Locale.US);
 public static String duration(String raw){
  String s=raw==null?"":raw.trim();
  if(s.isEmpty())return "";
  Matcher iso=Pattern.compile("(?i)^PT(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?$").matcher(s);
  if(iso.matches())return fromMinutes(number(iso.group(1))*60+number(iso.group(2)));
  Matcher colon=Pattern.compile("^(\\d{1,2}):(\\d{2})$").matcher(s);
  if(colon.matches())return fromMinutes(number(colon.group(1))*60+number(colon.group(2)));
  Matcher h=Pattern.compile("(?i)(\\d+)\\s*(?:hours?|hrs?|h)(?=\\b|\\d)").matcher(s),m=Pattern.compile("(?i)(\\d+)\\s*(?:minutes?|mins?|m)\\b").matcher(s);
  // Handle compact strings such as 2h31m as well as '2 hr 31 min'.
  Matcher compact=Pattern.compile("(?i)^(\\d+)h\\s*(\\d+)(?:m|min|mins|minutes?)?$").matcher(s);
  if(compact.matches())return fromMinutes(number(compact.group(1))*60+number(compact.group(2)));
  boolean hasH=h.find(),hasM=m.find();
  if(hasH||hasM)return fromMinutes((hasH?number(h.group(1))*60:0)+(hasM?number(m.group(1)):0));
  if(s.matches("\\d{1,4}"))return fromMinutes(number(s));
  return s.toUpperCase(Locale.US);
 }
 private static int number(String s){try{return s==null?0:Integer.parseInt(s);}catch(Exception e){return 0;}}
 private static String fromMinutes(int minutes){if(minutes<=0)return "";int h=minutes/60,m=minutes%60;return h==0?m+" MIN":h+" HR "+m+" MIN";}
 public static String release(String raw){
  String s=raw==null?"":raw.trim();if(s.isEmpty())return "";
  Matcher iso=Pattern.compile("\\b(\\d{4}-\\d{2}-\\d{2})(?=\\b|T)").matcher(s);if(iso.find())try{return LocalDate.parse(iso.group(1)).format(RELEASE);}catch(Exception ignored){}
  String clean=s.replaceAll("\\[[^]]*\\]","").replaceFirst("(?i)^released?\\s+","").trim();
  Matcher date=Pattern.compile("(?i)\\b([A-Za-z]+\\.? \\d{1,2},? \\d{4}|\\d{1,2} [A-Za-z]+\\.? \\d{4})\\b").matcher(clean);
  if(date.find()){String candidate=date.group(1).replace(".","");for(String fmt:new String[]{"MMMM d, uuuu","MMM d, uuuu","MMMM d uuuu","MMM d uuuu","d MMMM uuuu","d MMM uuuu"})try{return LocalDate.parse(candidate,DateTimeFormatter.ofPattern(fmt,Locale.US)).format(RELEASE);}catch(Exception ignored){}}
  return clean;
 }
 public static String rating(String raw){return raw==null?"":raw.trim().toUpperCase(Locale.US).replace("PG-13","PG13");}
 public static String genres(String raw){return raw==null?"":raw.trim().toUpperCase(Locale.US);}
}
