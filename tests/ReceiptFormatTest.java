import com.jayflyhigh.marquee.home.ReceiptFormat;
public class ReceiptFormatTest {
 static int checks=0;
 static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);checks++;}
 public static void main(String[] args){
  check(ReceiptFormat.date("2026-12-20").equals("Sunday, December 20, 2026"),"Full saved screening date");
  check(ReceiptFormat.date("2025-01-02").equals("Thursday, January 2, 2025"),"Past showtime remains unchanged");
  check(ReceiptFormat.date("2027-03-05").equals("Friday, March 5, 2027"),"Year not reset");
  check(ReceiptFormat.date("bad").equals("Not set"),"Malformed saved date safe");
  check(ReceiptFormat.date("").equals("Not set"),"Missing saved date safe");
  check(ReceiptFormat.time(0).equals("12:00 AM"),"Midnight");
  check(ReceiptFormat.time(720).equals("12:00 PM"),"Noon");
  check(ReceiptFormat.time(1230).equals("8:30 PM"),"Night showtime");
  check(ReceiptFormat.time(-1).equals("Not set")&&ReceiptFormat.time(1440).equals("Not set"),"Invalid showtime safe");
  int[] counts={2,1,3};
  var lines=ReceiptFormat.tickets(counts);
  check(lines.size()==3&&lines.get(0).label().equals("2 × Adult")&&lines.get(1).label().equals("1 × Child")&&lines.get(2).label().equals("3 × Senior"),"Itemized actual ticket counts");
  check(ReceiptFormat.ticketCount(counts).equals("6 tickets"),"Total admission count");
  check(ReceiptFormat.tickets(new int[]{0,1,0}).size()==1,"Zero-quantity lines omitted");
  check(ReceiptFormat.ticketCount(new int[]{0,1,0}).equals("1 ticket"),"Singular ticket label");
  check(ReceiptFormat.tickets(null).isEmpty()&&ReceiptFormat.ticketCount(null).equals("0 tickets"),"Missing ticket records safe");
  check(ReceiptFormat.ticketCount(new int[]{2,-3}).equals("2 tickets"),"Invalid negative quantity ignored");
  check(ReceiptFormat.value("  Living Room  ").equals("Living Room"),"Actual location");
  check(ReceiptFormat.value(" ").equals("Not available"),"Missing metadata not invented");
  check(ReceiptFormat.compactMovieInfo("PG-13","PT2H31M").equals("PG13  ·  2 HR 31 MIN"),"Rating and duration formatted");
  check(ReceiptFormat.compactMovieInfo("","").isEmpty(),"No fake rating or duration");
  check(ReceiptFormat.posterWidth(290,12,160)==122,"360dp phone poster enlarged from 82dp to 122dp");
  check(ReceiptFormat.posterWidth(323,12,160)==137,"393dp phone poster uses available width");
  check(ReceiptFormat.posterWidth(250,12,160)==105,"Narrow phone retains usable showtime column");
  check(ReceiptFormat.posterWidth(482,12,160)==160,"Large-screen poster capped to fit receipt");
  check(ReceiptFormat.posterWidth(10,12,160)==1,"Extremely narrow layout has safe positive size");
  String shared=ReceiptFormat.shareText("Example Movie","2027-03-05",1277,"Bedroom",new int[]{2,1,0});
  check(shared.contains("MARQUEE CINEMA")&&shared.contains("Example Movie"),"Share receipt brand and film");
  check(shared.contains("Friday, March 5, 2027")&&shared.contains("9:17 PM"),"Share exact saved date and custom time");
  check(shared.contains("Location: Bedroom")&&shared.contains("2 × Adult")&&shared.contains("1 × Child")&&!shared.contains("Senior")&&shared.contains("3 tickets"),"Share screening location and exact ticket breakdown");
  String unavailable=ReceiptFormat.shareText("Old receipt","2025-01-02",0,"",null);
  check(unavailable.contains("Thursday, January 2, 2025")&&unavailable.contains("12:00 AM")&&unavailable.contains("Location not set"),"Past and incomplete receipts can be shared");
  String email=ReceiptFormat.shareHtml("A < B & \"C\"","2027-03-05",1277,"Living <Room>",new int[]{2,1,0});
  check(email.contains("A &lt; B &amp; &quot;C&quot;")&&email.contains("Living &lt;Room&gt;")&&!email.contains("<Room>"),"Email escapes all user-entered text");
  check(email.contains("MARQUEE CINEMA")&&email.contains("Friday, March 5, 2027")&&email.contains("9:17 PM")&&email.contains("2 × Adult")&&email.contains("3 tickets"),"Styled email preserves screening details");
  check(email.contains("max-width:560px")&&!email.contains("<img"),"Email has responsive self-contained markup without external content");
  check(ReceiptFormat.shareSubject("Example\nMovie","2027-03-05",1277).contains("Example Movie | Marquee Cinema"),"Email subject contains no title line breaks");
  System.out.println(checks+" receipt data formatting checks passed.");
 }
}
