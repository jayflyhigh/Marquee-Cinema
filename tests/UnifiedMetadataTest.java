package com.jayflyhigh.marquee.home;

import java.util.*;
import org.jsoup.Jsoup;

public class UnifiedMetadataTest {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 public static void main(String[] args){
  String a=ShareImport.typedSearch("matrix"),b=ShareImport.typedSearch("the matrix");
  check(ShareImport.canonicalSearch(a,a).equals(ShareImport.canonicalSearch(b,b)),"one canonical search URL");
  check(GooglePanel.page(a).equals(GooglePanel.page(b)),"rendered provider uses same URL");
  check(ShareImport.catalogQueries("Matrix movie").equals(ShareImport.catalogQueries("The Matrix movie")),"same ordered queries");
  check(ShareImport.catalogQueries("grinch 2018").equals(ShareImport.catalogQueries("The Grinch 2018")),"same dated queries");
  List<ShareImport.Film> films=Arrays.asList(new ShareImport.Film("The Matrix","1999","tt0133093"),new ShareImport.Film("The Matrix Reloaded","2003","tt0234215"),new ShareImport.Film("Matrix","1993","tt0106062"));
  check(ShareImport.matchFilm(films,"matrix","")==films.get(0),"canonical record regardless of omitted article");
  check(ShareImport.matchFilm(films,"the matrix","")==films.get(0),"article query chooses same film");
  check(ShareImport.matchFilm(films,"the matrix 1993","")==films.get(2),"year still separates versions");
  String imdb="https://www.imdb.com/title/tt0133093/",tmdb="https://www.themoviedb.org/movie/603-the-matrix";
  check(CatalogMetadata.sameFilm("Matrix","1999",imdb,"","The Matrix","1999","",tmdb),"strict aliases with same year");
  check(!CatalogMetadata.sameFilm("Matrix","1999",imdb,"","The Matrix","1993","",tmdb),"different year");
  check(!CatalogMetadata.sameFilm("Matrix","1999",imdb,"","The Matrix","1999","https://www.imdb.com/title/tt0106062/",""),"conflicting IDs");
  check(!CatalogMetadata.sameFilm("Matrix","","","","The Matrix","1999","",""),"no unverified year merge");
  MovieFactsCache cache=new MovieFactsCache();
  cache.put("The Matrix","1999",imdb,tmdb,new MovieDetails("A computer hacker discovers the truth about his reality.","","R","","1999"));
  cache.put("Matrix","1999","","",new MovieDetails("","Science Fiction","","136","Mar 31, 1999"));
  MovieDetails data=cache.get("matrix","1999","","");
  check(data!=null&&!data.needsMore()&&data.duration.equals("2 HR 16 MIN"),"reuse and fill facts across aliases");
  check(cache.get("Matrix","1993","","")==null,"never reuse remake facts");
  cache.put("The Matrix","1999",imdb,tmdb,new MovieDetails("Wrong film description.","","","88","1993"));
  check(cache.get("Matrix","1999",imdb,tmdb).duration.equals("2 HR 16 MIN"),"reject wrong year");
  check(cache.get("Matrix","","",tmdb)!=null,"stable TMDB identity");
  check(PosterSearch.metadataTitleEquals("grinch","Dr. Seuss' The Grinch"),"verified store alias");
  check(!PosterSearch.metadataTitleEquals("The Matrix","Matrix Reloaded"),"no sequel crossfill");
  check(!PosterSearch.catalogTitleEquals("Matrix","The Matrix"),"artwork matching remains strict");
  String rt="https://www.rottentomatoes.com/m/matrix";
  MovieDetails details=MovieDetails.rottenTomatoes(Jsoup.parse("<meta property='og:title' content='The Matrix | Rotten Tomatoes'><dl><dt><span data-qa=item-label>Genre</span></dt><dd>Sci-fi, Action</dd><dt><span data-qa=item-label>Runtime</span></dt><dd>2h 16m</dd></dl>",rt),"Matrix",rt);
  check(details.duration.equals("2 HR 16 MIN")&&!details.genre.isEmpty(),"metadata parser accepts article and plain-text genre");
  System.out.println("Unified alias, release, stable-ID, cache and enrichment checks passed.");
 }
}
