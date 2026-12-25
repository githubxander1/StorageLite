package local.storagelite;
import java.nio.file.*;
import java.util.*;
class RecentTest{
 public static void main(String[] args)throws Exception{
  assert Recent.category("a.PDF")==4&&Recent.category("会议.docx")==4&&Recent.category("b.M4A")==2;
  assert Recent.category("x.Mp4")==3&&Recent.category("abc.ZIP")==5&&Recent.category("x.jpeg")==1;
  assert Recent.wx("Download/WeiXin/f")&&Recent.wx("Pictures/WeChat/x")&&!Recent.wx("Download/NotWeixin/f");
  Path root=Files.createTempDirectory("recent-test");
  try{
   for(String p:new String[]{"Download/WeiXin/a.pdf","Pictures/WeiXin/b.jpg","Android/data/com.tencent.mm/a.pdf","Android/obb/other/c","Download/d.mp3",".hidden/z","Download/.nomedia","Download/e.zip"}){
    Path f=root.resolve(p);Files.createDirectories(f.getParent());Files.write(f,new byte[p.length()]);
   }
   Recent a=new Recent(root,0,false,0,true,"",2,()->false);
   List<Recent.Entry> r=a.scan();assert a.count==4&&r.size()==2&&r.get(0).size>=r.get(1).size;
   assert new Recent(root,4,true,0,false,"PDF",10,()->false).scan().size()==1;
   assert new Recent(root,0,true,0,false,"",10,()->false).scan().size()==2;
   assert new Recent(root,0,false,Long.MAX_VALUE,false,"",10,()->false).scan().isEmpty();
   assert new Recent(root,0,false,0,false,"",10,()->true).scan().isEmpty();
  }finally{try(java.util.stream.Stream<Path> s=Files.walk(root)){for(Path p:s.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.delete(p);}}
  System.out.println("Recent tests passed");
 }
}
