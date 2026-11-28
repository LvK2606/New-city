package vn.ridenav.core;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Wire v3: consecutive latitude/longitude IEEE-754 binary64 pairs, big-endian. */
public final class PathCodec {
 public static final int MAX_POINTS=512;
 private PathCodec(){}
 public static byte[] encode(double[] coordinates){
  if(coordinates==null||coordinates.length%2!=0||coordinates.length>MAX_POINTS*2)throw new IllegalArgumentException("Invalid coordinate count");
  ByteBuffer out=ByteBuffer.allocate(coordinates.length*8).order(ByteOrder.BIG_ENDIAN);
  for(int i=0;i<coordinates.length;i++){validate(coordinates[i],i);out.putDouble(coordinates[i]);}
  return out.array();
 }
 public static double[] decode(byte[] bytes){
  if(bytes==null||bytes.length%16!=0||bytes.length>MAX_POINTS*16)throw new IllegalArgumentException("Invalid path payload");
  ByteBuffer in=ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN);
  double[] result=new double[bytes.length/8];
  for(int i=0;i<result.length;i++){result[i]=in.getDouble();validate(result[i],i);}
  return result;
 }
 private static void validate(double n,int i){if(!Double.isFinite(n)||Math.abs(n)>(i%2==0?90:180))throw new IllegalArgumentException("Invalid coordinate");}
}
