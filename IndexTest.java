package local.storagelite;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.util.*;

public class IndexTest {
 static Path root;
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 static Recent job(){return new Recent(root,0,false,0,false,"",300,()->false);}
 public static void main(String[] args)throws Exception{
  Path tmp=Files.createTempDirectory(Paths.get("/data/local/tmp"),"lite-check-");
  try{
   root=Files.createDirectory(tmp.resolve("share"));
   Path dir=Files.createDirectories(root.resolve("Download/WeiXin"));
   File db=tmp.resolve("index.db").toFile();
   Path old=Files.write(dir.resolve("old.txt"),new byte[2]);
   for(int i=0;i<305;i++)Files.write(root.resolve(i+".jpg"),new byte[0]);
   try(FileIndex x=new FileIndex(db)){
    x.update(job(),()->true);
    check(x.read(job(),true,0).isEmpty()&&x.previous==0);
    Files.write(old,new byte[8]);
    Path pdf=Files.write(dir.resolve("new.PDF"),new byte[5]);
    Files.setLastModifiedTime(pdf,FileTime.fromMillis(946684800000L));
    Recent filter=new Recent(root,1,false,0,true,"jpg",1,()->false);
    x.update(filter,()->true);
    check(x.read(filter,true,0).isEmpty()&&x.added==1);
   }
   try(FileIndex x=new FileIndex(db)){
    Recent wx=new Recent(root,4,true,0,false,"pdf",1,()->false);
    check(x.read(wx,true,0).get(0).path.endsWith("new.PDF")&&wx.count==1);
    check(x.read(job(),false,0).size()==300);
    Files.move(old,dir.resolve("renamed.txt"));
    long before=x.scanned;
    try{x.update(job(),()->false);throw new AssertionError();}catch(IOException expected){}
    check(x.scanned==before&&x.read(job(),true,0).get(0).path.endsWith("new.PDF"));
    x.update(job(),()->true);
    check(x.read(job(),true,0).size()==2&&x.added==2);
    x.update(job(),()->true);
    check(x.read(job(),true,0).size()==2);
    long now=System.currentTimeMillis();
    x.db.execSQL("UPDATE files SET fresh=? WHERE path LIKE '%PDF'",new Object[]{now-2*FileIndex.DAY});
    x.update(job(),()->true);
    check(x.read(job(),true,now-FileIndex.DAY).size()==1);
    check(x.read(job(),true,now-7*FileIndex.DAY).size()==2);
    check(x.read(job(),true,now+FileIndex.DAY).isEmpty());
    Files.write(old,new byte[1]);
    x.update(job(),()->true);
    check(x.read(job(),true,0).size()==3);
    x.db.execSQL("UPDATE files SET fresh=0,t=1000");
    x.db.execSQL("UPDATE files SET t=? WHERE path LIKE '%PDF'",new Object[]{now-3600000});
    x.db.execSQL("UPDATE files SET fresh=1 WHERE path LIKE '%renamed.txt'");
    x.db.setVersion(0);
   }
   try(FileIndex x=new FileIndex(db)){
    x.update(job(),()->true);
    long since=System.currentTimeMillis()-FileIndex.DAY;
    List<Recent.Entry> migrated=x.read(job(),true,since);
    check(migrated.size()==2&&migrated.get(1).estimated);
    x.update(job(),()->true);
    check(x.read(job(),true,since).size()==2);
   }
   System.out.println("Index tests passed");
  }finally{
   try(java.util.stream.Stream<Path> paths=Files.walk(tmp)){
    for(Path file:paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.delete(file);
   }
  }
 }
}
