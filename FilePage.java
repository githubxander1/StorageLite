package local.storagelite;
import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.view.*;
import android.widget.*;
import android.text.TextUtils;
import java.io.File;
import java.util.*;
import static local.storagelite.Calc.*;
import static local.storagelite.Main.*;

final class FilePage {
 final Main m;
 int type,allPeriod,limit=300;
 boolean wechat,largest,onlyNew;
 volatile boolean needsScan=true;
 void refresh(){needsScan=true;limit=300;show();}
 volatile int generation;
 String query="";
 final int[] spans={0,1,7,30};
 final String[] dates={"不限时间","近 24 小时","近 7 天","近 30 天"};
 FilePage(Main a){m=a;}
 void show(){
  int token=++generation;
  LinearLayout b=m.body;b.removeAllViews();
  m.status.setText("最近文件");
  if(!Environment.isExternalStorageManager()){
   m.hint(b,"需要「所有文件访问权限」才能查找系统未收录的文档和微信保存的文件。此权限具备读写能力，本页只读取文件信息，不删除、不上传。");
   b.addView(m.btn("前往授权",true,()->m.launch(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:"+m.getPackageName())))));
   return;
  }
  int newPeriod=m.pref.getInt("fileNewPeriod",1);
  int period=onlyNew?newPeriod:allPeriod;
  long since=newPeriod==0?0:System.currentTimeMillis()-spans[newPeriod]*DAY;
  LinearLayout changes=m.box(true);b.addView(changes);
  m.flex(changes,m.btn("所有文件",!onlyNew,()->{onlyNew=false;reset();}));
  TextView freshButton=m.btn("最近新增",onlyNew,()->{onlyNew=true;refresh();});
  m.flex(changes,freshButton);
  LinearLayout source=m.box(true);
  m.flex(source,m.btn("共享存储",!wechat,()->{wechat=false;reset();}));
  m.flex(source,m.btn("微信",wechat,()->{wechat=true;reset();}));
  m.flex(source,m.btn(largest?"按大小 ↓":"按时间 ↓",false,()->{largest=!largest;reset();}));b.addView(source);
  LinearLayout types=m.box(true);b.addView(types);
  for(int i=0;i<Recent.TYPES.length;i++){
   int n=i;TextView v=m.btn(Recent.TYPES[i],type==i,()->{type=n;reset();});v.setPadding(0,0,0,0);m.flex(types,v);
  }
  LinearLayout options=m.box(true);b.addView(options);
  m.flex(options,m.btn(dates[period],false,()->new AlertDialog.Builder(m).setItems(dates,(d,w)->{if(onlyNew)m.pref.edit().putInt("fileNewPeriod",w).apply();else allPeriod=w;reset();}).show()));
  TextView search=m.btn(query.isEmpty()?"搜索名称或路径":"搜索 · "+query,false,this::search);
  search.setSingleLine();search.setEllipsize(TextUtils.TruncateAt.END);m.flex(options,search);
  TextView stamp=m.text("",12,MUTE,false);b.addView(stamp);
  m.hint(b,onlyNew?"按首次发现时间筛选 · 补录项使用文件时间":wechat?"微信公开目录 · 不含聊天数据库和私有缓存":"按创建或修改时间统计 · 不含隐藏目录及应用私有区");
  TextView summary=m.text("正在查找文件…",14,GREEN,true);b.addView(summary);
  ListView list=new ListView(m);m.fill(b,list);
  Recent job=new Recent(Environment.getExternalStorageDirectory().toPath(),type,wechat,period==0?0:System.currentTimeMillis()-spans[period]*DAY,largest,query,limit,()->generation!=token);
  boolean changesOnly=onlyNew;
  Store.worker.execute(()->{
   if(generation!=token)return;
   try(FileIndex index=new FileIndex(new File(m.getNoBackupFilesDir(),"recent.db"))){
    if(needsScan||index.scanned==0){
     index.update(job,Environment::isExternalStorageManager);
     if(generation!=token)return;
     needsScan=false;
    }
    List<Recent.Entry> result=index.read(job,changesOnly,since);
    m.runOnUiThread(()->{
     if(token!=generation||m.isDestroyed())return;
     freshButton.setText((newPeriod==0?"全部新增":spans[newPeriod]==1?"24 小时新增":spans[newPeriod]+" 天新增")+" · "+index.added);
     stamp.setText(index.previous==0?"已建立基线，后续发现的新文件会保留":String.format(Locale.CHINA,"上次扫描 %1$tm/%1$td %1$tR · 刷新不会清空新增",index.scanned));
     summary.setText(job.count+" 个文件  ·  "+size(job.bytes)+(job.skipped==0?"":"  ·  跳过 "+job.skipped+" 项"));
     if(result.isEmpty()){summary.setText(changesOnly&&index.added==0?"所选时间内没有新增文件":"未找到匹配文件，请调整筛选或检查权限");return;}
     if(job.count>result.size()&&limit<3000)list.addFooterView(m.btn("显示更多 · 已列出 "+result.size(),false,()->{limit+=300;show();}));
     else if(job.count>result.size())list.addFooterView(m.text("已显示前 3000 项，请缩小范围",13,MUTE,false));
     list.setAdapter(new BaseAdapter(){
      public int getCount(){return result.size();}
      public Object getItem(int i){return result.get(i);}
      public long getItemId(int i){return i;}
      public View getView(int i,View v,ViewGroup parent){
       LinearLayout row=(LinearLayout)v;
       if(row==null){
        row=m.box(false);m.bg(row,WHITE,10);
        TextView name=m.text("",15,INK,true);name.setSingleLine();name.setEllipsize(TextUtils.TruncateAt.MIDDLE);row.addView(name);
        TextView sub=m.text("",12,MUTE,false);sub.setSingleLine();sub.setEllipsize(TextUtils.TruncateAt.END);row.addView(sub);
       }
       Recent.Entry e=result.get(i);int j=e.path.lastIndexOf('/')+1;
       ((TextView)row.getChildAt(0)).setText((e.fresh?(e.estimated?"[补录] ":"[新增] "):"")+e.path.substring(j));
       ((TextView)row.getChildAt(1)).setText(String.format(Locale.CHINA,"%ty/%<tm/%<td %<tR  ·  %s  ·  %s",e.time,size(e.size),e.path.substring(0,j)));
       return row;
      }
     });list.setOnItemClickListener((p,v,i,id)->{if(i<result.size())detail(result.get(i));});
    });
   }catch(Exception e){m.runOnUiThread(()->{if(token==generation)summary.setText("读取失败，请检查权限后刷新");});}
  });
 }
 void reset(){limit=300;show();}
 void search(){
  EditText e=new EditText(m);e.setSingleLine();e.setText(query);
  new AlertDialog.Builder(m).setTitle("文件名或路径").setView(e).setPositiveButton("搜索",(d,w)->{query=e.getText().toString().trim();reset();}).setNeutralButton("清除",(d,w)->{query="";reset();}).setNegativeButton("取消",null).show();
 }
 void detail(Recent.Entry e){
  File f=new File(Environment.getExternalStorageDirectory(),e.path);
  String path=f.getAbsolutePath();
  new AlertDialog.Builder(m).setTitle(f.getName()).setMessage((onlyNew?(e.estimated?"补录时间 ":"首次发现 "):"文件时间 ")+String.format(Locale.CHINA,"%tF %<tT  ·  %s  ·  %s\n\n%s",e.time,Recent.TYPES[Recent.category(f.getName())],size(e.size),path))
   .setNeutralButton("复制路径",(d,w)->{m.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("路径",path));m.toast("已复制");})
   .setNegativeButton("关闭",null).setPositiveButton("打开",(d,w)->open(path)).show();
 }
 void open(String path){
  Uri files=MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
  try(Cursor c=m.getContentResolver().query(files,new String[]{"_id","mime_type"},"_data=?",new String[]{path},null)){
   if(c!=null&&c.moveToFirst()){
    Uri uri=ContentUris.withAppendedId(files,c.getLong(0));
    String mime=c.getString(1);
    m.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,mime==null?"*/*":mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));return;
   }
  }catch(Exception ignored){}
  m.toast("系统未收录或没有适用的查看器，请复制路径到文件管理器打开");
 }
}
