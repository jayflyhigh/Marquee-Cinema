import com.jayflyhigh.marquee.home.ArtworkSearch;
import com.jayflyhigh.marquee.home.ArtworkSearch.Kind;
import java.util.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
public class ArtworkSearchTest {
 private static int checked=0;
 private static void check(boolean ok,String label){checked++;if(!ok)throw new AssertionError(label);}
 private static List<String> urls(Document doc,Kind kind,String title){ArrayList<String> out=new ArrayList<>();for(ArtworkSearch.Candidate c:ArtworkSearch.candidates(doc,kind,title))out.add(c.url);return out;}
 public static void main(String[] args){
  String base="https://www.bing.com/images/search?q=Example+movie+poster";
  String bing="<a class='iusc' m='{&quot;turl&quot;:&quot;https://tse1.mm.bing.net/th?id=poster&amp;pid=Api&quot;,&quot;murl&quot;:&quot;https://images.example.org/poster.jpg&quot;,&quot;t&quot;:&quot;Example theatrical poster&quot;}'><img class='mimg' alt='Example poster' src='https://tse1.mm.bing.net/th?id=poster&amp;pid=Api'></a>"+
   "<a class='iusc' m='{&quot;turl&quot;:&quot;https://tse2.mm.bing.net/th?id=still&quot;,&quot;murl&quot;:&quot;https://images.example.org/still.jpg&quot;,&quot;t&quot;:&quot;Example movie still&quot;}'><img class='mimg' alt='Example movie still' src='https://tse2.mm.bing.net/th?id=still'></a>";
  List<String> posters=urls(Jsoup.parse(bing,base),Kind.POSTER,"Example");
  check(posters.contains("https://tse1.mm.bing.net/th?id=poster&pid=Api"),"Bing thumbnail extraction");
  check(posters.contains("https://images.example.org/poster.jpg"),"Bing original extraction");
  check(!posters.contains("https://images.example.org/still.jpg"),"Skip explicitly labeled still as poster");
  check(Collections.frequency(posters,"https://tse1.mm.bing.net/th?id=poster&pid=Api")==1,"Deduplicate");
  List<String> covers=urls(Jsoup.parse(bing,base),Kind.COVER,"Example");
  check(covers.contains("https://tse2.mm.bing.net/th?id=still"),"Find separate cover thumbnail");
  check(!covers.contains("https://images.example.org/poster.jpg"),"Skip explicitly labeled poster as cover");
  String google="<a href='/imgres?imgurl=https%3A%2F%2Fframes.example.org%2Fframe.jpg'><img data-src='https://encrypted-tbn0.gstatic.com/images?q=tbn:still' alt='Example film scene'></a>"
   +"<img alt='Example film poster' data-original='//posters.example.org/p.jpg'>"
   +"<img src='https://www.google.com/logo.png' alt='Google logo'>";
  List<String> still=urls(Jsoup.parse(google,"https://www.google.com/search?tbm=isch"),Kind.COVER,"Example");
  check(still.contains("https://frames.example.org/frame.jpg"),"Google imgres full image");
  check(still.contains("https://encrypted-tbn0.gstatic.com/images?q=tbn:still"),"Google lazy thumbnail");
  check(!still.contains("https://posters.example.org/p.jpg"),"Don't reuse poster");
  check(!still.contains("https://www.google.com/logo.png"),"Skip logo");
  List<String> poster=urls(Jsoup.parse(google,"https://www.google.com/search?tbm=isch"),Kind.POSTER,"Example");
  check(poster.contains("https://posters.example.org/p.jpg"),"Protocol-relative lazy poster");
  String data="data:image/jpeg;base64,"+String.join("",Collections.nCopies(160,"YXNk"));
  check(urls(Jsoup.parse("<script>var s='"+data+"';</script>","https://www.google.com/search?tbm=isch"),Kind.POSTER,"Example").contains(data),"Deferred inline thumbnail");
  check(ArtworkSearch.dimensions(Kind.POSTER,300,450),"Portrait accepts poster");
  check(!ArtworkSearch.dimensions(Kind.POSTER,450,300),"Poster rejects landscape");
  check(ArtworkSearch.dimensions(Kind.COVER,1920,1080),"Cover accepts landscape");
  check(!ArtworkSearch.dimensions(Kind.COVER,300,450),"Cover rejects portrait");
  check(!ArtworkSearch.dimensions(Kind.COVER,50,30),"Cover rejects tiny image");
  check(!ArtworkSearch.dimensions(Kind.POSTER,30,50),"Poster rejects tiny image");
  check("https://images.example.org/image.jpg".equals(ArtworkSearch.resolve(base,"http://images.example.org/image.jpg")),"HTTPS upgrade");
  check("".equals(ArtworkSearch.resolve(base,"")),"Empty attribute rejected");
  check(!ArtworkSearch.isImageUrl("file:///private.jpg"),"Local URI rejected");
  check(ArtworkSearch.searchQuery("Example","Dec 18, 2026",Kind.POSTER).equals("Example 2026 movie theatrical poster"),"Specific poster query");
  check(ArtworkSearch.searchQuery("Example","Dec 18, 2026",Kind.COVER).equals("Example 2026 movie film still scene"),"Specific still query");
  check(ArtworkSearch.decodeJsonString("https:\\/\\/images.example.org\\/photo.jpg?x=1\\u0026y=2").equals("https://images.example.org/photo.jpg?x=1&y=2"),"Escaped JSON URL");
  System.out.println(checked+" artwork search and image-shape checks passed.");
 }
}
