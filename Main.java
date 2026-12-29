package local.storagelite;
import android.app.*;
import java.io.File;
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
 protected void onDestroy(){page.generation++;pictures.shutdownNow();super.onDestroy();}
 LinearLayout body,nav;TextView status,title,action;boolean descending=true;int returnTab;
 Store store;SharedPreferences pref;
 int tab,days=1,sort=1,filter=0;
 boolean busy,back,initial=true;
 String search="";
 Set<String> selected=new HashSet<>();
 String[] periods={"今日","近7天","近30天","累计"};
 int[] spans=WINDOWS;
 final String[] modes={"总占用","增长量","增长率","低频应用"};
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
  super.onCreate(b);pref=getSharedPreferences("config",0);days=pref.getInt("window",1);
  getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
  getWindow().getDecorView().setSystemUiVisibility(8208);
  LinearLayout root=box(false);root.setBackgroundColor(BG);root.setPadding(dp(14),dp(8),dp(14),dp(10));
  LinearLayout top=box(true);top.addView(title=text("轻仓",20,INK,true));flex(top,status=text("",12,MUTE,false));
  top.addView(action=btn("备份",false,()->go(tab==2?1:2)));
  action.setVisibility(View.GONE);
  top.addView(btn("刷新",false,()->{if(tab==4)page.refresh();else{page.needsScan=true;scan(true);}}));top.addView(btn("设置",false,()->{if(store!=null){if(tab!=3){returnTab=tab;go(3);}else go(returnTab);}}));root.addView(top);
  fill(root,body=box(false));root.addView(nav=box(true));setContentView(root);
  Daily.schedule(this);
 }
 final Shizuku.OnRequestPermissionResultListener shResult=(code,result)->{if(code==3)runOnUiThread(()->{if(!isDestroyed())scan(false);});};
 protected void onStart(){super.onStart();Shizuku.addRequestPermissionResultListener(shResult);}
 protected void onStop(){Shizuku.removeRequestPermissionResultListener(shResult);super.onStop();}
 public void onResume(){super.onResume();Daily.schedule(this);if(tab==4){back=false;page.refresh();return;}if(tab==0)page.needsScan=true;if(initial||back||tab==0||tab==1||store!=null&&store.usage!=Store.allowed(this)){initial=back=false;scan(true);}}
 void scan(boolean record){
  if(busy)return;busy=true;status.setText("正在统计…");int period=days;
  Store.worker.execute(()->{
   Store s=new Store(this);
   try{s.scan(period,record);}
   catch(Exception e){android.util.Log.e("StorageLite","scan",e);runOnUiThread(()->{busy=false;status.setText("读取失败，请刷新");});return;}
   finally{s.close();}
   runOnUiThread(()->{busy=false;if(isDestroyed())return;s.selectPeriod(days);store=s;selected.removeIf(p->s.items.stream().noneMatch(x->x.p.equals(p)&&!x.saved));render();});
  });
 }
 void render(){
  if(store==null)return;
  body.removeAllViews();nav.removeAllViews();
  status.setText(busy?"处理中…":String.format(Locale.CHINA,"%tT 更新",store.time));
  page.generation++;
  action.setVisibility(tab==1||tab==2?View.VISIBLE:View.GONE);action.setText(tab==2?"返回":"备份");
  String[] labels={"概览","应用","备份","设置","文件"};
  title.setText(tab==0?"轻仓":labels[tab]);
  for(int j:new int[]{0,1,4})flex(nav,btn(labels[j],tab==j||tab==2&&j==1,()->go(j)));
  if(tab==4){page.show();return;}
  if(tab==3){settings();return;}
  if(tab!=2&&!store.usage)body.addView(btn(store.shell?"Shizuku 快照可能滞后 · 授权实时统计":"开启使用情况访问，统计应用空间",true,this::grant));
  if(tab==0){overview();return;}
  LinearLayout controls=box(true);
  if(tab==1)range(body);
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
  list.sort((a,b)->{
   double left=score(a),right=score(b);
   if(tab==2||descending||Double.isInfinite(left)||Double.isInfinite(right))return Double.compare(right,left);
   return Double.compare(left,right);
  });
  if(tab==0&&list.size()>10)list.subList(10,list.size()).clear();
  if(tab!=0){
   LinearLayout tools=box(true);flex(tools,btn(search.isEmpty()?"搜索应用":"搜索 · "+search,false,this::searchDialog));
   if(tab==1)flex(tools,btn("排序 · "+modes[sort]+" ▾",false,()->new AlertDialog.Builder(this).setTitle("应用排序").setSingleChoiceItems(modes,sort,(d,w)->{sort=w;descending=true;d.dismiss();render();}).show()));
   if(tab==2){
    flex(tools,btn("选未备份",false,()->{for(Store.Item x:list)if(!x.saved)selected.add(x.p);render();}));
    flex(tools,btn("清空选择",false,()->{selected.clear();render();}));
   }
   body.addView(tools);
  }
  if(tab==1){
   LinearLayout heads=box(true);flex(heads,text("应用 · "+list.size(),13,MUTE,true));
   for(int n:new int[]{0,1}){
    TextView h=text(modes[n]+(sort==n?(descending?" ↓":" ↑"):" ⇅"),13,sort==n?GREEN:MUTE,true);
    h.setWidth(dp(94));h.setGravity(Gravity.END);h.setOnClickListener(v->{descending=sort!=n||!descending;sort=n;render();});heads.addView(h);
   }
   body.addView(heads);
  }
  if(list.isEmpty()){
   TextView empty=text(tab==0?(store.count==0?"授权后即可建立空间基线":store.shell?"快照仅显示当前占用，请授权使用情况访问":store.compared==0?"已记录首次占用，下次刷新即可比较":"所选时段内暂无应用数据增长"):"没有符合条件的应用",15,MUTE,false);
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
      info.addView(name);info.addView(text("",12,MUTE,false));flex(line,info);
      for(int k=0;k<2;k++){
       TextView col=text("",13,k==0?MUTE:GREEN,k==1);col.setWidth(dp(91));col.setGravity(Gravity.END);col.setPadding(0,dp(5),dp(4),dp(5));line.addView(col);
      }
     }
     Store.Item x=list.get(i);LinearLayout info=(LinearLayout)line.getChildAt(0);
     ((TextView)info.getChildAt(0)).setText((tab==0?(i+1)+"   ":"")+x.label);
     if(tab==1)icon((TextView)info.getChildAt(0),x.p,false);
     String sub=tab==2?x.versionName+" · "+(x.saved?"已备份":"未备份"):!x.valid?"未读取":!x.hasBase?"暂无对比":String.format(Locale.CHINA,"自 %tm/%<td %<tR",x.when);
     if(tab==1&&sort==3)sub=x.last==0?"无记录":(store.time-x.last)/DAY+" 天前";
     ((TextView)info.getChildAt(1)).setText(sub);
     TextView total=(TextView)line.getChildAt(1);total.setVisibility(tab==2?View.GONE:View.VISIBLE);total.setText(x.valid?size(x.total()):"—");
     TextView val=(TextView)line.getChildAt(2);
     val.setText(tab==2?(x.saved?"查看":selected.contains(x.p)?"已选 ✓":"选择"):!x.hasBase?"—":sort==2?(x.base>0?String.format(Locale.CHINA,"%+.1f%%",100.0*x.delta/x.base):"—"):diff(x.delta));
     val.setTextColor(tab==2?GREEN:x.delta>0?RED:x.delta<0?GREEN:MUTE);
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
 final android.util.LruCache<String,Bitmap> icons=new android.util.LruCache<>(48);
 final java.util.concurrent.ThreadPoolExecutor pictures=new java.util.concurrent.ThreadPoolExecutor(0,1,8,java.util.concurrent.TimeUnit.SECONDS,new java.util.concurrent.ArrayBlockingQueue<>(24),new java.util.concurrent.ThreadPoolExecutor.DiscardOldestPolicy());
 void icon(TextView v,String key,boolean image){
  v.setTag(key);v.setCompoundDrawablePadding(dp(7));
  Bitmap cached=icons.get(key);
  v.setCompoundDrawablesWithIntrinsicBounds(cached==null?null:new BitmapDrawable(getResources(),cached),null,null,null);
  if(cached!=null||key.isEmpty())return;
  pictures.execute(()->{
   try{
    Bitmap b;
    if(image){
     File f=new File(Environment.getExternalStorageDirectory(),key.substring(key.indexOf('/')+1));
     b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(f),(decoder,info,src)->{
      int w=info.getSize().getWidth(),h=info.getSize().getHeight();
      decoder.setTargetSize(Math.max(1,w*72/Math.max(w,h)),Math.max(1,h*72/Math.max(w,h)));
     });
    }else{
     Drawable d=getPackageManager().getApplicationIcon(key);
     b=Bitmap.createBitmap(72,72,Bitmap.Config.ARGB_8888);d.setBounds(0,0,72,72);d.draw(new Canvas(b));
    }
    b.setDensity(getResources().getDisplayMetrics().densityDpi);
    icons.put(key,b);
    runOnUiThread(()->{if(!isDestroyed()&&key.equals(v.getTag()))v.setCompoundDrawablesWithIntrinsicBounds(new BitmapDrawable(getResources(),b),null,null,null);});
   }catch(Exception ignored){}
  });
 }
 void go(int j){
  page.generation++;if(j==4)page.needsScan=true;
  if(tab!=j)search="";
  tab=j;render();
  if(j<2&&System.currentTimeMillis()-store.time>30000)scan(true);
 }
 public void onBackPressed(){if(tab==2)go(1);else if(tab!=0)go(0);else super.onBackPressed();}
 void range(LinearLayout l){
  LinearLayout row=box(true);
  for(int i=0;i<4;i++){
   int j=i;
   TextView choice=btn(periods[i],days==spans[i],()->{
    days=spans[j];pref.edit().putInt("window",days).apply();
    store.selectPeriod(days);render();
    if(tab<2&&System.currentTimeMillis()-store.time>30000)scan(true);
   });
   choice.setPadding(0,0,0,0);flex(row,choice);
  }
  l.addView(row);
 }
 void heading(LinearLayout l,String title,Runnable open){
  LinearLayout row=box(true);flex(row,text(title,17,INK,true));
  row.addView(text("全部  ›",14,GREEN,true));row.setOnClickListener(v->open.run());l.addView(row);
 }
 void overview(){
  ScrollView sc=new ScrollView(this);fill(body,sc);LinearLayout l=box(false);sc.addView(l);
  LinearLayout card=box(false);bg(card,GREEN,16);card.setPadding(dp(10),dp(5),dp(10),dp(9));
  int used=percent(store.free,store.total);
  LinearLayout headline=box(true);
  flex(headline,text("可用 "+size(store.free),18,WHITE,true));
  headline.addView(text("已用 "+used+"%",17,WHITE,true));card.addView(headline);
  ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
  bar.setProgressTintList(android.content.res.ColorStateList.valueOf(0xff99eac8));
  bar.setProgress(used);card.addView(bar);
  card.addView(text("已用 "+size(store.total-store.free)+"   /   共 "+size(store.total),12,0xffd7f6ea,false));
  card.setOnClickListener(v->trendDialog());l.addView(card);
  l.addView(trendCard(false));
  range(l);
  LinearLayout metrics=box(true);bg(metrics,WHITE,10);l.addView(metrics);
  flex(metrics,text("应用增长\n"+(store.compared==0?"—":size(store.growth)),13,RED,true));
  TextView number=text("新增文件\n…",13,GREEN,true);flex(metrics,number);
  flex(metrics,text("可用变化\n"+(store.spaceFrom==0?"—":diff(store.freeChange)),13,INK,true));
  String warn=store.warning();if(!warn.isEmpty())l.addView(text(warn,13,RED,true));
  heading(l,"应用增长前十",()->{sort=1;descending=true;go(1);});
  ArrayList<Store.Item> items=new ArrayList<>();
  for(Store.Item x:store.items)if(x.hasBase&&!x.ignore&&x.delta>0)items.add(x);
  items.sort((a,b)->Long.compare(b.delta,a.delta));
  if(items.isEmpty())hint(l,store.compared==0?"暂无对比采样，刷新后再看":"所选时段暂无增长");
  LinearLayout extra=box(false);
  for(int i=0;i<Math.min(10,items.size());i++){
   Store.Item x=items.get(i);
   LinearLayout r=box(true);bg(r,WHITE,8);
   TextView name=text(x.label,14,INK,true);name.setSingleLine();name.setEllipsize(android.text.TextUtils.TruncateAt.END);
   icon(name,x.p,false);flex(r,name);
   r.addView(text(size(x.total()),12,MUTE,false));r.addView(text(diff(x.delta),13,RED,true));
   r.setOnClickListener(v->detail(x));(i<3?l:extra).addView(r);
  }
  if(items.size()>3){
   TextView more=text("展开其余 "+extra.getChildCount()+" 款  ﹀",13,GREEN,true);
   extra.setVisibility(View.GONE);l.addView(extra);l.addView(more);
   more.setOnClickListener(v->{boolean hidden=extra.getVisibility()!=View.VISIBLE;extra.setVisibility(hidden?View.VISIBLE:View.GONE);more.setText(hidden?"收起  ︿":"展开其余 "+extra.getChildCount()+" 款  ﹀");});
  }
  heading(l,"最近新增文件",()->{page.onlyNew=true;page.wechat=false;page.query="";page.type=0;page.largest=false;go(4);});
  LinearLayout previews=box(false);l.addView(previews);
  page.preview(previews,number);
  TextView state=text((store.usage&&store.count>0?"已读 "+store.count+" 款":store.shell?"系统缓存快照":"统计未就绪")+" · "+Daily.state(this)+"  ›",12,MUTE,false);
  state.setOnClickListener(v->diagnose());l.addView(state);
 }
 String clock(String key){
  long t=pref.getLong(key,0);return t==0?"暂无":String.format(Locale.CHINA,"%tm/%<td %<tT",t);
 }
 void diagnose(){
  boolean bridge=Shizuku.pingBinder();
  String msg="使用情况权限   "+(Store.allowed(this)?"已授权":"未授权")+
    "\nShizuku 接口   "+(bridge?"已连接":"未连接")+
    "\n数据源   "+(store.usage?"Android 系统统计":store.shell?"系统缓存快照":"不可用")+
    "\n成功读取   "+store.count+" / "+store.items.size()+
    "\n最近成功   "+clock("lastGood")+"\n定时采集   "+clock("lastBg")+" "+pref.getString("bgResult","")+
    "\n任务状态   "+Daily.state(this)+"\n后台自检   "+clock("probeTime")+" "+pref.getString("probeResult","")+
    "\n\n自检约一分钟后在后台运行一次，结果单独记录。系统可能推迟执行。";
  new AlertDialog.Builder(this).setTitle("统计诊断").setMessage(msg).setPositiveButton("立即采集",(d,w)->scan(true))
   .setNegativeButton("后台自检",(d,w)->toast(Daily.probe(this)?"已安排自检，可返回桌面":"调度失败"))
   .setNeutralButton("对比快照",(d,w)->compareSnapshot()).show();
 }
 void compareSnapshot(){
  if(!Shizuku.pingBinder()||Shizuku.checkSelfPermission()!=0){toast("请先在设置中连接并授权 Shizuku");return;}
  if(!store.usage){toast("请先开启使用情况访问");return;}
  Store source=store;
  Store.worker.execute(()->{
   try{
    Map<String,long[]> map=source.snapshot();StringBuilder b=new StringBuilder("应用数据 · 系统统计 / 快照\n快照可能滞后，不写入历史。\n");
    for(Store.Item x:source.items)if(x.valid&&map.containsKey(x.p))b.append("\n"+x.label+"  "+size(x.data)+" / "+size(map.get(x.p)[1]));
    runOnUiThread(()->{if(!isDestroyed())new AlertDialog.Builder(this).setTitle("数据对比").setMessage(b).setPositiveButton("关闭",null).show();});
   }catch(Exception e){runOnUiThread(()->toast("当前服务未提供快照")); }
  });
 }


 LinearLayout trendCard(boolean expanded){
  LinearLayout l=box(false);bg(l,WHITE,12);l.setPadding(dp(3),0,dp(3),0);
  if(!expanded)l.setOnClickListener(v->trendDialog());
  ArrayList<Long> a=store.trend,t=store.trendTimes;int last=a.size()-1;
  LinearLayout title=box(true);flex(title,text("近30天已用空间",14,INK,true));
  if(last>0){
   long delta=a.get(last)-a.get(0);
   title.addView(text(diff(delta),14,delta>0?RED:GREEN,true));
  }
  l.addView(title);
  if(last<1){hint(l,"已记录首次采样，下次采样后显示曲线");return l;}
  long min=Collections.min(a),max=Collections.max(a);
  View chart=new View(this){
   final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
   final Path line=new Path(),area=new Path();
   float endY;
   protected void onSizeChanged(int w,int h,int oldW,int oldH){
    line.reset();int pad=dp(5);
    for(int i=0;i<a.size();i++){
     float x=pad+(w-pad*2)*fraction(t.get(i),t.get(0),t.get(last));
     endY=pad+(h-pad*2)*(1-fraction(a.get(i),min,max));
     if(i==0)line.moveTo(x,endY);else line.lineTo(x,endY);
    }
    area.set(line);area.lineTo(w-pad,h);area.lineTo(pad,h);area.close();
   }
   protected void onDraw(Canvas canvas){
    pen.setStyle(Paint.Style.FILL);pen.setColor(0xffe3f5ef);canvas.drawPath(area,pen);
    pen.setStyle(Paint.Style.STROKE);pen.setColor(GREEN);pen.setStrokeWidth(dp(1)+1);pen.setStrokeJoin(Paint.Join.ROUND);canvas.drawPath(line,pen);
    pen.setStyle(Paint.Style.FILL);canvas.drawCircle(getWidth()-dp(5),endY,dp(3),pen);
   }
  };
  chart.setContentDescription("最低 "+size(min)+"，最高 "+size(max));
  l.addView(chart,new LinearLayout.LayoutParams(-1,dp(expanded?120:48)));
  LinearLayout dates=box(true);
  flex(dates,text(String.format(Locale.CHINA,"%tm/%<td %<tR",t.get(0)),12,MUTE,false));
  dates.addView(text(String.format(Locale.CHINA,"%tm/%<td %<tR",t.get(last)),12,MUTE,false));l.addView(dates);
  if(expanded)hint(l,"最低 "+size(min)+"   最高 "+size(max)+"   ·   "+a.size()+" 次采样");
  return l;
 }
 void trendDialog(){
  LinearLayout l=trendCard(true);
  hint(l,store.forecast<0?"采样至少 3 天且可用空间下降后显示预测":"按近期净消耗，约 "+store.forecast+" 天用尽");
  new AlertDialog.Builder(this).setTitle("存储详情").setView(l).setPositiveButton("关闭",null).show();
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
   if(x.hasBase)hint(l,String.format(Locale.CHINA,"对比 %tm/%<td %<tT   本体 %s   数据 %s",x.when,diff(x.codeDelta),diff(x.delta)));
   hint(l,"首次记录数据 "+size(x.first)+"\n比首次多 "+size(Math.max(0,x.data-x.first))+"，仅作重装收益参考，实际释放量不确定。");
   Store s=new Store(this);String h=s.history(x);s.close();
   hint(l,"日期     本体  ·  数据  ·  版本号\n"+h);
  }
  hint(l,x.saved?"当前版本已备份，仅含安装包":"当前版本未备份");
  l.addView(btn("预算 · "+(x.budget==0?"未设置":x.budget+" MiB"),false,()->number("预算 MiB，0 关闭","budget."+x.p,0,0,1000000)));
  CheckBox ignore=new CheckBox(this);ignore.setText("忽略排行和应用提醒");ignore.setChecked(x.ignore);ignore.setOnCheckedChangeListener((v,b)->{x.ignore=b;pref.edit().putBoolean("ignore."+x.p,b).apply();render();});l.addView(ignore);
  if(!x.saved)l.addView(btn("备份 APK",false,()->{selected.clear();selected.add(x.p);backup();}));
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
  l.addView(btn("统计诊断",true,this::diagnose));
  int h=pref.getInt("hours",1);
  l.addView(btn("自动采集 · "+(h==0?"关闭":h+" 小时"),false,()->new AlertDialog.Builder(this).setTitle("采集间隔").setItems(new String[]{"关闭","每小时","每 6 小时","每 12 小时","每天"},(d,w)->{pref.edit().putInt("hours",new int[]{0,1,6,12,24}[w]).apply();Daily.schedule(this);render();}).show()));
  hint(l,"系统调度可能延迟。每小时保留首条和最新采样，最长约一年。");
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
    Intent i=getPackageManager().getLaunchIntentForPackage("af.shizuku.plus.api");if(i==null)i=getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");if(i!=null)launch(i);else toast("请先安装并启动 Shizuku");return;
   }
   try{
    if(Shizuku.checkSelfPermission()!=0){pref.edit().putBoolean("sh",true).apply();Shizuku.requestPermission(3);}
    else{pref.edit().putBoolean("sh",!pref.getBoolean("sh",false)).apply();scan(false);}
   }catch(Exception e){toast("请在 Shizuku 内授权");}
  }));
  hint(l,"没有使用情况权限时可查看系统缓存的空间快照。快照可能滞后，不计入历史。\n\n轻仓 1.6  ·  仅本地存储  ·  无网络权限");
 }
 public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);render();}
}
