package com.jayflyhigh.marquee.home;
import java.nio.file.*;
import java.util.*;
import org.json.*;
import org.jsoup.Jsoup;
public class LiveProviderSearchTest {
 static Path inputs;
 static String read(String name)throws Exception{return Files.readString(inputs.resolve(name));}
 static void check(boolean x,String label){if(!x)throw new AssertionError(label);}
 public static void main(String[] args)throws Exception{
  inputs=Path.of(args[0]);
  List<MovieSuggestions.Option> all=new ArrayList<>();
  for(String name:new String[]{"imdb.json","imdb2.json","imdb3.json"})for(ShareImport.Film film:Importer.imdbEntries(read(name)))all.add(MovieSuggestions.Option.imdb(film));
  all.addAll(Importer.wikipediaOptions(new JSONObject(read("wiki.json"))));
  all.addAll(Importer.wikiEntityOptions(Collections.singletonList("Q223217"),new JSONObject(read("wd_entity")).getJSONObject("entities")));
  for(String q:new String[]{"lion king 1/2","lion king 1½","lion king 1.5","king lion 1/2","loin king 1/2","lion king 3 hakuna matata"}){
   List<MovieSuggestions.Option> ranked=MovieSuggestions.rank(q,all,MovieSuggestions.LIMIT);
   check(!ranked.isEmpty(),"empty: "+q);
   MovieSuggestions.Option best=ranked.get(0);
   check(best.imdb.contains("tt0318403")&&best.year.equals("2004")&&!best.poster.isEmpty(),"wrong result: "+q+" "+best.title);
   check(best.link.endsWith("/m/lion_king_1_12"),"missing verified RT source");
   System.out.println(q+" => "+best.title+" ("+best.year+") "+best.imdb+" poster="+SuggestionPoster.thumbnail(best.poster));
  }
  List<MovieSuggestions.Option> broad=MovieSuggestions.rank("lion king",all,MovieSuggestions.LIMIT);
  check(broad.stream().anyMatch(x->x.imdb.contains("tt0318403"))&&broad.stream().anyMatch(x->x.imdb.contains("tt0120131")),"missing direct-to-video movies");
  check(broad.stream().noneMatch(x->x.imdb.contains("tt10713136")),"included video game");
  String rt="https://www.rottentomatoes.com/m/lion_king_1_12";
  MovieDetails facts=MovieDetails.rottenTomatoes(Jsoup.parse(read("rt"),rt),"The Lion King 1½",rt);
  check(!facts.needsMore()&&facts.rating.equals("G")&&facts.duration.equals("1 HR 17 MIN")&&facts.release.equals("Feb 10, 2004"),"metadata incomplete: "+facts.rating+" "+facts.duration+" "+facts.release+" "+facts.genre);
  System.out.println("Actual RT facts: "+facts.rating+" | "+facts.duration+" | "+facts.release+" | "+facts.genre);
 }
}
