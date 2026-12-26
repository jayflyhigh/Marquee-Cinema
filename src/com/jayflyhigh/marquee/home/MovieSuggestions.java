package com.jayflyhigh.marquee.home;

import java.util.*;

/** Shared live-search ranking, deduplication and caching. Unlike automatic
 * import, ambiguous matches are useful here: the user chooses the identity. */
final class MovieSuggestions {
 static final int LIMIT=Integer.MAX_VALUE;
 static final long DEBOUNCE_MS=250;
 static final long UI_BATCH_MS=80;
 static final int INDEX_CAPACITY=600;
 private MovieSuggestions(){}

 static final class Option {
  final String title,year,imdb,tmdb,link,poster,localPoster;
  final MovieDetails details;
  final int priority;
  final List<String> aliases;
  final SearchIntelligence.Data search;
  final String normalizedTitle,identityTitle,imdbId,tmdbId,titleInitials,titlePhonetics;
  final boolean valid;
  final List<String> identityKeys;
  final ShareImport.MatchProfile matchProfile;
  final List<ShareImport.MatchProfile> aliasProfiles;
  final List<String> normalizedAliases;
  final Set<String> spacingKeys;
  Option(String title,String year,String imdb,String tmdb,String link,String poster,MovieDetails details,int priority){
   this(title,year,imdb,tmdb,link,poster,"",details,priority);
  }
  Option(String title,String year,String imdb,String tmdb,String link,String poster,String localPoster,MovieDetails details,int priority){
   this(title,year,imdb,tmdb,link,poster,localPoster,details,priority,Collections.emptyList());
  }
  Option(String title,String year,String imdb,String tmdb,String link,String poster,String localPoster,MovieDetails details,int priority,Collection<String> aliases){
   this(title,year,imdb,tmdb,link,poster,localPoster,details,priority,aliases,SearchIntelligence.Data.EMPTY);
  }
  Option(String title,String year,String imdb,String tmdb,String link,String poster,String localPoster,MovieDetails details,int priority,Collection<String> aliases,SearchIntelligence.Data search){
   this.search=search;
   this.aliases=Collections.unmodifiableList(new ArrayList<>(aliases));
   this.title=title;this.year=year;this.imdb=imdb;this.tmdb=tmdb;this.link=link;this.poster=poster;this.localPoster=localPoster;
   this.details=details;this.priority=priority;
   normalizedTitle=searchKey(title);identityTitle=PosterSearch.metadataTitleKey(title);titleInitials=SearchIntelligence.initials(title);titlePhonetics=SearchIntelligence.phonetics(title);
   matchProfile=new ShareImport.MatchProfile(title);
   List<ShareImport.MatchProfile> profiles=new ArrayList<>();
   List<String> normalized=new ArrayList<>();
   for(String alias:this.aliases){profiles.add(new ShareImport.MatchProfile(alias));normalized.add(searchKey(alias));}
   aliasProfiles=Collections.unmodifiableList(profiles);normalizedAliases=Collections.unmodifiableList(normalized);
   LinkedHashSet<String> joined=new LinkedHashSet<>(spacingKeys(title));for(String alias:this.aliases)joined.addAll(spacingKeys(alias));spacingKeys=Collections.unmodifiableSet(joined);
   imdbId=ScreeningIdentity.mediaId(imdb);tmdbId=ScreeningIdentity.mediaId(tmdb);
   valid=!title.trim().isEmpty()&&title.length()<=180&&year.matches("(?:18|19|20)\\d{2}");
   List<String> keys=new ArrayList<>(3);
   keys.add("title:"+identityTitle+":"+year);
   if(!imdbId.isEmpty())keys.add(imdbId+":"+year);
   if(!tmdbId.isEmpty())keys.add(tmdbId+":"+year);
   identityKeys=Collections.unmodifiableList(keys);
  }
  static Option imdb(ShareImport.Film film){
   String link="https://www.imdb.com/title/"+film.id+"/";
   return new Option(film.title,film.year,link,"",link,film.poster,new MovieDetails("","","","",film.year),4);
  }
  boolean valid(){return valid;}
  boolean same(Option other){
   if(!year.equals(other.year))return false;
   if(!imdbId.isEmpty()&&!other.imdbId.isEmpty()&&!imdbId.equals(other.imdbId)||!tmdbId.isEmpty()&&!other.tmdbId.isEmpty()&&!tmdbId.equals(other.tmdbId))return false;
   return !imdbId.isEmpty()&&imdbId.equals(other.imdbId)||!tmdbId.isEmpty()&&tmdbId.equals(other.tmdbId)||!identityTitle.isEmpty()&&identityTitle.equals(other.identityTitle);
  }
  Option merge(Option other){
   if(this==other||sameRecord(other))return this;
   Option primary=priority>=other.priority?this:other,secondary=primary==this?other:this;
   String imdb=first(primary.imdb,secondary.imdb),tmdb=first(primary.tmdb,secondary.tmdb);
   String link=first(primary.link,secondary.link);
   // A cross-catalog RT identity gives us an independent metadata endpoint
   // even if the highest-priority IMDb page is inaccessible.
   if(MovieTitle.host(secondary.link).equals("www.rottentomatoes.com"))link=secondary.link;
   if(MovieTitle.host(primary.link).equals("www.rottentomatoes.com"))link=primary.link;
   LinkedHashSet<String> aliases=new LinkedHashSet<>(primary.aliases);aliases.addAll(secondary.aliases);
   if(!primary.title.equals(secondary.title))aliases.add(secondary.title);
   String poster=first(primary.poster,secondary.poster),localPoster=first(primary.localPoster,secondary.localPoster);
   MovieDetails details=primary.details.fillVerified(secondary.details);
   SearchIntelligence.Data search=primary.search.merge(secondary.search);
   if(imdb.equals(primary.imdb)&&tmdb.equals(primary.tmdb)&&link.equals(primary.link)&&poster.equals(primary.poster)&&localPoster.equals(primary.localPoster)&&details.sameAs(primary.details)&&aliases.size()==primary.aliases.size()&&search.same(primary.search))return primary;
   return new Option(primary.title,primary.year,imdb,tmdb,link,poster,localPoster,details,primary.priority,aliases,search);
  }
  boolean sameRecord(Option o){
   return priority==o.priority&&title.equals(o.title)&&year.equals(o.year)&&imdb.equals(o.imdb)&&tmdb.equals(o.tmdb)&&link.equals(o.link)&&poster.equals(o.poster)&&localPoster.equals(o.localPoster)&&aliases.equals(o.aliases)&&details.sameAs(o.details)&&search.same(o.search);
  }
  boolean sameVisual(Option o){
   return title.equals(o.title)&&year.equals(o.year)&&poster.equals(o.poster)&&localPoster.equals(o.localPoster)&&imdbId.equals(o.imdbId)&&tmdbId.equals(o.tmdbId);
  }
  private static String first(String a,String b){return a.isEmpty()?b:a;}
 }

 static String hint(String input){
  String value=input==null?"":input.trim();
  if(value.isEmpty()||!ShareImport.url(value).isEmpty())return "";
  return value.replaceAll("[\\s\\p{Z}]+"," ").trim();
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
 /** Both article-neutral and full joined spellings, never used to merge movie IDs. */
 static Set<String> spacingKeys(String raw){
  LinkedHashSet<String> keys=new LinkedHashSet<>();
  String canonical=searchKey(raw).replace(" ","");if(!canonical.isEmpty())keys.add(canonical);
  String title=PosterSearch.cleanTitle(raw).replaceFirst("(?i)^(.*),\\s*(the|a|an)$","$2 $1");
  String full=searchKey("zz "+title);
  if(full.startsWith("zz ")){String joined=full.substring(3).replace(" ","");if(!joined.isEmpty())keys.add(joined);}
  return keys;
 }
 static Set<String> spacingQueryKeys(String input){
  String title=SearchIntelligence.parse(hint(input)).providerQuery();
  LinkedHashSet<String> keys=new LinkedHashSet<>(spacingKeys(ShareImport.catalogQuery(title)));
  keys.addAll(spacingKeys(title));return keys;
 }
 static boolean spacingExact(String input,Option option){
  String title=hint(input);if(title.isEmpty())return false;
  return !Collections.disjoint(spacingKeys(ShareImport.catalogQuery(title)),option.spacingKeys);
 }
 static List<String> providerTerms(String input,List<Option> verified){
  LinkedHashSet<String> terms=new LinkedHashSet<>();
  List<String> ordinary=providerTerms(input);
  if(ordinary.isEmpty())return ordinary;
  boolean exact=false;
  if(!SearchIntelligence.parse(input).descriptive())for(Option option:verified){
   if(spacingExact(input,option)&&score(input,option)>=330){
    exact=true;
    if(!searchKey(ShareImport.catalogQuery(hint(input))).equals(option.normalizedTitle))terms.add(option.title);
    break;
   }
  }
  terms.add(ordinary.get(0));
  // If a title is absent from the offline catalog, let providers try the
  // joined spelling too. Keep it inside the existing request budget.
  if(!exact&&!SearchIntelligence.parse(input).descriptive()){
   String raw=ordinary.get(0),joined=raw.replace(" ","");
   if(!joined.equals(raw)&&joined.length()>=3&&joined.length()<=80&&!raw.matches(".*[0-9].*"))terms.add(joined);
  }
  terms.addAll(ordinary);return new ArrayList<>(terms);
 }
 private static int distance(String a,String b){
  int[] d=new int[b.length()+1];for(int j=0;j<d.length;j++)d[j]=j;
  for(int i=1;i<=a.length();i++){int prev=d[0];d[0]=i;for(int j=1;j<d.length;j++){int old=d[j];d[j]=Math.min(Math.min(d[j]+1,d[j-1]+1),prev+(a.charAt(i-1)==b.charAt(j-1)?0:1));prev=old;}}
  return d[b.length()];
 }
 private static boolean unordered(String query,String title){
  String[] words=title.split(" ");boolean[] used=new boolean[words.length];
  for(String q:query.split(" ")){
   if(q.equals("the")||q.equals("a")||q.equals("an")||q.equals("and")||q.equals("of")||q.equals("to"))continue;
   int allowed=q.matches(".*\\d.*")?0:q.length()>=5?2:q.length()>=3?1:0;
   int best=-1,cost=999;
   for(int i=0;i<words.length;i++)if(!used[i]){
    int n;
    if(words[i].equals(q)||words[i].startsWith(q)&&q.length()>=3)n=0;
    else if(Math.abs(q.length()-words[i].length())>allowed)continue;
    else n=distance(q,words[i]);
    if(n<cost){cost=n;best=i;if(cost==0)break;}
   }
   if(best<0||cost>allowed)return false;
   used[best]=true;
  }
  return true;
 }
 private static final class Query {
  final String hint,explicit,prefix,full,compactPrefix;
  final ShareImport.LiveMatcher matcher;
  final boolean numericPrefix;
  final Set<String> spacingPrefix,spacingFull;
  final SearchIntelligence.Intent intent;
  final Query titleQuery;
  Query(String input){this(input,true);}
  Query(String input,boolean interpret){
   hint=MovieSuggestions.hint(input);
   java.util.regex.Matcher yearSuffix=java.util.regex.Pattern.compile("\\s+((?:19|20)\\d{2})$").matcher(hint);
   explicit=yearSuffix.find()?yearSuffix.group(1):"";
   prefix=hint.isEmpty()?"":searchKey(ShareImport.catalogQuery(hint));
   full=searchKey(hint);compactPrefix=prefix.replace(" ","");numericPrefix=prefix.matches(".*\\d.*");matcher=new ShareImport.LiveMatcher(hint);
   spacingPrefix=spacingKeys(ShareImport.catalogQuery(hint));spacingFull=spacingKeys(hint);
   intent=interpret?SearchIntelligence.parse(hint):new SearchIntelligence.Intent(hint,hint,"","");
   titleQuery=interpret&&!intent.title.isEmpty()&&!intent.title.equals(hint)?new Query(intent.title,false):null;
  }
  int score(Option option){
   if(!option.valid()||hint.isEmpty())return 0;
   if(!explicit.isEmpty()&&!explicit.equals(option.year)&&!option.normalizedTitle.equals(full)&&Collections.disjoint(spacingFull,option.spacingKeys))return 0;
   int literal=coreScore(option);
   if(literal>=350)return literal; // literal title beats accidental interpretation
   int interpreted=titleQuery==null?literal:titleQuery.coreScore(option);
   int contextual=SearchIntelligence.contextScore(intent,option,interpreted);
   if(intent.descriptive())return contextual;
   return Math.max(Math.max(literal,interpreted),contextual);
  }
  int coreScore(Option option){
   int best=scoreTitle(option.normalizedTitle,option.matchProfile,option.year);
   if(!Collections.disjoint(spacingFull,option.spacingKeys)||(!explicit.isEmpty()&&explicit.equals(option.year)&&!Collections.disjoint(spacingPrefix,option.spacingKeys)))best=Math.max(best,365);
   else if(!Collections.disjoint(spacingPrefix,option.spacingKeys))best=Math.max(best,355);
   else if(!numericPrefix)for(String q:spacingPrefix)if(q.length()>=3)for(String k:option.spacingKeys)if(k.startsWith(q))best=Math.max(best,155);
   for(int i=0;i<option.aliasProfiles.size();i++)best=Math.max(best,Math.min(390,scoreTitle(option.normalizedAliases.get(i),option.aliasProfiles.get(i),option.year)));
   return best;
  }
  int scoreTitle(String title,ShareImport.MatchProfile profile,String year){
   if(!explicit.isEmpty()&&!explicit.equals(year)&&!title.equals(full))return 0;
   if(title.equals(full))return 400;
   if(title.equals(prefix))return 350;
   if(compactPrefix.equals(title.replace(" ","")))return 330;
   if(prefix.length()<3){
    if(prefix.isEmpty()||title.isEmpty())return 0;
    return title.startsWith(prefix)?155:(" "+title).contains(" "+prefix)?145:0;
   }
   if(prefix.length()>=4&&Math.abs(prefix.length()-title.length())<=Math.max(1,prefix.length()/6)&&!numericPrefix&&distance(prefix,title)<=Math.max(1,prefix.length()/6))return 290;
   boolean unorderedMatch=prefix.length()>=3&&unordered(prefix,title);
   if(unorderedMatch&&unordered(title,prefix))return 280;
   if(prefix.contains("oneandhalf")&&title.contains("oneandhalf")&&title.replace("oneandhalf","").trim().equals(prefix.replace("oneandhalf","").trim()))return 250;
   // Live discovery is not automatic import: related franchise titles are selectable.
   if(!prefix.isEmpty()&&(title.equals(prefix)||title.startsWith(prefix+" ")||(" "+title+" ").contains(" "+prefix+" ")))return title.equals(prefix)?250:155;
   if(prefix.isEmpty()||title.isEmpty())return 0;
   // Prefix and word-prefix matches include sequels as suggestions, without
   // relaxing the stricter identity checks during automatic import.
   if(title.startsWith(prefix))return 155;
   if((" "+title).contains(" "+prefix))return 145;
   int quality=matcher.score(profile,year);
   if(quality>=100)return quality+100;
   if(quality>=70)return quality;
   // A typo in a franchise name still surfaces its sequel titles.
   if(prefix.length()>=4&&!prefix.contains(" ")&&!numericPrefix){
    for(String word:title.split(" "))
     if(ShareImport.liveWordQuality(prefix,word)>=70)return 60;
   }
   if(unorderedMatch)return 65;
   
   return 0;
  }
 }
 static int score(String input,Option option){return new Query(input).score(option);}
 private static final class Scored {
  final Option option;final int score;
  Scored(Option option,int score){this.option=option;this.score=score;}
 }
 /** Incremental, insertion-ordered identity index. Only genuinely new or
  * enriched records are merged; duplicate provider responses cost O(1). */
 static final class Catalog {
  private final List<Option> unique=new ArrayList<>();
  private final Map<String,List<Integer>> byIdentity=new HashMap<>();
  void addAll(Collection<Option> candidates){
   for(Option option:candidates){
    if(Thread.currentThread().isInterrupted())return;
    if(option==null||!option.valid())continue;
    int index=-1;
    for(String identity:option.identityKeys){
     List<Integer> rows=byIdentity.get(identity);if(rows==null)continue;
     for(int row:rows)if(unique.get(row).same(option)){index=row;break;}
     if(index>=0)break;
    }
    if(index<0){index=unique.size();unique.add(option);}
    else {
     Option previous=unique.get(index),merged=previous.merge(option);
     if(previous==merged)continue;
     unique.set(index,merged);
    }
    for(String identity:unique.get(index).identityKeys){
     List<Integer> rows=byIdentity.computeIfAbsent(identity,k->new ArrayList<>());
     if(!rows.contains(index))rows.add(index);
    }
   }
  }
  List<Option> snapshot(){return new ArrayList<>(unique);}
  List<Option> rank(String input,int limit){return rankUnique(input,unique,limit);}
 }
 static List<Option> rank(String input,Collection<Option> candidates,int limit){
  Catalog catalog=new Catalog();catalog.addAll(candidates);
  return catalog.rank(input,limit);
 }
 static List<Option> rankUnique(String input,Collection<Option> unique,int limit){
  Query query=new Query(input);
  if(query.hint.isEmpty()||limit<=0)return Collections.emptyList();
  List<Scored> result=new ArrayList<>();
  for(Option option:unique){if(Thread.currentThread().isInterrupted())return Collections.emptyList();int score=query.score(option);if(score>0)result.add(new Scored(option,score));}
  // Keep literal matches first, with weaker related matches below.
  // TimSort is stable: within equal scores and provider priority retain
  // catalog relevance order, so the best-known version stays near the top.
  result.sort((a,b)->{
   int byScore=Integer.compare(b.score,a.score);
   if(byScore!=0)return byScore;
   int popularity=Integer.compare(b.option.search.popularity,a.option.search.popularity);
   return popularity!=0?popularity:Integer.compare(b.option.priority,a.option.priority);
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
  String raw=ShareImport.catalogQuery(hint).toLowerCase(Locale.ROOT).replaceFirst("(?i)^(?:the|a|an) ","");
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

 /** Primary query first; extra probes are deliberately bounded so a
  * single keystroke cannot fan out into dozens of near-identical requests. */
 static List<String> providerTerms(String input){
  List<String> all=terms(SearchIntelligence.parse(input).providerQuery());if(all.isEmpty())return all;
  String raw=all.get(0);
  LinkedHashSet<String> selected=new LinkedHashSet<>();
  selected.add(raw);
  if(raw.length()<2)return new ArrayList<>(selected);
  boolean fraction=fractionKey(raw).contains("oneandhalf");
  if(fraction){
   String stem=fractionKey(raw).replace("oneandhalf","").replaceAll(" +"," ").trim();
   selected.add(stem+" 1½");selected.add(stem+" 1 1/2");selected.add(stem);
  }else if(raw.contains(" ")){
   String[] parts=raw.split(" ");
   if(parts.length>=2&&Arrays.stream(parts).anyMatch(p->p.length()<=2)&&!raw.matches(".*\\d.*"))selected.add(raw.replace(" ",""));
   List<String> reversed=Arrays.asList(parts.clone());Collections.reverse(reversed);
   // Prefer the full phrase and one permutation over broad single-word searches.
   selected.add(String.join(" ",reversed));
   String first=parts[0],last=parts[parts.length-1];
   if(first.length()>=4&&!first.matches(".*\\d.*"))selected.add(first);
   if(last.length()>=4&&!last.matches(".*\\d.*"))selected.add(last);
   if(!raw.matches(".*\\d.*")){selected.add(raw+" 1½");selected.add(raw+" 2");}
  }else {
   for(String term:all)if(term.length()>=2&&!term.startsWith("the ")&&!term.startsWith("a ")&&!term.startsWith("an "))selected.add(term);
  }
  return new ArrayList<>(selected);
 }

 /** Store only recent catalog candidates; exact queries can return without
  * another request, and prefixes can filter prior verified records instantly. */
 static final class Cache{
  private static final long TTL=5*60*1000L,FRESH=60*1000L;
  private final LinkedHashMap<String,Cached> entries=new LinkedHashMap<String,Cached>(16,.75f,true){
   @Override protected boolean removeEldestEntry(Map.Entry<String,Cached> entry){return size()>16;}
  };
  private List<Option> snapshot=Collections.emptyList();
  private long revision=0,snapshotRevision=-1;
  private static final class Cached {
   final List<Option> options;
   final long expiry=System.currentTimeMillis()+TTL;
   final long completeUntil;
   Cached(Collection<Option> options,boolean complete){this.options=new ArrayList<>(options);completeUntil=complete?System.currentTimeMillis()+FRESH:0;}
  }
  private void prune(){if(entries.values().removeIf(c->c.expiry<System.currentTimeMillis()))revision++;}
  synchronized List<Option> exact(String input){
   prune();Cached c=entries.get(key(input));
   return c==null?null:new ArrayList<>(c.options);
  }
  synchronized boolean fresh(String input){
   prune();Cached c=entries.get(key(input));return c!=null&&c.completeUntil>System.currentTimeMillis();
  }
  List<Option> candidates(){
   List<Option> pool=new ArrayList<>();long version;
   synchronized(this){
    prune();if(snapshotRevision==revision)return snapshot;
    version=revision;for(Cached c:entries.values())pool.addAll(c.options);
   }
   Catalog catalog=new Catalog();catalog.addAll(pool);
   List<Option> result=Collections.unmodifiableList(catalog.snapshot());
   synchronized(this){if(!Thread.currentThread().isInterrupted()&&revision==version){snapshot=result;snapshotRevision=version;}}
   return result;
  }
  List<Option> recent(String input){return rankUnique(input,candidates(),LIMIT);}
  void put(String input,Collection<Option> options){put(input,options,false);}
  synchronized void put(String input,Collection<Option> options,boolean complete){
   if(options.isEmpty())return;
   String k=key(input);Cached old=entries.get(k);
   if(old!=null&&sameResults(old.options,options)&&(!complete||old.completeUntil>System.currentTimeMillis()))return;
   entries.put(k,new Cached(options,complete));revision++;
  }
 }
 static boolean sameResults(List<Option> a,Collection<Option> b){
  if(a.size()!=b.size())return false;Iterator<Option> it=b.iterator();
  for(Option option:a){Option other=it.next();if(option!=other&&!option.sameRecord(other))return false;}return true;
 }
 static boolean sameVisuals(List<Option> a,List<Option> b){
  if(a.size()!=b.size())return false;for(int i=0;i<a.size();i++)if(!a.get(i).sameVisual(b.get(i)))return false;return true;
 }
}
