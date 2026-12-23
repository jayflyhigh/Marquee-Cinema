import com.jayflyhigh.marquee.home.*;
import java.util.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
public class GoogleCoverSearchTest{
 static int count=0;
 static final String TITLE="Spider-Man: Brand New Day",RELEASE="2026",GOOGLE="https://www.google.com/search?udm=2&q=Spider-Man+Brand+New+Day";
 static void check(boolean good,String message){count++;if(!good)throw new AssertionError(message);}
 static List<CoverSearch.Candidate> images(String html){return GoogleCoverSearch.candidates(Jsoup.parse(html,GOOGLE),TITLE,RELEASE);}
 static String thumb(String id){return "https://encrypted-tbn0.gstatic.com/images?q=tbn:"+id;}
 static String img(String alt,String id,String width,String height){return "<div data-ri='0'><img alt='"+alt+"' src='"+thumb(id)+"' width='"+width+"' height='"+height+"'></div>";}
 public static void main(String[] args){
  String context=GoogleCoverSearch.searchUrl(TITLE,RELEASE,false),plain=GoogleCoverSearch.searchUrl(TITLE,RELEASE,true);
  check(context.contains("udm=2")&&context.contains("2026+movie")&&context.contains("tbs=iar:w"),"Contextual title Google search with wide-image filter");
  check(plain.contains("Brand+New+Day")&&!plain.contains("2026+movie")&&!plain.contains("still"),"Plain movie-title second query");
  check(GoogleCoverSearch.resultPage(plain),"Google image URL recognized");
  check(!GoogleCoverSearch.resultPage("https://www.google.com/search?q=movie"),"Ordinary text search excluded");
  check(!GoogleCoverSearch.resultPage("https://www.example.com/search?udm=2&q=movie"),"Non-Google site excluded");
  String unknown=img("", "unknown","320","180");
  String movie=img(TITLE+" (2026) movie wallpaper","movie","320","180");
  String nature=img("Macro photography of real spider","spider","320","180");
  String portrait=img(TITLE+" poster","portrait","90","160");
  String logo="<img alt='Google logo' src='https://www.google.com/images/branding/googlelogo/1x/googlelogo_color_272x92dp.png' width='272' height='92'>";
  String wrong=img(TITLE+" (2001) movie","wrong","320","180");
  List<CoverSearch.Candidate> out=images(unknown+movie+nature+portrait+logo+wrong);
  check(out.size()==2&&out.get(0).url.contains("tbn:movie"),"Broad movie-related wallpaper outranks unlabeled result");
  check(out.stream().anyMatch(c->c.url.contains("tbn:unknown")),"Real unlabeled Google image result can supply fallback");
  check(out.stream().noneMatch(c->c.url.contains("spider")||c.url.contains("portrait")||c.url.contains("logo")||c.url.contains("wrong")),"Reject known irrelevant/portrait/wrong-year images and logos");
  String full="<a href='https://www.google.com/imgres?imgurl=https%3A%2F%2Fimages.example.com%2Fspider-man-brand-new-day.jpg&amp;imgrefurl=https%3A%2F%2Fexample.com%2Fspider-man-brand-new-day'><img alt='"+TITLE+"' src='"+thumb("cached")+"' width='300' height='170'></a>";
  List<CoverSearch.Candidate> result=images(full);
  check(result.size()==2&&result.get(0).url.equals("https://images.example.com/spider-man-brand-new-day.jpg"),"Original URL prioritized and cached thumbnail retained");
  String unqualified="<img src='https://example.org/random.jpg' alt='"+TITLE+"' width='300' height='200'>";
  check(images(unqualified).isEmpty(),"Arbitrary non-result img ignored");
  String data="data:image/jpeg;base64,"+String.join("",Collections.nCopies(600,"A"));
  check(images("<script>var x='"+data+"';</script>").isEmpty(),"Do not extract arbitrary script data images");
  String render="<img data-rendered-result='1' data-current-src='"+data+"' data-natural-width='320' data-natural-height='180' data-context='"+TITLE+" movie still'>";
  check(images(render).size()==1&&images(render).get(0).url.startsWith("data:image/"),"Rendered result snapshot accepts actual inline result image");
  check(images("<script>/* JS-only search response */</script>").isEmpty(),"No fabricated image results from script-only response");
  check(GoogleCoverSearch.fallbackDimensions(150,85),"Small but usable wide preview accepted");
  check(!GoogleCoverSearch.fallbackDimensions(85,150)&&!GoogleCoverSearch.fallbackDimensions(32,32)&&!GoogleCoverSearch.fallbackDimensions(150,40),"Reject portraits, icons, strips");
  check(CoverSearch.usable(true,"google",CoverSearch.POLICY,"id_cover_google.jpg"),"Fallback is shown and retained across reloads");
  check(!CoverSearch.usable(true,"",0,"id_cover_old.jpg"),"Legacy random artwork still needs repair");
  String bing=GoogleCoverSearch.alternateUrl(TITLE);
  String real="<a m='{&quot;t&quot;:&quot;"+TITLE+" trailer scene&quot;,&quot;purl&quot;:&quot;https://example.com/spider-man-brand-new-day&quot;,&quot;murl&quot;:&quot;https://example.com/trailer.jpg&quot;,&quot;turl&quot;:&quot;https://ts1.mm.bing.net/th?id=OIP.movie&quot;}'><img alt='Image result for "+TITLE+"'></a>";
  String random="<a m='{&quot;t&quot;:&quot;Spider Free Stock Photo&quot;,&quot;purl&quot;:&quot;https://example.org/spiders&quot;,&quot;murl&quot;:&quot;https://example.org/spider.jpg&quot;,&quot;turl&quot;:&quot;https://ts1.mm.bing.net/th?id=OIP.spider&quot;}'><img alt='Image result for "+TITLE+"'></a>";
  List<CoverSearch.Candidate> alt=GoogleCoverSearch.alternateCandidates(Jsoup.parse(real+random,bing),TITLE,RELEASE);
  check(alt.size()==2&&alt.get(0).url.endsWith("trailer.jpg"),"Last resort retains original and cached copies of a real title match");
  check(alt.stream().noneMatch(c->c.url.contains("spider.jpg")||c.url.contains("OIP.spider")),"Last resort rejects real spider result even with generated query label");
  check(GoogleCoverSearch.alternateCandidates(Jsoup.parse(random,bing),TITLE,RELEASE).isEmpty(),"Unrelated result not used");
  System.out.println(count+" broad Google image fallback checks passed.");
 }
}
