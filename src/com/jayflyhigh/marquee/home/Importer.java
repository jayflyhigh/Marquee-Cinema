package com.jayflyhigh.marquee.home;

import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;

public class Importer {
 private final Context context;

 public Importer(Context c){context=c.getApplicationContext();}
 static final String UA="Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";
 static final String[] GENRES=("Action|Adventure|Animation|Anime|Anthology|Art House|Biography|Black Comedy|Buddy|Children|Christmas|Classic|Comedy|Coming of Age|Concert|Costume Drama|Courtroom|Crime|Cult|Cyberpunk|Dance|Dark Comedy|Disaster|Documentary|Drama|Dystopian|Epic|Experimental|Family|Fantasy|Faith-Based|Film Noir|Found Footage|Gangster|Gothic|Historical|Historical Fiction|History|Holiday|Horror|Independent|Legal|LGBTQ+|Martial Arts|Medical|Military|Mockumentary|Monster|Music|Musical|Mystery|Nature|Neo-Noir|Noir|Paranormal|Period Drama|Political|Post-Apocalyptic|Psychological|Psychological Horror|Psychological Thriller|Road Movie|Romance|Romantic Comedy|Romantic Drama|Satire|Science Fiction|Short Film|Silent Film|Slasher|Space|Sport|Spy|Steampunk|Stop Motion|Superhero|Supernatural|Survival|Suspense|Teen|Thriller|Time Travel|Tragedy|True Crime|Vampire|War|Western|Zombie").split("\\|");
 public static String findUrl(String text){return ShareImport.url(text);}
 public static String queryTitle(String link,String shared){return ShareImport.title(link,shared);}
 private static String sharedYear(String link,String shared){return ShareImport.year(link,shared);}
 private static String norm(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");}
 private static boolean matches(String q,String t){if(q.isEmpty()||t.isEmpty())return false;if(PosterSearch.exactMovieTitle(q,t))return true;String a=norm(q.replaceFirst("(?i)\\s+(?:movie|film)\\s+(?:19|20)\\d{2}$","").replaceFirst("\\s*\\(?(?:19|20)\\d{2}\\)?$","")),b=norm(t.replaceFirst("(?i)\\s*\\(.*?\\)$",""));return !a.isEmpty()&&!b.isEmpty()&&(a.equals(b)||(a.length()>=5&&b.equals(a+"film"))||(a.length()>=5&&a.equals(b+"movie")));}
 private static boolean goodUrl(String s){return NetworkSafety.syntax(s);}
 private static Document get(String url)throws IOException{return safeDocument(url,UA,3500000);}
 private static final Map<String,CachedDocument> DOCUMENT_CACHE=new LinkedHashMap<String,CachedDocument>(8,.75f,true){
  @Override protected boolean removeEldestEntry(Map.Entry<String,CachedDocument> eldest){return size()>6;}
 };
 private static final class CachedDocument{
  final Document document;final long expires;
  CachedDocument(Document document){this.document=document;expires=System.currentTimeMillis()+180000;}
 }
 private static Document safeDocument(String url,String ua,int limit)throws IOException{
  return safeDocument(url,ua,limit,null);
 }
 private static Document safeDocument(String url,String ua,int limit,Movie shared)throws IOException{
  String key=ua+"|"+url; synchronized(DOCUMENT_CACHE){CachedDocument entry=DOCUMENT_CACHE.get(key);if(entry!=null&&entry.expires>System.currentTimeMillis())return entry.document.clone();}
  for(int redirects=0;redirects<6;redirects++){
   if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
   if(shared!=null&&!ShareImport.searchQuery(url).isEmpty()){
    shared.searchOrigin=true;
    String name=ShareImport.fallback(url,"");
    if(!name.isEmpty()&&shared.title.isEmpty())shared.title=name;
    if(shared.release.isEmpty())shared.release=ShareImport.year(url,"");
   }
   NetworkSafety.check(url);
   org.jsoup.Connection.Response response=Jsoup.connect(url).userAgent(ua).header("Accept-Language","en-US,en;q=0.9").timeout(6500).maxBodySize(limit).followRedirects(false).ignoreHttpErrors(true).execute();
   if(response.statusCode()>=300&&response.statusCode()<400){String next=response.header("Location");if(next==null)throw new IOException("Missing redirect");url=new URL(new URL(url),next).toString();continue;}
   if(response.statusCode()<200||response.statusCode()>=300)throw new IOException("HTTP "+response.statusCode());
   byte[] bytes=response.bodyAsBytes();if(bytes.length>=limit)throw new IOException("Page exceeds size limit");
   Document document=response.parse();if(bytes.length<=750000){synchronized(DOCUMENT_CACHE){DOCUMENT_CACHE.put(key,new CachedDocument(document.clone()));}}return document;
  }throw new IOException("Too many redirects");
 }
 private static String meta(Document d,String key){Element e=d.selectFirst("meta[property='"+key+"'],meta[name='"+key+"'],meta[itemprop='"+key+"']");return e==null?"":e.attr("content").trim();}
 private static String choose(String a,String b){return a==null||a.trim().isEmpty()?b:a;}
 private static String text(Element e){return e==null?"":e.text().trim();}
 private static String str(JSONObject j,String k){Object o=j.opt(k);if(o instanceof JSONArray){JSONArray a=(JSONArray)o;ArrayList<String> vs=new ArrayList<>();for(int i=0;i<a.length();i++){String s=a.optString(i);if(!s.isEmpty())vs.add(s);}return String.join(", ",vs);}return o instanceof String?((String)o).trim():"";}
 private static void walk(Object x,List<JSONObject> out){if(x instanceof JSONArray){JSONArray a=(JSONArray)x;for(int i=0;i<a.length();i++)walk(a.opt(i),out);}else if(x instanceof JSONObject){JSONObject j=(JSONObject)x;String type=str(j,"@type");if(type.toLowerCase(Locale.ROOT).matches(".*(movie|tvseries|tvepisode|tvseason).*"))out.add(j);walk(j.opt("@graph"),out);walk(j.opt("mainEntity"),out);}}
 private static String imageValue(JSONObject j){Object i=j.opt("image");if(i instanceof JSONObject)return choose(str((JSONObject)i,"url"),str((JSONObject)i,"contentUrl"));if(i instanceof JSONArray){Object a=((JSONArray)i).opt(0);return a instanceof JSONObject?choose(str((JSONObject)a,"url"),str((JSONObject)a,"contentUrl")):a instanceof String?(String)a:"";}return i instanceof String?(String)i:"";}
 private static String imageSrc(Element img){for(String attr:new String[]{"data-iurl","data-ou","data-original","data-lazy-src","data-src","src"}){String raw=img.attr(attr);if(raw.isEmpty())continue;String u=ArtworkSearch.resolve(img.baseUri(),raw);if(ArtworkSearch.isImageUrl(u))return u;}return "";}
 private static class URLs{String poster="",imdb="";LinkedHashSet<String> posters=new LinkedHashSet<>();List<PosterSearch.Candidate> verifiedPosters=new ArrayList<>();List<CoverSearch.Candidate> verifiedStills=new ArrayList<>();}
 private static void posterCandidate(URLs imgs,String url){if(url!=null&&!url.isEmpty()){imgs.poster=choose(imgs.poster,url);imgs.posters.add(url);}}
 public static MovieDetails detailsOf(Movie m){return new MovieDetails(m.description,m.genre,m.rating,m.duration,m.release);}
 public static boolean fillDetails(Movie m,MovieDetails result){
  boolean changed=false;
  if(!MovieDetails.hasDescription(m.description)&&MovieDetails.hasDescription(result.description)){m.description=result.description;changed=true;}
  if(MovieDetails.cleanGenre(m.genre).isEmpty()&&!result.genre.isEmpty()){m.genre=result.genre;changed=true;}
  if((MovieDetails.missingValue(m.rating)||m.rating.matches("(?i)\\d+(?:\\.\\d+)?\\s*(?:/10|/100|%)"))&&!result.rating.isEmpty()){m.rating=result.rating;changed=true;}
  if((MovieDetails.missingValue(m.duration)||MovieDetails.runtime(m.duration).isEmpty())&&!result.duration.isEmpty()){m.duration=result.duration;changed=true;}
  String date=MovieDetails.betterRelease(m.release,result.release);
  if(!date.isEmpty()&&!date.equals(MovieDetails.releaseDate(m.release))){m.release=date;changed=true;}
  return changed;
 }
 private boolean structured(Document d,Movie m,URLs imgs,boolean verify){
  List<JSONObject> nodes=new ArrayList<>();for(Element e:d.select("script[type=application/ld+json]"))try{walk(new JSONTokener(e.data()).nextValue(),nodes);}catch(Exception ignored){}
  String site=MovieTitle.siteName(d);
  // A browser share caption may contain the website's name, or an SEO
  // headline. Prefer the actual Movie/TVSeries schema, and do not pick
  // one of multiple unrelated titles just because the page lists them.
  List<JSONObject> matching=new ArrayList<>();
  for(JSONObject j:nodes){String name=MovieTitle.clean(str(j,"name"),d.location(),site);if(!name.isEmpty()&&!m.title.isEmpty()&&(matches(m.title,name)||CoverSearch.movieAliasMatches(m.title,name)))matching.add(j);}
  List<JSONObject> candidates=!matching.isEmpty()?matching:(!verify&&nodes.size()==1||m.title.isEmpty()&&nodes.size()==1?nodes:Collections.emptyList());
  for(JSONObject j:candidates){String name=MovieTitle.clean(str(j,"name"),d.location(),site);if(name.isEmpty())continue;
   String originalTitle=m.title,originalRelease=m.release;String actualDate=str(j,"datePublished");
   if(verify&&!PosterSearch.matchingYear(originalTitle,originalRelease,actualDate))continue;
   if(actualDate.isEmpty())actualDate=MovieTitle.year(str(j,"name"),d.location(),site);
   String host="";try{host=new URL(d.location()).getHost();}catch(Exception ignored){}
   if(!host.contains("google.")&&!host.endsWith("wikipedia.org")&&
      (CoverSearch.movieAliasMatches(originalTitle,name)||(!verify&&originalTitle.isEmpty()))&&PosterSearch.matchingYear(originalTitle,originalRelease,actualDate)){
    PosterSearch.Candidate official=PosterSearch.verified(imageValue(j),d.location(),name+" primary movie artwork",155);if(official!=null)imgs.verifiedPosters.add(official);
   }
   m.title=name;
   fillDetails(m,new MovieDetails(str(j,"description"),str(j,"genre"),str(j,"contentRating"),str(j,"duration"),actualDate));

   posterCandidate(imgs,imageValue(j));String og=meta(d,"og:image");if(!og.isEmpty())posterCandidate(imgs,og);
   imgs.verifiedStills.addAll(CoverSearch.pageCandidates(d,m.title,m.release));return true;
  }
  return false;
 }
 private static String labeled(Document d,String name){for(Element e:d.select("[data-attrid]")){String a=e.attr("data-attrid").toLowerCase(Locale.ROOT);if(!a.matches(".*(?::|/|_)(?:"+name+")$")&&!a.equals(name))continue;String s=e.text().replaceFirst("(?i)^(?:"+name+")\\s*:?\\s*","").trim();if(s.length()>0&&s.length()<250)return s;}return "";}
 private boolean google(Document d,Movie m,URLs imgs){
  boolean verified=structured(d,m,imgs,true);
  String detected=GoogleMetadata.title(d,m.title,m.release);
  MovieDetails panel=GoogleMetadata.parse(d,m.title,m.release);
  if(!detected.isEmpty()&&(!panel.empty()||!ShareImport.selectedTitle(d,m.release).isEmpty())){
   m.title=detected;verified=true;
  }
  fillDetails(m,panel);
  return verified;
 }
 static String linkTo(Document d,String host,String pattern){for(Element a:d.select("a[href]")){String s=a.absUrl("href");try{Uri u=Uri.parse(s);if(u.getPath()!=null&&u.getPath().equals("/url")){String q=u.getQueryParameter("q");if(q==null)q=u.getQueryParameter("url");if(q!=null)s=q;}URL v=new URL(s);if((v.getHost().equals(host)||v.getHost().endsWith("."+host))&&v.getPath().matches(pattern)&&goodUrl(s))return s.split("#")[0].split("\\?")[0];}catch(Exception ignored){}}return "";}
 private void wiki(Document d,Movie m,URLs imgs,boolean direct){
  Element inf=d.selectFirst("table.infobox");if(inf==null)return;String title=text(inf.selectFirst("th.infobox-above, caption"));if(title.isEmpty())title=text(d.selectFirst("h1"));String plain=MovieTitle.clean(title,d.location(),MovieTitle.siteName(d));if(!direct&&!matches(m.title,plain)&&!(CoverSearch.movieAliasMatches(m.title,plain)&&inf.text().toLowerCase(Locale.ROOT).contains("directed by")))return;
  String wikiRelease="";for(Element row:inf.select("tr"))if(text(row.selectFirst("th")).toLowerCase(Locale.ROOT).contains("release date")){wikiRelease=text(row.selectFirst("td")).replaceAll("\\[\\d+\\]","");break;}
  if(!direct&&(!inf.text().toLowerCase(Locale.ROOT).contains("directed by")||!PosterSearch.matchingYear(m.title,m.release,wikiRelease)))return;
  String intro="";for(Element p:d.select(".mw-parser-output > p, section > p")){String s=p.text().replaceAll("\\[\\d+\\]","").trim();if(s.length()>75&&s.toLowerCase(Locale.ROOT).contains("film")){intro=s;break;}}
  imgs.verifiedPosters.addAll(PosterSearch.wikipediaCandidates(d,m.title.isEmpty()||CoverSearch.movieAliasMatches(m.title,plain)?plain:m.title,m.release));
  m.title=choose(plain,m.title);if(!intro.isEmpty()&&!MovieDetails.hasDescription(m.description)){String[] sentences=intro.split("(?<=\\.)\\s+");m.description=sentences[0]+(sentences.length>1?" "+sentences[1]:"");}
  for(Element tr:inf.select("tr")){String k=text(tr.selectFirst("th")).toLowerCase(Locale.ROOT);String v=text(tr.selectFirst("td")).replaceAll("\\[\\d+\\]","");if(k.contains("running time"))m.duration=choose(m.duration,v);if(k.contains("release date")){String actual=MovieDetails.betterRelease(m.release,v);if(!actual.isEmpty())m.release=actual;}if(k.equals("genre"))m.genre=choose(m.genre,v);}
  if(m.genre.isEmpty()){Matcher phrase=Pattern.compile("(?i)([^.;]{0,110})\\bfilm\\b").matcher(intro);if(phrase.find()){String p=phrase.group(1).toLowerCase(Locale.ROOT);LinkedHashSet<String> gs=new LinkedHashSet<>();for(String g:GENRES)if(Pattern.compile("(?i)\\b"+Pattern.quote(g)+"\\b").matcher(p).find())gs.add(g);if(p.contains("sci-fi")||p.contains("science-fiction"))gs.add("Science Fiction");m.genre=String.join(", ",gs);}}
  Element img=inf.selectFirst(".infobox-image img, td.infobox-image img, td img");if(img!=null){posterCandidate(imgs,imageSrc(img));posterCandidate(imgs,ArtworkSearch.resolve(d.location(),img.attr("src")));}posterCandidate(imgs,meta(d,"og:image"));imgs.imdb=choose(imgs.imdb,linkTo(d,"imdb.com","/title/tt[0-9]+/?"));
  imgs.verifiedStills.addAll(CoverSearch.pageCandidates(d,m.title,m.release));
 }
 private ShareImport.Film findFilm(String hint,String release)throws Exception{
  String query=ShareImport.catalogQuery(hint).trim();
  if(query.isEmpty()||query.length()>120||Thread.currentThread().isInterrupted())return null;
  String url="https://v3.sg.media-imdb.com/suggestion/x/"+URLEncoder.encode(query,"UTF-8").replace("+","%20")+".json";
  byte[] data=NetworkSafety.download(url,UA,"application/json",350000,3000);
  JSONArray entries=new JSONObject(new String(data,"UTF-8")).optJSONArray("d");
  if(entries==null)return null;
  List<ShareImport.Film> choices=new ArrayList<>();
  Set<String> ids=new HashSet<>();
  for(int i=0;i<entries.length()&&choices.size()<20;i++){
   JSONObject entry=entries.optJSONObject(i);if(entry==null)continue;
   String id=entry.optString("id"),title=entry.optString("l").trim(),year=entry.optString("y");
   String type=entry.optString("qid",entry.optString("q"));
   if(!id.matches("tt\\d+")||!year.matches("(?:18|19|20)\\d{2}")||title.isEmpty()||title.length()>180)continue;
   if(!type.matches("(?i)movie|feature|tvMovie|tv movie|tvSeries|tv series|tvMiniSeries|tv mini series|short"))continue;
   if(ids.add(id))choices.add(new ShareImport.Film(title,year,id));
  }
  return ShareImport.matchFilm(choices,hint,release);
 }
 static Movie fromFilm(ShareImport.Film film,String raw){
  Movie m=sharedDraft(raw);m.title=film.title;m.release=film.year;
  m.imdbUrl="https://www.imdb.com/title/"+film.id+"/";return m;
 }
 static Movie sharedDraft(String raw){
  String link=findUrl(raw);
  Movie draft=new Movie();
  draft.id=UUID.randomUUID().toString();
  draft.link=goodUrl(link)?link:"";
  draft.searchOrigin=ShareImport.needsCatalog(link,raw);
  draft.title=draft.searchOrigin?"":ShareImport.fallback(link,raw);
  draft.release=sharedYear(link,raw);
  return draft;
 }
 public Movie run(String raw){
  String link=findUrl(raw);Movie m=sharedDraft(raw);
  if(m.searchOrigin)m.title=ShareImport.fallback(link,raw);
  URLs imgs=new URLs();Document d=null;String resolved=link;
  boolean verified=false;String target=ShareImport.target(link);if(!target.isEmpty())try{d=safeDocument(target,UA,3500000,m);resolved=d.location();String query=queryTitle(resolved,raw);if(m.title.isEmpty()&&!query.isEmpty()&&MovieTitle.searchLink(resolved))m.title=ShareImport.fallback(resolved,raw);if(m.release.isEmpty())m.release=sharedYear(resolved,raw);String host=MovieTitle.host(resolved);
   if(host.endsWith("wikipedia.org")){wiki(d,m,imgs,true);verified=d.selectFirst("table.infobox")!=null&&!m.title.isEmpty()&&d.select("table.infobox").text().contains("Directed by");}
   else if(MovieTitle.searchLink(resolved)){
    m.searchOrigin=true;
    String entity=ShareImport.selectedTitle(d,m.release);
    String original=m.title;
    if(!entity.isEmpty()){m.title=entity;verified=true;}
    verified=google(d,m,imgs)||verified;
    if(verified&&!ShareImport.compatibleRelease(original,m.title,m.release)){
     m=sharedDraft(raw);m.searchOrigin=true;m.title=original;verified=false;imgs=new URLs();
    }
    if(!verified){
     String[] linked=ShareImport.filmResult(d,original,m.release);
     if(linked!=null)return fromFilm(new ShareImport.Film(linked[0],linked[1],linked[2]),raw);
    }
   }
   else{
    // Use film-specific page identity instead of the browser share headline.
    String pageTitle=MovieTitle.documentTitle(d),site=MovieTitle.siteName(d);
    if(!pageTitle.isEmpty()&&(host.endsWith("rottentomatoes.com")||!ScreeningIdentity.mediaId(resolved).isEmpty()||!d.select("meta[property=og:type][content^=video]").isEmpty()||m.title.isEmpty()))m.title=pageTitle;
    m.release=choose(m.release,MovieTitle.documentYear(d));
    verified=structured(d,m,imgs,false);
    if(!verified&&!pageTitle.isEmpty()&&d.selectFirst("meta[property=og:type][content=video.movie],meta[property=og:type][content=video.tv_show]")!=null)verified=true;
    if(host.equals("rottentomatoes.com")||host.endsWith(".rottentomatoes.com")){
     MovieDetails detail=MovieDetails.rottenTomatoes(d,m.title,resolved);
     if(MovieDetails.hasDescription(detail.description))m.description=detail.description;
     if(!detail.genre.isEmpty())m.genre=detail.genre;
     fillDetails(m,detail);verified|=!detail.empty();
    }else if(host.equals("themoviedb.org")||host.endsWith(".themoviedb.org")){
     MovieDetails detail=TmdbPosters.detailMetadata(d,TmdbPosters.directMatch(d,m.title,m.release));
     if(MovieDetails.hasDescription(detail.description))m.description=detail.description;
     if(!detail.genre.isEmpty())m.genre=detail.genre;
     fillDetails(m,detail);verified|=!detail.empty();
    }
    if(host.equals("imdb.com")||host.endsWith(".imdb.com"))imgs.imdb=resolved.split("\\?")[0];
   }
  }catch(Exception ignored){}
  String fallback=ShareImport.fallback(resolved,raw);
  if(fallback.isEmpty())fallback=ShareImport.fallback(link,raw);
  if(fallback.isEmpty()&&!m.title.isEmpty())fallback=ShareImport.fallback("",m.title);
  if(!verified)m.title=MovieTitle.clean(m.title,resolved,d==null?"":MovieTitle.siteName(d));
  if(m.searchOrigin&&!verified&&!m.title.isEmpty())try{
   ShareImport.Film film=findFilm(m.title,m.release);
   if(film!=null)return fromFilm(film,raw);
  }catch(Exception ignored){}
  // Search terms are hints only. Resolve a catalog name before starting artwork or saving.
  if(!m.title.isEmpty()&&!Thread.currentThread().isInterrupted()&&!verified)try{
   String hint=verified?m.title:ShareImport.lookupTitle(m.title);
   Document search=get(GoogleMetadata.searchUrl(hint,m.release));
   String original=m.title;
   if(!verified)m.title=hint;
   verified=google(search,m,imgs)||verified;
   if(verified&&!ShareImport.compatibleRelease(original,m.title,m.release)){
    m=sharedDraft(raw);m.searchOrigin=true;verified=false;imgs=new URLs();
   }
   if(!verified){
    m.title=original;
    String[] film=ShareImport.filmResult(search,original,m.release);
    if(film!=null){
     m.title=film[0];m.release=film[1];imgs.imdb="https://www.imdb.com/title/"+film[2]+"/";verified=true;
    }
   }
  }catch(Exception ignored){}
  if(!verified&&!m.title.isEmpty()&&!Thread.currentThread().isInterrupted())try{
   String hint=ShareImport.lookupTitle(m.title);
   Document catalog=get(TmdbPosters.searchUrl(ShareImport.catalogQuery(m.title)));
   TmdbPosters.Match match=TmdbPosters.searchMatch(catalog,m.title,m.release);
   if(match==null)match=TmdbPosters.searchMatch(catalog,hint,m.release);
   if(match!=null&&ShareImport.compatibleRelease(m.title,match.title,match.year)
      &&(m.release.isEmpty()||match.year.isEmpty()||PosterSearch.releaseYear("",m.release).equals(match.year))){
    m.title=match.title;m.release=choose(match.year,m.release);verified=true;
    if(MovieDetails.hasDescription(match.overview))m.description=match.overview;
   }
  }catch(Exception ignored){}
  // A browser query may seed lookups but cannot become a saved movie.
  if(!verified)m.title=m.searchOrigin?"":fallback;
  m.imdbUrl=imgs.imdb;
  // Metadata recovery takes place in the same background lookup for every
  // share origin. The initial page provides identity and any reliable data
  // it already has, not a different import policy.
  // Every imported URL, including Google, IMDb and other movie sites,
  // enters exactly the same independent official-poster and movie-still
  // search pipeline after the draft opens. Never preselect a site's
  // social thumbnail as the final poster or cover.
  m.title=m.title.trim();
  m.duration=MovieFormat.duration(m.duration);m.release=MovieFormat.release(m.release);
  return m;
 }
 public static final class PosterResult {
  public final String path;public final int tier;
  public PosterResult(String path,int tier){this.path=path;this.tier=tier;}
 }
 private static final PosterResult NO_POSTER=new PosterResult("",0);
 private PosterResult downloadPosters(List<PosterSearch.Candidate> candidates,String file,int tier,long deadline,int max,boolean wideFallback){
  int tries=0;for(PosterSearch.Candidate c:PosterSearch.rank(candidates)){
   if(c.tier!=tier||Thread.currentThread().isInterrupted())continue;if(System.currentTimeMillis()>deadline||tries++>=max)break;
   String f=wideFallback?savePosterFallback(c.url,c.referer,file):saveAutoImage(c.url,c.referer,file,ArtworkSearch.Kind.POSTER);
   if(!f.isEmpty())return new PosterResult(f,c.tier);
  }return NO_POSTER;
 }
 private List<PosterSearch.Candidate> publicPosterResults(String page,String title,String release){
  try{String desktop="Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
   Document doc=safeDocument(page,desktop,4500000);return PosterSearch.broadCandidates(doc,title,release);
  }catch(Exception e){return Collections.emptyList();}
 }
 /** Prefer exact film-page primary artwork; only after checking both image
  * search providers consider a title-related fallback image. */
 public PosterResult findPoster(String title,String release,String id,String sharedLink){
  if(Thread.currentThread().isInterrupted()||title==null||title.trim().isEmpty())return NO_POSTER;
  String name=id+"_poster_v20_"+UUID.randomUUID();
  long primaryDeadline=System.currentTimeMillis()+54000L;
  // TMDB public HTML cards include title, year, stable movie/TV ID and
  // actual published poster URLs. Check this fast independent source first.
  try{
   long tmDeadline=shortDeadline(primaryDeadline,19000L);
   if(sharedLink!=null&&sharedLink.contains("themoviedb.org/")&&goodUrl(sharedLink))try{
    Document direct=publicImageResults(sharedLink);TmdbPosters.Match match=TmdbPosters.directMatch(direct,title,release);
    PosterResult directResult=downloadPosters(TmdbPosters.detailPosters(direct,match),name,PosterSearch.VERIFIED,tmDeadline,3,false);
    if(!directResult.path.isEmpty())return directResult;
   }catch(Exception ignored){}
   Document results=publicImageResults(TmdbPosters.searchUrl(title));
   TmdbPosters.Match match=TmdbPosters.searchMatch(results,title,release);
   // A bare final year may be a user-entered date qualifier. Search the
   // shorter form only if the full query found no unambiguous catalog entry;
   // searchMatch still checks the original title and the candidate's year.
   String shorter=PosterSearch.cleanTitle(title).replaceFirst("\\s+(?:19|20)\\d{2}$","");
   if(match==null&&!shorter.equals(PosterSearch.cleanTitle(title))&&System.currentTimeMillis()<tmDeadline-6500L)
    match=TmdbPosters.searchMatch(publicImageResults(TmdbPosters.searchUrl(shorter)),title,release);
   if(match!=null){
    if(System.currentTimeMillis()<tmDeadline-7000L)try{
     PosterResult detail=downloadPosters(TmdbPosters.detailPosters(publicImageResults(match.url),match),name,PosterSearch.VERIFIED,shortDeadline(tmDeadline,8500L),2,false);
     if(!detail.path.isEmpty())return detail;
    }catch(Exception ignored){}
    // Direct search-card 2x thumbnails remain valid even if the detail
    // page is unavailable. They are tied to the confirmed catalog ID.
    PosterResult thumb=downloadPosters(match.posters,name,PosterSearch.VERIFIED,tmDeadline,3,false);
    if(!thumb.path.isEmpty())return thumb;
   }
  }catch(Exception ignored){}
  // The two movie catalogs are preferred to arbitrary search thumbnails.
  // A matching Rotten Tomatoes search result already contains a primary
  // poster URL; its film page and photos page offer full-size alternatives.
  if(System.currentTimeMillis()<primaryDeadline-6000L)try{
   long rtDeadline=shortDeadline(primaryDeadline,14000L);
   Document search=publicImageResults(FilmGallery.rtSearchUrl(title));
   List<String> matched=FilmGallery.rtLinks(search,title,release);
   PosterResult result=downloadPosters(FilmGallery.rtSearchPosters(search,title,release),name,PosterSearch.VERIFIED,rtDeadline,2,false);
   if(!result.path.isEmpty())return result;
   for(String gallery:matched){
    if(System.currentTimeMillis()>rtDeadline)break;
    String detail=gallery.replaceFirst("/pictures$","");
    try{
     result=downloadPosters(FilmGallery.rtPagePosters(publicImageResults(detail),title,gallery),name,PosterSearch.VERIFIED,rtDeadline,2,false);
     if(!result.path.isEmpty())return result;
    }catch(Exception ignored){}
    if(System.currentTimeMillis()>rtDeadline)break;
    result=downloadPosters(FilmGallery.rtPagePosters(publicImageResults(gallery),title,gallery),name,PosterSearch.VERIFIED,rtDeadline,2,false);
    if(!result.path.isEmpty())return result;
   }
  }catch(Exception ignored){}
  if(System.currentTimeMillis()<primaryDeadline-6000L)try{
   long faDeadline=shortDeadline(primaryDeadline,12000L);
   Document search=publicImageResults(FilmGallery.searchUrl(title));
   for(String gallery:FilmGallery.filmAffinityLinks(search,title,release)){
    if(System.currentTimeMillis()>faDeadline)break;
    PosterResult result=downloadPosters(FilmGallery.filmAffinityPosters(publicImageResults(gallery),title,release),name,PosterSearch.VERIFIED,faDeadline,3,false);
    if(!result.path.isEmpty())return result;
   }
  }catch(Exception ignored){}
  String year=PosterSearch.releaseYear(title,release),clean=PosterSearch.cleanTitle(title);
  LinkedHashSet<String> wikiPages=new LinkedHashSet<>();
  if(sharedLink!=null&&sharedLink.contains("wikipedia.org/wiki/")&&goodUrl(sharedLink))wikiPages.add(sharedLink);
  try{String slug=URLEncoder.encode(clean.replace(' ','_'),"UTF-8").replace("+","%20");
   if(!year.isEmpty())wikiPages.add("https://en.wikipedia.org/wiki/"+slug+"_("+year+"_film)");
   wikiPages.add("https://en.wikipedia.org/wiki/"+slug+"_(film)");wikiPages.add("https://en.wikipedia.org/wiki/"+slug);
  }catch(Exception ignored){}
  if(sharedLink!=null&&!MovieTitle.searchLink(sharedLink)&&goodUrl(sharedLink)&&System.currentTimeMillis()<primaryDeadline-2500L)try{
   Movie probe=new Movie();probe.title=title;probe.release=release;URLs imgs=new URLs();structured(get(sharedLink),probe,imgs,true);PosterResult result=downloadPosters(imgs.verifiedPosters,name,PosterSearch.VERIFIED,primaryDeadline,3,false);if(!result.path.isEmpty())return result;
  }catch(Exception ignored){}
  for(String page:wikiPages){
   if(Thread.currentThread().isInterrupted()||System.currentTimeMillis()>primaryDeadline)break;
   try{Document d=get(page);List<PosterSearch.Candidate> found=PosterSearch.wikipediaCandidates(d,title,release);
    PosterResult result=downloadPosters(found,name,PosterSearch.VERIFIED,primaryDeadline,3,false);if(!result.path.isEmpty())return result;
   }catch(Exception ignored){}
  }
  // Give image search its own budget even if catalog lookups timed out.
  // Try a simpler unquoted query (and then omit the year) before giving up.
  // Search results still need independent movie-title evidence.
  long searchDeadline=System.currentTimeMillis()+32000L;
  ArrayList<PosterSearch.Candidate> images=new ArrayList<>();
  String official=PosterSearch.officialQuery(title,release);
  for(boolean bing:new boolean[]{true,false})if(System.currentTimeMillis()<searchDeadline-8000&&!Thread.currentThread().isInterrupted())images.addAll(publicPosterResults(PosterSearch.searchUrl(bing,official),title,release));
  PosterResult officialResult=downloadPosters(images,name,PosterSearch.LIKELY_OFFICIAL,shortDeadline(searchDeadline,9000L),4,false);if(!officialResult.path.isEmpty())return officialResult;
  for(boolean includeYear:new boolean[]{true,false}){
   if(Thread.currentThread().isInterrupted()||System.currentTimeMillis()>searchDeadline-5000L)break;
   if(!includeYear&&PosterSearch.releaseYear(title,release).isEmpty())break;
   String broad=PosterSearch.broadQuery(title,release,includeYear);
   images.addAll(publicPosterResults(PosterSearch.searchUrl(true,broad),title,release));
   PosterResult result=downloadPosters(images,name,PosterSearch.LIKELY_OFFICIAL,shortDeadline(searchDeadline,5500L),3,false);if(!result.path.isEmpty())return result;
  }
  PosterResult fallback=downloadPosters(images,name,PosterSearch.FALLBACK,System.currentTimeMillis()+12000L,7,false);if(!fallback.path.isEmpty())return fallback;
  // A genuinely title-related landscape image is better than no artwork,
  // but never prefer it over an available poster-shaped candidate.
  return downloadPosters(images,name,PosterSearch.FALLBACK,System.currentTimeMillis()+6000L,3,true);
 }
 public PosterResult tryRenderedPosters(List<PosterSearch.Candidate> candidates,String id,long deadline){
  String name=id+"_poster_rendered_"+UUID.randomUUID();
  for(int tier:new int[]{PosterSearch.VERIFIED,PosterSearch.LIKELY_OFFICIAL,PosterSearch.FALLBACK}){
   PosterResult result=downloadPosters(candidates,name,tier,deadline,5,false);if(!result.path.isEmpty())return result;
  }
  return downloadPosters(candidates,name,PosterSearch.FALLBACK,deadline,2,true);
 }
 private String savePosterFallback(String url,String referer,String name){
  try{byte[] data=downloadImage(url,referer);BitmapFactory.Options b=new BitmapFactory.Options();b.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,b);if(!PosterSearch.fallbackDimensions(b.outWidth,b.outHeight,true))return "";return saveBitmap(data,name,false);}catch(Exception e){return "";}
 }
 public static final class CoverResult {
  public final String path,source;public final boolean verified;
  public CoverResult(String path,String source){this(path,source,true);}
  public CoverResult(String path,String source,boolean verified){this.path=path;this.source=source;this.verified=verified;}
 }
 private static final CoverResult NO_COVER=new CoverResult("","");
 private CoverResult tryStills(List<CoverSearch.Candidate> candidates,String file,long deadline,int max){
  int tries=0;for(CoverSearch.Candidate c:CoverSearch.rank(candidates)){
   if(Thread.currentThread().isInterrupted()||System.currentTimeMillis()>deadline||tries++>=max)break;
   String f=saveAutoImage(c.url,c.referer,file,ArtworkSearch.Kind.COVER);
   if(!f.isEmpty())return new CoverResult(f,c.source);
  }return NO_COVER;
 }
 /** Every share source gets this same title/year-based enrichment. The
  * initial shared page can seed fields, but cannot exclude missing ratings,
  * runtimes or release dates from the standard public-page lookup. */
 public MovieDetails findMetadata(String title,String release,String sharedLink,String knownImdb,MovieDetails existing){
  MovieDetails found=existing;String imdb=knownImdb==null?"":knownImdb,wiki="";
  if(title==null||title.trim().isEmpty()||!found.needsMore())return found;
  final long deadline=System.currentTimeMillis()+58000L;
  // Always perform the ordinary Google movie search, not a site-specific
  // page search. The panel parser binds metadata to the identified movie.
  try{
   Document search=get(GoogleMetadata.searchUrl(title,release));
   Movie probe=new Movie();probe.title=title;probe.release=release;
   google(search,probe,new URLs());
   found=found.fill(detailsOf(probe));
   if(imdb.isEmpty())imdb=linkTo(search,"imdb.com","/title/tt[0-9]+/?");
   wiki=linkTo(search,"wikipedia.org","/wiki/[^:]+");
  }catch(Exception ignored){}
  // An exact catalog record can populate every requested movie field.
  if(found.needsMore()&&System.currentTimeMillis()<deadline)try{
   String yearHint=found.release.isEmpty()?release:found.release;
   TmdbPosters.Match match=null;Document detail=null;
   if(sharedLink!=null&&MovieTitle.host(sharedLink).matches("(?:www\\.)?themoviedb\\.org")&&goodUrl(sharedLink))try{
    detail=publicImageResults(sharedLink);match=TmdbPosters.directMatch(detail,title,yearHint);
   }catch(Exception ignored){}
   if(match==null){
    detail=null;match=TmdbPosters.searchMatch(publicImageResults(TmdbPosters.searchUrl(title)),title,yearHint);
    String shorter=PosterSearch.cleanTitle(title).replaceFirst("\\s+(?:19|20)\\d{2}$","");
    if(match==null&&!shorter.equals(PosterSearch.cleanTitle(title)))match=TmdbPosters.searchMatch(publicImageResults(TmdbPosters.searchUrl(shorter)),title,yearHint);
   }
   if(match!=null){
    MovieDetails card=new MovieDetails(match.overview,"","","",match.year);
    try{if(detail==null)detail=publicImageResults(match.url);found=found.fill(TmdbPosters.detailMetadata(detail,match));}catch(Exception ignored){}
    found=found.fill(card);
    if(imdb.isEmpty()&&detail!=null)imdb=linkTo(detail,"imdb.com","/title/tt[0-9]+/?");
   }
  }catch(Exception ignored){}
  // The RT movie-information section contains actual age classification
  // (not Tomatometer), runtime, original theatrical release and genre.
  if(found.needsMore()&&System.currentTimeMillis()<deadline)try{
   String yearHint=found.release.isEmpty()?release:found.release;
   List<String> links=FilmGallery.rtLinks(publicImageResults(FilmGallery.rtSearchUrl(title)),title,yearHint);
   if(links.size()==1){String url=links.get(0).replaceFirst("/pictures$","");
    MovieDetails rt=MovieDetails.rottenTomatoes(publicImageResults(url),title,url);
    if(PosterSearch.matchingYear(title,yearHint,rt.release))found=found.fill(rt);
   }
  }catch(Exception ignored){}
  if(found.needsMore()&&!imdb.isEmpty()&&System.currentTimeMillis()<deadline)try{
   Movie probe=new Movie();probe.title=title;probe.release=found.release.isEmpty()?release:found.release;structured(get(imdb),probe,new URLs(),true);
   found=found.fill(detailsOf(probe));
  }catch(Exception ignored){}
  if(found.needsMore()&&System.currentTimeMillis()<deadline){
   LinkedHashSet<String> links=new LinkedHashSet<>();if(!wiki.isEmpty())links.add(wiki);
   try{String slug=URLEncoder.encode(PosterSearch.cleanTitle(title).replace(' ','_'),"UTF-8").replace("+","%20");
    String year=PosterSearch.releaseYear(title,found.release.isEmpty()?release:found.release);
    if(!year.isEmpty())links.add("https://en.wikipedia.org/wiki/"+slug+"_("+year+"_film)");
    links.add("https://en.wikipedia.org/wiki/"+slug+"_(film)");links.add("https://en.wikipedia.org/wiki/"+slug);
   }catch(Exception ignored){}
   for(String url:links){if(!found.needsMore()||System.currentTimeMillis()>deadline||Thread.currentThread().isInterrupted())break;
    try{Movie probe=new Movie();probe.title=title;probe.release=found.release.isEmpty()?release:found.release;wiki(get(url),probe,new URLs(),false);found=found.fill(detailsOf(probe));}catch(Exception ignored){}
   }
  }
  return found;
 }
 private Document publicImageResults(String url)throws IOException{
  String desktop="Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
  return safeDocument(url,desktop,4500000);
 }
 /** Save a movie-specific Google search result, even if the page does
  * not explicitly label it a movie still. Prefer full-size landscape images;
  * a downloaded search-result thumbnail is also usable as a last resort. */
 public CoverResult tryGoogleCover(List<CoverSearch.Candidate> candidates,String id,long deadline,int max){
  String name=id+"_cover_google_"+UUID.randomUUID();int tries=0;
  for(CoverSearch.Candidate c:CoverSearch.rank(candidates)){
   if(Thread.currentThread().isInterrupted()||System.currentTimeMillis()>deadline||tries++>=max)break;
   try{
    byte[] bytes=downloadImage(c.url,c.referer);
    BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
    if(!GoogleCoverSearch.fallbackDimensions(bounds.outWidth,bounds.outHeight))continue;
    String file=saveBitmap(bytes,name,false);if(!file.isEmpty())return new CoverResult(file,c.referer,false);
   }catch(Exception ignored){}
  }
  return NO_COVER;
 }
 public CoverResult findCover(String title,String release,String id,String sharedLink,String imdbUrl){
  if(Thread.currentThread().isInterrupted()||title==null||title.trim().isEmpty())return NO_COVER;
  String file=id+"_cover_verified_"+UUID.randomUUID();
  // Keep the high-confidence stage bounded, so an inaccessible catalog
  // cannot consume the time reserved for the user's Google fallback.
  long verifiedDeadline=System.currentTimeMillis()+39000L;
  // Start with Rotten Tomatoes' own title/year-matched movie photo page.
  // Many releases have no captions, but the gallery has the original
  // uncropped image dimensions, making an actual landscape photo usable.
  try{
   long sourceDeadline=shortDeadline(verifiedDeadline,18000L);
   Document search=publicImageResults(FilmGallery.rtSearchUrl(title));
   for(String source:FilmGallery.rtLinks(search,title,release)){
    if(System.currentTimeMillis()>sourceDeadline)break;
    Document gallery=publicImageResults(source);
    if(!gallery.location().replaceFirst("[?#].*$","").equals(source))continue;
    CoverResult found=tryStills(FilmGallery.rtGalleryLandscapes(gallery,title),file,sourceDeadline,5);
    if(!found.path.isEmpty())return found;
   }
  }catch(Exception ignored){}
  if(System.currentTimeMillis()<verifiedDeadline-6500L)try{
   long sourceDeadline=shortDeadline(verifiedDeadline,15000L);
   Document search=publicImageResults(FilmGallery.searchUrl(title));
   for(String source:FilmGallery.filmAffinityLinks(search,title,release)){
    if(System.currentTimeMillis()>sourceDeadline)break;
    CoverResult found=tryStills(FilmGallery.filmAffinityStills(publicImageResults(source),title,release),file,sourceDeadline,4);
    if(!found.path.isEmpty())return found;
   }
  }catch(Exception ignored){}
  if(System.currentTimeMillis()<verifiedDeadline-6600L)try{
   String imdb=CoverSearch.imdbGallery(imdbUrl);
   if(imdb.isEmpty()&&sharedLink!=null&&sharedLink.contains("imdb.com/title/"))imdb=CoverSearch.imdbGallery(sharedLink);
   if(!imdb.isEmpty()){
    CoverResult found=tryStills(CoverSearch.pageCandidates(publicImageResults(imdb),title,release),file,verifiedDeadline,3);
    if(!found.path.isEmpty())return found;
   }
  }catch(Exception ignored){}
  if(sharedLink!=null&&!MovieTitle.searchLink(sharedLink)&&goodUrl(sharedLink)&&System.currentTimeMillis()<verifiedDeadline-5000L)try{
   CoverResult found=tryStills(CoverSearch.pageCandidates(publicImageResults(sharedLink),title,release),file,verifiedDeadline,3);
   if(!found.path.isEmpty())return found;
  }catch(Exception ignored){}
  // The fallback is deliberately broad: the title, optional year and
  // "movie"; no still-frame keyword requirement. Google image results
  // don't need complete movie metadata to qualify as a fallback.
  long googleDeadline=System.currentTimeMillis()+18000L;
  for(boolean plain:new boolean[]{true,false}){
   if(Thread.currentThread().isInterrupted()||System.currentTimeMillis()>googleDeadline-3000L)break;
   try{
    Document google=publicImageResults(GoogleCoverSearch.searchUrl(title,release,plain));
    CoverResult verified=tryStills(CoverSearch.searchCandidates(google,title,release),file,shortDeadline(googleDeadline,3500L),2);
    if(!verified.path.isEmpty())return verified;
    CoverResult fallback=tryGoogleCover(GoogleCoverSearch.candidates(google,title,release),id,googleDeadline,6);
    if(!fallback.path.isEmpty())return fallback;
   }catch(Exception ignored){}
  }
  // MainActivity can now render the same ordinary Google Images page in
  // WebView when raw HTML is empty or requires JavaScript. It never tries
  // to solve a challenge or a login/consent screen automatically.
  return NO_COVER;
 }
 public CoverResult lastResortCover(String title,String release,String id){
  try{Document results=publicImageResults(GoogleCoverSearch.alternateUrl(title));return tryGoogleCover(GoogleCoverSearch.alternateCandidates(results,title,release),id,System.currentTimeMillis()+14000L,8);}catch(Exception e){return NO_COVER;}
 }
 private long shortDeadline(long deadline,long duration){return Math.min(deadline,System.currentTimeMillis()+duration);}
 public String findArtwork(String title,String release,String id,ArtworkSearch.Kind kind){
  return kind==ArtworkSearch.Kind.POSTER?findPoster(title,release,id,"").path:findCover(title,release,id,"","").path;
 }
 private byte[] downloadImage(String raw,String referer)throws IOException{
  String url=ArtworkSearch.resolve(referer==null||referer.isEmpty()?"https://www.google.com/":referer,raw);
  if(!ArtworkSearch.isImageUrl(url))throw new IOException("Not an image URL");
  if(url.startsWith("data:image/")){if(url.length()>15*1024*1024)throw new IOException("Image too large");return android.util.Base64.decode(url.substring(url.indexOf(",")+1),android.util.Base64.DEFAULT);}
  return NetworkSafety.download(url,UA,"image/avif,image/webp,image/png,image/jpeg,image/*;q=0.8",12*1024*1024,3500);
 }
 public String saveAutoImage(String url,String referer,String name,ArtworkSearch.Kind kind){
  try{byte[] data=downloadImage(url,referer);BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,bounds);
   if(kind==ArtworkSearch.Kind.POSTER?!PosterSearch.fallbackDimensions(bounds.outWidth,bounds.outHeight,false):!ArtworkSearch.dimensions(kind,bounds.outWidth,bounds.outHeight))return "";
   return saveBitmap(data,name,kind==ArtworkSearch.Kind.COVER);
  }catch(Exception e){return "";}
 }
 public String saveImage(String url,String name,boolean landscape){return saveSelectedImage(url,"",name,landscape);}
 public String saveSelectedImage(String url,String referer,String name,boolean landscape){try{return saveBitmap(downloadImage(url,referer),name,landscape);}catch(Exception e){return "";}}
 public static byte[] readLimited(InputStream in,int max)throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>max)throw new IOException("Image too large");out.write(buf,0,n);}return out.toByteArray();}
 public String saveBitmap(byte[] data,String name,boolean landscape){
  try{BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,o);if(o.outWidth<80||o.outHeight<80||o.outWidth>16000||o.outHeight>16000||(long)o.outWidth*o.outHeight>100000000L)return "";if(landscape&&(o.outWidth<160||o.outHeight<90||(double)o.outWidth/o.outHeight<1.35))return "";
   o.inJustDecodeBounds=false;o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1800)o.inSampleSize*=2;Bitmap b=BitmapFactory.decodeByteArray(data,0,data.length,o);if(b==null)return "";ByteArrayOutputStream out=new ByteArrayOutputStream();try{if(!b.compress(Bitmap.CompressFormat.JPEG,92,out))return "";return ArtworkFiles.store(context,out.toByteArray()).getAbsolutePath();}finally{b.recycle();}
  }catch(Exception ignored){return "";}
 }
}
