package local.storagelite;
import java.util.*;
class Calc {
 static final long MB=1048576L, GB=1024*MB, DAY=86400000L;
 static int percent(long free,long total){
  return total<=0?0:(int)Math.round(100.0*(total-free)/total);
 }
 static float fraction(long point,long first,long last){
  return last==first?0.5f:(float)((double)(point-first)/(last-first));
 }
 static String size(long n){return String.format(Locale.CHINA,n>=GB?"%.2f GiB":n>=MB?"%.1f MiB":"%.1f KiB",n>=GB?n/(double)GB:n>=MB?n/(double)MB:n/1024.0);}
 static String diff(long n){return n==0?"持平":(n>0?"+":"−")+size(Math.abs(n));}
 static long net(long data,long cache){return Math.max(0,data-cache);}
 static final long HOUR=3600000L;
 static final int[] WINDOWS={1,7,30,0};
 // Prefer the closest reading to the start. Allow at most one hour of scheduling drift.
 static long start(long now,int days){
  if(days==0)return 0;
  Calendar c=Calendar.getInstance();c.setTimeInMillis(now);
  c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);
  c.add(Calendar.DAY_OF_MONTH,1-days);return c.getTimeInMillis();
 }
 static boolean better(long now,long target,long current,long candidate){
  if(candidate<=0||candidate>=now||candidate<target-HOUR)return false;
  return current==0||Math.abs(candidate-target)<Math.abs(current-target)
    ||(Math.abs(candidate-target)==Math.abs(current-target)&&candidate>current);
 }
 static long days(long before,long now,long elapsed){
  if(elapsed<3*DAY||before<=now)return -1;
  return (long)Math.ceil((double)now*elapsed/DAY/(before-now));
 }
 static boolean fits(long free,long bytes){return bytes>0 && free-bytes>=GB+16*MB;}
 static String key(String p,long v,long update){return p+"_"+v+"_"+update;}
}
