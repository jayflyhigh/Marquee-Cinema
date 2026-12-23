package com.jayflyhigh.marquee.home;
import android.content.*;
import android.app.AlarmManager;

public final class ReminderReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context context,Intent intent){
  if(intent==null)return;
  String action=intent.getAction(),id=intent.getStringExtra("id");
  if(MovieReminders.FIRE.equals(action)){if(id!=null)MovieReminders.fire(context,id,intent.getLongExtra("due",-1));}
  else if(MovieReminders.DISMISS.equals(action)){if(id!=null)MovieReminders.dismiss(context,id);}
  else if(Intent.ACTION_BOOT_COMPLETED.equals(action)||Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)||Intent.ACTION_TIME_CHANGED.equals(action)||Intent.ACTION_TIMEZONE_CHANGED.equals(action)||AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED.equals(action)){PendingResult pending=goAsync();new Thread(()->{try{MovieReminders.rebuild(context.getApplicationContext(),false);}finally{pending.finish();}},"Marquee reminder restore").start();}
 }
}
