package com.jayflyhigh.marquee.home;
import java.time.*;
public final class V32RegressionTest {
 static int checks;
 static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);checks++;}
 public static void main(String[] args){
  LocalDateTime now=LocalDateTime.of(2026,12,31,22,30);LocalDate next=LocalDate.of(2027,1,1);
  check(Schedule.available(next,7,now),"new year/custom minute");
  check(Schedule.available(now.toLocalDate().plusDays(365),1439,now),"one year in advance");
  check(Schedule.available(LocalDate.of(2028,2,29),720,now),"leap day");
  check(!Schedule.available(now.toLocalDate(),1349,now),"past minute");
  check(!Schedule.available(next,1440,now),"invalid minute");
  check(Schedule.time(7).equals("12:07 AM")&&Schedule.time(727).equals("12:07 PM"),"AM/PM exact minute");
  ZoneId eastern=ZoneId.of("America/New_York");
  check(ReminderSchedule.at("2027-03-14",150,eastern)==-1,"nonexistent DST time rejected");
  check(ReminderSchedule.at("2027-11-07",90,eastern)==Instant.parse("2027-11-07T05:30:00Z").toEpochMilli(),"ambiguous DST selects earlier offset");
  check(ReminderSchedule.at("2028-02-29",727,eastern)>0,"leap day reminder");
  check(ScreeningIdentity.same("Dune","2021","https://www.imdb.com/title/tt1160419/?ref=search","","Dune","2021","https://imdb.com/title/tt1160419/",""),"canonical movie id");
  check(!ScreeningIdentity.same("Dune","1984","","","Dune","2021","",""),"remakes separate");
  check(!ScreeningIdentity.same("Dune","2021","https://imdb.com/title/tt1160419/","","Dune","2021","https://imdb.com/title/tt9999999/",""),"different IDs separate");
  check(!ScreeningIdentity.same("Dune","2021","https://www.google.com/search?q=dune","","Batman","2021","https://www.google.com/search?q=batman",""),"search endpoint is not movie identity");
  check(ScreeningIdentity.same("Dune: Part Two","2024","","","Dune Part Two","2024","",""),"title punctuation");
  check(NetworkSafety.syntax("https://www.imdb.com/title/tt1160419/"),"public HTTPS syntax");
  for(String bad:new String[]{"http://example.com","https://127.0.0.1","https://[::1]","https://user@example.com","https://test.local","https://example.com:8443","file:///etc/passwd","https://localhost"})check(!NetworkSafety.syntax(bad),"reject "+bad);
  System.out.println(checks+" v3.2 regression checks passed");
 }
}
