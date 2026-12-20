package io.screenqr.virtualcamera;
import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.io.*;
import java.util.concurrent.*;

public final class MainActivity extends Activity{
 private static final int PICK=1;
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private android.content.SharedPreferences prefs;
 private TextView access,events,direct; private int attempt; private ImageView preview; private TextView status; private Switch enabled; private EditText packages; private Button freeze;
 private final int green=0xff19675e,ink=0xff17342e,muted=0xff526660,bg=0xfff0f5f1;
 private int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 private TextView text(String s,int size,int color){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);return v;}
 private GradientDrawable box(int color,int rad){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(rad));return d;}
 private void add(LinearLayout p,View v,int gap){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(gap);p.addView(v,lp);}
 private Button button(String label,Runnable action){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextColor(-1);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(green));b.setOnClickListener(v->action.run());return b;}
 @Override public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences(SourceProvider.PREF,0);
  String old=prefs.getString("packages","").trim();
  if(!Destination.valid(old))prefs.edit().putBoolean("enabled",false).putString("packages","").apply();
  getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(bg);
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(22),dp(20),dp(22),dp(30));scroll.addView(root);setContentView(scroll);
  TextView title=text("屏幕二维码相机",28,ink);title.setTypeface(null,1);add(root,title,0);
  add(root,text("LSPosed  ·  0.5.0  ·  相机诊断",14,muted),5);
  LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(16),dp(12),dp(16),dp(16));card.setBackground(box(-1,16));add(root,card,20);
  enabled=new Switch(this);enabled.setText("启用图像替换");enabled.setTextColor(ink);enabled.setTextSize(17);enabled.setChecked(prefs.getBoolean("enabled",false));add(card,enabled,0);
  enabled.setOnCheckedChangeListener((v,on)->{if(on&&(!source().exists()||currentTarget()==null)){enabled.setChecked(false);toast("请先选择图片和填写应用包名");return;}prefs.edit().putBoolean("enabled",on).apply();sync(true);});
  add(card,button("选择已安装应用",()->AppChooser.open(this,worker,packages)),10);
  packages=new EditText(this);packages.setSingleLine(true);packages.setTextSize(14);
  packages.setHint("也可手动输入一个应用包名");packages.setText(prefs.getString("packages",""));add(card,packages,3);
  packages.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){
    if(enabled.isChecked())enabled.setChecked(false);
    prefs.edit().putString("packages",s.toString().trim()).remove("events").remove("rootLog").apply();
    access.setText("已更换应用，请确认 LSPosed 作用域并重新启用");
    showEvents();
   }
   public void afterTextChanged(Editable e){}
  });
  add(card,button("打开目标应用",()->{
   String target=currentTarget();if(target==null)return;
   try{Intent launch=getPackageManager().getLaunchIntentForPackage(target);
    if(launch==null){toast("该应用没有可用的启动入口");return;}startActivity(launch);}
   catch(Exception e){toast("无法启动目标应用");}
  }),4);
  Switch surface=new Switch(this);surface.setText("替换预览画面（实验）");surface.setTextSize(15);surface.setTextColor(ink);
  surface.setChecked(prefs.getBoolean("preview",false));add(card,surface,12);
  surface.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("preview",on).apply();sync(true);toast("请退出并重新进入扫码界面");});
  add(card,text("请在 LSPosed 中勾选目标应用。测试期间，该应用的其他相机功能也可能受影响，使用完请关闭替换。",12,muted),8);
  access=text("",13,green);add(card,access,10);
  add(card,button("直送当前图片到 目标应用",this::deliver),10);
  direct=text("先打开目标应用并切回这里。收到回执后，2 分钟内进入扫一扫。",13,green);add(card,direct,4);
  int diagStart=root.getChildCount();
  add(root,text("最近的相机诊断",18,ink),16);
  events=text("",13,ink);events.setTextIsSelectable(true);events.setBackground(box(-1,12));events.setPadding(dp(12),dp(10),dp(12),dp(10));add(root,events,6);
  add(root,button("用 Root 读取本模块日志",()->readModuleLog()),8);
  add(root,text("只读取 ScreenQR 标签，最多显示 30 条目标应用相关记录。不会读取聊天记录。",12,muted),4);
  TextView clearLog=text("清空面板记录",14,green);clearLog.setPadding(0,dp(10),0,dp(10));
  clearLog.setOnClickListener(v->{prefs.edit().remove("events").remove("rootLog").apply();sync(false);});add(root,clearLog,3);
  int diagEnd=root.getChildCount();
  add(root,button("载入网址测试码",()->testCode()),12);
  add(root,text("测试码内容为 https://www.qq.com/，载入后会覆盖当前图片。",13,muted),4);
  add(root,text("当前图像",19,ink),22);
  preview=new ImageView(this);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);preview.setBackground(box(-1,12));LinearLayout.LayoutParams image=new LinearLayout.LayoutParams(-1,dp(220));image.topMargin=dp(9);root.addView(preview,image);
  status=text("",13,muted);add(root,status,8);
  add(root,button("选择本地图片",()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK);}),14);
  freeze=button("5 秒后冻结屏幕",()->capture());add(root,freeze,3);
  add(root,text("点击冻结后，授权 Root（首次），再切换到二维码页面。截图保存在应用私有目录。请勿使用受保护或涉及身份核验的界面。",12,muted),10);
  Button clear=button("清除当前图像",()->{enabled.setChecked(false);source().delete();refresh();});clear.setTextColor(ink);clear.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xffdce8e2));add(root,clear,12);
  for(int i=diagStart;i<diagEnd;i++){View v=root.getChildAt(diagStart);root.removeView(v);root.addView(v);}
  prefs.registerOnSharedPreferenceChangeListener(change);refresh();
 }
 private String currentTarget(){
  String pkg=prefs.getString("packages","").trim();
  if(Destination.valid(pkg))try{
   if(getPackageManager().getApplicationInfo(pkg,0).enabled)return pkg;
  }catch(Exception ignored){}
  toast("请选择已安装且已启用的目标应用");return null;
 }
 private void deliver(){
  final String target=currentTarget();if(target==null)return;
  if(Build.VERSION.SDK_INT<34){toast("直送需要 Android 14 或更高版本");return;}

  if(!enabled.isChecked()||!source().isFile()){
   toast("请先选择图片并启用替换");return;
  }
  int ticket=++attempt;
  long revision=prefs.getLong("revision",1);
  direct.setText("正在准备图片…");
  worker.execute(()->{
   try{
    byte[] bytes=Transfer.encode(source());
    runOnUiThread(()->{
     if(ticket!=attempt||isDestroyed()||!enabled.isChecked()||revision!=prefs.getLong("revision",1))return;
     final boolean[] got={false};
     ResultReceiver ack=new ResultReceiver(new Handler(Looper.getMainLooper())){
      @Override protected void onReceiveResult(int code,Bundle data){
       if(ticket!=attempt||isDestroyed())return;
       if(code==1){got[0]=true;direct.setText(target+" · 进程 "+data.getInt("pid")+" 已解码 · 2 分钟内有效");}
       else if(!got[0])direct.setText("目标进程收到数据，但图片解码失败");
      }
     };
     try{
      direct.setText("等待目标应用进程确认…");
      Transfer.send(this,target,bytes,prefs.getBoolean("preview",false),ack);
      prefs.edit().putString("lastRecipient",target).apply();
      direct.postDelayed(()->{if(ticket==attempt&&!got[0]&&direct.getText().toString().startsWith("等待"))direct.setText("未收到回执。请确认已重启 目标应用，再从最近任务切回这里重试。");},6000);
      direct.postDelayed(()->{if(ticket==attempt&&got[0])direct.setText("直送已到期，请重新发送");},120000);
     }catch(Exception e){direct.setText("发送失败 "+e.getClass().getSimpleName());}
    });
   }catch(Exception e){runOnUiThread(()->{if(ticket==attempt)direct.setText("图片过大或无法解码，请裁剪二维码再试");});}
  });
 }
 private void cancelDelivery(){
  attempt++;
  if(direct!=null)direct.setText("如需直送，请重新发送当前图片。");
  String previous=prefs.getString("lastRecipient",prefs.getString("packages",""));
  if(Build.VERSION.SDK_INT>=34&&Destination.valid(previous))try{Transfer.send(this,previous,null,false,null);}catch(Exception ignored){}
  prefs.edit().remove("lastRecipient").apply();
 }
 private void sync(boolean reset){
  if(reset)cancelDelivery();
  access.setText(SourceProvider.updateAccess(this,reset));
  showEvents();
 }
 private void showEvents(){
  String history=prefs.getString("events","").trim();
  String log=prefs.getString("rootLog","").trim();
  if(history.isEmpty())history="暂无应用回报。启用替换后请强制停止目标应用再打开，然后返回这里。";
  events.setText(log.isEmpty()?history:history+"\n\n最近一次手动读取\n"+log);
 }
 private final SharedPreferences.OnSharedPreferenceChangeListener change=(p,key)->{
  if("events".equals(key)||"rootLog".equals(key))showEvents();
 };
 private void readModuleLog(){
  final String target=currentTarget();if(target==null)return;
  toast("正在读取 ScreenQR 日志");
  worker.execute(()->{
   File temp=null;
   String result;
   try{
    temp=File.createTempFile("screenqr-",".log",getCacheDir());
    java.lang.Process proc=new ProcessBuilder("su","-c","logcat -d -v time -s ScreenQR:I '*:S' | tail -n 500")
      .redirectOutput(temp).redirectErrorStream(true).start();
    if(!proc.waitFor(25,TimeUnit.SECONDS)){proc.destroy();throw new IOException("超时");}
    if(proc.exitValue()!=0)throw new IOException("未取得 Root 权限");
    StringBuilder out=new StringBuilder();
    try(BufferedReader reader=new BufferedReader(new InputStreamReader(new FileInputStream(temp),"UTF-8"))){
     String line;
     int lines=0;while((line=reader.readLine())!=null){
      if(line.contains("ScreenQR")&&Destination.matchesProcess(target,line)&&lines++<30)
       out.insert(0,line.substring(0,Math.min(220,line.length()))+"\n");
     }
    }
    result=out.length()==0?"找不到目标应用的 ScreenQR 日志。请核对 LSPosed 作用域、版本和目标应用是否已重启。":out.toString();
   }catch(Exception e){result="无法读取日志，请检查 KernelSU 授权。";}
   finally{if(temp!=null)temp.delete();}
   if(target.equals(prefs.getString("packages","")))prefs.edit().putString("rootLog",result).apply();
  });
 }
 private void testCode(){
  worker.execute(()->{
   File t=new File(getCacheDir(),"test.tmp");
   try{copy(getAssets().open("url.png"),t);normalize(t);runOnUiThread(()->{refresh();toast("测试码已载入");});}
   catch(Exception e){runOnUiThread(()->toast("测试码读取失败"));}
   finally{t.delete();}
  });
 }
 private File source(){return new File(getFilesDir(),SourceProvider.FILE);}
 private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 private void refresh(){sync(false);if(source().exists()){preview.setImageURI(null);preview.setImageURI(Uri.fromFile(source()));status.setText("已就绪 · "+(source().length()/1024)+" KB");}else{preview.setImageDrawable(null);status.setText("尚未选择图像");}}
 private void copy(InputStream in,File out)throws IOException{try(InputStream input=in;OutputStream o=new FileOutputStream(out)){byte[] buf=new byte[16384];int n;long total=0;while((n=input.read(buf))!=-1){total+=n;if(total>32L*1024*1024)throw new IOException("图像文件过大");o.write(buf,0,n);}}}
 private void normalize(File temp)throws Exception{BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;BitmapFactory.decodeFile(temp.getPath(),opt);if(opt.outWidth<1||opt.outHeight<1)throw new IOException("无法读取图像");
  opt.inJustDecodeBounds=false;opt.inSampleSize=1;while(Math.max(opt.outWidth,opt.outHeight)/opt.inSampleSize>2200)opt.inSampleSize*=2;
  Bitmap bm=BitmapFactory.decodeFile(temp.getPath(),opt);if(bm==null)throw new IOException("图像解码失败");
  File next=new File(getFilesDir(),"pending.png");try(FileOutputStream o=new FileOutputStream(next)){if(!bm.compress(Bitmap.CompressFormat.PNG,100,o))throw new IOException("保存失败");}finally{bm.recycle();}
  if(!next.renameTo(source()))throw new IOException("保存失败");prefs.edit().putLong("revision",System.currentTimeMillis()).apply();runOnUiThread(this::cancelDelivery);
 }
 @Override public void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==PICK&&result==RESULT_OK&&data!=null){Uri uri=data.getData();worker.execute(()->{File t=new File(getCacheDir(),"import.tmp");try{copy(getContentResolver().openInputStream(uri),t);normalize(t);runOnUiThread(()->{refresh();toast("图片已保存");});}catch(Exception e){runOnUiThread(()->toast("导入失败："+e.getMessage()));}finally{t.delete();}});}}
 private void capture(){freeze.setEnabled(false);worker.execute(()->{File t=new File(getCacheDir(),"capture.tmp");try{
  java.lang.Process check=new ProcessBuilder("su","-c","true").redirectErrorStream(true).start();if(!check.waitFor(30,TimeUnit.SECONDS)){check.destroy();throw new IOException("Root授权超时");}if(check.exitValue()!=0)throw new IOException("Root未授权");
  runOnUiThread(()->toast("请切换到二维码页面，5秒后截取"));Thread.sleep(5000);
  java.lang.Process proc=new ProcessBuilder("su","-c","screencap -p").start();copy(proc.getInputStream(),t);if(!proc.waitFor(15,TimeUnit.SECONDS)){proc.destroy();throw new IOException("截屏超时");}if(proc.exitValue()!=0)throw new IOException("截屏失败");normalize(t);
  runOnUiThread(()->{refresh();toast("冻结图像已保存");});
 }catch(Exception e){runOnUiThread(()->toast("冻结失败："+e.getMessage()));}finally{t.delete();runOnUiThread(()->freeze.setEnabled(true));}});}
 @Override protected void onDestroy(){prefs.unregisterOnSharedPreferenceChangeListener(change);worker.shutdown();super.onDestroy();}
 @Override protected void onResume(){super.onResume();if(preview!=null)refresh();}
}
