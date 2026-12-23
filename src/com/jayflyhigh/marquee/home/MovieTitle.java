package com.jayflyhigh.marquee.home;

import java.net.*;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;
import org.jsoup.nodes.*;

/** Separate the movie's name from browser/search/site decorations. The
 * original URL is retained separately and never becomes the display title. */
public final class MovieTitle {
 private static final String BRANDS="IMDb(?:Pro)?|Rotten Tomatoes|(?:The )?Movie Database(?: \\(TMDB\\))?|TMDB|Letterboxd|FilmAffinity|Wikipedia|Wikimedia|Google(?: Search)?|Bing(?: Search)?|DuckDuckGo|Yahoo(?: Search)?|Netflix|Amazon(?: Prime Video)?|Prime Video|Disney\\+?|Hulu|HBO Max|Max|Peacock|Paramount\\+?|Apple TV\\+?|Apple TV|YouTube(?: Movies)?|Fandango(?: at Home)?|Vudu|Tubi|Pluto TV|Plex|JustWatch|Reelgood|TV Guide|Metacritic|AllMovie|The Movie Database|CinemaBlend|Sony Pictures|Universal Pictures|Warner Bros\\.?|Marvel(?: Studios)?|Lionsgate|A24|Fandom|AMC Theatres|Regal";
 private static final Pattern BRAND=Pattern.compile("(?i)^(?:"+BRANDS+")$");
 private static final Pattern SEPARATOR=Pattern.compile("\\s*\\|\\s*|\\s+[–—-]\\s+|\\s*[–—•·]\\s*");
 private static final Pattern QUALIFIER=Pattern.compile("(?i)\\s*\\(((?:18|19|20)\\d{2})(?:\\s+(?:film|movie|tv (?:series|show)|television series))?\\)\\s*$");
 private static final Pattern TV_YEAR=Pattern.compile("(?i)\\s*\\((?:TV (?:Series|Mini Series|Movie|Special)|TV Show|Television Series)\\s+((?:18|19|20)\\d{2})(?:\\s*[–—-]\\s*(?:(?:18|19|20)\\d{2})?)?\\)\\s*$");
 private static final Pattern MEDIUM=Pattern.compile("(?i)\\s*\\((?:film|movie|tv (?:series|show)|television series)\\)\\s*$");
 private static final Pattern PROMO=Pattern.compile("(?i)^(?:official (?:movie )?(?:site|website|gallery(?: page)?|trailer)|movie (?:reviews?|ratings?|information|info|cast|showtimes|poster|trailer)|reviews?(?:,? ratings?(?: & trailers?)?)?|watch online|streaming(?: online)?|where to watch|movies? & tv(?: shows)?|movies?|tv shows?)$");
 private static String text(String s){return s==null?"":s.trim();}
 private static String normalized(String s){return Normalizer.normalize(text(s),Normalizer.Form.NFKD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");}
 public static String host(String link){try{return new URL(link).getHost().toLowerCase(Locale.ROOT);}catch(Exception e){return "";}}
 private static boolean domain(String host,String name){return host.equals(name)||host.endsWith("."+name);}
 public static boolean searchLink(String link){
  String h=host(link);
  return h.matches("(?:.*\\.)?google\\.[a-z.]+")||domain(h,"bing.com")||domain(h,"duckduckgo.com")||domain(h,"search.yahoo.com");
 }
 private static boolean brand(String segment,String link,String siteName){
  String s=text(segment),n=normalized(s),site=normalized(siteName);
  if(n.isEmpty())return false;
  if(BRAND.matcher(s).matches())return true;
  return ownBrand(s,link,siteName);
 }
 private static boolean ownBrand(String segment,String link,String siteName){
  String n=normalized(segment),site=normalized(siteName);
  if(n.isEmpty())return false;
  if(!site.isEmpty()&&site.length()>=3&&n.equals(site)&&!SEPARATOR.matcher(siteName).find())return true;
  String h=host(link);
  if(h.isEmpty())return false;
  if(n.equals(normalized(h)))return true;
  if(domain(h,"themoviedb.org")&&n.matches("(?:the)?moviedatabase(?:tmdb)?|tmdb"))return true;
  if(domain(h,"google.com")&&n.equals("googlesearch"))return true;
  if(domain(h,"amazon.com")&&n.matches("primevideo|amazonprimevideo"))return true;
  if(domain(h,"disneyplus.com")&&n.equals("disney"))return true;
  // Match the registrable brand component of a page's own domain,
  // e.g. Cinema Vault on cinemavault.example, without trimming other
  // dash-separated movie subtitles.
  String[] parts=h.split("\\.");
  int idx=parts.length-2;if(idx>=1&&parts[parts.length-1].length()==2&&parts[idx].matches("co|com|org|net"))idx--;
  return idx>=0&&n.length()>=3&&n.equals(normalized(parts[idx]));
 }
 private static String rawMeta(Document d,String key){Element e=d.selectFirst("meta[property='"+key+"'],meta[name='"+key+"']");return e==null?"":e.attr("content").trim();}
 private static String stripSite(String raw,String link,String siteName){
  String s=text(raw);
  String[] lines=s.split("[\\r\\n]+");
  if(lines.length>1){ArrayList<String> kept=new ArrayList<>();for(String line:lines)if(!line.trim().isEmpty()&&!brand(line,link,siteName))kept.add(line.trim());if(!kept.isEmpty())s=String.join(" ",kept);}
  s=s.replaceAll("[\\r\\n]+"," ").replaceAll("\\s+"," ").trim();
  if(s.isEmpty())return s;
  // Support "IMDb: Film Title" without stripping meaningful film subtitles.
  int colon=s.indexOf(':');boolean branded=false;
  if(colon>0&&brand(s.substring(0,colon),link,siteName)){s=s.substring(colon+1).trim();branded=true;}
  Matcher on=Pattern.compile("(?i)^(.+?)\\s+on\\s+(.+)$").matcher(s);
  if(on.matches()&&ownBrand(on.group(2),link,siteName)){s=on.group(1).trim();branded=true;}
  String[] parts=SEPARATOR.split(s);
  int first=0,last=parts.length-1;
  // If both pieces are brand-like words, prefer stripping the actual
  // host brand. "Max | IMDb" and "IMDb | Max" must both leave "Max".
  if(first<last&&ownBrand(parts[first],link,siteName)&&!ownBrand(parts[last],link,siteName)){first++;branded=true;}
  while(last>first&&brand(parts[last],link,siteName)){last--;branded=true;}
  while(first<last&&brand(parts[first],link,siteName)){first++;branded=true;}
  if(branded){
   while(last>first&&(PROMO.matcher(parts[last].trim()).matches()||parts[last].trim().toLowerCase(Locale.ROOT).endsWith(" wiki")))last--;
  }
  // Preserve punctuation exactly for the actual movie title (including
  // meaningful dashes rather than reconstructing the remaining segments).
  if(first!=0||last!=parts.length-1){
   Matcher m=SEPARATOR.matcher(s);ArrayList<Integer> starts=new ArrayList<>(),ends=new ArrayList<>();starts.add(0);
   while(m.find()){ends.add(m.start());starts.add(m.end());}ends.add(s.length());
   s=s.substring(starts.get(first),ends.get(last)).trim();
  }
  if(branded){
   if(host(link).matches("(?i)(?:.*\\.)?(?:netflix|hulu|primevideo|amazon|disneyplus|peacocktv|paramountplus|tubitv|max|hbomax|pluto|roku|apple)\\.[a-z.]+"))s=s.replaceFirst("(?i)^watch\\s+(.+?)(?:\\s+online)?$","$1").trim();
   s=s.replaceFirst("(?i)\\s+(?:movie reviews?|movie ratings?|official trailer|watch online)$","").trim();
  }
  if(PROMO.matcher(s).matches()||s.matches("(?i)^(?:https?://|www\\.).*")||s.matches("(?i)^(?:access denied|just a moment|request blocked|page not found|security check|please enable javascript|robot check|attention required|captcha|403 forbidden|404 not found|sign in|log in|untitled)[.!…]*$"))return "";
  return s;
 }
 public static String year(String raw,String link,String siteName){
  String s=stripSite(raw,link,siteName);Matcher m=QUALIFIER.matcher(s);if(m.find())return m.group(1);m=TV_YEAR.matcher(s);return m.find()?m.group(1):"";
 }
 public static String clean(String raw,String link,String siteName){
  String s=stripSite(raw,link,siteName);
  s=QUALIFIER.matcher(s).replaceFirst("");s=TV_YEAR.matcher(s).replaceFirst("");s=MEDIUM.matcher(s).replaceFirst("").trim();
  return s.length()<=180?s:"";
 }
 public static String clean(String raw,String link){return clean(raw,link,"");}
 public static String shareTitle(String raw,String link){return ownBrand(text(raw),link,"")?"":clean(raw,link);}
 public static String siteName(Document d){return rawMeta(d,"og:site_name");}
 public static String documentTitle(Document d){
  String link=d.location().isEmpty()?d.baseUri():d.location(),site=siteName(d);
  // Movie-specific title markup is preferable to SEO, social/share and
  // document captions. The schema is handled separately by the importer.
  for(String selector:new String[]{"[data-testid=hero__pageTitle]","h1#media-hero-label","h1#firstHeading","h1[itemprop=name]","h1[data-qa=movie-title]"}){
   Element el=d.selectFirst(selector);if(el!=null){String t=clean(el.text(),link,site);if(!t.isEmpty())return t;}
  }
  Element heading=d.selectFirst("main h1, article h1, h1");
  if(heading!=null){
   String raw=heading.text(),t=clean(raw,link,site);
   if(!t.isEmpty()&&!ownBrand(t,link,site)&&!t.matches("(?i)^(?:home|watch now|movies and tv|find movies|sign up|welcome|search results|welcome to .*)$"))return t;
  }
  for(String raw:new String[]{rawMeta(d,"og:title"),rawMeta(d,"twitter:title"),d.title()}){
   String t=clean(raw,link,site);if(!t.isEmpty()&&(!brand(raw,link,site)||!t.equals(raw.trim())))return t;
  }
  return "";
 }
 public static String documentYear(Document d){
  String link=d.location().isEmpty()?d.baseUri():d.location(),site=siteName(d);
  for(String raw:new String[]{rawMeta(d,"og:title"),d.title()}){String y=year(raw,link,site);if(!y.isEmpty())return y;}
  return "";
 }
}
