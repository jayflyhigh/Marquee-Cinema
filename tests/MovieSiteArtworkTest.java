import com.jayflyhigh.marquee.home.*;
import org.jsoup.Jsoup;
import java.util.*;
public class MovieSiteArtworkTest {
 static int checks=0;
 static final String T="Spider-Man: Brand New Day", RT="https://www.rottentomatoes.com/", PAGE=RT+"m/spider_man_brand_new_day", GALLERY=PAGE+"/pictures";
 static final String P="https://resizing.flixster.com/hash=/ems.poster", A="https://resizing.flixster.com/hash=/ems.still1", B="https://resizing.flixster.com/hash=/ems.still2";
 static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);checks++;}
 static String row(String title,String href,String year,String image){return "<search-page-media-row release-year='"+year+"'><a href='"+href+"' slot='title'>"+title+"</a><a href='"+href+"' slot='thumbnail'><img alt='"+title+"' src='"+image+"'></a></search-page-media-row>";}
 static String photo(String url,int w,int h,String caption){return "{\"width\":\""+w+"\",\"height\":\""+h+"\",\"caption\":\""+caption+"\",\"imageUrl\":\""+url+"\",\"imageUrlTile\":\"https://resizing.flixster.com/forced-crop.jpg\"}";}
 static String photos(String title,String images){return "<meta property='og:image' content='"+P+"'><h1><span data-qa='pictures-page-title'>"+title+" Pictures</span></h1><script id='photosCarousel' type='application/json'>{\"primaryImageUrl\":\""+P+"\",\"images\":["+images+"]}</script>";}
 public static void main(String[] args){
  String resize="https://resizing.flixster.com/sig=/fit-in/80x126/v2/"+P;
  String html=row(T,PAGE,"2026",resize)+row("Unrelated",RT+"m/unrelated","2026",B)+row(T,RT+"m/wrong_year","1999",B);
  var doc=Jsoup.parse(html,RT+"search?search=brand+new+day");
  var posters=FilmGallery.rtSearchPosters(doc,T,"2026");
  check(posters.size()==2&&posters.get(0).url.equals(P),"Catalog primary original chosen over tiny resized thumbnail");
  check(posters.get(0).tier==PosterSearch.VERIFIED,"Primary poster is bound to an identified film");
  check(FilmGallery.rtSearchPosters(doc,T,"2025").isEmpty(),"Other year rejected");
  check(FilmGallery.rtSearchPosters(doc,T,"").isEmpty(),"Ambiguous remake rejected");
  check(FilmGallery.rtSearchPosters(doc,"Brand New Day","2026").get(0).url.equals(P),"Unique verified subtitle matches");
  String detail="<meta property='og:title' content='"+T+" | Rotten Tomatoes'><meta property='og:image' content='"+resize+"'>";
  check(FilmGallery.rtPagePosters(Jsoup.parse(detail,PAGE),T,GALLERY).get(0).url.equals(P),"Exact movie detail primary poster");
  check(FilmGallery.rtPagePosters(Jsoup.parse(detail,RT+"m/unrelated"),T,GALLERY).isEmpty(),"Redirect to another movie rejected");
  String images=photo(P,1920,1080,"")+","+photo(A,1920,1080,"")+","+photo(B,4096,1716,"Actor in "+T)+","+photo("https://resizing.flixster.com/portrait.jpg",600,900,"")+","+photo("https://resizing.flixster.com/set.jpg",1920,1080,"Actor behind the scenes in "+T)+","+photo("https://other.example/foreign.jpg",1920,1080,"");
  var covers=FilmGallery.rtGalleryLandscapes(Jsoup.parse(photos(T,images),GALLERY),T);
  check(covers.size()==2,"Uncaptioned genuine movie-gallery landscape accepted; poster, portrait, BTS and foreign images rejected");
  check(covers.get(0).url.equals(B),"Captioned cinematic landscape gets priority");
  check(covers.get(1).url.equals(A),"Uncaptioned movie image accepted");
  check(FilmGallery.rtGalleryLandscapes(Jsoup.parse(photos("Other Movie",images),GALLERY),T).isEmpty(),"Mismatched gallery title rejected");
  String fa="https://www.filmaffinity.com/us/",faPage=fa+"filmimages.php?movie_id=51";
  String fp="https://pics.filmaffinity.com/spider_man-123-large.jpg",ft="https://pics.filmaffinity.com/spider_man-123-mmed.jpg";
  String faHtml="<h1 id='main-title'><a href='"+fa+"film51.html'>"+T+"</a></h1><div class='moviecard-section-container' data-movie-id='51'><div class='mc-info-container'><div class='card-body'><div class='flex-grow-1'><div class='mt-2'>2026</div></div></div></div><div id='movie-main-image-container'><img src='/empty.gif' data-srcset='"+ft+" 300w, "+fp+" 400w'></div></div><div class='images-panel'><img src='"+B+"'></div>";
  var faPosters=FilmGallery.filmAffinityPosters(Jsoup.parse(faHtml,faPage),T,"2026");
  check(faPosters.size()==2&&faPosters.get(0).url.equals(fp),"FilmAffinity main poster only, larger published URL first");
  check(FilmGallery.filmAffinityPosters(Jsoup.parse(faHtml,faPage),T,"2015").isEmpty(),"FilmAffinity poster release mismatch rejected");
  check(FilmGallery.filmAffinityPosters(Jsoup.parse(faHtml,fa+"filmimages.php?movie_id=90"),T,"2026").isEmpty(),"FilmAffinity poster movie ID mismatch rejected");
  check(CoverSearch.usable(true,"verified",1,"old.jpg"),"Upgrade preserves valid older still");
  check(CoverSearch.usable(true,"google",1,"old.jpg"),"Upgrade preserves old search fallback until replacement");
  System.out.println(checks+" movie-site artwork checks passed.");
 }
}
