package com.jayflyhigh.marquee.home;

import org.jsoup.nodes.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;

/** Same normal Google Search lookup for any supported share origin.
 * Only the matched movie knowledge panel is accepted; snippets, ads,
 * aggregate review scores and unrelated result cards are not metadata. */
public final class GoogleMetadata {
 public static String searchUrl(String title,String release){
  String clean=PosterSearch.cleanTitle(title),year=PosterSearch.releaseYear(title,release);
  String query=clean+(year.isEmpty()||clean.endsWith(" "+year)?"":" "+year)+" movie";
  try{return "https://www.google.com/search?hl=en&gl=us&q="+URLEncoder.encode(query,"UTF-8");}catch(Exception e){return "";}
 }
 private static String text(Element e){return e==null?"":e.text().trim();}
 private static String labeled(Element root,String keys){
  for(Element e:root.select("[data-attrid]")){
   String attr=e.attr("data-attrid").toLowerCase(Locale.ROOT);
   if(!attr.matches(".*(?::|/|_)(?:"+keys+")$")&&!attr.matches("(?:"+keys+")"))continue;
   String value=e.text().replaceFirst("(?i)^(?:"+keys+")\\s*:?\\s*","").trim();
   if(!value.isEmpty()&&value.length()<1800)return value;
  }return "";
 }
 private static Element panel(Document d){return d.selectFirst("[data-attrid='kc:/film/film:title'], [data-attrid='kc:/tv/tv_program:title'], [data-attrid=title], div.kno-ecr-pt");}
 public static String title(Document d,String expected,String release){
  String base=d.location().isEmpty()?d.baseUri():d.location();
  if(!MovieTitle.searchLink(base)||!MovieTitle.host(base).matches("(?:.*\\.)?google\\.[a-z.]+"))return "";
  Element el=panel(d);String name=MovieTitle.clean(text(el),base);
  if(name.isEmpty())return "";
  // A search may include a trailing type or year as a qualifier.
  String query=PosterSearch.cleanTitle(expected);
  String plain=query.replaceFirst("(?i)\\s+(?:movie|film|tv show|series)$","").replaceFirst("\\s+(?:19|20)\\d{2}$","");
  if(!expected.isEmpty()&&!PosterSearch.metadataTitleEquals(query,name)&&!PosterSearch.metadataTitleEquals(plain,name)&&!CoverSearch.movieAliasMatches(query,name)&&!PosterSearch.catalogTitleEquals(query+" movie",name)&&!PosterSearch.catalogTitleEquals(query+" film",name))return "";
  return name;
 }
 public static MovieDetails parse(Document d,String expected,String release){
  String name=title(d,expected,release);
  if(name.isEmpty())return new MovieDetails("","");
  Element h=panel(d),root=h.closest(".kp-wholepage, .knowledge-panel, .kno-kp, [data-attrid='kc:/film/film'], [data-attrid='kc:/tv/tv_program']");
  if(root==null)root=d;
  String date=labeled(root,"release date|release_date|date released|first episode date|first_air_date");
  String subtitle=labeled(root,"subtitle|sub_title");
  String expectedYear=PosterSearch.releaseYear(expected,release),actualYear=PosterSearch.releaseYear("",date);
  if(actualYear.isEmpty())actualYear=PosterSearch.releaseYear("",subtitle);
  if(actualYear.isEmpty())actualYear=MovieTitle.year(text(h),d.location(),"");
  if(!expectedYear.isEmpty()&&!actualYear.isEmpty()&&!expectedYear.equals(actualYear))return new MovieDetails("","");
  if(MovieDetails.releaseDate(date).isEmpty())date=actualYear;
  String rating=labeled(root,"content rating|content_rating|mpaa rating|mpaa_rating|mpaa_film_rating|film_rating|age rating|age_rating");
  if(MovieDetails.contentRating(rating).isEmpty())rating=labeled(root,"rating");
  String runtime=labeled(root,"runtime|running_time|duration|length");
  String genre=labeled(root,"genre|genres");
  // Some Google layouts place the facts on a title-panel subtitle.
  if(!subtitle.isEmpty()){
   for(String part:subtitle.split("[·•|]")){
    String p=part.trim();
    if(MovieDetails.contentRating(rating).isEmpty()&&!MovieDetails.contentRating(p).isEmpty()&&!p.matches("\\d+"))rating=p;
    if(MovieDetails.runtime(runtime).isEmpty()&&p.matches("(?i).*\\d\\s*(?:h|hr|hours?|m|min|minutes?)\\b.*"))runtime=p;
    if(genre.isEmpty()&&p.matches("(?i)(?:action|adventure|animation|anime|comedy|crime|documentary|drama|family|fantasy|history|horror|music|musical|mystery|romance|romantic comedy|sci[- ]?fi|science fiction|sport|thriller|war|western)(?:\\s*[/,]\\s*(?:action|adventure|animation|anime|comedy|crime|documentary|drama|family|fantasy|history|horror|music|musical|mystery|romance|romantic comedy|sci[- ]?fi|science fiction|sport|thriller|war|western))*"))genre=p;
   }
  }
  String desc=labeled(root,"description|plot|synopsis");
  return new MovieDetails(MovieDetails.synopsis(desc),genre,rating,runtime,date);
 }
}
