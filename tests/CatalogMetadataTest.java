import com.jayflyhigh.marquee.home.*;
import java.util.*;

public class CatalogMetadataTest {
 static int n;
 static void check(boolean c,String label){if(!c)throw new AssertionError(label);n++;}
 static CatalogMetadata.Entry film(String id,String title,String date,String kind,String rating,long runtime){
  return new CatalogMetadata.Entry(id,title,kind,date,"A fictional test synopsis used only to exercise the parser.", "Animation", rating, runtime);
 }
 public static void main(String[] args){
  CatalogMetadata.Entry old=film("100","How the Grinch Stole Christmas","2000-11-17T08:00:00Z","feature-movie","PG",6240000L);
  CatalogMetadata.Entry grinch=film("101","Dr. Seuss’ The Grinch","2018-11-09T08:00:00Z","feature-movie","PG",5160000L);
  CatalogMetadata.Entry special=film("102","The Grinch","1966-12-18T08:00:00Z","feature-movie","G",1500000L);
  CatalogMetadata.Entry soundtrack=film("103","The Grinch","2018-11-09T08:00:00Z","album","PG",5160000L);
  CatalogMetadata.Entry bundle=film("104","The Grinch & The Lorax","2018-11-09T08:00:00Z","feature-movie","PG",10000000L);
  List<CatalogMetadata.Entry> results=Arrays.asList(old,soundtrack,special,bundle,grinch);
  check(CatalogMetadata.choose(results,"The Grinch","2018")==grinch,"2018 film verified despite author's prefix and earlier adaptations");
  check(CatalogMetadata.choose(results,"Grinch","2018")==grinch,"leading article may be omitted");
  check(CatalogMetadata.choose(results,"The Grinch","2001")==null,"wrong release year rejected");
  check(CatalogMetadata.choose(Arrays.asList(soundtrack,bundle),"The Grinch","2018")==null,"never use an album or movie bundle");
  MovieDetails info=grinch.details();
  check(info.description.contains("test synopsis"),"description loaded");
  check(info.genre.equals("Animation")&&info.rating.equals("PG"),"genre and content rating loaded");
  check(info.duration.equals("1 HR 26 MIN")&&info.release.equals("Nov 9, 2018"),"runtime converted and full ISO release date loaded");
  check(!info.needsMore(),"full result ends lookup");
  MovieDetails existing=new MovieDetails("","","","","2018");
  check(!existing.fillVerified(info).needsMore(),"title and year only can fill every missing detail in one response");
  check(CatalogMetadata.choose(Arrays.asList(film("a","Example","2001-01-01","feature-movie","G",5400000),film("b","Example","2020-01-01","feature-movie","PG",5400000)),"Example","")==null,"do not choose an ambiguous remake");
  check(CatalogMetadata.searchUrl("The Grinch").contains("media=movie&entity=movie")&&CatalogMetadata.searchUrl("The Grinch").contains("term=The+Grinch"),"movie-only API request");
  System.out.println(n+" direct catalog metadata and Grinch regression checks passed.");
 }
}
