package com.jayflyhigh.marquee.home;

import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;

/** Discover films through their ordinary public, server-rendered catalog
 * pages, then read the primary poster and movie-specific photo gallery.
 * No service API, API key, backend, or generic search thumbnail is needed. */
public final class FilmGallery {
 private static final String FA="https://www.filmaffinity.com/us/";
 private static final String RT="https://www.rottentomatoes.com/";
 private static final Pattern FILM=Pattern.compile("/(?:us|en|ca|uk)/film(\\d+)\\.html");
 private static final Pattern YEAR=Pattern.compile("\\b(?:19|20)\\d{2}\\b");
 private static final Pattern OBJECT=Pattern.compile("\\{[^{}]*\\}");
 private static final Pattern FIELD=Pattern.compile("\"([^\"]+)\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
 private static final Pattern NOT_STILL=Pattern.compile("(?i)\\b(poster|artwork|wallpaper|banner|fan art|headshot|premiere|red carpet|behind[ -]the[ -]scenes|on[ -]set|set photo|press conference|photo shoot|trailer thumbnail|logo)\\b");
 private static String base(Document doc){return doc.location().isEmpty()?doc.baseUri():doc.location();}
 private static boolean host(String url,String name){try{String h=new URL(url).getHost().toLowerCase(Locale.ROOT);return h.equals(name)||h.endsWith("."+name);}catch(Exception e){return false;}}
 private static String path(String url){try{return new URL(url).getPath();}catch(Exception e){return "";}}
 private static String text(Element e){return e==null?"":e.text().trim();}
 private static String enc(String s){try{return URLEncoder.encode(s,"UTF-8");}catch(Exception e){return "";}}
 private static String year(String s){Matcher m=YEAR.matcher(s==null?"":s);return m.find()?m.group():"";}
 private static boolean yearMatches(String expected,String observed){return expected.isEmpty()||expected.equals(year(observed));}
 private static String url(Element e){return e==null?"":e.absUrl("href");}
 private static String filmId(String href){if(!host(href,"filmaffinity.com"))return "";Matcher m=FILM.matcher(path(href));return m.matches()?m.group(1):"";}
 private static String faGallery(String id){return FA+"filmimages.php?movie_id="+id;}
 public static String searchUrl(String title){return FA+"search.php?stype=title&stext="+enc(PosterSearch.cleanTitle(title));}
 public static String rtSearchUrl(String title){return RT+"search?search="+enc(PosterSearch.cleanTitle(title));}
 private static void hit(Map<String,String> exact, Map<String,String> alias,String title,String actual,String release,String foundYear,String result){
  if(result.isEmpty()||actual.isEmpty()||!yearMatches(release,foundYear))return;
  if(PosterSearch.exactMovieTitle(title,actual))exact.put(result,actual);
  else if(CoverSearch.movieAliasMatches(title,actual))alias.put(result,actual);
 }
 private static List<String> choose(Map<String,String> exact,Map<String,String> alias){
  // Distinct remakes/aliases cannot be disambiguated by a search's order alone.
  if(exact.size()==1)return new ArrayList<>(exact.keySet());
  if(exact.isEmpty()&&alias.size()==1)return new ArrayList<>(alias.keySet());
  return Collections.emptyList();
 }
 /** A search sometimes redirects straight to a film detail page. Both the
  * redirect target and the search cards must match the intended film/year. */
 public static List<String> filmAffinityLinks(Document d,String title,String release){
  String base=base(d),expectedYear=PosterSearch.releaseYear(title,release);
  if(!host(base,"filmaffinity.com"))return Collections.emptyList();
  Map<String,String> exact=new LinkedHashMap<>(),alias=new LinkedHashMap<>();
  String direct=filmId(base);
  if(!direct.isEmpty()){
   String name=text(d.selectFirst("h1#main-title [itemprop=name], h1#main-title a"));
   if(name.isEmpty())name=text(d.selectFirst("h1#main-title"));
   String actualYear=text(d.selectFirst("[itemprop=datePublished]"));
   hit(exact,alias,title,name,expectedYear,actualYear,faGallery(direct));
  }else if(path(base).endsWith("/search.php")){
   for(Element card:d.select(".movie-card[data-movie-id]")){
    Element a=card.selectFirst(".mc-title a[href]");
    String id=filmId(url(a));
    if(id.isEmpty()||!id.equals(card.attr("data-movie-id")))continue;
    hit(exact,alias,title,text(a),expectedYear,text(card.selectFirst(".mc-year")),faGallery(id));
   }
  }
  return choose(exact,alias);
 }
 /** Only accept uncropped pictures linked in the explicitly labeled Stills
  * section, not the gallery's unrelated poster/cover thumbnail panels. */
 public static List<CoverSearch.Candidate> filmAffinityStills(Document d,String title,String release){
  String base=base(d);
  if(!host(base,"filmaffinity.com")||!path(base).endsWith("/filmimages.php"))return Collections.emptyList();
  Element card=d.selectFirst(".moviecard-section-container[data-movie-id]");
  if(card==null)return Collections.emptyList();
  Element main=d.selectFirst("h1#main-title a[href]");
  String id=filmId(url(main)),canonical=text(main);
  if(id.isEmpty()||!id.equals(card.attr("data-movie-id"))||!base.contains("movie_id="+id)||!CoverSearch.movieAliasMatches(title,canonical))return Collections.emptyList();
  String foundYear=text(card.selectFirst(".mc-info-container .card-body .flex-grow-1 > .mt-2"));
  if(!yearMatches(PosterSearch.releaseYear(title,release),foundYear))return Collections.emptyList();
  List<CoverSearch.Candidate> result=new ArrayList<>();
  for(Element panel:d.select(".images-panel")){
   Element head=panel.selectFirst(".card-header");
   if(!"Stills".equalsIgnoreCase(text(head)))continue;
   for(Element a:panel.select("a.thumbnail[href][data-title]")){
    Document tooltip=Jsoup.parseBodyFragment(a.attr("data-title"));
    if(!PosterSearch.exactMovieTitle(canonical,text(tooltip.selectFirst(".title")))||!"Stills".equalsIgnoreCase(text(tooltip.selectFirst(".type[data-type-id=9]"))))continue;
    String picture=url(a);
    if(!host(picture,"pics.filmaffinity.com")||!path(picture).matches("(?i)/[^/]+-\\d+-large\\.(jpg|jpeg|png|webp)")||NOT_STILL.matcher(text(tooltip)).find())continue;
    result.add(new CoverSearch.Candidate(picture,base,canonical+" — categorized film still",base,300-result.size()));
   }
  }
  return CoverSearch.rank(result);
 }
 /** Secondary public catalog: match the result's title and release year. */
 public static List<String> rtLinks(Document d,String title,String release){
  String base=base(d);if(!host(base,"rottentomatoes.com")||!path(base).equals("/search"))return Collections.emptyList();
  String expectedYear=PosterSearch.releaseYear(title,release);
  Map<String,String> exact=new LinkedHashMap<>(),alias=new LinkedHashMap<>();
  for(Element row:d.select("search-page-media-row")){
   Element a=row.selectFirst("a[slot=title][href]");String u=url(a),p=path(u);
   if(!host(u,"rottentomatoes.com")||!p.matches("/(?:m|tv)/[A-Za-z0-9_-]+"))continue;
   String y=row.attr("release-year");if(y.isEmpty())y=row.attr("releaseyear");if(y.isEmpty())y=row.attr("start-year");
   hit(exact,alias,title,text(a),expectedYear,y,RT.substring(0,RT.length()-1)+p+"/pictures");
  }
  return choose(exact,alias);
 }
 /** The ordinary photos page includes original image dimensions, unlike
  * its forced 16:9 display tiles. Require a real caption of actors in the
  * film; the unlabeled posters and promotional backdrops are not accepted. */
 public static List<CoverSearch.Candidate> rtStills(Document d,String title){
  String base=base(d);if(!host(base,"rottentomatoes.com")||!path(base).matches("/(?:m|tv)/[A-Za-z0-9_-]+/pictures"))return Collections.emptyList();
  String canonical=text(d.selectFirst("h1 [data-qa=pictures-page-title]")).replaceFirst("(?i)\\s+Pictures$","");
  if(!CoverSearch.movieAliasMatches(title,canonical))return Collections.emptyList();
  Element gallery=d.selectFirst("script#photosCarousel[type=application/json]");
  if(gallery==null)return Collections.emptyList();
  List<CoverSearch.Candidate> result=new ArrayList<>();
  Matcher objects=OBJECT.matcher(gallery.data());
  while(objects.find()){
   Map<String,String> f=new HashMap<>();Matcher fields=FIELD.matcher(objects.group());
   while(fields.find())f.put(fields.group(1),ArtworkSearch.decodeJsonString(fields.group(2)));
   String caption=f.getOrDefault("caption",""),pic=f.getOrDefault("imageUrl","");
   if(!PosterSearch.titleEvidence(canonical,caption)||!caption.matches("(?is).*\\b(?:as|in)\\b.*")||NOT_STILL.matcher(caption).find()||!host(pic,"resizing.flixster.com"))continue;
   try{int w=Integer.parseInt(f.getOrDefault("width","0")),h=Integer.parseInt(f.getOrDefault("height","0"));
    if(ArtworkSearch.dimensions(ArtworkSearch.Kind.COVER,w,h))result.add(new CoverSearch.Candidate(pic,base,caption,base,260-result.size()));
   }catch(Exception ignored){}
  }
  return CoverSearch.rank(result);
 }

 /** Use only the original image URL actually embedded in a signed public
  * Flixster resize URL. Do not fabricate resize signatures or enlarge a
  * search thumbnail. Both the outer and inner routes are published URLs. */
 private static String rtOriginal(String raw){
  if(!host(raw,"resizing.flixster.com"))return "";
  String prefix="https://resizing.flixster.com/";
  int i=raw.lastIndexOf(prefix);
  if(i<0)return "";
  String original=raw.substring(i);
  String low=original.toLowerCase(Locale.ROOT);
  if(low.contains("default")||low.contains("placeholder")||low.contains("missing")||low.contains("logo"))return "";
  return original;
 }
 private static void addRtPoster(List<PosterSearch.Candidate> out,String raw,String base,String title,int score){
  String original=rtOriginal(raw);if(original.isEmpty())return;
  PosterSearch.Candidate c=PosterSearch.verified(original,base,title+" primary catalog poster",score);
  if(c!=null)out.add(c);
  if(!original.equals(raw)){c=PosterSearch.verified(raw,base,title+" primary catalog poster",score-1);if(c!=null)out.add(c);}
 }
 /** The catalog result card links the film title, release year, and primary
  * poster to the same movie ID. Prefer the embedded original-sized image. */
 public static List<PosterSearch.Candidate> rtSearchPosters(Document d,String title,String release){
  List<String> links=rtLinks(d,title,release);
  if(links.size()!=1)return Collections.emptyList();
  String movie=links.get(0).replaceFirst("/pictures$","");
  List<PosterSearch.Candidate> result=new ArrayList<>();
  for(Element row:d.select("search-page-media-row")){
   Element a=row.selectFirst("a[slot=title][href]"),thumb=row.selectFirst("a[slot=thumbnail][href]");
   if(!path(url(a)).equals(path(movie))||!path(url(thumb)).equals(path(movie)))continue;
   Element img=thumb.selectFirst("img[src], rt-img[src]");
   if(img==null||!CoverSearch.movieAliasMatches(title,img.attr("alt")))continue;
   addRtPoster(result,img.absUrl("src"),base(d),text(a),350);
  }
  return PosterSearch.rank(result);
 }
 /** Meta artwork on a movie page or its own pictures page is the catalog
  * primary poster, not a cast image from the page body. The caller must
  * pass the exact URL selected by the title/year-verified search result. */
 public static List<PosterSearch.Candidate> rtPagePosters(Document d,String title,String matchedMovie){
  String base=base(d);if(!host(base,"rottentomatoes.com")||!host(matchedMovie,"rottentomatoes.com"))return Collections.emptyList();
  String p=path(matchedMovie).replaceFirst("/pictures$","");
  if(!p.matches("/(?:m|tv)/[A-Za-z0-9_-]+")||!(path(base).equals(p)||path(base).equals(p+"/pictures")))return Collections.emptyList();
  Element metaTitle=d.selectFirst("meta[property=og:title]");
  String canonical=metaTitle==null?"":metaTitle.attr("content").replaceFirst("(?i)\\s*\\|\\s*Rotten Tomatoes$","").replaceFirst("(?i)\\s+Pictures$","");
  if(!CoverSearch.movieAliasMatches(title,canonical))return Collections.emptyList();
  Element poster=d.selectFirst("meta[property=og:image]");
  List<PosterSearch.Candidate> result=new ArrayList<>();
  if(poster!=null)addRtPoster(result,poster.attr("content"),base,canonical,360);
  return PosterSearch.rank(result);
 }
 /** On the verified movie's photos page, use actual original landscape
  * dimensions and the gallery's imageUrl (fit-in), not imageUrlTile (crop).
  * An unlabeled film-catalog photo is eligible; explicit behind-the-scenes
  * / promotional labels and the primary poster are still rejected. */
 public static List<CoverSearch.Candidate> rtGalleryLandscapes(Document d,String title){
  String base=base(d);if(!host(base,"rottentomatoes.com")||!path(base).matches("/(?:m|tv)/[A-Za-z0-9_-]+/pictures"))return Collections.emptyList();
  String canonical=text(d.selectFirst("h1 [data-qa=pictures-page-title]")).replaceFirst("(?i)\\s+Pictures$","");
  if(!CoverSearch.movieAliasMatches(title,canonical))return Collections.emptyList();
  Element gallery=d.selectFirst("script#photosCarousel[type=application/json]");
  if(gallery==null)return Collections.emptyList();
  Element og=d.selectFirst("meta[property=og:image]");
  String primary=og==null?"":rtOriginal(og.attr("content"));
  Matcher primaryField=Pattern.compile("\"primaryImageUrl\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").matcher(gallery.data());
  String primary2=primaryField.find()?rtOriginal(ArtworkSearch.decodeJsonString(primaryField.group(1))):"";
  List<CoverSearch.Candidate> out=new ArrayList<>();
  // Re-rank captioned photos above unlabeled entries; image URLs are from
  // this title's gallery only, never from general image search.
  Matcher objects=OBJECT.matcher(gallery.data());
  while(objects.find()){
   Map<String,String> f=new HashMap<>();Matcher fields=FIELD.matcher(objects.group());
   while(fields.find())f.put(fields.group(1),ArtworkSearch.decodeJsonString(fields.group(2)));
   String caption=f.getOrDefault("caption",""),pic=f.getOrDefault("imageUrl",""),original=rtOriginal(pic);
   if(original.isEmpty()||original.equals(primary)||original.equals(primary2)||NOT_STILL.matcher(caption).find())continue;
   if(!caption.isEmpty()&&!PosterSearch.titleEvidence(canonical,caption)&&!caption.matches("(?i)^\\s*(?:scene|film still|movie still|still|photo|picture)\\s*\\d*\\s*$"))continue;
   try{
    int w=Integer.parseInt(f.getOrDefault("width","0")),h=Integer.parseInt(f.getOrDefault("height","0"));
    if(!ArtworkSearch.dimensions(ArtworkSearch.Kind.COVER,w,h)||w<400||h<200)continue;
    double ratio=(double)w/h;
    int score=200+(PosterSearch.titleEvidence(canonical,caption)&&caption.matches("(?is).*\\b(?:as|in)\\b.*")?100:0)
       +(ratio>=1.7&&ratio<=2.6?35:0)+Math.min(15,w/300);
    String label=canonical+" — movie gallery photo"+(caption.isEmpty()?"":" ("+caption+")");
    // Published fit-in version loads quickly on mobile and retains the
    // original aspect ratio. The embedded full-resolution URL is a backup.
    out.add(new CoverSearch.Candidate(pic,base,label,base,score));
    if(!original.equals(pic))out.add(new CoverSearch.Candidate(original,base,label,base,score-1));
   }catch(Exception ignored){}
  }
  return CoverSearch.rank(out);
 }
 /** Use only the film card's designated main image, never a random tile
  * from the poster/stills gallery. Match title, year, and film ID again. */
 public static List<PosterSearch.Candidate> filmAffinityPosters(Document d,String title,String release){
  String base=base(d);if(!host(base,"filmaffinity.com")||!path(base).endsWith("/filmimages.php"))return Collections.emptyList();
  Element card=d.selectFirst(".moviecard-section-container[data-movie-id]"),main=d.selectFirst("h1#main-title a[href]");
  if(card==null||main==null)return Collections.emptyList();
  String id=filmId(url(main)),canonical=text(main);
  if(id.isEmpty()||!id.equals(card.attr("data-movie-id"))||!base.contains("movie_id="+id)||!CoverSearch.movieAliasMatches(title,canonical))return Collections.emptyList();
  if(!yearMatches(PosterSearch.releaseYear(title,release),text(card.selectFirst(".mc-info-container .card-body .flex-grow-1 > .mt-2"))))return Collections.emptyList();
  Element image=card.selectFirst("#movie-main-image-container img");
  if(image==null)return Collections.emptyList();
  List<PosterSearch.Candidate> out=new ArrayList<>();
  for(String attr:new String[]{"data-srcset","srcset","data-src","src"})for(String item:image.attr(attr).split(",")){
   String u=ArtworkSearch.resolve(base,item.trim().split("\\s+")[0]);
   if(!host(u,"pics.filmaffinity.com")||!path(u).matches("(?i)/[^/]+-\\d+-(large|mmed|msmall)\\.(jpg|jpeg|png|webp)"))continue;
   int score=u.contains("-large.")?350:u.contains("-mmed.")?345:340;
   PosterSearch.Candidate c=PosterSearch.verified(u,base,canonical+" primary catalog poster",score);if(c!=null)out.add(c);
  }
  return PosterSearch.rank(out);
 }
}
