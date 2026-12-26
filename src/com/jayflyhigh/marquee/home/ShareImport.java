package com.jayflyhigh.marquee.home;

import java.net.*;
import java.util.*;
import java.util.regex.*;

/** One share identity pipeline for Google app, browser, URL, and text shares. */
public final class ShareImport {
 private static final Pattern URL=Pattern.compile("https?://[^\\s<>\\\"']+",Pattern.CASE_INSENSITIVE);
 private static final Pattern YEAR=Pattern.compile("(?i)\\s+(?:movie|film|tv show|series)\\s+((?:18|19|20)\\d{2})$|\\s+((?:18|19|20)\\d{2})\\s+(?:movie|film|tv show|series)$");
 private ShareImport(){}
 public static String url(String text){Matcher m=URL.matcher(text==null?"":text);return m.find()?m.group().replaceFirst("[),.;]+$",""):"";}
 public static String caption(String text){return URL.matcher(text==null?"":text).replaceAll("").replaceFirst("(?i)^\\s*check out\\s+","").trim();}
 private static String parameter(String link,String... keys){
  try{URI uri=new URI(link);String q=uri.getRawQuery();
   String fragment=uri.getRawFragment();
   if(fragment!=null&&fragment.contains("="))q=(q==null?"":q+"&")+fragment.replaceFirst("^\\?","");
   if(q==null)return "";
   for(String k:keys)for(String pair:q.split("&")){int p=pair.indexOf('=');if(p>0&&URLDecoder.decode(pair.substring(0,p),"UTF-8").equals(k))return URLDecoder.decode(pair.substring(p+1),"UTF-8").trim();}
  }catch(Exception ignored){}
  return "";
 }
 public static String searchQuery(String link){
  String host=MovieTitle.host(link);
  if(!MovieTitle.searchLink(link)&&!host.equals("search.brave.com")&&!host.equals("www.ecosia.org")&&!host.equals("www.startpage.com"))return "";
  String q=parameter(link,"q","query","p","text");
  return URL.matcher(q).find()?"":q;
 }
 public static String target(String link){
  try{URI uri=new URI(link);
   if(MovieTitle.searchLink(link)&&"/url".equals(uri.getPath())){
    String target=parameter(link,"url","q");
    if(URL.matcher(target).matches())return target;
   }
  }catch(Exception ignored){}
  return link;
 }
 // A search URL, including a short Google redirect, is a lookup request.
 // Its text is never a display title, even on timeout or a network error.
 public static boolean needsCatalog(String link,String raw){
  String resolved=target(link),host=MovieTitle.host(resolved);
  return MovieTitle.searchLink(resolved)||!searchQuery(resolved).isEmpty()
    ||host.equals("share.google")||host.equals("g.co")||host.equals("goo.gl")
    ||caption(raw).matches("(?is).*\\b(?:Google Search|Search Results|Bing Search|DuckDuckGo)\\s*$");
 }
 /** Typed input is a search, not an already verified film title. */
 public static String typedSearch(String input){
  String query=input.trim();
  // A bare trailing year can also be part of a real title (Wonder Woman 1984).
  if(!query.matches("(?i).*\\b(?:movie|film|tv show|series|(?:19|20)\\d{2})$"))query+=" movie";
  try{return "https://www.google.com/search?q="+URLEncoder.encode(query,"UTF-8");}
  catch(Exception impossible){throw new IllegalStateException(impossible);}
 }
 public static String canonicalSearch(String link,String raw){
  String target=target(link),hint=fallback(link,raw);
  if(searchQuery(target).isEmpty()||hint.isEmpty()||!parameter(target,"kgmid","stick","entityid").isEmpty())return target;
  String term=core(hint),year=year(link,raw);
  if(!year.isEmpty()&&!term.endsWith(" "+year))term+=" "+year;
  return term.isEmpty()?target:typedSearch(term);
 }
 public static final class Film{
  public final String title,year,id,poster;
  public Film(String title,String year,String id){this(title,year,id,"");}
  public Film(String title,String year,String id,String poster){this.title=title;this.year=year;this.id=id;this.poster=poster;}
 }
 // Treat a trailing year as a qualifier only if it isn't part of the actual title.
 public static boolean compatibleRelease(String hint,String title,String release){
  if(PosterSearch.catalogTitleEquals(hint,title)||core(lookupTitle(hint)).equals(core(title)))return true;
  Matcher y=Pattern.compile("(?i)\\s+((?:19|20)\\d{2})(?:\\s+(?:movie|film))?$").matcher(hint);
  String actual=PosterSearch.releaseYear("",release);
  return !y.find()||actual.isEmpty()||actual.equals(y.group(1));
 }
 /** Identity ranking shared by all providers. Strong title/alias matches
  * outrank fuzzy matches; a supplied release year must still match. */
 public static int matchQuality(String hint,String title,String actualYear){
  if(hint==null||title==null||hint.isEmpty()||title.isEmpty()||!compatibleRelease(hint,title,actualYear))return 0;
  String plain=lookupTitle(hint),query=catalogQuery(hint);
  // Article variants must rank every candidate identically. Preserve literal
  // numeric titles and actual titles ending in Movie before stripping qualifiers.
  if(core(hint).equals(core(title)))return 120;
  if(core(plain).equals(core(title+" "+actualYear)))return 119;
  if(core(plain).equals(core(title)))return 118;
  if(core(query).equals(core(title)))return 115;
  if(CoverSearch.movieAliasMatches(plain,title)||CoverSearch.movieAliasMatches(query,title))return 110;
  return similarity(query,title);
 }
 public static Film matchFilm(List<Film> films,String hint,String release){
  String year=PosterSearch.releaseYear("",release);
  Film best=null;int bestScore=0,runnerUp=0;
  Set<String> seen=new HashSet<>();
  for(Film film:films){
   if(!seen.add(film.id)||(!year.isEmpty()&&!year.equals(film.year)))continue;
   int rank=matchQuality(hint,film.title,film.year);
   if(rank>bestScore){runnerUp=bestScore;bestScore=rank;best=film;}
   else if(rank>runnerUp)runnerUp=rank;
  }
  // Providers already rank identical-title versions by relevance when the
  // user doesn't give a year. An uncertain fuzzy fragment must stand out.
  return bestScore>=100||bestScore>=70&&bestScore-runnerUp>=5?best:null;
 }
 private static String normalized(String s){
  return java.text.Normalizer.normalize(s,java.text.Normalizer.Form.NFKD).replaceAll("\\p{M}+","")
    .toLowerCase(Locale.ROOT).replace("&"," and ").replaceAll("[’']","").replaceAll("[^\\p{L}\\p{N}]+"," ").trim().replaceAll(" +"," ");
 }
 private static String core(String s){
  return normalized(s).replaceFirst("^dr seuss(?:s)? ","").replaceFirst("^(?:the|a|an) ","");
 }
 private static final Set<String> MINOR=new HashSet<>(Arrays.asList("the","a","an","of","and","to","in","on","for","at","with","by","from","as"));
 private static String numeral(String s){
  switch(s){
   case "one":case "i":return "1";case "two":case "ii":return "2";case "three":case "iii":return "3";
   case "four":case "iv":return "4";case "five":case "v":return "5";case "six":case "vi":return "6";
   case "seven":case "vii":return "7";case "eight":case "viii":return "8";case "nine":case "ix":return "9";case "ten":case "x":return "10";
   default:return s;
  }
 }
 private static List<String> meaningful(String s){
  String[] words=core(s).split(" ");List<String> out=new ArrayList<>();
  for(int i=0;i<words.length;i++){
   String w=words[i];if(w.isEmpty()||MINOR.contains(w))continue;
   boolean part=w.matches("part|chapter|episode")&&i+1<words.length&&numeral(words[i+1]).matches("[0-9]+");
   if(part)continue;
   if(i==words.length-1||(i>0&&words[i-1].matches("part|chapter|episode")))w=numeral(w);
   out.add(w);
  }
  return out;
 }
 private static String numbers(List<String> words){
  StringBuilder out=new StringBuilder();
  for(String word:words)if(word.matches("[0-9]+"))out.append(word).append(' ');
  return out.toString();
 }
 private static int distance(String a,String b){
  int[][] d=new int[a.length()+1][b.length()+1];
  for(int i=0;i<=a.length();i++)d[i][0]=i;
  for(int j=0;j<=b.length();j++)d[0][j]=j;
  for(int i=1;i<=a.length();i++)for(int j=1;j<=b.length();j++){
   int cost=a.charAt(i-1)==b.charAt(j-1)?0:1;
   d[i][j]=Math.min(d[i-1][j-1]+cost,Math.min(d[i-1][j]+1,d[i][j-1]+1));
   if(i>1&&j>1&&a.charAt(i-1)==b.charAt(j-2)&&a.charAt(i-2)==b.charAt(j-1))d[i][j]=Math.min(d[i][j],d[i-2][j-2]+1);
  }
  return d[a.length()][b.length()];
 }
 private static boolean digits(String value){
  if(value.isEmpty())return false;for(int i=0;i<value.length();i++)if(value.charAt(i)<'0'||value.charAt(i)>'9')return false;return true;
 }
 private static int wordQuality(String q,String t){
  if(q.equals(t))return 100;
  if(digits(q)||digits(t))return 0;
  if(q.length()>=3&&t.startsWith(q))return 85;
  int longer=Math.max(q.length(),t.length());
  if(Math.min(q.length(),t.length())<4||longer>40||Math.abs(q.length()-t.length())>Math.min(2,Math.max(1,longer/4)))return 0;
  int edits=distance(q,t);
  return edits<=Math.min(2,Math.max(1,longer/4))&&edits*4<=longer?100-edits*100/longer:0;
 }
 /** Cached normalization for live-search candidates. Automatic import still
  * calls the same quality matcher but does not need a persistent profile. */
 static final class MatchProfile{
  final String raw,core,compact,numeric,initials;
  final List<String> words;
  MatchProfile(String raw){
   this.raw=raw;core=ShareImport.core(raw);words=meaningful(raw);
   compact=String.join("",words);numeric=numbers(words);
   StringBuilder initials=new StringBuilder();
   for(String word:core.split(" "))if(!word.isEmpty())initials.append(word.charAt(0));
   this.initials=initials.toString();
  }
 }
 static final class LiveMatcher{
  final String hint,plain,query,hintCore,plainCore,queryCore;
  final MatchProfile profile;
  final boolean explicitYear;
  LiveMatcher(String hint){
   this.hint=hint;plain=lookupTitle(hint);query=catalogQuery(hint);
   hintCore=core(hint);plainCore=core(plain);queryCore=core(query);profile=new MatchProfile(query);
   explicitYear=Pattern.compile("\\s+(?:19|20)\\d{2}(?:\\s+(?:movie|film))?$",Pattern.CASE_INSENSITIVE).matcher(hint).find();
  }
  int score(MatchProfile title,String year){
   if(hint.isEmpty()||title.raw.isEmpty()||explicitYear&&!compatibleRelease(hint,title.raw,year))return 0;
   if(hintCore.equals(title.core))return 120;
   if(plainCore.equals(title.core+" "+year))return 119;
   if(plainCore.equals(title.core))return 118;
   if(queryCore.equals(title.core))return 115;
   // Exact title equality was already checked above. Subtitle aliases
   // need the original punctuation, but only titles with a colon can qualify.
   if(title.raw.indexOf(':')>=0&&(CoverSearch.movieAliasMatches(plain,title.raw)||CoverSearch.movieAliasMatches(query,title.raw)))return 110;
   return similarity(profile,title);
  }
 }
 static int liveWordQuality(String query,String title){return wordQuality(query,title);}
 private static int similarity(String query,String title){return similarity(new MatchProfile(query),new MatchProfile(title));}
 private static int similarity(MatchProfile query,MatchProfile title){
  List<String> a=query.words,b=title.words;
  if(a.isEmpty()||b.isEmpty()||!query.numeric.equals(title.numeric))return 0;
  String x=query.compact,y=title.compact;
  if(x.length()<3||x.length()>120||y.length()>180)return 0;
  if(x.equals(y))return 106;
  int longest=Math.max(x.length(),y.length()),maxEdits=Math.min(4,Math.max(1,longest/4)),best=0;
  if(Math.min(x.length(),y.length())>=3&&Math.abs(x.length()-y.length())<=maxEdits){
   int edits=distance(x,y);
   if(edits<=maxEdits&&edits*4<=longest)best=100-edits*100/longest;
  }
  if(a.size()==1&&x.length()>=3&&x.length()<=8&&x.matches("[a-z]+")&&x.equals(title.initials))best=Math.max(best,86);
  int coverage=Math.min(100,x.length()*100/y.length());
  // Match partial words and typos in any position in an ordered title.
  if(a.size()<=b.size()&&(a.size()>1||x.length()>=4||b.size()==1&&x.length()>=3&&coverage>=60)){
   int at=0,quality=0,matched=0;
   for(String q:a){
    int score=0,position=-1;
    for(int i=at;i<b.size();i++){
     int candidate=wordQuality(q,b.get(i));
     if(candidate>score){score=candidate;position=i;if(score==100)break;}
    }
    if(position<0)break;
    at=position+1;quality+=score;matched++;
   }
   if(matched==a.size()&&(a.size()>1||b.size()==1||coverage>=45))
    best=Math.max(best,70+coverage/5-(100-quality/a.size())/4);
  }
  // All distinct meaningful words may be entered out of order.
  if(a.size()>=2&&a.size()==b.size()){
   List<String> left=new ArrayList<>(b);int total=0;
   for(String q:a){int score=0,index=-1;for(int i=0;i<left.size();i++){int w=wordQuality(q,left.get(i));if(w>score){score=w;index=i;}}
    if(index<0){total=0;break;}left.remove(index);total+=score;}
   if(total>0)best=Math.max(best,92-(100-total/a.size())/2);
  }
  return best>=70?best:0;
 }
 public static boolean panelMatches(String hint,String title,String actualRelease){
  if(hint==null||hint.isEmpty())return true; // descriptive search, not a title guess
  if(matchQuality(hint,title,actualRelease)<70)return false;
  // A year typed after a movie name is meaningful unless it is actually
  // part of the verified title. A panel without year evidence cannot win.
  String plain=lookupTitle(hint);
  if(plain.matches(".*\\s+(?:19|20)\\d{2}$")&&!core(plain).equals(core(title))
     &&PosterSearch.releaseYear("",actualRelease).isEmpty())return false;
  return true;
 }
 /** Bounded alternate provider queries. Local ranking must always use the
  * original hint, never these broadened search strings. */
 public static List<String> catalogQueries(String hint){
  LinkedHashSet<String> terms=new LinkedHashSet<>();
  String primary=core(catalogQuery(hint)),full=core(lookupTitle(hint));
  if(primary.isEmpty())return Collections.emptyList();
  String bare=primary;
  terms.add(bare);
  if(!bare.matches("(?:the|a|an)"))terms.add("the "+bare);
  if(!full.equals(primary))terms.add(full);
  String[] words=bare.split("\\s+");
  if(words.length>=2)terms.add((bare.matches("^[aeiou].*")?"an ":"a ")+bare);
  // Useful shorter prefixes are cheap on suggestion endpoints and recover
  // candidates when the rest of a word or another word was mistyped.
  String first=words[0];
  if(first.length()>=5)terms.add(first.substring(0,Math.min(4,first.length()-1)));
  if(words.length>=2){
   String prefix=words.length>=3?words[0]+" "+words[1]:words[0];
   if(prefix.length()>=3)terms.add(prefix);
   String last=words[words.length-1];
   if(last.length()>=4&&!MINOR.contains(last.toLowerCase(Locale.ROOT)))terms.add(last);
  }else if(bare.length()>=5)terms.add(bare.substring(0,2));
  if(hint.matches("(?i).*\\s+movie$"))terms.add(core(hint));
  List<String> out=new ArrayList<>();
  for(String word:terms)if(!word.trim().isEmpty()&&!out.contains(word)&&out.size()<5)out.add(word);
  return out;
 }
 @FunctionalInterface public interface CandidateSource{List<Film> query(String term)throws Exception;}
 public static Film searchCandidates(String hint,String release,int limit,CandidateSource source)throws Exception{
  List<Film> choices=new ArrayList<>();int requests=0;
  for(String term:catalogQueries(hint)){
   if(Thread.currentThread().isInterrupted()||requests++>=limit)break;
   try{choices.addAll(source.query(term));}catch(java.io.IOException e){
    if(e.getMessage()!=null&&(e.getMessage().contains("HTTP 429")||e.getMessage().contains("HTTP 403")))break;
    continue;
   }
   Film found=matchFilm(choices,hint,release);
   if(found!=null)return found;
  }
  return matchFilm(choices,hint,release);
 }
 /** Only explicit spelling-correction links from Google may suggest a new
  * provider query. The original title/year still constrain candidate choice. */
 public static String correctedQuery(org.jsoup.nodes.Document page,String hint,String release){
  String base=page.location().isEmpty()?page.baseUri():page.location();
  if(!MovieTitle.host(base).matches("(?:.*\\.)?google\\.[a-z.]+"))return "";
  for(org.jsoup.nodes.Element a:page.select("a#fprsl[href], a.spell[href], #topstuff a[href]")){
   String context=a.parent()==null?"":a.parent().text().toLowerCase(Locale.ROOT);
   if(!a.id().equals("fprsl")&&!a.hasClass("spell")&&!context.contains("showing results for")&&!context.contains("did you mean"))continue;
   String link=a.absUrl("href");
   if(!MovieTitle.host(link).matches("(?:.*\\.)?google\\.[a-z.]+"))continue;
   String q=searchQuery(link),candidate=cleanQuery(q);
   if(candidate.isEmpty()||normalized(candidate).equals(normalized(hint)))continue;
   String oldYear=PosterSearch.releaseYear("",release),newYear=year(link,link);
   if(!oldYear.isEmpty()&&!newYear.isEmpty()&&!oldYear.equals(newYear))continue;
   if(!numbers(meaningful(catalogQuery(hint))).equals(numbers(meaningful(catalogQuery(candidate)))))continue;
   if(matchQuality(hint,candidate,newYear.isEmpty()?oldYear:newYear)>=70)return candidate;
  }
  return "";
 }
 private static String cleanQuery(String query){
  String clean=MovieTitle.clean(query,"https://www.google.com/search")
    .replaceFirst("(?i)^(?:where (?:can i|to) (?:watch|stream)|watch|stream|showtimes for|cast of|what time is)\\s+","")
    .replaceAll("\\s+"," ").trim();
  for(int i=0;i<4;i++){
   String before=clean;
   clean=YEAR.matcher(clean).replaceFirst("");
   clean=clean.replaceFirst("(?i)\\s+(?:near me|online free|for free|full movie|movie poster|film|tv show|series|official trailer|trailer|cast|release date|ratings?|runtime|watch online|online|showtimes?|tickets?|reviews?|streaming|imdb|rotten tomatoes|on (?:netflix|hulu|prime video|disney\\+))\\??$","").trim();
   if(clean.equals(before))break;
  }
  // Keep a possible title suffix (The Lego Movie) until a catalog resolves it.
  return clean;
 }
 public static String lookupTitle(String hint){
  return hint.replaceFirst("(?i)\\s+movie$","").trim();
 }
 public static String catalogQuery(String hint){
  // A trailing year can narrow results without removing digits from the title match.
  return lookupTitle(hint).replaceFirst("\\s+(?:19|20)\\d{2}$","");
 }
 public static String selectedTitle(org.jsoup.nodes.Document page,String release){
  String base=page.location().isEmpty()?page.baseUri():page.location();
  if(!MovieTitle.host(base).matches("(?:.*\\.)?google\\.[a-z.]+"))return "";
  // Trust the film entity on the original share, never an arbitrary result heading.
  org.jsoup.select.Elements titles=page.select("[data-attrid='kc:/film/film:title'],[data-attrid='kc:/tv/tv_program:title']");
  if(titles.size()!=1)return "";
  String name=MovieTitle.clean(titles.first().text(),base);
  if(name.isEmpty())return "";
  org.jsoup.nodes.Element scope=titles.first().closest(".kp-wholepage,.knowledge-panel,.kno-kp");
  if(scope==null)scope=page;
  org.jsoup.nodes.Element sub=scope.selectFirst("[data-attrid=subtitle],[data-attrid$=':release_date']");
  String year=PosterSearch.releaseYear("",release), actual=sub==null?"":PosterSearch.releaseYear("",sub.text());
  if(!year.isEmpty()&&!actual.isEmpty()&&!year.equals(actual))return "";
  return name;
 }
 // Use only a matching film result with a stable IMDb ID and release year.
 public static String[] filmResult(org.jsoup.nodes.Document page,String hint,String release){
  List<Film> found=new ArrayList<>();
  for(org.jsoup.nodes.Element a:page.select("a[href]:has(h3)")){
   String url=target(a.absUrl("href"));
   Matcher id=Pattern.compile("^https://(?:(?:www|m)\\.)?imdb\\.com/title/(tt\\d+)/?(?:[?#].*)?$").matcher(url);
   if(!id.matches())continue;
   String heading=a.selectFirst("h3").text();
   String name=MovieTitle.clean(heading,url),actual=MovieTitle.year(heading,url,"");
   if(!actual.isEmpty()&&!name.isEmpty())found.add(new Film(name,actual,id.group(1)));
  }
  Film best=matchFilm(found,hint,release);
  return best==null?null:new String[]{best.title,best.year,best.id};
 }
 private static String candidate(String shared,String link){
  for(String line:caption(shared).split("[\\r\\n]+")){
   String t=MovieTitle.shareTitle(line,link);
   if(!t.isEmpty())return t;
  }
  return "";
 }
 /** Clean a lookup hint. Only direct shares may use this without a catalog match. */
 public static String fallback(String link,String raw){
  String name=title(link,raw);
  String caption=candidate(raw,link);
  if(!searchQuery(target(link)).isEmpty()&&!caption.isEmpty()&&
     (!MovieTitle.year(caption(raw),link,"").isEmpty()||caption(raw).matches("(?is).*\\s[-–|]\\s*(IMDb|Rotten Tomatoes|Letterboxd)\\s*$"))){
   name=displayCase(caption);
  }
  if(name.matches("(?i)^(?:google(?: search)?|search results|share|check out|untitled|sign in|just a moment|access denied|loading|shared link|https?[:/].*)$"))return "";
  if(name.matches("(?i)^(?:(?:a |the )?(?:movie|film) (?:about|with|where|that|starring)|what (?:is|was) (?:the|that) (?:film|movie)|movies? like|how (?:can|do) i watch)\\b.*"))return "";
  return name;
 }
 private static String slugTitle(String link){
  // URL-only shares from recognizable film sites still have a useful
  // identity if the HTTP request is blocked or the site requires sign-in.
  try{URI uri=new URI(link);String host=MovieTitle.host(link),path=uri.getPath(),s="";
   if(path==null)return "";
   if(host.endsWith("wikipedia.org")&&path.startsWith("/wiki/"))s=path.substring(6).replace('_',' ');
   else if(host.endsWith("rottentomatoes.com")&&path.matches("/m/[^/]+/?"))s=path.substring(3).replaceAll("/$","").replace('_',' ');
   else if(host.endsWith("themoviedb.org")&&path.matches("/(?:movie|tv)/\\d+-[^/]+/?"))s=path.replaceFirst("^/(?:movie|tv)/\\d+-","").replaceAll("/$","").replace('-',' ');
   else if(host.endsWith("letterboxd.com")&&path.matches("/film/[^/]+/?"))s=path.substring(6).replaceAll("/$","").replace('-',' ');
   return MovieTitle.clean(s,link);
  }catch(Exception e){return "";}
 }
 private static String key(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");}
 public static String title(String link,String shared){
  String query=searchQuery(target(link)),provided=candidate(shared,link);
  if(query.isEmpty()){
   String slug=slugTitle(target(link));
   if(!slug.isEmpty()&&(provided.isEmpty()||!key(slug).equals(key(provided))))return displayCase(slug);
   return displayCase(cleanQuery(provided));
  }
  String clean=cleanQuery(query);
  // Prefer a real share caption for casing (and for titles ending in
  // "Movie"), but do not let unrelated browser captions replace the query.
  if(!provided.isEmpty()&&key(provided).equals(key(clean)))return displayCase(provided);
  return displayCase(clean);
 }
 public static String year(String link,String shared){
  String q=searchQuery(target(link));
  if(q.isEmpty())q=MovieTitle.clean(caption(shared),link);
  Matcher m=YEAR.matcher(q.replaceFirst("(?i)\\s+(?:trailer|showtimes|cast|reviews|streaming|near me)$",""));
  String y=MovieTitle.year(q,link,"");
  if(!y.isEmpty())return y;
  if(m.find())return m.group(1)!=null?m.group(1):m.group(2);
  return MovieTitle.year(caption(shared),link,"");
 }
 /** Only a fallback for all-lowercase search text. A verified page title
  * always wins, preserving acronyms, punctuation and official casing. */
 public static String displayCase(String title){
  if(title==null||title.isEmpty()||!title.equals(title.toLowerCase(Locale.ROOT)))return title==null?"":title;
  String[] words=title.split(" ");StringBuilder result=new StringBuilder();
  Set<String> minor=new HashSet<>(Arrays.asList("a","an","the","and","or","but","of","to","in","for","on","at","with","by","from","as"));
  for(int i=0;i<words.length;i++){String word=words[i];if(i>0)result.append(' ');
   if(i>0&&i<words.length-1&&minor.contains(word)&&!words[i-1].endsWith(":")){result.append(word);continue;}
   boolean capital=true;
   for(int j=0;j<word.length();j++){char ch=word.charAt(j);if(capital&&Character.isLetter(ch)){result.append(Character.toUpperCase(ch));capital=false;}else{result.append(ch);if(ch=='-'||ch=='/')capital=true;}}
  }
  return result.toString();
 }
 public static String combine(String text,String subject){
  String raw=text==null?"":text.trim(),heading=subject==null?"":subject.trim();
  if(heading.isEmpty()||raw.contains(heading))return raw;
  if(!caption(raw).isEmpty()&&heading.matches("(?is).*(?:Google Search|Search Results|DuckDuckGo|Bing Search)\\s*$"))return raw;
  return raw.isEmpty()?heading:heading+"\n"+raw;
 }
}
