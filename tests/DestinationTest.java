package io.screenqr.virtualcamera;
public class DestinationTest {
 public static void main(String[] args){
  for(String p:new String[]{"com.tencent.mobileqq","org.example.first","com.example.scanner_2","net.Sample.QrReader"}){
   if(!Destination.valid(p)||!Destination.matchesProcess(p,"loaded "+p)||!Destination.matchesProcess(p,"0.5 "+p+":scan event")||Destination.matchesProcess(p,"0.5 "+p+"other event"))throw new AssertionError(p);
  }
  for(String p:new String[]{null,"","android","io.screenqr.virtualcamera","com.android.systemui","abc.def,xyz.aaa","org.scanner\norg.other","*","com..a","com.ex;foo"})
   if(Destination.valid(p))throw new AssertionError(p);
  System.out.println("PASS: single destination, process naming, rejection cases");
 }
}
