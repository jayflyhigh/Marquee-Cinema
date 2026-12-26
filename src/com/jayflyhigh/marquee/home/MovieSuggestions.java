package com.jayflyhigh.marquee.home;

import java.util.*;

/** Shared live-search ranking, deduplication and caching. Unlike automatic
 * import, ambiguous matches are useful here: the user chooses the identity. */
final class MovieSuggestions {
 static final int LIMIT=Integer.MAX_VALUE;
 static final long DEBOUNCE_MS=260;
 private MovieSuggestions(){}

 static final class Option {
  final String title,year,imdb,tmdb,link,poster,localPoster;
  final MovieDetails details;
  final int priority;
  final List<String> aliases;
  Option(String title,String year,String imdb,String tmdb,String link,String poster,MovieDetails details,int priority){
   this(title,year,imdb,tmdb,link,poster,"",details,priority);
  }
  Option(String title,String year,String imdb,String tmdb,String link,String poster,String localPoster,MovieDetails details,int priority){
   this(title,year,imdb,tmdb,link,poster,localPoster,details,priority,Collections.emptyList());
  }
  Option(String title,String year,String imdb,String tmdb,String link,String poster,String localPoster,MovieDetails details,int priority,Collection<String> aliases){
   this.aliases=Collections.unmodifiableList(new ArrayList<>(aliases));
   this.title=title;this.year=year;this.imdb=imdb;this.tmdb=tmdb;this.link=link;this.poster=poster;this.localPoster=localPoster;
   this.details=details;this.priority=priority;
  }
  static Option imdb(ShareImport.Film film){
   String link="https://www.imdb.com/title/"+film.id+"/";
   return new Option(film.title,film.year,link,"",link,film.poster,new MovieDetails("","","","",film.year),4);
  }
  boolean valid(){return !title.trim().isEmpty()&&title.length()<=180&&year.matches("(?:18|19|20)\\d{2}");}
  boolean same(Option other){
   return CatalogMetadata.sameFilm(title,year,imdb,tmdb,other.title,other.year,other.imdb,other.tmdb);
  }
  Option merge(Option other){
   Option primary=priority>=other.priority?this:other,secondary=primary==this?other:this;
   String imdb=first(primary.imdb,secondary.imdb),tmdb=first(primary.tmdb,secondary.tmdb);
   String link=first(primary.link,secondary.link);
   // A cross-catalog RT identity gives us an independent metadata endpoint
   // even if the highest-priority IMDb page is inaccessible.
   if(MovieTitle.host(secondary.link).equals("www.rottentomatoes.com"))link=secondary.link;
   if(MovieTitle.host(primary.link).equals("www.rottentomatoes.com"))link=primary.link;
   LinkedHashSet<String> aliases=new LinkedHashSet<>(primary.aliases);aliases.addAll(secondary.aliases);
   if(!primary.title.equals(secondary.title))aliases.add(secondary.title);
   return new Option(primary.title,primary.year,imdb,tmdb,link,first(primary.poster,secondary.poster),first(primary.localPoster,secondary.localPoster),primary.details.fillVerified(secondary.details),primary.priority,aliases);
  }
  private static String first(String a,String b){return a.isEmpty()?b:a;}
 }

 static String hint(String input){
  String value=input==null?"":input.trim();
  if(value.isEmpty()||!ShareImport.url(value).isEmpty())return "";
  return value;
 }
 static String key(String input){
  return input==null?"":input.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+"," ").replaceFirst("^(?:the|a|an) ","");
 }
 static boolean online(String input){return key(input).length()>=1&&!hint(input).isEmpty();}
 private static String fractionKey(String value){
  return value.replaceAll("(?i)1\\s*[+ ]?\\s*1\\s*[/⁄]\\s*2|1\\s*½|1\\s*[/⁄]\\s*2|1\\.5|1\\s+half|one and a half"," oneandhalf ").replace("½"," oneandhalf ");
 }
 private static String searchKey(String value){
  return PosterSearch.metadataTitleKey(fractionKey(value));
 }
 private static int distance(String a,String b){
  int[] d=new int[b.length()+1];for(int j=0;j<d.length;j++)d[j]=j;
  for(int i=1;i<=a.length();i++){int prev=d[0];d[0]=i;for(int j=1;j<d.length;j++){int old=d[j];d[j]=Math.min(Math.min(d[j]+1,d[j-1]+1),prev+(a.charAt(i-1)==b.charAt(j-1)?0:1));prev=old;}}
  return d[b.length()];
 }
 private static boolean unordered(String query,String title){
  String[] words=title.split(" ");boolean[] used=new boolean[words.length];
  for(String q:query.split(" ")){
   if(q.matches("the|a|an|and|of|to"))continue;
   int best=-1,cost=999;
   for(int i=0;i<words.length;i++)if(!used[i]){
    int n=distance(q,words[i]);if(words[i].startsWith(q)&&q.length()>=3)n=0;
    if(n<cost){cost=n;best=i;}
   }
   if(best<0||cost>(q.matches(".*\\d.*")?0:q.length()>=5?2:q.length()>=3?1:0))return false;
   used[best]=true;
  }
  return true;
 }
 private static final class Query {
  final String hint,explicit,prefix,full;
  Query(String input){
   hint=MovieSuggestions.hint(input);
   String typed=hint.isEmpty()?"":ShareImport.typedSearch(input.trim());
   java.util.regex.Matcher yearSuffix=java.util.regex.Pattern.compile("\\s+((?:19|20)\\d{2})$").matcher(hint);
   explicit=yearSuffix.find()?yearSuffix.group(1):"";
   prefix=hint.isEmpty()?"":searchKey(ShareImport.catalogQuery(hint));
   full=searchKey(hint);
  }
  int score(Option option){
   if(!option.valid()||hint.isEmpty())return 0;
   int best=scoreTitle(option.title,option.year);
   for(String alias:option.aliases)best=Math.max(best,Math.min(390,scoreTitle(alias,option.year)));
   return best;
  }
  int scoreTitle(String name,String year){
   String title=searchKey(name);
   if(!explicit.isEmpty()&&!explicit.equals(year)&&!title.equals(full))return 0;
   if(title.equals(full))return 400;
   if(title.equals(prefix))return 350;
   if(prefix.replace(" ","").equals(title.replace(" ","")))return 330;
   if(prefix.length()>=4&&distance(prefix,title)<=Math.max(1,prefix.length()/6)&&!prefix.matches(".*\\d.*"))return 290;
   if(prefix.length()>=3&&unordered(prefix,title)&&unordered(title,prefix))return 280;
   if(title.equals(prefix)||title.equals(full)){
    if(fractionKey(name).contains("oneandhalf"))return 250;
   }
   if(prefix.contains("oneandhalf")&&title.contains("oneandhalf")&&title.replace("oneandhalf","").trim().equals(prefix.replace("oneandhalf","").trim()))return 250;
   // Live discovery is not automatic import: related franchise titles are selectable.
   if(!prefix.isEmpty()&&(title.equals(prefix)||title.startsWith(prefix+" ")||(" "+title+" ").contains(" "+prefix+" ")))return title.equals(prefix)?250:155;
   if(prefix.isEmpty()||title.isEmpty())return 0;
   // Exact matches and release qualifiers take precedence over prefixes.
   if(title.equals(prefix)||title.equals(full)){
    int quality=ShareImport.matchQuality(hint,name,year);
    if(quality>=100)return quality+100;
   }
   // Prefix and word-prefix matches include sequels as suggestions, without
   // relaxing the stricter identity checks during automatic import.
   if(title.startsWith(prefix))return 155;
   if((" "+title).contains(" "+prefix))return 145;
   int quality=ShareImport.matchQuality(hint,name,year);
   if(quality>=100)return quality+100;
   if(quality>=70)return quality;
   // A typo in a franchise name still surfaces its sequel titles.
   if(prefix.length()>=4&&!prefix.contains(" ")&&!prefix.matches(".*\\d.*")){
    for(String word:title.split(" "))
     if(ShareImport.matchQuality(prefix,word,year)>=70)return 60;
   }
   if(prefix.length()>=3&&unordered(prefix,title))return 65;
   if(prefix.replace(" ","").equals(title.replace(" ","")))return 140;
   return 0;
  }
 }
 static int score(String input,Option option){return new Query(input).score(option);}
 private static final class Scored {
  final Option option;final int score;
  Scored(Option option,int score){this.option=option;this.score=score;}
 }
 private static List<String> identityKeys(Option option){
  List<String> keys=new ArrayList<>();
  keys.add("title:"+PosterSearch.metadataTitleKey(option.title)+":"+option.year);
  for(String url:new String[]{option.imdb,option.tmdb}){
   String id=ScreeningIdentity.mediaId(url);if(!id.isEmpty())keys.add(id+":"+option.year);
  }
  return keys;
 }
 static List<Option> rank(String input,Collection<Option> candidates,int limit){
  Query query=new Query(input);
  if(query.hint.isEmpty()||limit<=0)return Collections.emptyList();
  List<Option> unique=new ArrayList<>();
  Map<String,List<Integer>> byIdentity=new HashMap<>();
  for(Option option:candidates){
   if(option==null||!option.valid())continue;
   LinkedHashSet<Integer> matches=new LinkedHashSet<>();
   for(String identity:identityKeys(option)){
    List<Integer> rows=byIdentity.get(identity);if(rows!=null)matches.addAll(rows);
   }
   int index=-1;
   for(int row:matches)if(unique.get(row).same(option)){index=row;break;}
   if(index<0){index=unique.size();unique.add(option);}
   else unique.set(index,unique.get(index).merge(option));
   for(String identity:identityKeys(unique.get(index))){
    List<Integer> rows=byIdentity.computeIfAbsent(identity,k->new ArrayList<>());
    if(!rows.contains(index))rows.add(index);
   }
  }
  List<Scored> result=new ArrayList<>();
  for(Option option:unique){int score=query.score(option);if(score>0)result.add(new Scored(option,score));}
  // Keep literal matches first, with weaker related matches below.
  // TimSort is stable: within equal scores and provider priority retain
  // catalog relevance order, so the best-known version stays near the top.
  result.sort((a,b)->{
   int byScore=Integer.compare(b.score,a.score);
   return byScore!=0?byScore:Integer.compare(b.option.priority,a.option.priority);
  });
  List<Option> options=new ArrayList<>();
  for(int i=0;i<Math.min(limit,result.size());i++)options.add(result.get(i).option);
  return options;
 }

 static List<String> terms(String input){
  String hint=hint(input);
  if(hint.isEmpty())return Collections.emptyList();
  List<String> terms=ShareImport.catalogQueries(hint);
  if(terms.isEmpty())return terms;
  LinkedHashSet<String> ordered=new LinkedHashSet<>();
  String primary=terms.get(0);
  String raw=ShareImport.catalogQuery(input.trim()).toLowerCase(Locale.ROOT).replaceFirst("(?i)^(?:the|a|an) ","");
  ordered.add(raw);
  if(fractionKey(raw).contains("oneandhalf")){
   String stem=fractionKey(raw).replace("oneandhalf","").trim();
   ordered.add(stem+" 1½");ordered.add(stem+" 1 1/2");ordered.add(stem+" 1.5");ordered.add(stem);
  }
  ordered.add(primary);
  if(raw.contains(" ")){
   String[] words=raw.split(" ");List<String> reverse=Arrays.asList(words.clone());Collections.reverse(reverse);ordered.add(String.join(" ",reverse));
   // A typo in either word should not prevent the provider returning candidates.
   for(String word:words)if(word.length()>=4&&!word.matches(".*\\d.*"))ordered.add(word);
  }

  // Autocomplete providers truncate broad franchise queries. Probe common sequel forms.
  if(!raw.matches(".*\\d.*")&&raw.contains(" ")){
   ordered.add(raw+" 1½");ordered.add(raw+" 1 1/2");ordered.add(raw+" 2");ordered.add(raw+" II");ordered.add(raw+" 3");
  }
  // For a misspelling, a short prefix can recover real catalog records.
  String first=primary.split(" ")[0];
  if(first.length()>=5)ordered.add(first.substring(0,4));
  ordered.addAll(terms);
  if(first.length()>=4)ordered.add(first.substring(0,2));
  return new ArrayList<>(ordered);
 }

 /** Store only recent catalog candidates; exact queries can return without
  * another request, and prefixes can filter prior verified records instantly. */
 static final class Cache{
  private static final long TTL=5*60*1000L;
  private final LinkedHashMap<String,Cached> entries=new LinkedHashMap<String,Cached>(32,.75f,true){
   @Override protected boolean removeEldestEntry(Map.Entry<String,Cached> entry){return size()>32;}
  };
  private static final class Cached {
   final List<Option> options;
   final long expiry=System.currentTimeMillis()+TTL;
   Cached(Collection<Option> options){this.options=new ArrayList<>(options);}
  }
  private void prune(){entries.values().removeIf(c->c.expiry<System.currentTimeMillis());}
  synchronized List<Option> exact(String input){
   prune();Cached c=entries.get(key(input));
   return c==null?null:new ArrayList<>(c.options);
  }
  synchronized List<Option> recent(String input){
   prune();List<Option> pool=new ArrayList<>();
   for(Cached c:entries.values())pool.addAll(c.options);
   return rank(input,pool,LIMIT);
  }
  synchronized void put(String input,Collection<Option> options){
   if(!options.isEmpty())entries.put(key(input),new Cached(options));
  }
 }
}
