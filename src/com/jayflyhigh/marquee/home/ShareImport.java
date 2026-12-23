package com.jayflyhigh.marquee.home;

import java.net.*;
import java.util.*;
import java.util.regex.*;

/** One share identity pipeline for Google app, browser, URL, and text shares. */
public final class ShareImport {
 private static final Pattern URL=Pattern.compile("https?://[^\\s<>\\\"']+",Pattern.CASE_INSENSITIVE);
 private static final Pattern YEAR=Pattern.compile("(?i)\\s+(?:movie|film|tv show|series)\\s+((?:18|19|20)\\d{2})$|\\s+((?:18|19|20)\\d{2})\\s+(?:movie|film|tv show|series)$");
 private ShareImport(){}
 public static String url(String text){Matcher m=URL.matcher(text==null?"":text);return m.find()?m.group().replaceFirst("[),.;]+$",""):"";}
 public static String caption(String text){return URL.matcher(text==null?"":text).replaceAll("").replaceFirst("(?i)^\\s*check out\\s+","").trim();}
 private static String parameter(String link,String... keys){
  try{URI uri=new URI(link);String q=uri.getRawQuery();
   String fragment=uri.getRawFragment();
   if(fragment!=null&&fragment.contains("="))q=(q==null?"":q+"&")+fragment.replaceFirst("^\\?","");
   if(q==null)return "";
   for(String k:keys)for(String pair:q.split("&")){int p=pair.indexOf('=');if(p>0&&URLDecoder.decode(pair.substring(0,p),"UTF-8").equals(k))return URLDecoder.decode(pair.substring(p+1),"UTF-8").trim();}
  }catch(Exception ignored){}
  return "";
 }
 public static String searchQuery(String link){
  String host=MovieTitle.host(link);
  if(!MovieTitle.searchLink(link)&&!host.equals("search.brave.com")&&!host.equals("www.ecosia.org")&&!host.equals("www.startpage.com"))return "";
  String q=parameter(link,"q","query","p","text");
  return URL.matcher(q).find()?"":q;
 }
 public static String target(String link){
  try{URI uri=new URI(link);
   if(MovieTitle.searchLink(link)&&"/url".equals(uri.getPath())){
    String target=parameter(link,"url","q");
    if(URL.matcher(target).matches())return target;
   }
  }catch(Exception ignored){}
  return link;
 }
 // A search URL, including a short Google redirect, is a lookup request.
 // Its text is never a display title, even on timeout or a network error.
 public static boolean needsCatalog(String link,String raw){
  String resolved=target(link),host=MovieTitle.host(resolved);
  return MovieTitle.searchLink(resolved)||!searchQuery(resolved).isEmpty()
    ||host.equals("share.google")||host.equals("g.co")||host.equals("goo.gl")
    ||caption(raw).matches("(?is).*\\b(?:Google Search|Search Results|Bing Search|DuckDuckGo)\\s*$");
 }
 public static final class Film{
  public final String title,year,id;
  public Film(String title,String year,String id){this.title=title;this.year=year;this.id=id;}
 }
 // Treat a trailing year as a qualifier only if it isn't part of the actual title.
 public static boolean compatibleRelease(String hint,String title,String release){
  if(PosterSearch.catalogTitleEquals(hint,title))return true;
  Matcher y=Pattern.compile("(?i)\\s+((?:19|20)\\d{2})(?:\\s+(?:movie|film))?$").matcher(hint);
  String actual=PosterSearch.releaseYear("",release);
  return !y.find()||actual.isEmpty()||actual.equals(y.group(1));
 }
 public static Film matchFilm(List<Film> films,String hint,String release){
  String year=PosterSearch.releaseYear("",release),plain=lookupTitle(hint);
  Film best=null;int score=0;
  for(Film film:films){
   if(!year.isEmpty()&&!year.equals(film.year))continue;
   if(!compatibleRelease(hint,film.title,film.year))continue;
   int rank=PosterSearch.catalogTitleEquals(hint,film.title)?6:
     PosterSearch.catalogTitleEquals(plain,film.title+" "+film.year)?5:
     PosterSearch.catalogTitleEquals(plain,film.title)?4:
     PosterSearch.catalogTitleEquals("The "+plain,film.title)?3:
     CoverSearch.movieAliasMatches(plain,film.title)?2:0;
   // Both providers return results in relevance order. Keep the first equal match.
   if(rank>score){best=film;score=rank;}
  }
  return best;
 }
 private static String cleanQuery(String query){
  String clean=MovieTitle.clean(query,"https://www.google.com/search")
    .replaceFirst("(?i)^(?:where (?:can i|to) (?:watch|stream)|watch|stream|showtimes for|cast of|what time is)\\s+","")
    .replaceAll("\\s+"," ").trim();
  for(int i=0;i<4;i++){
   String before=clean;
   clean=YEAR.matcher(clean).replaceFirst("");
   clean=clean.replaceFirst("(?i)\\s+(?:near me|online free|for free|full movie|movie poster|film|tv show|series|official trailer|trailer|cast|release date|ratings?|runtime|watch online|online|showtimes?|tickets?|reviews?|streaming|imdb|rotten tomatoes|on (?:netflix|hulu|prime video|disney\\+))\\??$","").trim();
   if(clean.equals(before))break;
  }
  // Keep a possible title suffix (The Lego Movie) until a catalog resolves it.
  return clean;
 }
 public static String lookupTitle(String hint){
  return hint.replaceFirst("(?i)\\s+movie$","").trim();
 }
 public static String catalogQuery(String hint){
  // A trailing year can narrow results without removing digits from the title match.
  return lookupTitle(hint).replaceFirst("\\s+(?:19|20)\\d{2}$","");
 }
 public static String selectedTitle(org.jsoup.nodes.Document page,String release){
  String base=page.location().isEmpty()?page.baseUri():page.location();
  if(!MovieTitle.host(base).matches("(?:.*\\.)?google\\.[a-z.]+"))return "";
  // Trust the film entity on the original share, never an arbitrary result heading.
  org.jsoup.select.Elements titles=page.select("[data-attrid='kc:/film/film:title'],[data-attrid='kc:/tv/tv_program:title']");
  if(titles.size()!=1)return "";
  String name=MovieTitle.clean(titles.first().text(),base);
  if(name.isEmpty())return "";
  org.jsoup.nodes.Element scope=titles.first().closest(".kp-wholepage,.knowledge-panel,.kno-kp");
  if(scope==null)scope=page;
  org.jsoup.nodes.Element sub=scope.selectFirst("[data-attrid=subtitle],[data-attrid$=':release_date']");
  String year=PosterSearch.releaseYear("",release), actual=sub==null?"":PosterSearch.releaseYear("",sub.text());
  if(!year.isEmpty()&&!actual.isEmpty()&&!year.equals(actual))return "";
  return name;
 }
 // Use only a matching film result with a stable IMDb ID and release year.
 public static String[] filmResult(org.jsoup.nodes.Document page,String hint,String release){
  List<Film> found=new ArrayList<>();
  for(org.jsoup.nodes.Element a:page.select("a[href]:has(h3)")){
   String url=target(a.absUrl("href"));
   Matcher id=Pattern.compile("^https://(?:(?:www|m)\\.)?imdb\\.com/title/(tt\\d+)/?(?:[?#].*)?$").matcher(url);
   if(!id.matches())continue;
   String heading=a.selectFirst("h3").text();
   String name=MovieTitle.clean(heading,url),actual=MovieTitle.year(heading,url,"");
   if(!actual.isEmpty()&&!name.isEmpty())found.add(new Film(name,actual,id.group(1)));
  }
  Film best=matchFilm(found,hint,release);
  return best==null?null:new String[]{best.title,best.year,best.id};
 }
 private static String candidate(String shared,String link){
  for(String line:caption(shared).split("[\\r\\n]+")){
   String t=MovieTitle.shareTitle(line,link);
   if(!t.isEmpty())return t;
  }
  return "";
 }
 /** Clean a lookup hint. Only direct shares may use this without a catalog match. */
 public static String fallback(String link,String raw){
  String name=title(link,raw);
  String caption=candidate(raw,link);
  if(!searchQuery(target(link)).isEmpty()&&!caption.isEmpty()&&
     (!MovieTitle.year(caption(raw),link,"").isEmpty()||caption(raw).matches("(?is).*\\s[-–|]\\s*(IMDb|Rotten Tomatoes|Letterboxd)\\s*$"))){
   name=displayCase(caption);
  }
  if(name.matches("(?i)^(?:google(?: search)?|search results|share|check out|untitled|sign in|just a moment|access denied|loading|shared link|https?[:/].*)$"))return "";
  if(name.matches("(?i)^(?:(?:a |the )?(?:movie|film) (?:about|with|where|that|starring)|what (?:is|was) (?:the|that) (?:film|movie)|movies? like|how (?:can|do) i watch)\\b.*"))return "";
  return name;
 }
 private static String slugTitle(String link){
  // URL-only shares from recognizable film sites still have a useful
  // identity if the HTTP request is blocked or the site requires sign-in.
  try{URI uri=new URI(link);String host=MovieTitle.host(link),path=uri.getPath(),s="";
   if(path==null)return "";
   if(host.endsWith("wikipedia.org")&&path.startsWith("/wiki/"))s=path.substring(6).replace('_',' ');
   else if(host.endsWith("rottentomatoes.com")&&path.matches("/m/[^/]+/?"))s=path.substring(3).replaceAll("/$","").replace('_',' ');
   else if(host.endsWith("themoviedb.org")&&path.matches("/(?:movie|tv)/\\d+-[^/]+/?"))s=path.replaceFirst("^/(?:movie|tv)/\\d+-","").replaceAll("/$","").replace('-',' ');
   else if(host.endsWith("letterboxd.com")&&path.matches("/film/[^/]+/?"))s=path.substring(6).replaceAll("/$","").replace('-',' ');
   return MovieTitle.clean(s,link);
  }catch(Exception e){return "";}
 }
 private static String key(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");}
 public static String title(String link,String shared){
  String query=searchQuery(target(link)),provided=candidate(shared,link);
  if(query.isEmpty()){
   String slug=slugTitle(target(link));
   if(!slug.isEmpty()&&(provided.isEmpty()||!key(slug).equals(key(provided))))return displayCase(slug);
   return displayCase(cleanQuery(provided));
  }
  String clean=cleanQuery(query);
  // Prefer a real share caption for casing (and for titles ending in
  // "Movie"), but do not let unrelated browser captions replace the query.
  if(!provided.isEmpty()&&key(provided).equals(key(clean)))return displayCase(provided);
  return displayCase(clean);
 }
 public static String year(String link,String shared){
  String q=searchQuery(target(link));
  if(q.isEmpty())q=MovieTitle.clean(caption(shared),link);
  Matcher m=YEAR.matcher(q.replaceFirst("(?i)\\s+(?:trailer|showtimes|cast|reviews|streaming|near me)$",""));
  String y=MovieTitle.year(q,link,"");
  if(!y.isEmpty())return y;
  if(m.find())return m.group(1)!=null?m.group(1):m.group(2);
  return MovieTitle.year(caption(shared),link,"");
 }
 /** Only a fallback for all-lowercase search text. A verified page title
  * always wins, preserving acronyms, punctuation and official casing. */
 public static String displayCase(String title){
  if(title==null||title.isEmpty()||!title.equals(title.toLowerCase(Locale.ROOT)))return title==null?"":title;
  String[] words=title.split(" ");StringBuilder result=new StringBuilder();
  Set<String> minor=new HashSet<>(Arrays.asList("a","an","the","and","or","but","of","to","in","for","on","at","with","by","from","as"));
  for(int i=0;i<words.length;i++){String word=words[i];if(i>0)result.append(' ');
   if(i>0&&i<words.length-1&&minor.contains(word)&&!words[i-1].endsWith(":")){result.append(word);continue;}
   boolean capital=true;
   for(int j=0;j<word.length();j++){char ch=word.charAt(j);if(capital&&Character.isLetter(ch)){result.append(Character.toUpperCase(ch));capital=false;}else{result.append(ch);if(ch=='-'||ch=='/')capital=true;}}
  }
  return result.toString();
 }
 public static String combine(String text,String subject){
  String raw=text==null?"":text.trim(),heading=subject==null?"":subject.trim();
  if(heading.isEmpty()||raw.contains(heading))return raw;
  if(!caption(raw).isEmpty()&&heading.matches("(?is).*(?:Google Search|Search Results|DuckDuckGo|Bing Search)\\s*$"))return raw;
  return raw.isEmpty()?heading:heading+"\n"+raw;
 }
}
