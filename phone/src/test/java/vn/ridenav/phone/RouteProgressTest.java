package vn.ridenav.phone;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Arrays;
import vn.ridenav.core.Geometry.Pt;
import vn.ridenav.core.RouteProgress;
public class RouteProgressTest {
 @Test public void sparseSegment(){RouteProgress p=new RouteProgress(Arrays.asList(new Pt(10,106),new Pt(10.01,106)));RouteProgress.Match m=p.project(new Pt(10.005,106),0,0,1000);assertEquals(556,m.along,2);assertEquals(0,m.error,1);assertEquals(556,p.remaining(m.along),2);}
 @Test public void limitForwardJump(){RouteProgress p=new RouteProgress(Arrays.asList(new Pt(0,0),new Pt(0,.02)));RouteProgress.Match m=p.project(new Pt(0,.015),0,0,200);assertEquals(200,m.along,1);assertTrue(m.error>1000);}
 @Test public void repeatedVertex(){RouteProgress p=new RouteProgress(Arrays.asList(new Pt(0,0),new Pt(0,0),new Pt(0,.001)));assertEquals(111,p.total(),1);assertTrue(Double.isFinite(p.project(new Pt(0,0),0,0,100).error));}
 @Test public void crossRoad(){RouteProgress p=new RouteProgress(Arrays.asList(new Pt(0,0),new Pt(0,.01)));assertEquals(111,p.project(new Pt(.001,.001),0,0,500).error,2);}
}
