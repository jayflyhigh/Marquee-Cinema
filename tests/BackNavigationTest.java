import com.jayflyhigh.marquee.home.BackNavigation;
import static com.jayflyhigh.marquee.home.BackNavigation.Destination.*;
import com.jayflyhigh.marquee.home.GenreChoices;
public class BackNavigationTest {
 static int n=0;
 static void check(boolean result,String name){if(!result)throw new AssertionError(name);n++;}
 public static void main(String[] args){
  check(BackNavigation.resolve("home","Action")==ALL_MOVIES,"Back clears Action filter");
  check(BackNavigation.resolve("home","My Genre")==ALL_MOVIES,"Back clears custom filter");
  check(BackNavigation.resolve("home","Science Fiction")==ALL_MOVIES,"Back clears Science Fiction filter");
  check(BackNavigation.resolve("home",GenreChoices.ALL)==SYSTEM,"Back from All Movies delegates to Android");
  check(BackNavigation.resolve("home","all movies")==SYSTEM,"Canonical All Movies also delegates to Android");
  check(BackNavigation.resolve("receipt","Action")==MOVIES,"Receipt returns to current filtered list first");
  check(BackNavigation.resolve("tickets","Action")==SHOWTIMES,"Ticket back keeps showtime navigation");
  check(BackNavigation.resolve("artwork","Action")==SHOWTIMES,"Artwork back keeps showtime navigation");
  check(BackNavigation.resolve("showtimes","Horror")==LEAVE_SHOWTIMES,"Showtimes uses normal return path");
  check(BackNavigation.resolve("import","Horror")==MOVIES,"Back from import returns to filtered movies");
  String filter="Custom Genre";
  if(BackNavigation.resolve("home",filter)==ALL_MOVIES)filter=GenreChoices.ALL;
  check(BackNavigation.resolve("home",filter)==SYSTEM,"Only second back from filtered Movies exits");
  System.out.println(n+" genre Back navigation checks passed.");
 }
}
