package com.jayflyhigh.marquee.home;

import java.util.*;
import java.util.regex.*;

/** Lightweight, deterministic search intent and title expansion. No model,
 * API key or invented metadata is required. */
final class SearchIntelligence {
 private SearchIntelligence(){}
 private static final Set<String> STOP=new HashSet<>(Arrays.asList("a","an","the","movie","movies","film","films","about","where","in","on","of","to","and","with","by","is","it","that","which","who","was","were","from","find","show","me","called","what","happens","story","when","for"));
 private static final Pattern PEOPLE=Pattern.compile("(?i)^(?:(?:find|show me)\\s+)?(?:movies?|films?)\\s+(?:with|starring|featuring|by|directed by)\\s+(.+)$");
 private static final Pattern MIXED=Pattern.compile("(?i)^(.+?)\\s+(?:with|starring|featuring|directed by)\\s+(.+)$");
 private static final Pattern PLOT=Pattern.compile("(?i)^(?:(?:what(?:'s| is) the|find|show me)\\s+)?(?:a\\s+|the\\s+)?(?:movies?|films?)\\s+(?:about|where|in which|involving|that has|that features)\\s+(.+)$");
 static final class Intent{
  final String raw,title,person,plot,normalizedTitle,titlePhonetics;
  Intent(String raw,String title,String person,String plot){this.raw=raw;this.title=title;this.person=person;this.plot=plot;this.normalizedTitle=norm(title);this.titlePhonetics=phonetics(title);}
  String providerQuery(){return !plot.isEmpty()?plot:!title.isEmpty()?title:person;}
  boolean descriptive(){return !person.isEmpty()||!plot.isEmpty();}
 }
 static Intent parse(String input){
  String raw=input==null?"":input.trim();
  Matcher m=PLOT.matcher(raw);if(m.matches())return new Intent(raw,"","",m.group(1).trim());
  m=PEOPLE.matcher(raw);if(m.matches())return new Intent(raw,"",m.group(1).trim(),"");
  m=MIXED.matcher(raw);
  if(m.matches()){
   String title=m.group(1).replaceFirst("(?i)\\s+(?:movie|film)$","").trim();
   // "With" is common in real movie names. Keep literal matching as a fallback.
   return new Intent(raw,title,m.group(2).trim(),"");
  }
  String title=raw.replaceFirst("(?i)^(?:find|show me|what is the name of)\\s+","").trim();
  return new Intent(raw,title,"","");
 }
 static String norm(String text){return PosterSearch.metadataTitleKey(text==null?"":text);}
 static LinkedHashSet<String> words(String input){
  LinkedHashSet<String> out=new LinkedHashSet<>();
  for(String word:norm(input).split(" "))if(!word.isEmpty()&&!STOP.contains(word))out.add(word);
  return out;
 }
 static String initials(String name){
  StringBuilder b=new StringBuilder();for(String word:norm(name).split(" "))if(!word.isEmpty())b.append(word.charAt(0));
  return b.toString();
 }
 /** Soundex-like English phonetic key. Numeric tokens are never collapsed. */
 static String phoneticWord(String raw){
  String word=raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
  if(word.length()<3||word.matches(".*[0-9].*"))return word;
  word=word.replaceFirst("^kn","n").replaceFirst("^wr","r").replaceFirst("^ph","f").replaceFirst("^ps","s").replace("ph","f").replace("ck","k").replace("ght","t");
  StringBuilder code=new StringBuilder().append(word.charAt(0));
  char prior=group(word.charAt(0));
  for(int i=1;i<word.length()&&code.length()<4;i++){
   char current=group(word.charAt(i));
   if(current!='0'&&current!=prior)code.append(current);
   if(word.charAt(i)!='h'&&word.charAt(i)!='w')prior=current;
  }
  while(code.length()<4)code.append('0');return code.toString();
 }
 private static char group(char ch){
  if("bfpv".indexOf(ch)>=0)return '1';if("cgjkqsxz".indexOf(ch)>=0)return '2';if("dt".indexOf(ch)>=0)return '3';
  if(ch=='l')return '4';if(ch=='m'||ch=='n')return '5';if(ch=='r')return '6';return '0';
 }
 static String phonetics(String text){
  List<String> out=new ArrayList<>();
  for(String w:norm(text).split(" "))if(!w.isEmpty())out.add(phoneticWord(w));
  return String.join(" ",out);
 }
 static boolean phoneticMatch(String query,String title){
  if(query.length()<4||title.length()<4)return false;
  String a=phonetics(query),b=phonetics(title);
  return phoneticKeysMatch(a,b);
 }
 static boolean phoneticKeysMatch(String a,String b){
  if(a.isEmpty()||b.isEmpty())return false;
  if(a.equals(b))return true;
  String[] x=a.split(" "),y=b.split(" ");
  if(x.length!=y.length||x.length<2)return false;
  Arrays.sort(x);Arrays.sort(y);return Arrays.equals(x,y);
 }
 static boolean personMatches(String requested,String credits){
  String needle=norm(requested);if(needle.length()<3||credits.isEmpty())return false;
  for(String p:credits.split("\\|")){
   String name=norm(p);
   if(name.equals(needle)||name.startsWith(needle+" ")||(" "+name+" ").contains(" "+needle+" ")||phoneticMatch(needle,name))return true;
  }
  return false;
 }
 static int contextScore(Intent intent,MovieSuggestions.Option o,int titleScore){
  if(!intent.person.isEmpty()){
   if(personMatches(intent.person,o.search.people)){
    if(intent.title.isEmpty())return 240;
    if(titleScore>0||franchiseMatch(intent.normalizedTitle,o.search.franchise))return Math.max(410,titleScore+80);
   }
   // Never treat a generic title fragment as proof of a person's involvement.
   return 0;
  }
  if(!intent.plot.isEmpty())return plotScore(intent.plot,o);
  String q=intent.normalizedTitle;
  if(q.length()>=3&&!o.search.people.isEmpty()&&personMatches(q,o.search.people))return 180;
  if(franchiseMatch(q,o.search.franchise))return 160;
  if(q.length()>=3&&!q.contains(" ")&&q.equals(o.titleInitials))return 320;
  if(titleScore<215&&q.length()>=4&&phoneticKeysMatch(intent.titlePhonetics,o.titlePhonetics))return 215;
  if(titleScore<150&&words(q).size()>=3&&!q.matches(".*\\d.*"))return plotScore(q,o);
  return 0;
 }
 private static boolean franchiseMatch(String query,String franchises){
  if(query.length()<3||franchises.isEmpty())return false;
  for(String name:franchises.split("\\|")){String key=norm(name);if(key.equals(query)||key.startsWith(query+" "))return true;}
  return false;
 }
 private static int plotScore(String text,MovieSuggestions.Option o){
  Set<String> q=words(text);
  if(q.isEmpty())return 0;
  Set<String> facts=words(o.search.keywords+" "+o.details.description+" "+o.details.genre+" "+o.title);
  int hits=0;
  for(String word:q)if(facts.contains(word))hits++;
  if(hits<Math.min(2,q.size())||hits*100/q.size()<60)return 0;
  return 90+hits*60/q.size();
 }
 static String ftsTerms(String input){
  Intent i=parse(input);LinkedHashSet<String> terms=new LinkedHashSet<>();
  for(String word:words(i.providerQuery()+" "+i.person))if(word.matches("[\\p{L}\\p{N}]+")){
   terms.add(word+"*");
   if(word.length()>=4){String phonetic=phoneticWord(word);if(!phonetic.equals(word))terms.add("\""+phonetic+"\"");
   }
   if(terms.size()>=24)break;
  }
  // One character title-prefix search is useful, but don't turn filler words into a wildcard.
  if(terms.isEmpty()){String raw=norm(i.providerQuery());if(raw.matches("[\\p{L}\\p{N}]{1,2}"))terms.add(raw+"*");}
  return String.join(" OR ",terms);
 }
 static final class Data {
  static final Data EMPTY=new Data("","","",0);
  final String people,keywords,franchise;final int popularity;
  Data(String people,String keywords,String franchise,int popularity){
   this.people=people==null?"":people;this.keywords=keywords==null?"":keywords;this.franchise=franchise==null?"":franchise;this.popularity=Math.max(0,popularity);
  }
  Data merge(Data other){
   if(same(other))return this;
   return new Data(join(people,other.people,4000),join(keywords,other.keywords,4000),join(franchise,other.franchise,400),Math.max(popularity,other.popularity));
  }
  boolean same(Data b){return popularity==b.popularity&&people.equals(b.people)&&keywords.equals(b.keywords)&&franchise.equals(b.franchise);}
  private static String join(String a,String b,int max){
   if(a.isEmpty())return b.length()>max?b.substring(0,max):b;if(b.isEmpty()||a.equals(b))return a;
   LinkedHashSet<String> set=new LinkedHashSet<>(Arrays.asList(a.split("\\|")));set.addAll(Arrays.asList(b.split("\\|")));
   String out=String.join("|",set);return out.length()>max?out.substring(0,max):out;
  }
 }
}
