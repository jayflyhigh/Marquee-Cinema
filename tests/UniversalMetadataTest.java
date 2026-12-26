import com.jayflyhigh.marquee.home.*;
import org.jsoup.Jsoup;
import java.io.File;
public class UniversalMetadataTest {
 static int n=0;
 static void check(boolean value,String label){if(!value)throw new AssertionError(label);n++;}
 static String google="https://www.google.com/search?q=Example+Movie+2026";
 static String plot="A young musician leaves home to find her missing brother.";
 static String panel(String title,String year){
  return "<section class='knowledge-panel'><h2 data-attrid='kc:/film/film:title'>"+title+"</h2>"
   +"<div data-attrid='subtitle'>"+year+" · Drama · 2h 31m</div>"
   +"<div data-attrid='kc:/film/film:content_rating'>Content rating: PG-13</div>"
   +"<div data-attrid='kc:/film/film:genre'>Genre: Drama/Adventure</div>"
   +"<div data-attrid='kc:/film/film:runtime'>Runtime: 2 hr 31 min</div>"
   +"<div data-attrid='kc:/film/film:release_date'>Release date: December 18, "+year+"</div>"
   +"<div data-attrid='kc:/film/film:description'>"+plot+"</div></section>";
 }
 public static void main(String[] args)throws Exception{
  String query=GoogleMetadata.searchUrl("Example Movie","2026");
  check(query.contains("Example+Movie+2026+movie"),"Common query based on movie identity, not share origin");
  check(GoogleMetadata.searchUrl("Blade Runner 2049","2017").contains("Blade+Runner+2049+2017"),"Actual numeric movie title retained");
  var g=GoogleMetadata.parse(Jsoup.parse(panel("Example Movie","2026"),google),"Example Movie","2026");
  check(g.description.equals(plot),"Google matched movie synopsis");
  check(g.rating.equals("PG13"),"Google content rating, not a review score");
  check(g.duration.equals("2 HR 31 MIN"),"Google runtime shown in hours and minutes");
  check(g.genre.equals("Drama, Adventure"),"Google genres normalized");
  check(g.release.equals("Dec 18, 2026"),"Google full release date");
  check(!g.needsMore(),"All five fields complete");
  var subtitleOnly=GoogleMetadata.parse(Jsoup.parse("<div class=knowledge-panel><h1 data-attrid=title>Example Movie</h1><div data-attrid=subtitle>2026 · PG-13 · Action/Sci-fi · 2h 31m</div></div>",google),"Example Movie","2026");
  check(subtitleOnly.genre.equals("Action, Science Fiction")&&subtitleOnly.rating.equals("PG13")&&subtitleOnly.duration.equals("2 HR 31 MIN"),"Movie title subtitle can supply genre, rating and runtime");
  check(GoogleMetadata.parse(Jsoup.parse(panel("Another Movie","2026"),google),"Example Movie","2026").empty(),"Wrong Google title rejected");
  check(GoogleMetadata.parse(Jsoup.parse(panel("Example Movie","2019"),google),"Example Movie","2026").empty(),"Wrong release of same movie rejected");
  check(GoogleMetadata.parse(Jsoup.parse(panel("Example Movie","2026"),"https://not-google.example/search"),"Example Movie","2026").empty(),"Non-Google panel not trusted");
  check(GoogleMetadata.parse(Jsoup.parse("<div data-attrid='rating'>8.7/10</div>",google),"Example Movie","2026").empty(),"Unbound data rejected");
  check(MovieDetails.contentRating("PG-13 (language, violence)").equals("PG13"),"MPAA content rating extracted cleanly");
  check(MovieDetails.contentRating("TV-MA").equals("TV-MA")&&MovieDetails.contentRating("Not Rated").equals("NR"),"TV classification and explicit unrated state");
  check(MovieDetails.contentRating("16+").equals("16+"),"Streaming classification retained");
  check(MovieDetails.missingValue("Not available")&&MovieDetails.missingValue("N/A"),"Placeholder fields are recoverable");
  check(MovieDetails.contentRating("8.5/10").isEmpty()&&MovieDetails.contentRating("93%").isEmpty(),"Audience and critic scores are not content ratings");
  check(MovieDetails.runtime("PT2H31M").equals("2 HR 31 MIN")&&MovieDetails.runtime("2h 25m").equals("2 HR 25 MIN"),"ISO and compact runtimes");
  check(MovieDetails.runtime("Unknown").isEmpty()&&MovieDetails.runtime("2026").isEmpty(),"Reject bogus runtime");
  check(MovieDetails.releaseDate("07/31/2026 (US)").equals("Jul 31, 2026"),"TMDB numeric release date converted");
  check(MovieDetails.releaseDate("2026-12-18").equals("Dec 18, 2026"),"ISO release date");
  check(MovieDetails.releaseDate("2018-11-09T08:00:00Z").equals("Nov 9, 2018"),"ISO catalog timestamp retains full date");
  check(MovieDetails.betterRelease("2026","Dec 18, 2026").equals("Dec 18, 2026"),"Replace year-only with precise date");
  check(MovieDetails.betterRelease("2026","Dec 18, 2020").equals("2026"),"Never change year-only to another film year");
  check(MovieDetails.betterRelease("Dec 18, 2026","Jul 31, 2026").equals("Dec 18, 2026"),"Existing full date preserved");
  MovieDetails sparse=new MovieDetails(plot,"","","","2026");
  var merged=sparse.fill(g);
  check(sparse.fillVerified(new MovieDetails("A completely different film synopsis.","Comedy","R","1h 40m","1984")).sameAs(sparse),"Do not borrow rating, genre or runtime from a remake");
  check(!sparse.fillVerified(new MovieDetails("","Adventure","PG13","2h 31m","Dec 18, 2026")).needsMore(),"Progressive merge completes sparse data");
  check(sparse.fillVerified(g).description.equals(plot),"Preserve existing description");
  check(!merged.needsMore()&&merged.description.equals(plot)&&merged.duration.equals(g.duration)&&merged.release.equals(g.release),"All fields filled for a sparse non-Google import");
  check(!new MovieDetails(plot,"Drama","R","2 h 10 min","2026").fill(g).needsMore(),"Original data plus missing date");
  check(new MovieDetails(plot,"Drama","R","2 h 10 min","2026").fill(g).rating.equals("R"),"Existing classification not replaced");
  String tmUrl="https://www.themoviedb.org/movie/123-example";
  var tm=Jsoup.parse("<meta property='og:title' content='Example Movie'><span class='tag release_date'>(2026)</span><div class='facts'><span class='certification'>PG-13</span><span class='release'>12/18/2026 (US)</span><span class='genres'><a href='/genre/1-drama/movie'>Drama</a></span><span class='runtime'>2h 31m</span></div><div class='overview'>"+plot+"</div>",tmUrl);
  var tmData=TmdbPosters.detailMetadata(tm,TmdbPosters.directMatch(tm,"Example Movie","2026"));
  check(!tmData.needsMore()&&tmData.duration.equals("2 HR 31 MIN")&&tmData.release.equals("Dec 18, 2026"),"TMDB supplies all metadata fields independently of Google");
  String rtUrl="https://www.rottentomatoes.com/m/example";
  String rt="<meta property='og:title' content='Example Movie | Rotten Tomatoes'><rt-text data-qa='synopsis-value'>"+plot+"</rt-text><dl>"+item("Genre","Drama")+item("Rating","PG-13 (language)")+item("Runtime","2h 31m")+item("Release Date (Theaters)","Dec 18, 2026, Wide")+item("Rerelease Date (Theaters)","Dec 18, 2029")+item("Release Date (Streaming)","Jan 5, 2027")+"</dl>";
  var rtData=MovieDetails.rottenTomatoes(Jsoup.parse(rt,rtUrl),"Example Movie",rtUrl);
  check(!rtData.needsMore()&&rtData.rating.equals("PG13")&&rtData.duration.equals("2 HR 31 MIN"),"RT fallback supplies rating/runtime/genre/description/date");
  check(rtData.release.equals("Dec 18, 2026"),"Original theatrical release preferred to streaming/rerelease");
  check(new MovieDetails("","","","","").fill(rtData).fill(g).release.equals(g.release),"Shared-site and Google paths use equivalent metadata fields");
  File tmFile=new File("../live-fixtures/v20/tmdb-spider-detail.html");
  if(tmFile.isFile()){
   String url="https://www.themoviedb.org/movie/969681-spider-man-brand-new-day";
   var d=Jsoup.parse(tmFile,"UTF-8",url);
   var data=TmdbPosters.detailMetadata(d,TmdbPosters.directMatch(d,"Spider-Man: Brand New Day","2026"));
   check(!data.needsMore()&&data.rating.equals("PG13")&&data.duration.equals("2 HR 25 MIN")&&data.release.equals("Jul 31, 2026"),"Real TMDB snapshot supplies all metadata fields");
  }
  File rtFile=new File("../live-fixtures/v15/rt-spider.html");
  if(rtFile.isFile()){
   String url="https://www.rottentomatoes.com/m/spider_man_brand_new_day";
   var data=MovieDetails.rottenTomatoes(Jsoup.parse(rtFile,"UTF-8",url),"Spider-Man: Brand New Day",url);
   check(!data.needsMore()&&data.rating.equals("PG13")&&data.duration.equals("2 HR 25 MIN")&&data.release.equals("Jul 31, 2026"),"Real RT snapshot supplies all metadata fields");
  }
  System.out.println(n+" universal movie metadata checks passed.");
 }
 static String item(String key,String val){return "<dt><rt-text data-qa='item-label'>"+key+"</rt-text></dt><dd><rt-text data-qa='item-value'>"+val+"</rt-text></dd>";}
}
