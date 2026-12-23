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
  System.out.println("Browser, Google, shared subject, redirect and year checks passed.");
 }
}
