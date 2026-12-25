package local.storagelite;
import android.app.*;
import android.app.job.*;
import android.content.*;
import static local.storagelite.Calc.*;
public class Daily extends JobService {
 static void schedule(Context c){
  JobScheduler j=c.getSystemService(JobScheduler.class);
  int hours=c.getSharedPreferences("config",0).getInt("hours",24);
  if(hours==0){j.cancel(42);return;}
  long period=hours*3600000L;
  JobInfo old=j.getPendingJob(42);
  if(old==null||old.getIntervalMillis()!=period)
   j.schedule(new JobInfo.Builder(42,new ComponentName(c,Daily.class)).setPersisted(true).setPeriodic(period).build());
 }
 static void alert(Store s){
  Context c=s.c;NotificationManager nm=c.getSystemService(NotificationManager.class);
  String msg=s.warning();
  if(msg.isEmpty()){nm.cancel(42);return;}
  if(!nm.areNotificationsEnabled()||s.time-s.pref.getLong("alert",0)<DAY)return;
  nm.createNotificationChannel(new NotificationChannel("space","空间提醒",NotificationManager.IMPORTANCE_DEFAULT));
  PendingIntent open=PendingIntent.getActivity(c,0,new Intent(c,Main.class),PendingIntent.FLAG_IMMUTABLE);
  nm.notify(42,new Notification.Builder(c,"space").setSmallIcon(android.R.drawable.stat_notify_error).setContentTitle("轻仓 · 存储提醒").setContentText(msg).setContentIntent(open).setAutoCancel(true).build());
  s.pref.edit().putLong("alert",s.time).apply();
 }
 volatile JobParameters active;
 public boolean onStartJob(JobParameters p){
  active=p;Store.worker.execute(()->{
   try(Store s=new Store(this)){if(active==p){s.scan(1,true);if(active==p)alert(s);}}
   catch(Exception e){android.util.Log.e("StorageLite","Daily scan failed",e);}
   finally{if(active==p)jobFinished(p,false);}
  });return true;
 }
 public boolean onStopJob(JobParameters p){active=null;return false;}
}
