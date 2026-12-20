package io.screenqr.virtualcamera;
import android.content.*;
import android.os.Build;
import java.text.SimpleDateFormat;
import java.util.*;

public final class DiagnosticReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context context,Intent intent){
  if(Build.VERSION.SDK_INT<34||!"io.screenqr.virtualcamera.DIAG".equals(intent.getAction()))return;
  try{
   String pkg=getSentFromPackage();
   SharedPreferences prefs=context.getSharedPreferences(SourceProvider.PREF,0);
   if(pkg==null||!SourceProvider.targets(prefs).contains(pkg)||!prefs.getBoolean("enabled",false))return;
   if(context.getPackageManager().getApplicationInfo(pkg,0).uid!=getSentFromUid())return;
   String line=intent.getStringExtra("line");
   if(line==null||line.length()>120)return;
   String time=new SimpleDateFormat("HH:mm:ss",Locale.ROOT).format(new Date());
   String all=time+"  "+pkg+"  "+line.replace('\n',' ')+"\n"+prefs.getString("events","");
   prefs.edit().putString("events",all.substring(0,Math.min(2400,all.length()))).apply();
  }catch(Exception e){android.util.Log.w("ScreenQR","receiver "+e.getClass().getSimpleName());}
 }
}
