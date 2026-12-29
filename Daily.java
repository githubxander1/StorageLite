package local.storagelite;
import android.app.*;
import android.app.job.*;
import android.content.*;
import static local.storagelite.Calc.*;
public class Daily extends JobService {
 static void schedule(Context c){
  JobScheduler j=c.getSystemService(JobScheduler.class);
  int hours=c.getSharedPreferences("config",0).getInt("hours",1);
  if(hours==0){j.cancel(42);return;}
  long period=hours*3600000L;
  JobInfo old=j.getPendingJob(42);
  if(old==null||old.getIntervalMillis()!=period)
   j.schedule(new JobInfo.Builder(42,new ComponentName(c,Daily.class)).setPersisted(true).setPeriodic(period,Math.max(300000L,period/5)).build());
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
 static boolean probe(Context c){
  return c.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(43,new ComponentName(c,Daily.class))
   .setMinimumLatency(45000).setOverrideDeadline(65000).build())==JobScheduler.RESULT_SUCCESS;
 }
 static String state(Context c){
  android.content.SharedPreferences p=c.getSharedPreferences("config",0);
  int h=p.getInt("hours",1);
  if(h==0)return "自动采集已关闭";
  if(c.getSystemService(JobScheduler.class).getPendingJob(42)==null)return "定时任务缺失";
  long t=p.getLong("lastBg",0);
  return t==0?"等待首次后台采集":System.currentTimeMillis()-t>(h+1)*HOUR?"后台采集延迟":"定时任务已登记";
 }
 public static class Boot extends BroadcastReceiver{
  public void onReceive(Context c,Intent i){schedule(c);}
 }
 final java.util.Set<JobParameters> active=java.util.concurrent.ConcurrentHashMap.newKeySet();
 public boolean onStartJob(JobParameters p){
  active.add(p);Store.worker.execute(()->{
   boolean probe=p.getJobId()==43;
   try(Store s=new Store(this)){
    if(!active.contains(p))return;
    s.scan(1,true);
    if(!active.contains(p))return;
    String result=s.count+"/"+s.items.size()+(s.usage?" 系统统计":s.shell?" 缓存快照":" 无使用权限");
    SharedPreferences.Editor edit=s.pref.edit().putString(probe?"probeResult":"bgResult",result);
    if(probe)edit.putLong("probeTime",s.time);
    else if(s.count>0&&s.usage)edit.putLong("lastBg",s.time);
    edit.commit();
    android.util.Log.i("StorageLite",(probe?"probe ":"periodic ")+s.time+" "+result);
    if(!probe)alert(s);
   }catch(Exception e){android.util.Log.e("StorageLite","Daily scan failed",e);}
   finally{if(active.remove(p))jobFinished(p,false);}
  });return true;
 }
 public boolean onStopJob(JobParameters p){active.remove(p);return false;}
}
