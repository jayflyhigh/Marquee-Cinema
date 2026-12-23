import com.jayflyhigh.marquee.home.*;
import org.jsoup.Jsoup;
import java.io.File;
public class MovieDetailsTest {
 static int checks=0;
 static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);checks++;}
 static String root="https://www.themoviedb.org", rt="https://www.rottentomatoes.com/m/test_film";
 static String card(String id,String year,String plot){
  return "<div data-object-id='"+id+"'><a href='/movie/"+id+"'><h2>Test Film</h2></a><span class='release_date'>"+year+"</span><div class='mt-4'><p>"+plot+"</p></div></div>";
 }
 public static void main(String[] args)throws Exception{
  String old="A detective searches for a lost heirloom.";
  String correct="A musician travels across the country to reunite with her family.";
  String search=root+"/search?query=test";
  var doc=Jsoup.parse(card("123-test","1990",old)+card("456-test","2025",correct),search);
  var match=TmdbPosters.searchMatch(doc,"Test Film","2025");
  check(match!=null&&match.overview.equals(correct),"Synopsis belongs to release-matched card");
  check(TmdbPosters.searchMatch(doc,"Test Film","")==null,"Ambiguous movie descriptions not guessed");
  check(TmdbPosters.searchMatch(doc,"Test Film","2005")==null,"Wrong release not accepted");
  check(TmdbPosters.searchMatch(Jsoup.parse(card("1-test","2025","We don't have an overview translated in English."),search),"Test Film","2025").overview.isEmpty(),"Missing overview is not a description");
  String detail="<meta property='og:title' content='Test Film'><div class='overview'><p>"+correct+" A storm interrupts her trip.</p></div><span class='genres'><a href='/genre/1-drama/movie'>Drama</a>, <a href='/genre/2-music/movie'>Music</a></span>";
  MovieDetails full=TmdbPosters.detailMetadata(Jsoup.parse(detail,match.url),match);
  check(full.description.endsWith("A storm interrupts her trip."),"Full detail synopsis preferred");
  check(full.genre.equals("Drama, Music"),"Extract the actual catalog genres");
  check(TmdbPosters.detailMetadata(Jsoup.parse(detail,root+"/movie/123-test"),match).description.isEmpty(),"Reject wrong detail record");
  check(TmdbPosters.detailMetadata(Jsoup.parse(detail.replace("Test Film","Other Film"),match.url),match).description.isEmpty(),"Reject wrong detail title");
  check(TmdbPosters.detailMetadata(Jsoup.parse(detail.replace(correct+" A storm interrupts her trip.",""),match.url),match).description.equals(correct),"Matched search overview fallback");
  String rd="<meta property='og:title' content='Test Film | Rotten Tomatoes'><meta property='og:description' content='Discover reviews, ratings and trailers'><rt-text data-qa='synopsis-value'>"+correct+"</rt-text><dl><dt><rt-text data-qa='item-label'>Genre</rt-text></dt><dd><rt-link data-qa='item-value'>Drama</rt-link><rt-link data-qa='item-value'>Music</rt-link></dd></dl>";
  MovieDetails r=MovieDetails.rottenTomatoes(Jsoup.parse(rd,rt),"Test Film",rt);
  check(r.description.equals(correct)&&r.genre.equals("Drama, Music"),"RT uses actual synopsis rather than SEO metadata");
  check(MovieDetails.rottenTomatoes(Jsoup.parse(rd,rt+"/other"),"Test Film",rt).description.isEmpty(),"Reject unrelated RT location");
  check(MovieDetails.rottenTomatoes(Jsoup.parse(rd,rt),"Other Movie",rt).description.isEmpty(),"Reject unrelated RT title");
  check(MovieDetails.rottenTomatoes(Jsoup.parse(rd.replace(correct,"No synopsis available."),rt),"Test Film",rt).description.isEmpty(),"Reject RT missing synopsis");
  check(!MovieDetails.hasDescription(null)&&!MovieDetails.hasDescription("  ")&&!MovieDetails.hasDescription("No description available.")&&!MovieDetails.hasDescription("TBD"),"Empty/placeholder values do not satisfy save requirement");
  check(!MovieDetails.hasDescription("Discover reviews, ratings, and trailers for Test Film on Rotten Tomatoes."),"Site advertisement is not a movie description");
  check(MovieDetails.hasDescription("A heist goes wrong."),"A real concise description satisfies save requirement");
  check(new MovieDetails("","").fill(r).description.equals(correct),"Secondary catalog repairs missing synopsis");
  check(full.fill(r).description.equals(full.description),"Secondary catalog does not overwrite preferred synopsis");
  // Optional real public HTML snapshots from the preceding artwork tests.
  File am=new File("../live-fixtures/v20/tmdb-amelie.html");
  if(am.isFile()){
   var a=TmdbPosters.searchMatch(Jsoup.parse(am,"UTF-8",root+"/search?query=Amelie"),"Amelie","2001");
   check(a!=null&&a.overview.length()>100,"Real TMDB search snapshot provides a description");
  }
  File spider=new File("../live-fixtures/v20/tmdb-spider-detail.html");
  if(spider.isFile()){
   var d=Jsoup.parse(spider,"UTF-8",root+"/movie/969681-spider-man-brand-new-day");
   var m=TmdbPosters.directMatch(d,"Spider-Man: Brand New Day","2026");
   var metadata=TmdbPosters.detailMetadata(d,m);
   check(metadata.description.length()>100&&metadata.genre.contains("Action"),"Real TMDB film detail snapshot provides plot and genre");
  }
  File rotten=new File("../live-fixtures/v15/rt-spider.html");
  if(rotten.isFile()){
   String url="https://www.rottentomatoes.com/m/spider_man_brand_new_day";
   var real=MovieDetails.rottenTomatoes(Jsoup.parse(rotten,"UTF-8",url),"Spider-Man: Brand New Day",url);
   check(real.description.length()>100&&real.genre.contains("Action"),"Real RT film page provides plot and genre");
  }
  System.out.println(checks+" movie synopsis and genre checks passed.");
 }
}
