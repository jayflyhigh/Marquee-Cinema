package com.jayflyhigh.marquee.home;
import org.json.*;
public class Movie {
 transient String panelPoster="";
 transient boolean searchOrigin; // Import state only, never persisted.
 public String id="",title="",link="",description="",rating="",duration="",genre="",release="",poster="",cover="",location="",date="";
 public String posterOrigin="",coverOrigin="",imdbUrl=""; public int posterPolicy=0,coverPolicy=0;
 public boolean reminderEnabled=true,reminderLoop=true; public String reminderSound="";
 public int minute=-1; public int[] tickets={0,0,0};
 public Movie(){}
 public Movie(JSONObject j){id=j.optString("id");link=j.optString("link");String rawTitle=j.optString("title");String cleaned=MovieTitle.clean(rawTitle,link);title=cleaned.isEmpty()?rawTitle:cleaned;description=j.optString("description");rating=j.optString("rating");duration=j.optString("duration");genre=j.optString("genre");release=j.optString("release");if(release.isEmpty())release=MovieTitle.year(rawTitle,link,"");poster=j.optString("poster");posterOrigin=j.optString("posterOrigin");posterPolicy=j.optInt("posterPolicy",0);cover=j.optString("cover");coverOrigin=j.optString("coverOrigin");coverPolicy=j.optInt("coverPolicy",0);imdbUrl=j.optString("imdbUrl");location=j.optString("location");date=j.optString("date");minute=j.optInt("minute",-1);reminderEnabled=j.optBoolean("reminderEnabled",true);reminderLoop=j.optBoolean("reminderLoop",true);reminderSound=j.optString("reminderSound","");JSONArray a=j.optJSONArray("tickets");if(a!=null)for(int i=0;i<3;i++)tickets[i]=a.optInt(i);if(!title.equals(rawTitle)){if(!"manual".equals(posterOrigin)&&!poster.contains("_poster_selected_"))posterPolicy=0;if("google".equals(coverOrigin))coverPolicy=Math.min(coverPolicy,1);}}
 public JSONObject json(){JSONObject j=new JSONObject();try{j.put("id",id);j.put("title",title);j.put("link",link);j.put("description",description);j.put("rating",rating);j.put("duration",duration);j.put("genre",genre);j.put("release",release);j.put("poster",poster);j.put("posterOrigin",posterOrigin);j.put("posterPolicy",posterPolicy);j.put("cover",cover);j.put("coverOrigin",coverOrigin);j.put("coverPolicy",coverPolicy);j.put("imdbUrl",imdbUrl);j.put("location",location);j.put("date",date);j.put("minute",minute);j.put("reminderEnabled",reminderEnabled);j.put("reminderLoop",reminderLoop);j.put("reminderSound",reminderSound);JSONArray a=new JSONArray();for(int i:tickets)a.put(i);j.put("tickets",a);}catch(Exception ignored){}return j;}
 public int count(){return tickets[0]+tickets[1]+tickets[2];}
}
