package io.screenqr.virtualcamera;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.SurfaceTexture;
import android.hardware.Camera;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.Surface;
import de.robv.android.xposed.*;
import java.util.*;

/**
 * Optional Camera1 preview path. Keep the camera producing callback frames on a
 * detached SurfaceTexture. Only the app's original display receives the still.
 */
@SuppressWarnings("deprecation")
final class LegacyPreview implements Runnable {
 private static final Map<Camera,LegacyPreview> active=Collections.synchronizedMap(new WeakHashMap<>());
 private static final Set<Camera> started=Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<Camera,Boolean>()));
 private final Surface sink,output;
 private final SurfaceTexture receiver;
 private final boolean own;
 private final HandlerThread thread=new HandlerThread("ScreenQR-preview");
 private final Handler handler;
 private volatile boolean closed,playing;
 private LegacyPreview(Camera camera,Object original){
  own=original instanceof SurfaceTexture;
  Camera.Size size=camera.getParameters().getPreviewSize();
  if(own){
   SurfaceTexture st=(SurfaceTexture)original;
   if(st.isReleased())throw new IllegalStateException();
   st.setDefaultBufferSize(size.width,size.height);
   output=new Surface(st);
  }else output=(Surface)original;
  if(!output.isValid())throw new IllegalStateException();
  receiver=new SurfaceTexture(false);
  receiver.setDefaultBufferSize(size.width,size.height);
  sink=new Surface(receiver);
  thread.start();handler=new Handler(thread.getLooper());
 }
 private void play(){if(!closed&&!playing){playing=true;handler.post(this);}}
 private void pause(){playing=false;handler.removeCallbacks(this);}
 private void dispose(){
  closed=true;pause();
  handler.post(()->{if(own)output.release();sink.release();receiver.release();thread.quitSafely();});
 }
 @Override public void run(){
  if(!playing||closed)return;
  try{
   if(!output.isValid())return;
   Bitmap b=InputFrame.preview()?InputFrame.get():null;
   Canvas canvas=output.lockCanvas(null);
   try{
    if(b==null||closed)canvas.drawColor(Color.BLACK);
    else InputFrame.render(canvas,b);
   }finally{output.unlockCanvasAndPost(canvas);}
   if(b!=null)InputFrame.event("Camera1 已提交预览画面");
   if(playing&&!closed&&b!=null)handler.postDelayed(this,120);
  }catch(Throwable e){CameraHook.error("Camera1 预览",e);}
 }
 static void install(){
  for(String method:new String[]{"setPreviewTexture","setPreviewSurface"}){
   try{XposedHelpers.findAndHookMethod(Camera.class,method,method.equals("setPreviewTexture")?SurfaceTexture.class:Surface.class,new XC_MethodHook(){
    @Override protected void beforeHookedMethod(MethodHookParam hp){
     if(hp.args[0]==null||!InputFrame.preview())return;
     Camera camera=(Camera)hp.thisObject;
     try{
      LegacyPreview target=new LegacyPreview(camera,hp.args[0]);
      hp.setObjectExtra("screenqr",target);
      hp.args[0]=target.own?target.receiver:target.sink;
     }catch(Throwable e){CameraHook.error("预览初始化",e);}
    }
    @Override protected void afterHookedMethod(MethodHookParam hp){
     LegacyPreview item=(LegacyPreview)hp.getObjectExtra("screenqr");
     if(hp.hasThrowable()){if(item!=null)item.dispose();return;}
     Camera camera=(Camera)hp.thisObject;
     LegacyPreview prior=active.remove(camera);if(prior!=null)prior.dispose();
     if(item!=null){active.put(camera,item);if(started.contains(camera))item.play();}
    }
   });}catch(Throwable t){XposedBridge.log("ScreenQR "+method+" "+t);}
  }
  for(String method:new String[]{"startPreview","stopPreview","release"}){
   try{XposedHelpers.findAndHookMethod(Camera.class,method,new XC_MethodHook(){
    @Override protected void afterHookedMethod(MethodHookParam hp){
     Camera camera=(Camera)hp.thisObject;LegacyPreview item=active.get(camera);
     if(method.equals("startPreview")){
      if(hp.hasThrowable()){CameraHook.error("启动预览",hp.getThrowable());return;}
      started.add(camera);
      if(InputFrame.get()!=null)InputFrame.event(item==null?"Camera1 启动 · 原预览":"Camera1 启动 · 预览重定向");
      if(item!=null)item.play();
     }else{
      started.remove(camera);
      if(item!=null){
       if(method.equals("release")){active.remove(camera);item.dispose();}
       else item.pause();
      }
     }
    }
   });}catch(Throwable t){XposedBridge.log("ScreenQR "+method+" "+t);}
  }
 }
}
