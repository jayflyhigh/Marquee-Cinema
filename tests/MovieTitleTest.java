import com.jayflyhigh.marquee.home.*;
import org.jsoup.Jsoup;
import java.io.File;
public class MovieTitleTest {
 static int n=0;
 static void check(boolean value,String label){if(!value)throw new AssertionError(label);n++;}
 static void title(String raw,String url,String expected){String x=MovieTitle.clean(raw,url);check(x.equals(expected),"Expected '"+expected+"' but got '"+x+"'");}
 public static void main(String[] args)throws Exception{
  String imdb="https://www.imdb.com/title/tt1234567/";
  String rt="https://www.rottentomatoes.com/m/interstellar";
  String tmdb="https://www.themoviedb.org/movie/157336-interstellar";
  title("Interstellar (2014) - IMDb",imdb,"Interstellar");
  title("Interstellar | Rotten Tomatoes",rt,"Interstellar");
  title("Interstellar (2014) — The Movie Database (TMDB)",tmdb,"Interstellar");
  title("Interstellar (film) - Wikipedia","https://en.wikipedia.org/wiki/Interstellar_(film)","Interstellar");
  title("Interstellar - Google Search","https://www.google.com/search?q=Interstellar","Interstellar");
  title("Interstellar • Letterboxd","https://letterboxd.com/film/interstellar/","Interstellar");
  title("Interstellar (2014) | Letterboxd","https://letterboxd.com/film/interstellar/","Interstellar");
  title("IMDb: Interstellar",imdb,"Interstellar");
  title("IMDb | Interstellar",imdb,"Interstellar");
  title("Interstellar\nRotten Tomatoes",rt,"Interstellar");
  title("Spider-Man: Brand New Day | Rotten Tomatoes",rt,"Spider-Man: Brand New Day");
  title("Blade Runner 2049 - IMDb",imdb,"Blade Runner 2049");
  title("Dune: Part Two — TMDB",tmdb,"Dune: Part Two");
  title("The Lord of the Rings - The Return of the King | IMDb",imdb,"The Lord of the Rings - The Return of the King");
  title("The Office (TV Series 2005–2013) - IMDb",imdb,"The Office");
  title("Max | IMDb",imdb,"Max");
  title("IMDb | Max",imdb,"Max");
  title("Max",imdb,"Max");
  check(MovieTitle.shareTitle("IMDb",imdb).isEmpty(),"Reject site-only browser share subject");
  check(MovieTitle.shareTitle("Max",imdb).equals("Max"),"Preserve legitimate exact movie name");
  title("Watch the Skies | IMDb",imdb,"Watch the Skies");
  title("Watch Interstellar | Netflix","https://www.netflix.com/title/70305903","Interstellar");
  title("Interstellar on Netflix","https://www.netflix.com/title/70305903","Interstellar");
  title("Interstellar | Movie Reviews | Rotten Tomatoes",rt,"Interstellar");
  title("Interstellar - Cinema Vault","https://cinemavault.example/movies/123","Interstellar");
  title("Interstellar | cinemavault.example","https://cinemavault.example/movies/123","Interstellar");
  title("Access denied | IMDb",imdb,"");
  check(MovieTitle.year("Interstellar (2014) - IMDb",imdb,"").equals("2014"),"Release year preserved separately");
  check(MovieTitle.year("The Office (TV Series 2005–2013) - IMDb",imdb,"").equals("2005"),"TV series release year");
  check(MovieTitle.year("Blade Runner 2049 - IMDb",imdb,"").isEmpty(),"Numeric title not mistaken for release year");
  check(MovieTitle.clean("Interstellar | Film Fan Central","https://ffc.example/film/interstellar","Film Fan Central").equals("Interstellar"),"Site name from arbitrary site's Open Graph metadata");
  var arbitrary=Jsoup.parse("<title>Interstellar (2014) | Film Fan Central</title><meta property='og:site_name' content='Film Fan Central'><meta property='og:title' content='Interstellar | Film Fan Central'>","https://ffc.example/movies/interstellar");
  check(MovieTitle.documentTitle(arbitrary).equals("Interstellar"),"Arbitrary website social title is cleaned");
  check(MovieTitle.documentYear(arbitrary).equals("2014"),"Retain title page year independently");
  check(MovieTitle.documentTitle(Jsoup.parse("<title>Interstellar | Other Brand</title><main><h1>Interstellar</h1></main>","https://unknown.example/film/123")).equals("Interstellar"),"Plain movie heading preferred when site branding unknown");
  var rtPage=Jsoup.parse("<title>Interstellar | Rotten Tomatoes</title><h1 id='media-hero-label'>Interstellar</h1>",rt);
  check(MovieTitle.documentTitle(rtPage).equals("Interstellar"),"Film heading takes precedence");
  check(MovieTitle.searchLink("https://www.google.com/search?q=Interstellar")&&!MovieTitle.searchLink(rt),"Search query parsing restricted to search engines");
  for(String[] fixture:new String[][]{
   {"../live-fixtures/v15/rt-spider.html","https://www.rottentomatoes.com/m/spider_man_brand_new_day","Spider-Man: Brand New Day"},
   {"../live-fixtures/v20/tmdb-spider-detail.html","https://www.themoviedb.org/movie/969681-spider-man-brand-new-day","Spider-Man: Brand New Day"},
   {"../live-fixtures/interstellar-wiki.html","https://en.wikipedia.org/wiki/Interstellar_(film)","Interstellar"}
  }){File f=new File(fixture[0]);if(f.isFile())check(MovieTitle.documentTitle(Jsoup.parse(f,"UTF-8",fixture[1])).equals(fixture[2]),"Real source title: "+fixture[1]);}
  System.out.println(n+" clean movie title checks passed.");
 }
}
