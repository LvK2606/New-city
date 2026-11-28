package vn.ridenav.phone;
import org.junit.Test;
import static org.junit.Assert.*;
import vn.ridenav.core.PathCodec;
import java.nio.ByteBuffer;
public class PathCodecTest{
 @Test public void exactRoundTrip(){double[] p={10.776923456789,106.700912345678,-90,-180,90,180};assertArrayEquals(p,PathCodec.decode(PathCodec.encode(p)),0);}
 @Test public void empty(){assertEquals(0,PathCodec.decode(PathCodec.encode(new double[0])).length);}
 @Test public void maximum(){double[] p=new double[PathCodec.MAX_POINTS*2];assertArrayEquals(p,PathCodec.decode(PathCodec.encode(p)),0);}
 @Test(expected=IllegalArgumentException.class) public void odd(){PathCodec.encode(new double[]{10});}
 @Test(expected=IllegalArgumentException.class) public void invalidLatitude(){PathCodec.encode(new double[]{91,106});}
 @Test(expected=IllegalArgumentException.class) public void malformed(){PathCodec.decode(new byte[15]);}
 @Test(expected=IllegalArgumentException.class) public void nonFinite(){PathCodec.decode(ByteBuffer.allocate(16).putDouble(Double.NaN).putDouble(106).array());}
 @Test(expected=IllegalArgumentException.class) public void oversized(){PathCodec.decode(new byte[(PathCodec.MAX_POINTS+1)*16]);}
 @Test(expected=IllegalArgumentException.class) public void missing(){PathCodec.decode(null);}
 @Test public void wireOrder(){assertArrayEquals(ByteBuffer.allocate(16).putDouble(10).putDouble(106).array(),PathCodec.encode(new double[]{10,106}));}
}
