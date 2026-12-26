package com.jayflyhigh.marquee.home;

import java.net.URLEncoder;
import java.text.Normalizer;
import java.util.*;

/** Strict, year-aware matching for public movie catalog data. A publisher's
 * title prefix and a leading article are allowed; subtitles, sequels, and
 * unrelated titles are never fuzzy-matched when enriching an identified film. */
public final class CatalogMetadata {
 private CatalogMetadata(){}
 public static String searchUrl(String title){
  try{return "https://itunes.apple.com/search?country=US&media=movie&entity=movie&attribute=movieTerm&limit=200&term="+URLEncoder.encode(PosterSearch.cleanTitle(title),"UTF-8");}
  catch(Exception e){throw new IllegalArgumentException(e);}
 }
 public static boolean sameTitle(String a,String b){return PosterSearch.metadataTitleEquals(a,b);}
 /** Same verified film, not merely a similar title. Known conflicting IDs
  * and years always take precedence over alias matching. */
 public static boolean sameFilm(String title,String release,String imdb,String tmdb,
                                String otherTitle,String otherRelease,String otherImdb,String otherTmdb){
  String y=PosterSearch.releaseYear(title,release),oy=PosterSearch.releaseYear(otherTitle,otherRelease);
  if(!y.isEmpty()&&!oy.isEmpty()&&!y.equals(oy))return false;
  String a=ScreeningIdentity.mediaId(imdb),b=ScreeningIdentity.mediaId(otherImdb);
  String c=ScreeningIdentity.mediaId(tmdb),d=ScreeningIdentity.mediaId(otherTmdb);
  if(!a.isEmpty()&&!b.isEmpty()&&!a.equals(b)||!c.isEmpty()&&!d.isEmpty()&&!c.equals(d))return false;
  return !a.isEmpty()&&a.equals(b)||!c.isEmpty()&&c.equals(d)||!y.isEmpty()&&y.equals(oy)&&sameTitle(title,otherTitle);
 }
 public static final class Entry{
  public final String id,title,kind,date,description,genre,rating,poster;public final long runtimeMillis;
  public Entry(String id,String title,String kind,String date,String description,String genre,String rating,long runtimeMillis){
   this(id,title,kind,date,description,genre,rating,runtimeMillis,"");
  }
  public Entry(String id,String title,String kind,String date,String description,String genre,String rating,long runtimeMillis,String poster){
   this.id=id;this.title=title;this.kind=kind;this.date=date;this.description=description;this.genre=genre;this.rating=rating;this.runtimeMillis=runtimeMillis;this.poster=poster;
  }
  public MovieDetails details(){
   long minutes=Math.round(runtimeMillis/60000.0);
   String runtime=minutes>0&&minutes<=999?Long.toString(minutes):"";
   return new MovieDetails(MovieDetails.synopsis(description),genre,rating,runtime,date);
  }
 }
 public static Entry choose(List<Entry> entries,String title,String release){
  String year=PosterSearch.releaseYear(title,release);
  Entry best=null;int rank=0;boolean ambiguous=false;Set<String> plausibleYears=new HashSet<>();
  for(Entry entry:entries){
   if(!"feature-movie".equals(entry.kind)||entry.id.isEmpty()||!sameTitle(title,entry.title))continue;
   String actual=PosterSearch.releaseYear("",entry.date);
   if(actual.isEmpty()||(!year.isEmpty()&&!year.equals(actual)))continue;
   plausibleYears.add(actual);
   int score=PosterSearch.catalogTitleEquals(title,entry.title)?2:1;
   if(best==null||score>rank){best=entry;rank=score;ambiguous=false;}
   else if(score==rank){
    String prior=PosterSearch.releaseYear("",best.date);
    // Same title/year across HD or SD offers is the same film; different
    // editions with materially different runtimes are not assumed identical.
    if(!prior.equals(actual)||(!best.id.equals(entry.id)&&best.runtimeMillis>0&&entry.runtimeMillis>0&&Math.abs(best.runtimeMillis-entry.runtimeMillis)>5*60000))ambiguous=true;
    else if(best.details().needsMore()&&!entry.details().needsMore())best=entry;
   }
  }
  return ambiguous||(year.isEmpty()&&plausibleYears.size()>1)?null:best;
 }
}
