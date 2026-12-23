import com.jayflyhigh.marquee.home.*;
import org.jsoup.Jsoup;

public class ShareImportTest {
 static void check(boolean value,String label){if(!value)throw new AssertionError(label);}
 static void title(String url,String raw,String expected){String actual=ShareImport.title(url,raw);check(expected.equals(actual),"Expected "+expected+" but got "+actual);}
 public static void main(String[] args){
  String browser="https://www.google.com/search?client=chrome&q=back+to+the+future&sourceid=chrome";
  String google="https://www.google.com/search?q=Back+to+the+Future";
  title(browser,browser,"Back to the Future");
  title(browser,ShareImport.combine(browser,"Back to the Future - Google Search"),"Back to the Future");
  title(google,google,"Back to the Future");
  title(browser,ShareImport.combine(browser,"Google Search"),"Back to the Future");
  title("https://share.google/abc","Back to the Future\nhttps://share.google/abc","Back to the Future");
  title("https://www.imdb.com/title/tt0088763/","Back to the Future (1985) - IMDb\nhttps://www.imdb.com/title/tt0088763/","Back to the Future");
  String y="https://www.google.com/search?q=interstellar+2014+movie";
  title(y,y,"Interstellar");check(ShareImport.year(y,y).equals("2014"),"year from browser query");
  String z="https://www.google.com/search?q=interstellar+movie+2014";
  title(z,z,"Interstellar");check(ShareImport.year(z,z).equals("2014"),"year after movie qualifier");
  String rt="https://www.rottentomatoes.com/m/back_to_the_future";title(rt,rt,"Back to the Future");
  String numeric="https://www.google.com/search?q=blade+runner+2049";
  title(numeric,numeric,"Blade Runner 2049");check(ShareImport.year(numeric,numeric).isEmpty(),"numeric title not a year");
  String redirect="https://www.google.com/url?q=https%3A%2F%2Fwww.imdb.com%2Ftitle%2Ftt0088763%2F";
  check(ShareImport.target(redirect).equals("https://www.imdb.com/title/tt0088763/"),"Google outgoing wrapper decoded");
  check(ShareImport.searchQuery(redirect).isEmpty(),"URL query not treated as a movie title");
  check(GoogleMetadata.searchUrl(ShareImport.title(browser,browser),"").equals(GoogleMetadata.searchUrl(ShareImport.title(google,google),"")),"identical standardized Google query");
  String lego="https://www.google.com/search?q=the+lego+movie";
  check(GoogleMetadata.title(Jsoup.parse("<h1 data-attrid='kc:/film/film:title'>The Lego Movie</h1>",lego),ShareImport.title(lego,lego),"").equals("The Lego Movie"),"verified official title restores Movie suffix");
  String messy="https://www.google.com/search?q=where+can+i+watch+back+to+the+future+1985+movie+trailer";
  title(messy,messy,"Back to the Future");
  check(ShareImport.year(messy,messy).equals("1985"),"search year with trailer");
  title("","where to watch interstellar on netflix","Interstellar");
  title("","Interstellar (2014) - Google Search","Interstellar");
  title(lego,lego,"The Lego Movie");
  title("https://www.google.com/#q=interstellar+showtimes+near+me","","Interstellar");
  title("https://search.brave.com/search?q=interstellar+cast","","Interstellar");
  String original="https://www.google.com/search?q=movie+with+the+time+traveling+car";
  String panel="<div class=knowledge-panel><h1 data-attrid='kc:/film/film:title'>Back to the Future</h1><span data-attrid=subtitle>1985 · Science fiction</span></div>";
  check(ShareImport.selectedTitle(Jsoup.parse(panel,original),"").equals("Back to the Future"),"selected Google film takes priority over free-form query");
  check(ShareImport.selectedTitle(Jsoup.parse(panel,original),"2015").isEmpty(),"wrong year");
  check(ShareImport.selectedTitle(Jsoup.parse(panel+panel,original),"").isEmpty(),"ambiguous cards");
  check(ShareImport.selectedTitle(Jsoup.parse("<h1>movie with the time traveling car</h1>",original),"").isEmpty(),"query header is not a film");
  check(ShareImport.selectedTitle(Jsoup.parse(panel,"https://example.org/"),"").isEmpty(),"untrusted card");
  check(ShareImport.catalogQuery("Dune 2021").equals("Dune"),"search without year, match with year");
  String result="<a href='https://www.imdb.com/title/tt1160419/'><h3>Dune (2021) - IMDb</h3></a>";
  String remake="<a href='https://www.imdb.com/title/tt0087182/'><h3>Dune (1984) - IMDb</h3></a>";
  check(ShareImport.filmResult(Jsoup.parse(result+remake,google),"Dune","")==null,"ambiguous remakes");
  check(ShareImport.filmResult(Jsoup.parse(result+remake,google),"Dune 2021","")[2].equals("tt1160419"),"release year identifies remake");
  check(ShareImport.filmResult(Jsoup.parse(result,google),"Other movie","")==null,"unrelated film rejected");
  check(ShareImport.filmResult(Jsoup.parse(result,google),"Dune","1984")==null,"wrong release rejected");
  check(ShareImport.fallback(browser,browser).equals("Back to the Future"),"browser lookup hint");
  check(ShareImport.fallback(messy,messy).equals("Back to the Future"),"clean a search instead of copying its terms");
  check(ShareImport.fallback(original,original).isEmpty(),"do not save a descriptive search");
  check(ShareImport.fallback(original,"Back to the Future (1985) - IMDb\n"+original).equals("Back to the Future"),"movie caption wins over a question");
  check(ShareImport.fallback("https://share.google/abc","Dune (2021)\nhttps://share.google/abc").equals("Dune"),"keep short-link caption");
  check(ShareImport.fallback("https://share.google/abc","https://share.google/abc").isEmpty(),"never use an opaque URL as title");
  check(ShareImport.fallback(lego,lego).equals("The Lego Movie"),"preserve Movie in title offline");
  check(ShareImport.fallback("", "interstellar 2014 movie").equals("Interstellar"),"manual share text");
  check(ShareImport.needsCatalog(browser,browser),"ordinary Google share requires a real record");
  check(ShareImport.needsCatalog("","interstellar movie - Google Search"),"text-only search label");
  check(ShareImport.needsCatalog("https://share.google/abc","Dune"),"short search link cannot win a timeout");
  check(!ShareImport.needsCatalog(rt,rt),"direct film page");
  var films=new java.util.ArrayList<ShareImport.Film>();
  films.add(new ShareImport.Film("Dune","1984","tt0087182"));
  films.add(new ShareImport.Film("Dune","2021","tt1160419"));
  check(ShareImport.matchFilm(films,"Dune","")==null,"ask which remake");
  check(ShareImport.matchFilm(films,"Dune 2021","")==films.get(1),"year in search");
  check(ShareImport.matchFilm(films,"dune movie","1984")==films.get(0),"year in metadata");
  check(ShareImport.matchFilm(films,"a movie about sand","")==null,"never use free text");
  films.add(new ShareImport.Film("The LEGO Movie","2014","tt1490017"));
  check(ShareImport.matchFilm(films,"the lego movie","").title.equals("The LEGO Movie"),"catalog casing and suffix");
  films.add(new ShareImport.Film("Back to the Future","1985","tt0088763"));
  check(ShareImport.matchFilm(films,ShareImport.fallback(messy,messy),"1985").title.equals("Back to the Future"),"only the actual film name");
  System.out.println("Browser, Google, shared subject, redirect and year checks passed.");
 }
}
