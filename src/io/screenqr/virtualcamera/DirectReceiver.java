package io.screenqr.virtualcamera;
import android.content.*;
import android.graphics.*;
import android.os.*;

public final class DirectReceiver extends BroadcastReceiver {
 private long last=-1;
 @Override public void onReceive(Context c,Intent i){
  if(!c.getPackageName().equals(i.getPackage())||!Transfer.ACTION.equals(i.getAction())||!Transfer.OWNER.equals(getSentFromPackage())||getSentFromUid()<0)return;
  long now=SystemClock.elapsedRealtime(),stamp=i.getLongExtra("time",0);
  if(stamp<=last||stamp>now||now-stamp>120000)return;
  last=stamp;
  if(!i.hasExtra("bytes")){InputFrame.acceptDirect(null,false,0);return;}
  ResultReceiver ack=i.getParcelableExtra("ack",ResultReceiver.class);
  Bundle reply=new Bundle();reply.putInt("pid",android.os.Process.myPid());
  try{
   byte[] bytes=i.getByteArrayExtra("bytes");
   if(bytes==null||bytes.length>Transfer.MAX)throw new IllegalArgumentException();
   BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;
   BitmapFactory.decodeByteArray(bytes,0,bytes.length,opt);
   if(opt.outWidth<1||opt.outHeight<1||opt.outWidth>1440||opt.outHeight>1440)throw new IllegalArgumentException();
   Bitmap b=BitmapFactory.decodeByteArray(bytes,0,bytes.length);
   if(b==null)throw new IllegalArgumentException();
   InputFrame.acceptDirect(b,i.getBooleanExtra("preview",false),stamp+120000);
   if(ack!=null)ack.send(1,reply);
  }catch(Exception e){if(ack!=null)ack.send(0,reply);}
 }
}
