package com.jayflyhigh.marquee.home;
import java.util.*;

/** A film collection is not a list of screenings. Preserve remakes and
 * conflicting verified identities; group only matching saved films. */
final class CinemaCollection {
 static final class Film {
  Movie representative;
  final List<Movie> screenings=new ArrayList<>();
  Film(Movie movie){representative=movie;screenings.add(movie);}
  void add(Movie movie){screenings.add(movie);if(quality(movie)>quality(representative))representative=movie;}
  private static int quality(Movie movie){return (movie.poster.isEmpty()?0:4)+(movie.description.isEmpty()?0:2)+(movie.release.isEmpty()?0:1)+(movie.imdbUrl.isEmpty()?0:1);}
 }
 static boolean same(Movie a,Movie b){
  String ai=ScreeningIdentity.mediaId(a.imdbUrl),bi=ScreeningIdentity.mediaId(b.imdbUrl);
  if(ai.isEmpty())ai=ScreeningIdentity.mediaId(a.link);if(bi.isEmpty())bi=ScreeningIdentity.mediaId(b.link);
  if(!ai.isEmpty()&&!bi.isEmpty()&&ai.startsWith("imdb:")&&bi.startsWith("imdb:"))return ai.equals(bi);
  String ay=ScreeningIdentity.year(a.release),by=ScreeningIdentity.year(b.release);
  if(!ay.isEmpty()&&!by.isEmpty()&&!ay.equals(by))return false;
  if(!a.tmdbUrl.isEmpty()&&!b.tmdbUrl.isEmpty()){
   String at=ScreeningIdentity.mediaId(a.tmdbUrl),bt=ScreeningIdentity.mediaId(b.tmdbUrl);if(!at.isEmpty()&&!bt.isEmpty()&&!at.equals(bt))return false;
  }
  // Use verified title equality only where years are compatible.
  return ScreeningIdentity.same(a.title,a.release,a.link,a.imdbUrl,b.title,b.release,b.link,b.imdbUrl);
 }
 static List<Film> group(Collection<Movie> movies){
  List<Film> films=new ArrayList<>();Map<String,List<Film>> index=new HashMap<>();
  for(Movie movie:movies){
   LinkedHashSet<String> keys=new LinkedHashSet<>();
   String id=ScreeningIdentity.mediaId(movie.imdbUrl);if(id.isEmpty())id=ScreeningIdentity.mediaId(movie.link);if(!id.isEmpty())keys.add(id);
   String tmdb=ScreeningIdentity.mediaId(movie.tmdbUrl);if(!tmdb.isEmpty())keys.add(tmdb);
   keys.add("title:"+ScreeningIdentity.normalize(movie.title));
   Film found=null;
   for(String key:keys){List<Film> candidates=index.get(key);if(candidates==null)continue;for(Film f:candidates){
    // Avoid merging ambiguous title-only records when editions disagree.
    if(same(movie,f.representative)&&f.screenings.stream().allMatch(old->same(movie,old))){found=f;break;}
   }if(found!=null)break;}
   if(found==null){found=new Film(movie);films.add(found);}else found.add(movie);
   for(String key:keys){List<Film> list=index.computeIfAbsent(key,k->new ArrayList<>());if(!list.contains(found))list.add(found);}
  }
  films.sort(Comparator.comparing((Film f)->f.representative.title,String.CASE_INSENSITIVE_ORDER).thenComparing(f->f.representative.release));
  return films;
 }
}
