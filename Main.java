package local.storagelite;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;
import rikka.shizuku.Shizuku;
import static local.storagelite.Calc.*;

public class Main extends Activity {
 static final int INK=0xff142f31, GREEN=0xff006859, MUTE=0xff536967, BG=0xfff2f6f4, RED=0xffab411d, WHITE=Color.WHITE;
 final FilePage page=new FilePage(this);
 protected void onDestroy(){page.generation++;super.onDestroy();}
 LinearLayout body,nav;TextView status;
 Store store;SharedPreferences pref;
 int tab,days=7,sort=0,filter=0;
 boolean busy,back,initial=true;
 String search="";
 Set<String> selected=new HashSet<>();
 String[] periods={"24 小时","7 天","30 天","首次以来"};
 int[] spans={1,7,30,0};
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 LinearLayout box(boolean horizontal){
  LinearLayout l=new LinearLayout(this);l.setOrientation(horizontal?0:1);l.setGravity(Gravity.CENTER_VERTICAL);return l;
 }
 void flex(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
 void fill(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(-1,0,1));}
 void bg(View v,int color,int radius){GradientDrawable d=new GradientDrawable();d.setCornerRadius(dp(radius));d.setColor(color);v.setBackground(d);}
 TextView text(String s,int sp,int color,boolean bold){
  TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);t.setPadding(dp(8),dp(6),dp(8),dp(6));
  if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);return t;
 }
 TextView btn(String s,boolean active,Runnable action){
  TextView t=text(s,14,active?WHITE:GREEN,true);bg(t,active?GREEN:0xffe3efeb,12);
  t.setGravity(Gravity.CENTER);t.setMinHeight(dp(44));t.setOnClickListener(v->action.run());return t;
 }
 void hint(LinearLayout l,String s){l.addView(text(s,13,MUTE,false));}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 public void onCreate(Bundle b){
  super.onCreate(b);pref=getSharedPreferences("config",0);
  getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
  getWindow().getDecorView().setSystemUiVisibility(8208);
  LinearLayout root=box(false);root.setBackgroundColor(BG);root.setPadding(dp(14),dp(8),dp(14),dp(10));
  LinearLayout top=box(true);top.addView(text("轻仓",23,INK,true));flex(top,status=text("",12,MUTE,false));
  top.addView(btn("刷新",false,()->{if(tab==4)page.refresh();else scan(true);}));root.addView(top);
  fill(root,body=box(false));root.addView(nav=box(true));setContentView(root);
  Daily.schedule(this);
 }
 final Shizuku.OnRequestPermissionResultListener shResult=(code,result)->{if(code==3)runOnUiThread(()->{if(!isDestroyed())scan(false);});};
 protected void onStart(){super.onStart();Shizuku.addRequestPermissionResultListener(shResult);}
 protected void onStop(){Shizuku.removeRequestPermissionResultListener(shResult);super.onStop();}
 public void onResume(){super.onResume();if(tab==4){back=false;page.refresh();return;}if(initial||back||store!=null&&store.usage!=Store.allowed(this)){initial=back=false;scan(true);}}
 void scan(boolean record){
  if(busy)return;busy=true;status.setText("正在统计…");int period=days;
  Store.worker.execute(()->{
   Store s=new Store(this);
   try{s.scan(period,record);}
   catch(Exception e){android.util.Log.e("StorageLite","scan",e);runOnUiThread(()->{busy=false;status.setText("读取失败，请刷新");});return;}
   finally{s.close();}
   runOnUiThread(()->{busy=false;if(isDestroyed())return;store=s;selected.removeIf(p->s.items.stream().noneMatch(x->x.p.equals(p)&&!x.saved));render();});
  });
 }
 void render(){
  if(store==null)return;
  body.removeAllViews();nav.removeAllViews();
  status.setText(busy?"处理中…":String.format(Locale.CHINA,"%tR  ·  %d/%d 款",store.time,store.count,store.items.size()));
  String[] labels={"概览","应用","备份","设置","文件"};
  for(int j:new int[]{0,1,4,2,3})flex(nav,btn(labels[j],tab==j,()->{page.generation++;if(j==4)page.needsScan=true;tab=j;render();}));
  if(tab==4){page.show();return;}
  if(tab==3){settings();return;}
  if(tab!=2&&!store.usage)body.addView(btn(store.shell?"Shizuku 快照可能滞后 · 授权实时统计":"开启使用情况访问，统计应用空间",true,this::grant));
  if(tab==0){
   LinearLayout card=box(false);bg(card,GREEN,18);card.setPadding(dp(10),dp(8),dp(10),dp(10));
   card.addView(text("剩余空间   /   共 "+size(store.total),14,0xffc1f2df,false));
   card.addView(text(size(store.free),30,WHITE,true));
   ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
   bar.setProgressTintList(android.content.res.ColorStateList.valueOf(0xff99eac8));bar.setProgress((int)(100-100*store.free/store.total));card.addView(bar);
   if(store.trend.size()>1){
    View graph=new View(this){
     final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
     protected void onDraw(Canvas canvas){
      ArrayList<Long> a=store.trend;if(a.size()<2)return;
      long min=Collections.min(a),max=Collections.max(a);
      pen.setColor(0xffa4f5cf);pen.setStrokeWidth(dp(2));pen.setStrokeCap(Paint.Cap.ROUND);
      float last=0,step=(float)(getWidth()-8)/(a.size()-1);
      for(int i=0;i<a.size();i++){
       float y=4+(getHeight()-8)*(float)(max-a.get(i))/Math.max(MB,max-min);
       if(i>0)canvas.drawLine(4+(i-1)*step,last,4+i*step,y,pen);last=y;
      }
     }
    };
    card.addView(graph,new LinearLayout.LayoutParams(-1,dp(28)));
    card.addView(text("近 30 天采样 · 剩余空间 "+diff(store.free-store.trend.get(0)),12,WHITE,false));
   }
   String pred=store.forecast<0?"至少采样 3 天且空间下降后预测":"按近期净消耗，约 "+store.forecast+" 天用尽";
   card.addView(text(pred,13,WHITE,false));body.addView(card);
   String warn=store.warning();if(!warn.isEmpty())body.addView(text(warn,14,RED,true));
   body.addView(text("数据增长前十",19,INK,true));
  }
  LinearLayout controls=box(true);
  if(tab!=2){
   for(int i=0;i<4;i++){int j=i;flex(controls,btn(periods[i],days==spans[i],()->{if(!busy){days=spans[j];scan(false);}}));}
   body.addView(controls);hint(body,"按数据变化统计，含缓存，不含安装包更新");
  }
  if(tab==1){
   LinearLayout row=box(true);String[] modes={"总占用","增长量","增长率","低频"};
   for(int i=0;i<4;i++){int j=i;flex(row,btn(modes[i],sort==i,()->{sort=j;render();}));}
   body.addView(row);
   if(sort==3)hint(body,"30 天未打开或无使用记录，按占用排序");
  }
  if(tab==2){
   body.addView(btn("本机备份文件 · "+store.archives.size()+"   ›",false,()->{
    StringBuilder a=new StringBuilder("Download/StorageLite\n仅含安装包。拆分包需解压后成组安装。\n");
    for(String file:store.archives)a.append("\n").append(file).append("\n");
    new AlertDialog.Builder(this).setTitle("备份记录").setMessage(a).setNegativeButton("关闭",null).setPositiveButton("打开下载",(d,w)->launch(new Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS))).show();
   }));
   hint(body,"仅备份安装包，不含应用数据。");
   String[] mode={"全部","未备份","已备份"};
   for(int i=0;i<3;i++){int j=i;flex(controls,btn(mode[i],filter==i,()->{filter=j;render();}));}
   body.addView(controls);
  }
  ArrayList<Store.Item> list=new ArrayList<>();
  for(Store.Item x:store.items){
   if(tab==0&&(x.ignore||!x.hasBase||x.delta<=0))continue;
   if(tab==1&&sort==3&&(!store.usage||x.last>store.time-30*DAY||x.firstInstallTime>store.time-30*DAY))continue;
   if(tab==2&&(filter==1&&x.saved||filter==2&&!x.saved))continue;
   if(tab!=0&&!(x.p+" "+x.label).toLowerCase(Locale.ROOT).contains(search))continue;
   list.add(x);
  }
  list.sort((a,b)->Double.compare(score(b),score(a)));
  if(tab==0&&list.size()>10)list.subList(10,list.size()).clear();
  if(tab!=0){
   LinearLayout tools=box(true);flex(tools,btn(search.isEmpty()?"搜索应用":"搜索 · "+search,false,this::searchDialog));
   if(tab==2){
    flex(tools,btn("选未备份",false,()->{for(Store.Item x:list)if(!x.saved)selected.add(x.p);render();}));
    flex(tools,btn("清空选择",false,()->{selected.clear();render();}));
   }
   body.addView(tools);
  }
  if(list.isEmpty()){
   TextView empty=text(tab==0?(store.count==0?"授权后即可建立空间基线":"暂无可比较的增长\n采样满所选周期后显示，或选择「首次以来」"):"没有符合条件的应用",15,MUTE,false);
   empty.setGravity(Gravity.CENTER);fill(body,empty);
  }else{
   ListView lv=new ListView(this);lv.setDivider(new ColorDrawable(BG));lv.setDividerHeight(dp(4));
   lv.setAdapter(new BaseAdapter(){
    public int getCount(){return list.size();}
    public Object getItem(int i){return list.get(i);}
    public long getItemId(int i){return i;}
    public View getView(int i,View v,ViewGroup parent){
     LinearLayout line=(LinearLayout)v;
     if(line==null){
      line=box(true);bg(line,WHITE,12);line.setPadding(dp(5),dp(4),dp(5),dp(4));
      LinearLayout info=box(false);TextView name=text("",16,INK,true);name.setSingleLine();name.setEllipsize(android.text.TextUtils.TruncateAt.END);
      info.addView(name);info.addView(text("",12,MUTE,false));flex(line,info);line.addView(text("",14,GREEN,true));
     }
     Store.Item x=list.get(i);LinearLayout info=(LinearLayout)line.getChildAt(0);
     ((TextView)info.getChildAt(0)).setText((tab==0?(i+1)+"   ":"")+x.label);
     String sub=x.valid?"共 "+size(x.total())+"  ·  缓存 "+size(x.cache):x.p;
     if(tab==1&&sort==3)sub+=x.last==0?" · 无记录":" · "+(store.time-x.last)/DAY+" 天前";
     if(tab==2)sub=x.versionName+"  ·  "+(x.saved?"已备份":"未备份");
     if(tab==1&&x.budget>0)sub+=" · 预算 "+x.budget+" MiB";
     ((TextView)info.getChildAt(1)).setText(sub);
     TextView val=(TextView)line.getChildAt(1);
     val.setText(tab==2?(x.saved?"查看":selected.contains(x.p)?"已选 ✓":"选择"):!x.hasBase?"—":tab==1&&sort==2?(x.base>0?String.format(Locale.CHINA,"%+.1f%%",100.0*x.delta/x.base):"—"):diff(x.delta));
     val.setTextColor(tab!=2&&x.delta>0||x.budget>0&&x.total()>x.budget*MB?RED:GREEN);
     return line;
    }
   });
   lv.setOnItemClickListener((p,v,i,id)->{
    Store.Item x=list.get(i);
    if(tab==2&&!x.saved){if(!selected.add(x.p))selected.remove(x.p);((BaseAdapter)lv.getAdapter()).notifyDataSetChanged();backupButton.setText("备份所选 · "+selected.size());}
    else detail(x);
   });fill(body,lv);
  }
  if(tab==2)body.addView(backupButton=btn("备份所选 · "+selected.size(),true,this::backup));
 }
 TextView backupButton;
 double score(Store.Item x){
  if(tab==0||tab==1&&sort==1)return x.hasBase?x.delta:Double.NEGATIVE_INFINITY;
  if(tab==1&&sort==2)return x.hasBase&&x.base>0?(double)x.delta/x.base:Double.NEGATIVE_INFINITY;
  return x.total();
 }
 void searchDialog(){
  EditText e=new EditText(this);e.setSingleLine();e.setText(search);
  new AlertDialog.Builder(this).setTitle("应用名或包名").setView(e).setPositiveButton("搜索",(d,w)->{search=e.getText().toString().trim().toLowerCase(Locale.ROOT);render();}).setNeutralButton("清除",(d,w)->{search="";render();}).show();
 }
 void launch(Intent i){
  try{back=true;startActivity(i);}catch(Exception e){back=false;toast("请从系统设置中手动打开");}
 }
 void grant(){
  Intent i=new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS,Uri.parse("package:"+getPackageName()));
  if(i.resolveActivity(getPackageManager())==null)i.setData(null);launch(i);
 }
 void detail(Store.Item x){
  LinearLayout l=box(false);ScrollView sc=new ScrollView(this);sc.addView(l);l.setPadding(dp(14),0,dp(14),dp(8));
  hint(l,x.p+"  ·  "+x.versionName);
  if(x.valid){
   l.addView(text("本体 "+size(x.code)+"   数据 "+size(x.data)+"\n其中缓存 "+size(x.cache)+"   非缓存 "+size(net(x.data,x.cache)),15,INK,true));
   if(x.hasBase)hint(l,String.format(Locale.CHINA,"对比 %tm/%<td %<tR   本体 %s   数据 %s",x.when,diff(x.codeDelta),diff(x.delta)));
   hint(l,"首次记录数据 "+size(x.first)+"\n比首次多 "+size(Math.max(0,x.data-x.first))+"，仅作重装收益参考，实际释放量不确定。");
   Store s=new Store(this);String h=s.history(x);s.close();
   hint(l,"日期     本体  ·  数据  ·  版本号\n"+h);
  }
  hint(l,x.saved?"当前版本已备份，仅含安装包":"当前版本未备份");
  l.addView(btn("预算 · "+(x.budget==0?"未设置":x.budget+" MiB"),false,()->number("预算 MiB，0 关闭","budget."+x.p,0,0,1000000)));
  CheckBox ignore=new CheckBox(this);ignore.setText("忽略排行和应用提醒");ignore.setChecked(x.ignore);ignore.setOnCheckedChangeListener((v,b)->{x.ignore=b;pref.edit().putBoolean("ignore."+x.p,b).apply();render();});l.addView(ignore);
  if(x.saved)l.addView(btn("在下载目录查看",false,()->launch(new Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS))));
  l.addView(text("卸载会删除本地数据。请先另存聊天记录、账号和重要文件。",13,RED,false));
  new AlertDialog.Builder(this).setTitle(x.label).setView(sc).setPositiveButton("关闭",null).setNeutralButton("系统详情",(d,w)->launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+x.p)))).show();
 }
 void backup(){
  if(busy)return;
  ArrayList<Store.Item> todo=new ArrayList<>();long bytes=0;
  for(Store.Item x:store.items)if(!x.saved&&selected.contains(x.p)){
   todo.add(x);bytes+=x.apkBytes;
  }
  if(todo.isEmpty()){toast("请先选择未备份的应用");return;}
  if(!fits(Store.available(),bytes)){toast("需要 "+size(bytes)+"，另需预留 1 GiB，请减少选择");return;}
  new AlertDialog.Builder(this).setTitle("备份 "+todo.size()+" 款应用？").setMessage("约 "+size(bytes)+"，仅保存安装包到手机。请保持本页打开，已备份版本将跳过。").setNegativeButton("取消",null).setPositiveButton("备份",(d,w)->{
   busy=true;Store target=store;status.setText("正在备份…");
   Store.worker.execute(()->{
    StringBuilder errors=new StringBuilder();int ok=0;
    for(Store.Item x:todo){
     if(isDestroyed())break;
     try{Vault.backup(target,x);ok++;}catch(Exception e){errors.append(x.label+" "+e.getMessage()+"\n");}
    }
    String result="已备份 "+ok+" 款\n"+errors;
    runOnUiThread(()->{busy=false;if(isDestroyed())return;selected.clear();scan(true);new AlertDialog.Builder(this).setTitle("备份结果").setMessage(result).setPositiveButton("完成",null).show();});
   });
  }).show();
 }
 void number(String label,String key,int def,int min,int max){
  EditText e=new EditText(this);e.setInputType(2);e.setText(""+pref.getInt(key,def));
  new AlertDialog.Builder(this).setTitle(label).setView(e).setPositiveButton("保存",(d,w)->{
   try{int n=Integer.parseInt(e.getText().toString());if(n<min||n>max)throw new NumberFormatException();
    pref.edit().putInt(key,n).apply();scan(false);
   }catch(Exception ex){toast("请输入 "+min+" 至 "+max);}
  }).setNegativeButton("取消",null).show();
 }
 void settings(){
  ScrollView sc=new ScrollView(this);fill(body,sc);LinearLayout l=box(false);sc.addView(l);
  l.addView(text("统计与提醒",20,INK,true));
  l.addView(btn(store.usage?"使用情况访问已开启":"授权使用情况访问",false,this::grant));
  int h=pref.getInt("hours",24);
  l.addView(btn("自动采集 · "+(h==0?"关闭":h+" 小时"),false,()->new AlertDialog.Builder(this).setTitle("采集间隔").setItems(new String[]{"关闭","每 6 小时","每 12 小时","每天"},(d,w)->{pref.edit().putInt("hours",new int[]{0,6,12,24}[w]).apply();Daily.schedule(this);render();}).show()));
  hint(l,"系统调度可能延迟。每个应用保留每 6 小时内的最新记录及首个基线，最长约一年。");
  l.addView(btn("剩余不足 "+pref.getInt("low",15)+" GiB 提醒",false,()->number("低空间阈值 GiB","low",15,1,1024)));
  l.addView(btn("日增长达到 "+pref.getInt("fast",500)+" MiB 提醒",false,()->number("日增长 MiB","fast",500,1,1000000)));
  l.addView(btn(getSystemService(NotificationManager.class).areNotificationsEnabled()?"通知已开启":"开启通知",false,()->{
   if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},2);
   else launch(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));
  }));
  hint(l,"定时采集时检查，最多每天一次。应用详情中可设置单独预算和忽略名单。");
  l.addView(text("Shizuku 增强",19,INK,true));
  boolean running=Shizuku.pingBinder();
  l.addView(btn(!running?"未连接 · 打开 Shizuku":pref.getBoolean("sh",false)&&Shizuku.checkSelfPermission()==0?"关闭快照补充":"授权读取系统快照",false,()->{
   if(!Shizuku.pingBinder()){
    Intent i=getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");if(i!=null)launch(i);else toast("请先安装并启动 Shizuku");return;
   }
   try{
    if(Shizuku.checkSelfPermission()!=0){pref.edit().putBoolean("sh",true).apply();Shizuku.requestPermission(3);}
    else{pref.edit().putBoolean("sh",!pref.getBoolean("sh",false)).apply();scan(false);}
   }catch(Exception e){toast("请在 Shizuku 内授权");}
  }));
  hint(l,"没有使用情况权限时可查看系统缓存的空间快照。快照可能滞后，不计入历史。\n\n轻仓 1.3  ·  仅本地存储  ·  无网络权限");
 }
 public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);render();}
}
