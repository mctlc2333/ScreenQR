package io.screenqr.virtualcamera;
import android.content.*;
import android.database.Cursor;
import android.content.res.AssetFileDescriptor;
import android.net.Uri;
import android.os.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

public final class SourceProvider extends ContentProvider {
 static final String PREF="settings", FILE="source.png";
 static final Uri SOURCE=Uri.parse("content://io.screenqr.virtualcamera.source/image");
 static final int READ=Intent.FLAG_GRANT_READ_URI_PERMISSION;
 @Override public boolean onCreate(){return true;}

 static Set<String> targets(SharedPreferences p){
  Set<String> out=new LinkedHashSet<>();
  String q=p.getString("packages","").trim();
  if(Destination.valid(q))out.add(q);
  return out;
 }
 static String updateAccess(Context c,boolean reset) {
  SharedPreferences p=c.getSharedPreferences(PREF,0);
  Set<String> current=targets(p);
  boolean on=p.getBoolean("enabled",false);
  Set<String> old=new HashSet<>(p.getStringSet("granted",Collections.emptySet()));
  for(String pkg:old)if(!on||!current.contains(pkg)){
   try{c.revokeUriPermission(pkg,SOURCE,READ);}catch(RuntimeException ignored){}
  }
  SharedPreferences.Editor edit=p.edit();
  if(reset)edit.putLong("revision",System.currentTimeMillis());
  Set<String> ok=new HashSet<>();StringBuilder failed=new StringBuilder();
  if(on)for(String pkg:current)try{
   int uid=c.getPackageManager().getApplicationInfo(pkg,0).uid;
   c.grantUriPermission(pkg,SOURCE,READ);
   if(c.checkUriPermission(SOURCE,-1,uid,READ)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
    throw new SecurityException();
   ok.add(pkg);
  }catch(Exception e){failed.append(pkg).append(" ");}
  edit.putStringSet("granted",ok).apply();
  if(!on)return "替换已关闭";
  return failed.length()>0?"普通读取授权失败，仍可尝试直送":"已启用 · 仅限当前应用";
 }
 private SharedPreferences settings(){return getContext().getSharedPreferences(PREF,0);}
 private String allowed(){
  int uid=Binder.getCallingUid();
  SharedPreferences p=settings();
  if(!p.getBoolean("enabled",false))return null;
  String[] pkgs=getContext().getPackageManager().getPackagesForUid(uid);
  if(pkgs!=null)for(String q:pkgs)if(targets(p).contains(q))return q;
  return null;
 }
 @Override public synchronized Bundle call(String method,String arg,Bundle extras){
  String pkg=allowed(); if(pkg==null)return null;
  SharedPreferences p=settings(); Bundle result=new Bundle();
  if("status".equals(method)){
   result.putLong("rev",p.getLong("revision",1));
   result.putBoolean("preview",p.getBoolean("preview",false));
   return result;
  }
  if("event".equals(method)&&arg!=null&&arg.length()<=120){
   String time=new SimpleDateFormat("HH:mm:ss",Locale.ROOT).format(new Date());
   String lines=time+"  "+pkg+"  "+arg.replace('\n',' ')+"\n"+p.getString("events","");
   p.edit().putString("events",lines.substring(0,Math.min(lines.length(),1800))).apply();
   return result;
  }
  return null;
 }
 @Override public AssetFileDescriptor openAssetFile(Uri uri,String mode)throws FileNotFoundException{
  ParcelFileDescriptor fd=openFile(uri,mode);
  Bundle meta=new Bundle();
  SharedPreferences prefs=settings();
  meta.putLong("rev",prefs.getLong("revision",1));
  meta.putBoolean("preview",prefs.getBoolean("preview",false));
  return new AssetFileDescriptor(fd,0,AssetFileDescriptor.UNKNOWN_LENGTH,meta);
 }
 @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
  if(!"r".equals(mode)||!SOURCE.equals(uri)||allowed()==null)throw new FileNotFoundException("disabled");
  return ParcelFileDescriptor.open(new File(getContext().getFilesDir(),FILE),ParcelFileDescriptor.MODE_READ_ONLY);
 }
 @Override public String getType(Uri uri){return SOURCE.equals(uri)?"image/png":null;}
 @Override public Cursor query(Uri u,String[] p,String s,String[] a,String sort){return null;}
 @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
 @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
 @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}
