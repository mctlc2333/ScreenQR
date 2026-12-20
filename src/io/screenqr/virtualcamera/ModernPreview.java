package io.screenqr.virtualcamera;

import android.graphics.*;
import android.hardware.HardwareBuffer;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.OutputConfiguration;
import android.media.Image;
import android.media.ImageReader;
import android.os.*;
import android.util.Size;
import android.util.SparseArray;
import android.view.Surface;
import de.robv.android.xposed.*;
import java.util.*;

/**
 * Android 16 standard Camera2 sessions. Map the preview stream ID back to the
 * original output for request validation. Leave YUV outputs in the session.
 */
@SuppressWarnings("unchecked")
final class ModernPreview implements Runnable {
 private static final Map<Object,ModernPreview> byDevice=Collections.synchronizedMap(new WeakHashMap<>());
 private static final Map<Surface,OutputConfiguration> originals=Collections.synchronizedMap(new IdentityHashMap<>());
 private static Class<?> utils;
 private final Surface output,alternate;
 private final HandlerThread thread=new HandlerThread("ScreenQR-display");
 private final Handler handler;
 private final ImageReader drain;
 private volatile boolean closed;
 private ModernPreview(Surface surface,Size size){
  output=surface;
  drain=ImageReader.newInstance(size.getWidth(),size.getHeight(),ImageFormat.PRIVATE,3,HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE);
  alternate=drain.getSurface();
  thread.start();handler=new Handler(thread.getLooper());
  drain.setOnImageAvailableListener(reader->{
   try(Image ignored=reader.acquireLatestImage()){}catch(IllegalStateException ignored){}
  },handler);
 }
 private void dispose(){
  closed=true;originals.remove(alternate);handler.removeCallbacks(this);
  handler.post(()->{drain.close();thread.quitSafely();});
 }
 public void run(){
  if(closed||!output.isValid())return;
  try{
   Bitmap b=InputFrame.preview()?InputFrame.get():null;
   Canvas c=output.lockCanvas(null);
   try{
    if(b==null||closed)c.drawColor(Color.BLACK);else InputFrame.render(c,b);
   }finally{output.unlockCanvasAndPost(c);}
   if(b!=null)InputFrame.event("Camera2 已提交预览画面");
   if(!closed&&b!=null)handler.postDelayed(this,120);
  }catch(Throwable e){CameraHook.error("Camera2 预览",e);}
 }
 static void install(){
  if(Build.VERSION.SDK_INT!=36)return;
  try{
   Class<?> device=XposedHelpers.findClass("android.hardware.camera2.impl.CameraDeviceImpl",null);
   utils=XposedHelpers.findClass("android.hardware.camera2.utils.SurfaceUtils",null);
   XposedHelpers.findAndHookMethod(CaptureRequest.class,"convertSurfaceToStreamId",SparseArray.class,new XC_MethodHook(){
    @Override protected void beforeHookedMethod(MethodHookParam hp){
     if(originals.isEmpty())return;
     SparseArray<OutputConfiguration> cfg=(SparseArray<OutputConfiguration>)hp.args[0];
     SparseArray<OutputConfiguration> copy=null;
     for(int i=0;i<cfg.size();i++){
      OutputConfiguration entry=cfg.valueAt(i);
      OutputConfiguration original=originals.get(entry.getSurface());
      if(original!=null){
       if(copy==null)copy=cfg.clone();
       copy.setValueAt(i,original);
      }
     }
     if(copy!=null)hp.args[0]=copy;
    }
   });
   XposedHelpers.findAndHookMethod(device,"close",new XC_MethodHook(){
    @Override protected void afterHookedMethod(MethodHookParam hp){
     ModernPreview p=byDevice.remove(hp.thisObject);if(p!=null)p.dispose();
    }
   });
   XposedHelpers.findAndHookMethod(device,"configureStreamsChecked",
    android.hardware.camera2.params.InputConfiguration.class,List.class,int.class,CaptureRequest.class,long.class,new XC_MethodHook(){
     @Override protected void beforeHookedMethod(MethodHookParam hp){
      if(hp.args[0]!=null||!(hp.args[1] instanceof List)||(int)hp.args[2]!=0||!InputFrame.preview())return;
      List<OutputConfiguration> list=(List<OutputConfiguration>)hp.args[1];
      if(list.isEmpty()||list.size()>2)return;
      ModernPreview created=null;
      try{
       int idx=-1;
       for(int i=0;i<list.size();i++){
        OutputConfiguration cfg=list.get(i);Surface surface=cfg.getSurface();
        if(cfg.getSurfaces().size()!=1||surface==null||!surface.isValid()||cfg.getSurfaceGroupId()!=OutputConfiguration.SURFACE_GROUP_ID_NONE)return;
        if((Boolean)XposedHelpers.callStaticMethod(utils,"isSurfaceForPreview",surface)){
         if(idx>=0)return;
         idx=i;
        }else if((int)XposedHelpers.callStaticMethod(utils,"getSurfaceFormat",surface)!=ImageFormat.YUV_420_888)return;
       }
       if(idx<0)return;
       OutputConfiguration original=list.get(idx);Surface out=original.getSurface();
       Size size=(Size)XposedHelpers.callStaticMethod(utils,"getSurfaceSize",out);
       if(size.getWidth()<2||size.getHeight()<2||(long)size.getWidth()*size.getHeight()>8294400L)return;
       created=new ModernPreview(out,size);
       ArrayList<OutputConfiguration> changed=new ArrayList<>(list);
       changed.set(idx,new OutputConfiguration(created.alternate));
       originals.put(created.alternate,original);
       hp.setObjectExtra("newPreview",created);hp.args[1]=changed;
      }catch(Throwable e){if(created!=null)created.dispose();CameraHook.error("Camera2 准备预览",e);}
     }
     @Override protected void afterHookedMethod(MethodHookParam hp){
      ModernPreview current=(ModernPreview)hp.getObjectExtra("newPreview");
      if(hp.hasThrowable()||!Boolean.TRUE.equals(hp.getResult())){
       if(current!=null){current.dispose();InputFrame.event("Camera2 预览配置失败");}
       return;
      }
      ModernPreview old=byDevice.remove(hp.thisObject);if(old!=null)old.dispose();
      if(current!=null){
       byDevice.put(hp.thisObject,current);
       current.handler.post(current);
       InputFrame.event("Camera2 预览重定向");
      }
     }
    });
  }catch(Throwable e){XposedBridge.log("ScreenQR 0.5 Camera2 preview unavailable "+e);}
 }
}
