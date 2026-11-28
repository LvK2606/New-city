package vn.ridenav.core;
import java.util.*;
public final class Geometry {
 public static final class Pt { public final double lat,lon; public Pt(double a,double b){lat=a;lon=b;} }
 public static double distance(Pt a,Pt b){
  double p=Math.toRadians(b.lat-a.lat),q=Math.toRadians(b.lon-a.lon);
  double h=Math.pow(Math.sin(p/2),2)+Math.cos(Math.toRadians(a.lat))*Math.cos(Math.toRadians(b.lat))*Math.pow(Math.sin(q/2),2);
  return 12742000*Math.asin(Math.sqrt(Math.min(1,h)));
 }
 public static List<Pt> decode(String s){
  List<Pt> points=new ArrayList<>(); int i=0; long lat=0,lon=0;
  while(i<s.length()){long[] v=new long[2]; for(int j=0;j<2;j++){int shift=0;long sum=0;int c;do{if(i>=s.length()||shift>55)throw new IllegalArgumentException("Invalid polyline"); c=s.charAt(i++)-63;if(c<0||c>63)throw new IllegalArgumentException("Invalid character");sum|=(long)(c&31)<<shift;shift+=5;}while(c>=32);v[j]=(sum&1)!=0?~(sum>>1):sum>>1;}lat+=v[0];lon+=v[1];points.add(new Pt(lat/1e6,lon/1e6));}return points;
 }
 public static int nearest(List<Pt> p,Pt a,int from){int n=Math.max(0,Math.min(from,p.size()-1));double d=Double.MAX_VALUE;for(int i=n;i<p.size();i++){double x=distance(p.get(i),a);if(x<d){n=i;d=x;}}return n;}
 public static double remaining(List<Pt> p,int from,int to){double d=0;for(int i=Math.max(0,from)+1;i<=Math.min(to,p.size()-1);i++)d+=distance(p.get(i-1),p.get(i));return d;}
 public static double crossTrack(List<Pt> p,Pt a,int near){double best=distance(p.get(near),a),scale=Math.cos(Math.toRadians(a.lat));for(int i=Math.max(0,near-3);i<Math.min(p.size()-1,near+3);i++){Pt x=p.get(i),y=p.get(i+1);double ax=(x.lon-a.lon)*scale,ay=x.lat-a.lat,bx=(y.lon-a.lon)*scale,by=y.lat-a.lat,dx=bx-ax,dy=by-ay;double den=dx*dx+dy*dy,t=den==0?0:Math.max(0,Math.min(1,-(ax*dx+ay*dy)/den));best=Math.min(best,Math.hypot(ax+t*dx,ay+t*dy)*111195);}return best;}
}
