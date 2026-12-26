package com.jayflyhigh.marquee.home;

import java.net.URI;
import java.util.Locale;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;

/** Only render Google searches and their first-party share redirects. */
public final class GooglePanel {
 public final String title,poster;
 public final MovieDetails details;
 private GooglePanel(String title,String poster,MovieDetails details){
  this.title=title;this.poster=poster;this.details=details;
 }
 public static boolean allowed(String url,boolean redirect){
  try{
   URI u=URI.create(url);
   if(!"https".equalsIgnoreCase(u.getScheme())||u.getRawUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))return false;
   String host=u.getHost().toLowerCase(Locale.ROOT),path=u.getPath();
   if(redirect&&(host.equals("share.google")||host.equals("g.co")||host.equals("goo.gl")))return true;
   return (host.equals("google.com")||host.equals("www.google.com"))&&
     (path.equals("/search")||path.equals("/search/")||redirect&&(path.startsWith("/share/")||path.equals("/s")));
  }catch(Exception ex){return false;}
 }
 public static String page(String raw){
  String url=ShareImport.target(ShareImport.url(raw));
  if(allowed(url,true))return ShareImport.canonicalSearch(url,raw);
  if(!ShareImport.needsCatalog(url,raw))return "";
  String hint=ShareImport.title(url,raw);
  return hint.isEmpty()?"":GoogleMetadata.searchUrl(hint,ShareImport.year(url,raw));
 }
 public static GooglePanel read(String html,String url,String release){
  if(!allowed(url,false)||html==null||html.length()>400000||html.isEmpty())return null;
  Document page=Jsoup.parse(html,url);
  if(page.select("[data-attrid=title],[data-attrid$=':title']").size()!=1)return null;
  String title=ShareImport.selectedTitle(page,release);
  boolean typed=page.selectFirst("[data-attrid$=':title']")!=null;
  if(typed&&title.isEmpty())return null;
  if(!typed)title=GoogleMetadata.title(page,"",release);
  if(title.isEmpty())return null;
  MovieDetails details=GoogleMetadata.parse(page,title,release);
  // Generic knowledge cards can represent people, books or albums.
  if(!typed&&(details.duration.isEmpty()||(details.genre.isEmpty()&&details.rating.isEmpty())))return null;
  Element poster=page.selectFirst("img[data-poster]");
  return new GooglePanel(title,poster==null?"":poster.attr("data-poster"),details);
 }
 public static String script(){
  return "(function(){\n" +
    " const visible=e=>e.getClientRects().length&&getComputedStyle(e).visibility!=='hidden';\n" +
    " const nodes=(r,q)=>Array.from(r.querySelectorAll(q)).filter(visible);\n" +
    " const typed='[data-attrid=\"kc:/film/film:title\"],[data-attrid=\"kc:/tv/tv_program:title\"]';\n" +
    " let heads=nodes(document,typed);\n" +
    " if(!heads.length)heads=nodes(document,'[data-attrid=\"title\"],.kno-ecr-pt,.qrShPb');\n" +
    " const unique=new Set(heads.map(h=>h.innerText.trim()).filter(Boolean));\n" +
    " if(unique.size!==1)return '';\n" +
    " const h=heads.find(e=>e.innerText.trim());\n" +
    " const panel=h.closest('.kp-wholepage,.knowledge-panel,.kno-kp,[data-attrid=\"kc:/film/film\"],[data-attrid=\"kc:/tv/tv_program\"],[data-entityid]')||document;\n" +
    " const out=document.createElement('div');out.className='knowledge-panel';\n" +
    " const add=(key,text)=>{const p=document.createElement('span');p.dataset.attrid=key;p.textContent=text.trim().slice(0,1800);out.appendChild(p)};\n" +
    " add(h.matches(typed)?h.dataset.attrid:'title',h.innerText);\n" +
    " const seen=new Set();\n" +
    " for(const e of nodes(panel,'[data-attrid],.wwUB2c')){\n" +
    "  let key=e.dataset.attrid||'subtitle';\n" +
    "  key=key.split(/[:/]/).pop().toLowerCase();\n" +
    "  if(!/^(subtitle|sub_title|description|plot|synopsis|release date|release_date|runtime|duration|running_time|content_rating|mpaa_rating|genre|genres|rating)$/.test(key))continue;\n" +
    "  if(!seen.has(key)&&e.innerText.trim()){add(key,e.innerText);seen.add(key)}\n" +
    " }\n" +
    " for(const im of nodes(panel,'img')){\n" +
    "  const alt=(im.alt||'').toLowerCase();\n" +
    "  if(!alt.includes(h.innerText.trim().toLowerCase())&&!im.closest('[data-attrid*=\"poster\"]'))continue;\n" +
    "  if(im.naturalWidth<110||im.naturalHeight<im.naturalWidth*1.15||im.naturalHeight>im.naturalWidth*2.1)continue;\n" +
    "  const src=im.currentSrc||im.src||'';\n" +
    "  if(src.length>340000||!(src.startsWith('https://')||src.startsWith('data:image/')))continue;\n" +
    "  const img=document.createElement('img');img.setAttribute('data-poster',src);out.appendChild(img);break;\n" +
    " }\n" +
    " return out.outerHTML;\n" +
    "})()\n";
 }
}
