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
 public static String shareSubject(String title,String savedDate,int minute){
  return value(title).replaceAll("[\\r\\n]+"," ")+" | Marquee Cinema • "+date(savedDate)+" at "+time(minute);
 }
 private static String html(String raw){
  return raw==null?"":raw.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");
 }
 /** Self-contained, responsive email markup with no external artwork or tracking. */
 public static String shareHtml(String title,String savedDate,int minute,String location,int[] counts){
  String room=location==null||location.trim().isEmpty()?"Location not set":location.trim();
  StringBuilder out=new StringBuilder("<div style='font-family:Arial,Helvetica,sans-serif;color:#252129;background:#ffffff;padding:12px;'>");
  out.append("<table role='presentation' cellpadding='0' cellspacing='0' width='100%' style='max-width:560px;margin:auto;border:1px solid #ded0c0;background:#f8f0e2;border-radius:12px;overflow:hidden;'>")
     .append("<tr><td style='padding:23px 24px 18px;border-top:5px solid #a82843;'>")
     .append("<div style='font-size:13px;font-weight:bold;letter-spacing:2px;color:#a82843;'>MARQUEE CINEMA</div>")
     .append("<div style='font-size:12px;color:#685b54;margin-top:6px;'>SCREENING RECEIPT</div>")
     .append("<div style='font-size:25px;font-weight:bold;line-height:1.28;margin-top:18px;overflow-wrap:anywhere;'>").append(html(value(title))).append("</div>")
     .append("</td></tr><tr><td style='padding:0 24px 20px;'>")
     .append("<table role='presentation' cellpadding='0' cellspacing='0' width='100%' style='border-top:1px dashed #c7b7a3;'>")
     .append("<tr><td style='padding-top:18px;font-size:11px;font-weight:bold;color:#a82843;letter-spacing:1px;'>SHOWTIME</td></tr>")
     .append("<tr><td style='font-size:16px;padding-top:6px;'>").append(html(date(savedDate))).append("</td></tr>")
     .append("<tr><td style='font-size:32px;font-weight:bold;color:#252129;padding-top:4px;'>").append(html(time(minute))).append("</td></tr>")
     .append("<tr><td style='font-size:11px;font-weight:bold;color:#a82843;letter-spacing:1px;padding-top:18px;'>LOCATION</td></tr>")
     .append("<tr><td style='font-size:17px;font-weight:bold;padding-top:6px;overflow-wrap:anywhere;'>").append(html(room)).append("</td></tr>")
     .append("</table></td></tr><tr><td style='padding:0 24px 20px;'>")
     .append("<table role='presentation' cellpadding='0' cellspacing='0' width='100%' style='border-top:1px dashed #c7b7a3;'>")
     .append("<tr><td colspan='2' style='font-size:11px;font-weight:bold;color:#a82843;letter-spacing:1px;padding:18px 0 10px;'>TICKETS</td></tr>");
  for(TicketLine line:tickets(counts)){
   out.append("<tr><td style='font-size:15px;padding:5px 0;'>").append(html(line.label()))
      .append("</td><td align='right' style='font-size:15px;font-weight:bold;color:#685b54;'>FREE</td></tr>");
  }
  out.append("<tr><td style='border-top:1px dashed #c7b7a3;padding-top:15px;font-size:14px;font-weight:bold;'>")
     .append(html(ticketCount(counts))).append("</td><td align='right' style='border-top:1px dashed #c7b7a3;padding-top:15px;font-size:24px;font-weight:bold;color:#a82843;'>FREE</td></tr>")
     .append("</table></td></tr><tr><td style='background:#252129;color:#f8f0e2;padding:17px 24px;font-size:13px;letter-spacing:.4px;'>Enjoy your home cinema showtime.</td></tr></table></div>");
  return out.toString();
 }
 public static String compactMovieInfo(String rating,String runtime){
  ArrayList<String> values=new ArrayList<>();String r=MovieFormat.rating(rating),d=MovieFormat.duration(runtime);
  if(!r.isEmpty())values.add(r);if(!d.isEmpty())values.add(d);return String.join("  ·  ",values);
 }
}
