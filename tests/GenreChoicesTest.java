import com.jayflyhigh.marquee.home.GenreChoices;
import java.util.*;

public class GenreChoicesTest {
 static int n=0;
 static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);n++;}
 static GenreChoices.Row row(List<GenreChoices.Row> rows,String name){
  for(GenreChoices.Row row:rows)if(row.name.equals(name))return row;
  throw new AssertionError("Missing menu row: "+name);
 }
 public static void main(String[] args){
  List<String> genres=Arrays.asList("Action","Comedy","Horror","Science Fiction","Sci-Fi","Film Noir","Romantic Comedy","Custom Genre","action");
  List<String> saved=new ArrayList<>(Arrays.asList("Action, Comedy","action; sci-fi | Action","Horror / Sci-Fi","Romantic Comedy","Science Fiction, Sci-Fi, SCIENCE-FICTION","Custom Genre",""));
  Map<String,Integer> counts=GenreChoices.counts(saved);
  check(counts.get("all movies")==7,"All Movies includes unclassified saved movies");
  check(counts.get("action")==2,"Repeated genre within one saved movie counts once");
  check(counts.get("comedy")==1,"Comedy not inflated by Romantic Comedy");
  check(counts.get("science fiction")==3,"Science fiction aliases counted once per movie");
  check(counts.get("horror")==1,"Slash delimited genre");
  check(counts.get("custom genre")==1,"Custom genre counted");
  check(!counts.containsKey("film noir"),"Unsaved genre has no count");
  check(GenreChoices.matches("Action, Comedy","action"),"Case-insensitive filter");
  check(GenreChoices.matches(" SCI-FI ","Science Fiction"),"Alias filter for canonical name");
  check(GenreChoices.matches("Science Fiction","sci-fi"),"Legacy alias filter works both ways");
  check(!GenreChoices.matches("Dark Comedy","Comedy"),"Exact genre matching");
  check(GenreChoices.matches("","All Movies"),"All Movies includes unclassified movies");
  check(!GenreChoices.matches("","Horror"),"Unclassified movie not shown under specific filter");
  check(GenreChoices.counts(Collections.emptyList()).get("all movies")==0,"Empty library total");
  check(GenreChoices.counts(Arrays.asList(null,"All Movies")).get("all movies")==2,"Null and reserved label cannot inflate totals");
  List<String> options=GenreChoices.choices(genres,"");
  check(options.get(0).equals("All Movies"),"All Movies always first");
  check(options.size()==8,"Case and science fiction aliases merged");
  check(options.subList(1,options.size()).equals(Arrays.asList("Action","Comedy","Custom Genre","Film Noir","Horror","Romantic Comedy","Science Fiction")),"Alphabetical order");
  check(GenreChoices.choices(genres,"sci-fi").equals(Arrays.asList("Science Fiction")),"Search by alias");
  check(GenreChoices.choices(genres,"come").equals(Arrays.asList("Comedy","Romantic Comedy")),"Search substring");
  check(GenreChoices.choices(genres,"missing").isEmpty(),"No matching genre search state");
  check(GenreChoices.canonical(genres," action ").equals("Action"),"Duplicate custom genre resolves to existing label");
  check(GenreChoices.canonical(genres," sci-fi ").equals("Science Fiction"),"Legacy alias resolves");
  check(GenreChoices.canonical(genres," New Genre ").equals("New Genre"),"Custom names preserved");
  List<GenreChoices.Row> rows=GenreChoices.rows(genres,saved,"","Sci-Fi");
  check(row(rows,"Science Fiction").selected,"Correct active selection for alias");
  check(!row(rows,"Action").selected,"Unselected row");
  check(row(rows,"Action").showCount()&&row(rows,"Action").count==2,"Positive count is displayed");
  check(!row(rows,"Film Noir").showCount()&&row(rows,"Film Noir").count==0,"Zero count is hidden");
  check(row(rows,"All Movies").count==7,"Total count shown");
  for(GenreChoices.Row r:rows)check(r.count==saved.stream().filter(g->GenreChoices.matches(g,r.name)).count(),"Count equals actual filtered list: "+r.name);
  saved.add("Comedy, Horror");
  check(row(GenreChoices.rows(genres,saved,"","Horror"),"Horror").count==2,"New saved movie updates count");
  saved.remove(0);
  check(row(GenreChoices.rows(genres,saved,"","Action"),"Action").count==1,"Removing movie updates count");
  saved.set(0,"Film Noir");
  check(row(GenreChoices.rows(genres,saved,"","Action"),"Action").count==0,"Updated metadata removes old genre count");
  check(row(GenreChoices.rows(genres,saved,"","Film Noir"),"Film Noir").count==1,"Updated metadata adds new genre count");
  check(row(GenreChoices.rows(genres,saved,"horr","Horror"),"Horror").count==2,"Search retains true library count");
  System.out.println(n+" genre filter, count, alias, search and update checks passed.");
 }
}
