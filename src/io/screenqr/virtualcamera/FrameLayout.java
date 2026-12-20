package io.screenqr.virtualcamera;
import java.nio.ByteBuffer;
import java.util.Arrays;

/** Luminance conversion and delivery, also exercised by the desktop tests. */
final class FrameLayout {
 static byte[] luminance(int[] rgb){
  byte[] y=new byte[rgb.length];
  for(int i=0;i<y.length;i++){
   int c=rgb[i];y[i]=(byte)((77*((c>>16)&255)+150*((c>>8)&255)+29*(c&255)+128)>>8);
  }
  return y;
 }
 static boolean legacy(byte[] data,byte[] y,int w,int h,boolean yv12){
  if(w<=0||h<=0||((w|h)&1)!=0||(long)w*h!=y.length)return false;
  int stride=yv12?(w+15)&~15:w;
  int chroma=yv12?((stride/2+15)&~15):w/2;
  long n=(long)(stride+chroma)*h;
  if(n>data.length)return false;
  if(stride==w)System.arraycopy(y,0,data,0,y.length);
  else for(int row=0;row<h;row++)System.arraycopy(y,row*w,data,row*stride,w);
  Arrays.fill(data,stride*h,(int)n,(byte)128);
  return true;
 }
 static ByteBuffer prepare(ByteBuffer src,int w,int h,int rowStride,int pixelStride,byte[] y){
  int start=src.position(),end=src.limit();
  if(w<=0||h<=0||rowStride<1||pixelStride<1||start+(long)(h-1)*rowStride+(long)(w-1)*pixelStride>=end)
   throw new IllegalArgumentException("plane layout");
  ByteBuffer out=ByteBuffer.allocateDirect(src.capacity()).order(src.order());
  byte[] row=new byte[Math.min(rowStride,end-start)];
  if(y==null)Arrays.fill(row,(byte)128);
  for(int r=0;r<h;r++){
   int pos=start+r*rowStride;
   out.position(pos);
   if(y!=null&&pixelStride==1)out.put(y,r*w,w);
   else if(y==null)out.put(row,0,Math.min(end-pos,rowStride));
   else for(int x=0;x<w;x++)out.put(pos+x*pixelStride,y[r*w+x]);
  }
  out.limit(end);out.position(start);return out;
 }
}
