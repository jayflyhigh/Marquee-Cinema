package com.jayflyhigh.marquee.home;

/** Resolve app-page back actions before resetting the Movies genre filter. */
public final class BackNavigation {
 public enum Destination {SHOWTIMES, LEAVE_SHOWTIMES, MOVIES, ALL_MOVIES, SYSTEM}
 public static Destination resolve(String stage,String genre){
  if("tickets".equals(stage)||"artwork".equals(stage))return Destination.SHOWTIMES;
  if("showtimes".equals(stage))return Destination.LEAVE_SHOWTIMES;
  if(!"home".equals(stage))return Destination.MOVIES;
  if(!GenreChoices.same(genre,GenreChoices.ALL))return Destination.ALL_MOVIES;
  return Destination.SYSTEM;
 }
}
