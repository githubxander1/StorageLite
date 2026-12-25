package local.storagelite;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.provider.MediaStore;
import android.os.ParcelFileDescriptor;
import java.io.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;
import static local.storagelite.Calc.*;
class Vault {
 static boolean exists(Context c,SharedPreferences prefs,String id){
  String u=prefs.getString("uri."+id,null);
  if(u==null)return false;
  try(ParcelFileDescriptor fd=c.getContentResolver().openFileDescriptor(Uri.parse(u),"r")){
   return fd!=null&&fd.getStatSize()>0&&fd.getStatSize()==prefs.getLong("len."+id,-1);
  }catch(Exception e){return false;}
 }
 static void copy(InputStream in,OutputStream out,byte[] buf)throws IOException{
  int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
 }
 static void backup(Store s,Store.Item x)throws Exception{
  if(exists(s.c,s.pref,x.id())){x.saved=true;return;}
  PackageInfo pi=s.c.getPackageManager().getPackageInfo(x.p,0);
  if(pi.lastUpdateTime!=x.lastUpdateTime)throw new IOException("应用已更新，请刷新");
  ArrayList<String> paths=new ArrayList<>();paths.add(pi.applicationInfo.sourceDir);
  if(pi.applicationInfo.splitSourceDirs!=null)Collections.addAll(paths,pi.applicationInfo.splitSourceDirs);
  long bytes=0;for(String path:paths)bytes+=new File(path).length();
  if(!fits(Store.available(),bytes))throw new IOException("需预留 1 GiB");
  boolean single=paths.size()==1;
  ContentValues v=new ContentValues();
  v.put("_display_name",x.p+"_"+pi.getLongVersionCode()+(single?".apk":".zip"));
  v.put("mime_type",single?"application/vnd.android.package-archive":"application/zip");
  v.put("relative_path","Download/StorageLite/");v.put("is_pending",1);
  ContentResolver r=s.c.getContentResolver();Uri u=r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);
  if(u==null)throw new IOException("无法创建备份");
  boolean done=false;
  try{
   MessageDigest sha=MessageDigest.getInstance("SHA-256");byte[] buf=new byte[65536];
   try(DigestOutputStream out=new DigestOutputStream(new BufferedOutputStream(r.openOutputStream(u)),sha)){
    if(single){try(InputStream in=new FileInputStream(paths.get(0))){copy(in,out,buf);}}
    else try(ZipOutputStream z=new ZipOutputStream(out)){
     z.setLevel(0);
     for(int i=0;i<paths.size();i++){
      z.putNextEntry(new ZipEntry(i==0?"base.apk":"split_"+i+".apk"));
      try(InputStream in=new FileInputStream(paths.get(i))){copy(in,z,buf);}z.closeEntry();
     }
    }
   }
   byte[] expected=sha.digest();long len=0;
   try(InputStream in=r.openInputStream(u)){
    int n;while((n=in.read(buf))!=-1){sha.update(buf,0,n);len+=n;}
   }
   if(len<bytes||!MessageDigest.isEqual(expected,sha.digest()))throw new IOException("校验失败");
   v.clear();v.put("is_pending",0);
   if(r.update(u,v,null,null)!=1)throw new IOException("保存失败");
   done=true;
   s.pref.edit().putString("label."+x.id(),x.label+" · "+x.p+"_"+pi.getLongVersionCode()+(single?".apk":".zip")).putString("uri."+x.id(),u.toString()).putLong("len."+x.id(),len).commit();x.saved=true;
  }finally{if(!done)r.delete(u,null,null);}
 }
}
