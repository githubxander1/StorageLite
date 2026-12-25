package local.storagelite;
import java.io.*;
import java.util.*;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.util.function.BooleanSupplier;

final class Recent extends SimpleFileVisitor<Path> {
 static final String[] TYPES={"全部","图片","音频","视频","文档","其他"};
 static final String[] GROUPS={""," jpg jpeg jfif png bmp gif tif tiff webp heic heif avif dng svg ico raw ",
 " mp3 wav flac m4a aac amr ogg opus wma ape mid midi silk m4b aiff ",
 " mp4 mkv mov avi webm m4v 3gp flv wmv ts mpg mpeg rmvb mts m2ts ",
 " doc docx xls xlsx ppt pptx pdf txt csv tsv md rtf odt ods odp wps et dps epub mobi azw3 html htm log json xml ofd xmind pages numbers key "};
 static int category(String name){
  int i=name.lastIndexOf('.');
  if(i<0||i==name.length()-1)return 5;
  String ext=" "+name.substring(i+1).toLowerCase(Locale.ROOT)+" ";
  for(int k=1;k<5;k++)if(GROUPS[k].contains(ext))return k;
  return 5;
 }
 static boolean wx(String relative){
  String s="/"+relative.toLowerCase(Locale.ROOT);
  return s.contains("/weixin/")||s.contains("/wechat/")||s.contains("/tencent/micromsg/")||s.contains("/android/media/com.tencent.mm/");
 }
 static class Entry {
  final String path;final long size,time;
  final boolean fresh,estimated;
  Entry(String p,long n,long t,boolean f,boolean est){estimated=est;path=p;size=n;time=t;fresh=f;}
 }
 interface Sink {void put(String path,long n,long time);}
 Sink sink;
 boolean rootFailed;
 final ArrayList<String> failed=new ArrayList<>();
 final Path root;
 final long since;
 final int type,limit;
 final boolean wechat;
 final String query;
 final BooleanSupplier cancel;
 final Comparator<Entry> order;
 final PriorityQueue<Entry> files;
 long bytes;int count,skipped;
 Recent(Path r,int t,boolean w,long start,boolean largest,String q,int max,BooleanSupplier stop){
  root=r;type=t;wechat=w;since=start;query=q.toLowerCase(Locale.ROOT);limit=max;cancel=stop;
  order=Comparator.comparingLong((Entry e)->largest?e.size:e.time).thenComparing(e->e.path);
  files=new PriorityQueue<>(order);
 }
 List<Entry> scan() throws IOException{
  Files.walkFileTree(root,EnumSet.noneOf(FileVisitOption.class),64,this);
  return results();
 }
 List<Entry> results(){
  ArrayList<Entry> out=new ArrayList<>(files);out.sort(order.reversed());return out;
 }
 public FileVisitResult preVisitDirectory(Path p,BasicFileAttributes a){
  if(cancel.getAsBoolean())return FileVisitResult.TERMINATE;
  if(!root.equals(p)){
   String rel=root.relativize(p).toString().replace(File.separatorChar,'/');
   if(p.getFileName().toString().startsWith(".")||rel.equalsIgnoreCase("Android/data")||rel.equalsIgnoreCase("Android/obb"))return FileVisitResult.SKIP_SUBTREE;
  }
  return FileVisitResult.CONTINUE;
 }
 public FileVisitResult visitFileFailed(Path p,IOException ex){
  if(root.equals(p))rootFailed=true;
  else failed.add(root.relativize(p).toString().replace(File.separatorChar,'/'));
  skipped++;return FileVisitResult.CONTINUE;}
 public FileVisitResult visitFile(Path p,BasicFileAttributes a){
  if(cancel.getAsBoolean())return FileVisitResult.TERMINATE;
  if(!a.isRegularFile())return FileVisitResult.CONTINUE;
  String name=p.getFileName().toString();
  if(name.startsWith("."))return FileVisitResult.CONTINUE;
  String path=root.relativize(p).toString().replace(File.separatorChar,'/');
  long t=Math.max(a.creationTime().toMillis(),a.lastModifiedTime().toMillis());
  if(sink!=null)sink.put(path,a.size(),t);
  else accept(path,a.size(),t,false,false);
  return FileVisitResult.CONTINUE;
 }
 void accept(String path,long n,long t,boolean fresh,boolean estimated){
  if(type!=0&&category(path.substring(path.lastIndexOf('/')+1))!=type)return;
  if(wechat&&!wx(path)||!query.isEmpty()&&!path.toLowerCase(Locale.ROOT).contains(query))return;
  if(t<since)return;
  count++;bytes+=n;files.offer(new Entry(path,n,t,fresh,estimated));if(files.size()>limit)files.poll();
 }
}
