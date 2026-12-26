package com.jayflyhigh.marquee.home;

import org.jsoup.nodes.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;

/** Reads the ordinary public search and detail pages. No API endpoints,
 * authenticated session, or guessed image URLs are used. */
public final class TmdbPosters {
 private static final String ROOT="https://www.themoviedb.org";
 private static final Pattern ID=Pattern.compile("^/(movie|tv)/(\\d+)(?:-[^/]+)?/?$");
 private static final Pattern POSTER_FILE=Pattern.compile("^/t/p/(?:original|[wh][0-9]+(?:_and_[wh][0-9]+(?:_face)?)?)/[A-Za-z0-9_-]+\\.(?:jpg|jpeg|png|webp)$",Pattern.CASE_INSENSITIVE);
 private static final Pattern YEAR=Pattern.compile("\\b(?:19|20)\\d{2}\\b");
 private static String base(Document d){return d.location().isEmpty()?d.baseUri():d.location();}
 private static String host(String s){try{return new URL(s).getHost().toLowerCase(Locale.ROOT);}catch(Exception e){return "";}}
 private static String path(String s){try{return new URL(s).getPath();}catch(Exception e){return "";}}
 private static boolean site(String s){return host(s).equals("www.themoviedb.org")||host(s).equals("themoviedb.org");}
 private static String mediaId(String s){if(!site(s))return "";Matcher m=ID.matcher(path(s));return m.matches()?m.group(1)+"/"+m.group(2):"";}
 private static boolean posterUrl(String s){return (host(s).equals("media.themoviedb.org")||host(s).equals("image.tmdb.org"))&&POSTER_FILE.matcher(path(s)).matches()&&s.startsWith("https://");}
 private static String text(Element e){return e==null?"":e.text().trim();}
 private static String year(String s){Matcher m=YEAR.matcher(s==null?"":s);return m.find()?m.group():"";}
 public static String searchUrl(String title){try{return ROOT+"/search?query="+URLEncoder.encode(PosterSearch.cleanTitle(title),"UTF-8");}catch(Exception e){return ROOT+"/search";}}
 public static final class Match {
  public final String url,title,year,originalTitle,overview;public final List<PosterSearch.Candidate> posters;
  Match(String u,String t,String y,List<PosterSearch.Candidate> p){this(u,t,y,"",p);}
  Match(String u,String t,String y,String original,List<PosterSearch.Candidate> p){this(u,t,y,original,p,"");}
  Match(String u,String t,String y,String original,List<PosterSearch.Candidate> p,String overview){url=u;title=t;year=y;originalTitle=original;posters=p;this.overview=overview;}
 }
 private static int imageScore(String u){
  Matcher m=Pattern.compile("/(?:w|h)([0-9]+)(?:_|/)").matcher(path(u));
  return m.find()?Math.min(800,Integer.parseInt(m.group(1))):900;
 }
 private static void add(List<PosterSearch.Candidate> out,String raw,String base,String label,int score){
  String u=ArtworkSearch.resolve(base,raw);if(!posterUrl(u))return;
  PosterSearch.Candidate p=PosterSearch.verified(u,base,label+" primary TMDB poster",score+imageScore(u)/10);if(p!=null)out.add(p);
 }
 private static void image(List<PosterSearch.Candidate> out,Element img,String base,String title,int score){
  if(img==null)return;
  for(String a:new String[]{"srcset","data-srcset"})for(String item:img.attr(a).split(",")){String value=item.trim();if(!value.isEmpty())add(out,value.split("\\s+")[0],base,title,score);}
  for(String a:new String[]{"src","data-src","data-original"})add(out,img.attr(a),base,title,score);
 }
 /** A candidate search result must tie the title and the poster to the same
  * movie/TV ID. Duplicated result tabs are deduplicated by ID. */
 public static Match searchMatch(Document d,String title,String release){
  return choose(searchCandidates(d),title,release);
 }
 public static Match metadataMatch(Document d,String title,String release){
  String year=PosterSearch.releaseYear(title,release);Match best=null;
  for(Match m:searchCandidates(d)){
   if(!PosterSearch.metadataTitleEquals(title,m.title)&&!PosterSearch.metadataTitleEquals(title,m.originalTitle))continue;
   if(!year.isEmpty()&&!year.equals(m.year))continue;
   if(best!=null)return null;
   best=m;
  }
  return best;
 }
 public static List<Match> searchCandidates(Document d){
  String base=base(d);if(!site(base)||!path(base).startsWith("/search"))return Collections.emptyList();
  Map<String,Match> all=new LinkedHashMap<>();
  for(Element a:d.select("a[href]")){
   String u=a.absUrl("href"),id=mediaId(u);if(id.isEmpty())continue;
   Element name=a.selectFirst("h2");if(name==null&&a.parent()!=null&&a.parent().tagName().equals("h2"))name=a;
   if(name==null)continue;
   Element primary=name.selectFirst("span:not(.font-light)");String actual=primary==null?text(name):text(primary);
   String original=text(name.selectFirst("span.font-light")).replaceFirst("^\\(","").replaceFirst("\\)$","").trim();
   if(actual.isEmpty())continue;
   Element card=a.closest("[data-object-id], .card, .media-card");
   if(card==null)continue;
   String y=year(text(card.selectFirst(".release_date, .release-date, time")));
   List<PosterSearch.Candidate> posters=new ArrayList<>();
   for(Element posterLink:card.select("a[href]")){
    if(!id.equals(mediaId(posterLink.absUrl("href"))))continue;
    Element img=posterLink.selectFirst("img.poster, img[src], img[data-src]");
    if(img!=null&&(!img.hasAttr("alt")||img.attr("alt").isEmpty()||PosterSearch.catalogTitleEquals(actual,img.attr("alt"))))image(posters,img,base,actual,370);
   }
   String overview=MovieDetails.synopsis(text(card.selectFirst(".overview p, .overview, p")));
   Match prev=all.get(id);if(prev!=null){posters.addAll(prev.posters);if(y.isEmpty())y=prev.year;if(overview.isEmpty())overview=prev.overview;}
   all.put(id,new Match(u,actual,y,original,PosterSearch.rank(posters),overview));
  }
  return new ArrayList<>(all.values());
 }
 private static Match choose(Collection<Match> matches,String title,String release){
  String expected=PosterSearch.releaseYear(title,release);
  ArrayList<Match> exact=new ArrayList<>(),alias=new ArrayList<>();
  for(Match m:matches){
   if(PosterSearch.catalogTitleEquals(title,m.title)||PosterSearch.catalogTitleEquals(title,m.originalTitle))exact.add(m);
   else if(CoverSearch.movieAliasMatches(title,m.title))alias.add(m);
  }
  // A plain trailing year may be a search qualifier, but is never stripped
  // from an actual matching film title (Wonder Woman 1984, Blade Runner 2049).
  if(exact.isEmpty()){
   Matcher suffix=Pattern.compile("^(.*?)\\s+((?:19|20)\\d{2})$").matcher(PosterSearch.cleanTitle(title));
   if(suffix.matches()&&(expected.isEmpty()||expected.equals(suffix.group(2)))){
    for(Match m:matches)if(suffix.group(2).equals(m.year)&&(PosterSearch.catalogTitleEquals(suffix.group(1),m.title)||PosterSearch.catalogTitleEquals(suffix.group(1),m.originalTitle)))exact.add(m);
    if(!exact.isEmpty())expected=suffix.group(2);
   }
  }
  List<Match> eligible=exact.isEmpty()?alias:exact;
  if(!expected.isEmpty()){
   List<Match> same=new ArrayList<>();for(Match m:exact)if(expected.equals(m.year))same.add(m);
   if(same.size()==1)return same.get(0);
   if(same.size()>1)return null;
   for(Match m:alias)if(expected.equals(m.year))same.add(m);
   if(same.size()==1)return same.get(0);
   if(same.size()>1)return null;
   // A release may differ by one year across festival and regional dates.
   // Only accept if there is one exact-title catalog record, never a remake.
   if(exact.size()==1){Match m=exact.get(0);if(m.year.isEmpty()||Math.abs(Integer.parseInt(m.year)-Integer.parseInt(expected))==1)return m;}
   return null;
  }
  return eligible.size()==1?eligible.get(0):null;
 }
 /** A detail page must match the search result ID and title. Read the
  * designated poster, never the backdrop/other og:image or cast headshots. */
 public static List<PosterSearch.Candidate> detailPosters(Document d,Match match){
  String base=base(d);if(match==null||mediaId(base).isEmpty()||!mediaId(base).equals(mediaId(match.url)))return Collections.emptyList();
  Element meta=d.selectFirst("meta[property=og:title]");
  if(meta==null||!PosterSearch.catalogTitleEquals(match.title,meta.attr("content")))return Collections.emptyList();
  List<PosterSearch.Candidate> out=new ArrayList<>();
  for(Element img:d.select("img.poster"))if(PosterSearch.catalogTitleEquals(match.title,img.attr("alt")))image(out,img,base,match.title,410);
  // First OG image is the primary poster only on this site's confirmed
  // movie page; require it to share the image filename of a marked poster
  // if poster elements are present.
  Element og=d.selectFirst("meta[property=og:image]");
  if(og!=null&&!out.isEmpty()){
   String raw=og.attr("content"),filename=path(raw).replaceFirst("^.*/","");
   for(PosterSearch.Candidate c:new ArrayList<>(out))if(path(c.url).endsWith("/"+filename)){add(out,raw,base,match.title,405);break;}
  }
  return PosterSearch.rank(out);
 }
 /** Read only the matched record's designated overview and genre links. */
 public static MovieDetails detailMetadata(Document d,Match match){
  String base=base(d);if(match==null||mediaId(base).isEmpty()||!mediaId(base).equals(mediaId(match.url)))return new MovieDetails("","");
  Element meta=d.selectFirst("meta[property=og:title]");
  if(meta==null||!PosterSearch.catalogTitleEquals(match.title,meta.attr("content")))return new MovieDetails("","");
  String overview=MovieDetails.synopsis(text(d.selectFirst(".overview")));
  if(overview.isEmpty())overview=match.overview;
  LinkedHashSet<String> genres=new LinkedHashSet<>();
  for(Element g:d.select(".genres a[href^=/genre/]"))if(!text(g).isEmpty())genres.add(text(g));
  String rating=text(d.selectFirst(".facts .certification, .certification"));
  String runtime=text(d.selectFirst(".facts .runtime, .runtime"));
  String release=text(d.selectFirst(".facts .release, .release"));
  if(MovieDetails.releaseDate(release).isEmpty())release=match.year;
  return new MovieDetails(overview,String.join(", ",genres),rating,runtime,release);
 }
 /** Direct shared TMDB link: establish title/year on the actual page. */
 public static Match directMetadataMatch(Document d,String title,String release){
  String base=base(d);if(mediaId(base).isEmpty())return null;
  Element meta=d.selectFirst("meta[property=og:title]");String actual=meta==null?"":meta.attr("content");
  if(!PosterSearch.metadataTitleEquals(title,actual))return null;
  String y=year(text(d.selectFirst(".tag.release_date, .release_date, .release")));
  String expected=PosterSearch.releaseYear(title,release);if(!expected.isEmpty()&&!expected.equals(y))return null;
  return new Match(base,actual,y,Collections.emptyList());
 }
 public static Match directMatch(Document d,String title,String release){
  String base=base(d);if(mediaId(base).isEmpty())return null;
  Element meta=d.selectFirst("meta[property=og:title]");String actual=meta==null?"":meta.attr("content");
  if(!PosterSearch.catalogTitleEquals(title,actual)&&!CoverSearch.movieAliasMatches(title,actual))return null;
  String y=year(text(d.selectFirst(".tag.release_date, .release_date, .release")));
  String expected=PosterSearch.releaseYear(title,release);if(!expected.isEmpty()&&!expected.equals(y))return null;
  return new Match(base,actual,y,Collections.emptyList());
 }
}
