package com.jayflyhigh.marquee.home;

import java.util.*;

/** Small process-local cache of verified provider facts, independent of the
 * words entered in search or the screening/receipt ID. */
final class MovieFactsCache {
 private static final long TTL=30*60*1000L;
 private final List<Entry> entries=new ArrayList<>();
 private static final class Entry {
  final String title,release,imdb,tmdb;
  final MovieDetails facts;
  final long expires=System.currentTimeMillis()+TTL;
  Entry(String title,String release,String imdb,String tmdb,MovieDetails facts){
   this.title=title;this.release=release;this.imdb=imdb;this.tmdb=tmdb;this.facts=facts;
  }
  boolean matches(String title,String release,String imdb,String tmdb){
   return CatalogMetadata.sameFilm(this.title,this.release,this.imdb,this.tmdb,title,release,imdb,tmdb);
  }
 }
 synchronized MovieDetails get(String title,String release,String imdb,String tmdb){
  entries.removeIf(e->e.expires<System.currentTimeMillis());
  for(int i=entries.size()-1;i>=0;i--){
   Entry e=entries.get(i);
   if(e.matches(title,release,imdb,tmdb)){entries.remove(i);entries.add(e);return e.facts;}
  }
  return null;
 }
 synchronized void put(String title,String release,String imdb,String tmdb,MovieDetails facts){
  if(facts==null||facts.empty())return;
  String expected=PosterSearch.releaseYear(title,release),actual=PosterSearch.releaseYear("",facts.release);
  if(!expected.isEmpty()&&!actual.isEmpty()&&!expected.equals(actual))return;
  if(expected.isEmpty()&&ScreeningIdentity.mediaId(imdb).isEmpty()&&ScreeningIdentity.mediaId(tmdb).isEmpty())return;
  entries.removeIf(e->e.expires<System.currentTimeMillis());
  for(int i=entries.size()-1;i>=0;i--){
   Entry e=entries.get(i);
   if(!e.matches(title,release,imdb,tmdb))continue;
   // Keep IDs learned earlier even when another verified source lacks them.
   entries.remove(i);
   entries.add(new Entry(e.title,e.release,imdb.isEmpty()?e.imdb:imdb,tmdb.isEmpty()?e.tmdb:tmdb,e.facts.fillVerified(facts)));
   return;
  }
  entries.add(new Entry(title,release,imdb,tmdb,facts));
  if(entries.size()>96)entries.remove(0);
 }
}
