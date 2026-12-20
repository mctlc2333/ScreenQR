package io.screenqr.virtualcamera;
import java.awt.image.BufferedImage;
import java.awt.Graphics2D;
import java.awt.Color;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import javax.imageio.ImageIO;
import java.util.Arrays;

public final class LayoutTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args)throws Exception {
  BufferedImage in=ImageIO.read(new File("assets/check.png"));
  int w=1280,h=720;
  BufferedImage img=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
  Graphics2D g=img.createGraphics();
  g.setColor(Color.WHITE);g.fillRect(0,0,w,h);
  int side=(int)(h*0.92);g.drawImage(in,(w-side)/2,(h-side)/2,side,side,null);g.dispose();
  byte[] y=FrameLayout.luminance(img.getRGB(0,0,w,h,null,0,w));
  byte[] nv=new byte[w*h*3/2];check(FrameLayout.legacy(nv,y,w,h,false));
  check(Arrays.equals(y,Arrays.copyOf(nv,w*h)));check(nv[nv.length-1]==(byte)128);
  Files.write(Paths.get("build/tests/nv21.bin"),nv);
  check(!FrameLayout.legacy(new byte[20],y,w,h,false));
  int smallW=34,smallH=6;
  byte[] small=new byte[smallW*smallH];Arrays.fill(small,(byte)73);
  byte[] padded=new byte[(48+32)*6];check(FrameLayout.legacy(padded,small,smallW,smallH,true));
  check(padded[5*48+33]==73&&padded[48*6]==(byte)128&&padded[padded.length-1]==(byte)128);
  for(int step:new int[]{1,2}){
   int row=w*step+32,start=7,end=start+(h-1)*row+(w-1)*step+1;
   ByteBuffer original=ByteBuffer.allocateDirect(end+1).asReadOnlyBuffer();
   original.position(start);original.limit(end);
   ByteBuffer out=FrameLayout.prepare(original,w,h,row,step,y);
   check(out.position()==start&&out.limit()==end&&original.get(start)==0);
   byte[] result=new byte[w*h];
   for(int r=0;r<h;r++)for(int x=0;x<w;x++)result[r*w+x]=out.get(start+r*row+x*step);
   check(Arrays.equals(result,y));
   Files.write(Paths.get("build/tests/plane"+step+".bin"),result);
   ByteBuffer chroma=FrameLayout.prepare(original,w,h,row,step,null);
   check(chroma.get(end-1)==(byte)128&&chroma.get(start)==(byte)128);
  }
  try{FrameLayout.prepare(ByteBuffer.allocate(4),4,4,4,1,new byte[16]);throw new AssertionError();}
  catch(IllegalArgumentException good){}
  System.out.println("PASS: NV21, padded YV12, offset/stride YUV, short buffers, read-only source");
 }
}
