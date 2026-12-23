package com.jayflyhigh.marquee.home;
import java.time.*;
import java.time.format.*;
import java.util.*;
public final class Schedule {
 public static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("EEE, MMM d",Locale.US);
 public static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("h:mm a",Locale.US);
 public static boolean available(LocalDate d,int m,LocalDateTime now){return !d.isBefore(now.toLocalDate())&&!d.isAfter(now.toLocalDate().plusDays(730))&&m>=0&&m<1440&&!d.atTime(m/60,m%60).isBefore(now)&&!ZoneId.systemDefault().getRules().getValidOffsets(d.atTime(m/60,m%60)).isEmpty();}
 public static boolean available(LocalDate d,int minute,ZonedDateTime now){return available(d,minute,now.toLocalDateTime())&&ReminderSchedule.at(d.toString(),minute,now.getZone())>now.toInstant().toEpochMilli();}
 public static ArrayList<Integer> group(LocalDate d,int start,int end,LocalDateTime now){ArrayList<Integer> out=new ArrayList<>();for(int m=start;m<end;m+=30)if(available(d,m,now))out.add(m);return out;}
 /** A day has two disjoint 24-slot periods, each in 30-minute increments. */
 public static ArrayList<Integer> period(LocalDate d,boolean pm,LocalDateTime now){return group(d,pm?720:0,pm?1440:720,now);}
 /** Align showtimes by clock hour, not by the index in a filtered list.
  * The left cell is :00 and the right cell is :30. A negative cell
  * indicates that the slot has already passed and should not be shown. */
 public static List<int[]> hourRows(LocalDate date,boolean pm,LocalDateTime now){
  List<int[]> rows=new ArrayList<>();
  int start=pm?720:0,end=pm?1440:720;
  for(int hour=start;hour<end;hour+=60){
   int full=available(date,hour,now)?hour:-1;
   int half=available(date,hour+30,now)?hour+30:-1;
   if(full>=0||half>=0)rows.add(new int[]{full,half});
  }
  return rows;
 }
 public static boolean isPm(int minute){return minute>=720;}
 /** Start with a saved time's period or the first available showtime.
  * A later date can offer the full morning regardless of today's time. */
 public static boolean preferredPeriod(LocalDate date,int savedMinute,LocalDateTime now){
  if(savedMinute>=0&&savedMinute<1440){boolean pm=isPm(savedMinute);if(!period(date,pm,now).isEmpty())return pm;}
  if(!period(date,false,now).isEmpty())return false;
  return true;
 }
 public static boolean availablePeriod(LocalDate date,boolean pm,LocalDateTime now){
  if(period(date,pm,now).isEmpty()&&!period(date,!pm,now).isEmpty())return !pm;
  return pm;
 }
 public static String time(int m){return LocalTime.of(m/60,m%60).format(TIME);}
}
