package local.storagelite;
class Test extends Calc {
 public static void main(String[] args){
 assert comparable(25*3600000L,1)&&!comparable(3*DAY,1)&&!comparable(6*DAY,7)&&comparable(50*DAY,0);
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
