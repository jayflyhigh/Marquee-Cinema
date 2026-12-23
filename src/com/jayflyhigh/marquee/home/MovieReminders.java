package com.jayflyhigh.marquee.home;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.media.*;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import org.json.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** One system alarm per saved movie; all records remain in local storage.
 * Distinct URI identities avoid collisions between movies or notifications.
 * Alarms are restored after reboot, update, clock/timezone and permission changes. */
public final class MovieReminders {
 public static final String FIRE="com.jayflyhigh.marquee.cinema.SHOWTIME_ALARM",DISMISS="com.jayflyhigh.marquee.cinema.DISMISS_ALARM",OPEN="com.jayflyhigh.marquee.cinema.OPEN_SCREENING";
 private static final String STATE="marquee_reminders",DEFAULT_SOUND="default",SILENT="silent";
 private static final int NOTIFICATION=100;
 private static final int PI=PendingIntent.FLAG_IMMUTABLE;
 static SharedPreferences state(Context c){return c.getSharedPreferences(STATE,Context.MODE_PRIVATE);}
 public static boolean notificationsAllowed(Context c){return c.getSystemService(NotificationManager.class).areNotificationsEnabled();}
 public static boolean exactAllowed(Context c){return Build.VERSION.SDK_INT<31||c.getSystemService(AlarmManager.class).canScheduleExactAlarms();}
 public static Uri soundUri(String sound){
  if(SILENT.equals(sound))return null;
  if(sound==null||sound.isEmpty()||DEFAULT_SOUND.equals(sound))return Settings.System.DEFAULT_ALARM_ALERT_URI;
  try{Uri u=Uri.parse(sound);if("content".equals(u.getScheme())||"android.resource".equals(u.getScheme()))return u;}catch(Exception ignored){}
  return Settings.System.DEFAULT_ALARM_ALERT_URI;
 }
 public static String soundName(Context c,String sound){
  if(SILENT.equals(sound))return "Silent";
  if(sound==null||sound.isEmpty()||DEFAULT_SOUND.equals(sound)||Settings.System.DEFAULT_ALARM_ALERT_URI.toString().equals(sound))return "Default alarm";
  try{Ringtone r=RingtoneManager.getRingtone(c,soundUri(sound));if(r!=null){String title=r.getTitle(c);if(title!=null&&!title.isEmpty())return title;}}catch(Exception ignored){}
  return "Selected alarm sound";
 }
 public static String selectedSound(Uri uri){if(uri==null)return SILENT;return uri.equals(Settings.System.DEFAULT_ALARM_ALERT_URI)?DEFAULT_SOUND:uri.toString();}
 public static long next(Movie m,long now){return m.reminderEnabled?ReminderSchedule.next(m.date,m.minute,now,ZoneId.systemDefault()):-1;}
 private static Uri key(String type,String id){return new Uri.Builder().scheme("marquee").authority(type).appendPath(id).build();}
 private static Intent alarmIntent(Context c,String id,long due){return new Intent(c,ReminderReceiver.class).setAction(FIRE).setData(key("reminder",id)).putExtra("id",id).putExtra("due",due);}
 private static String dueKey(String id){return "due:"+id;}
 private static String lastKey(String id){return "last:"+id;}
 private static String signatureKey(String id){return "signature:"+id;}
 private static String signature(Movie m){return m.date+"|"+m.minute;}
 private static Movie find(Context c,String id){for(Movie m:movies(c))if(m.id.equals(id))return m;return null;}
 private static List<Movie> movies(Context c){
  ArrayList<Movie> out=new ArrayList<>();
  try{JSONArray a=new JSONArray(c.getSharedPreferences("marquee",Context.MODE_PRIVATE).getString("movies","[]"));for(int i=0;i<a.length();i++)try{out.add(new Movie(a.getJSONObject(i)));}catch(Exception ignored){}}catch(Exception ignored){}
  return out;
 }
 private static void cancelAlarm(Context c,String id){
  PendingIntent old=PendingIntent.getBroadcast(c,0,alarmIntent(c,id,0),PI|PendingIntent.FLAG_NO_CREATE);
  if(old!=null){c.getSystemService(AlarmManager.class).cancel(old);old.cancel();}
  state(c).edit().remove(dueKey(id)).apply();
 }
 public static void remove(Context c,String id){
  cancelAlarm(c,id);state(c).edit().remove(lastKey(id)).remove(signatureKey(id)).apply();dismiss(c,id);
 }
 public static void dismiss(Context c,String id){c.getSystemService(NotificationManager.class).cancel(id,NOTIFICATION);}
 public static void schedule(Context c,Movie m){schedule(c,m,false);}
 private static void schedule(Context c,Movie m,boolean preserveOverdue){
  if(m==null||m.id.isEmpty())return;
  SharedPreferences store=state(c);String sig=signature(m);boolean same=sig.equals(store.getString(signatureKey(m.id),""));
  long previous=store.getLong(dueKey(m.id),-1L),now=System.currentTimeMillis();
  // A delayed inexact alarm may already be pending; opening the app must
  // not discard it. Force rebuild only for explicit schedule/clock changes.
  if(preserveOverdue&&same&&m.reminderEnabled&&previous>0&&previous<=now&&PendingIntent.getBroadcast(c,0,alarmIntent(c,m.id,0),PI|PendingIntent.FLAG_NO_CREATE)!=null)return;
  cancelAlarm(c,m.id);
  if(!same)store.edit().putString(signatureKey(m.id),sig).remove(lastKey(m.id)).apply();
  if(same&&store.getLong(lastKey(m.id),-1L)>0)return;
  long due=next(m,now);
  if(due<0)return;
  PendingIntent pi=PendingIntent.getBroadcast(c,0,alarmIntent(c,m.id,due),PI|PendingIntent.FLAG_UPDATE_CURRENT);
  store.edit().putLong(dueKey(m.id),due).apply();
  AlarmManager alarm=c.getSystemService(AlarmManager.class);
  try{if(exactAllowed(c)){alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,pi);return;}}catch(SecurityException ignored){}
  // Approximate notification if user has not allowed exact alarms.
  alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,pi);
 }
 public static void rebuild(Context c,boolean preserveOverdue){
  Set<String> ids=new HashSet<>();
  for(Movie m:movies(c)){ids.add(m.id);schedule(c,m,preserveOverdue);}
  for(String k:state(c).getAll().keySet())if(k.startsWith("due:")&&!ids.contains(k.substring(4)))remove(c,k.substring(4));
 }
 static void fire(Context c,String id,long due){
  SharedPreferences st=state(c);Movie m=find(c,id);
  if(m==null||!m.reminderEnabled||due<=0||st.getLong(dueKey(id),-1L)!=due||!signature(m).equals(st.getString(signatureKey(id),"")))return;
  if(due>System.currentTimeMillis()+1000){schedule(c,m);return;}
  // Consume this one-time showtime even if notifications are disabled.
  // Reopening the app cannot schedule or deliver it twice.
  st.edit().putLong(lastKey(id),due).remove(dueKey(id)).apply();
  if(notificationsAllowed(c))try{notifyMovie(c,m,due);}catch(Exception ignored){}
  cancelAlarm(c,id);
 }
 private static String channel(Context c,Movie m){
  Uri uri=soundUri(m.reminderSound);
  String uid=uri==null?"silent":UUID.nameUUIDFromBytes(uri.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
  String id="showtimes_"+uid;
  NotificationManager manager=c.getSystemService(NotificationManager.class);
  if(manager.getNotificationChannel(id)==null){
   NotificationChannel ch=new NotificationChannel(id,"Showtimes · "+soundName(c,m.reminderSound),NotificationManager.IMPORTANCE_HIGH);
   ch.setDescription("Movie showtime reminder alarms");
   ch.enableVibration(true);
   ch.setSound(uri,new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
   manager.createNotificationChannel(ch);
  }
  return id;
 }
 private static void notifyMovie(Context c,Movie m,long due){
  Intent open=new Intent(c,MainActivity.class).setAction(OPEN).setData(key("screening",m.id)).putExtra("id",m.id).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
  PendingIntent click=PendingIntent.getActivity(c,0,open,PI|PendingIntent.FLAG_UPDATE_CURRENT);
  Intent stop=new Intent(c,ReminderReceiver.class).setAction(DISMISS).setData(key("dismiss",m.id)).putExtra("id",m.id);
  PendingIntent stopPi=PendingIntent.getBroadcast(c,0,stop,PI|PendingIntent.FLAG_UPDATE_CURRENT);
  String time=Instant.ofEpochMilli(due).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("h:mm a",Locale.US));
  String detail=LocationChoices.label(m.location)+" · "+time+" · "+m.count()+" "+(m.count()==1?"ticket":"tickets");
  Notification.Builder b=new Notification.Builder(c,channel(c,m)).setSmallIcon(com.jayflyhigh.marquee.cinema.R.drawable.ic_reminder)
    .setContentTitle("Showtime: "+m.title).setContentText(detail).setStyle(new Notification.BigTextStyle().bigText(detail))
    .setCategory(Notification.CATEGORY_ALARM).setWhen(due).setShowWhen(true).setAutoCancel(true).setContentIntent(click)
    .setVisibility(Notification.VISIBILITY_PRIVATE).setColor(0xff9fe4d6).addAction(new Notification.Action.Builder(null,"Dismiss",stopPi).build());
  Notification note=b.build();
  if(m.reminderLoop&&soundUri(m.reminderSound)!=null)note.flags|=Notification.FLAG_INSISTENT;
  c.getSystemService(NotificationManager.class).notify(m.id,NOTIFICATION,note);
 }
}
