package com.jayflyhigh.marquee.home;
import java.util.*;
/** Host-side domain test; requires the org.json runtime and compiled app classes. */
public final class ReceiptHistoryTest {
 static void check(boolean condition,String name){if(!condition)throw new AssertionError(name);}
 static Movie movie(String id,String title,String release,String imdb,int minute){
  Movie m=new Movie();m.id=id;m.title=title;m.release=release;m.imdbUrl=imdb;m.date="2027-01-02";m.minute=minute;m.location="Living Room";m.tickets=new int[]{1,0,0};return m;
 }
 public static void main(String[] args){
  Movie one=movie("first","The Lion King","1994","https://www.imdb.com/title/tt0110357/",900);
  Movie two=movie("second","The Lion King","1994","https://www.imdb.com/title/tt0110357/",1200);
  Movie remake=movie("remake","The Lion King","2019","https://www.imdb.com/title/tt6105098/",900);
  List<CinemaCollection.Film> collection=CinemaCollection.group(Arrays.asList(one,two,remake));
  check(collection.size()==2,"same film groups; remakes stay separate");
  check(collection.get(0).screenings.size()==2,"two screenings for original");
  ReceiptHistory history=new ReceiptHistory();history.migrate(Arrays.asList(one,two,remake));
  check(history.all().size()==3,"legacy screenings preserved");
  check(history.all().get(0).issuedAt==0,"unknown legacy issue time never fabricated");
  history.migrate(Arrays.asList(one,two,remake));check(history.all().size()==3,"migration idempotent");
  ReceiptHistory.Entry updated=history.record(one,10000L);
  one.minute=1300;one.tickets[0]=3;one.location="Bedroom";
  ReceiptHistory.Entry next=history.record(one,20000L);
  check(updated.movie.minute==900&&updated.movie.tickets[0]==1&&updated.movie.location.equals("Living Room"),"old receipt retains original screening");
  check(next.movie.minute==1300&&next.movie.tickets[0]==3,"new receipt reflects edited screening");
  check(!updated.movie.id.equals(next.movie.id)&&updated.sourceId.equals(next.sourceId),"new issue has distinct archive identity");
  check(history.ordered().get(0)==next,"newest issue first");
  ReceiptHistory restored=ReceiptHistory.restore(history.json());check(restored.all().size()==5,"receipt history round trips");
  check(restored.find(updated.movie.id).movie.minute==900,"original receipt survives restore");
  check(restored.find(next.movie.id).movie.count()==3,"new guest count preserved");
  restored.add(next);check(restored.all().size()==5,"restore does not duplicate same receipt");
  one.poster="/test/poster.jpg";restored.enrich(Arrays.asList(one));
  check(restored.find(updated.movie.id).movie.poster.equals(one.poster)&&restored.find(updated.movie.id).movie.minute==900,"missing art can enrich without changing original transaction");
  System.out.println("14 movie collection and receipt history checks passed.");
 }
}
