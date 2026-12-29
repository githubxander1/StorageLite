package local.storagelite;
class Test extends Calc {
 public static void main(String[] args){
 java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Shanghai"));
 long now=100*DAY+HOUR,mid=now-9*HOUR;
 assert start(now,1)==mid&&start(now,7)==mid-6*DAY&&start(now,30)==mid-29*DAY&&start(now,0)==0;
 assert better(now,mid,0,now-HOUR)&&!better(now,mid,0,now);
 assert better(now,mid,0,mid-HOUR/2)&&!better(now,mid,0,mid-2*HOUR);
 assert better(now,mid,mid-HOUR/2,mid+60000)&&!better(now,mid,mid,now-HOUR);
 assert better(now,0,now-DAY,now-40*DAY);
 assert percent(64*GB,105*GB)==39&&percent(GB,GB)==0&&percent(0,GB)==100;
 assert fraction(120,100,200)==0.2f&&fraction(7,7,7)==0.5f;
 assert days(10*GB,7*GB,3*DAY)==7;
 assert days(10*GB,7*GB,DAY)==-1;
 assert days(7*GB,10*GB,10*DAY)==-1;
 assert net(300,100)==200 && net(100,120)==0;
 assert !fits(GB,1)&&fits(3*GB,GB)&&!fits(3*GB,0);
 assert !key("a",2,1).equals(key("a",1,1));
 assert diff(0).equals("持平")&&diff(-GB).startsWith("−")&&size(GB).equals("1.00 GiB");
 System.out.println("Calc checks passed");
 }
}
