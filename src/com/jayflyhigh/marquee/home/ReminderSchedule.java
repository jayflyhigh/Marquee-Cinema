package com.jayflyhigh.marquee.home;
import java.time.*;

/** Convert a saved movie's local showtime to one future wall-clock alarm.
 * No daily/weekly recurrence. Only the notification's sound may loop. */
public final class ReminderSchedule {
 public static long at(String date,int minute,ZoneId zone){
  if(minute<0||minute>=1440)return -1;
  try{LocalDateTime time=LocalDate.parse(date).atTime(minute/60,minute%60);if(zone.getRules().getValidOffsets(time).isEmpty())return -1;return time.atZone(zone).toInstant().toEpochMilli();}catch(Exception e){return -1;}
 }
 public static long next(String date,int minute,long nowMs,ZoneId zone){
  if(minute<0||minute>=1440)return -1;
  try{
   long when=at(date,minute,zone);
   return when>nowMs?when:-1;
  }catch(Exception ignored){return -1;}
 }
}
