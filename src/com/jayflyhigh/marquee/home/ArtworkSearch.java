package com.jayflyhigh.marquee.home;

import org.jsoup.nodes.*;
import org.jsoup.parser.Parser;
import java.net.*;
import java.util.*;
import java.util.regex.*;

/** Parses public, ordinary image-search HTML. There is no API or API key. */
public final class ArtworkSearch {
 public enum Kind { POSTER, COVER }
 public static final class Candidate {
  public final String url,referer;
  public Candidate(String url,String referer){this.url=url;this.referer=referer;}
 }
 private static final Pattern JSON_VALUE=Pattern.compile("\"([^\"]+)\"\\s*:\\s*\"((?:\\\\.|[^\\\"\\\\])*)\"");
 public static boolean isImageUrl(String url){
  if(url==null||url.isEmpty())return false;
  if(url.startsWith("data:image/"))return url.contains(";base64,")&&url.length()>300;
  try{URL u=new URL(url);String h=u.getHost();return u.getProtocol().equals("https")&&h.contains(".")&&!h.endsWith(".local")&&!h.matches("[0-9.]+")&&!h.contains(":");}catch(Exception ex){return false;}
 }
 public static String resolve(String base,String raw){
  if(raw==null||raw.trim().isEmpty())return "";String r=Parser.unescapeEntities(raw.trim(),false);
  if(r.startsWith("data:image/"))return r;
  // Public images are fetched over HTTPS only.
  if(r.startsWith("http://"))r="https://"+r.substring(7);
  if(r.startsWith("//"))r="https:"+r;
  try{return new URL(new URL(base),r).toString();}catch(Exception e){return r;}
 }
 public static String decodeJsonString(String raw){
  StringBuilder b=new StringBuilder();
  for(int i=0;i<raw.length();i++){
   char c=raw.charAt(i);
   if(c=='\\'&&i+1<raw.length()){
    char n=raw.charAt(++i);
    if(n=='u'&&i+4<raw.length())try{b.append((char)Integer.parseInt(raw.substring(i+1,i+5),16));i+=4;continue;}catch(Exception ignored){}
    if(n=='n')b.append('\n');else if(n=='t')b.append('\t');else if(n=='r')b.append('\r');else b.append(n);
   }else b.append(c);
  }return b.toString();
 }
 private static Map<String,String> jsonFields(String raw){
  Map<String,String> data=new HashMap<>();Matcher m=JSON_VALUE.matcher(raw);while(m.find())data.put(m.group(1),decodeJsonString(m.group(2)));return data;
 }
 private static String queryParam(String url,String key){
  try{String q=new URI(url).getRawQuery();if(q==null)return "";for(String kv:q.split("&")){int i=kv.indexOf('=');if(i>=0&&URLDecoder.decode(kv.substring(0,i),"UTF-8").equals(key))return URLDecoder.decode(kv.substring(i+1),"UTF-8");}}catch(Exception ignored){}return "";
 }
 private static void add(LinkedHashMap<String,Candidate> out,String base,String raw){
  if(raw==null||raw.trim().isEmpty())return;
  String url=resolve(base,raw);if(isImageUrl(url))out.putIfAbsent(url,new Candidate(url,base));
 }
 private static boolean irrelevant(String alt,Kind kind){
  String s=alt.toLowerCase(Locale.ROOT);
  if(s.contains("logo")||s.contains("icon")||s.contains("headshot")||s.contains("favicon")||s.contains("profile picture"))return true;
  if(kind==Kind.COVER&&(s.contains("poster")||s.contains("dvd cover")||s.contains("blu-ray cover")))return true;
  if(kind==Kind.POSTER&&(s.contains("screenshot")||s.contains("backdrop")||s.contains("film still")||s.contains("movie still")))return true;
  return false;
 }
 private static String normalize(String value){return value.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");}
 private static boolean important(String alt,String query,Kind kind){
  String s=alt.toLowerCase(Locale.ROOT);String title=normalize(query.replaceFirst("\\s*\\(?(?:19|20)\\d{2}\\)?$",""));
  return (!title.isEmpty()&&normalize(alt).contains(title))||(kind==Kind.POSTER&&s.contains("poster"))||(kind==Kind.COVER&&s.matches(".*(still|scene|backdrop|screenshot|frame).*"));
 }
 private static void addImg(LinkedHashMap<String,Candidate> out,String base,Element img){
  for(String attr:new String[]{"data-iurl","data-ou","data-original","data-lazy-src","data-src","src"})add(out,base,img.attr(attr));
  for(String attr:new String[]{"data-srcset","srcset"}){String r=img.attr(attr);if(r.startsWith("data:image/"))continue;String[] parts=r.split(",");for(int i=parts.length-1;i>=0;i--){String v=parts[i].trim();if(!v.isEmpty())add(out,base,v.split("\\s+")[0]);}}
 }
 public static List<Candidate> candidates(Document doc,Kind kind,String title){
  LinkedHashMap<String,Candidate> out=new LinkedHashMap<>(),secondary=new LinkedHashMap<>();String base=doc.location().isEmpty()?doc.baseUri():doc.location();
  // Bing's public image-search result cards include the cached thumbnail and
  // (often) original image URL in an HTML attribute. Prefer the thumbnail:
  // it is frequently available when the external image host refuses requests.
  for(Element a:doc.select("a[m], [data-m], [data-metadata]")){
   Map<String,String> info=jsonFields(a.hasAttr("m")?a.attr("m"):a.hasAttr("data-m")?a.attr("data-m"):a.attr("data-metadata"));
   String alt=info.getOrDefault("t","")+" "+info.getOrDefault("title","");Element img=a.selectFirst("img");if(img!=null)alt+=" "+img.attr("alt");
   if(irrelevant(alt,kind))continue;
   LinkedHashMap<String,Candidate> dest=important(alt,title,kind)?out:secondary;
   add(dest,base,info.get("turl"));if(img!=null)addImg(dest,base,img);add(dest,base,info.get("murl"));add(dest,base,info.get("mediaUrl"));
  }
  // Google uses imgres links and lazily loaded image elements in normal HTML.
  for(Element a:doc.select("a[href*='imgres'], a[href*='imgurl=']")){
   Element img=a.selectFirst("img");String alt=img==null?"":img.attr("alt");if(irrelevant(alt,kind))continue;
   LinkedHashMap<String,Candidate> dest=important(alt,title,kind)?out:secondary;
   if(img!=null)addImg(dest,base,img);add(dest,base,queryParam(a.absUrl("href"),"imgurl"));add(dest,base,queryParam(a.absUrl("href"),"tbnurl"));
  }
  for(Element img:doc.select("img")){
   String alt=img.attr("alt")+" "+img.attr("title");
   if(irrelevant(alt,kind))continue;
   boolean fromResult=img.hasClass("mimg")||img.hasAttr("data-iurl")||img.hasAttr("data-ou")||img.attr("src").contains("gstatic.com/images")||img.attr("data-src").contains("gstatic.com/images")||img.attr("src").contains("bing.net/th")||img.attr("data-src").contains("bing.net/th");
   if(important(alt,title,kind))addImg(out,base,img);else if(fromResult||img.attr("src").startsWith("data:image/"))addImg(secondary,base,img);
  }
  // Some public pages initially supply a small inline image and hydrate the
  // real thumbnails from script data. Only consider actual encoded images.
  if(base.contains("google.")&&out.size()+secondary.size()<24){
   Pattern inline=Pattern.compile("data:image/(?:jpeg|jpg|png|webp);base64,[A-Za-z0-9+/=]{500,}");
   Matcher m=inline.matcher(doc.html());int count=0;while(m.find()&&count++<18)add(secondary,base,m.group());
  }
  for(Candidate c:secondary.values())out.putIfAbsent(c.url,c);
  return new ArrayList<>(out.values());
 }
 public static boolean dimensions(Kind kind,int width,int height){
  if(width<1||height<1)return false;double ratio=(double)width/height;
  return kind==Kind.POSTER? width>=85&&height>=130&&ratio>=0.40&&ratio<=0.90
       : width>=160&&height>=90&&ratio>=1.35&&ratio<=3.25;
 }
 public static String searchQuery(String title,String release,Kind kind){
  String clean=title==null?"":title.trim();Matcher year=Pattern.compile("\\b((?:19|20)\\d{2})\\b").matcher(release==null?"":release);String y=year.find()?year.group(1):"";
  if(!y.isEmpty()&&!clean.contains(y))clean+=" "+y;
  return clean+(kind==Kind.POSTER?" movie theatrical poster":" movie film still scene");
 }
 public static String bingUrl(String title,String release,Kind kind){return "https://www.bing.com/images/search?q="+encode(searchQuery(title,release,kind));}
 public static String googleUrl(String title,String release,Kind kind){return "https://www.google.com/search?tbm=isch&q="+encode(searchQuery(title,release,kind));}
 private static String encode(String text){try{return URLEncoder.encode(text,"UTF-8");}catch(Exception e){return text;}}
}
