package local.storagelite;
import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.content.pm.*;
import android.database.*;
import android.database.sqlite.*;
import android.os.*;
import android.os.storage.StorageManager;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import rikka.shizuku.Shizuku;
import moe.shizuku.server.*;
import static local.storagelite.Calc.*;

class Store extends SQLiteOpenHelper {
 static final ExecutorService worker=Executors.newSingleThreadExecutor();
 final Context c;
 final SharedPreferences pref;
 Store(Context context){
  super(context.getApplicationContext(),"history.db",null,1);
  c=context.getApplicationContext();pref=c.getSharedPreferences("config",0);
 }
 public void onCreate(SQLiteDatabase d){
  d.execSQL("CREATE TABLE h(p TEXT,installed INTEGER,t INTEGER,code INTEGER,data INTEGER,cache INTEGER,v INTEGER,PRIMARY KEY(p,installed,t))");
  d.execSQL("CREATE TABLE space(t INTEGER PRIMARY KEY,free INTEGER)");
 }
 public void onUpgrade(SQLiteDatabase d,int a,int b){}
 static class Item {
  String p,label,versionName; long firstInstallTime,lastUpdateTime,version,apkBytes;
  long code,data,cache,last,base,first,delta,codeDelta,when;
  boolean valid,hasBase,saved,ignore;
  int budget;
  final long[] dates=new long[4],values=new long[4],codes=new long[4];
  void sample(long now,long[] starts,long t,long c,long d){
   for(int i=0;i<WINDOWS.length;i++)if(better(now,starts[i],dates[i],t)){
    dates[i]=t;values[i]=d;codes[i]=c;
   }
  }
  void select(int i){
   when=dates[i];base=values[i];hasBase=when!=0;
   delta=hasBase?data-base:0;codeDelta=hasBase?code-codes[i]:0;
  }
  long total(){return code+data;}
  String id(){return key(p,version,lastUpdateTime);}
 }
 final ArrayList<String> archives=new ArrayList<>();
 final ArrayList<Item> items=new ArrayList<>();
 long free,total,forecast=-1,time;
 int count,period,compared;
 long[] starts=new long[4],spaceDates=new long[4],spaceValues=new long[4];
 long growth,freeChange,spaceFrom;

 void selectPeriod(int days){
  period=days;compared=0;int i=0;
  while(WINDOWS[i]!=days)i++;
  spaceFrom=spaceDates[i];freeChange=free-spaceValues[i];growth=0;
  for(Item x:items){x.select(i);if(x.hasBase&&!x.ignore){compared++;growth+=Math.max(0,x.delta);}}
 }
 final ArrayList<Long> trend=new ArrayList<>(),trendTimes=new ArrayList<>();
 boolean usage,shell;
 static boolean allowed(Context c){
  return c.getSystemService(AppOpsManager.class).unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),c.getPackageName())==0;
 }
 static long available(){return Environment.getDataDirectory().getUsableSpace();}
 // Optional read-only fallback. Never use package names as command arguments.
 Map<String,long[]> snapshot() throws Exception {
  IRemoteProcess proc=IShizukuService.Stub.asInterface(Shizuku.getBinder()).newProcess(new String[]{"/system/bin/dumpsys","-t","10","diskstats"},null,null);
  Map<String,long[]> out=new HashMap<>();
  try(BufferedReader r=new BufferedReader(new InputStreamReader(new ParcelFileDescriptor.AutoCloseInputStream(proc.getInputStream())))){
   String[] keys={"Package Names","App Sizes","App Data Sizes","Cache Sizes"};
   JSONArray[] a=new JSONArray[4];String line;
   while((line=r.readLine())!=null)for(int i=0;i<4;i++)if(line.startsWith(keys[i]+": "))a[i]=new JSONArray(line.substring(keys[i].length()+2));
   for(int i=0;i<a[0].length();i++)out.put(a[0].getString(i),new long[]{a[1].getLong(i),a[2].getLong(i),a[3].getLong(i)});
  }finally{proc.destroy();}
  return out;
 }
 void scan(int days,boolean record){
  period=days;time=System.currentTimeMillis();free=available();total=Environment.getDataDirectory().getTotalSpace();
  for(int i=0;i<4;i++)starts[i]=start(time,WINDOWS[i]);
  SQLiteDatabase d=getWritableDatabase();PackageManager pm=c.getPackageManager();
  usage=allowed(c);
  Map<String,UsageStats> recent=Collections.emptyMap();
  if(usage)try{recent=c.getSystemService(UsageStatsManager.class).queryAndAggregateUsageStats(time-180*DAY,time);}catch(Exception ignored){}
  Map<String,long[]> fallback=Collections.emptyMap();
  if(!usage&&pref.getBoolean("sh",false))try{
   if(Shizuku.pingBinder()&&Shizuku.checkSelfPermission()==0)fallback=snapshot();
  }catch(Exception ignored){}
  StorageStatsManager sm=c.getSystemService(StorageStatsManager.class);
  for(PackageInfo pi:pm.getInstalledPackages(0)){
   ApplicationInfo ai=pi.applicationInfo;
   if((ai.flags&ApplicationInfo.FLAG_SYSTEM)!=0)continue;
   Item x=new Item();x.p=pi.packageName;x.versionName=pi.versionName;x.version=pi.getLongVersionCode();
   x.firstInstallTime=pi.firstInstallTime;x.lastUpdateTime=pi.lastUpdateTime;
   x.apkBytes=new File(ai.sourceDir).length();
   if(ai.splitSourceDirs!=null)for(String path:ai.splitSourceDirs)x.apkBytes+=new File(path).length();
   x.label=ai.loadLabel(pm).toString();items.add(x);
   x.ignore=pref.getBoolean("ignore."+x.p,false);x.budget=pref.getInt("budget."+x.p,0);
   if(recent!=null&&recent.containsKey(x.p))x.last=recent.get(x.p).getLastTimeUsed();
   if(usage)try{
    StorageStats s=sm.queryStatsForPackage(ai.storageUuid==null?StorageManager.UUID_DEFAULT:ai.storageUuid,x.p,android.os.Process.myUserHandle());
    x.code=s.getAppBytes();x.data=s.getDataBytes();x.cache=s.getCacheBytes();x.valid=true;
   }catch(Exception ignored){}
   else if(fallback.containsKey(x.p)){
    long[] a=fallback.get(x.p);x.code=a[0];x.data=a[1];x.cache=a[2];x.valid=shell=true;
   }
   if(x.valid)count++;
   x.saved=Vault.exists(c,pref,x.id());
  }
  for(String k:pref.getAll().keySet())if(k.startsWith("uri.")&&Vault.exists(c,pref,k.substring(4))){
   String id=k.substring(4);
   archives.add(pref.getString("label."+id,id)+"  ·  "+size(pref.getLong("len."+id,0)));
  }
  Collections.sort(archives);
  d.beginTransaction();
  try{
   if(record){
    d.execSQL("DELETE FROM space WHERE t<? OR t>?",new Object[]{time-366*DAY,time});
    d.execSQL("DELETE FROM h WHERE t<? OR t>?",new Object[]{time-366*DAY,time});
    d.execSQL("INSERT OR REPLACE INTO space VALUES(?,?)",new Object[]{time,free});
    d.execSQL("DELETE FROM space WHERE t>=? AND t<? AND t<>(SELECT min(t) FROM space WHERE t>=?)",new Object[]{time/HOUR*HOUR,time,time/HOUR*HOUR});
   }
   try(Cursor q=d.rawQuery("SELECT t,free FROM space WHERE t>=? ORDER BY t LIMIT 1",new String[]{""+(time-30*DAY)})){
    if(q.moveToFirst())forecast=days(q.getLong(1),free,time-q.getLong(0));
   }
   try(Cursor q=d.rawQuery("SELECT t,free FROM space WHERE t>=? AND t<? ORDER BY t",new String[]{""+starts[2],""+time})){
    while(q.moveToNext()){trendTimes.add(q.getLong(0));trend.add(total-q.getLong(1));}
    trendTimes.add(time);trend.add(total-free);
   }
   try(Cursor q=d.rawQuery("SELECT t,free FROM space WHERE t<? ORDER BY t",new String[]{""+time})){
    while(q.moveToNext())for(int i=0;i<4;i++)if(better(time,starts[i],spaceDates[i],q.getLong(0))){
     spaceDates[i]=q.getLong(0);spaceValues[i]=q.getLong(1);
    }
   }
   for(Item x:items)if(x.valid){
    long installed=x.firstInstallTime;
    x.first=x.data;
    if(!shell){
     try(Cursor q=d.rawQuery("SELECT t,code,data FROM h WHERE p=? AND installed=? ORDER BY t LIMIT 1",new String[]{x.p,""+installed})){
      if(q.moveToFirst()){
       x.first=q.getLong(2);x.sample(time,starts,q.getLong(0),q.getLong(1),x.first);
      }
     }
     try(Cursor q=d.rawQuery("SELECT t,code,data FROM h WHERE p=? AND installed=? AND t>=? AND t<? ORDER BY t",new String[]{x.p,""+installed,""+(time-30*DAY-HOUR),""+time})){
      while(q.moveToNext())x.sample(time,starts,q.getLong(0),q.getLong(1),q.getLong(2));
     }
    }
    if(record&&!shell){
     // Keep the first and latest reading of each hour, including short sessions.
     long hour=time/HOUR*HOUR;
     d.execSQL("DELETE FROM h WHERE p=? AND installed=? AND t>=? AND t>(SELECT min(t) FROM h WHERE p=? AND installed=? AND t>=?)",new Object[]{x.p,installed,hour,x.p,installed,hour});
     d.execSQL("INSERT OR REPLACE INTO h VALUES(?,?,?,?,?,?,?)",new Object[]{x.p,installed,time,x.code,x.data,x.cache,x.version});
    }
   }
   selectPeriod(days);
   d.setTransactionSuccessful();
  }finally{d.endTransaction();}
  if(record&&count>0&&usage)pref.edit().putLong("lastGood",time).apply();
 }
 String history(Item x){
  StringBuilder b=new StringBuilder();
  try(Cursor q=getReadableDatabase().rawQuery("SELECT t,code,data,v FROM h WHERE p=? AND installed=? ORDER BY t DESC LIMIT 14",new String[]{x.p,""+x.firstInstallTime})){
   while(q.moveToNext())b.append(String.format(Locale.CHINA,"%tm/%<td %<tR  %s  ·  %s  ·  %d\n",q.getLong(0),size(q.getLong(1)),size(q.getLong(2)),q.getLong(3)));
  }return b.toString();
 }
 String warning(){
  StringBuilder b=new StringBuilder();
  if(free<pref.getInt("low",15)*GB)b.append("仅剩 "+size(free)+"。");
  int over=0,fast=0;
  for(Item x:items)if(x.valid&&!x.ignore){
   if(x.budget>0&&x.total()>x.budget*MB)over++;
   if(period==1&&x.hasBase&&time-x.when<2*DAY&&x.delta>=pref.getInt("fast",500)*MB)fast++;
  }
  if(over>0)b.append(over+" 个应用超预算。");
  if(fast>0)b.append(fast+" 个应用增长较快。");
  return b.toString();
 }
}
