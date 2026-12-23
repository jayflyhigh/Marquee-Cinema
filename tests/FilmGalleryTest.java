import com.jayflyhigh.marquee.home.*;
import org.jsoup.Jsoup;
import java.util.*;
public class FilmGalleryTest{
 static int checks=0;
 static final String FA="https://www.filmaffinity.com/us/",TITLE="Example: New Day";
 static void check(boolean yes,String message){checks++;if(!yes)throw new AssertionError(message);}
 static String card(String title,String id,String year){return "<div class='movie-card' data-movie-id='"+id+"'><div class='mc-title'><a href='"+FA+"film"+id+".html'>"+title+"</a></div><span class='mc-year'>"+year+"</span></div>";}
 static String tile(String title,String type,String typeId,String image){return "<a class='thumbnail' href='"+image+"' data-title='<div class=&quot;title&quot;>"+title+"</div><div class=&quot;type&quot; data-type-id=&quot;"+typeId+"&quot;>"+type+"</div>'><img src='https://pics.filmaffinity.com/example-800-s200.jpg'></a>";}
 static String panel(String type,String tiles){return "<div class='images-panel'><div class='card-header'>"+type+"</div>"+tiles+"</div>";}
 static String gallery(String title,String id,String year,String content){return "<h1 id='main-title'><a href='"+FA+"film"+id+".html'>"+title+"</a></h1><div class='moviecard-section-container' data-movie-id='"+id+"'><div class='mc-info-container'><div class='card-body'><div class='flex-grow-1'><div class='mt-2'>"+year+"</div></div></div></div></div>"+content;}
 public static void main(String[] args){
  String search=FA+"search.php?stype=title&stext=example", gallery=FA+"filmimages.php?movie_id=50";
  String cards=card(TITLE,"50","2026")+card(TITLE,"90","1998")+card("Different Movie","99","2026");
  check(FilmGallery.filmAffinityLinks(Jsoup.parse(cards,search),TITLE,"2026").equals(Collections.singletonList(gallery)),"Exact movie and year matched from public search card");
  check(FilmGallery.filmAffinityLinks(Jsoup.parse(cards,search),TITLE,"2020").isEmpty(),"Wrong year never accepted");
  check(FilmGallery.filmAffinityLinks(Jsoup.parse(cards,search),TITLE,"").isEmpty(),"Ambiguous same-title films do not choose randomly");
  check(FilmGallery.filmAffinityLinks(Jsoup.parse(card("Other: Brand New Day","51","2026"),search),"Brand New Day","2026").size()==1,"Unique verified subtitle result");
  check(FilmGallery.filmAffinityLinks(Jsoup.parse(card("Other: Brand New Day","51","2026")+card("Another: Brand New Day","52","2026"),search),"Brand New Day","2026").isEmpty(),"Ambiguous subtitle is not guessed");
  String direct="<h1 id='main-title'><span itemprop='name'>"+TITLE+"</span></h1><dd itemprop='datePublished'>2026</dd>";
  check(FilmGallery.filmAffinityLinks(Jsoup.parse(direct,FA+"film50.html"),TITLE,"2026").equals(Collections.singletonList(gallery)),"Search redirect to actual detail page recognized");
  check(FilmGallery.filmAffinityLinks(Jsoup.parse(direct,FA+"film50.html"),TITLE,"1998").isEmpty(),"Redirect release mismatches rejected");
  String still="https://pics.filmaffinity.com/example_new_day-120-large.jpg", poster="https://pics.filmaffinity.com/example_new_day-220-large.jpg";
  String content=panel("Stills",tile(TITLE,"Stills","9",still)+tile("Other Film","Stills","9","https://pics.filmaffinity.com/other-20-large.jpg")+tile(TITLE,"Posters","2",poster)+tile(TITLE,"Stills","9","https://elsewhere.example/example-130-large.jpg"))+panel("Posters",tile(TITLE,"Stills","9",poster));
  var images=FilmGallery.filmAffinityStills(Jsoup.parse(gallery(TITLE,"50","2026",content),gallery),TITLE,"2026");
  check(images.size()==1&&images.get(0).url.equals(still),"Only full uncropped image in actual stills section; reject wrong movie, posters and external images");
  check(FilmGallery.filmAffinityStills(Jsoup.parse(gallery(TITLE,"50","2026",content),gallery),TITLE,"1998").isEmpty(),"Gallery release independently verified");
  check(FilmGallery.filmAffinityStills(Jsoup.parse(gallery(TITLE,"90","2026",content),gallery),TITLE,"2026").isEmpty(),"Mismatched movie ID rejected");
  check(FilmGallery.filmAffinityStills(Jsoup.parse(gallery("Other Film","50","2026",content),gallery),TITLE,"2026").isEmpty(),"Gallery title checked");
  check(FilmGallery.filmAffinityStills(Jsoup.parse(gallery(TITLE,"50","2026",content),"https://example.net/filmimages.php?movie_id=50"),TITLE,"2026").isEmpty(),"Gallery domain checked");
  String rt="https://www.rottentomatoes.com/",row="<search-page-media-row release-year='2026'><a href='/m/example' slot='title'>"+TITLE+"</a></search-page-media-row>";
  check(FilmGallery.rtLinks(Jsoup.parse(row,rt+"search?search=Example"),TITLE,"2026").equals(Collections.singletonList(rt+"m/example/pictures")),"Secondary source finds matching movie");
  check(FilmGallery.rtLinks(Jsoup.parse(row,rt+"search?search=Example"),TITLE,"1998").isEmpty(),"Secondary source checks release");
  String good="{\"width\":\"1920\",\"height\":\"1080\",\"caption\":\"Actor as Hero in "+TITLE+"\",\"imageUrl\":\"https://resizing.flixster.com/actual.jpg\"}";
  String crop="{\"width\":\"600\",\"height\":\"900\",\"caption\":\"Actor in "+TITLE+"\",\"imageUrl\":\"https://resizing.flixster.com/cropped.jpg\"}";
  String unlabeled="{\"width\":\"1920\",\"height\":\"1080\",\"imageUrl\":\"https://resizing.flixster.com/unlabeled.jpg\"}";
  String fake="{\"width\":\"1920\",\"height\":\"1080\",\"caption\":\"Actor on-set in "+TITLE+"\",\"imageUrl\":\"https://resizing.flixster.com/behind.jpg\"}";
  String html="<h1><hm-text data-qa='pictures-page-title'>"+TITLE+" Pictures</hm-text></h1><script id='photosCarousel' type='application/json'>{\"images\":["+good+","+crop+","+unlabeled+","+fake+"]}</script>";
  var rtImages=FilmGallery.rtStills(Jsoup.parse(html,rt+"m/example/pictures"),TITLE);
  check(rtImages.size()==1&&rtImages.get(0).url.endsWith("actual.jpg"),"Secondary source excludes cropped poster, unlabeled promo and behind-the-scenes photo");
  System.out.println(checks+" direct public still-gallery checks passed.");
 }
}
