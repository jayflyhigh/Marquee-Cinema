package com.jayflyhigh.marquee.home;
import java.time.*;
import java.time.format.*;
import java.util.*;

/** Read-only receipt formatting. A receipt shows the original saved date,
 * rather than the current date that the showtime editor may use. */
public final class ReceiptFormat {
 private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("EEEE, MMMM d, uuuu",Locale.US);
 private static final String[] TYPES={"Adult","Child","Senior"};
 public static final class TicketLine {
  public final String type;public final int quantity;
  TicketLine(String type,int quantity){this.type=type;this.quantity=quantity;}
  public String label(){return quantity+" × "+type;}
 }
 public static String value(String value){return value==null||value.trim().isEmpty()?"Not available":value.trim();}
 public static String date(String iso){
  try{return LocalDate.parse(iso).format(DATE);}catch(Exception ignored){return "Not set";}
 }
 public static String time(int minute){return minute>=0&&minute<1440?Schedule.time(minute):"Not set";}
 public static List<TicketLine> tickets(int[] counts){
  ArrayList<TicketLine> lines=new ArrayList<>();if(counts!=null)for(int i=0;i<TYPES.length&&i<counts.length;i++)if(counts[i]>0)lines.add(new TicketLine(TYPES[i],counts[i]));return lines;
 }
 public static int total(int[] counts){int n=0;for(TicketLine t:tickets(counts))n+=t.quantity;return n;}
 public static String ticketCount(int[] counts){int n=total(counts);return n+" "+(n==1?"ticket":"tickets");}
 /** Responsive poster width: consume 44% of the usable content width
  * while leaving over half the space for screening details. */
 public static int posterWidth(int contentWidth,int gap,int maximum){
  int usable=Math.max(1,contentWidth-Math.max(0,gap));
  return Math.max(1,Math.min(Math.max(1,maximum),Math.round(usable*.44f)));
 }
 /** Plain-text alternative for messaging clients and unusually long receipts. */
 public static String shareText(String title,String date,int minute,String location,int[] counts){
  StringBuilder out=new StringBuilder("MARQUEE CINEMA\nScreening receipt\n\n");
  out.append(value(title)).append("\n").append(date(date)).append(" • ").append(time(minute))
     .append("\nLocation: ").append(location==null||location.trim().isEmpty()?"Location not set":location.trim())
     .append("\n\nTickets\n");
  for(TicketLine line:tickets(counts))out.append(line.label()).append(" — FREE\n");
  out.append("Total: ").append(ticketCount(counts)).append(" • FREE");
  return out.toString();
 }
 public static String compactMovieInfo(String rating,String runtime){
  ArrayList<String> values=new ArrayList<>();String r=MovieFormat.rating(rating),d=MovieFormat.duration(runtime);
  if(!r.isEmpty())values.add(r);if(!d.isEmpty())values.add(d);return String.join("  ·  ",values);
 }
}
