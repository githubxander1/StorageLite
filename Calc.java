package local.storagelite;
import java.util.Locale;
class Calc {
 static final long MB=1048576L, GB=1024*MB, DAY=86400000L;
 static String size(long n){return String.format(Locale.CHINA,n>=GB?"%.2f GiB":n>=MB?"%.1f MiB":"%.1f KiB",n>=GB?n/(double)GB:n>=MB?n/(double)MB:n/1024.0);}
 static String diff(long n){return n==0?"持平":(n>0?"+":"−")+size(Math.abs(n));}
 static long net(long data,long cache){return Math.max(0,data-cache);}
 static boolean comparable(long elapsed,int days){
  return days==0 || elapsed>=days*DAY && elapsed<=days*DAY+DAY;
 }
 static long days(long before,long now,long elapsed){
  if(elapsed<3*DAY||before<=now)return -1;
  return (long)Math.ceil((double)now*elapsed/DAY/(before-now));
 }
 static boolean fits(long free,long bytes){return bytes>0 && free-bytes>=GB+16*MB;}
 static String key(String p,long v,long update){return p+"_"+v+"_"+update;}
}
