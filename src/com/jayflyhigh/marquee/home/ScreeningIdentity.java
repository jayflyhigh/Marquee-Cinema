package com.jayflyhigh.marquee.home;

import java.net.URI;
import java.util.Locale;
import java.util.regex.*;

/** Conservative movie identity: conflicting known years never merge on title. */
final class ScreeningIdentity {
 static String year(String value){Matcher m=Pattern.compile("\\b(?:19|20)\\d{2}\\b").matcher(value==null?"":value);return m.find()?m.group():"";}
 static String normalize(String title){return title==null?"":title.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");}
 static String mediaId(String url){
  try{URI u=URI.create(url);String host=u.getHost(),path=u.getPath();if(host==null||path==null)return "";host=host.toLowerCase(Locale.ROOT).replaceFirst("^www\\.","");
   if(host.equals("imdb.com")){Matcher m=Pattern.compile("^/title/(tt[0-9]+)(?:/|$)",Pattern.CASE_INSENSITIVE).matcher(path);return m.find()?"imdb:"+m.group(1).toLowerCase(Locale.ROOT):"";}
   if(host.equals("themoviedb.org")){Matcher m=Pattern.compile("^/(movie|tv)/([0-9]+)(?:[-/]|$)",Pattern.CASE_INSENSITIVE).matcher(path);return m.find()?"tmdb:"+m.group(1).toLowerCase(Locale.ROOT)+":"+m.group(2):"";}
  }catch(Exception ignored){}return "";
 }
 static String canonical(String url){
  try{URI u=URI.create(url);String host=u.getHost();if(host==null)return "";host=host.toLowerCase(Locale.ROOT).replaceFirst("^www\\.","");
   String path=u.getPath();if(path==null||path.equals("/")||path.isEmpty()||host.contains("google.")||host.equals("share.google")||host.equals("g.co"))return "";
   String query=u.getRawQuery();StringBuilder meaningful=new StringBuilder();if(query!=null){for(String part:query.split("&")){String parameter=part.split("=",2)[0].toLowerCase(Locale.ROOT);if(!parameter.startsWith("utm_")&&!parameter.equals("ref")&&!parameter.equals("ref_")&&!parameter.equals("fbclid")&&!parameter.equals("gclid")){if(meaningful.length()>0)meaningful.append("&");meaningful.append(part);}}}
   return host+path.replaceAll("/+$","")+(meaningful.length()==0?"":"?"+meaningful);
  }catch(Exception e){return "";}
 }
 static boolean same(String title,String release,String link,String imdb,String otherTitle,String otherRelease,String otherLink,String otherImdb){
  String id=mediaId(imdb),otherId=mediaId(otherImdb);if(id.isEmpty())id=mediaId(link);if(otherId.isEmpty())otherId=mediaId(otherLink);
  if(!id.isEmpty()&&!otherId.isEmpty()){if(id.equals(otherId))return true;if(id.substring(0,id.indexOf(':')).equals(otherId.substring(0,otherId.indexOf(':'))))return false;}
  String y=year(release),oy=year(otherRelease);if(!y.isEmpty()&&!oy.isEmpty()&&!y.equals(oy))return false;
  String c=canonical(link);if(!c.isEmpty()&&c.equals(canonical(otherLink)))return true;
  String a=normalize(title);return !a.isEmpty()&&a.equals(normalize(otherTitle));
 }
}
