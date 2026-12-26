package com.jayflyhigh.marquee.home;

import org.jsoup.nodes.*;
import java.net.URL;
import java.util.*;
import java.util.regex.*;
import java.time.*;
import java.time.format.*;

/** Public catalog metadata, not generated summaries. Reject placeholders and
 * never attach details from a redirect to a different movie. */
public final class MovieDetails {
 public final String description,genre,rating,duration,release;
 public MovieDetails(String description,String genre){this(description,genre,"","","");}
 public MovieDetails(String description,String genre,String rating,String duration,String release){
  this.description=hasDescription(description)?description.trim():"";this.genre=cleanGenre(genre);this.rating=contentRating(rating);this.duration=runtime(duration);this.release=releaseDate(release);
 }
 private static String trim(String s){return s==null?"":s.trim();}
 public static boolean missingValue(String s){return trim(s).matches("(?i)^(?:|n/a|unknown|not available|unavailable|none|tbd|not set|not found|pending|–|—|-)$");}
 public static String cleanGenre(String value){
  String s=trim(value);
  if(missingValue(s)||s.equalsIgnoreCase("genre"))return "";
  return s.replaceAll("(?i)\\bsci[- ]?fi\\b","Science Fiction").replaceAll("\\s*/\\s*",", ");
 }
 /** A classification is not an IMDb score, critic percentage or star rating. */
 public static String contentRating(String raw){
  String s=trim(raw).toUpperCase(Locale.US);
  Matcher m=Pattern.compile("^(?:RATED\\s+)?(TV[- ]?(?:Y7(?:[- ]?FV)?|Y|G|PG|14|MA)|PG[- ]?13|NC[- ]?17|7\\+|10\\+|13\\+|16\\+|18\\+|NOT RATED|UNRATED|NR|UR|PG|G|R|X|U|12A|12|15|18|M|MA15\\+|R18\\+)(?=$|[\\s(,;])").matcher(s);
  if(!m.find())return "";
  String v=m.group(1).replace(" ","-");
  if(v.equals("NOT-RATED")||v.equals("UNRATED")||v.equals("UR"))return "NR";
  if(v.equals("PG-13"))return "PG13";
  if(v.startsWith("TV")&&!v.startsWith("TV-"))return "TV-"+v.substring(2);
  return v;
 }
 public static String runtime(String raw){
  String s=trim(raw);
  if(!s.matches("(?i)(?:PT(?=\\d)(?:\\d+H)?(?:\\d+M)?(?:\\d+S)?|\\d{1,2}:\\d{2}|\\d{1,3}|\\d+\\s*(?:hours?|hrs?|h)(?:\\s*\\d+\\s*(?:minutes?|mins?|m))?|\\d+\\s*(?:minutes?|mins?|m))"))return "";
  String normalized=MovieFormat.duration(s);
  return normalized.matches("\\d+ MIN|\\d+ HR \\d+ MIN")?normalized:"";
 }
 public static String releaseDate(String raw){
  String s=trim(raw);
  if(s.matches("(?:18|19|20)\\d{2}"))return s;
  Matcher numeric=Pattern.compile("\\b(\\d{1,2}/\\d{1,2}/(?:18|19|20)\\d{2})\\b").matcher(s);
  if(numeric.find())try{return LocalDate.parse(numeric.group(1),DateTimeFormatter.ofPattern("M/d/uuuu",Locale.US).withResolverStyle(ResolverStyle.STRICT)).format(DateTimeFormatter.ofPattern("MMM d, uuuu",Locale.US));}catch(Exception ignored){}
  String formatted=MovieFormat.release(s.replaceFirst("(?i),?\\s+(?:Original|Limited|Wide|Re-release|Streaming)$",""));
  try{return LocalDate.parse(formatted,DateTimeFormatter.ofPattern("MMM d, uuuu",Locale.US).withResolverStyle(ResolverStyle.STRICT)).format(DateTimeFormatter.ofPattern("MMM d, uuuu",Locale.US));}catch(Exception ignored){return "";}
 }
 public static boolean fullRelease(String s){return !releaseDate(s).isEmpty()&&!releaseDate(s).matches("\\d{4}");}
 public static String betterRelease(String current,String incoming){
  String a=releaseDate(current),b=releaseDate(incoming);
  if(a.isEmpty())return b;
  if(!fullRelease(a)&&fullRelease(b)&&PosterSearch.releaseYear("",a).equals(PosterSearch.releaseYear("",b)))return b;
  return a;
 }
 public boolean needsMore(){return description.isEmpty()||genre.isEmpty()||rating.isEmpty()||duration.isEmpty()||!fullRelease(release);}
 public boolean empty(){return description.isEmpty()&&genre.isEmpty()&&rating.isEmpty()&&duration.isEmpty()&&release.isEmpty();}
 public static boolean hasDescription(String value){
  if(value==null||value.trim().isEmpty())return false;
  String s=value.trim().toLowerCase(Locale.ROOT).replace('’','\'').replaceAll("\\s+"," ").replaceAll("[.!]+$","");
  return !(s.matches("(?:no|missing) (?:movie )?(?:description|synopsis|plot|overview)(?: (?:available|found|provided|yet))?")||s.matches("(?:description|synopsis|plot|overview) (?:unavailable|not available|coming soon|not yet available|not found)")||s.startsWith("we don't have an overview")||s.startsWith("we don't have a synopsis")||s.startsWith("there is no overview")||s.startsWith("discover reviews, ratings")||s.startsWith("discover reviews, trailers")||s.startsWith("stay updated with critic and audience scores")||s.equals("n/a")||s.equals("tbd")||s.equals("coming soon")||s.equals("not available")||s.equals("unknown")||s.equals("no description"));
 }
 public static String synopsis(String s){return s!=null&&s.trim().length()>=20&&hasDescription(s)?s.trim():"";}
 public MovieDetails fill(MovieDetails next){return new MovieDetails(description.isEmpty()?next.description:description,genre.isEmpty()?next.genre:genre,rating.isEmpty()?next.rating:rating,duration.isEmpty()?next.duration:duration,betterRelease(release,next.release));}
 /** Merge independent sources without borrowing facts from another release. */
 public MovieDetails fillVerified(MovieDetails next){
  String a=PosterSearch.releaseYear("",release),b=PosterSearch.releaseYear("",next.release);
  return !a.isEmpty()&&!b.isEmpty()&&!a.equals(b)?this:fill(next);
 }
 public boolean sameAs(MovieDetails other){
  return description.equals(other.description)&&genre.equals(other.genre)&&rating.equals(other.rating)&&duration.equals(other.duration)&&release.equals(other.release);
 }
 private static String text(Element e){return e==null?"":e.text().trim();}
 private static boolean rtPage(String actual,String matched){
  try{URL a=new URL(actual),m=new URL(matched);String ap=a.getPath().replaceFirst("/$",""),mp=m.getPath().replaceFirst("/pictures$","").replaceFirst("/$","");
   return a.getHost().matches("(?i)(?:www\\.)?rottentomatoes\\.com")&&m.getHost().matches("(?i)(?:www\\.)?rottentomatoes\\.com")&&mp.matches("/(?:m|tv)/[A-Za-z0-9_-]+")&&ap.equals(mp);
  }catch(Exception e){return false;}
 }
 public static MovieDetails rottenTomatoes(Document d,String title,String matched){
  String base=d.location().isEmpty()?d.baseUri():d.location();
  if(!rtPage(base,matched))return new MovieDetails("","");
  Element meta=d.selectFirst("meta[property=og:title]");
  String name=meta==null?"":meta.attr("content").replaceFirst("(?i)\\s*\\|\\s*Rotten Tomatoes$","");
  if(!PosterSearch.metadataTitleEquals(title,name)&&!CoverSearch.movieAliasMatches(title,name))return new MovieDetails("","");
  String desc=synopsis(text(d.selectFirst("[data-qa=synopsis-value], [data-qa=movie-info-synopsis], [slot=synopsis]")));
  LinkedHashSet<String> genres=new LinkedHashSet<>();String rating="",runtime="",release="",streamDate="";
  for(Element label:d.select("[data-qa=item-label]")){
   String key=text(label).toLowerCase(Locale.ROOT);
   Element dt=label.closest("dt");Element dd=dt==null?null:dt.nextElementSibling();
   if(dd==null||!dd.tagName().equals("dd"))continue;
   if(key.equals("genre")||key.equals("genres")){for(Element g:dd.select("[data-qa=item-value]")){if(!text(g).isEmpty())genres.add(text(g));}if(genres.isEmpty()&&!text(dd).isEmpty())genres.add(text(dd));}
   else if(key.equals("rating")||key.equals("content rating"))rating=text(dd);
   else if(key.equals("runtime")||key.equals("running time"))runtime=text(dd);
   else if(key.equals("release date (theaters)")||key.equals("release date")||key.equals("premiere date")||key.equals("first aired"))release=text(dd);
   else if(key.equals("release date (streaming)"))streamDate=text(dd);
  }
  return new MovieDetails(desc,String.join(", ",genres),rating,runtime,release.isEmpty()?streamDate:release);
 }
}
