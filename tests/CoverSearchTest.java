import com.jayflyhigh.marquee.home.CoverSearch;
import java.util.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
public class CoverSearchTest{
 static int count=0;
 static final String TITLE="Spider-Man: Brand New Day", YEAR="2026", BING="https://www.bing.com/images/search?q=spiderman";
 static void check(boolean ok,String message){count++;if(!ok)throw new AssertionError(message);}
 static String bing(String name,String alt,String original,String id,String source){
  return "<a class='iusc' m='{&quot;t&quot;:&quot;"+name+"&quot;,&quot;murl&quot;:&quot;"+original+"&quot;,&quot;turl&quot;:&quot;https://tse1.mm.bing.net/th?id="+id+"&quot;,&quot;purl&quot;:&quot;"+source+"&quot;}'><img alt='"+alt+"' src='https://tse1.mm.bing.net/th?id="+id+"'></a>";
 }
 static List<CoverSearch.Candidate> candidates(String html){return CoverSearch.searchCandidates(Jsoup.parse(html,BING),TITLE,YEAR);}
 public static void main(String[] args){
  String query="Image result for Spider-Man: Brand New Day 2026 movie film still frame screenshot";
  String spider=bing("Spider Free Stock Photo",query,"https://www.publicdomainpictures.net/pictures/spider.jpg","spider","https://www.publicdomainpictures.net/spider");
  String thumb="<img alt='"+query+"' src='https://tse1.mm.bing.net/th?id=opaque'>";
  check(candidates(spider+thumb).isEmpty(),"Ordinary spider and generic query labels rejected");
  check(candidates(bing("A spider in the garden",query,"https://example.org/images/spider.jpg","generic","https://example.org/nature")).isEmpty(),"Even generic hosts don't pass without frame evidence");
  check(candidates(bing("Other Movie (2026) still frame",query,"https://example.org/other-movie-still.jpg","other","https://example.org/other-movie")).isEmpty(),"Different movie rejected");
  check(candidates(bing(TITLE+" (2020) film still",TITLE+" movie still","https://example.org/old-still.jpg","old","https://example.org/spider-man-brand-new-day")).isEmpty(),"Wrong year rejected");
  for(String type:new String[]{"poster","fan art","wallpaper","logo","comic book","trailer thumbnail","cast photo","on-set photo","behind-the-scenes","red carpet","concept art","stock image","spider web"}){
   check(candidates(bing(TITLE+" (2026) film still "+type,TITLE+" "+type,"https://example.org/unrelated.jpg","bad","https://example.org/spider-man-brand-new-day")).isEmpty(),"Reject "+type);
  }
  String genuine=bing(TITLE+" (2026) movie still",TITLE+" still frame","https://images.example.org/spider-man-brand-new-day-film-still.jpg","genuine","https://www.moviestillsdb.com/movies/spider-man-brand-new-day-i22084616");
  List<CoverSearch.Candidate> ranked=candidates(spider+genuine+thumb);
  check(!ranked.isEmpty()&&ranked.get(0).url.contains("film-still.jpg"),"Genuine still outranks search result noise");
  check(ranked.stream().noneMatch(c->c.url.contains("spider.jpg")||c.url.contains("id=spider")||c.url.contains("opaque")),"No unrelated fallback");
  String gallery="https://www.imdb.com/title/tt22084616/mediaindex/?contentTypes=still_frame";
  String html="<title>"+TITLE+" (2026) - Photos - IMDb</title><h2>"+TITLE+"</h2>"
   +"<a href='/title/tt22084616/mediaviewer/rm1/'><img alt='Tom Holland in "+TITLE+" (2026)' src='https://m.media-amazon.com/images/M/MV5Babc._V1_QL75_UX200_.jpg'></a>"
   +"<a href='/title/tt22084616/mediaviewer/rm2/'><img alt='"+TITLE+" poster' src='https://m.media-amazon.com/images/M/poster.jpg'></a>"
   +"<a href='/title/tt3333333/mediaviewer/rm3/'><img alt='"+TITLE+"' src='https://m.media-amazon.com/images/M/wrong.jpg'></a>"
   +"<a href='/title/tt22084616/mediaviewer/rm4/'><img alt='Unknown' src='https://m.media-amazon.com/images/M/unknown.jpg'></a>";
  List<CoverSearch.Candidate> frames=CoverSearch.imdbFrames(Jsoup.parse(html,gallery),TITLE,YEAR);
  check(!frames.isEmpty()&&frames.get(0).url.endsWith("MV5Babc._V1_.jpg"),"Use the film-specific gallery and uncropped image first");
  check(frames.stream().noneMatch(c->c.url.contains("poster.jpg")||c.url.contains("wrong.jpg")||c.url.contains("unknown.jpg")),"Reject poster, wrong title ID and unknown image within gallery");
  check(CoverSearch.imdbFrames(Jsoup.parse(html,gallery),TITLE,"2002").isEmpty(),"Wrong gallery release year rejected");
  check(CoverSearch.imdbFrames(Jsoup.parse(html,gallery),"Other Movie",YEAR).isEmpty(),"Wrong gallery title rejected");
  check(CoverSearch.imdbFrames(Jsoup.parse(html,gallery.split("\\?")[0]),TITLE,YEAR).isEmpty(),"Unfiltered gallery rejected");
  check(!CoverSearch.imdbFrames(Jsoup.parse(html,gallery),"Brand New Day",YEAR).isEmpty(),"Verified canonical title can resolve a subtitle search");
  check(CoverSearch.imdbGallery("https://www.imdb.com/title/tt22084616/").equals(gallery),"Filtered public URL derived from public title link");
  check(CoverSearch.movieAliasMatches("Brand New Day",TITLE),"Subtitle recognized");
  check(!CoverSearch.movieAliasMatches("Spider",TITLE)&&!CoverSearch.movieAliasMatches("The Dark Knight","The Dark Knight Rises"),"Unrelated or prefix alias rejected");
  String page="<title>"+TITLE+" (2026)</title><meta property='og:image' content='https://images.example.org/banner.jpg'><img src='https://images.example.org/random.jpg'><figure><img src='https://images.example.org/real-frame.jpg'><figcaption>"+TITLE+" official movie still</figcaption></figure>";
  List<CoverSearch.Candidate> pageStills=CoverSearch.pageCandidates(Jsoup.parse(page,"https://example.org/spider-man-brand-new-day"),TITLE,YEAR);
  check(pageStills.size()==1&&pageStills.get(0).url.endsWith("real-frame.jpg"),"Exact movie page: only captioned still; no generic og:image or other photos");
  check(!CoverSearch.usable(true,"",0,"id_cover.jpg"),"Legacy automatic covers are hidden and repaired");
  check(CoverSearch.usable(true,"",0,"id_cover_selected_123.jpg"),"Legacy manually chosen cover is retained");
  check(CoverSearch.usable(true,"manual",1,"id.jpg"),"New manual selection is retained");
  check(CoverSearch.usable(true,"verified",CoverSearch.POLICY,"id.jpg"),"Approved still displays");
  check(!CoverSearch.usable(false,"verified",CoverSearch.POLICY,"id.jpg"),"Missing cover is unavailable");
  System.out.println(count+" movie-still selection and migration checks passed.");
 }
}
