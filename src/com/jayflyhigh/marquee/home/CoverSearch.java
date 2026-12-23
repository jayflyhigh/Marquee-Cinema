package com.jayflyhigh.marquee.home;

import org.jsoup.nodes.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;

/** Movie-shot-only cover policy. Never treats image-search query text or
 * landscape aspect ratio alone as evidence that an image is from a film. */
public final class CoverSearch {
 public static final int POLICY=2;
 public static boolean manual(String origin,String file){return "manual".equals(origin)||(file!=null&&file.contains("_cover_selected_"));}
 public static boolean usable(boolean exists,String origin,int policy,String file){
  return exists&&(manual(origin,file)||(("verified".equals(origin)||"google".equals(origin))&&policy>=1));
 }
 public static final class Candidate {
  public final String url,referer,label,source;
  public final int score;
  public Candidate(String url,String referer,String label,String source,int score){this.url=url;this.referer=referer;this.label=label;this.source=source;this.score=score;}
 }
 private static final Pattern JSON=Pattern.compile("\"([^\"]+)\"\\s*:\\s*\"((?:\\\\.|[^\\\"\\\\])*)\"");
 private static final Pattern FRAME=Pattern.compile("(?i)\\b(still[ -]?frames?|film[ -]?stills?|movie[ -]?stills?|trailer[ -]?(?:stills?|frames?|screenshots?|screencaps?|screen[ -]?grabs?)|official[ -]?stills?|production[ -]?stills?|film[ -]?(?:frames?|screenshots?|screencaps?|shots?)|movie[ -]?(?:frames?|screenshots?|screencaps?|shots?)|screen[ -]?grabs?|screencaps?|screenshots? from (?:the )?(?:film|movie|trailer)|(?:still|frame|shot|scene) from (?:the )?(?:film|movie|trailer)|(?:film|movie|trailer) scene|stills gallery|gallery of stills)\\b");
 private static final Pattern REJECT=Pattern.compile("(?i)\\b(poster|posters|wallpaper|key art|fan[ -]?art|fan[ -]?made|concept art|artwork|illustration|drawing|painting|ai[ -]?generated|comic (?:book|cover|panel)|album cover|soundtrack|book cover|dvd cover|blu[ -]?ray cover|video thumbnail|trailer thumbnail|reaction video|youtube thumbnail|logo|favicon|icon|tagline|banner|billboard|headshot|cast portrait|cast photo|actor portrait|actor photo|premiere|red carpet|press conference|photoshoot|photo shoot|behind[ -]the[ -]scenes|on[ -]set|set photo|paparazzi|cosplay|stock (?:photo|image|picture)|royalty[ -]free|wildlife|nature photography|macro photography|spider species|actual spider|real spider|spider web|spider in web|spider in its web|jumping spider|house spider|wolf spider|spider silk|tarantula|arachnid|invertebrate|spider bite|insect macro|coloring page|merchandise|action figure|toy)\\b");
 private static final Pattern IMDB=Pattern.compile("(?i)(?:https?://(?:www\\.|m\\.)?imdb\\.com)?/title/(tt\\d{5,12})(?:/|[?&]|$)");
 private static String clean(String s){return (s==null?"":s).toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+"," ").trim().replaceAll(" +"," ");}
 private static String safe(String s){return s==null?"":s;}
 private static String domain(String s){try{return new URL(s).getHost().toLowerCase(Locale.ROOT);}catch(Exception e){return "";}}
 private static String path(String s){try{return URLDecoder.decode(new URL(s).getPath(),"UTF-8").replace('_',' ').replace('-',' ');}catch(Exception ignored){return "";}}
 private static boolean host(String url,String host){String d=domain(url);return d.equals(host)||d.endsWith("."+host);}
 public static boolean movieAliasMatches(String expected,String actual){
  if(PosterSearch.exactMovieTitle(expected,actual))return true;
  String e=clean(PosterSearch.cleanTitle(expected)),a=PosterSearch.cleanTitle(actual);
  // Permit a meaningful subtitle only when a source independently verifies
  // the full movie name, e.g. Brand New Day -> Spider-Man: Brand New Day.
  if(e.length()<8||e.split(" ").length<2)return false;
  int colon=a.lastIndexOf(':');return colon>0&&e.equals(clean(a.substring(colon+1)));
 }
 private static boolean titleIn(String title,String evidence){return PosterSearch.titleEvidence(title,evidence);}
 private static boolean yearOk(String title,String release,String evidence){
  String year=PosterSearch.releaseYear(title,release);if(year.isEmpty())return true;
  String plain=PosterSearch.cleanTitle(title);
  Matcher m=Pattern.compile("(?i)"+Pattern.quote(plain)+"\\s*[-–:]?\\s*\\(?((?:19|20)\\d{2})\\)?").matcher(evidence);
  while(m.find())if(!year.equals(m.group(1)))return false;return true;
 }
 private static boolean badHost(String url){String h=domain(url);return h.matches(".*(?:pexels|pixabay|unsplash|shutterstock|istockphoto|dreamstime|publicdomainpictures|pxhere|freepik|a-z-animals|australiangeographic|spiderzoon|pinterest|deviantart|artstation|redbubble|etsy)\\.(?:com|net|org|io)(?:\\..*)?$");}
 private static boolean stillGallery(String source){
  String d=domain(source),p=path(source).toLowerCase(Locale.ROOT);
  return host(source,"moviestillsdb.com")||host(source,"film-grab.com")||host(source,"filmgrab.com")||host(source,"screenmusings.org")||
    host(source,"filmaffinity.com")&&p.contains("movieimage")||
    host(source,"imdb.com")&&p.contains("mediaviewer");
 }
 private static boolean explicitFrame(String text){return FRAME.matcher(safe(text)).find();}
 private static boolean rejected(String text){return REJECT.matcher(safe(text)).find();}
 public static String query(String title,String release,boolean trailer){
  String year=PosterSearch.releaseYear(title,release);
  return "\""+PosterSearch.cleanTitle(title)+"\""+(year.isEmpty()?"":" "+year)+(trailer?" movie official trailer screenshot frame":" movie film still frame screenshot");
 }
 public static String imageUrl(boolean bing,String title,String release,boolean trailer){return PosterSearch.searchUrl(bing,query(title,release,trailer));}
 public static String imdbGallery(String link){
  Matcher m=IMDB.matcher(safe(link));if(!m.find())return "";
  return "https://www.imdb.com/title/"+m.group(1)+"/mediaindex/?contentTypes=still_frame";
 }
 private static boolean specificImdb(String url){return host(url,"imdb.com")&&IMDB.matcher(url).find();}
 public static String imdbId(String link){Matcher m=IMDB.matcher(safe(link));return m.find()?m.group(1):"";}
 private static Map<String,String> fields(String raw){Map<String,String> map=new HashMap<>();Matcher m=JSON.matcher(raw);while(m.find())map.put(m.group(1),ArtworkSearch.decodeJsonString(m.group(2)));return map;}
 private static String param(String url,String key){try{String q=new URI(url).getRawQuery();if(q==null)return "";for(String part:q.split("&")){int i=part.indexOf('=');if(i>=0&&URLDecoder.decode(part.substring(0,i),"UTF-8").equals(key))return URLDecoder.decode(part.substring(i+1),"UTF-8");}}catch(Exception ignored){}return "";}
 private static String unwrapped(String href){
  String target=param(href,"url");if(target.isEmpty())target=param(href,"q");if(target.startsWith("https://"))return target;return href;
 }
 private static void add(Map<String,Candidate> map,Candidate c){if(c==null)return;Candidate old=map.get(c.url);if(old==null||c.score>old.score)map.put(c.url,c);}
 public static List<Candidate> rank(Collection<Candidate> candidates){Map<String,Candidate> map=new LinkedHashMap<>();for(Candidate c:candidates)add(map,c);ArrayList<Candidate> out=new ArrayList<>(map.values());out.sort((a,b)->Integer.compare(b.score,a.score));return out;}
 private static String label(Element e){return e==null?"":PosterSearch.usefulLabel(e.attr("alt"))+" "+PosterSearch.usefulLabel(e.attr("title"))+" "+PosterSearch.usefulLabel(e.attr("aria-label"));}
 private static Candidate scored(String raw,String base,String title,String release,String label,String source,String original,boolean full){
  if(raw==null||raw.trim().isEmpty())return null;String url=ArtworkSearch.resolve(base,raw);if(!ArtworkSearch.isImageUrl(url))return null;
  String imgPath=path(original),media=path(url),sourcePath=path(source),context=label+" "+sourcePath+" "+imgPath+" "+media;
  if(badHost(url)||badHost(original)||badHost(source)||domain(source).contains("google.")||domain(source).contains("bing.")||rejected(context)||!titleIn(title,context)||!yearOk(title,release,label))return null;
  // The search engine's prefabricated alt (which repeats the whole query)
  // has already been removed. Require an actual still/frame description.
  boolean evidenced=explicitFrame(label+" "+imgPath+" "+media);
  boolean typedGallery=stillGallery(source)&&(explicitFrame(sourcePath+" "+label)||Pattern.compile("(?i)\\bstills?\\b").matcher(label).find());
  if(!evidenced&&!typedGallery)return null;
  int score=80+(typedGallery?40:0)+(explicitFrame(imgPath)?18:0)+(full?6:0);
  if(!PosterSearch.releaseYear(title,release).isEmpty()&&context.contains(PosterSearch.releaseYear(title,release)))score+=10;
  if(label.toLowerCase(Locale.ROOT).contains("still frame"))score+=8;
  return new Candidate(url,base,label,source,score);
 }
 private static void image(Map<String,Candidate> map,String base,Element img,String title,String release,String evidence,String source,String original){
  if(img==null)return;for(String attr:new String[]{"data-iurl","data-ou","data-original","data-lazy-src","data-src","src"})add(map,scored(img.attr(attr),base,title,release,evidence,source,original,attr.startsWith("data-o")||attr.equals("data-iurl")));
 }
 public static List<Candidate> searchCandidates(Document doc,String title,String release){
  String base=doc.location().isEmpty()?doc.baseUri():doc.location();Map<String,Candidate> map=new LinkedHashMap<>();
  for(Element a:doc.select("a[m], [data-m], [data-metadata]")){
   Map<String,String> m=fields(a.hasAttr("m")?a.attr("m"):a.hasAttr("data-m")?a.attr("data-m"):a.attr("data-metadata"));
   Element img=a.selectFirst("img");String evidence=PosterSearch.usefulLabel(m.getOrDefault("t",""))+" "+PosterSearch.usefulLabel(m.getOrDefault("title",""))+" "+label(a)+" "+label(img);
   String source=m.getOrDefault("purl",m.getOrDefault("pageUrl","")),original=m.getOrDefault("murl","");
   add(map,scored(original,base,title,release,evidence,source,original,true));add(map,scored(m.get("turl"),base,title,release,evidence,source,original,false));image(map,base,img,title,release,evidence,source,original);
  }
  for(Element a:doc.select("a[href*='imgres'],a[href*='imgurl=']")){
   Element img=a.selectFirst("img");String href=a.absUrl("href"),original=param(href,"imgurl"),source=param(href,"imgrefurl"),evidence=label(a)+" "+label(img);
   add(map,scored(original,base,title,release,evidence,source,original,true));add(map,scored(param(href,"tbnurl"),base,title,release,evidence,source,original,false));image(map,base,img,title,release,evidence,source,original);
  }
  for(Element img:doc.select("img[alt],img[title],img[data-iurl]")){
   // Do not re-evaluate a structured result after dropping its original title, year or domain evidence.
   if(img.closest("a[m], [data-m], [data-metadata], a[href*=imgres], a[href*='imgurl=']")!=null)continue;
   Element parent=img.closest("a[href]");String source=parent==null?"":unwrapped(parent.absUrl("href"));
   image(map,base,img,title,release,label(img),source,img.attr("data-iurl"));
  }
  // Do not scoop up unlabeled gstatic/Bing thumbnails or arbitrary script images.
  return rank(map.values());
 }
 private static String base(Document d){return d.location().isEmpty()?d.baseUri():d.location();}
 private static boolean pageMatches(Document d,String title,String release){
  String pageTitle=d.title();
  if(!yearOk(title,release,pageTitle))return false;
  if(host(base(d),"imdb.com")){
   String pageMovie=pageTitle.replaceFirst("(?i)\\s*[-–|]\\s*(?:photos|photo gallery|images|media index).*","").replaceFirst("(?i)\\s*[-–|]\\s*IMDb$","");
   if(movieAliasMatches(title,pageMovie))return true;
  }else if(titleIn(title,pageTitle))return true;
  for(Element e:d.select("h1,h2,[data-testid=hero__pageTitle]"))if(movieAliasMatches(title,e.text())&&yearOk(title,release,e.text()))return true;
  return false;
 }
 private static String imdbOriginal(String url){
  if(!host(url,"media-amazon.com")&&!host(url,"imdb.com"))return url;
  // Use the public gallery image's uncropped original-size CDN variant.
  try{URL u=new URL(url);String p=u.getPath();int v=p.indexOf("._V1_");if(v>=0&&p.endsWith(".jpg"))return u.getProtocol()+"://"+u.getHost()+p.substring(0,v)+"._V1_.jpg";}catch(Exception ignored){}return url;
 }
 private static void galleryImage(Map<String,Candidate> map,Element img,String base,String evidence){
  if(img==null)return;
  for(String attr:new String[]{"data-src","data-original","src"}){
   String raw=img.attr(attr);if(raw.isEmpty())continue;String url=ArtworkSearch.resolve(base,raw);
   if(ArtworkSearch.isImageUrl(url)&&!badHost(url)&&!rejected(evidence+" "+path(url))){
    String original=imdbOriginal(url);add(map,new Candidate(original,base,evidence,base,202));add(map,new Candidate(url,base,evidence,base,190));
   }
  }
  String set=img.attr("srcset");if(!set.startsWith("data:"))for(String part:set.split(",")){
   String v=part.trim();if(v.isEmpty())continue;String url=ArtworkSearch.resolve(base,v.split("\\s+")[0]);if(ArtworkSearch.isImageUrl(url)&&!badHost(url)&&!rejected(evidence+" "+path(url)))add(map,new Candidate(url,base,evidence,base,185));
  }
 }
 /** An IMDb title-specific photo gallery filtered to Still Frame is stronger
  * evidence than an ordinary image search. Never use unfiltered galleries. */
 public static List<Candidate> imdbFrames(Document doc,String title,String release){
  String base=base(doc);Map<String,Candidate> map=new LinkedHashMap<>();String id=imdbId(base);
  if(!specificImdb(base)||!path(base).contains("mediaindex")||!"still_frame".equals(param(base,"contentTypes"))||!pageMatches(doc,title,release)||id.isEmpty())return new ArrayList<>();
  // A filter URL that redirects to an unfiltered page is rejected by the check above.
  for(Element a:doc.select("a[href*='/mediaviewer/']")){
   String href=a.absUrl("href"),mid=imdbId(href);if(!mid.isEmpty()&&!id.equals(mid))continue;
   Element img=a.selectFirst("img");String evidence=label(a)+" "+label(img);
   if(img==null||rejected(evidence)||!titleIn(title,evidence))continue;
   galleryImage(map,img,base,"Verified movie still-frame gallery "+evidence);
  }
  return rank(map.values());
 }
 /** Exact movie page with image-level evidence, such as a still caption or
  * a source that explicitly labels each image "Stills". No generic og:image. */
 public static List<Candidate> pageCandidates(Document doc,String title,String release){
  String base=base(doc);List<Candidate> imdb=imdbFrames(doc,title,release);if(!imdb.isEmpty())return imdb;
  if(host(base,"imdb.com")||domain(base).contains("google.")||domain(base).contains("bing.")||badHost(base)||!pageMatches(doc,title,release))return Collections.emptyList();
  Map<String,Candidate> map=new LinkedHashMap<>();
  for(Element img:doc.select("img")){
   Element figure=img.closest("figure");Element caption=figure==null?null:figure.selectFirst("figcaption");String evidence=label(img)+(caption==null?"":" "+caption.text());
   String raw=img.attr("src"),path=path(ArtworkSearch.resolve(base,raw));
   boolean specific=explicitFrame(evidence+" "+path);
   // FilmAffinity uses a dedicated still-image page and an exact-alt
   // "<movie title> - Stills" instead of the phrase "film still".
   if(host(base,"filmaffinity.com")&&path(base).contains("movieimage")&&titleIn(title,evidence)&&evidence.toLowerCase(Locale.ROOT).contains("stills"))specific=true;
   if(!specific||rejected(evidence+" "+path)||(!titleIn(title,evidence+" "+path)&&!pageMatches(doc,title,release)))continue;
   galleryImage(map,img,base,evidence);
  }
  return rank(map.values());
 }
 public static List<String> galleryLinks(Document doc,String title){
  LinkedHashSet<String> links=new LinkedHashSet<>();
  for(Element a:doc.select("a[href]")){
   String url=unwrapped(a.absUrl("href")),e=a.text()+" "+label(a)+" "+path(url);
   if(specificImdb(url)&&(titleIn(title,e)||a.text().isEmpty())){String gallery=imdbGallery(url);if(!gallery.isEmpty())links.add(gallery);}
   else if((host(url,"moviestillsdb.com")||host(url,"filmaffinity.com")||host(url,"film-grab.com")||host(url,"filmgrab.com")||host(url,"screenmusings.org"))&&titleIn(title,e))links.add(url.split("#")[0]);
  }
  return new ArrayList<>(links);
 }
}
