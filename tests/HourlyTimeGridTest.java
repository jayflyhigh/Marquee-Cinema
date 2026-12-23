import com.jayflyhigh.marquee.home.Schedule;
import java.time.*;
import java.util.*;
public class HourlyTimeGridTest {
 static int n=0;
 static void check(boolean v,String label){if(!v)throw new AssertionError(label);n++;}
 public static void main(String[] args){
  LocalDate today=LocalDate.of(2026,12,20),tomorrow=today.plusDays(1);
  LocalDateTime now=today.atTime(14,20);
  var am=Schedule.hourRows(tomorrow,false,now);var pm=Schedule.hourRows(tomorrow,true,now);
  check(am.size()==12&&pm.size()==12,"Twelve rows per half-day");
  for(int i=0;i<12;i++){
   check(am.get(i).length==2&&am.get(i)[0]==i*60&&am.get(i)[1]==i*60+30,"AM hour row "+i);
   check(pm.get(i).length==2&&pm.get(i)[0]==720+i*60&&pm.get(i)[1]==750+i*60,"PM hour row "+i);
  }
  var partial=Schedule.hourRows(today,true,now);
  check(partial.get(0)[0]==-1&&partial.get(0)[1]==870,"2:30 PM remains in the right cell when 2:00 PM has passed");
  check(partial.get(1)[0]==900&&partial.get(1)[1]==930,"Next hour is aligned correctly");
  check(partial.get(partial.size()-1)[0]==1380&&partial.get(partial.size()-1)[1]==1410,"Correct closing row");
  check(Schedule.hourRows(today,false,now).isEmpty(),"Passed AM rows are hidden");
  var atNoon=Schedule.hourRows(today,true,today.atTime(12,0));
  check(atNoon.get(0)[0]==720&&atNoon.get(0)[1]==750,"Noon row starts correctly");
  var end=Schedule.hourRows(today,true,today.atTime(23,15));
  check(end.size()==1&&end.get(0)[0]==-1&&end.get(0)[1]==1410,"Only final half-hour remains at night");
  check(Schedule.hourRows(today,true,today.atTime(23,31)).isEmpty(),"No past times offered");
  check(Schedule.hourRows(today.minusDays(1),true,now).isEmpty(),"Past date disabled");
  System.out.println(n+" hourly two-column showtime checks passed.");
 }
}
