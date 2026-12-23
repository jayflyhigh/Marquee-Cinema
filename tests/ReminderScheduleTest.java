import com.jayflyhigh.marquee.home.ReminderSchedule;
import java.time.*;
public class ReminderScheduleTest {
 private static int checks=0;
 private static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);checks++;}
 private static long at(String iso,ZoneId zone){return LocalDateTime.parse(iso).atZone(zone).toInstant().toEpochMilli();}
 public static void main(String[] args){
  ZoneId eastern=ZoneId.of("America/New_York"),pacific=ZoneId.of("America/Los_Angeles");
  long now=at("2026-12-20T10:00",eastern),due=at("2026-12-20T20:30",eastern);
  check(ReminderSchedule.next("2026-12-20",1230,now,eastern)==due,"Same-day showtime at exact local time");
  check(ReminderSchedule.next("2026-12-20",1230,due,eastern)==-1,"One-time alarm does not recur when it fires");
  check(ReminderSchedule.next("2026-12-20",1230,due+1,eastern)==-1,"Past showtime not scheduled again");
  check(ReminderSchedule.next("2026-12-19",1200,now,eastern)==-1,"Past date ignored");
  check(ReminderSchedule.next("2026-12-21",0,now,eastern)==at("2026-12-21T00:00",eastern),"Midnight");
  check(ReminderSchedule.next("2026-12-21",1439,now,eastern)==at("2026-12-21T23:59",eastern),"Last minute of day");
  check(ReminderSchedule.next("2026-12-21",1440,now,eastern)==-1,"Invalid time ignored");
  check(ReminderSchedule.next("2026-12-21",-1,now,eastern)==-1,"No selected time ignored");
  check(ReminderSchedule.next("",1200,now,eastern)==-1,"Empty date ignored");
  check(ReminderSchedule.next("2026-02-30",1200,now,eastern)==-1,"Invalid date ignored");
  check(ReminderSchedule.next("2026-12-21",1200,now,pacific)==at("2026-12-22T04:00",ZoneOffset.UTC),"Timezone change preserves local screening time");
  long beforeDST=at("2027-03-13T12:00",eastern);
  check(ReminderSchedule.next("2027-03-14",1200,beforeDST,eastern)==at("2027-03-15T00:00",ZoneOffset.UTC),"DST applied to future date");
  check(ReminderSchedule.next("2026-12-20",1230,due-1,eastern)==due,"Alarm remains due immediately before scheduled time");
  System.out.println(checks+" one-time showtime reminder checks passed.");
 }
}
