package com.jayflyhigh.marquee.home;

import java.net.URI;
import java.util.Locale;
import java.util.regex.*;

/** Poster URLs supplied by the exact catalog record, never a generic image
 * search. Request a small portrait rendition for the live result list. */
final class SuggestionPoster {
 private SuggestionPoster(){}
 private static URI uri(String url){
  if(url==null||!NetworkSafety.syntax(url))return null;
  try{return URI.create(url);}catch(Exception invalid){return null;}
 }
 private static String host(URI u){return u.getHost().toLowerCase(Locale.ROOT);}
 private static boolean imdbHost(URI u){return host(u).equals("m.media-amazon.com")||host(u).equals("ia.media-imdb.com");}
 private static boolean tmdbHost(URI u){return host(u).equals("image.tmdb.org")||host(u).equals("media.themoviedb.org");}
 private static boolean appleHost(URI u){return host(u).endsWith(".mzstatic.com");}
 private static boolean imagePath(URI u){return u.getRawPath()!=null&&u.getRawPath().matches("(?i).+\\.(?:jpg|jpeg|png|webp)$");}
 static boolean portrait(int width,int height){return width>=80&&height>=95&&width<height&&width/(double)height>=.38;}
 static String imdb(String url,int width,int height){
  URI u=uri(url);if(u==null||!imdbHost(u)||!imagePath(u)||!u.getRawPath().startsWith("/images/M/"))return "";
  if(width>0&&height>0&&!portrait(width,height))return "";
  return url;
 }
 private static final Pattern APPLE_SIZE=Pattern.compile("(?i)/[0-9]+x[0-9]+bb\\.(jpg|jpeg|png|webp)$");
 static String apple(String url){
  URI u=uri(url);if(u==null||!appleHost(u)||!imagePath(u))return "";
  Matcher size=APPLE_SIZE.matcher(u.getRawPath());
  // Use the poster asset's larger portrait rendition when a film is chosen.
  return size.find()?"https://"+host(u)+size.replaceFirst("/600x900bb.$1"):url;
 }
 static String wikimedia(String url,int width,int height){
  URI u=uri(url);return u!=null&&host(u).equals("upload.wikimedia.org")&&imagePath(u)&&portrait(width,height)?url:"";
 }
 static String thumbnail(String url){
  URI u=uri(url);if(u==null||!imagePath(u))return "";
  String path=u.getRawPath(),prefix="https://"+host(u);
  if(imdbHost(u)&&path.startsWith("/images/M/")){
   // Keep the same IMDb asset, only reduce its delivered height.
   String resized=path.replaceFirst("(?i)\\._V1_[^/]*\\.(?:jpg|jpeg|png|webp)$","._V1_SY300_.jpg");
   return prefix+resized;
  }
  if(tmdbHost(u)){
   Matcher m=Pattern.compile("(?i)^/t/p/(?:original|[wh][0-9]+(?:_and_[wh][0-9]+(?:_face)?)?)/([A-Za-z0-9_-]+\\.(?:jpg|jpeg|png|webp))$").matcher(path);
   return m.matches()?prefix+"/t/p/w185/"+m.group(1):"";
  }
  if(host(u).equals("upload.wikimedia.org"))return url;
  if(appleHost(u)){
   Matcher m=APPLE_SIZE.matcher(path);
   return m.find()?prefix+m.replaceFirst("/200x300bb.$1"):url;
  }
  return "";
 }
}
