import com.jayflyhigh.marquee.home.*;
import org.jsoup.Jsoup;
import java.util.*;
public class TmdbPosterTest {
 static int checks=0;
 static final String ROOT="https://www.themoviedb.org",MEDIA="https://media.themoviedb.org/t/p/", SEARCH=ROOT+"/search?query=test";
 static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);checks++;}
 static String card(String title,String original,String id,String year,String image){
  String href="/"+id;
  return "<div data-object-id='"+id+"'><a href='"+href+"' data-media-type='movie'><img class='poster' alt='"+title+"' src='"+MEDIA+"w94_and_h141_face/"+image+"' srcset='"+MEDIA+"w94_and_h141_face/"+image+" 1x, "+MEDIA+"w188_and_h282_face/"+image+" 2x'></a><a href='"+href+"'><h2><span>"+title+"</span>"+(original.isEmpty()?"":"<span class='font-light'> ("+original+")</span>")+"</h2></a><span class='release_date'>"+year+"</span></div>";
 }
 public static void main(String[] args){
  String film=card("Amélie","Le Fabuleux Destin d'Amélie Poulain","movie/194-amelie","November 16, 2001","amelie.jpg");
  String other=card("Amélie","","movie/999-amelie","2021","wrong.jpg");
  var d=Jsoup.parse(film+other+film,SEARCH);
  var m=TmdbPosters.searchMatch(d,"Amelie","2001");
  check(m!=null&&m.url.contains("/194-"),"Accent and localized title matched");
  check(m.posters.size()==2&&m.posters.get(0).url.contains("w188_and_h282"),"Prefer the published larger srcset");
  check(m.posters.get(0).tier==PosterSearch.VERIFIED,"Poster bound to exact catalog record");
  check(TmdbPosters.searchMatch(d,"Amelie","")==null,"Ambiguous same-name records not guessed");
  check(TmdbPosters.searchMatch(d,"Amelie","1999")==null,"Wrong known release year rejected");
  check(TmdbPosters.searchMatch(d,"Le Fabuleux Destin d'Amélie Poulain","2001").url.contains("/194-"),"Original-language title supported");
  check(TmdbPosters.searchMatch(Jsoup.parse(film,SEARCH),"Amelie","2002")!=null,"One-year regional difference allowed for unique exact record");
  check(TmdbPosters.searchMatch(Jsoup.parse(film,SEARCH),"Amelie","2012")==null,"Large release difference rejected");
  String br=card("Blade Runner 2049","","movie/335984-blade-runner-2049","2017","br.jpg")+card("Blade Runner","","movie/78-blade-runner","1982","old.jpg");
  check(TmdbPosters.searchMatch(Jsoup.parse(br,SEARCH),"Blade Runner 2049","2017").url.contains("335984"),"Numeric sequel title preserved");
  check(PosterSearch.cleanTitle("Wonder Woman 1984").equals("Wonder Woman 1984"),"Actual year-like title preserved");
  check(PosterSearch.releaseYear("Blade Runner 2049","").isEmpty(),"Plain final number not assumed release year");
  check(PosterSearch.releaseYear("Blade Runner 2049 (2017)","").equals("2017"),"Explicit metadata year recognized");
  check(PosterSearch.exactMovieTitle("Blade Runner 2049","Blade Runner 2049 (2017 film)"),"Numbered film plus Wikipedia suffix");
  check(!PosterSearch.exactMovieTitle("Blade Runner 2049","Blade Runner"),"Cannot confuse sequel with original");
  check(PosterSearch.catalogTitleEquals("Dungeons & Dragons","Dungeons and Dragons"),"Ampersand normalization");
  check(TmdbPosters.searchMatch(Jsoup.parse(film,SEARCH),"Amelie 2001","").url.contains("194"),"Bare release-year qualifier resolved only by matching catalog year");
  String detail="<meta property='og:title' content='Amélie'><meta property='og:image' content='"+MEDIA+"w500/amelie.jpg'><meta property='og:image' content='"+MEDIA+"w780/backdrop.jpg'><img class='poster' alt='Amélie' src='"+MEDIA+"w300_and_h450_face/amelie.jpg' srcset='"+MEDIA+"w600_and_h900_face/amelie.jpg 2x'><img class='poster' src='"+MEDIA+"w300/cast.jpg' alt='Actor'>";
  var detailDoc=Jsoup.parse(detail,m.url);
  var large=TmdbPosters.detailPosters(detailDoc,m);
  check(large.size()==3&&large.get(0).url.contains("w600"),"Larger matching detail poster first");
  check(large.stream().noneMatch(x->x.url.contains("backdrop")||x.url.contains("cast")),"Backdrop and cast rejected");
  check(TmdbPosters.detailPosters(Jsoup.parse(detail,ROOT+"/movie/999-amelie"),m).isEmpty(),"Redirect to other ID rejected");
  check(TmdbPosters.searchMatch(Jsoup.parse(film,"https://other.example/search"),"Amelie","2001")==null,"Non-catalog source rejected");
  String office=card("The Office","","tv/2316-the-office","2005","office.jpg")+card("The Office","","tv/2996-the-office","2001","uk.jpg");
  check(TmdbPosters.searchMatch(Jsoup.parse(office,SEARCH),"The Office","2005").url.contains("2316"),"TV shows and remake year supported");
  String wrongLink=film.replace("href='/movie/194-amelie' data-media","href='/movie/999-wrong' data-media");
  check(TmdbPosters.searchMatch(Jsoup.parse(wrongLink,SEARCH),"Amelie","2001").posters.isEmpty(),"Image link must match film ID");
  check(PosterSearch.fallbackDimensions(80,110,false),"Small useful portrait accepted");
  check(!PosterSearch.fallbackDimensions(40,40,true),"Tiny icons rejected");
  check(!PosterSearch.fallbackDimensions(1920,1080,false)&&PosterSearch.fallbackDimensions(1920,1080,true),"Wide image only as explicit fallback");
  String rendered="<img data-rendered-result='1' alt='Amélie (2001) movie poster' data-current-src='https://encrypted-tbn0.gstatic.com/images?q=tbn:poster' data-source='https://www.themoviedb.org/movie/194-amelie'><img alt='Image result for Amelie movie poster' data-current-src='https://encrypted-tbn0.gstatic.com/images?q=tbn:random'>";
  var broad=PosterSearch.broadCandidates(Jsoup.parse(rendered,"https://www.google.com/search?udm=2&q=Amelie"),"Amelie","2001");
  check(broad.size()==1&&broad.get(0).url.contains("poster"),"Rendered result cached poster accepted, generic query echo rejected");
  check(!PosterSearch.broadQuery("Blade Runner 2049","2017",false).contains("2017")&&PosterSearch.broadQuery("Blade Runner 2049","2017",false).contains("2049"),"Broad query relaxes metadata only");
  String subtitle=card("Brand New Day","","movie/1-old","2011","old.jpg")+card("Spider-Man: Brand New Day","","movie/969681-spider-man-brand-new-day","2026","new.jpg");
  check(TmdbPosters.searchMatch(Jsoup.parse(subtitle,SEARCH),"Brand New Day","2026").url.contains("969681"),"Correct-year unique movie subtitle outranks wrong-year exact title");
  System.out.println(checks+" TMDB and improved poster fallback checks passed.");
 }
}
