package io.screenqr.virtualcamera;
import android.app.BroadcastOptions;
import android.content.*;
import android.graphics.*;
import android.os.*;
import java.io.*;

final class Transfer {
 static final String OWNER="io.screenqr.virtualcamera",ACTION=OWNER+".DELIVER";
 static final int MAX=112*1024;
 static byte[] encode(File file)throws IOException{
  Bitmap b=BitmapFactory.decodeFile(file.getPath());
  if(b==null)throw new IOException();
  try{
   for(int side:new int[]{1440,1080,864,720,560,432}){
    float scale=Math.min(1f,(float)side/Math.max(b.getWidth(),b.getHeight()));
    Bitmap out=Bitmap.createBitmap(Math.max(1,Math.round(b.getWidth()*scale)),Math.max(1,Math.round(b.getHeight()*scale)),Bitmap.Config.ARGB_8888);
    Canvas canvas=new Canvas(out);canvas.drawColor(Color.WHITE);
    canvas.drawBitmap(b,null,new Rect(0,0,out.getWidth(),out.getHeight()),new Paint(Paint.FILTER_BITMAP_FLAG));
    ByteArrayOutputStream buf=new ByteArrayOutputStream();
    try{
     if(side==1440&&out.compress(Bitmap.CompressFormat.PNG,100,buf)&&buf.size()<=MAX)return buf.toByteArray();
     buf.reset();
     if(out.compress(Bitmap.CompressFormat.JPEG,88,buf)&&buf.size()<=MAX)return buf.toByteArray();
    }finally{out.recycle();}
   }
   throw new IOException();
  }finally{b.recycle();}
 }
 static void send(Context c,String target,byte[] bytes,boolean preview,ResultReceiver ack){
  if(!Destination.valid(target))throw new IllegalArgumentException("Invalid target");
  if(bytes!=null){
   SharedPreferences prefs=c.getSharedPreferences(SourceProvider.PREF,0);
   if(!prefs.getBoolean("enabled",false)||!SourceProvider.targets(prefs).contains(target))throw new SecurityException();
  }
  Intent i=new Intent(ACTION).setPackage(target).addFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY|Intent.FLAG_RECEIVER_FOREGROUND);
  i.putExtra("time",SystemClock.elapsedRealtime());
  if(bytes!=null)i.putExtra("bytes",bytes).putExtra("preview",preview).putExtra("ack",ack);
  c.sendBroadcast(i,null,BroadcastOptions.makeBasic().setShareIdentityEnabled(true).toBundle());
 }
}
