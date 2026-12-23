import com.jayflyhigh.marquee.home.*;
public class GooglePanelTest {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 public static void main(String[] args)throws Exception{
  String url="https://www.google.com/search?q=what+is+that+movie";
  check(GooglePanel.page(url).equals(url),"preserve selected Google page");
  check(GooglePanel.allowed("https://share.google/abc",true),"share redirect");
  check(!GooglePanel.allowed("https://share.google/abc",false),"do not read redirect");
  check(!GooglePanel.allowed("https://www.google.com.example.org/search?q=test",true),"lookalike");
  check(!GooglePanel.allowed("https://www.google.com/url?q=elsewhere",true),"outside links");
  check(!GooglePanel.allowed("https://accounts.google.com/search",true),"no accounts");
  check(!GooglePanel.allowed("file:///tmp/search",true),"no files");
  check(GooglePanel.page("https://www.imdb.com/title/tt1160419/").isEmpty(),"direct import remains native");
  String html="<div class='knowledge-panel'><span data-attrid='kc:/film/film:title'>Example Movie</span>"
   +"<span data-attrid='subtitle'>2026 · Drama · 2h 31m</span><span data-attrid='content_rating'>Content rating: PG-13</span>"
   +"<span data-attrid='description'>A young musician leaves home to find her missing brother.</span>"
   +"<img data-poster='https://example.com/poster.jpg'></div>";
  if(args.length>0)html=java.nio.file.Files.readString(java.nio.file.Path.of(args[0]));
  GooglePanel result=GooglePanel.read(html,url,"");
  check(result!=null&&result.title.equals("Example Movie"),"use actual movie name");
  check(result.details.genre.equals("Drama")&&result.details.duration.equals("2 HR 31 MIN"),"genre and runtime");
  check(result.details.release.equals("2026")&&result.details.rating.equals("PG13"),"year and classification");
  check(result.details.description.startsWith("A young musician")&&!result.poster.isEmpty(),"synopsis and poster");
  check(GooglePanel.read(html,url,"1999")==null,"wrong release");
  check(GooglePanel.read(html+html,url,"")==null,"more than one panel");
  check(GooglePanel.read("<h1>search text</h1>",url,"")==null,"no query fallback");
  check(GooglePanel.read("<span data-attrid=title>Artist name</span>",url,"")==null,"non-film card");
  check(GooglePanel.read(html,"https://example.com/search","")==null,"wrong origin");
  if(args.length>1)check(GooglePanel.read(java.nio.file.Files.readString(java.nio.file.Path.of(args[1])),url,"")!=null,"mobile panel");
  System.out.println("Google film panel and redirect checks passed.");
 }
}
