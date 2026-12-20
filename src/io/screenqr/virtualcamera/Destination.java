package io.screenqr.virtualcamera;
final class Destination {
 static boolean valid(String pkg){
  return pkg!=null && !pkg.equals("io.screenqr.virtualcamera") &&
   !pkg.equals("com.android.systemui") &&
   pkg.matches("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+");
 }
 static boolean matchesProcess(String pkg,String line){
  return valid(pkg)&&(line.contains(" "+pkg+" ")||line.contains(" "+pkg+":")||line.endsWith(" "+pkg));
 }
}
