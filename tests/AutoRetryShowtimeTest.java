import com.jayflyhigh.marquee.home.*;
import java.time.*;
import java.util.*;
public class AutoRetryShowtimeTest {
 static int n=0;
 static void check(boolean p,String label){if(!p)throw new AssertionError(label);n++;}
 public static void main(String[] args){
  LocalDate d=LocalDate.of(2026,12,20),future=d.plusDays(1);
  LocalDateTime now=d.atTime(14,20);
  var am=Schedule.period(future,false,now);var pm=Schedule.period(future,true,now);
  check(am.size()==24&&pm.size()==24,"24 slots in each half of a complete day");
  check(am.get(0)==0&&am.get(23)==690,"AM begins 12:00 AM and ends 11:30 AM");
  check(pm.get(0)==720&&pm.get(23)==1410,"PM begins 12:00 PM and ends 11:30 PM");
  ArrayList<Integer> complete=new ArrayList<>(am);complete.addAll(pm);
  check(complete.size()==48&&new HashSet<>(complete).size()==48,"48 distinct half-hour showtimes");
  boolean step=true;for(int i=1;i<complete.size();i++)step&=complete.get(i)-complete.get(i-1)==30;
  check(step,"No skipped or duplicate half-hours between periods");
  check(Schedule.time(0).equals("12:00 AM")&&Schedule.time(720).equals("12:00 PM"),"Midnight and noon correct");
  check(Schedule.time(690).equals("11:30 AM")&&Schedule.time(1410).equals("11:30 PM"),"Final showtimes correct");
  check(Schedule.period(d,false,now).isEmpty()&&Schedule.period(d,true,now).get(0)==870,"Today still hides passed showtimes");
  check(Schedule.period(d,false,d.atTime(11,20)).equals(Arrays.asList(690)),"Last AM slot before noon");
  check(Schedule.period(d,true,d.atTime(11,20)).size()==24,"PM stays full before noon");
  check(Schedule.period(d,true,d.atTime(23,31)).isEmpty(),"After final showtime today, no time offered");
  check(Schedule.period(d.minusDays(1),true,now).isEmpty(),"Past dates unavailable");
  check(Schedule.period(LocalDate.of(2027,1,1),false,now).size()==24,"Future year available");
  check(Schedule.preferredPeriod(d,-1,now),"Default to PM when all AM times passed");
  check(!Schedule.preferredPeriod(future,-1,now),"Default to AM for unrestricted dates");
  check(Schedule.preferredPeriod(future,900,now)&&!Schedule.preferredPeriod(future,60,now),"Saved showtime selects its own period");
  check(Schedule.preferredPeriod(d,60,now),"Past saved AM time opens to remaining PM times");
  check(Schedule.availablePeriod(d,false,now),"Date change automatically uses another period with times");
  check(!Schedule.availablePeriod(future,false,now)&&Schedule.availablePeriod(future,true,now),"Date change preserves chosen period when available");

  MetadataRetry gate=new MetadataRetry();
  check(gate.begin("film",1000),"Initial lookup starts immediately");
  check(gate.active("film")&&!gate.begin("film",1000),"Repeated receipt redraw does not start duplicate");
  gate.finish("film","film",true,false,2000);
  check(!gate.active("film")&&gate.next("film")==4000,"First incomplete pass retries after 2s");
  check(!gate.begin("film",3999)&&gate.begin("film",4000),"Automatic retry starts when due, not before");
  gate.finish("film","film",true,false,5000);
  check(gate.next("film")==10000,"Repeated misses back off");
  check(gate.begin("film",10000),"Second automatic pass begins");
  gate.finish("film","film|full-date",true,true,11000);
  check(!gate.active("film")&&gate.next("film|full-date")==13000,"Partial progress and updated release identity trigger short follow-up");
  check(!gate.begin("film|full-date",12999)&&gate.begin("film|full-date",13000),"Refreshed receipt cannot bypass retry gate");
  gate.finish("film|full-date","film|full-date",false,true,14000);
  check(!gate.active("film|full-date")&&gate.next("film|full-date")==0,"Complete movie stops retry scheduling");
  check(gate.begin("one",15000)&&gate.begin("two",15000),"Two concurrent movie requests permitted");
  check(!gate.begin("three",15000)&&gate.activeCount()==2,"No unbounded queue when switching receipts");
  gate.finish("one","one",false,false,16000);
  check(gate.begin("three",16000),"Foreground target can proceed when worker available");
  gate.finish("two","two",false,false,16000);gate.finish("three","three",false,false,16000);
  long t=0;
  for(int i=0;i<3;i++){check(gate.begin("missing",t),"Bounded automatic follow-up "+i);gate.finish("missing","missing",true,false,t);if(i<2)t=gate.next("missing");}
  check(gate.exhausted("missing")&&!gate.begin("missing",Long.MAX_VALUE),"No endless unavailable lookup");
  check(gate.begin("missing",t,true),"Explicit retry bypasses the exhausted gate");
  check(!gate.begin("missing",t,true),"Explicit retry cannot duplicate an active request");
  gate.finish("missing","missing",true,false,t);
  check(!gate.exhausted("missing")&&gate.next("missing")==t+2000,"Manual retry gets fresh retry budget");
  MetadataRetry stale=new MetadataRetry();
  check(stale.begin("old",0)&&stale.begin("new",0),"Different identity jobs can overlap");
  stale.finish("old","new",true,true,10);
  check(stale.active("new"),"Earlier job cannot overwrite newer active job");
  stale.finish("new","new",false,true,20);check(stale.activeCount()==0,"Finish clears all active requests");
  System.out.println(n+" automatic retry and AM/PM showtime checks passed.");
 }
}
