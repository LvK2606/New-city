package vn.ridenav.phone;
import org.junit.Test;import static org.junit.Assert.*;import vn.ridenav.core.Geometry;import vn.ridenav.core.Geometry.Pt;import java.util.*;
public class GeometryTest{
 @Test public void distance(){assertEquals(111195,Geometry.distance(new Pt(0,0),new Pt(0,1)),30);}
 @Test public void decode(){List<Pt> p=Geometry.decode("??A?");assertEquals(2,p.size());assertEquals(0.000001,p.get(1).lat,1e-10);}
 @Test(expected=IllegalArgumentException.class) public void malformed(){Geometry.decode("_");}
 @Test public void progress(){List<Pt> p=Arrays.asList(new Pt(0,0),new Pt(0,.01),new Pt(0,.02));assertEquals(1,Geometry.nearest(p,new Pt(0,.011),0));assertEquals(1112,Geometry.remaining(p,1,2),3);assertEquals(0,Geometry.crossTrack(p,new Pt(0,.005),0),1);}
}
