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
import java.util.function.Consumer;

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
  @Override protected boolean removeEldestEntry(Map.Entry<String,CachedDocument> eldest){return size()>16;}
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
   org.jsoup.Connection.Response response=Jsoup.connect(url).userAgent(ua).header("Accept-Language","en-US,en;q=0.9").timeout(5000).maxBodySize(limit).followRedirects(false).ignoreHttpErrors(true).execute();
   if(response.statusCode()>=300&&response.statusCode()<400){String next=response.header("Location");if(next==null)throw new IOException("Missing redirect");url=new URL(new URL(url),next).toString();continue;}
   if(response.statusCode()<200||response.statusCode()>=300)throw new IOException("HTTP "+response.statusCode());
   byte[] bytes=response.bodyAsBytes();if(bytes.length>=limit)throw new IOException("Page exceeds size limit");
   Document document=response.parse();if(bytes.length<=1500000){synchronized(DOCUMENT_CACHE){DOCUMENT_CACHE.put(key,new CachedDocument(document.clone()));}}return document;
  }throw new IOException("Too many redirects");
 }
 private static String meta(Document d,String key){Element e=d.selectFirst("meta[property='"+key+"'],meta[name='"+key+"'],meta[itemprop='"+key+"']");return e==null?"":e.attr("content").trim();}
 private static String choose(String a,String b){return a==null||a.trim().isEmpty()?b:a;}
 private static String text(Element e){return e==null?"":e.text().trim();}
 private static String str(JSONObject j,String k){Object o=j.opt(k);if(o instanceof JSONArray){JSONArray a=(JSONArray)o;ArrayList<String> vs=new ArrayList<>();for(int i=0;i<a.length();i++){String s=a.optString(i);if(!s.isEmpty())vs.add(s);}return String.join(", ",vs);}return o instanceof String?((String)o).trim():"";}
 private static void walk(Object x,List<JSONObject> out){if(x instanceof JSONArray){JSONArray a=(JSONArray)x;for(int i=0;i<a.length();i++)walk(a.opt(i),out);}else if(x instanceof JSONObject){JSONObject j=(JSONObject)x;String type=str(j,"@type");if(type.toLowerCase(Locale.ROOT).matches(".*(movie|tvseries|tvepisode|tvseason).*"))out.add(j);walk(j.opt("@graph"),out);walk(j.opt("mainEntity"),out);}}
 private static String imageValue(JSONObject j){Object i=j.opt("image");if(i instanceof JSONObject)return choose(str((JSONObject)i,"url"),str((JSONObject)i,"contentUrl"));if(i instanceof JSONArray){Object a=((JSONArray)i).opt(0);return a instanceof JSONObject?choose(str((JSONObject)a,"url"),str((JSONObject)a,"contentUrl")):a instanceof String?(String)a:"";}return i instanceof String?(String)i:"";}
 private static String imageSrc(Element img){for(String attr:new String[]{"data-iurl","data-ou","data-original","data-lazy-src","data-src","src"}){String raw=img.attr(attr);if(raw.isEmpty())continue;String u=ArtworkSearch.resolve(img.baseUri(),raw);if(ArtworkSearch.isImageUrl(u))return u;}return "";}
 private static class URLs{String poster="",imdb="";LinkedHashSet<String> posters=new LinkedHashSet<>();List<PosterSearch.Candidate> verifiedPosters=new ArrayList<>();}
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
  for(JSONObject j:nodes){String name=MovieTitle.clean(str(j,"name"),d.location(),site);if(!name.isEmpty()&&!m.title.isEmpty()&&(matches(m.title,name)||CatalogMetadata.sameTitle(m.title,name)||CoverSearch.movieAliasMatches(m.title,name)))matching.add(j);}
  List<JSONObject> candidates=!matching.isEmpty()?matching:(!verify&&nodes.size()==1||m.title.isEmpty()&&nodes.size()==1?nodes:Collections.emptyList());
  for(JSONObject j:candidates){String name=MovieTitle.clean(str(j,"name"),d.location(),site);if(name.isEmpty())continue;
   String originalTitle=m.title,originalRelease=m.release;String actualDate=str(j,"datePublished");
   if(actualDate.isEmpty())actualDate=MovieTitle.year(str(j,"name"),d.location(),site);
   if(verify&&!PosterSearch.matchingYear(originalTitle,originalRelease,actualDate))continue;
   String host="";try{host=new URL(d.location()).getHost();}catch(Exception ignored){}
   if(!host.contains("google.")&&!host.endsWith("wikipedia.org")&&
      (CoverSearch.movieAliasMatches(originalTitle,name)||(!verify&&originalTitle.isEmpty()))&&PosterSearch.matchingYear(originalTitle,originalRelease,actualDate)){
    PosterSearch.Candidate official=PosterSearch.verified(imageValue(j),d.location(),name+" primary movie artwork",155);if(official!=null)imgs.verifiedPosters.add(official);
   }
   m.title=name;
   fillDetails(m,new MovieDetails(str(j,"description"),str(j,"genre"),str(j,"contentRating"),str(j,"duration"),actualDate));

   posterCandidate(imgs,imageValue(j));String og=meta(d,"og:image");if(!og.isEmpty())posterCandidate(imgs,og);
   return true;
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
  Element inf=d.selectFirst("table.infobox");if(inf==null)return;String title=text(inf.selectFirst("th.infobox-above, caption"));if(title.isEmpty())title=text(d.selectFirst("h1"));String plain=MovieTitle.clean(title,d.location(),MovieTitle.siteName(d));if(!direct&&!matches(m.title,plain)&&!CatalogMetadata.sameTitle(m.title,plain)&&!(CoverSearch.movieAliasMatches(m.title,plain)&&inf.text().toLowerCase(Locale.ROOT).contains("directed by")))return;
  String wikiRelease="";for(Element row:inf.select("tr"))if(text(row.selectFirst("th")).toLowerCase(Locale.ROOT).contains("release date")){wikiRelease=text(row.selectFirst("td")).replaceAll("\\[\\d+\\]","");break;}
  if(!direct&&(!inf.text().toLowerCase(Locale.ROOT).contains("directed by")||!PosterSearch.matchingYear(m.title,m.release,wikiRelease)))return;
  String intro="";for(Element p:d.select(".mw-parser-output > p, section > p")){String s=p.text().replaceAll("\\[\\d+\\]","").trim();if(s.length()>75&&s.toLowerCase(Locale.ROOT).contains("film")){intro=s;break;}}
  imgs.verifiedPosters.addAll(PosterSearch.wikipediaCandidates(d,m.title.isEmpty()||CoverSearch.movieAliasMatches(m.title,plain)?plain:m.title,m.release));
  m.title=choose(plain,m.title);if(!intro.isEmpty()&&!MovieDetails.hasDescription(m.description)){String[] sentences=intro.split("(?<=\\.)\\s+");m.description=sentences[0]+(sentences.length>1?" "+sentences[1]:"");}
  for(Element tr:inf.select("tr")){String k=text(tr.selectFirst("th")).toLowerCase(Locale.ROOT);String v=text(tr.selectFirst("td")).replaceAll("\\[\\d+\\]","");if(k.contains("running time"))m.duration=choose(m.duration,v);if(k.contains("release date")){String actual=MovieDetails.betterRelease(m.release,v);if(!actual.isEmpty())m.release=actual;}if(k.equals("genre"))m.genre=choose(m.genre,v);}
  if(m.genre.isEmpty()){Matcher phrase=Pattern.compile("(?i)([^.;]{0,110})\\bfilm\\b").matcher(intro);if(phrase.find()){String p=phrase.group(1).toLowerCase(Locale.ROOT);LinkedHashSet<String> gs=new LinkedHashSet<>();for(String g:GENRES)if(Pattern.compile("(?i)\\b"+Pattern.quote(g)+"\\b").matcher(p).find())gs.add(g);if(p.contains("sci-fi")||p.contains("science-fiction"))gs.add("Science Fiction");m.genre=String.join(", ",gs);}}
  Element img=inf.selectFirst(".infobox-image img, td.infobox-image img, td img");if(img!=null){posterCandidate(imgs,imageSrc(img));posterCandidate(imgs,ArtworkSearch.resolve(d.location(),img.attr("src")));}posterCandidate(imgs,meta(d,"og:image"));imgs.imdb=choose(imgs.imdb,linkTo(d,"imdb.com","/title/tt[0-9]+/?"));
  
 }
 private List<ShareImport.Film> filmCandidates(String query)throws Exception{
  if(query.isEmpty()||query.length()>120||Thread.currentThread().isInterrupted())return Collections.emptyList();
  String url="https://v3.sg.media-imdb.com/suggestion/x/"+URLEncoder.encode(query,"UTF-8").replace("+","%20")+".json";
  byte[] data=NetworkSafety.download(url,UA,"application/json",350000,2300);
  return imdbEntries(new String(data,"UTF-8"));
 }
 static List<ShareImport.Film> imdbEntries(String json)throws Exception{
  JSONArray entries=new JSONObject(json).optJSONArray("d");
  if(entries==null)return Collections.emptyList();
  List<ShareImport.Film> choices=new ArrayList<>();
  Set<String> ids=new HashSet<>();
  for(int i=0;i<entries.length()&&choices.size()<20;i++){
   JSONObject entry=entries.optJSONObject(i);if(entry==null)continue;
   String id=entry.optString("id"),title=entry.optString("l").trim(),year=entry.optString("y");
   String type=entry.optString("qid",entry.optString("q"));
   if(!id.matches("tt\\d+")||!year.matches("(?:18|19|20)\\d{2}")||title.isEmpty()||title.length()>180)continue;
   if(!type.matches("(?i)movie|feature|tvMovie|tv movie|tvSeries|tv series|tvMiniSeries|tv mini series|short|video|direct-to-video"))continue;
   JSONObject image=entry.optJSONObject("i");
   String poster=image==null?"":SuggestionPoster.imdb(image.optString("imageUrl"),image.optInt("width"),image.optInt("height"));
   if(ids.add(id))choices.add(new ShareImport.Film(title,year,id,poster));
  }
  return choices;
 }
 private static final MovieSuggestions.Cache SUGGESTIONS=new MovieSuggestions.Cache();
 // Shared by autocomplete generations only; other import/detail jobs keep
 // their independent executors. HTTP cancellation is best-effort, so never
 // create a new set of socket threads on every key press.
 private static final java.util.concurrent.ThreadPoolExecutor SEARCH_SOURCES=new java.util.concurrent.ThreadPoolExecutor(
  8,8,30,java.util.concurrent.TimeUnit.SECONDS,new java.util.concurrent.ArrayBlockingQueue<>(8),r->{Thread t=new Thread(r,"marquee-live-source");t.setDaemon(true);return t;});
 static List<MovieSuggestions.Option> cachedSuggestions(String query){return SUGGESTIONS.recent(query);}
 void warmSearchCatalog(){readIndex();OfflineMovieCatalog.get(context).warm();}
 List<MovieSuggestions.Option> localSuggestions(String query,List<MovieSuggestions.Option> saved){
  MovieSuggestions.Catalog catalog=new MovieSuggestions.Catalog();
  catalog.addAll(saved);catalog.addAll(SUGGESTIONS.candidates());catalog.addAll(readIndex());catalog.addAll(OfflineMovieCatalog.get(context).search(query));
  return catalog.rank(query,MovieSuggestions.LIMIT);
 }
 /** Publish one fast wave and selectively probe spelling/franchise variants.
  * Source calls and result merging never run on Android's main thread. */
 List<MovieSuggestions.Option> suggest(String query,List<MovieSuggestions.Option> seed,Consumer<List<MovieSuggestions.Option>> progress){
  if(!MovieSuggestions.online(query)||Thread.currentThread().isInterrupted())return seed;
  if(SUGGESTIONS.fresh(query))return seed;
  List<String> terms=MovieSuggestions.providerTerms(query,seed);
  if(terms.isEmpty())return seed;
  final boolean shortQuery=MovieSuggestions.key(query).length()<2;
  final boolean franchise=!terms.get(0).matches(".*\\d.*")&&terms.get(0).contains(" ");
  List<ParallelLookup.Source<List<MovieSuggestions.Option>>> sources=new ArrayList<>();
  sources.add(publish->{
   int useful=0,attempts=0;boolean strong=false;
   for(String term:terms){
    if(Thread.currentThread().isInterrupted()||attempts>=5||shortQuery&&attempts>0)break;
    // Once we have matching records, only probe explicit franchise forms
    // to recover sequels truncated from IMDb's autocomplete response.
    if(attempts>0&&useful>0&&(!franchise||!(term.endsWith(" 1½")||term.endsWith(" 2")))&&!( !strong&&term.equals(terms.get(0).replace(" ",""))))continue;
    attempts++;
    try{
     List<MovieSuggestions.Option> options=new ArrayList<>();
     for(ShareImport.Film film:filmCandidates(term))options.add(MovieSuggestions.Option.imdb(film));
     if(!options.isEmpty()){List<MovieSuggestions.Option> ranked=MovieSuggestions.rankUnique(query,options,MovieSuggestions.LIMIT);useful+=ranked.size();if(!ranked.isEmpty()&&MovieSuggestions.score(query,ranked.get(0))>=330)strong=true;publish.accept(options);}
    }catch(IOException ex){if(stopProvider(ex))break;}
   }
  });
  if(!shortQuery){
   sources.add(publish->{
    int attempts=0;
    for(String term:terms){
     if(Thread.currentThread().isInterrupted()||attempts++>=3)break;
     try{
      List<MovieSuggestions.Option> options=new ArrayList<>();
      for(CatalogMetadata.Entry record:appleLookup(term)){
       String year=PosterSearch.releaseYear("",record.date);
       if(!"feature-movie".equals(record.kind)||!record.id.matches("[0-9]+")||year.isEmpty())continue;
       options.add(new MovieSuggestions.Option(record.title,year,"","","https://itunes.apple.com/us/movie/id"+record.id,record.poster,record.details(),2));
      }
      if(!options.isEmpty()){publish.accept(options);if(!MovieSuggestions.rankUnique(query,options,1).isEmpty())break;}
     }catch(IOException ex){if(stopProvider(ex))break;}
    }
   });
   sources.add(publish->{
    for(String term:terms.subList(0,Math.min(3,terms.size()))){
     if(Thread.currentThread().isInterrupted())return;
     try{List<MovieSuggestions.Option> options=wikiSearch(term);
      if(!options.isEmpty()){publish.accept(options);if(!MovieSuggestions.rankUnique(query,options,1).isEmpty())return;}
     }catch(IOException e){if(stopProvider(e))return;android.util.Log.w("MarqueeSearch","Wikipedia unavailable: "+e.getMessage());}
    }
   });
   sources.add(publish->{
    for(String term:terms.subList(0,Math.min(3,terms.size()))){
     if(Thread.currentThread().isInterrupted())return;
     try{
      JSONObject response=wikiJson("https://www.wikidata.org/w/api.php?action=query&list=search&srnamespace=0&srlimit=25&format=json&srsearch="+encode(term+" haswbstatement:P345"));
      JSONArray hits=object(response,"query").optJSONArray("search");if(hits==null)continue;
      List<String> ids=new ArrayList<>();
      for(int j=0;j<hits.length();j++){JSONObject hit=hits.optJSONObject(j);if(hit!=null&&hit.optString("title").matches("Q[0-9]+")&&hit.optString("snippet").matches("(?is).*\\b(film|movie|television series|TV series|TV show)\\b.*"))ids.add(hit.optString("title"));}
      if(ids.isEmpty())continue;
      JSONObject entities=wikiEntities(ids);
      List<MovieSuggestions.Option> options=wikiEntityOptions(ids,entities);
      if(!options.isEmpty()){publish.accept(options);if(!MovieSuggestions.rankUnique(query,options,1).isEmpty())return;}
     }catch(IOException e){if(stopProvider(e))return;android.util.Log.w("MarqueeSearch","Wikidata unavailable: "+e.getMessage());}
    }
   });
  }
  final SearchIntelligence.Intent intent=SearchIntelligence.parse(query);
  if(!intent.person.isEmpty()||!intent.descriptive()&&terms.get(0).split(" ").length>=2&&seed.stream().noneMatch(o->MovieSuggestions.score(query,o)>=280)){
   sources.add(publish->{try{List<MovieSuggestions.Option> credits=personMovies(intent.person.isEmpty()?intent.title:intent.person);if(!credits.isEmpty())publish.accept(credits);}catch(Exception ignored){}});
  }
  if(seed.stream().anyMatch(o->!o.imdbId.isEmpty()&&o.poster.isEmpty())){
   sources.add(publish->{int attempts=0;for(MovieSuggestions.Option o:seed){
    if(Thread.currentThread().isInterrupted()||attempts>=3)break;
    if(o.imdbId.isEmpty()||!o.poster.isEmpty()||MovieSuggestions.score(query,o)<180)continue;
    attempts++;
    try{List<MovieSuggestions.Option> enriched=new ArrayList<>();for(ShareImport.Film film:filmCandidates(o.title)){
     MovieSuggestions.Option candidate=MovieSuggestions.Option.imdb(film);
     if(o.same(candidate)&&o.imdbId.equals(candidate.imdbId))enriched.add(o.merge(candidate));
    }if(!enriched.isEmpty())publish.accept(enriched);}catch(Exception ignored){}
   }});
  }
  MovieSuggestions.Catalog results=new MovieSuggestions.Catalog();results.addAll(seed);
  // Retain unmatched cached identities for alias enrichment, not as visible hits.
  results.addAll(SUGGESTIONS.candidates());results.addAll(readIndex());
  final long[] lastPublished={0};
  final boolean[] received={false};
  final List<List<MovieSuggestions.Option>> shown=new ArrayList<>();shown.add(seed);
  boolean complete=ParallelLookup.collectOn(SEARCH_SOURCES,sources,shortQuery?3000:12000,0,options->{
   received[0]=true;results.addAll(options);
   long now=System.nanoTime();
   if(lastPublished[0]==0||now-lastPublished[0]>=120000000L){
    List<MovieSuggestions.Option> ranked=results.rank(query,MovieSuggestions.LIMIT);
    if(!MovieSuggestions.sameResults(shown.get(0),ranked)){shown.set(0,ranked);progress.accept(ranked);}
    lastPublished[0]=now;
   }
   return false;
  });
  if(Thread.currentThread().isInterrupted())return shown.get(0);
  List<MovieSuggestions.Option> ranked=results.rank(query,MovieSuggestions.LIMIT);
  if(received[0]){
   SUGGESTIONS.put(query,ranked,complete);
   // Show the final cards before updating the persistent catalog.
   if(!MovieSuggestions.sameResults(shown.get(0),ranked))progress.accept(ranked);
   OfflineMovieCatalog.get(context).rememberLater(ranked);
   rememberIndex(ranked);
  }
  return ranked;
 }
 static List<MovieSuggestions.Option> recentCatalogMovies()throws Exception{
  JSONObject r=wikiJson("https://www.wikidata.org/w/api.php?action=query&list=search&srnamespace=0&srlimit=50&srwhat=text&srsort=last_edit_desc&format=json&srsearch="+encode("haswbstatement:P31=Q11424 haswbstatement:P345"));
  JSONArray hits=object(r,"query").optJSONArray("search");List<String> ids=new ArrayList<>();
  if(hits!=null)for(int i=0;i<hits.length();i++){String id=hits.optJSONObject(i).optString("title");if(id.matches("Q[0-9]+"))ids.add(id);}
  List<MovieSuggestions.Option> out=new ArrayList<>();
  for(int i=0;i<ids.size();i+=20){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();List<String> slice=ids.subList(i,Math.min(i+20,ids.size()));out.addAll(wikiEntityOptions(slice,wikiEntities(slice)));}
  return out;
 }
 private static List<MovieSuggestions.Option> personMovies(String name)throws Exception{
  if(name.length()<5||name.length()>80||!name.contains(" "))return Collections.emptyList();
  JSONObject response=wikiJson("https://www.wikidata.org/w/api.php?action=wbsearchentities&language=en&limit=5&format=json&search="+encode(name));
  JSONArray hits=response.optJSONArray("search");if(hits==null)return Collections.emptyList();
  String id="",label="";
  for(int i=0;i<hits.length();i++){
   JSONObject p=hits.optJSONObject(i);if(p==null)continue;
   String candidate=p.optString("label"),desc=p.optString("description");
   if(p.optString("id").matches("Q[0-9]+")&&desc.matches("(?is).*\\b(actor|actress|filmmaker|director|producer)\\b.*")&&SearchIntelligence.personMatches(name,candidate)){id=p.optString("id");label=candidate;break;}
  }
  if(id.isEmpty())return Collections.emptyList();
  String sparql="SELECT DISTINCT ?film ?title ?imdb ?year ?links WHERE { ?film (wdt:P161|wdt:P57) wd:"+id+"; wdt:P345 ?imdb; wdt:P577 ?date; rdfs:label ?title; wikibase:sitelinks ?links. FILTER(LANG(?title)=\"en\" || LANG(?title)=\"mul\") BIND(YEAR(?date) AS ?year) } LIMIT 180";
  JSONObject data=wikiJson("https://query.wikidata.org/sparql?format=json&query="+encode(sparql));JSONArray rows=object(data,"results").optJSONArray("bindings");
  List<MovieSuggestions.Option> out=new ArrayList<>();if(rows==null)return out;
  for(int i=0;i<rows.length();i++){
   JSONObject row=rows.optJSONObject(i);
   String imdb=object(row,"imdb").optString("value"),year=object(row,"year").optString("value"),title=object(row,"title").optString("value");
   if(!imdb.matches("tt[0-9]+")||!year.matches("(18|19|20)[0-9]{2}")||title.isEmpty())continue;
   String link="https://www.imdb.com/title/"+imdb+"/";
   out.add(new MovieSuggestions.Option(title,year,link,"",link,"","",new MovieDetails("","","","",year),2,Collections.emptyList(),new SearchIntelligence.Data(label,"","",object(row,"links").optInt("value"))));
  }
  return out;
 }
 private static boolean stopProvider(IOException e){
  String message=e.getMessage();return Thread.currentThread().isInterrupted()||message!=null&&(message.contains("HTTP 429")||message.contains("HTTP 403"));
 }
 private static String encode(String value)throws java.io.UnsupportedEncodingException{return URLEncoder.encode(value,"UTF-8").replace("+","%20");}
 private static JSONObject wikiJson(String url)throws Exception{
  return new JSONObject(new String(NetworkSafety.download(url,"MarqueeCinema/3.2 (https://github.com/jayflyhigh/Marquee-Cinema)","application/json",6000000,5000),"UTF-8"));
 }
 private static JSONObject wikiEntities(List<String> ids)throws Exception{
  if(ids.isEmpty())return new JSONObject();
  return object(wikiJson("https://www.wikidata.org/w/api.php?action=wbgetentities&format=json&languages=en%7Cmul&languagefallback=1&props=labels%7Caliases%7Cclaims%7Csitelinks%7Cdescriptions&sitefilter=enwiki&ids="+encode(String.join("|",ids))),"entities");
 }
 static List<MovieSuggestions.Option> wikiEntityOptions(List<String> ids,JSONObject entities){
  List<MovieSuggestions.Option> options=new ArrayList<>();
  for(String id:ids){
   JSONObject item=object(entities,id),claims=object(item,"claims");
   String title=object(object(item,"labels"),"en").optString("value");
   if(title.isEmpty())title=object(object(item,"labels"),"mul").optString("value");
   if(title.isEmpty())title=PosterSearch.cleanTitle(object(object(item,"sitelinks"),"enwiki").optString("title"));
   String imdb=wikiClaim(claims,"P345"),date=wikiClaim(claims,"P577"),rt=wikiClaim(claims,"P1258");
   String year=PosterSearch.releaseYear("",date);
   if(title.isEmpty()||year.isEmpty()||!imdb.matches("tt[0-9]+"))continue;
   String im="https://www.imdb.com/title/"+imdb+"/";
   String link=rt.matches("(?:m|tv)/[A-Za-z0-9_-]+")?"https://www.rottentomatoes.com/"+rt:im;
   // Keep aliases for discovery only. The canonical movie title stays unchanged.
   List<String> aliases=new ArrayList<>();
   JSONArray list=object(item,"aliases").optJSONArray("en");
   if(list!=null)for(int i=0;i<list.length();i++){JSONObject alias=list.optJSONObject(i);if(alias!=null)aliases.add(alias.optString("value"));}
   String duration="";
   JSONArray times=claims.optJSONArray("P2047");
   if(times!=null)for(int i=0;i<times.length();i++){
    JSONObject value=object(object(object(times.optJSONObject(i),"mainsnak"),"datavalue"),"value");
    if(value.optString("unit").endsWith("/Q7727")){
     try{int minutes=(int)Math.round(Double.parseDouble(value.optString("amount")));if(minutes>0&&minutes<=999)duration=Integer.toString(minutes);}catch(Exception ignored){}
     if(!duration.isEmpty())break;
    }
   }
   options.add(new MovieSuggestions.Option(title,year,im,"",link,"","",new MovieDetails("","","",duration,year),2,aliases,new SearchIntelligence.Data("",object(object(item,"descriptions"),"en").optString("value"),"",0)));
  }
  return options;
 }
 private List<MovieSuggestions.Option> wikiSearch(String term)throws Exception{
  JSONObject response=wikiJson("https://en.wikipedia.org/w/api.php?action=query&generator=search&gsrnamespace=0&gsrlimit=15&prop=pageimages%7Cpageprops%7Cextracts&piprop=thumbnail&pilicense=any&pithumbsize=400&exintro=1&explaintext=1&exsentences=2&exlimit=max&format=json&formatversion=2&gsrsearch="+encode(term+" film"));
  return wikipediaOptions(response);
 }
 static List<MovieSuggestions.Option> wikipediaOptions(JSONObject response){
  List<MovieSuggestions.Option> options=new ArrayList<>();
  JSONArray pages=object(response,"query").optJSONArray("pages");if(pages==null)return options;
  for(int i=0;i<pages.length();i++){
   JSONObject page=pages.optJSONObject(i),props=object(page,"pageprops");
   String shortDesc=props.optString("wikibase-shortdesc"),title=page==null?"":page.optString("title");
   String year=PosterSearch.releaseYear("",shortDesc);
   if(year.isEmpty()||!shortDesc.matches("(?is)^(?:18|19|20)\\d{2}\\b.*\\b(film|movie|television series|TV series|TV show)\\b.*")||props.has("disambiguation"))continue;
   String link="https://en.wikipedia.org/?curid="+page.optLong("pageid");
   String canonical=PosterSearch.cleanTitle(title);
   JSONObject image=object(page,"thumbnail");
   String file=props.optString("page_image").toLowerCase(Locale.ROOT);
   // PageImages can represent people or logos. Only use portrait film-page artwork.
   String poster=(!file.isEmpty()&&(file.contains("poster")||file.contains("cover")||PosterSearch.metadataTitleKey(file.replace('_',' ').replaceFirst("\\.[^.]+$","")).contains(PosterSearch.metadataTitleKey(canonical))))?SuggestionPoster.wikimedia(image.optString("source"),image.optInt("width"),image.optInt("height")):"";
   // Keep Wikipedia attribution through the source URL; fetch the definitive
   // synopsis and content rating from the linked film record at selection.
   String intro=page.optString("extract"),genre="";
   LinkedHashSet<String> genres=new LinkedHashSet<>();
   String first=intro.split("\\bfilm\\b",2)[0];
   for(String g:GENRES)if(Pattern.compile("(?i)\\b"+Pattern.quote(g)+"\\b").matcher(first).find())genres.add(g);
   genre=String.join(", ",genres);
   options.add(new MovieSuggestions.Option(canonical,year,"","",link,poster,"",new MovieDetails("",genre,"","",year),1,Collections.emptyList(),new SearchIntelligence.Data("",intro,"",0)));
  }
  return options;
 }
 private static final Object INDEX_LOCK=new Object();
 private static volatile List<MovieSuggestions.Option> INDEX_SNAPSHOT;
 private List<MovieSuggestions.Option> readIndex(){
  List<MovieSuggestions.Option> snapshot=INDEX_SNAPSHOT;
  if(snapshot!=null)return snapshot;
  synchronized(INDEX_LOCK){
   if(INDEX_SNAPSHOT!=null)return INDEX_SNAPSHOT;
   List<MovieSuggestions.Option> out=new ArrayList<>();
   try{
    JSONArray records=new JSONArray(context.getSharedPreferences("movie_catalog_v1",Context.MODE_PRIVATE).getString("records","[]"));
    for(int i=0;i<records.length();i++){
     JSONObject j=records.optJSONObject(i);if(j==null)continue;
     if(System.currentTimeMillis()-j.optLong("time")>30L*24*60*60*1000)continue;
     List<String> aliases=new ArrayList<>();JSONArray list=j.optJSONArray("aliases");if(list!=null)for(int k=0;k<list.length();k++)aliases.add(list.optString(k));
     MovieDetails details=new MovieDetails(j.optString("description"),j.optString("genre"),j.optString("rating"),j.optString("duration"),j.optString("release"));
     out.add(new MovieSuggestions.Option(j.optString("title"),j.optString("year"),j.optString("imdb"),j.optString("tmdb"),j.optString("link"),j.optString("poster"),"",details,j.optInt("priority"),aliases));
    }
   }catch(Exception e){android.util.Log.w("MarqueeSearch","Local catalog unreadable",e);}
   INDEX_SNAPSHOT=Collections.unmodifiableList(out);return INDEX_SNAPSHOT;
  }
 }
 private void rememberIndex(List<MovieSuggestions.Option> options){
  if(options.isEmpty())return;
  synchronized(INDEX_LOCK){
   MovieSuggestions.Catalog catalog=new MovieSuggestions.Catalog();
   // New records first, old records fill remaining space. Bounded, deduplicated,
   // and persisted only when something actually changed.
   List<MovieSuggestions.Option> eligible=new ArrayList<>();
   for(MovieSuggestions.Option option:options)if(!option.imdb.isEmpty()||!option.tmdb.isEmpty()||!option.link.isEmpty()){
    // Saved poster paths belong to the user's movie collection, not the catalog.
    if(!option.localPoster.isEmpty())option=new MovieSuggestions.Option(option.title,option.year,option.imdb,option.tmdb,option.link,option.poster,"",option.details,option.priority,option.aliases,option.search);
    eligible.add(option);
   }
   if(eligible.isEmpty()||Thread.currentThread().isInterrupted())return;
   List<MovieSuggestions.Option> old=readIndex();
   catalog.addAll(eligible);catalog.addAll(old);
   List<MovieSuggestions.Option> all=catalog.snapshot();
   if(all.size()>MovieSuggestions.INDEX_CAPACITY)all=new ArrayList<>(all.subList(0,MovieSuggestions.INDEX_CAPACITY));
   if(Thread.currentThread().isInterrupted()||MovieSuggestions.sameResults(old,all))return;
   INDEX_SNAPSHOT=Collections.unmodifiableList(all);
   JSONArray records=new JSONArray();
   for(MovieSuggestions.Option o:all){
    try{JSONObject j=new JSONObject();j.put("title",o.title);j.put("year",o.year);j.put("imdb",o.imdb);j.put("tmdb",o.tmdb);j.put("link",o.link);j.put("poster",o.poster);j.put("priority",o.priority);j.put("time",System.currentTimeMillis());j.put("aliases",new JSONArray(o.aliases));
     j.put("description",o.details.description);j.put("genre",o.details.genre);j.put("rating",o.details.rating);j.put("duration",o.details.duration);j.put("release",o.details.release);records.put(j);
    }catch(Exception ignored){}
   }
   context.getSharedPreferences("movie_catalog_v1",Context.MODE_PRIVATE).edit().putString("records",records.toString()).apply();
  }
 }
 private static String wikiClaim(JSONObject claims,String property){
  JSONArray values=claims.optJSONArray(property);if(values==null)return "";
  for(int i=0;i<values.length();i++){
   JSONObject snak=object(values.optJSONObject(i),"mainsnak");
   Object value=object(snak,"datavalue").opt("value");
   if(value instanceof String)return (String)value;
   if(value instanceof JSONObject){String time=((JSONObject)value).optString("time");if(!time.isEmpty())return time;}
  }
  return "";
 }
 static Movie suggestionDraft(MovieSuggestions.Option option){
  Movie m=new Movie();m.id=UUID.randomUUID().toString();m.title=option.title;m.release=option.year;
  m.imdbUrl=option.imdb;m.tmdbUrl=option.tmdb;
  m.link=goodUrl(option.link)?option.link:ShareImport.typedSearch(option.title+" ("+option.year+")");
  m.panelPoster=option.poster;
  fillDetails(m,option.details);
  reuseFacts(m);
  return m;
 }
 private ShareImport.Film findFilm(String hint,String release)throws Exception{
  return ShareImport.searchCandidates(hint,release,5,this::filmCandidates);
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
 private static boolean exactHint(String hint,String title,String year){
  return ShareImport.matchQuality(hint,title,year)>=100;
 }
 static boolean sameFilm(Movie a,Movie b){
  return CatalogMetadata.sameFilm(a.title,a.release,a.imdbUrl,a.tmdbUrl,b.title,b.release,b.imdbUrl,b.tmdbUrl);
 }
 static void mergeFilm(Movie canonical,Movie other){
  if(!sameFilm(canonical,other))return;
  fillDetails(canonical,detailsOf(other));
  if(canonical.imdbUrl.isEmpty())canonical.imdbUrl=other.imdbUrl;
  if(canonical.tmdbUrl.isEmpty())canonical.tmdbUrl=other.tmdbUrl;
  if(canonical.panelPoster.isEmpty())canonical.panelPoster=other.panelPoster;
 }
 private static final MovieFactsCache FACTS=new MovieFactsCache();
 static void reuseFacts(Movie m){
  MovieDetails cached=FACTS.get(m.title,m.release,m.imdbUrl,m.tmdbUrl);
  if(cached!=null){
   MovieDetails combined=cached.fillVerified(detailsOf(m));
   m.description=combined.description;m.genre=combined.genre;m.rating=combined.rating;m.duration=combined.duration;m.release=combined.release;
  }
  FACTS.put(m.title,m.release,m.imdbUrl,m.tmdbUrl,detailsOf(m));
 }
 private static final Map<String,CachedIdentity> IDENTITY_CACHE=new LinkedHashMap<String,CachedIdentity>(32,.75f,true){
  @Override protected boolean removeEldestEntry(Map.Entry<String,CachedIdentity> eldest){return size()>32;}
 };
 private static final class CachedIdentity{
  final String json,poster;final long expires;
  CachedIdentity(Movie movie){json=movie.json().toString();poster=movie.panelPoster;expires=System.currentTimeMillis()+300000;}
  Movie restore(Movie local)throws Exception{
   Movie movie=new Movie(new JSONObject(json));movie.id=local.id;movie.link=local.link;movie.panelPoster=poster;movie.searchOrigin=true;reuseFacts(movie);return movie;
  }
 }
 private static final class IdentityResult {
  final Movie movie;final int provider;
  IdentityResult(Movie movie,int provider){this.movie=movie;this.provider=provider;}
 }
 private IdentityResult searchPageIdentity(String raw,String url,String hint)throws Exception{
  Movie m=sharedDraft(raw);m.title=hint;
  Document page=safeDocument(url,UA,3500000,m);
  String canonical=ShareImport.selectedTitle(page,m.release);
  if(!canonical.isEmpty()){
   m.title=canonical;
   MovieDetails d=GoogleMetadata.parse(page,canonical,m.release);
   if(ShareImport.panelMatches(hint,canonical,d.release)){
    fillDetails(m,d);return new IdentityResult(m,2);
   }
   m.title=hint;
  }
  boolean verified=google(page,m,new URLs());
  if(verified&&ShareImport.panelMatches(hint,m.title,m.release))return new IdentityResult(m,2);
  String[] record=ShareImport.filmResult(page,hint,m.release);
  if(record!=null)return new IdentityResult(fromFilm(new ShareImport.Film(record[0],record[1],record[2]),raw),2);
  // A Google spelling suggestion is a new search hint only, never a movie.
  String corrected=ShareImport.correctedQuery(page,hint,m.release);
  if(!corrected.isEmpty()){
   ShareImport.Film found=findFilm(corrected,m.release);
   if(found!=null&&ShareImport.matchQuality(hint,found.title,found.year)>=70)
    return new IdentityResult(fromFilm(found,raw),2);
  }
  return null;
 }
 private TmdbPosters.Match catalogMatch(String title,String release)throws Exception{
  Document results=publicImageResults(TmdbPosters.searchUrl(title));
  TmdbPosters.Match match=TmdbPosters.searchMatch(results,title,release);
  String shorter=PosterSearch.cleanTitle(title).replaceFirst("\\s+(?:19|20)\\d{2}$","");
  if(match==null&&!shorter.equals(PosterSearch.cleanTitle(title)))
   match=TmdbPosters.searchMatch(publicImageResults(TmdbPosters.searchUrl(shorter)),title,release);
  return match;
 }
 private Movie searchCatalogIdentity(String raw,String hint,String release)throws Exception{
  Map<String,TmdbPosters.Match> records=new LinkedHashMap<>();
  List<ShareImport.Film> choices=new ArrayList<>();
  int attempts=0;
  for(String query:ShareImport.catalogQueries(hint)){
   if(Thread.currentThread().isInterrupted()||attempts++>=3)break;
   try{
    Document catalog=publicImageResults(TmdbPosters.searchUrl(query));
    for(TmdbPosters.Match record:TmdbPosters.searchCandidates(catalog))if(!record.year.isEmpty()&&!records.containsKey(record.url)){
     records.put(record.url,record);choices.add(new ShareImport.Film(record.title,record.year,record.url));
    }
   }catch(IOException e){if(e.getMessage()!=null&&(e.getMessage().contains("HTTP 429")||e.getMessage().contains("HTTP 403")))break;continue;}
   ShareImport.Film found=ShareImport.matchFilm(choices,hint,release);
   if(found==null)continue;
   TmdbPosters.Match record=records.get(found.id);
   Movie m=sharedDraft(raw);m.title=record.title;m.release=record.year;m.tmdbUrl=record.url;
   fillDetails(m,new MovieDetails(record.overview,"","","",record.year));
   if(!record.posters.isEmpty())m.panelPoster=record.posters.get(0).url;
   return m;
  }
  return null;
 }
 private Movie searchAppleIdentity(String raw,String hint,String release)throws Exception{
  Map<String,CatalogMetadata.Entry> records=new LinkedHashMap<>();
  List<ShareImport.Film> candidates=new ArrayList<>();int attempts=0;
  for(String query:ShareImport.catalogQueries(hint)){
   if(Thread.currentThread().isInterrupted()||attempts++>=3)break;
   try{
    for(CatalogMetadata.Entry record:appleLookup(query)){
     String year=PosterSearch.releaseYear("",record.date);
     if(!record.id.isEmpty()&&!year.isEmpty()&&!records.containsKey(record.id)){
      records.put(record.id,record);candidates.add(new ShareImport.Film(record.title,year,record.id));
     }
    }
   }catch(IOException e){if(e.getMessage()!=null&&(e.getMessage().contains("HTTP 429")||e.getMessage().contains("HTTP 403")))break;continue;}
   ShareImport.Film found=ShareImport.matchFilm(candidates,hint,release);
   if(found!=null){
    CatalogMetadata.Entry record=records.get(found.id);
    Movie m=sharedDraft(raw);m.title=record.title;m.release=found.year;fillDetails(m,record.details());return m;
   }
  }
  return null;
 }
 public Movie run(String raw){
  Movie local=sharedDraft(raw);
  String hint=ShareImport.fallback(local.link,raw);
  // Direct movie pages remain authoritative. Search queries have no such
  // identity, so run the independent catalog and Google requests together.
  if(!local.searchOrigin||hint.isEmpty()||ShareImport.searchQuery(local.link).isEmpty())return sequentialImport(raw);
  final String year=local.release, target=ShareImport.canonicalSearch(local.link,raw);
  String cacheKey=target+"|"+year;
  synchronized(IDENTITY_CACHE){
   CachedIdentity cached=IDENTITY_CACHE.get(cacheKey);
   if(cached!=null&&cached.expires>System.currentTimeMillis())try{return cached.restore(local);}catch(Exception ignored){}
  }
  List<ParallelLookup.Source<IdentityResult>> sources=new ArrayList<>();
  sources.add(publish->{
   ShareImport.Film found=findFilm(hint,year);
   if(found!=null)publish.accept(new IdentityResult(fromFilm(found,raw),4));
  });
  sources.add(publish->{publish.accept(searchPageIdentity(raw,target,hint));});
  sources.add(publish->{
   Movie found=searchAppleIdentity(raw,hint,year);
   if(found!=null)publish.accept(new IdentityResult(found,1)); // prefer film catalog title over store branding
  });
  if(!MovieTitle.host(target).matches("(?:.*\\.)?google\\.[a-z.]+"))sources.add(publish->publish.accept(searchPageIdentity(raw,GoogleMetadata.searchUrl(ShareImport.lookupTitle(hint),year),hint)));
  List<IdentityResult> candidates=new ArrayList<>();
  // Wait briefly for corroborating catalog records, never for every slow page.
  // Strong matches are sorted in fixed catalog priority, not arrival order.
  ParallelLookup.collect(sources,6500,1000,result->{
   if(ShareImport.panelMatches(hint,result.movie.title,result.movie.release))candidates.add(result);
   return false;
  });
  if(candidates.isEmpty())return local;
  candidates.sort((a,b)->{
   int qa=ShareImport.matchQuality(hint,a.movie.title,a.movie.release),qb=ShareImport.matchQuality(hint,b.movie.title,b.movie.release);
   int strong=Integer.compare(qb>=100?1:0,qa>=100?1:0);if(strong!=0)return strong;
   if(qa<100&&qb<100&&qa!=qb)return Integer.compare(qb,qa);
   int priority=Integer.compare(b.provider,a.provider);if(priority!=0)return priority;
   return Integer.compare(qb,qa);
  });
  Movie result=candidates.get(0).movie;
  int quality=ShareImport.matchQuality(hint,result.title,result.release);
  for(int i=1;i<candidates.size();i++){
   Movie other=candidates.get(i).movie;
   if(sameFilm(result,other))mergeFilm(result,other);
   else if(quality<100&&Math.abs(quality-ShareImport.matchQuality(hint,other.title,other.release))<5)return local;
  }
  reuseFacts(result);
  if(!PosterSearch.releaseYear(result.title,result.release).isEmpty())
   synchronized(IDENTITY_CACHE){IDENTITY_CACHE.put(cacheKey,new CachedIdentity(result));}
  return result;
 }
 private Movie sequentialImport(String raw){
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
    m=sharedDraft(raw);m.searchOrigin=true;m.title=original;verified=false;imgs=new URLs();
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
   if(match==null&&m.searchOrigin){
    List<TmdbPosters.Match> records=TmdbPosters.searchCandidates(catalog);
    List<ShareImport.Film> choices=new ArrayList<>();
    for(TmdbPosters.Match record:records)if(!record.year.isEmpty())
     choices.add(new ShareImport.Film(record.title,record.year,record.url));
    ShareImport.Film found=ShareImport.matchFilm(choices,m.title,m.release);
    if(found!=null)for(TmdbPosters.Match record:records)if(record.url.equals(found.id)){match=record;break;}
   }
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
  // social thumbnail as the final poster.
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
 public PosterResult findPoster(String title,String release,String id,String sharedLink,String knownImdb){
  if(Thread.currentThread().isInterrupted()||title==null||title.trim().isEmpty())return NO_POSTER;
  String name=id+"_poster_v20_"+UUID.randomUUID();
  long primaryDeadline=System.currentTimeMillis()+18000L;
  List<ParallelLookup.Source<PosterResult>> sources=new ArrayList<>();
  if(sharedLink!=null&&MovieTitle.host(sharedLink).matches("(?:www\\.)?themoviedb\\.org"))sources.add(publish->{
   TmdbPosters.Match match=null;Document detail=null;
   if(sharedLink!=null&&MovieTitle.host(sharedLink).matches("(?:www\\.)?themoviedb\\.org")&&goodUrl(sharedLink))try{
    detail=publicImageResults(sharedLink);match=TmdbPosters.directMatch(detail,title,release);
   }catch(Exception ignored){}
   if(match==null){detail=null;match=catalogMatch(title,release);}
   if(match==null)return;
   // The primary card already has verified portrait artwork; no need
   // to wait for another network request before trying it.
   PosterResult card=downloadPosters(match.posters,name,PosterSearch.VERIFIED,primaryDeadline,3,false);
   if(!card.path.isEmpty()){publish.accept(card);return;}
   if(detail==null)detail=publicImageResults(match.url);
   publish.accept(downloadPosters(TmdbPosters.detailPosters(detail,match),name,PosterSearch.VERIFIED,primaryDeadline,3,false));
  });
  sources.add(publish->{
   Document search=publicImageResults(FilmGallery.rtSearchUrl(title));
   PosterResult card=downloadPosters(FilmGallery.rtSearchPosters(search,title,release),name,PosterSearch.VERIFIED,primaryDeadline,2,false);
   if(!card.path.isEmpty()){publish.accept(card);return;}
   for(String gallery:FilmGallery.rtLinks(search,title,release)){
    if(Thread.currentThread().isInterrupted()||System.currentTimeMillis()>primaryDeadline)return;
    try{
     PosterResult found=downloadPosters(FilmGallery.rtPagePosters(publicImageResults(gallery.replaceFirst("/pictures$","")),title,gallery),name,PosterSearch.VERIFIED,primaryDeadline,2,false);
     if(!found.path.isEmpty()){publish.accept(found);return;}
    }catch(Exception ignored){}
    if(System.currentTimeMillis()>primaryDeadline)break;
    PosterResult found=downloadPosters(FilmGallery.rtPagePosters(publicImageResults(gallery),title,gallery),name,PosterSearch.VERIFIED,primaryDeadline,2,false);
    if(!found.path.isEmpty()){publish.accept(found);return;}
   }
  });
  sources.add(publish->{
   LinkedHashSet<String> links=new LinkedHashSet<>();
   if(knownImdb!=null&&!knownImdb.isEmpty()&&goodUrl(knownImdb))links.add(knownImdb);
   if(sharedLink!=null&&!MovieTitle.searchLink(sharedLink)&&goodUrl(sharedLink))links.add(sharedLink);
   for(String link:links){
    if(Thread.currentThread().isInterrupted())return;
    try{Movie probe=new Movie();probe.title=title;probe.release=release;URLs imgs=new URLs();
     structured(get(link),probe,imgs,true);
     PosterResult found=downloadPosters(imgs.verifiedPosters,name,PosterSearch.VERIFIED,primaryDeadline,3,false);
     if(!found.path.isEmpty()){publish.accept(found);return;}
    }catch(Exception ignored){}
   }
  });
  sources.add(publish->{
   String year=PosterSearch.releaseYear(title,release),slug=URLEncoder.encode(PosterSearch.cleanTitle(title).replace(' ','_'),"UTF-8").replace("+","%20");
   LinkedHashSet<String> pages=new LinkedHashSet<>();
   if(sharedLink!=null&&sharedLink.contains("wikipedia.org/wiki/")&&goodUrl(sharedLink))pages.add(sharedLink);
   if(!year.isEmpty())pages.add("https://en.wikipedia.org/wiki/"+slug+"_("+year+"_film)");
   pages.add("https://en.wikipedia.org/wiki/"+slug+"_(film)");pages.add("https://en.wikipedia.org/wiki/"+slug);
   for(String page:pages){
    if(Thread.currentThread().isInterrupted()||System.currentTimeMillis()>primaryDeadline)return;
    try{PosterResult found=downloadPosters(PosterSearch.wikipediaCandidates(get(page),title,release),name,PosterSearch.VERIFIED,primaryDeadline,3,false);
     if(!found.path.isEmpty()){publish.accept(found);return;}
    }catch(Exception ignored){}
   }
  });
  sources.add(publish->{
   Document search=publicImageResults(FilmGallery.searchUrl(title));
   for(String gallery:FilmGallery.filmAffinityLinks(search,title,release)){
    if(Thread.currentThread().isInterrupted()||System.currentTimeMillis()>primaryDeadline)return;
    PosterResult found=downloadPosters(FilmGallery.filmAffinityPosters(publicImageResults(gallery),title,release),name,PosterSearch.VERIFIED,primaryDeadline,3,false);
    if(!found.path.isEmpty()){publish.accept(found);return;}
   }
  });
  PosterResult[] winner={NO_POSTER};
  ParallelLookup.collect(sources,18000,result->{if(result.path.isEmpty())return false;winner[0]=result;return true;});
  if(!winner[0].path.isEmpty()||Thread.currentThread().isInterrupted())return winner[0];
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
  try{byte[] data=downloadImage(url,referer);BitmapFactory.Options b=new BitmapFactory.Options();b.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,b);if(!PosterSearch.fallbackDimensions(b.outWidth,b.outHeight,false))return "";return saveBitmap(data,name,false);}catch(Exception e){return "";}
 }
 /** Every share source gets this same title/year-based enrichment. The
  * initial shared page can seed fields, but cannot exclude missing ratings,
  * runtimes or release dates from the standard public-page lookup. */
 // The official movie-only iTunes Search API returns structured facts in
 // one small response without relying on a site's changing HTML or JS.
 // Only use the movie record's poster artwork; never fetch preview media.
 private static final Map<String,AppleResponse> APPLE_CACHE=new LinkedHashMap<String,AppleResponse>(24,.75f,true){
  @Override protected boolean removeEldestEntry(Map.Entry<String,AppleResponse> eldest){return size()>24;}
 };
 private static final class AppleResponse{
  final List<CatalogMetadata.Entry> entries;final long expires;
  AppleResponse(List<CatalogMetadata.Entry> entries){this.entries=entries;expires=System.currentTimeMillis()+300000;}
 }
 static List<CatalogMetadata.Entry> appleEntries(String json)throws Exception{
  JSONArray results=new JSONObject(json).optJSONArray("results");
  List<CatalogMetadata.Entry> entries=new ArrayList<>();
  if(results==null)return entries;
  for(int i=0;i<results.length()&&i<200;i++){
   JSONObject item=results.optJSONObject(i);if(item==null||!"feature-movie".equals(item.optString("kind")))continue;
   String description=MovieDetails.synopsis(Jsoup.parse(item.optString("longDescription")).text());
   if(description.isEmpty())description=Jsoup.parse(item.optString("shortDescription")).text();
   entries.add(new CatalogMetadata.Entry(item.optString("trackId"),item.optString("trackName"),item.optString("kind"),
      item.optString("releaseDate"),description,item.optString("primaryGenreName"),
      item.optString("contentAdvisoryRating"),item.optLong("trackTimeMillis"),SuggestionPoster.apple(item.optString("artworkUrl100"))));
  }
  return entries;
 }
 public static void clearAppleCache(String title){
  synchronized(APPLE_CACHE){APPLE_CACHE.remove(CatalogMetadata.searchUrl(title));APPLE_CACHE.remove(CatalogMetadata.searchUrl(PosterSearch.metadataTitleKey(title)));}
 }
 private List<CatalogMetadata.Entry> appleLookup(String title)throws Exception{
  String url=CatalogMetadata.searchUrl(title);
  AppleResponse response;
  synchronized(APPLE_CACHE){response=APPLE_CACHE.get(url);}
  if(response==null||response.expires<System.currentTimeMillis()){
   byte[] json=NetworkSafety.download(url,"MarqueeCinema/3.2","application/json",1000000,3500);
   response=new AppleResponse(appleEntries(new String(json,"UTF-8")));
   synchronized(APPLE_CACHE){APPLE_CACHE.put(url,response);}
  }
  return response.entries;
 }
 private MovieDetails appleMetadata(String title,String release)throws Exception{
  CatalogMetadata.Entry result=CatalogMetadata.choose(appleLookup(title),title,release);
  String alternate=PosterSearch.metadataTitleKey(title);
  if(result==null&&!alternate.isEmpty()&&!alternate.equalsIgnoreCase(title))result=CatalogMetadata.choose(appleLookup(alternate),title,release);
  return result==null?new MovieDetails("",""):result.details();
 }
 private static JSONObject object(JSONObject parent,String key){
  JSONObject value=parent==null?null:parent.optJSONObject(key);return value==null?new JSONObject():value;
 }
 private MovieDetails imdbPageFacts(Document page,String title,String release){
  // IMDb's rendered title payload can include facts absent from JSON-LD.
  // Only parse the movie's own record, never recommendation cards.
  Element script=page.selectFirst("script#__NEXT_DATA__");
  if(script==null)return new MovieDetails("","");
  try{
   JSONObject payload=object(object(new JSONObject(script.data()),"props"),"pageProps");
   JSONObject main=object(payload,"mainColumnData"),top=object(payload,"aboveTheFoldData");
   String canonical=object(top,"titleText").optString("text",object(main,"titleText").optString("text"));
   String id=top.optString("id",main.optString("id"));
   String pageId=ScreeningIdentity.mediaId(page.location());
   if(!PosterSearch.metadataTitleEquals(title,canonical)||!pageId.equals("imdb:"+id))return new MovieDetails("","");
   JSONObject date=object(top,"releaseDate");if(date.length()==0)date=object(main,"releaseDate");
   int y=date.optInt("year",object(top,"releaseYear").optInt("year",object(main,"releaseYear").optInt("year")));
   String year=y>1800?String.valueOf(y):"";
   String expected=PosterSearch.releaseYear(title,release);
   if(year.isEmpty()||!expected.isEmpty()&&!year.equals(expected))return new MovieDetails("","");
   String full=year;
   int month=date.optInt("month"),day=date.optInt("day");
   if(month>0&&day>0)full=String.format(Locale.US,"%d-%02d-%02d",y,month,day);
   String plot=object(object(top,"plot"),"plotText").optString("plainText",object(object(main,"plot"),"plotText").optString("plainText"));
   String rating=object(top,"certificate").optString("rating",object(main,"certificate").optString("rating"));
   long seconds=object(top,"runtime").optLong("seconds",object(main,"runtime").optLong("seconds"));
   LinkedHashSet<String> genres=new LinkedHashSet<>();
   for(JSONObject record:new JSONObject[]{top,main})for(String key:new String[]{"titleGenres","genres"}){
    JSONArray list=object(record,key).optJSONArray("genres");
    if(list==null)continue;
    for(int i=0;i<list.length();i++){
     JSONObject g=list.optJSONObject(i);if(g==null)continue;
     String name=object(g,"genre").optString("text",g.optString("text",g.optString("name")));
     if(!name.isEmpty())genres.add(name);
    }
   }
   return new MovieDetails(MovieDetails.synopsis(plot),String.join(", ",genres),rating,seconds>0&&seconds<=59940?Long.toString(Math.round(seconds/60.0)):"",full);
  }catch(Exception invalid){return new MovieDetails("","");}
 }
 private MovieDetails imdbMetadata(String url,String title,String release)throws Exception{
  Document page=get(url);
  String requested=ScreeningIdentity.mediaId(url);
  if(requested.isEmpty()||!requested.equals(ScreeningIdentity.mediaId(page.location())))return new MovieDetails("","");
  Movie probe=new Movie();probe.title=title;probe.release=release;
  MovieDetails data=structured(page,probe,new URLs(),true)?detailsOf(probe):new MovieDetails("","");
  if(data.empty()){
   Movie canonical=new Movie();canonical.release=release;
   if(structured(page,canonical,new URLs(),false)&&PosterSearch.matchingYear(title,release,canonical.release))data=detailsOf(canonical);
  }
  return data.fillVerified(imdbPageFacts(page,title,release));
 }
 private void wikiMetadata(String title,String release,Consumer<MovieDetails> publish)throws Exception{
  String slug=URLEncoder.encode(PosterSearch.cleanTitle(title).replace(' ','_'),"UTF-8").replace("+","%20");
  String year=PosterSearch.releaseYear(title,release);
  LinkedHashSet<String> pages=new LinkedHashSet<>();
  if(!year.isEmpty())pages.add("https://en.wikipedia.org/wiki/"+slug+"_("+year+"_film)");
  pages.add("https://en.wikipedia.org/wiki/"+slug+"_(film)");
  pages.add("https://en.wikipedia.org/wiki/"+slug);
  for(String url:pages){
   if(Thread.currentThread().isInterrupted())return;
   try{
    Movie probe=new Movie();probe.title=title;probe.release=release;
    wiki(get(url),probe,new URLs(),false);
    MovieDetails data=detailsOf(probe);
    if(!data.description.isEmpty()||!data.genre.isEmpty()||!data.duration.isEmpty()||MovieDetails.fullRelease(data.release)){publish.accept(data);return;}
   }catch(Exception ignored){}
  }
 }
 public MovieDetails findMetadata(String title,String release,String sharedLink,String knownImdb,String knownTmdb,MovieDetails existing,Consumer<MovieDetails> progress){
  if(title==null||title.trim().isEmpty()||!existing.needsMore())return existing;
  MovieDetails remembered=FACTS.get(title,release,knownImdb,knownTmdb);
  final MovieDetails initial=remembered==null?existing:existing.fillVerified(remembered);
  if(!initial.sameAs(existing))progress.accept(initial);
  if(!initial.needsMore())return initial;
  List<ParallelLookup.Source<MovieDetails>> sources=new ArrayList<>();
  if(sharedLink!=null&&MovieTitle.host(sharedLink).equals("www.rottentomatoes.com")&&goodUrl(sharedLink))sources.add(publish->{
   MovieDetails data=MovieDetails.rottenTomatoes(publicImageResults(sharedLink),title,sharedLink);
   if(!PosterSearch.releaseYear("",data.release).isEmpty()&&PosterSearch.matchingYear(title,release,data.release))publish.accept(data);
  });
  if(knownImdb!=null&&ScreeningIdentity.mediaId(knownImdb).startsWith("imdb:"))sources.add(publish->{
   String term=title.replace("½"," 1/2");
   JSONObject response=wikiJson("https://www.wikidata.org/w/api.php?action=query&list=search&srnamespace=0&srlimit=15&format=json&srsearch="+encode(term+" haswbstatement:P345"));
   JSONArray hits=object(response,"query").optJSONArray("search");if(hits==null)return;
   List<String> ids=new ArrayList<>();
   for(int i=0;i<hits.length();i++){JSONObject hit=hits.optJSONObject(i);if(hit!=null&&hit.optString("title").matches("Q[0-9]+"))ids.add(hit.optString("title"));}
   for(MovieSuggestions.Option option:wikiEntityOptions(ids,wikiEntities(ids))){
    if(!ScreeningIdentity.mediaId(knownImdb).equals(ScreeningIdentity.mediaId(option.imdb))||!PosterSearch.matchingYear(title,release,option.year))continue;
    publish.accept(option.details);
    if(MovieTitle.host(option.link).equals("www.rottentomatoes.com")){
     MovieDetails data=MovieDetails.rottenTomatoes(publicImageResults(option.link),option.title,option.link);
     if(PosterSearch.releaseYear("",data.release).equals(option.year))publish.accept(data);
    }
    break;
   }
  });
  sources.add(publish->publish.accept(appleMetadata(title,release)));
  // Google, RT, IMDb and Wikipedia are independent. Every verified
  // response can fill a gap without waiting for another site's timeout.
  sources.add(publish->{
   Document search=get(GoogleMetadata.searchUrl(title,release));
   Movie probe=new Movie();probe.title=title;probe.release=release;
   google(search,probe,new URLs());publish.accept(detailsOf(probe));
   if(knownImdb==null||knownImdb.isEmpty()){
    String imdb=linkTo(search,"imdb.com","/title/tt[0-9]+/?");
    if(!imdb.isEmpty())publish.accept(imdbMetadata(imdb,title,release));
   }
  });
  if((knownTmdb!=null&&!knownTmdb.isEmpty())||(sharedLink!=null&&MovieTitle.host(sharedLink).matches("(?:www\\.)?themoviedb\\.org")))sources.add(publish->{
   TmdbPosters.Match match=null;Document detail=null;
   String direct=knownTmdb!=null&&!knownTmdb.isEmpty()?knownTmdb:sharedLink;
   if(direct!=null&&MovieTitle.host(direct).matches("(?:www\\.)?themoviedb\\.org")&&goodUrl(direct))try{
    detail=publicImageResults(direct);
    if(ScreeningIdentity.mediaId(direct).equals(ScreeningIdentity.mediaId(detail.location())))match=TmdbPosters.directMetadataMatch(detail,title,release);
   }catch(Exception ignored){}
   if(match==null){
    detail=null;match=TmdbPosters.metadataMatch(publicImageResults(TmdbPosters.searchUrl(title)),title,release);
    if(match==null){
     String alternative=PosterSearch.metadataTitleKey(title);
     if(!alternative.isEmpty()&&!alternative.equalsIgnoreCase(title))match=TmdbPosters.metadataMatch(publicImageResults(TmdbPosters.searchUrl(alternative)),title,release);
    }
   }
   if(match!=null&&PosterSearch.matchingYear(title,release,match.year)){
    publish.accept(new MovieDetails(match.overview,"","","",match.year));
    if(detail==null)detail=publicImageResults(match.url);
    publish.accept(TmdbPosters.detailMetadata(detail,match));
   }
  });
  sources.add(publish->{
   // Try the normal movie slug directly when the catalog search is blocked.
   LinkedHashSet<String> slugs=new LinkedHashSet<>();
   for(String name:new String[]{PosterSearch.cleanTitle(title).replace("½"," 12").replaceFirst("(?i)^(?:the|a|an) ",""),PosterSearch.cleanTitle(title).replace("½"," 1/2").replaceFirst("(?i)^(?:the|a|an) ",""),PosterSearch.cleanTitle(title),PosterSearch.metadataTitleKey(title)}){
    String slug=name.toLowerCase(Locale.ROOT).replaceAll("[’']","").replaceAll("[^a-z0-9]+","_").replaceAll("^_|_$","");
    if(!slug.isEmpty())slugs.add(slug);
   }
   for(String slug:slugs){
    if(Thread.currentThread().isInterrupted())return;
    try{
     String url="https://www.rottentomatoes.com/m/"+slug;
     MovieDetails data=MovieDetails.rottenTomatoes(publicImageResults(url),title,url);
     String expected=PosterSearch.releaseYear(title,release),actual=PosterSearch.releaseYear("",data.release);
     if(!expected.isEmpty()&&expected.equals(actual)&&!data.empty()){
      publish.accept(data);if(!data.needsMore())return;
     }
    }catch(Exception ignored){}
   }
   List<String> links=FilmGallery.rtLinks(publicImageResults(FilmGallery.rtSearchUrl(title)),title,release);
   if(links.size()==1){String url=links.get(0).replaceFirst("/pictures$","");
    publish.accept(MovieDetails.rottenTomatoes(publicImageResults(url),title,url));
   }
  });
  sources.add(publish->{
   String url=knownImdb;
   if(url==null||url.isEmpty()){
    ShareImport.Film found=findFilm(title,release);
    if(found==null||!PosterSearch.metadataTitleEquals(title,found.title))return;
    url="https://www.imdb.com/title/"+found.id+"/";
   }
   publish.accept(imdbMetadata(url,title,release));
  });
  sources.add(publish->wikiMetadata(title,release,publish));
  // Search Apple with verified release and alternate punctuation independently.
  sources.add(publish->{
   String alternate=title.replace("½"," 1/2").replaceAll("[–—]","-");
   for(String term:new LinkedHashSet<String>(Arrays.asList(title+" "+release,alternate))){
    try{publish.accept(CatalogMetadata.choose(appleLookup(term),title,release)==null?new MovieDetails("","","","",""):CatalogMetadata.choose(appleLookup(term),title,release).details());}catch(Exception ignored){}
   }
  });
  if(sharedLink!=null&&goodUrl(sharedLink)&&!MovieTitle.searchLink(sharedLink)&&!sharedLink.equals(knownImdb)
     &&!MovieTitle.host(sharedLink).matches("(?:www\\.)?themoviedb\\.org")){
   sources.add(publish->{
    Document page=get(sharedLink);Movie probe=new Movie();probe.title=title;probe.release=release;
    if(MovieTitle.host(sharedLink).endsWith("rottentomatoes.com"))publish.accept(MovieDetails.rottenTomatoes(page,title,sharedLink));
    else if(MovieTitle.host(sharedLink).endsWith("wikipedia.org")){wiki(page,probe,new URLs(),false);publish.accept(detailsOf(probe));}
    else if(structured(page,probe,new URLs(),true))publish.accept(detailsOf(probe));
   });
  }
  MovieDetails[] found={initial};
  ParallelLookup.collect(sources,25000,result->{
   // Cache only verified source data, never user-edited fields.
   FACTS.put(title,release,knownImdb,knownTmdb,result);
   MovieDetails next=found[0].fillVerified(result);
   if(!next.sameAs(found[0])){found[0]=next;progress.accept(next);}
   return !found[0].needsMore();
  });
  return found[0];
 }
 private Document publicImageResults(String url)throws IOException{
  String desktop="Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
  return safeDocument(url,desktop,4500000);
 }
 private long shortDeadline(long deadline,long duration){return Math.min(deadline,System.currentTimeMillis()+duration);}
 private byte[] downloadImage(String raw,String referer)throws IOException{
  String url=ArtworkSearch.resolve(referer==null||referer.isEmpty()?"https://www.google.com/":referer,raw);
  if(!ArtworkSearch.isImageUrl(url))throw new IOException("Not an image URL");
  if(url.startsWith("data:image/")){if(url.length()>15*1024*1024)throw new IOException("Image too large");return android.util.Base64.decode(url.substring(url.indexOf(",")+1),android.util.Base64.DEFAULT);}
  return NetworkSafety.download(url,UA,"image/avif,image/webp,image/png,image/jpeg,image/*;q=0.8",12*1024*1024,3500);
 }
 public String saveAutoImage(String url,String referer,String name,ArtworkSearch.Kind kind){
  try{byte[] data=downloadImage(url,referer);BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,bounds);
   if(kind!=ArtworkSearch.Kind.POSTER||!PosterSearch.fallbackDimensions(bounds.outWidth,bounds.outHeight,false))return "";
   return saveBitmap(data,name,false);
  }catch(Exception e){return "";}
 }
 public String saveImage(String url,String name,boolean landscape){return saveSelectedImage(url,"",name,landscape);}
 public String saveSelectedImage(String url,String referer,String name,boolean landscape){try{return saveBitmap(downloadImage(url,referer),name,landscape);}catch(Exception e){return "";}}
 public static byte[] readLimited(InputStream in,int max)throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>max)throw new IOException("Image too large");out.write(buf,0,n);}return out.toByteArray();}
 public String saveBitmap(byte[] data,String name,boolean landscape){
  try{BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,o);if(o.outWidth<80||o.outHeight<80||o.outWidth>16000||o.outHeight>16000||(long)o.outWidth*o.outHeight>100000000L)return "";if(landscape||o.outWidth>=o.outHeight)return "";
   o.inJustDecodeBounds=false;o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1800)o.inSampleSize*=2;Bitmap b=BitmapFactory.decodeByteArray(data,0,data.length,o);if(b==null)return "";ByteArrayOutputStream out=new ByteArrayOutputStream();try{if(!b.compress(Bitmap.CompressFormat.JPEG,92,out))return "";return ArtworkFiles.store(context,out.toByteArray()).getAbsolutePath();}finally{b.recycle();}
  }catch(Exception ignored){return "";}
 }
}
