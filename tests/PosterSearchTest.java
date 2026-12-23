import com.jayflyhigh.marquee.home.PosterSearch;
import java.util.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
public class PosterSearchTest {
 private static int count=0;
 private static void check(boolean result,String message){count++;if(!result)throw new AssertionError(message);}
 private static String bing(String title,String alt,String original,String thumbnail,String source){
  return "<a class='iusc' m='{&quot;t&quot;:&quot;"+title+"&quot;,&quot;murl&quot;:&quot;"+original+"&quot;,&quot;turl&quot;:&quot;"+thumbnail+"&quot;,&quot;purl&quot;:&quot;"+source+"&quot;}'><img class='mimg' alt='"+alt+"' src='"+thumbnail+"'></a>";
 }
 public static void main(String[] args){
  String page="https://www.bing.com/images/search?q=Example";
  String misleading=bing("Example - Movie News","Image result for Example 2020 official theatrical release movie poster","https://example.net/images/actor.jpg","https://tse1.mm.bing.net/th?id=actor","https://example.net/example-news");
  String fan=bing("Example 2020 Fan made poster","Example fan art","https://fan.example.net/example-fan-poster.jpg","https://tse1.mm.bing.net/th?id=fan","https://www.deviantart.com/example");
  String character=bing("Example 2020 official character poster","Example character poster","https://images.example.net/example-character.jpg","https://tse1.mm.bing.net/th?id=character","https://imdb.com/title/tt123");
  String standard=bing("Example (2020) Theatrical release poster","Example poster","https://images.example.org/example-poster.jpg","https://tse1.mm.bing.net/th?id=official","https://www.impawards.com/2020/example.html");
  String wrong=bing("Example (1995) official theatrical poster","Example 1995 poster","https://images.example.org/old-poster.jpg","https://tse1.mm.bing.net/th?id=wrong","https://www.impawards.com/1995/example.html");
  String other=bing("Other Movie (2020) official theatrical poster","Image result for Example official poster","https://images.example.org/other-movie-poster.jpg","https://tse1.mm.bing.net/th?id=other","https://www.impawards.com/2020/other.html");
  String soundtrack=bing("Example soundtrack album cover","Example soundtrack","https://images.example.org/example-album.jpg","https://tse1.mm.bing.net/th?id=soundtrack","https://en.wikipedia.org/wiki/Example_(soundtrack)");
  List<PosterSearch.Candidate> ranked=PosterSearch.searchCandidates(Jsoup.parse(misleading+fan+character+wrong+other+soundtrack+standard,page),"Example","Jun 5, 2020");
  check(!ranked.isEmpty(),"Relevant artwork found");
  check(ranked.get(0).url.equals("https://images.example.org/example-poster.jpg"),"Regular official poster outranks earlier random results");
  check(ranked.get(0).tier==PosterSearch.LIKELY_OFFICIAL,"Theatrical source classified higher");
  check(ranked.stream().anyMatch(c->c.url.contains("official")&&c.tier==PosterSearch.LIKELY_OFFICIAL),"Cached copy inherits real poster evidence");
  check(ranked.stream().noneMatch(c->c.url.contains("wrong")||c.url.contains("old-poster")),"Wrong year rejected");
  check(ranked.stream().noneMatch(c->c.url.contains("other-movie")||c.url.contains("id=other")),"Other movie rejected even with generated query label");
  check(ranked.stream().noneMatch(c->c.url.contains("soundtrack")||c.url.contains("album")),"Soundtrack not used");
  check(ranked.stream().filter(c->c.url.contains("actor")).allMatch(c->c.tier==PosterSearch.FALLBACK),"Query-repeated labels never imply official");
  check(ranked.stream().filter(c->c.url.contains("fan")).allMatch(c->c.tier==PosterSearch.FALLBACK),"Fan artwork is fallback only");
  check(ranked.stream().filter(c->c.url.contains("character")).allMatch(c->c.tier==PosterSearch.FALLBACK),"Character variant is not regular theatrical artwork");
  check(PosterSearch.usefulLabel("Image result for Example official poster").isEmpty(),"Generic result alt removed");
  check(PosterSearch.usefulLabel("Example theatrical poster").equals("Example theatrical poster"),"Real caption retained");
  check(PosterSearch.searchCandidates(Jsoup.parse("<img alt='Image result for Example official poster' src='https://tse1.mm.bing.net/th?id=opaque'>",page),"Example","2020").isEmpty(),"Unlabeled opaque random thumb rejected");
  String wiki="<h1>Example (2020 film)</h1><table class='infobox'><tr><th class='infobox-above'>Example</th></tr><tr><td class='infobox-image'><img src='https://upload.wikimedia.org/wikipedia/en/example.jpg'><div>Theatrical release poster</div></td></tr><tr><th>Directed by</th><td>Director</td></tr><tr><th>Release date</th><td>June 5, 2020</td></tr><tr><td><img src='https://upload.wikimedia.org/wikipedia/en/other.jpg'></td></tr></table>";
  Document w=Jsoup.parse(wiki,"https://en.wikipedia.org/wiki/Example_(2020_film)");
  List<PosterSearch.Candidate> primary=PosterSearch.wikipediaCandidates(w,"Example","2020");
  check(primary.size()==1&&primary.get(0).tier==PosterSearch.VERIFIED,"Exact film page primary poster verified");
  check(primary.get(0).url.endsWith("example.jpg"),"Other infobox images not selected");
  check(PosterSearch.wikipediaCandidates(w,"Example","1995").isEmpty(),"Wiki version year mismatch rejected");
  check(PosterSearch.wikipediaCandidates(w,"Another Movie","2020").isEmpty(),"Wiki title mismatch rejected");
  check(PosterSearch.wikipediaCandidates(Jsoup.parse(wiki.replace("Directed by","Written by"),"https://en.wikipedia.org/wiki/Example"),"Example","2020").isEmpty(),"Nonfilm infobox rejected");
  check(PosterSearch.wikipediaCandidates(Jsoup.parse(wiki.replace("Theatrical release poster","Teaser poster"),"https://en.wikipedia.org/wiki/Example"),"Example","2020").isEmpty(),"Teaser not primary regular poster");
  check(PosterSearch.exactMovieTitle("1917","1917 (2019 film)"),"Numeric film title retained");
  check(PosterSearch.releaseYear("1917","").isEmpty(),"Numeric title not mistaken for release date");
  check(PosterSearch.officialQuery("Example","2020").contains("\"Example\" 2020 official theatrical release movie poster"),"Exact title year official search");
  check(!PosterSearch.canReplaceExisting(true,false,false,PosterSearch.FALLBACK),"Keep old image if new result is only generic fallback");
  check(PosterSearch.canReplaceExisting(true,false,false,PosterSearch.VERIFIED),"Upgrade existing automatic image with primary poster");
  check(!PosterSearch.canReplaceExisting(true,true,false,PosterSearch.VERIFIED),"Protect manually selected artwork");
  check(PosterSearch.canReplaceExisting(false,false,false,PosterSearch.FALLBACK),"Missing image may use fallback");
  check(PosterSearch.canReplaceExisting(true,true,true,PosterSearch.VERIFIED),"Explicit refresh can replace old manual image");
  System.out.println(count+" official-poster selection and migration checks passed.");
 }
}
