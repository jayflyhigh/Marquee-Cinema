package com.jayflyhigh.marquee.home;

import org.jsoup.nodes.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;

/** Official-poster-first policy, independent of the cover-photo pipeline. */
public final class PosterSearch {
 public static final int POLICY=3,FALLBACK=1,LIKELY_OFFICIAL=2,VERIFIED=3;
 public static final class Candidate {
  public final String url,referer,label,source;
  public final int tier,score;
  public Candidate(String url,String referer,String label,String source,int tier,int score){this.url=url;this.referer=referer;this.label=label;this.source=source;this.tier=tier;this.score=score;}
 }
 private static final Pattern JSON=Pattern.compile("\"([^\"]+)\"\\s*:\\s*\"((?:\\\\.|[^\\\"\\\\])*)\"");
 private static final Pattern YEAR=Pattern.compile("\\b((?:19|20)\\d{2})\\b");
 private static final Pattern VARIANT=Pattern.compile("\\b(fan[- ]?(?:art|made)|concept art|unofficial|custom poster|ai[- ]generated|alternative poster|alternate poster|minimalist|character poster|character art|teaser poster|teaser art|dvd|blu[- ]?ray|steelbook|wallpaper|collage|set photo|behind the scenes|screenshot|headshot|cast photo|actor photo|profile picture|logo|icon|soundtrack|album cover|book cover|toy|action figure|trading card|game cover|comic cover)\\b",Pattern.CASE_INSENSITIVE);
 private static String clean(String s){
  String normalized=java.text.Normalizer.normalize(s==null?"":s,java.text.Normalizer.Form.NFKD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT);
  return normalized.replace("&"," and ").replaceAll("[’']","").replaceAll("[^\\p{L}\\p{N}]+"," ").trim().replaceAll(" +"," ");
 }
 // Only explicitly parenthesized years are unambiguously metadata.
 public static String cleanTitle(String s){return (s==null?"":s).trim().replaceFirst("(?i)\\s*\\((?:(?:19|20)\\d{2}\\s*)?(?:film|movie|tv (?:series|show))\\)\\s*$","").replaceFirst("\\s*\\((?:19|20)\\d{2}\\)\\s*$","").trim();}
 public static String releaseYear(String title,String release){Matcher m=YEAR.matcher(release==null?"":release);if(m.find())return m.group();m=Pattern.compile("\\s*\\(((?:19|20)\\d{2})(?:\\s+(?:film|movie|tv series))?\\)\\s*$",Pattern.CASE_INSENSITIVE).matcher(title==null?"":title);return m.find()?m.group(1):"";}
 public static boolean exactMovieTitle(String expected,String actual){String a=clean(cleanTitle(expected)),b=clean(cleanTitle(actual));return !a.isEmpty()&&a.equals(b);}
 public static boolean catalogTitleEquals(String expected,String actual){
  if(exactMovieTitle(expected,actual))return true;
  String a=clean(cleanTitle(expected)),b=clean(cleanTitle(actual));
  if(a.isEmpty()||b.isEmpty())return false;
  // Leading articles occasionally appear at the end in catalog labels.
  String trailing=clean(cleanTitle(actual).replaceFirst("(?i)^(.*),\\s*(the|a|an)$","$2 $1"));
  return a.equals(trailing);
 }
 public static String metadataTitleKey(String title){
  String value=cleanTitle(title).replaceFirst("(?i)^(.*),\\s*(the|a|an)$","$2 $1");
  value=value.replaceAll("(?i)1\\s*1\\s*[/⁄]\\s*2|1\\s*½|1\\s*[/⁄]\\s*2|1\\.5|one and a half"," oneandhalf ");
  return clean(value).replaceFirst("^dr seuss(?:s)? ","").replaceFirst("^(?:the|a|an) ","");
 }
 public static boolean metadataTitleEquals(String a,String b){
  String key=metadataTitleKey(a);return !key.isEmpty()&&key.equals(metadataTitleKey(b));
 }
 public static boolean titleEvidence(String expected,String label){String title=clean(cleanTitle(expected)),text=clean(label);return !title.isEmpty()&&(" "+text+" ").contains(" "+title+" ");}
 private static boolean yearConflict(String title,String year,String description){
  if(year.isEmpty())return false;
  Matcher explicit=Pattern.compile("(?:^| )"+Pattern.quote(clean(cleanTitle(title)))+" ((?:19|20)\\d{2})(?: |$)").matcher(clean(description));
  while(explicit.find())if(!year.equals(explicit.group(1)))return true;
  return false;
 }
 private static String domain(String url){try{return new URL(url).getHost().toLowerCase(Locale.ROOT);}catch(Exception e){return "";}}
 private static boolean hostIs(String host,String name){return host.equals(name)||host.endsWith("."+name);}
 private static boolean trusted(String source){
  String h=domain(source);return hostIs(h,"imdb.com")||hostIs(h,"wikipedia.org")||hostIs(h,"themoviedb.org")||hostIs(h,"impawards.com")||hostIs(h,"movieposterdb.com")||hostIs(h,"cinematerial.com")||hostIs(h,"rottentomatoes.com")||hostIs(h,"letterboxd.com")||hostIs(h,"disney.com")||hostIs(h,"marvel.com")||hostIs(h,"warnerbros.com")||hostIs(h,"universalpictures.com")||hostIs(h,"paramount.com")||hostIs(h,"sonypictures.com")||hostIs(h,"lionsgate.com")||hostIs(h,"a24films.com");
 }
 private static boolean strongPoster(String label){return Pattern.compile("\\b(?:official|theatrical|release|one[- ]sheet|original)\\b",Pattern.CASE_INSENSITIVE).matcher(label).find()&&label.toLowerCase(Locale.ROOT).contains("poster");}
 private static boolean posterWord(String label){return Pattern.compile("\\b(?:poster|one[- ]sheet)\\b",Pattern.CASE_INSENSITIVE).matcher(label).find();}
 private static boolean unrelated(String label){return Pattern.compile("\\b(?:logo|favicon|icon|headshot|profile picture|actor photo|cast photo|soundtrack|album cover|book cover|action figure|trading card|game cover|comic cover)\\b",Pattern.CASE_INSENSITIVE).matcher(label).find();}
 public static String usefulLabel(String alt){
  String value=alt==null?"":alt.trim();
  return value.matches("(?is)^(?:image (?:result|results|search) for|images (?:of|for)|search result for|results for|search images for|image search for|view image|image thumbnail|thumbnail).*")?"":value;
 }
 private static String readable(String url){try{return URLDecoder.decode(url==null?"":url,"UTF-8");}catch(Exception ignored){return url==null?"":url;}}
 private static String mediaPath(String url){try{return readable(new URL(url).getPath());}catch(Exception ignored){return "";}}
 private static Candidate scored(String raw,String base,String title,String year,String label,String source,boolean original){
  if(raw==null||raw.trim().isEmpty())return null;
  String url=ArtworkSearch.resolve(base,raw);if(!ArtworkSearch.isImageUrl(url))return null;
  String media=mediaPath(url).replace('_',' ').replace('-',' '),context=label+" "+mediaPath(source)+" "+media;
  if(unrelated(label+" "+media+" "+mediaPath(source))||!titleEvidence(title,context)||yearConflict(title,year,label)||yearConflict(title,year,mediaPath(source).replace('_',' ').replace('-',' ')))return null;
  boolean artHost=domain(source).matches(".*(?:deviantart|artstation|redbubble|etsy|pinterest)\\.com$")||domain(url).matches(".*(?:deviantart|artstation|redbubble|etsy|pinterest)\\.(?:com|net)$");
  boolean variant=artHost||VARIANT.matcher(label+" "+media).find(),poster=posterWord(label)||posterWord(media),auth=strongPoster(label),known=trusted(source);
  // Never infer official artwork merely from a portrait-shaped bitmap or
  // an unlabeled search result. A movie match and explicit poster evidence
  // must be present; variants cannot qualify as the regular poster.
  int tier=!variant&&poster&&(auth||known)?LIKELY_OFFICIAL:FALLBACK;
  int score=30+(poster?25:0)+(auth?40:0)+(known?22:0)+(!year.isEmpty()&&context.contains(year)?10:0)+(original?3:0)-(variant?35:0);
  if(label.toLowerCase(Locale.ROOT).contains("theatrical release poster"))score+=15;
  if(artHost)score-=25;
  if(label.toLowerCase(Locale.ROOT).contains("fan made")||label.toLowerCase(Locale.ROOT).contains("fan art"))score-=20;
  return new Candidate(url,base,label,source,tier,score);
 }
 private static void add(Map<String,Candidate> map,Candidate c){if(c==null)return;Candidate prior=map.get(c.url);if(prior==null||prior.tier<c.tier||prior.tier==c.tier&&prior.score<c.score)map.put(c.url,c);}
 private static Map<String,String> fields(String raw){Map<String,String> out=new HashMap<>();Matcher m=JSON.matcher(raw);while(m.find())out.put(m.group(1),ArtworkSearch.decodeJsonString(m.group(2)));return out;}
 private static String query(String url,String key){try{String q=new URI(url).getRawQuery();if(q==null)return "";for(String v:q.split("&")){int i=v.indexOf('=');if(i>=0&&URLDecoder.decode(v.substring(0,i),"UTF-8").equals(key))return URLDecoder.decode(v.substring(i+1),"UTF-8");}}catch(Exception ignored){}return "";}
 private static void image(Map<String,Candidate> out,Element img,String base,String title,String year,String label,String source){
  for(String attr:new String[]{"data-iurl","data-ou","data-original","data-lazy-src","data-current-src","data-src","src"})add(out,scored(img.attr(attr),base,title,year,label,source,attr.equals("data-iurl")||attr.equals("data-ou")||attr.equals("data-original")));
 }
 public static List<Candidate> rank(List<Candidate> all){Map<String,Candidate> unique=new LinkedHashMap<>();for(Candidate c:all)add(unique,c);ArrayList<Candidate> out=new ArrayList<>(unique.values());out.sort((a,b)->{int t=Integer.compare(b.tier,a.tier);return t!=0?t:Integer.compare(b.score,a.score);});return out;}
 public static List<Candidate> searchCandidates(Document doc,String title,String release){
  String base=doc.location().isEmpty()?doc.baseUri():doc.location(),year=releaseYear(title,release);
  Map<String,Candidate> out=new LinkedHashMap<>();
  for(Element a:doc.select("a[m], [data-m], [data-metadata]")){
   Map<String,String> info=fields(a.hasAttr("m")?a.attr("m"):a.hasAttr("data-m")?a.attr("data-m"):a.attr("data-metadata"));
   String label=usefulLabel(info.getOrDefault("t",""))+" "+usefulLabel(info.getOrDefault("title",""))+" "+usefulLabel(a.attr("aria-label"))+" "+usefulLabel(a.attr("title"));
   Element img=a.selectFirst("img");if(img!=null)label+=" "+usefulLabel(img.attr("alt"));
   String source=info.getOrDefault("purl",info.getOrDefault("pageUrl",""));
   // Prefer original artwork for a high-quality poster, then its cached thumb.
   String original=info.get("murl"),thumb=info.get("turl");
   // Keep original URL context for cached copies where the URL is opaque.
   String evidence=label+" "+mediaPath(original).replace('_',' ').replace('-',' ');
   add(out,scored(original,base,title,year,evidence,source,true));add(out,scored(thumb,base,title,year,evidence,source,false));add(out,scored(info.get("mediaUrl"),base,title,year,evidence,source,true));if(img!=null)image(out,img,base,title,year,evidence,source);
  }
  for(Element a:doc.select("a[href*='imgres'], a[href*='imgurl=']")){
   Element img=a.selectFirst("img");String original=query(a.absUrl("href"),"imgurl"),source=query(a.absUrl("href"),"imgrefurl");
   String label=usefulLabel(a.attr("title"))+" "+usefulLabel(a.attr("aria-label"))+" "+(img==null?"":usefulLabel(img.attr("alt")))+" "+mediaPath(original).replace('_',' ').replace('-',' ');
   add(out,scored(original,base,title,year,label,source,true));add(out,scored(query(a.absUrl("href"),"tbnurl"),base,title,year,label,source,false));if(img!=null)image(out,img,base,title,year,label,source);
  }
  for(Element img:doc.select("img[alt],img[title],img[data-iurl]")){
   String label=usefulLabel(img.attr("alt"))+" "+usefulLabel(img.attr("title"))+" "+usefulLabel(img.attr("data-context"));
   Element parent=img.closest("a[href]");String source=img.attr("data-source");if(source.isEmpty())source=parent==null?"":parent.absUrl("href");image(out,img,base,title,year,label,source);
  }
  return rank(new ArrayList<>(out.values()));
 }
 public static Candidate verified(String url,String referer,String label,int score){
  if(url==null||url.trim().isEmpty())return null;
  String resolved=ArtworkSearch.resolve(referer,url);return ArtworkSearch.isImageUrl(resolved)?new Candidate(resolved,referer,label,referer,VERIFIED,score):null;
 }
 public static boolean matchingYear(String title,String release,String actual){
  String expected=releaseYear(title,release);if(expected.isEmpty()||actual==null||actual.trim().isEmpty())return true;
  Matcher m=YEAR.matcher(actual);boolean found=false;while(m.find()){found=true;if(expected.equals(m.group(1)))return true;}return !found;
 }
 /** Primary artwork in an exact, actual film article, not an arbitrary wiki image. */
 public static List<Candidate> wikipediaCandidates(Document doc,String title,String release){
  List<Candidate> result=new ArrayList<>();String base=doc.location().isEmpty()?doc.baseUri():doc.location();
  if(!hostIs(domain(base),"wikipedia.org"))return result;
  Element box=doc.selectFirst("table.infobox");if(box==null)return result;
  Element h=doc.selectFirst("h1");Element caption=box.selectFirst("th.infobox-above,caption");
  String actual=h==null?"":h.text(),boxTitle=caption==null?"":caption.text();
  if(!exactMovieTitle(title,actual)&&!exactMovieTitle(title,boxTitle))return result;
  String lower=box.text().toLowerCase(Locale.ROOT);
  if(!(lower.contains("directed by")&&(lower.contains("release date")||lower.contains("running time")||lower.contains("distributed by")||lower.contains("starring"))))return result;
  String date="";
  for(Element tr:box.select("tr")){Element th=tr.selectFirst("th");if(th!=null&&th.text().toLowerCase(Locale.ROOT).contains("release date")){Element td=tr.selectFirst("td");if(td!=null)date+=" "+td.text();}}
  if(!matchingYear(title,release,date))return result;
  for(Element img:box.select("td.infobox-image img, .infobox-image img")){
   Element cell=img.closest("td");String label=(cell==null?"":cell.text())+" "+img.attr("alt");boolean variant=VARIANT.matcher(label).find();
   if(variant||unrelated(label))continue;
   // The main image of a matched film infobox is its primary artwork. A
   // theatrical-release caption is the strongest signal; never use other rows.
   int score=strongPoster(label)?160:posterWord(label)?135:110;
   for(String attr:new String[]{"data-src","src"}){Candidate c=verified(img.attr(attr),base,label,score);if(c!=null)result.add(c);}
   String ss=img.attr("srcset");if(!ss.startsWith("data:"))for(String part:ss.split(",")){String v=part.trim();if(!v.isEmpty()){Candidate c=verified(v.split("\\s+")[0],base,label,score+2);if(c!=null)result.add(c);}}
  }
  return rank(result);
 }
 public static String officialQuery(String title,String release){String y=releaseYear(title,release);return "\""+cleanTitle(title)+"\""+(y.isEmpty()?"":" "+y)+" official theatrical release movie poster";}
 public static String fallbackQuery(String title,String release){String y=releaseYear(title,release);return "\""+cleanTitle(title)+"\""+(y.isEmpty()?"":" "+y)+" movie image poster";}
 public static String searchUrl(boolean bing,String query){try{return (bing?"https://www.bing.com/images/search?q=":"https://www.google.com/search?udm=2&q=")+URLEncoder.encode(query,"UTF-8");}catch(Exception e){return "";}}

 public static String broadQuery(String title,String release,boolean includeYear){
  String y=releaseYear(title,release);return cleanTitle(title)+(includeYear&&!y.isEmpty()?" "+y:"")+" movie poster";
 }
 public static List<Candidate> broadCandidates(Document doc,String title,String release){
  List<Candidate> out=new ArrayList<>();for(Candidate c:searchCandidates(doc,title,release)){
   String context=c.label+" "+mediaPath(c.source)+" "+mediaPath(c.url);
   if((domain(c.source)+" "+domain(c.url)).matches("(?i).*(?:pexels|pixabay|unsplash|shutterstock|istockphoto|dreamstime|freepik|a-z-animals)\\.(?:com|net|org|io).*"))continue;
   if(context.matches("(?is).*\\b(?:stock photo|stock image|wildlife|nature photography|spider species|real spider|tarantula|merchandise|cosplay|celebrity portrait|paparazzi)\\b.*"))continue;
   String normalized=clean(cleanTitle(title));
   if(normalized.length()<=3&&!posterWord(context)&&!trusted(c.source))continue;
   out.add(c);
  }return rank(out);
 }
 /** Small search-result portraits can still be useful if a full-size
  * verified poster is inaccessible. Wider images are a lower tier. */
 public static boolean fallbackDimensions(int width,int height,boolean allowWide){
  if(width<80||height<95)return false;double ratio=(double)width/height;
  return ratio>=.38&&ratio<=(allowWide?2.15:1.08);
 }
 public static boolean canReplaceExisting(boolean hasImage,boolean manual,boolean explicit,int tier){return tier>0&&(!hasImage||explicit||(!manual&&tier>=LIKELY_OFFICIAL));}
}
