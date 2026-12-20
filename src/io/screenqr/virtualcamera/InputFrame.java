package io.screenqr.virtualcamera;
import android.app.AndroidAppHelper;
import android.app.Application;
import android.content.ContentResolver;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import de.robv.android.xposed.XposedBridge;
import java.io.*;
import java.util.*;

final class InputFrame {
 static final Uri URI=Uri.parse("content://io.screenqr.virtualcamera.source/image");
 private static long checked=-1,revision=-1;
 private static Bitmap bitmap;
 private static boolean show;
 private static int cachedW,cachedH;
 private static byte[] y;
 private static final Set<String> sent=new HashSet<>();
 private static String proc="";
 static void setProcess(String name){proc=name;}
 private static volatile Application host;
 private static Application application(){
  if(host!=null)return host;
  try{return AndroidAppHelper.currentApplication();}catch(Throwable e){return null;}
 }
 static void ready(Application app){
  host=app;
  if(Build.VERSION.SDK_INT>=34&&Destination.valid(app.getPackageName()))try{
   app.registerReceiver(new DirectReceiver(),new android.content.IntentFilter(Transfer.ACTION),android.content.Context.RECEIVER_EXPORTED);
   android.util.Log.i("ScreenQR","0.5 receiver ready "+proc);
  }catch(Throwable e){android.util.Log.w("ScreenQR","receiver "+e.getClass().getSimpleName());}
  new Handler(Looper.getMainLooper()).post(()->{
   event("模块已进入应用进程");
  });
 }
 static synchronized void event(String message){
  if(!sent.add(message))return;
  String log="0.5 "+proc+" "+message;
  android.util.Log.i("ScreenQR",log);
  XposedBridge.log("ScreenQR "+log);
  Application app=application();
  if(app==null)return;
  String line=message+" · "+android.os.Process.myPid();
  try{
   if(Build.VERSION.SDK_INT>=34){
    android.content.Intent report=new android.content.Intent("io.screenqr.virtualcamera.DIAG");
    report.setClassName("io.screenqr.virtualcamera","io.screenqr.virtualcamera.DiagnosticReceiver");
    report.putExtra("line",line);
    android.app.BroadcastOptions opts=android.app.BroadcastOptions.makeBasic().setShareIdentityEnabled(true);
    app.sendBroadcast(report,null,opts.toBundle());
   }else app.getContentResolver().call(URI,"event",line,null);
  }catch(Throwable e){android.util.Log.w("ScreenQR","diagnostics "+e.getClass().getSimpleName());}
 }
 private static long directUntil;
 static synchronized void acceptDirect(Bitmap b,boolean preview,long expiry){
  bitmap=b;show=preview;directUntil=b==null?0:expiry;checked=-1;revision=-1;y=null;sent.clear();
  if(b!=null)event("直送已解码 "+b.getWidth()+"×"+b.getHeight());
 }
 static synchronized Bitmap get(){
  long now=SystemClock.elapsedRealtime();
  if(directUntil>now)return bitmap;
  if(directUntil!=0)acceptDirect(null,false,0);
  if(checked>=0&&now-checked<900)return bitmap;
  checked=now;
  String step="进程上下文";
  try{
   Application app=application();
   if(app==null)throw new IllegalStateException();
   ContentResolver resolver=app.getContentResolver();
   step="打开图片";
   try(android.content.res.AssetFileDescriptor fd=resolver.openAssetFileDescriptor(URI,"r")){
    if(fd==null)throw new IOException();
    Bundle info=fd.getExtras();
    long rev=info==null?0:info.getLong("rev",0);
    show=info!=null&&info.getBoolean("preview",false);
    if(bitmap!=null&&rev!=0&&revision==rev)return bitmap;
    sent.clear();revision=rev;y=null;bitmap=null;
    step="解码图片";
    bitmap=BitmapFactory.decodeFileDescriptor(fd.getFileDescriptor());
    if(bitmap==null)throw new IOException();
    event("已读取图片 "+bitmap.getWidth()+"×"+bitmap.getHeight()+(show?" · 预览开":" · 预览关"));
   }
  }catch(Exception e){
   bitmap=null;y=null;show=false;revision=-1;
   event(step+"失败 "+e.getClass().getSimpleName());
  }
  return bitmap;
 }
 static synchronized boolean preview(){return get()!=null&&show;}
 static void render(Canvas cv,Bitmap source){
  cv.drawColor(Color.WHITE);
  int w=cv.getWidth(),h=cv.getHeight();
  float scale=Math.min(w*0.92f/source.getWidth(),h*0.92f/source.getHeight());
  float a=source.getWidth()*scale,b=source.getHeight()*scale;
  cv.drawBitmap(source,null,new RectF((w-a)/2,(h-b)/2,(w+a)/2,(h+b)/2),new Paint(Paint.FILTER_BITMAP_FLAG));
 }
 static synchronized byte[] luma(int w,int h){
  Bitmap b=get();
  if(b==null||w<2||h<2||(long)w*h>12000000L)return null;
  if(y!=null&&cachedW==w&&cachedH==h)return y;
  Bitmap result=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
  render(new Canvas(result),b);
  int[] rgb=new int[w*h];result.getPixels(rgb,0,w,0,0,w,h);result.recycle();
  y=FrameLayout.luminance(rgb);cachedW=w;cachedH=h;return y;
 }
}
