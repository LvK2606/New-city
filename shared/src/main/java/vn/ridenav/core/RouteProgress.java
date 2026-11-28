package vn.ridenav.core;

import java.util.List;
import vn.ridenav.core.Geometry.Pt;

/** Segment projection with bounded forward search; not a road-network matcher. */
public final class RouteProgress {
 public static final class Match {
  public final int segment; public final double along,error;
  Match(int segment,double along,double error){this.segment=segment;this.along=along;this.error=error;}
 }
 private final List<Pt> points; private final double[] cumulative;
 public RouteProgress(List<Pt> points){
  if(points==null||points.size()<2)throw new IllegalArgumentException("Route needs two points");
  this.points=points; cumulative=new double[points.size()];
  for(int i=1;i<points.size();i++)cumulative[i]=cumulative[i-1]+Geometry.distance(points.get(i-1),points.get(i));
 }
 public double total(){return cumulative[cumulative.length-1];}
 public double at(int index){return cumulative[Math.max(0,Math.min(index,cumulative.length-1))];}
 public double remaining(double along){return Math.max(0,total()-along);}
 public Match project(Pt fix,int previous,double previousAlong,double forwardMeters){
  int first=Math.max(0,Math.min(previous,points.size()-2)-8);
  double max=previousAlong+Math.max(100,forwardMeters);
  double scale=Math.cos(Math.toRadians(fix.lat)); Match best=null;double bestScore=Double.POSITIVE_INFINITY;
  for(int i=first;i<points.size()-1;i++){
   if(cumulative[i]>max)break;
   Pt a=points.get(i),b=points.get(i+1);
   double x=(a.lon-fix.lon)*scale,y=a.lat-fix.lat,dx=(b.lon-a.lon)*scale,dy=b.lat-a.lat,den=dx*dx+dy*dy;
   double t=den==0?0:Math.max(0,Math.min(1,-(x*dx+y*dy)/den));
   double along=cumulative[i]+t*(cumulative[i+1]-cumulative[i]);
   if(along>max)t=(max-cumulative[i])/Math.max(1e-8,cumulative[i+1]-cumulative[i]);
   along=cumulative[i]+t*(cumulative[i+1]-cumulative[i]);
   Pt q=new Pt(a.lat+t*(b.lat-a.lat),a.lon+t*(b.lon-a.lon));
   double error=Geometry.distance(q,fix);
   double score=error+0.02*Math.abs(along-previousAlong);
   if(score<bestScore){bestScore=score;best=new Match(i,along,error);}
  }
  return best==null?new Match(Math.max(0,previous),previousAlong,Double.POSITIVE_INFINITY):best;
 }
}
