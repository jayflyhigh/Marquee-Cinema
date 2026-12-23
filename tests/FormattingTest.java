import com.jayflyhigh.marquee.home.MovieFormat;
import com.jayflyhigh.marquee.home.Schedule;
import java.time.*;
public class FormattingTest {
 static int n=0;
 static void check(Object expected,Object actual){n++;if(!expected.equals(actual))throw new AssertionError(expected+" != "+actual);}
 public static void main(String[] args){
  check("2 HR 31 MIN",MovieFormat.duration("PT2H31M"));check("2 HR 31 MIN",MovieFormat.duration("151 minutes"));
  check("2 HR 31 MIN",MovieFormat.duration("2h31min"));check("2 HR 31 MIN",MovieFormat.duration("2 hr 31 mins"));
  check("2 HR 31 MIN",MovieFormat.duration("2:31"));check("2 HR 0 MIN",MovieFormat.duration("120"));
  check("45 MIN",MovieFormat.duration("PT45M"));check("","".equals(MovieFormat.duration(""))?"":"wrong");
  check("Dec 18, 2026",MovieFormat.release("2026-12-18"));check("Dec 18, 2026",MovieFormat.release("December 18, 2026 (USA)"));
  check("Dec 18, 2026",MovieFormat.release("18 December 2026"));check("PG13",MovieFormat.rating("PG-13"));check("ACTION",MovieFormat.genres("Action"));
  LocalDate date=LocalDate.of(2026,12,20);LocalDateTime now=date.atTime(14,20);
  check(true,Schedule.group(date,0,720,now).isEmpty());check(870,Schedule.group(date,720,1080,now).get(0));
  check(12,Schedule.group(date,1080,1440,now).size());check(24,Schedule.group(date.plusDays(1),0,720,now).size());
  check(false,Schedule.available(date,840,now));check(false,Schedule.available(date.minusDays(1),1430,now));check(false,Schedule.available(LocalDate.of(2027,1,1),30,now));
  check("2:30 PM",Schedule.time(870));check(true,Schedule.group(date,1080,1440,date.atTime(23,55)).isEmpty());
  System.out.println(n+" formatting and scheduling checks passed");
 }
}
