package com.jayflyhigh.marquee.home;

import org.jsoup.nodes.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;

/** Last-resort movie-name Google Images search, deliberately more permissive
 * than the verified-still search. It never searches for random image URLs. */
public final class GoogleCoverSearch {
 private static final Pattern BAD=Pattern.compile("(?i)\\b(stock (?:photo|picture|image)|royalty[ -]free|wildlife|nature photography|macro photography|spider species|spider web|real spider|jumping spider|house spider|wolf spider|arachnid|invertebrate|insect macro|logo|favicon|profile picture|avatar|headshot|emoji|placeholder|loading icon|coloring page|merchandise|action figure|comic book covers?|comic book references)\\b");
 private static final Pattern MOVIE=Pattern.compile("(?i)\\b(movie|film|trailer|cinema|scene|backdrop|still|screenshot|wallpaper|poster|cast|theatrical|television)\\b");
 private static String encode(String v){try{return URLEncoder.encode(v,"UTF-8");}catch(Exception e){return v;}}
 private static String host(String url){try{return new URL(url).getHost().toLowerCase(Locale.ROOT);}catch(Exception e){return "";}}
 private static String path(String url){try{return URLDecoder.decode(new URL(url).getPath(),"UTF-8").replace('_',' ').replace('-',' ');}catch(Exception e){return "";}}
 private static boolean google(String url){String h=host(url);return h.equals("google.com")||h.endsWith(".google.com");}
 private static boolean cached(String url){String h=host(url);return ((h.equals("gstatic.com")||h.endsWith(".gstatic.com"))&&(url.contains("/images?")||url.contains("tbn:")||url.contains("tbn%3A")))||(h.endsWith(".bing.net")&&url.contains("/th?id="));}
 private static boolean stock(String url){return host(url).matches(".*(?:pexels|pixabay|unsplash|shutterstock|istockphoto|dreamstime|publicdomainpictures|pxhere|freepik|a-z-animals|spiderzoo)\\.(?:com|net|org|io)(?:\\..*)?$");}
 private static boolean movieSource(String url){return host(url).matches(".*(?:imdb|themoviedb|filmaffinity|rottentomatoes|moviestillsdb|sonypictures|marvel|disney|warnerbros|universalpictures|paramount|lionsgate|screenrant|collider)\\.(?:com|net|org)$");}
 private static String value(Element e,String key){return e==null?"":e.attr(key);}
 private static String label(Element e){return PosterSearch.usefulLabel(value(e,"alt"))+" "+PosterSearch.usefulLabel(value(e,"title"))+" "+PosterSearch.usefulLabel(value(e,"data-context"));}
 private static String param(String s,String key){try{String q=new URI(s).getRawQuery();if(q==null)return "";for(String p:q.split("&")){int i=p.indexOf('=');if(i>=0&&URLDecoder.decode(p.substring(0,i),"UTF-8").equals(key))return URLDecoder.decode(p.substring(i+1),"UTF-8");}}catch(Exception e){}return "";}
 public static String searchUrl(String title,String release,boolean plain){
  String name=PosterSearch.cleanTitle(title),year=PosterSearch.releaseYear(title,release);
  // Plain title is always available as the second query; the first just
  // adds movie context/year to avoid results about similarly-named objects.
  String q=plain?name:name+(year.isEmpty()?"":" "+year)+" movie";
  return "https://www.google.com/search?udm=2&q="+encode(q)+"&tbs=iar:w";
 }
 public static boolean resultPage(String url){return google(url)&&path(url).equals("/search")&&("2".equals(param(url,"udm"))||"isch".equals(param(url,"tbm")))&&!param(url,"q").isEmpty();}
 private static boolean titleIn(String title,String evidence){return PosterSearch.titleEvidence(title,evidence);}
 private static int intAttr(Element e,String key){try{return Integer.parseInt(e.attr(key));}catch(Exception x){return 0;}}
 private static void add(Map<String,CoverSearch.Candidate> map,String raw,String base,String title,String release,String label,String source,boolean trustedCard,boolean preferred,int width,int height,int order){
  if(raw==null||raw.isEmpty())return;
  String u=ArtworkSearch.resolve(base,raw);if(!ArtworkSearch.isImageUrl(u)||stock(source)||stock(u))return;
  boolean thumb=cached(u),inline=u.startsWith("data:image/");
  if(!trustedCard&&!thumb)return;
  if(inline&&!trustedCard)return;
  if(!inline&&!thumb&&(google(u)||(!preferred&&!titleIn(title,label+" "+path(source)+" "+path(u)))))return; // don't download navigation links
  if(BAD.matcher(label+" "+path(source)+" "+path(u)).find())return;
  String evidence=label+" "+path(source)+" "+path(u);
  boolean match=titleIn(title,evidence);
  String y=PosterSearch.releaseYear(title,release);
  if(!y.isEmpty()){
   Matcher m=Pattern.compile("(?i)"+Pattern.quote(PosterSearch.cleanTitle(title))+"\\s*[-–:]?\\s*\\(?((?:19|20)\\d{2})\\)?").matcher(label);
   while(m.find())if(!y.equals(m.group(1)))return;
  }
  if(width>0&&height>0&&((double)width/height<1.25||width<100||height<65)&&!preferred)return;
  int score=100-Math.min(order,50)+(match?100:0)+(movieSource(source)||movieSource(u)?35:0)+(MOVIE.matcher(evidence).find()?25:0)+(preferred?20:0)+(evidence.toLowerCase(Locale.ROOT).matches(".*\\b(trailer|scene|still|backdrop|screenshot)\\b.*")?30:0)-(evidence.toLowerCase(Locale.ROOT).contains("poster")?40:0)+(width>=160&&height>=90&&width>=height*1.35?12:0);
  CoverSearch.Candidate c=new CoverSearch.Candidate(u,base,label,source,score),old=map.get(u);if(old==null||old.score<c.score)map.put(u,c);
 }
 public static List<CoverSearch.Candidate> candidates(Document d,String title,String release){
  String base=d.location().isEmpty()?d.baseUri():d.location();if(!resultPage(base))return Collections.emptyList();
  Map<String,CoverSearch.Candidate> out=new LinkedHashMap<>();
  int order=0;for(Element img:d.select("img")){
   if(order>=90)break;
   Element card=img.closest("[data-ri],[data-docid],[data-tbnid],[data-lpage],a[href*='imgres'],a[href*='imgurl=']");
   Element link=img.closest("a[href]");String h=link==null?"":link.absUrl("href"),original=param(h,"imgurl"),source=param(h,"imgrefurl");
   if(source.isEmpty())source=img.attr("data-source");if(source.isEmpty()&&card!=null)source=card.attr("data-lpage");
   if(source.isEmpty()&&!google(h))source=h;
   String evidence=label(img);
   if(card!=null){evidence+=" "+label(card);String t=card.text();if(t.length()<=280)evidence+=" "+t;}
   // JavaScript snapshots explicitly mark images that were an actual result
   // or a loaded Google thumbnail. No arbitrary script base64 blobs.
   boolean result=card!=null||img.hasAttr("data-rendered-result")||img.hasClass("YQ4gaf")||img.hasAttr("data-iurl")||img.hasAttr("data-ou")||cached(img.attr("src"))||cached(img.attr("data-src"))||cached(img.attr("data-current-src"));
   int w=intAttr(img,"data-natural-width"),he=intAttr(img,"data-natural-height");if(w==0)w=intAttr(img,"width");if(he==0)he=intAttr(img,"height");
   if(!result)continue;
   if(original.isEmpty())original=img.attr("data-iurl");if(original.isEmpty())original=img.attr("data-ou");
   evidence+=" "+path(original);
   add(out,original,base,title,release,evidence,source,result,true,w,he,order);
   for(String attr:new String[]{"data-current-src","data-src","src","data-original","data-lazy-src"})
    add(out,img.attr(attr),base,title,release,evidence,source,result,attr.equals("data-original"),w,he,order);
   add(out,param(h,"tbnurl"),base,title,release,evidence,source,result,false,w,he,order);
   order++;
  }
  return CoverSearch.rank(out.values());
 }
 /** If Google really returns no usable results, a final plain-title
  * search on the existing alternate engine is allowed only when result
  * captions/source paths match the real movie. Never use its unlabeled
  * thumbnails, which are frequently unrelated. */
 public static String alternateUrl(String title){return "https://www.bing.com/images/search?q="+encode(PosterSearch.cleanTitle(title).replace(":",""))+"&qft=+filterui%3aaspect-wide";}
 public static List<CoverSearch.Candidate> alternateCandidates(Document d,String title,String release){
  String base=d.location().isEmpty()?d.baseUri():d.location(),h=host(base);if(!(h.equals("bing.com")||h.endsWith(".bing.com"))||!path(base).equals("/images/search"))return Collections.emptyList();
  Pattern fields=Pattern.compile("\"([^\"]+)\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
  Map<String,CoverSearch.Candidate> out=new LinkedHashMap<>();int order=0;
  for(Element a:d.select("a[m], [data-m]")){
   if(order>=50)break;Matcher matcher=fields.matcher(a.hasAttr("m")?a.attr("m"):a.attr("data-m"));Map<String,String> f=new HashMap<>();
   while(matcher.find())f.put(matcher.group(1),ArtworkSearch.decodeJsonString(matcher.group(2)));
   String label=PosterSearch.usefulLabel(f.getOrDefault("t",""))+" "+PosterSearch.usefulLabel(f.getOrDefault("title",""));
   String source=f.getOrDefault("purl",""),original=f.getOrDefault("murl","");
   if(!titleIn(title,label+" "+path(source)+" "+path(original)))continue;
   String imageEvidence=label+" "+path(original);
   add(out,original,base,title,release,imageEvidence,source,true,true,0,0,order);
   add(out,f.get("turl"),base,title,release,imageEvidence,source,true,false,0,0,order);
   order++;
  }
  return CoverSearch.rank(out.values());
 }
 /** A light DOM snapshot of already rendered Google result images. The
  * page is loaded normally by Android WebView; no CAPTCHA solving, cookie
  * generation, hidden endpoints or external JavaScript bridge. */
 public static String snapshotScript(){
  return "(function(){var out=document.createElement('div');var imgs=document.querySelectorAll('img');var n=0;for(var i=0;i<imgs.length&&n<70;i++){var im=imgs[i],u=im.currentSrc||im.src||'',ds=im.getAttribute('data-src')||'',card=im.closest('[data-ri],[data-docid],[data-tbnid],[data-lpage],a[href*=imgres]');var cached=/gstatic\\.com\\/images\\?|[?&]q=tbn:/.test(u+' '+ds);if(!card&&!cached&&!im.classList.contains('YQ4gaf'))continue;if(im.naturalWidth>0&&(im.naturalWidth<100||im.naturalHeight<65))continue;var e=document.createElement('img');e.setAttribute('data-rendered-result','1');e.setAttribute('data-current-src',u);if(ds)e.setAttribute('data-src',ds);e.setAttribute('alt',im.alt||'');e.setAttribute('title',im.title||'');e.setAttribute('data-natural-width',im.naturalWidth||0);e.setAttribute('data-natural-height',im.naturalHeight||0);var a=im.closest('a[href]');if(card){var t=(card.innerText||'').trim().slice(0,280);e.setAttribute('data-context',t);e.setAttribute('data-source',card.getAttribute('data-lpage')||'');}for(var j=0;j<2;j++){var k=['data-iurl','data-ou'][j],v=im.getAttribute(k);if(v)e.setAttribute(k,v);}if(a){var l=document.createElement('a');l.setAttribute('href',a.href);l.appendChild(e);out.appendChild(l);}else out.appendChild(e);n++;}return out.outerHTML;})()";
 }
 public static boolean fallbackDimensions(int w,int h){return w>=124&&h>=80&&(double)w/h>=1.30&&(double)w/h<=3.25;}
}
