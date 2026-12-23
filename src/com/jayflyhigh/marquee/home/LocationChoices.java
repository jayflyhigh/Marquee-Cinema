package com.jayflyhigh.marquee.home;

import java.util.*;

/** Location chooser display helpers. Preserve the user's custom names and
 * insertion order, and never add the same room with different casing. */
public final class LocationChoices {
 private static final List<String> DEFAULTS=Arrays.asList("Living Room","Bedroom","Dining Room");
 /** Null means no stored preference yet. A stored empty list is intentional. */
 public static List<String> restore(Collection<String> stored){
  return display(stored==null?DEFAULTS:stored,"");
 }
 public static String first(Collection<String> rooms){
  List<String> choices=display(rooms,"");return choices.isEmpty()?"":choices.get(0);
 }
 public static String label(String name){return clean(name).isEmpty()?"Location not set":clean(name);}
 public static boolean remove(Collection<String> rooms,String name){
  return rooms!=null&&rooms.removeIf(room->selected(room,name));
 }
 public static String afterRemoval(String current,String removed){
  return selected(removed,current)?"":current==null?"":current;
 }
 private static String clean(String name){return name==null?"":name.trim();}
 public static String canonical(Collection<String> rooms,String candidate){
  String name=clean(candidate);if(name.isEmpty())return "";
  if(rooms!=null)for(String room:rooms)if(clean(room).equalsIgnoreCase(name))return clean(room);
  return name;
 }
 public static List<String> display(Collection<String> rooms,String current){
  List<String> result=new ArrayList<>();
  if(rooms!=null)for(String room:rooms)append(result,room);
  append(result,current);
  return result;
 }
 private static void append(List<String> result,String name){
  String cleanName=clean(name);if(cleanName.isEmpty())return;
  for(String existing:result)if(existing.equalsIgnoreCase(cleanName))return;
  result.add(cleanName);
 }
 public static boolean selected(String candidate,String current){return !clean(candidate).isEmpty()&&clean(candidate).equalsIgnoreCase(clean(current));}
 public static String icon(String name){
  String room=clean(name).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+"," ").trim();
  if(room.matches(".*\\b(?:bedroom|bed room|bed|nursery|guest room)\\b.*"))return "bed";
  if(room.matches(".*\\b(?:dining|kitchen|breakfast|table)\\b.*"))return "dining";
  if(room.matches(".*\\b(?:theater|theatre|cinema|media room|movie room|tv room|gaming|game room|projector)\\b.*"))return "screen";
  if(room.matches(".*\\b(?:living|lounge|family room|den|sitting|sofa)\\b.*"))return "sofa";
  if(room.matches(".*\\b(?:patio|garden|porch|deck|outdoor|yard|backyard|balcony)\\b.*"))return "outdoor";
  return "room";
 }
}
