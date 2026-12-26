package com.jayflyhigh.marquee.home;

import java.util.*;

public final class MovieSuggestionsTest {
 static void check(boolean condition,String label){if(!condition)throw new AssertionError(label);}
 static MovieSuggestions.Option movie(String title,String year,String id){
  return MovieSuggestions.Option.imdb(new ShareImport.Film(title,year,id));
 }
 static List<String> titles(List<MovieSuggestions.Option> options){
  List<String> values=new ArrayList<>();for(MovieSuggestions.Option option:options)values.add(option.title+" "+option.year);return values;
 }
 public static void main(String[] args){
  MovieSuggestions.Option matrix=movie("The Matrix","1999","tt0133093");
  MovieSuggestions.Option reloaded=movie("The Matrix Reloaded","2003","tt0234215");
  MovieSuggestions.Option revolutions=movie("The Matrix Revolutions","2003","tt0242653");
  MovieSuggestions.Option oldMatrix=movie("Matrix","1993","tt0106062");
  MovieSuggestions.Option grinch=movie("The Grinch","2018","tt2709692");
  MovieSuggestions.Option grinch2000=movie("How the Grinch Stole Christmas","2000","tt0170016");
  MovieSuggestions.Option wonder=movie("Wonder Woman 1984","2020","tt7126948");
  MovieSuggestions.Option wonder2017=movie("Wonder Woman","2017","tt0451279");
  MovieSuggestions.Option dune1984=movie("Dune","1984","tt0087182"),dune2021=movie("Dune","2021","tt1160419");
  MovieSuggestions.Option tmdb=new MovieSuggestions.Option("Matrix","1999","","https://www.themoviedb.org/movie/603-the-matrix","","",new MovieDetails("A fictional fixture describing a hacker's discovery of virtual reality.","Science Fiction","R","136","Mar 31, 1999"),3);
  List<MovieSuggestions.Option> pool=Arrays.asList(matrix,reloaded,revolutions,oldMatrix,grinch,grinch2000,wonder,wonder2017,dune2021,dune1984,tmdb);
  List<MovieSuggestions.Option> found=MovieSuggestions.rank("matrix",pool,12);
  check(found.size()==4&&found.get(0).title.equals("The Matrix"),"rank exact title first, keep franchises and other years");
  check(found.get(0).year.equals("1999")&&found.get(0).imdb.equals(matrix.imdb)&&found.get(0).tmdb.equals(tmdb.tmdb),"deduplicate records, retain selected stable IDs");
  check(!found.get(0).details.needsMore(),"merge verified facts from equivalent catalog records");
  check(titles(found).equals(titles(MovieSuggestions.rank("The MATRIX",pool,12))),"same article/case suggestions");
  check(MovieSuggestions.rank("matrix re",pool,12).stream().filter(o->o.title.equals(reloaded.title)||o.title.equals(revolutions.title)).count()==2,"live prefix finds sequels");
  check(MovieSuggestions.rank("matrix 1999",pool,12).size()==1,"year qualifier limits results");
  check(MovieSuggestions.rank("matrix 1993",pool,12).get(0).imdb.equals(oldMatrix.imdb),"alternate version keeps its own ID");
  check(MovieSuggestions.rank("matrx",pool,12).get(0).title.equals("The Matrix"),"fuzzy spelling finds correct movie");
  check(MovieSuggestions.rank("grinch",pool,12).size()==2,"omitted article and related titles selectable");
  check(MovieSuggestions.rank("grinch 2018",pool,12).size()==1,"wrong year excluded");
  check(MovieSuggestions.rank("wonder woman 1984",pool,12).get(0).title.equals(wonder.title),"numeric title remains correct");
  check(MovieSuggestions.rank("dun",pool,12).size()==2,"both remakes are visible by year");
  check(MovieSuggestions.rank("dune",pool,1).size()==1,"bounded result list");
  check(MovieSuggestions.rank("dune 3",pool,12).isEmpty(),"don't recommend incorrect numbered sequel");
  check(MovieSuggestions.rank("",pool,12).isEmpty(),"empty query no results");
  check(MovieSuggestions.rank("https://example.com/movie",pool,12).isEmpty(),"pasted links bypass suggestions");
  check(MovieSuggestions.online("m")&&MovieSuggestions.online("ma"),"network requests start at one character");
  check(MovieSuggestions.terms("the matrix").equals(MovieSuggestions.terms("matrix")),"canonical provider queries");
  check(MovieSuggestions.terms("matrx").contains("matr"),"typo prefix retrieval fallback");
  MovieSuggestions.Cache cache=new MovieSuggestions.Cache();cache.put("matrix",found);
  check(cache.exact("The Matrix")!=null&&cache.exact("The Matrix").size()==4,"instant article-neutral exact cache");
  check(cache.recent("matrix re").stream().filter(o->o.title.equals(reloaded.title)||o.title.equals(revolutions.title)).count()==2,"prior results instantly filter as typing continues");
  check(cache.recent("grinch").isEmpty(),"no unrelated cached results");
  check(MovieSuggestions.score("lion king 1/2",movie("The Lion King 1½","2004","tt0318403"))>0,"fractional sequel title");
  MovieSuggestions.Option half=movie("The Lion King 1½","2004","tt0318403");
  check(MovieSuggestions.rank("lion king",Arrays.asList(movie("The Lion King","1994","tt0110357"),half),MovieSuggestions.LIMIT).contains(half),"broad franchise search includes fractional sequel");
  check(MovieSuggestions.terms("lion king").contains("lion king 1½"),"broad franchise queries probe fractional sequels");
  MovieSuggestions.Option aliased=new MovieSuggestions.Option(half.title,half.year,half.imdb,"","https://www.rottentomatoes.com/m/lion_king_1_12","","",new MovieDetails("","","","77","2004"),2,Arrays.asList("The Lion King 3: Hakuna Matata"));
  for(String q:Arrays.asList("lion king 1/2","lion king 1½","lion king 1.5","king lion 1/2","loin king 1/2","lion king 3 hakuna matata")){
   List<MovieSuggestions.Option> ranked=MovieSuggestions.rank(q,Arrays.asList(half,aliased,movie("The Lion King","1994","tt0110357")),12);
   check(!ranked.isEmpty()&&ranked.get(0).imdb.equals(half.imdb),"correct identity: "+q);
   check(ranked.get(0).link.contains("rottentomatoes.com"),"independent verified metadata source survives merge");
  }
  MovieSuggestions.Option superman=movie("Superman","1978","tt0078346");
  MovieSuggestions.Option btf=movie("Back to the Future","1985","tt0088763");
  List<MovieSuggestions.Option> spacingPool=Arrays.asList(half,aliased,superman,btf,matrix,wonder,reloaded);
  for(String q:Arrays.asList("lionking1/2","li on ki ng 1/2","thelionking1½","  lion   king   1/2  ")){
   check(MovieSuggestions.rank(q,spacingPool,12).get(0).imdb.equals(half.imdb),"spacing tolerant fractional title: "+q);
  }
  for(String q:Arrays.asList("super man","su per man","s u p e r m a n"))check(MovieSuggestions.rank(q,spacingPool,12).get(0).imdb.equals(superman.imdb),"split title "+q);
  for(String q:Arrays.asList("backtothefuture","back to thefu ture","back  to  the future","backtothefut"))check(MovieSuggestions.rank(q,spacingPool,12).get(0).imdb.equals(btf.imdb),"compact title or partial "+q);
  check(MovieSuggestions.rank("thematrix",spacingPool,12).get(0).imdb.equals(matrix.imdb),"joined leading article");
  check(MovieSuggestions.rank("wonderwoman 1984",spacingPool,12).get(0).imdb.equals(wonder.imdb),"joined numeric title");
  check(MovieSuggestions.rank("thematrix 2003",spacingPool,12).stream().noneMatch(o->o.imdb.equals(matrix.imdb)),"wrong year stays excluded");
  check(MovieSuggestions.providerTerms("super man",spacingPool).get(0).equals("Superman"),"verified canonical provider query");
  check(MovieSuggestions.providerTerms("super man",Collections.emptyList()).get(1).equals("superman"),"joined provider fallback without local record");
  check(MovieSuggestions.spacingQueryKeys("li on king 1/2").contains("lionkingoneandhalf"),"joined index includes fractional title");
  check(MovieSuggestions.providerTerms("l").size()==1,"one-character search uses only one exact query");
  check(MovieSuggestions.providerTerms("lion king").contains("lion king 1½")&&MovieSuggestions.providerTerms("lion king").size()<=6,"bounded franchise probes retain fractional sequels");
  check(MovieSuggestions.providerTerms("lion king 1/2").contains("lion king 1½"),"fractional query has canonical alternate");
  cache.put("matrix",found,true);check(cache.fresh("The Matrix"),"completed query can reuse recent results without another network wave");
  check(!cache.fresh("matrix reload"),"different input is not marked complete");
  MovieSuggestions.Option enriched=new MovieSuggestions.Option(matrix.title,matrix.year,matrix.imdb,matrix.tmdb,matrix.link,matrix.poster,matrix.localPoster,new MovieDetails("A new synopsis","Drama","","",matrix.year),matrix.priority);
  check(MovieSuggestions.sameVisuals(Collections.singletonList(matrix),Collections.singletonList(enriched))&&!MovieSuggestions.sameResults(Collections.singletonList(matrix),Collections.singletonList(enriched)),"metadata-only changes do not require a list redraw");
  MovieSuggestions.Option bttf=new MovieSuggestions.Option("Back to the Future","1985","https://www.imdb.com/title/tt0088763/","","","","",new MovieDetails("A teenager travels through time in a car.","Science Fiction","","116","1985"),2,Arrays.asList("BTTF"),new SearchIntelligence.Data("Michael J. Fox|Christopher Lloyd|Robert Zemeckis","teenager time travel car 1955","Back to the Future",100));
  MovieSuggestions.Option other=movie("Future World","2018","tt5737536");
  check(MovieSuggestions.score("bttf",bttf)>250,"initials and aliases");
  check(MovieSuggestions.score("movies with Christopher Lloyd",bttf)>0,"actor intent");
  check(MovieSuggestions.score("films directed by Robert Zemeckis",bttf)>0,"director intent");
  check(MovieSuggestions.score("Back to the Future with Christopher Lloyd",bttf)>350,"mixed title and actor");
  MovieSuggestions.Option darkKnight=new MovieSuggestions.Option("The Dark Knight","2008","https://www.imdb.com/title/tt0468569/","","","","",new MovieDetails("","","","","2008"),2,Collections.emptyList(),new SearchIntelligence.Data("Heath Ledger|Christopher Nolan","","The Dark Knight trilogy|Batman in film",100));
  check(MovieSuggestions.score("Batman movie with Heath Ledger",darkKnight)>350,"actor plus franchise name");
  check(MovieSuggestions.score("Batman movie with Michael J. Fox",darkKnight)==0,"reject unverified actor even if franchise matches");
  check(MovieSuggestions.score("movie about teenager time travel car",bttf)>0,"plot intent");
  check(MovieSuggestions.score("movie about teenager time travel car",other)==0,"plot evidence rejection");
  check(MovieSuggestions.score("Back to the Future 1999",bttf)==0,"wrong year still excluded");
  check(SearchIntelligence.phoneticMatch("nite","night"),"sounds-like spelling");
  check(SearchIntelligence.ftsTerms("matrix OR * \"")!=null,"safe full text query");
  // Compare the prepared scorer against the existing import matcher on
  // exact, fuzzy, alias, numeric title and year-sensitive queries.
  for(String q:Arrays.asList("matrix","matrx","matrix 1999","matrix re","dune 3","grinch","wonder woman 1984","brand new day","king lion","lion king 1/2"))
   for(MovieSuggestions.Option option:Arrays.asList(matrix,reloaded,oldMatrix,wonder,dune1984,half,movie("Spider-Man: Brand New Day","2026","tt9999999"))){
    int before=ShareImport.matchQuality(q,option.title,option.year),after=new ShareImport.LiveMatcher(q).score(option.matchProfile,option.year);
    check(before==after,"prepared scorer parity "+q+" / "+option.title+" "+before+" vs "+after);
   }
  // Simulate a heavily populated cache with overlapping provider responses.
  List<MovieSuggestions.Option> large=new ArrayList<>();
  for(int i=0;i<600;i++)large.add(movie("Film of the Galaxy "+i,""+(1990+i%34),"tt"+(1000000+i)));
  large.add(half);
  MovieSuggestions.Cache stress=new MovieSuggestions.Cache();
  for(int i=0;i<32;i++)stress.put("query"+i,large.subList(i*10,i*10+180));
  stress.put("lion king",large);
  check(stress.candidates().size()==601,"cache deduplicates overlapping results once");
  long began=System.nanoTime();
  for(String q:Arrays.asList("l","li","lio","lion","lion k","lion king","lion king 1/2")){
   List<MovieSuggestions.Option> results=stress.recent(q);check(!results.isEmpty()&&results.get(0).imdb.equals(half.imdb),"rapid prefix lookup "+q);
  }
  long elapsed=(System.nanoTime()-began)/1000000;
  check(elapsed<2500,"large-cache regression: seven prefix queries should not take seconds ("+elapsed+" ms)");
  System.out.println("Live ranking, prepared matcher parity, cache, alternate-title, and rapid prefix checks passed ("+elapsed+" ms for seven large-cache queries).");
 }
}
