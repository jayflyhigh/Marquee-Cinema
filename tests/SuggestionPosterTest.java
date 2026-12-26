package com.jayflyhigh.marquee.home;
import java.util.*;

public final class SuggestionPosterTest {
 static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
 public static void main(String[] args){
  String imdb="https://m.media-amazon.com/images/M/MV5Bfixture@._V1_.jpg";
  String thumb="https://m.media-amazon.com/images/M/MV5Bfixture@._V1_SY300_.jpg";
  String tmdb="https://image.tmdb.org/t/p/original/fixture.jpg";
  String apple="https://is1-ssl.mzstatic.com/image/thumb/fixture/100x100bb.jpg";
  check(SuggestionPoster.imdb(imdb,1000,1500).equals(imdb),"keep exact record artwork");
  check(SuggestionPoster.thumbnail(imdb).equals(thumb),"IMDb requests same asset at thumbnail size");
  check(SuggestionPoster.thumbnail("https://m.media-amazon.com/images/M/MV5Bfixture@._V1_FMjpg_UX1000_.jpg").equals(thumb),"normalize previous IMDb rendition");
  check(SuggestionPoster.imdb(imdb,1500,1000).isEmpty(),"landscape image rejected");
  check(SuggestionPoster.imdb(imdb,0,0).equals(imdb),"unknown dimensions verified later by decoder");
  check(SuggestionPoster.thumbnail(tmdb).equals("https://image.tmdb.org/t/p/w185/fixture.jpg"),"TMDB thumb retains exact poster asset");
  check(SuggestionPoster.apple(apple).endsWith("/600x900bb.jpg"),"Apple full portrait rendition");
  check(SuggestionPoster.thumbnail(SuggestionPoster.apple(apple)).endsWith("/200x300bb.jpg"),"Apple portrait thumbnail rendition");
  check(SuggestionPoster.thumbnail("https://image.tmdb.org.evil.example/t/p/original/fixture.jpg").isEmpty(),"look-alike URL blocked");
  check(SuggestionPoster.thumbnail("file:///data/movie.jpg").isEmpty(),"local path not treated as remote");
  check(SuggestionPoster.thumbnail("https://user@m.media-amazon.com/images/M/MV5Bfixture@._V1_.jpg").isEmpty(),"credential URL rejected");
  check(SuggestionPoster.thumbnail("https://m.media-amazon.com/other/fixture.jpg").isEmpty(),"only IMDb movie artwork path accepted");
  check(SuggestionPoster.portrait(184,276)&&!SuggestionPoster.portrait(184,184)&&!SuggestionPoster.portrait(276,184),"only portrait decoded images");
  MovieSuggestions.Option online=MovieSuggestions.Option.imdb(new ShareImport.Film("The Matrix","1999","tt0133093",imdb));
  MovieSuggestions.Option local=new MovieSuggestions.Option("Matrix","1999","","","","","/fixture/poster.jpg",new MovieDetails("","","","","1999"),1);
  MovieSuggestions.Option remake=MovieSuggestions.Option.imdb(new ShareImport.Film("Matrix","1993","tt0106062","https://m.media-amazon.com/images/M/remake._V1_.jpg"));
  List<MovieSuggestions.Option> found=MovieSuggestions.rank("matrix",Arrays.asList(online,local,remake),12);
  check(found.size()==2&&found.get(0).poster.equals(imdb)&&found.get(0).localPoster.equals("/fixture/poster.jpg"),"same film keeps local and source poster");
  check(found.get(1).year.equals("1993")&&!found.get(1).poster.equals(imdb)&&found.get(1).localPoster.isEmpty(),"no artwork crosses films or years");
  String wiki="https://upload.wikimedia.org/wikipedia/en/1/12/Film_cover.jpg?utm_source=en.wikipedia.org";
  check(wiki.equals(SuggestionPoster.wikimedia(wiki,250,375))&&wiki.equals(SuggestionPoster.thumbnail(wiki)),"portrait Wikipedia film image works in live results");
  check(SuggestionPoster.wikimedia(wiki,375,250).isEmpty(),"reject landscape Wikimedia thumbnail");
  System.out.println("Live-search poster URL, dimensions, source and year checks passed.");
 }
}
