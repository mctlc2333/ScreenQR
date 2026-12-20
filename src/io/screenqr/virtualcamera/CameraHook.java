package io.screenqr.virtualcamera;
import android.graphics.*;
import android.hardware.Camera;
import android.hardware.camera2.CameraManager;
import android.media.Image;
import android.media.ImageReader;
import java.nio.ByteBuffer;
import java.util.*;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

@SuppressWarnings("deprecation")
public final class CameraHook implements IXposedHookLoadPackage {
 private static final Map<Image.Plane,ByteBuffer> views=Collections.synchronizedMap(new WeakHashMap<>());
 private static final Set<Class<?>> planeHooks=new HashSet<>();
 private static final Map<Image,Boolean> seen=Collections.synchronizedMap(new WeakHashMap<>());
 private static final Map<String,ByteBuffer> planes=new HashMap<>();
 private static byte[] previous;
 private static boolean installed;
 @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p){
  if(p.packageName.equals("io.screenqr.virtualcamera")||p.packageName.equals("android")||p.packageName.equals("com.android.systemui")||installed)return;
  installed=true;
  String loaded="0.5 loaded "+p.processName;
  android.util.Log.i("ScreenQR",loaded);
  XposedBridge.log("ScreenQR "+loaded);
  InputFrame.setProcess(p.processName);
  try{
   XposedHelpers.findAndHookMethod(android.app.Application.class,"attach",android.content.Context.class,new XC_MethodHook(){
    @Override protected void afterHookedMethod(MethodHookParam h){
     if(!h.hasThrowable())InputFrame.ready((android.app.Application)h.thisObject);
    }
   });
  }catch(Throwable t){android.util.Log.w("ScreenQR","attach "+t.getClass().getSimpleName());}
  try{XposedBridge.hookAllMethods(Camera.class,"open",new XC_MethodHook(){
   @Override protected void afterHookedMethod(MethodHookParam h){
    if(!h.hasThrowable())InputFrame.event("Camera1 已打开");
   }
  });}catch(Throwable t){android.util.Log.w("ScreenQR","camera1 "+t.getClass().getSimpleName());}

  for(String method:new String[]{"setPreviewCallback","setOneShotPreviewCallback","setPreviewCallbackWithBuffer"}){
   try{XposedHelpers.findAndHookMethod(Camera.class,method,Camera.PreviewCallback.class,new XC_MethodHook(){
    @Override protected void beforeHookedMethod(MethodHookParam hp){
     if(hp.args[0] instanceof Camera.PreviewCallback&&!(hp.args[0] instanceof Legacy)){
      hp.args[0]=new Legacy((Camera.PreviewCallback)hp.args[0]);
     }
    }
   });}catch(Throwable e){XposedBridge.log("ScreenQR "+method+" "+e);}
  }
  LegacyPreview.install();
  ModernPreview.install();
  try{XposedBridge.hookAllMethods(CameraManager.class,"openCamera",new XC_MethodHook(){
   @Override protected void beforeHookedMethod(MethodHookParam hp){
    InputFrame.event("Camera2 请求打开相机"); InputFrame.get();
   }
  });}catch(Throwable e){XposedBridge.log("ScreenQR Camera2 "+e);}
  for(String name:new String[]{"acquireNextImage","acquireLatestImage","acquireNextImageNoThrowISE"}){
   try{XposedBridge.hookAllMethods(ImageReader.class,name,new XC_MethodHook(){
    @Override protected void afterHookedMethod(MethodHookParam hp){
     if(hp.getResult() instanceof Image)try{replace((Image)hp.getResult());}catch(Throwable e){error("ImageReader",e);}
    }
   });}catch(Throwable e){XposedBridge.log("ScreenQR "+name+" "+e);}
  }
 }
 static void error(String stage,Throwable t){InputFrame.event(stage+" 失败 "+t.getClass().getSimpleName());}
 private static final class Legacy implements Camera.PreviewCallback{
  final Camera.PreviewCallback cb;
  Legacy(Camera.PreviewCallback cb){this.cb=cb;}
  @Override public void onPreviewFrame(byte[] data,Camera camera){
   try{
    if(data!=null&&InputFrame.get()!=null){
     Camera.Parameters p=camera.getParameters();Camera.Size s=p.getPreviewSize();int fmt=p.getPreviewFormat();
     if(fmt==ImageFormat.NV21||fmt==ImageFormat.YV12){
      byte[] y=InputFrame.luma(s.width,s.height);
      if(y!=null&&FrameLayout.legacy(data,y,s.width,s.height,fmt==ImageFormat.YV12))
       InputFrame.event("Camera1 已替换回调 "+s.width+"×"+s.height+(fmt==ImageFormat.NV21?" NV21":" YV12"));
      else InputFrame.event("Camera1 回调长度异常");
     }else InputFrame.event("Camera1 未支持格式 "+fmt);
    }
   }catch(Throwable t){error("Camera1",t);}
   cb.onPreviewFrame(data,camera);
  }
 }
 private static synchronized ByteBuffer view(Image.Plane p,int index,int w,int h,byte[] y){
  if(previous!=y){previous=y;planes.clear();}
  ByteBuffer src=p.getBuffer();int rs=p.getRowStride(),ps=p.getPixelStride();
  String key=index+":"+w+":"+h+":"+rs+":"+ps+":"+src.capacity()+":"+src.position()+":"+src.limit();
  ByteBuffer b=planes.get(key);
  if(b==null){
   b=FrameLayout.prepare(src,w,h,rs,ps,index==0?y:null);
   if(planes.size()>=9)planes.clear();
   planes.put(key,b);
  }
  return b.asReadOnlyBuffer().order(b.order());
 }
 private static void replace(Image img){
  if(img.getFormat()!=ImageFormat.YUV_420_888)return;
  InputFrame.event("收到 YUV 图像");
  synchronized(seen){if(seen.put(img,true)!=null)return;}
  int w=img.getWidth(),h=img.getHeight();byte[] y=InputFrame.luma(w,h);
  if(y==null){synchronized(CameraHook.class){previous=null;planes.clear();}return;}
  Image.Plane[] pp=img.getPlanes();
  if(pp.length!=3){InputFrame.event("YUV 平面数异常");return;}
  ByteBuffer[] out=new ByteBuffer[3];
  for(int i=0;i<3;i++){
   hookPlane(pp[i].getClass());
   out[i]=view(pp[i],i,i==0?w:(w+1)/2,i==0?h:(h+1)/2,y);
  }
  for(int i=0;i<3;i++)views.put(pp[i],out[i]);
  InputFrame.event("ImageReader 已准备 YUV "+w+"×"+h);
 }
 private static synchronized void hookPlane(Class<?> type){
  if(planeHooks.contains(type))return;
  XposedHelpers.findAndHookMethod(type,"getBuffer",new XC_MethodHook(){
   @Override protected void afterHookedMethod(MethodHookParam hp){
    if(hp.hasThrowable())return;
    ByteBuffer view=views.get(hp.thisObject);
    if(view!=null){hp.setResult(view);InputFrame.event("已向调用方返回替换平面");}
   }
  });
  planeHooks.add(type);
 }
}
